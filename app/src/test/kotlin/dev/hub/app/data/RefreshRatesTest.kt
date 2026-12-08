package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RefreshRatesTest {

    private val ninety = listOf(
        DisplayMode(0, 60f),
        DisplayMode(1, 90f),
        DisplayMode(2, 90f), // some panels list the same rate twice with different ids
    )

    private val sixtyOnly = listOf(DisplayMode(0, 60f), DisplayMode(1, 59.94f))

    @Test
    fun `an open extension with its own rate overrides the global one`() {
        val overrides = mapOf("game" to RefreshRateMode.HZ90)
        assertEquals(
            RefreshRateMode.HZ90,
            effectiveRefreshRate(RefreshRateMode.MAX, overrides, "game"),
        )
        assertEquals(
            RefreshRateMode.MAX,
            effectiveRefreshRate(RefreshRateMode.MAX, overrides, "other"),
        )
        assertEquals(
            RefreshRateMode.MAX,
            effectiveRefreshRate(RefreshRateMode.MAX, overrides, null),
        )
    }

    @Test
    fun `distinct rates are rounded and sorted`() {
        // 59.94 Hz is a 60 Hz panel, not a 59 Hz one, and duplicates collapse.
        assertEquals(listOf(60, 90), RefreshRates.supportedRates(sixtyOnly + DisplayMode(2, 90f)))
    }

    @Test
    fun `a 119 point 88 Hz panel is offered 120`() {
        val modes = listOf(DisplayMode(0, 60f), DisplayMode(1, 119.88f))
        assertTrue(RefreshRates.options(modes).contains(RefreshRateMode.HZ120))
        assertEquals("Max (120 Hz)", RefreshRates.label(RefreshRateMode.MAX, modes))
    }

    @Test
    fun `junk rates are ignored`() {
        val modes = listOf(DisplayMode(0, 1f), DisplayMode(1, 500f), DisplayMode(2, 60f))
        assertEquals(listOf(60), RefreshRates.supportedRates(modes))
    }

    @Test
    fun `a 60 Hz panel is not offered 90 or 120`() {
        assertEquals(
            listOf(RefreshRateMode.AUTO, RefreshRateMode.HZ60, RefreshRateMode.MAX),
            RefreshRates.options(sixtyOnly),
        )
    }

    @Test
    fun `a 90 Hz panel is offered 60 and 90`() {
        assertEquals(
            listOf(
                RefreshRateMode.AUTO,
                RefreshRateMode.HZ60,
                RefreshRateMode.HZ90,
                RefreshRateMode.MAX,
            ),
            RefreshRates.options(ninety),
        )
    }

    @Test
    fun `max picks the fastest mode`() {
        assertEquals(90f, RefreshRates.pick(ninety, RefreshRateMode.MAX)?.hz)
    }

    @Test
    fun `auto leaves the system alone`() {
        assertNull(RefreshRates.pick(ninety, RefreshRateMode.AUTO))
    }

    @Test
    fun `a fixed rate picks the nearest supported mode`() {
        assertEquals(60f, RefreshRates.pick(ninety, RefreshRateMode.HZ60)?.hz)
        assertEquals(90f, RefreshRates.pick(ninety, RefreshRateMode.HZ90)?.hz)
        // No 120 Hz mode exists, so 120 falls back to the fastest one instead of failing.
        assertEquals(90f, RefreshRates.pick(ninety, RefreshRateMode.HZ120)?.hz)
    }

    @Test
    fun `an empty mode list never crashes`() {
        assertTrue(RefreshRates.options(emptyList()).contains(RefreshRateMode.AUTO))
        assertNull(RefreshRates.pick(emptyList(), RefreshRateMode.MAX))
        assertEquals("Max", RefreshRates.label(RefreshRateMode.MAX, emptyList()))
    }

    @Test
    fun `labels show the real caps`() {
        assertEquals("Max (90 Hz)", RefreshRates.label(RefreshRateMode.MAX, ninety))
        assertEquals("90 Hz", RefreshRates.label(RefreshRateMode.HZ90, ninety))
        assertEquals("Auto", RefreshRates.label(RefreshRateMode.AUTO, ninety))
    }

    @Test
    fun `a stored value that is no longer known falls back to max`() {
        assertEquals(RefreshRateMode.MAX, RefreshRateMode.fromId(null))
        assertEquals(RefreshRateMode.MAX, RefreshRateMode.fromId("HZ144"))
        assertEquals(RefreshRateMode.HZ90, RefreshRateMode.fromId("HZ90"))
    }
}
