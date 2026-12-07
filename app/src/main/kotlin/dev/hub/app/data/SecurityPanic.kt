package dev.hub.app.data

/** What the panic switch reports after it ran, so the user knows exactly what it changed. */
fun panicMessage(extensionCount: Int, rootWasOn: Boolean): String {
    val what = when {
        extensionCount == 0 -> "No extension permission to clear"
        extensionCount == 1 -> "1 extension permission cleared"
        else -> "$extensionCount extension permissions cleared"
    }
    return "$what, cached extensions closed" +
        if (rootWasOn) " and Allow root turned off." else "."
}
