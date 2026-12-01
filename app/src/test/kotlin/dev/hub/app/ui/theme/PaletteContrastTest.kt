package dev.hub.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import dev.hub.app.data.HubPalette
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * WCAG contrast for text drawn with each theme color on its paired container, in all four palettes
 * and both light and dark. 4.5:1 is the AA level for normal text; Hub's body text is small, so
 * every pair below has to clear it.
 */
class PaletteContrastTest {

    private fun linear(channel: Float): Double =
        if (channel <= 0.03928f) channel / 12.92 else ((channel + 0.055) / 1.055).toDouble().pow(2.4)

    private fun luminance(color: Color): Double =
        0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)

    private fun ratio(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun pairs(scheme: ColorScheme): List<Triple<String, Color, Color>> = listOf(
        Triple("onBackground/background", scheme.onBackground, scheme.background),
        Triple("onSurface/surface", scheme.onSurface, scheme.surface),
        Triple("onSurfaceVariant/surface", scheme.onSurfaceVariant, scheme.surface),
        Triple("onSurfaceVariant/surfaceVariant", scheme.onSurfaceVariant, scheme.surfaceVariant),
        Triple("onPrimary/primary", scheme.onPrimary, scheme.primary),
        Triple("onPrimaryContainer/primaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer),
        Triple("onSecondaryContainer/secondaryContainer", scheme.onSecondaryContainer, scheme.secondaryContainer),
        Triple("onTertiary/tertiary", scheme.onTertiary, scheme.tertiary),
        Triple("error/surface", scheme.error, scheme.surface),
        Triple("onErrorContainer/errorContainer", scheme.onErrorContainer, scheme.errorContainer),
    )

    @Test
    fun `every palette has readable text in light and dark`() {
        val failures = mutableListOf<String>()
        HubPalette.entries.forEach { palette ->
            listOf(true, false).forEach { dark ->
                val mode = if (dark) "dark" else "light"
                pairs(hubColorScheme(palette, dark)).forEach { (name, text, container) ->
                    val value = ratio(text, container)
                    if (value < 4.5) {
                        failures += "$palette $mode $name is ${
                            "%.2f".format(value)
                        }:1, needs 4.5:1"
                    }
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `the home card text colour matches the surface it sits on`() {
        // The card uses the surface with alpha over the background; the surface itself is what the
        // text sits on as far as contrast is concerned.
        HubPalette.entries.forEach { palette ->
            listOf(true, false).forEach { dark ->
                val scheme = hubColorScheme(palette, dark)
                assertTrue(
                    "$palette (${if (dark) "dark" else "light"}) card name is too dim",
                    ratio(scheme.onSurface, scheme.surface) >= 4.5,
                )
            }
        }
    }
}
