package dev.hub.app.install

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateAllMessageTest {

    @Test
    fun `updated extensions are named`() {
        assertEquals(
            "Updated Compass 1.1.0, 2048 2.0.0",
            updateAllMessage(
                AutoUpdater.Summary(updated = listOf("Compass 1.1.0", "2048 2.0.0")),
            ),
        )
    }

    @Test
    fun `reviews and updates are both reported`() {
        assertEquals(
            "Updated Compass 1.1.0; 2048 needs review",
            updateAllMessage(
                AutoUpdater.Summary(updated = listOf("Compass 1.1.0"), needsReview = listOf("2048")),
            ),
        )
    }

    @Test
    fun `review only is still reported`() {
        assertEquals(
            "2048 has an update that needs review",
            updateAllMessage(AutoUpdater.Summary(needsReview = listOf("2048"))),
        )
    }

    @Test
    fun `failures are counted`() {
        assertEquals(
            "Could not update 2 extension(s). Try again.",
            updateAllMessage(AutoUpdater.Summary(failures = 2)),
        )
    }

    @Test
    fun `nothing to do says so`() {
        assertEquals("Everything is up to date.", updateAllMessage(AutoUpdater.Summary()))
    }
}
