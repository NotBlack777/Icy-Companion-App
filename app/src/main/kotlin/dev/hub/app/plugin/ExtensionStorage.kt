package dev.hub.app.plugin

import android.content.Context
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A failed publish, with enough detail for the caller to undo only what was touched. */
class PublishException(message: String, val liveFilesMoved: Boolean) : IOException(message)

/**
 * Where plugin code and plugin data live.
 *
 * ```
 * files/extensions/<id>/plugin.apk       downloaded archive, read-only, loaded by DexClassLoader
 * files/extensions/<id>/manifest.json    the approved manifest, read-only
 * files/extension-data/<id>/             storage the plugin owns through HubContext.filesDir
 * cache/extension-data/<id>/             plugin cache, clearable
 * ```
 *
 * Android 14+ refuses to load code it considers writable, so every file handed to
 * DexClassLoader is marked read-only first.
 */
class ExtensionStorage private constructor(
    val root: File,
    val downloadCache: File,
    val codeCacheRoot: File,
    val dataRoot: File,
    val cacheRoot: File,
) {

    constructor(context: Context) : this(
        root = File(context.applicationContext.filesDir, "extensions"),
        downloadCache = File(context.applicationContext.cacheDir, "plugin-downloads"),
        codeCacheRoot = File(context.applicationContext.codeCacheDir, "plugins"),
        dataRoot = File(context.applicationContext.filesDir, "extension-data"),
        cacheRoot = File(context.applicationContext.cacheDir, "extension-data"),
    )

    /** The same tree over a caller-supplied [root], so the swap logic can be tested off-device. */
    internal constructor(root: File) : this(
        root = root,
        downloadCache = File(root, "cache/plugin-downloads"),
        codeCacheRoot = File(root, "cache/plugins"),
        dataRoot = File(root, "data/extension-data"),
        cacheRoot = File(root, "cache/extension-data"),
    )

    // One lock per extension: publishing and opening must not overlap, so an open can never read
    // newly published files under the record it loaded before the update started.
    private val installLocks = ConcurrentHashMap<String, ReentrantLock>()

    private val transactionLocks = ConcurrentHashMap<String, Mutex>()

    suspend fun <T> withTransaction(id: String, block: suspend () -> T): T =
        transactionLocks.computeIfAbsent(id) { Mutex() }.withLock { block() }

    fun installLock(id: String): ReentrantLock = installLocks.computeIfAbsent(id) { ReentrantLock() }

    fun dirFor(id: String): File = File(root, id).apply { mkdirs() }

    fun apkFile(id: String): File = File(dirFor(id), APK_NAME)

    fun manifestFile(id: String): File = File(dirFor(id), MANIFEST_NAME)

    /** The detached signature an install shipped with, kept so a rollback can re-verify it. */
    fun signatureFile(id: String): File = File(dirFor(id), SIGNATURE_NAME)

    fun codeCacheFor(id: String): File = File(codeCacheRoot, id).apply { mkdirs() }

    fun pluginDataDir(id: String): File = File(dataRoot, id).apply { mkdirs() }

    fun pluginCacheDir(id: String): File = File(cacheRoot, id).apply { mkdirs() }

    fun downloadTemp(name: String): File = File(downloadCache, name).apply { parentFile?.mkdirs() }

    /** A clean directory beside the live install where the next version is written in full. */
    fun stagingDir(id: String): File {
        val staging = File(root, "$id.staging")
        staging.deleteRecursively()
        return staging.apply { mkdirs() }
    }

    /**
     * Swaps the staged directory in, keeping the current install as `<id>.previous` until
     * [discardPrevious] runs. Nothing is removed before the new files are ready, so a failed
     * update leaves the working version untouched.
     */
    fun publishStaged(id: String) {
        val dir = File(root, id)
        val staging = File(root, "$id.staging")
        val backup = previousDir(id)
        if (!staging.isDirectory) throw PublishException("The staged files for $id are missing.", false)
        if (backup.exists() && !backup.deleteRecursively()) {
            staging.deleteRecursively()
            throw PublishException("Hub could not clear the previous copy of $id.", false)
        }
        if (dir.exists() && !dir.renameTo(backup)) {
            staging.deleteRecursively()
            throw PublishException("Hub could not move the current installation of $id aside.", false)
        }
        if (!staging.renameTo(dir)) {
            val restored = !backup.exists() || backup.renameTo(dir)
            staging.deleteRecursively()
            throw PublishException(
                if (restored) {
                    "Hub could not move the new installation of $id into place."
                } else {
                    "Hub could not move the new installation of $id into place, and the previous " +
                        "version is still in ${backup.name}."
                },
                liveFilesMoved = true,
            )
        }
    }

    /** True when a prior install is still held aside for rollback. */
    fun hasPrevious(id: String): Boolean = previousDir(id).exists()

    /**
     * Swaps the kept-aside previous install in, holding the current files in `<id>.rollback` until
     * [finishRollback] or [abortRollback] decides what to do with them. Runs under the install lock
     * so an open cannot read half-swapped files.
     */
    enum class RollbackStart { SWAPPED, UNCHANGED, RESTORE_FAILED }

    fun beginRollback(id: String): RollbackStart {
        val live = File(root, id)
        val backup = previousDir(id)
        val held = rollbackDir(id)
        if (!backup.isDirectory || !live.isDirectory || held.exists()) return RollbackStart.UNCHANGED
        if (!live.renameTo(held)) return RollbackStart.UNCHANGED
        if (!backup.renameTo(live)) {
            return if (held.renameTo(live)) RollbackStart.UNCHANGED else RollbackStart.RESTORE_FAILED
        }
        return RollbackStart.SWAPPED
    }

    /** Drops the newer copy once the rollback has been recorded. */
    fun finishRollback(id: String) {
        rollbackDir(id).deleteRecursively()
    }

    /** Puts the newer copy back after a rollback that could not be recorded. */
    fun abortRollback(id: String): Boolean {
        val live = File(root, id)
        val held = rollbackDir(id)
        if (!held.exists()) return false
        val previous = previousDir(id)
        if (previous.exists() || !live.renameTo(previous)) return false
        return held.renameTo(live)
    }

    internal fun rollbackDir(id: String): File = File(root, "$id.rollback")

    /**
     * Puts the previous install back. Returns false when it could not restore the directory, so a
     * caller never reports a rollback that did not happen.
     */
    fun restorePrevious(id: String): Boolean {
        val backup = previousDir(id)
        val live = File(root, id)
        if (!backup.exists()) {
            // No old version was moved aside: remove a half-published first install.
            return !live.exists() || live.deleteRecursively()
        }
        if (live.exists() && !live.deleteRecursively()) return false
        return backup.renameTo(live)
    }

    /** Drops the copy kept for rollback once the new version has been recorded. */
    fun discardPrevious(id: String) {
        previousDir(id).deleteRecursively()
    }

    /** The copy of the install before the last update, kept for one rollback. */
    fun previousDir(id: String): File = File(root, "$id.previous")

    /** Android 14 requires code loaded from disk to be non-writable. */
    fun markReadOnly(file: File) {
        runCatching { file.setReadOnly() }
        runCatching { file.setWritable(false, false) }
    }

    fun markInstallReadOnly(dir: File) {
        dir.listFiles()?.forEach { file ->
            if (file.isFile) markReadOnly(file)
        }
    }

    fun delete(id: String) {
        File(root, id).deleteRecursively()
        File(root, "$id.staging").deleteRecursively()
        previousDir(id).deleteRecursively()
        rollbackDir(id).deleteRecursively()
        File(codeCacheRoot, id).deleteRecursively()
        File(dataRoot, id).deleteRecursively()
        File(cacheRoot, id).deleteRecursively()
    }

    /** Removes downloads and compiled dex caches. Installed plugins keep working: their dex is
     *  re-optimized by Android on the next launch. */
    fun clearCaches() {
        downloadCache.deleteRecursively()
        codeCacheRoot.deleteRecursively()
        cacheRoot.deleteRecursively()
        downloadCache.mkdirs()
        codeCacheRoot.mkdirs()
        cacheRoot.mkdirs()
    }

    fun installedBytes(): Long = sizeOf(root) + sizeOf(dataRoot)

    /** Saved data one extension owns (HubContext.filesDir), which "Clear data" deletes. */
    fun dataBytes(id: String): Long = sizeOf(File(dataRoot, id))

    /** Clearable files one extension left behind: its cache folder and compiled dex. */
    fun extensionCacheBytes(id: String): Long =
        sizeOf(File(cacheRoot, id)) + sizeOf(File(codeCacheRoot, id))

    /**
     * Deletes the extension's own files and cache. Its code, permissions and settings stay, so it
     * starts again like a fresh install.
     */
    fun clearData(id: String) {
        File(dataRoot, id).deleteRecursively()
        File(cacheRoot, id).deleteRecursively()
    }

    /** Deletes only cached files; nothing the extension saved is touched. */
    fun clearExtensionCache(id: String) {
        File(cacheRoot, id).deleteRecursively()
        File(codeCacheRoot, id).deleteRecursively()
    }

    private fun sizeOf(dir: File): Long = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    companion object {
        const val APK_NAME = "plugin.apk"
        const val MANIFEST_NAME = "manifest.json"

        /** Same file name extension releases use, kept beside the installed files. */
        const val SIGNATURE_NAME = "extension.sig"
    }
}
