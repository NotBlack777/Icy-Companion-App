package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SecurityPanicTest {

    @Test
    fun `one extension is singular and mentions root only when it was on`() {
        assertEquals(
            "1 extension permission cleared, cached extensions closed and Allow root turned off.",
            panicMessage(extensionCount = 1, rootWasOn = true),
        )
        assertEquals(
            "1 extension permission cleared, cached extensions closed.",
            panicMessage(extensionCount = 1, rootWasOn = false),
        )
    }

    @Test
    fun `many extensions are counted`() {
        assertEquals(
            "4 extension permissions cleared, cached extensions closed.",
            panicMessage(extensionCount = 4, rootWasOn = false),
        )
    }

    @Test
    fun `nothing installed still tells the truth`() {
        assertEquals(
            "No extension permission to clear, cached extensions closed.",
            panicMessage(extensionCount = 0, rootWasOn = false),
        )
    }
}
