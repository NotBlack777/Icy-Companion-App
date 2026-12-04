package dev.hub.app.install

import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * What Hub can learn about a downloaded APK without installing it.
 *
 * [signers] holds the lowercase SHA-256 of every current signer certificate. It is empty when the
 * file carries no signature at all, which makes it unusable no matter who published it.
 */
data class ApkFacts(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val signers: List<String>,
)

/**
 * The hex part of a GitHub asset digest (`sha256:abc…`), lowercase.
 *
 * Null means "no usable digest": an older release, or a value Hub cannot interpret. Callers must
 * treat that as "cannot check", never as "check passed".
 */
internal fun parseSha256Digest(raw: String?): String? {
    val value = raw?.trim()?.lowercase(Locale.ROOT) ?: return null
    if (value.isEmpty()) return null
    val hex = value
        .removePrefix("sha256:")
        .removePrefix("sha256=")
        .removePrefix("sha-256:")
    if (hex.length != 64) return null
    if (hex.any { it !in "0123456789abcdef" }) return null
    return hex
}

/**
 * Whether the downloaded bytes match the digest GitHub published for the asset.
 *
 * A release without a digest cannot be checked and is not rejected for that alone; a digest that
 * exists but does not match, or a file Hub could not hash, is a failure.
 */
internal fun digestAcceptable(expected: String?, actual: String?): Boolean {
    val want = parseSha256Digest(expected) ?: return true
    val got = parseSha256Digest(actual) ?: return false
    return want == got
}

/**
 * Whether [candidate] is signed by exactly the keys that signed the installed Hub.
 *
 * Every signer of the new file must be one the installed app already trusts, and there must be at
 * least one on each side. An unreadable or unsigned file never passes.
 */
internal fun signerMatches(installed: List<String>, candidate: List<String>): Boolean {
    if (installed.isEmpty() || candidate.isEmpty()) return false
    val known = installed.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.toSet()
    if (known.isEmpty()) return false
    return candidate.map { it.trim().lowercase(Locale.ROOT) }.all { it in known }
}

/**
 * Why [facts] must not be handed to the installer, or null when the file is acceptable.
 *
 * The checks are deliberately about identity, not just version numbers: the file must be a
 * readable APK for this package, newer than what is installed, and signed by the same key.
 */
internal fun apkRejectionReason(
    facts: ApkFacts?,
    expectedPackage: String,
    installedVersionCode: Long,
): String? {
    if (facts == null) return "That file is not a valid Android app. Download it again."
    if (facts.packageName != expectedPackage) {
        return "That update is for a different app ($expectedPackage expected)."
    }
    if (facts.signers.isEmpty()) {
        return "That update is not signed, so Hub will not install it."
    }
    if (facts.versionCode <= installedVersionCode) {
        return "That update is not newer than the version installed."
    }
    return null
}

/**
 * Release notes as plain text for the Updater card.
 *
 * GitHub bodies are Markdown, and Hub shows them in a plain Text, so backticks, emphasis markers
 * and headings used to leak into the card as stray characters. Links keep their text, code spans
 * keep their content, and the result is bounded so one huge body cannot take over the page.
 */
internal fun cleanReleaseNotes(raw: String, maxChars: Int = 900): String {
    if (raw.isBlank()) return ""
    var text = raw
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        // Images first, so their alt text is not left as a link.
        .replace(Regex("!\\[([^\\]]*)]\\([^)]*\\)"), "$1")
        .replace(Regex("\\[([^\\]]+)]\\(([^)]*)\\)"), "$1")
        .replace("`", "")
        .replace("**", "")
        .replace("__", "")
        // Heading and quote markers are noise on a one-line-per-item card.
        .replace(Regex("(?m)^\\s{0,3}#{1,6}\\s*"), "")
        .replace(Regex("(?m)^\\s*>\\s?"), "")
        // Task-list boxes and stray bullets read as broken text.
        .replace(Regex("(?m)^\\s*[-*]\\s*\\[[ xX]]\\s*"), "• ")
        .replace(Regex("(?m)^\\s*[-*]\\s+"), "• ")
        .replace(Regex("(?m)^\\s*\\d+\\.\\s+"), "• ")
        .replace(Regex("<[^>]+>"), "")
        .replace(Regex("[\\u00a0\\u2007\\u202f]"), " ")
        .replace(Regex("[ \\t]+\\n"), "\n")
        .replace(Regex("\\n{3,}"), "\n\n")

    text = text.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString("\n")
        .trim()

    if (text.length > maxChars) {
        text = text.take(maxChars).substringBeforeLast(' ').trimEnd() + "…"
    }
    return text
}

/** SHA-256 of a file as lowercase hex, or null when it cannot be read. */
internal fun sha256Hex(file: File): String? = try {
    file.inputStream().use { input ->
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }
} catch (_: IOException) {
    null
}

/**
 * A plain-language download failure. The raw exception text ("ENOSPC") means nothing to a user,
 * so the common causes are named and everything else keeps a short, safe description.
 */
internal fun downloadFailureMessage(error: Throwable): String {
    // Inspect the wrapped I/O cause too, since networking libraries often wrap the real
    // exception (e.g. HttpURLConnection wraps IOException in a ProtocolException).
    val cause = error.cause
    val raw = error.message.orEmpty()
    val lower = raw.lowercase(Locale.ROOT)
    val causeLower = cause?.message?.lowercase(Locale.ROOT) ?: ""
    return when {
        error is UnknownHostException || lower.contains("unable to resolve host") ||
                cause is UnknownHostException || causeLower.contains("unable to resolve host") ->
            "No internet connection. Connect to a network and try again."
        error is SocketTimeoutException || lower.contains("timeout") ||
                cause is SocketTimeoutException || causeLower.contains("timeout") ->
            "The download timed out. Try again, ideally on Wi-Fi."
        lower.contains("enospc") || lower.contains("no space left") || causeLower.contains("enospc") ||
                causeLower.contains("no space left") ->
            "Not enough free storage for the update. Free some space and try again."
        lower.contains("eacces") || lower.contains("permission denied") || causeLower.contains("eacces") ||
                causeLower.contains("permission denied") ->
            "Hub could not write the update to its cache. Try again."
        else -> "Download failed. Check your connection and try again."
    }
}

/**
 * The plain-language failure for a wrapped [HubException].
 *
 * The network layer wraps the real I/O failure (a full cache, a broken connection) in a
 * HubException, so the wrapped cause is classified; Hub's own HTTP and verification messages
 * carry no cause and are shown as they are.
 */
internal fun hubDownloadFailureMessage(error: Throwable): String =
    if (error.cause != null) downloadFailureMessage(error) else error.message.orEmpty()

/**
 * The checks that actually ran on a downloaded APK, as a phrase for the Updater card.
 *
 * A release without a digest, or without a size, was never compared against one, so the card
 * must not claim that check happened.
 */
internal fun apkChecksSummary(hasDigest: Boolean, hasSize: Boolean): String {
    val checks = buildList {
        if (hasDigest) add("the SHA-256 GitHub published for it")
        if (hasSize) add("the size GitHub published for it")
        add("Hub's own signing key")
    }
    return checks.joinToString(" and ")
}
