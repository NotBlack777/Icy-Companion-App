package dev.hub.app.data

import kotlin.math.roundToInt

/**
 * What the user picked in Settings -> Display -> Refresh rate.
 *
 * AUTO lets the system decide, a fixed value caps the display at (approximately) that many
 * frames per second, and MAX asks for the fastest mode the screen offers. Anything Hub cannot do
 * on the device is simply not offered; see [RefreshRates.options].
 */
enum class RefreshRateMode {
    AUTO, HZ60, HZ90, HZ120, MAX;

    companion object {
        fun fromId(id: String?): RefreshRateMode = entries.firstOrNull { it.name == id } ?: MAX
    }
}

/**
 * The rate Hub asks the window for right now: the open extension's own choice when it has one,
 * otherwise the global setting. Nothing open means the global setting.
 */
fun effectiveRefreshRate(
    global: RefreshRateMode,
    overrides: Map<String, RefreshRateMode>,
    openExtensionId: String?,
): RefreshRateMode = openExtensionId?.let { overrides[it] } ?: global

/** One display mode as reported by the platform: its id plus its refresh rate in Hz. */
data class DisplayMode(val id: Int, val hz: Float)

/**
 * Refresh-rate arithmetic, kept free of Android types so it can be unit tested on a plain JVM.
 * The activity turns the platform's [android.view.Display.Mode] list into [DisplayMode] values.
 */
object RefreshRates {

    /** Rates outside this window are treated as junk and never offered. */
    const val MIN_HZ = 24
    const val MAX_HZ = 240

    /** The fixed steps Settings offers. AUTO and MAX are always available. */
    val STANDARD_HZ = listOf(60, 90, 120)

    /**
     * The distinct rates the device supports, slowest first. Panels commonly report 59.94 or
     * 119.88 Hz, so the value is rounded: truncating would turn a 60 Hz panel into "59" and hide
     * the 60 Hz button.
     */
    fun supportedRates(modes: List<DisplayMode>): List<Int> = modes
        .map { it.hz.roundToInt() }
        .filter { it in MIN_HZ..MAX_HZ }
        .distinct()
        .sorted()

    /**
     * The buttons to draw: Auto, then every standard rate this screen actually reports, then Max.
     * A 60 Hz panel therefore shows Auto / 60 / Max instead of dead 90 and 120 buttons.
     */
    fun options(modes: List<DisplayMode>): List<RefreshRateMode> {
        val rates = supportedRates(modes)
        val fixed = STANDARD_HZ
            .filter { rate -> rates.any { it == rate } }
            .map { rate ->
                when (rate) {
                    60 -> RefreshRateMode.HZ60
                    90 -> RefreshRateMode.HZ90
                    else -> RefreshRateMode.HZ120
                }
            }
        return buildList {
            add(RefreshRateMode.AUTO)
            addAll(fixed)
            add(RefreshRateMode.MAX)
        }
    }

    /** The mode to hand to the window, or null for AUTO (leave the system's own choice alone). */
    fun pick(modes: List<DisplayMode>, mode: RefreshRateMode): DisplayMode? {
        if (modes.isEmpty()) return null
        return when (mode) {
            RefreshRateMode.AUTO -> null
            RefreshRateMode.MAX -> modes.maxByOrNull { it.hz }
            RefreshRateMode.HZ60 -> closest(modes, 60)
            RefreshRateMode.HZ90 -> closest(modes, 90)
            RefreshRateMode.HZ120 -> closest(modes, 120)
        }
    }

    /** Label used by the chips, e.g. "90 Hz", and "Max" / "Auto". */
    fun label(mode: RefreshRateMode, modes: List<DisplayMode>): String = when (mode) {
        RefreshRateMode.AUTO -> "Auto"
        RefreshRateMode.MAX -> modes.maxByOrNull { it.hz }?.let { "Max (${it.hz.roundToInt()} Hz)" } ?: "Max"
        RefreshRateMode.HZ60 -> "60 Hz"
        RefreshRateMode.HZ90 -> "90 Hz"
        RefreshRateMode.HZ120 -> "120 Hz"
    }

    /** The supported mode nearest to [target]. Equal distances prefer the faster mode. */
    private fun closest(modes: List<DisplayMode>, target: Int): DisplayMode? =
        modes.minWithOrNull(
            compareBy({ kotlin.math.abs(it.hz - target) }, { -it.hz }),
        )
}
