package dev.hub.extensions.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorEngineTest {

    private fun type(vararg keys: String): CalculatorState {
        var state = CalculatorState()
        for (key in keys) state = pressKey(state, key)
        return state
    }

    @Test
    fun `addition works through the on-screen keys`() {
        val state = type("2", "+", "3", "=")
        assertEquals("5", state.display)
        assertTrue(state.expression.isEmpty())
    }

    @Test
    fun `digit keys build a number and zero does not repeat`() {
        val state = type("0", "0", "7", "1", ".")
        assertEquals("71.", state.display)
        assertEquals("71", type("0", "7", "1").display)
        assertEquals("0", CalculatorEngine.backspace(type("0", "7")).display)
    }

    @Test
    fun `chained operators evaluate left to right`() {
        // 2 + 3 = 5, then × 4 = 20 on a standard immediate calculator.
        assertEquals("20", type("2", "+", "3", "×", "4", "=").display)
        assertEquals("7", type("1", "0", "−", "3", "=").display)
        assertEquals("12", type("3", "×", "4", "=").display)
        assertEquals("4", type("8", "÷", "2", "=").display)
    }

    @Test
    fun `decimals and sign flip work`() {
        assertEquals("2.5", type("1", ".", "5", "+", "1", "=").display)
        assertEquals("-5", type("5", "±").display)
        assertEquals("5", type("5", "±", "±").display)
    }

    @Test
    fun `percent uses the pending operator`() {
        assertEquals("220", type("2", "0", "0", "+", "1", "0", "%", "=").display)
        assertEquals("20", type("2", "0", "0", "×", "1", "0", "%", "=").display)
        assertEquals("0.5", type("5", "0", "%").display)
    }

    @Test
    fun `equals repeats the last operation`() {
        assertEquals("8", type("5", "+", "3", "=").display)
        assertEquals("11", type("5", "+", "3", "=", "=").display)
        assertEquals("14", type("5", "+", "3", "=", "=", "=").display)
    }

    @Test
    fun `divide by zero shows an error and the next digit starts fresh`() {
        val error = type("5", "÷", "0", "=")
        assertEquals("Error", error.display)
        assertTrue(error.error)
        val recovered = pressKey(error, "7")
        assertEquals("7", recovered.display)
        assertFalse(recovered.error)
    }

    @Test
    fun `pressing two operators swaps the pending one`() {
        assertEquals("6", type("2", "+", "×", "3", "=").display)
    }

    @Test
    fun `backspace removes one character and clear resets everything`() {
        assertEquals("12", type("1", "2", "3", "⌫").display)
        assertEquals("0", type("1", "2", "C").display)
        assertEquals("0", CalculatorEngine.backspace(type("9", "⌫")).display)
    }

    @Test
    fun `input is capped at twelve digits and formatting stays short`() {
        val long = type("1", "1", "1", "1", "1", "1", "1", "1", "1", "1", "1", "1", "9")
        assertEquals(12, long.display.count { it.isDigit() })
        assertEquals("0.333333333333", CalculatorEngine.formatNumber(1.0 / 3.0))
        assertEquals("0", CalculatorEngine.formatNumber(-0.0))
        assertEquals("Error", CalculatorEngine.formatNumber(Double.NaN))
        assertEquals("1000000", CalculatorEngine.formatNumber(1e6))
    }
}
