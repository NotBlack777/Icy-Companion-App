package dev.hub.extensions.unitconverter

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs

/**
 * One unit in a category. Every unit converts to the category's base unit with
 * `value * factor + offset` and back with `(value - offset) / factor`. Temperature uses the offset
 * for its scales; length, weight and volume use only the factor.
 */
data class UnitDef(
    val id: String,
    val label: String,
    val symbol: String,
    val factor: Double,
    val offset: Double = 0.0,
) {
    fun toBase(value: Double): Double = value * factor + offset
    fun fromBase(value: Double): Double = (value - offset) / factor
}

enum class UnitCategory(val label: String, val units: List<UnitDef>) {
    LENGTH(
        label = "Length",
        units = listOf(
            UnitDef("m", "Meter", "m", 1.0),
            UnitDef("km", "Kilometer", "km", 1000.0),
            UnitDef("cm", "Centimeter", "cm", 0.01),
            UnitDef("mm", "Millimeter", "mm", 0.001),
            UnitDef("mi", "Mile", "mi", 1609.344),
            UnitDef("yd", "Yard", "yd", 0.9144),
            UnitDef("ft", "Foot", "ft", 0.3048),
            UnitDef("in", "Inch", "in", 0.0254),
        ),
    ),
    WEIGHT(
        label = "Weight",
        units = listOf(
            UnitDef("kg", "Kilogram", "kg", 1.0),
            UnitDef("g", "Gram", "g", 0.001),
            UnitDef("mg", "Milligram", "mg", 1e-6),
            UnitDef("lb", "Pound", "lb", 0.45359237),
            UnitDef("oz", "Ounce", "oz", 0.028349523125),
            UnitDef("st", "Stone", "st", 6.35029318),
        ),
    ),
    TEMPERATURE(
        label = "Temperature",
        units = listOf(
            UnitDef("c", "Celsius", "°C", 1.0, 0.0),
            UnitDef("f", "Fahrenheit", "°F", 5.0 / 9.0, -160.0 / 9.0),
            UnitDef("k", "Kelvin", "K", 1.0, -273.15),
        ),
    ),
    VOLUME(
        label = "Volume",
        units = listOf(
            UnitDef("l", "Liter", "L", 1.0),
            UnitDef("ml", "Milliliter", "mL", 0.001),
            UnitDef("m3", "Cubic meter", "m³", 1000.0),
            UnitDef("gal", "US gallon", "gal", 3.785411784),
            UnitDef("qt", "US quart", "qt", 0.946352946),
            UnitDef("pt", "US pint", "pt", 0.473176473),
            UnitDef("cup", "US cup", "cup", 0.2365882365),
            UnitDef("foz", "US fl oz", "fl oz", 0.0295735295625),
        ),
    ),
    ;

    fun unit(id: String): UnitDef = units.firstOrNull { it.id == id } ?: units.first()
}

/** Pure conversion math, so every unit and temperature formula is covered by JVM unit tests. */
object UnitConverterEngine {

    fun convert(value: Double, from: UnitDef, to: UnitDef): Double = to.fromBase(from.toBase(value))

    fun convert(value: Double, category: UnitCategory, fromId: String, toId: String): Double =
        convert(value, category.unit(fromId), category.unit(toId))

    /** Reads a typed number, accepting a comma as the decimal separator. Null when it is not a number. */
    fun parseInput(text: String): Double? =
        text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

    /** Up to 6 decimal places, trailing zeros removed, no negative zero. */
    fun format(value: Double): String {
        if (!value.isFinite()) return "Error"
        if (value == 0.0) return "0"
        val magnitude = abs(value)
        if (magnitude < 1e-9) return "0"
        if (magnitude >= 1e12) {
            return String.format(Locale.US, "%.6e", value)
        }
        val rounded = BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros()
        val plain = rounded.toPlainString()
        return if (plain == "-0") "0" else plain
    }
}
