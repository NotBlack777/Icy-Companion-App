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
        else -> aPre.compareTo(bPre)
    }
}

/** True when [version] can be parsed and is greater than or equal to [minimum]. */
fun isVersionAtLeast(version: String, minimum: String): Boolean =
    parseVersionOrNull(version) != null && compareVersions(version, minimum) >= 0

/** True when the string looks like a version Hub can compare. */
fun parseVersionOrNull(version: String): List<Int>? {
    val trimmed = version.trim()
    if (trimmed.isEmpty()) return null
    val core = trimmed.removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')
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

private fun splitVersion(version: String): Pair<List<Int>, String?> {
    val cleaned = version.trim().removePrefix("v").removePrefix("V")
    val core = cleaned.substringBefore('-').substringBefore('+')
    val pre = cleaned.substringAfter('-', "").substringBefore('+').ifBlank { null }
    val numbers = core.split('.').map { it.toIntOrNull() ?: 0 }
    return numbers to pre
}
