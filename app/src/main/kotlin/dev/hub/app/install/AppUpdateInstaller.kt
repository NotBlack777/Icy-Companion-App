package dev.hub.app.install

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import dev.hub.app.github.GitHubClient
import dev.hub.app.github.HubException
import java.io.File
import java.util.Locale
import kotlinx.coroutines.CancellationException

/**
 * Downloads a newer Hub APK, proves it is the file GitHub published, and only then hands it to
 * the system package installer.
 *
 * Downloading is explicit: it only happens when the user taps the button, the file is capped in
 * size, and only one copy is kept in the cache. Installing is never silent either: Android's own
 * installer screen shows the version and asks for confirmation, and the per-app "install unknown
 * apps" switch is routed to the right system page instead of being bypassed.
 *
 * Nothing reaches that installer unverified: the size and SHA-256 are compared with the release
 * asset, the file must parse as an APK for this package, must be a newer version, and must be
 * signed by the same certificate as the running Hub. Any failure deletes the file.
 */
class AppUpdateInstaller(
    context: Context,
    private val github: GitHubClient,
) {

    private val appContext = context.applicationContext

    /**
     * Downloads into `cache/updates/`, using a unique file per attempt so a cancelled download
     * does not affect a replacement attempt for a different release. A previous finished download
     * of the same version is reused if it still exists.
     */
    suspend fun download(update: AppUpdate, onProgress: (Long, Long) -> Unit = { _, _ -> }): File {
        val url = update.apkUrl
            ?: throw HubException("That release has no .apk file attached, so Hub cannot download it.")
        val dir = File(appContext.cacheDir, "updates")
        if (!dir.exists() && !dir.mkdirs()) throw HubException("Hub could not create a folder for the update.")
        // Reuse a previous finished download of the same version if it still exists.
        val reused = File(dir, updateFileName(update.version))
        if (reused.isFile && reused.length() > 0) return reused
        // Unique file per attempt: a cancelled or failed download cannot clobber a different
        // release's file, and a retry for the same release gets a fresh file.
        val target = File(dir, "${updateFileName(update.version)}.${System.currentTimeMillis()}.apk")
        // Bounded: only old partial downloads are cleaned, never a file belonging to another
        // attempt that may still be in flight.
        cleanupOldDownloads(dir, update.version)
        return try {
            github.download(url, target, maxBytes = MAX_APK_BYTES, onProgress = onProgress)
            // On success, move the unique file to the canonical name so a later attempt can reuse it.
            if (!target.renameTo(reused)) {
                // Fallback: copy and delete the unique file.
                target.copyTo(reused, overwrite = true)
                target.delete()
            }
            reused
        } catch (e: CancellationException) {
            // A cancelled download must not look like a finished one next time.
            target.delete()
            throw e
        }
    }

    /**
     * Removes partial downloads for versions other than [currentVersion], so a cancelled download
     * of one release does not leave debris that confuses a different release's attempt. Files that
     * match the current version's canonical name are preserved (they may be a finished download).
     */
    private fun cleanupOldDownloads(dir: File, currentVersion: String) {
        val canonicalName = updateFileName(currentVersion)
        dir.listFiles()?.filter { it.isFile && it.name.endsWith(".apk") }?.forEach { file ->
            // Skip the canonical file for the current version (it may be a finished download).
            if (file.name == canonicalName) return@forEach
            // Skip unique attempt files for the current version (a retry may still be in flight).
            if (file.name.startsWith(canonicalName)) return@forEach
            // Remove everything else: partial downloads for other versions.
            file.delete()
        }
    }

    /**
     * Checks a finished download and throws a plain-language [HubException] (deleting the file)
     * when it must not be offered for install.
     */
    fun verify(update: AppUpdate, file: File) {
        fun reject(message: String): Nothing {
            file.delete()
            throw HubException(message)
        }

        if (!file.isFile || file.length() == 0L) {
            reject("The downloaded update is missing. Download it again.")
        }
        // A release asset has a known size, so a short file is a broken download, not a new build.
        if (update.apkBytes > 0 && file.length() != update.apkBytes) {
            reject(
                "The download stopped early (${megabytes(file.length())} of " +
                    "${megabytes(update.apkBytes)}). Check your connection and download it again.",
            )
        }
        val actual = sha256Hex(file)
            ?: reject("Hub could not read the downloaded update. Download it again.")
        if (!digestAcceptable(update.apkDigest, actual)) {
            reject(
                "The downloaded update does not match the SHA-256 GitHub published for it, " +
                    "so it was deleted. Download it again.",
            )
        }
        val facts = apkFacts(file)
        apkRejectionReason(facts, appContext.packageName, installedVersionCode())?.let { reject(it) }
        // apkRejectionReason already refused an unsigned file, so facts and its signers exist.
        if (facts == null || !signerMatches(installedSigners(), facts.signers)) {
            reject(
                "That update is signed with a different key than the Hub installed on this phone, " +
                    "so Android would refuse it. Download Hub from the same release channel you " +
                    "installed it from.",
            )
        }
    }

    /** The already-downloaded file for [update], when one exists. */
    fun downloadedFile(update: AppUpdate): File? =
        File(File(appContext.cacheDir, "updates"), updateFileName(update.version))
            .takeIf { it.isFile && it.length() > 0 }

    /** Forgets a partial or rejected download, so the next attempt starts clean. */
    fun discardDownload(update: AppUpdate) {
        val dir = File(appContext.cacheDir, "updates")
        val canonicalName = updateFileName(update.version)
        // Delete the canonical file for this version (the finished download).
        runCatching { File(dir, canonicalName).delete() }
        // Delete any unique attempt files for this version (partial/cancelled downloads).
        dir.listFiles()?.filter { it.isFile && it.name.endsWith(".apk") && it.name.startsWith(canonicalName) }?.forEach { it.delete() }
    }

    fun canRequestInstall(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || appContext.packageManager.canRequestPackageInstalls()

    /**
     * Opens Hub's own "install unknown apps" page, where the switch lives. Returns false when the
     * device has no such page so the caller can say something useful instead of doing nothing.
     */
    fun openInstallPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (start(intent)) return true
        }
        return start(
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** Opens the system installer for [file]; null means it was launched, else why it was not. */
    fun install(file: File): String? {
        if (!file.isFile || file.length() == 0L) {
            return "The downloaded update is missing. Download it again."
        }
        if (!canRequestInstall()) {
            openInstallPermission()
            return "Allow Hub to install unknown apps on the page that just opened, then tap Install again."
        }
        val uri = try {
            FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file,
            )
        } catch (_: IllegalArgumentException) {
            return "Hub could not share the update file with the installer. Download it again."
        }
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, APK_MIME)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (start(intent)) null else "This device has no package installer Hub can open."
    }

    /** The package and signing facts of a file on disk, or null when it is not a readable APK. */
    fun apkFacts(file: File): ApkFacts? = runCatching {
        val info = appContext.packageManager.getPackageArchiveInfo(file.absolutePath, signatureFlags())
            ?: return null
        ApkFacts(
            packageName = info.packageName,
            versionCode = versionCodeOf(info),
            versionName = info.versionName.orEmpty(),
            signers = signersOf(info),
        )
    }.getOrNull()

    /** SHA-256 of each certificate that signed the installed Hub, lowercase hex. */
    fun installedSigners(): List<String> = runCatching {
        val info = appContext.packageManager.getPackageInfo(appContext.packageName, signatureFlags())
        signersOf(info)
    }.getOrDefault(emptyList())

    private fun installedVersionCode(): Long = runCatching {
        versionCodeOf(appContext.packageManager.getPackageInfo(appContext.packageName, 0))
    }.getOrDefault(0L)

    @Suppress("DEPRECATION")
    private fun signatureFlags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }

    @Suppress("DEPRECATION")
    private fun signersOf(info: PackageInfo): List<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners?.toList().orEmpty()
        } else {
            info.signatures?.toList().orEmpty()
        }
        return signatures.mapNotNull { signature ->
            runCatching {
                java.security.MessageDigest.getInstance("SHA-256")
                    .digest(signature.toByteArray())
                    .joinToString("") { "%02x".format(it) }
            }.getOrNull()
        }.map { it.lowercase(Locale.ROOT) }
    }

    @Suppress("DEPRECATION")
    private fun versionCodeOf(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()

    private fun megabytes(bytes: Long): String = String.format(Locale.ROOT, "%.1f MB", bytes / 1_048_576.0)

    private fun start(intent: Intent): Boolean = try {
        appContext.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    companion object {
        /** Hub's own APK is around 7 MB; the cap keeps a bad asset from filling the cache. */
        const val MAX_APK_BYTES = 120L * 1024 * 1024

        const val APK_MIME = "application/vnd.android.package-archive"
    }
}

/**
 * A cache file name derived from the release version. Anything that is not a letter, digit, dot or
 * dash is replaced, so a tag can never introduce a path separator or a second extension.
 */
internal fun updateFileName(version: String): String {
    val safe = version.trim()
        .map { if (it.isLetterOrDigit() || it == '.' || it == '-') it else '_' }
        .joinToString("")
        .trim('.', '-', '_')
        .take(40)
    return "hub-update-${safe.ifBlank { "latest" }}.apk"
}
