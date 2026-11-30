package dev.hub.app.data

/**
 * Compares two versions such as `1.2.3`, `v1.2`, `1.2.3-beta.1`.
 * Returns a negative number when [a] is older, 0 when both are equivalent and a positive number
 * when [a] is newer. Missing segments count as zero, so `1.2` equals `1.2.0`.
 */
fun compareVersions(a: String, b: String): Int {
    val (aCore, aPre) = splitVersion(a)
    val (bCore, bPre) = splitVersion(b)
    val size = maxOf(aCore.size, bCore.size)
    for (i in 0 until size) {
        val left = aCore.getOrElse(i) { 0 }
        val right = bCore.getOrElse(i) { 0 }
        if (left != right) return left.compareTo(right)
    }
    // A release is newer than a pre-release of the same core version (1.0.0 > 1.0.0-rc1).
    return when {
        aPre == null && bPre == null -> 0
        aPre == null -> 1
        bPre == null -> -1
        else -> comparePrerelease(aPre, bPre)
    }
}

/**
 * SemVer ordering of pre-release identifiers: dot-separated, numeric parts compared as numbers
 * and always older than alphanumeric parts. A shorter identifier list that is otherwise equal
 * sorts first, so `1.0.0-rc.1` < `1.0.0-rc.1.1`.
 */
private fun comparePrerelease(a: List<String>, b: List<String>): Int {
    for (i in 0 until minOf(a.size, b.size)) {
        val left = a[i]
        val right = b[i]
        val leftNumeric = left.isNumericIdentifier()
        val rightNumeric = right.isNumericIdentifier()
        val result = when {
            leftNumeric && rightNumeric -> compareNumericIdentifiers(left, right)
            leftNumeric -> -1
            rightNumeric -> 1
            else -> left.compareTo(right)
        }
        if (result != 0) return result
    }
    return a.size.compareTo(b.size)
}

/** A digit-only identifier is numeric whatever its size, so no `Int` conversion is involved. */
private fun String.isNumericIdentifier(): Boolean = isNotEmpty() && all { it.isDigit() }

/** Numeric identifiers compare as numbers: normalize leading zeros, then by length, then digits. */
private fun compareNumericIdentifiers(a: String, b: String): Int {
    val left = a.trimStart('0')
    val right = b.trimStart('0')
    return if (left.length != right.length) left.length.compareTo(right.length) else left.compareTo(right)
}

/**
 * True when [incoming] is strictly older than [installed]. Hub refuses to install such a build,
 * so a repository cannot silently roll an extension back to an older release.
 */
fun isVersionDowngrade(incoming: String, installed: String): Boolean =
    compareVersions(incoming, installed) < 0

/** True when [version] can be parsed and is greater than or equal to [minimum]. */
fun isVersionAtLeast(version: String, minimum: String): Boolean =
    parseVersionOrNull(version) != null && compareVersions(version, minimum) >= 0

/** True when the string looks like a version Hub can compare. */
fun parseVersionOrNull(version: String): List<Int>? {
    val trimmed = version.trim()
    if (trimmed.isEmpty()) return null
    val core = trimmed.removePrefix("v").removePrefix("V").substringBefore('+').substringBefore('-')
    if (core.isEmpty()) return null
    val parts = core.split('.')
    if (parts.isEmpty()) return null
    val numbers = ArrayList<Int>(parts.size)
    for (part in parts) {
        if (part.isEmpty() || part.any { !it.isDigit() }) return null
        val value = part.toIntOrNull() ?: return null
        numbers.add(value)
    }
    return numbers
}

private fun splitVersion(version: String): Pair<List<Int>, List<String>?> {
    // Build metadata is ignored for precedence and must be dropped before looking for the
    // `-prerelease` part, or `1.0.0+build-2` would read its build number as a pre-release.
    val cleaned = version.trim().removePrefix("v").removePrefix("V").substringBefore('+')
    val core = cleaned.substringBefore('-')
    val pre = cleaned.substringAfter('-', "").ifBlank { null }
    val numbers = core.split('.').map { it.toIntOrNull() ?: 0 }
    return numbers to pre?.split('.')
}
