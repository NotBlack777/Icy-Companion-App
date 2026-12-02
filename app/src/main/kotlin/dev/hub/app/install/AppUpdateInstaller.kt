package dev.hub.app.install

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import dev.hub.app.github.GitHubClient
import dev.hub.app.github.HubException
import java.io.File

/**
 * Downloads a newer Hub APK and hands it to the system package installer.
 *
 * Downloading is explicit: it only happens when the user taps the button, the file is capped in
 * size, and only one copy is kept in the cache. Installing is never silent either: Android's own
 * installer screen shows the version and asks for confirmation, and the per-app "install unknown
 * apps" switch is routed to the right system page instead of being bypassed.
 */
class AppUpdateInstaller(
    context: Context,
    private val github: GitHubClient,
) {

    private val appContext = context.applicationContext

    /** Downloads into `cache/updates/`, reusing a previous download of the same version. */
    suspend fun download(update: AppUpdate, onProgress: (Long, Long) -> Unit = { _, _ -> }): File {
        val url = update.apkUrl
            ?: throw HubException("That release has no .apk file attached, so Hub cannot download it.")
        val dir = File(appContext.cacheDir, "updates")
        if (!dir.exists() && !dir.mkdirs()) throw HubException("Hub could not create a folder for the update.")
        val target = File(dir, updateFileName(update.version))
        if (target.isFile && target.length() > 0) return target
        // Bounded: only the update being downloaded is kept.
        dir.listFiles()?.filter { it.isFile && it.name.endsWith(".apk") }?.forEach { it.delete() }
        return github.download(url, target, maxBytes = MAX_APK_BYTES, onProgress = onProgress)
    }

    /** The already-downloaded file for [update], when one exists. */
    fun downloadedFile(update: AppUpdate): File? =
        File(File(appContext.cacheDir, "updates"), updateFileName(update.version))
            .takeIf { it.isFile && it.length() > 0 }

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
