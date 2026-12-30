package dev.hub.extensions.calculator

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs

/** Everything the calculator screen shows. Immutable so a key press is one pure state change. */
data class CalculatorState(
    val display: String = "0",
    val accumulator: Double? = null,
    val pending: Char? = null,
    /** True when the next digit starts a new number (after an operator, equals or clear). */
    val fresh: Boolean = true,
    val error: Boolean = false,
    val lastOperator: Char? = null,
    val lastOperand: Double? = null,
) {
    /** The small line above the display with the pending operation, or blank. */
    val expression: String
        get() = when {
            error -> ""
            pending != null && accumulator != null -> "${CalculatorEngine.formatNumber(accumulator)} $pending"
            else -> ""
        }
}

/**
 * Calculator arithmetic without any Android types, so every rule is covered by JVM unit tests.
 * Operators are the plain characters '+', '-', '*' and '/'.
 */
object CalculatorEngine {

    const val MAX_DIGITS = 12

    fun digit(state: CalculatorState, digit: Char): CalculatorState {
        require(digit in '0'..'9') { "not a digit: $digit" }
        val base = if (state.error) CalculatorState() else state
        if (base.fresh) {
            return base.copy(
                display = digit.toString(),
                fresh = false,
                lastOperator = null,
                lastOperand = null,
            )
        }
        if (base.display.count { it.isDigit() } >= MAX_DIGITS) return base
        val next = if (base.display == "0") digit.toString() else base.display + digit
        return base.copy(display = next)
    }

    fun dot(state: CalculatorState): CalculatorState {
        val base = if (state.error) CalculatorState() else state
        if (base.fresh) {
            return base.copy(display = "0.", fresh = false, lastOperator = null, lastOperand = null)
        }
        if (base.display.contains('.')) return base
        return base.copy(display = base.display + ".")
    }

    fun operator(state: CalculatorState, op: Char): CalculatorState {
        if (state.error || op !in "+-*/") return state
        val current = state.display.toDoubleOrNull() ?: return state
        // Pressing two operators in a row only swaps the pending operator.
        if (state.pending != null && state.fresh) {
            return state.copy(pending = op)
        }
        if (state.pending != null && state.accumulator != null) {
            val result = apply(state.accumulator, state.pending, current) ?: return errorState()
            return state.copy(
                display = formatNumber(result),
                accumulator = result,
                pending = op,
                fresh = true,
                lastOperator = null,
                lastOperand = null,
            )
        }
        return state.copy(
            accumulator = current,
            pending = op,
            fresh = true,
            lastOperator = null,
            lastOperand = null,
        )
    }

    fun equals(state: CalculatorState): CalculatorState {
        if (state.error) return state
        val current = state.display.toDoubleOrNull() ?: return state
        val pending = state.pending
        if (pending != null) {
            val left = state.accumulator ?: 0.0
            val result = apply(left, pending, current) ?: return errorState()
            return state.copy(
                display = formatNumber(result),
                accumulator = result,
                pending = null,
                fresh = true,
                lastOperator = pending,
                lastOperand = current,
            )
        }
        val lastOp = state.lastOperator
        val lastOperand = state.lastOperand
        if (lastOp != null && lastOperand != null) {
            val result = apply(current, lastOp, lastOperand) ?: return errorState()
            return state.copy(
                display = formatNumber(result),
                accumulator = result,
                fresh = true,
                lastOperator = lastOp,
                lastOperand = lastOperand,
            )
        }
        return state.copy(fresh = true)
    }

    fun clear(): CalculatorState = CalculatorState()

    fun backspace(state: CalculatorState): CalculatorState {
        if (state.error) return CalculatorState()
        if (state.fresh) return state
        val trimmed = state.display.dropLast(1)
        val empty = trimmed.isEmpty() || trimmed == "-"
        return state.copy(display = if (empty) "0" else trimmed, fresh = empty)
    }

    fun percent(state: CalculatorState): CalculatorState {
        if (state.error) return state
        val current = state.display.toDoubleOrNull() ?: return state
        val value = if ((state.pending == '+' || state.pending == '-') && state.accumulator != null) {
            state.accumulator * current / 100.0
        } else {
            current / 100.0
        }
        return state.copy(display = formatNumber(value), fresh = false, lastOperator = null, lastOperand = null)
    }

    fun toggleSign(state: CalculatorState): CalculatorState {
        if (state.error || state.display == "0" || state.display == "0.") return state
        val next = if (state.display.startsWith("-")) state.display.drop(1) else "-" + state.display
        return state.copy(display = next)
    }

    /** Returns null when the operation is not valid (divide by zero), which becomes an error state. */
    fun apply(left: Double, op: Char, right: Double): Double? = when (op) {
        '+' -> left + right
        '-' -> left - right
        '*' -> left * right
        '/' -> if (right == 0.0) null else left / right
        else -> null
    }

    /** Short human number: whole numbers stay whole, fractions keep at most 12 digits. */
    fun formatNumber(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "Error"
        if (value == 0.0) return "0"
        val rounded = BigDecimal.valueOf(value).round(MathContext(12, RoundingMode.HALF_UP)).stripTrailingZeros()
        val plain = rounded.toPlainString()
        if (abs(value) < 1e12 && plain.length <= 16) return plain
        return String.format(Locale.US, "%.6e", value)
    }

    private fun errorState(): CalculatorState = CalculatorState(display = "Error", error = true)
}
