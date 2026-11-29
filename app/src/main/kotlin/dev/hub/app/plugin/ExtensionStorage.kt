package dev.hub.app.plugin

import android.content.Context
import java.io.File
import java.io.IOException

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
class ExtensionStorage(context: Context) {

    private val appContext = context.applicationContext

    val root: File = File(appContext.filesDir, "extensions")
    val downloadCache: File = File(appContext.cacheDir, "plugin-downloads")
    val codeCacheRoot: File = File(appContext.codeCacheDir, "plugins")
    val dataRoot: File = File(appContext.filesDir, "extension-data")
    val cacheRoot: File = File(appContext.cacheDir, "extension-data")

    fun dirFor(id: String): File = File(root, id).apply { mkdirs() }

    fun apkFile(id: String): File = File(dirFor(id), APK_NAME)

    fun manifestFile(id: String): File = File(dirFor(id), MANIFEST_NAME)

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
        if (!staging.isDirectory) throw IOException("The staged files for $id are missing.")
        backup.deleteRecursively()
        if (dir.exists() && !dir.renameTo(backup)) {
            staging.deleteRecursively()
            throw IOException("Hub could not move the current installation of $id aside.")
        }
        if (!staging.renameTo(dir)) {
            if (backup.exists()) backup.renameTo(dir)
            staging.deleteRecursively()
            throw IOException("Hub could not move the new installation of $id into place.")
        }
    }

    /** Puts the previous install back after the registry refused the new version. */
    fun restorePrevious(id: String) {
        val backup = previousDir(id)
        if (!backup.exists()) return
        File(root, id).deleteRecursively()
        backup.renameTo(File(root, id))
    }

    /** Drops the copy kept for rollback once the new version has been recorded. */
    fun discardPrevious(id: String) {
        previousDir(id).deleteRecursively()
    }

    private fun previousDir(id: String): File = File(root, "$id.previous")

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

    fun installedBytes(): Long {
        fun sizeOf(dir: File): Long = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return sizeOf(root) + sizeOf(dataRoot)
    }

    companion object {
        const val APK_NAME = "plugin.apk"
        const val MANIFEST_NAME = "manifest.json"
    }
}
