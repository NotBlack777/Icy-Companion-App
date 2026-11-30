package dev.hub.app.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TWO_PI = (2.0 * PI).toFloat()

/**
 * The ambient layer behind Hub's content: a solid background, plus three very slow, low-contrast
 * color glows that drift with the selected palette. It reads the animation state inside the draw
 * pass, so a frame invalidates the canvas only instead of recomposing the screen.
 */
@Composable
fun HubBackdrop(enabled: Boolean, modifier: Modifier = Modifier) {
    if (!enabled) {
        Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }

    val scheme = MaterialTheme.colorScheme
    // The full-screen glows are the most expensive thing Hub draws, so they move at ~12 updates a
    // second instead of every frame. A 42 second drift looks identical either way, and the savings
    // go to scrolling and animations.
    val drift = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        var pending = 0f
        while (true) {
            val now = withFrameNanos { it }
            pending += (now - last) / 1_000_000_000f
            last = now
            if (pending >= 1f / 12f) {
                drift.floatValue = (drift.floatValue + pending * TWO_PI / 42f) % TWO_PI
                pending = 0f
            }
        }
    }

    val primaryGlow = scheme.primary.copy(alpha = 0.22f)
    val secondaryGlow = scheme.secondary.copy(alpha = 0.16f)
    val tertiaryGlow = scheme.tertiary.copy(alpha = 0.12f)
    val background = scheme.background

    Canvas(modifier.fillMaxSize()) {
        drawRect(background)

        val angle = drift.floatValue
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        val radius = size.maxDimension * 0.62f
        val top = Offset(
            x = width * (0.16f + 0.09f * sin(angle)),
            y = height * (0.10f + 0.05f * cos(angle)),
        )
        val side = Offset(
            x = width * (0.88f + 0.06f * cos(angle * 0.7f)),
            y = height * (0.34f + 0.08f * sin(angle * 0.8f)),
        )
        val bottom = Offset(
            x = width * (0.46f + 0.10f * sin(angle * 0.5f)),
            y = height * (0.94f + 0.04f * cos(angle * 0.6f)),
        )

        drawCircle(
            brush = Brush.radialGradient(listOf(primaryGlow, Color.Transparent), center = top, radius = radius),
            radius = radius,
            center = top,
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(secondaryGlow, Color.Transparent), center = side, radius = radius * 0.9f),
            radius = radius * 0.9f,
            center = side,
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(tertiaryGlow, Color.Transparent), center = bottom, radius = radius * 0.8f),
            radius = radius * 0.8f,
            center = bottom,
        )
    }
}
