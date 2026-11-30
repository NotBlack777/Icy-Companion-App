package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** The leave-extension dialog is opt-out: Ask is what you get until you choose otherwise. */
class CacheBehaviorTest {

    @Test
    fun `a missing choice means ask`() {
        assertEquals(CacheBehavior.ASK, CacheBehavior.fromId(null))
        assertEquals(CacheBehavior.ASK, CacheBehavior.fromId(""))
    }

    @Test
    fun `an unknown choice falls back to ask`() {
        assertEquals(CacheBehavior.ASK, CacheBehavior.fromId("SOMETIMES"))
        assertEquals(CacheBehavior.ASK, CacheBehavior.fromId("ask"))
    }

    @Test
    fun `saved choices survive a round trip`() {
        CacheBehavior.entries.forEach { behavior ->
            assertEquals(behavior, CacheBehavior.fromId(behavior.name))
        }
    }
}
