package dev.hub.app.ui

import android.content.Context
import android.content.Intent

/**
 * Opens Android's share sheet with [text]. A device with no app that takes text simply does
 * nothing, because that is not an error the user can act on.
 */
fun shareLink(context: Context, text: String, subject: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
        putExtra(Intent.EXTRA_SUBJECT, subject)
    }
    val chooser = Intent.createChooser(send, "Share $subject").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
}
