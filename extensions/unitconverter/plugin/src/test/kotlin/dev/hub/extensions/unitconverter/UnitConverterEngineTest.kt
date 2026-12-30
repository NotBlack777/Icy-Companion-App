package dev.hub.extensions.unitconverter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnitConverterEngineTest {

    private fun assertClose(expected: Double, actual: Double, tolerance: Double = 1e-6) {
        assertTrue("expected $expected but was $actual", kotlin.math.abs(expected - actual) <= tolerance)
    }

    @Test
    fun `length conversions use the meter as base`() {
        assertClose(1000.0, UnitConverterEngine.convert(1.0, UnitCategory.LENGTH, "km", "m"))
        assertClose(2.54, UnitConverterEngine.convert(1.0, UnitCategory.LENGTH, "in", "cm"))
        assertClose(1609.344, UnitConverterEngine.convert(1.0, UnitCategory.LENGTH, "mi", "m"))
        assertClose(1.0, UnitConverterEngine.convert(1.0, UnitCategory.LENGTH, "m", "m"))
    }

    @Test
    fun `weight conversions use the kilogram as base`() {
        assertClose(1000.0, UnitConverterEngine.convert(1.0, UnitCategory.WEIGHT, "kg", "g"))
        assertClose(2.2046226218, UnitConverterEngine.convert(1.0, UnitCategory.WEIGHT, "kg", "lb"), 1e-6)
        assertClose(28.349523125, UnitConverterEngine.convert(1.0, UnitCategory.WEIGHT, "oz", "g"), 1e-6)
    }

    @Test
    fun `temperature formulas handle freezing, boiling and absolute zero`() {
        assertClose(212.0, UnitConverterEngine.convert(100.0, UnitCategory.TEMPERATURE, "c", "f"))
        assertClose(0.0, UnitConverterEngine.convert(32.0, UnitCategory.TEMPERATURE, "f", "c"))
        assertClose(0.0, UnitConverterEngine.convert(273.15, UnitCategory.TEMPERATURE, "k", "c"))
        assertClose(100.0, UnitConverterEngine.convert(373.15, UnitCategory.TEMPERATURE, "k", "c"))
        assertClose(-40.0, UnitConverterEngine.convert(-40.0, UnitCategory.TEMPERATURE, "c", "f"))
        assertClose(32.0, UnitConverterEngine.convert(0.0, UnitCategory.TEMPERATURE, "c", "f"))
    }

    @Test
    fun `volume conversions use the liter as base`() {
        assertClose(1000.0, UnitConverterEngine.convert(1.0, UnitCategory.VOLUME, "l", "ml"))
        assertClose(3.785411784, UnitConverterEngine.convert(1.0, UnitCategory.VOLUME, "gal", "l"))
        assertClose(236.5882365, UnitConverterEngine.convert(1.0, UnitCategory.VOLUME, "cup", "ml"), 1e-6)
    }

    @Test
    fun `round trips return the starting value`() {
        val cases = listOf(
            Triple(UnitCategory.LENGTH, "km", "in") to 7.25,
            Triple(UnitCategory.WEIGHT, "lb", "kg") to 154.0,
            Triple(UnitCategory.TEMPERATURE, "f", "k") to 98.6,
            Triple(UnitCategory.VOLUME, "gal", "ml") to 2.5,
        )
        for ((spec, value) in cases) {
            val (category, from, to) = spec
            val there = UnitConverterEngine.convert(value, category, from, to)
            val back = UnitConverterEngine.convert(there, category, to, from)
            assertClose(value, back, 1e-6)
        }
    }

    @Test
    fun `unknown unit ids fall back to the first unit instead of crashing`() {
        assertEquals("m", UnitCategory.LENGTH.unit("nope").id)
        assertClose(1.0, UnitConverterEngine.convert(1.0, UnitCategory.LENGTH, "nope", "m"))
    }

    @Test
    fun `input parsing accepts a comma decimal and rejects junk`() {
        assertEquals(1.5, UnitConverterEngine.parseInput("1,5") ?: 0.0, 0.0)
        assertEquals(-2.25, UnitConverterEngine.parseInput(" -2.25 ") ?: 0.0, 0.0)
        assertNull(UnitConverterEngine.parseInput(""))
        assertNull(UnitConverterEngine.parseInput("abc"))
        assertNull(UnitConverterEngine.parseInput("Infinity"))
        assertNull(UnitConverterEngine.parseInput("NaN"))
    }

    @Test
    fun `formatting trims trailing zeros and avoids negative zero`() {
        assertEquals("2.54", UnitConverterEngine.format(2.54))
        assertEquals("1000", UnitConverterEngine.format(1000.0))
        assertEquals("0.333333", UnitConverterEngine.format(1.0 / 3.0))
        assertEquals("0", UnitConverterEngine.format(-0.0))
        assertEquals("0", UnitConverterEngine.format(1e-12))
        assertEquals("Error", UnitConverterEngine.format(Double.NaN))
    }
}
