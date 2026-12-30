package dev.hub.app.ui.theme

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import dev.hub.app.theme.EffectSpec
import dev.hub.app.theme.EffectTypes
import dev.hub.app.theme.themeColor
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/** Effects redraw at about 30 frames a second. The loop stops completely when paused. */
internal const val EFFECT_TICK_MS = 33L

/** Time wraps after an hour so float positions never lose precision during a long session. */
internal const val EFFECT_PHASE_WRAP_SECONDS = 3600f

/**
 * True only when effect motion may run: the switch is on, the screen is in front, and neither
 * reduced motion nor battery saver asked for a still frame.
 */
internal fun effectMotionActive(
    enabled: Boolean,
    onScreen: Boolean,
    reducedMotion: Boolean,
    batterySaver: Boolean,
): Boolean = enabled && onScreen && !reducedMotion && !batterySaver

/** Advances effect time by [elapsedSeconds], ignoring negative time and wrapping at one hour. */
internal fun advanceEffectTime(current: Float, elapsedSeconds: Float): Float {
    val base = if (current.isNaN() || current < 0f) 0f else current
    val next = base + elapsedSeconds.coerceAtLeast(0f)
    return next % EFFECT_PHASE_WRAP_SECONDS
}

/** Number of particles for an effect: a fraction of [base], never above [EffectTypes.MAX_PARTICLES]. */
internal fun effectParticleCount(density: Float, base: Int): Int {
    val safeBase = base.coerceIn(0, EffectTypes.MAX_PARTICLES)
    val d = if (density.isNaN()) 0f else density.coerceIn(0f, 1f)
    return (safeBase * d).roundToInt().coerceIn(0, EffectTypes.MAX_PARTICLES)
}

/** Android's "Remove animations" / animator scale 0 is the system reduced-motion signal. */
internal fun isReducedMotion(context: Context): Boolean = try {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
} catch (_: Exception) {
    false
}

/** Battery saver freezes effect motion so Hub does not spend battery on decoration. */
internal fun isBatterySaver(context: Context): Boolean = try {
    (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
} catch (_: Exception) {
    false
}

/** Deterministic 0..1 from an index and a salt, so particles need no stored state. */
private fun hash01(index: Int, salt: Int): Float {
    var x = index * 374761393 + salt * 668265263
    x = (x xor (x ushr 13)) * 1274126177
    x = x xor (x ushr 16)
    return (x and 0x7FFFFFFF) / 2147483647f
}

private fun wrap01(value: Float): Float = value - floor(value)

private fun baseParticles(type: String): Int = when (type) {
    EffectTypes.SNOW -> 70
    EffectTypes.RAIN -> 80
    EffectTypes.STARS -> 64
    EffectTypes.PARTICLES -> 48
    EffectTypes.BUBBLES -> 32
    EffectTypes.MATRIX -> 30
    else -> 0
}

/**
 * Draws one background layer. [time] is in seconds; the layer's own speed scales it. Everything is
 * computed from the fixed time value, so the canvas can be redrawn without recomposing anything.
 */
internal fun DrawScope.drawEffectLayer(
    effect: EffectSpec,
    time: Float,
    width: Float,
    height: Float,
    defaultColor: Color,
) {
    val color = if (effect.color.isBlank()) defaultColor else themeColor(effect.color)
    val speed = effect.speed.coerceIn(0f, EffectTypes.SPEED_MAX)
    val opacity = effect.opacity.coerceIn(0f, 1f)
    if (opacity <= 0f) return
    val t = time * speed

    when (effect.type) {
        EffectTypes.GRADIENT -> drawEffectGradient(color, opacity, t, width, height)
        EffectTypes.AURORA -> drawEffectAurora(color, opacity, t, width, height)
        EffectTypes.PARTICLES -> drawEffectParticles(color, opacity, effect.density, t, width, height)
        EffectTypes.SNOW -> drawEffectSnow(color, opacity, effect.density, t, width, height)
        EffectTypes.RAIN -> drawEffectRain(color, opacity, effect.density, t, width, height)
        EffectTypes.STARS -> drawEffectStars(color, opacity, effect.density, t, width, height)
        EffectTypes.BUBBLES -> drawEffectBubbles(color, opacity, effect.density, t, width, height)
        EffectTypes.WAVES -> drawEffectWaves(color, opacity, t, width, height)
        EffectTypes.MATRIX -> drawEffectMatrix(color, opacity, effect.density, t, width, height)
        EffectTypes.GRID -> drawEffectGrid(color, opacity, t, width, height)
    }
}

private fun DrawScope.drawEffectGradient(color: Color, opacity: Float, t: Float, width: Float, height: Float) {
    val shift = sin(t * 0.25f) * 0.25f
    val brush = Brush.linearGradient(
        colors = listOf(
            color.copy(alpha = opacity),
            color.copy(alpha = opacity * 0.35f),
            Color.Transparent,
        ),
        start = Offset(width * (0.0f + shift), 0f),
        end = Offset(width * (1.0f + shift), height),
    )
    drawRect(brush)
}

private fun DrawScope.drawEffectAurora(color: Color, opacity: Float, t: Float, width: Float, height: Float) {
    val radius = size.maxDimension * 0.62f
    for (i in 0 until 3) {
        val phase = t * (0.18f + i * 0.04f) + i * (TWO_PI / 3f)
        val center = Offset(
            x = width * (0.30f + 0.28f * i + 0.10f * sin(phase)),
            y = height * (0.12f + 0.30f * i + 0.08f * cos(phase * 0.8f)),
        )
        val glow = color.copy(alpha = opacity * (0.75f - i * 0.15f))
        drawCircle(
            brush = Brush.radialGradient(listOf(glow, Color.Transparent), center = center, radius = radius * (0.9f - i * 0.1f)),
            radius = radius * (0.9f - i * 0.1f),
            center = center,
        )
    }
}

private fun DrawScope.drawEffectParticles(color: Color, opacity: Float, density: Float, t: Float, width: Float, height: Float) {
    val count = effectParticleCount(density, baseParticles(EffectTypes.PARTICLES))
    for (i in 0 until count) {
        val speed = 0.02f + 0.05f * hash01(i, 2)
        val y = wrap01(hash01(i, 1) - t * speed) * height
        val x = wrap01(hash01(i, 3) + 0.04f * sin(t * 0.6f + i)) * width
        val radius = (1.5f + 3f * hash01(i, 4)) * (0.7f + density * 0.6f)
        val alpha = opacity * (0.35f + 0.65f * hash01(i, 5))
        drawCircle(color = color.copy(alpha = alpha), radius = radius, center = Offset(x, y))
    }
}

private fun DrawScope.drawEffectSnow(color: Color, opacity: Float, density: Float, t: Float, width: Float, height: Float) {
    val count = effectParticleCount(density, baseParticles(EffectTypes.SNOW))
    for (i in 0 until count) {
        val fall = 0.035f + 0.055f * hash01(i, 2)
        val y = wrap01(hash01(i, 1) + t * fall) * height
        val sway = sin(t * 0.7f + hash01(i, 6) * TWO_PI) * 16f
        val x = wrap01(hash01(i, 3)) * width + sway
        val radius = 1.8f + 3.2f * hash01(i, 4)
        val alpha = opacity * (0.45f + 0.55f * hash01(i, 5))
        drawCircle(color = color.copy(alpha = alpha), radius = radius, center = Offset(x, y))
    }
}

private fun DrawScope.drawEffectRain(color: Color, opacity: Float, density: Float, t: Float, width: Float, height: Float) {
    val count = effectParticleCount(density, baseParticles(EffectTypes.RAIN))
    for (i in 0 until count) {
        val fall = 0.55f + 0.75f * hash01(i, 2)
        val y = wrap01(hash01(i, 1) + t * fall) * (height + 40f) - 40f
        val x = hash01(i, 3) * width
        val length = 12f + 22f * hash01(i, 4)
        val alpha = opacity * (0.35f + 0.55f * hash01(i, 5))
        drawLine(
            color = color.copy(alpha = alpha),
            start = Offset(x, y),
            end = Offset(x - length * 0.18f, y + length),
            strokeWidth = 1.4f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawEffectStars(color: Color, opacity: Float, density: Float, t: Float, width: Float, height: Float) {
    val count = effectParticleCount(density, baseParticles(EffectTypes.STARS))
    for (i in 0 until count) {
        val twinkle = 0.45f + 0.55f * (0.5f + 0.5f * sin(t * (0.8f + hash01(i, 2)) + hash01(i, 6) * TWO_PI))
        val x = hash01(i, 3) * width
        val y = hash01(i, 1) * height
        val radius = 0.9f + 1.8f * hash01(i, 4)
        drawCircle(color = color.copy(alpha = opacity * twinkle), radius = radius, center = Offset(x, y))
    }
}

private fun DrawScope.drawEffectBubbles(color: Color, opacity: Float, density: Float, t: Float, width: Float, height: Float) {
    val count = effectParticleCount(density, baseParticles(EffectTypes.BUBBLES))
    for (i in 0 until count) {
        val rise = 0.03f + 0.05f * hash01(i, 2)
        val y = height - wrap01(hash01(i, 1) + t * rise) * (height + 60f) + 30f
        val sway = sin(t * 0.9f + hash01(i, 6) * TWO_PI) * 14f
        val x = wrap01(hash01(i, 3)) * width + sway
        val radius = 4f + 12f * hash01(i, 4)
        val alpha = opacity * (0.35f + 0.5f * hash01(i, 5))
        drawCircle(
            color = color.copy(alpha = alpha),
            radius = radius,
            center = Offset(x, y),
            style = Stroke(width = 1.6f),
        )
    }
}

private fun DrawScope.drawEffectWaves(color: Color, opacity: Float, t: Float, width: Float, height: Float) {
    for (band in 0 until 3) {
        val baseY = height * (0.72f + band * 0.075f)
        val amplitude = height * (0.025f + band * 0.008f)
        val wavelength = width * (0.55f + band * 0.12f)
        val phase = t * (0.55f + band * 0.18f) + band * 1.4f
        val path = Path()
        path.moveTo(0f, height)
        var x = 0f
        while (x <= width) {
            val y = baseY + sin(x / wavelength * TWO_PI + phase) * amplitude
            path.lineTo(x, y)
            x += 12f
        }
        path.lineTo(width, height)
        path.close()
        drawPath(path, color = color.copy(alpha = opacity * (0.5f - band * 0.1f)))
    }
}

private fun DrawScope.drawEffectMatrix(color: Color, opacity: Float, density: Float, t: Float, width: Float, height: Float) {
    val count = effectParticleCount(density, baseParticles(EffectTypes.MATRIX))
    if (count <= 0 || width <= 0f) return
    val columnSpacing = width / count
    val blockHeight = 12f
    for (i in 0 until count) {
        val x = i * columnSpacing + columnSpacing * 0.5f
        val fall = 0.12f + 0.28f * hash01(i, 2)
        val head = wrap01(hash01(i, 1) + t * fall)
        for (tail in 0 until 6) {
            val y = wrap01(head - tail * 0.035f) * height
            val alpha = opacity * (1f - tail / 6f)
            drawRect(
                color = color.copy(alpha = alpha.coerceIn(0f, 1f)),
                topLeft = Offset(x, y),
                size = Size(columnSpacing * 0.32f, blockHeight),
            )
        }
    }
}

private fun DrawScope.drawEffectGrid(color: Color, opacity: Float, t: Float, width: Float, height: Float) {
    val spacing = 44f
    val verticalShift = wrap01(t * 0.08f) * spacing
    val horizontalShift = wrap01(t * 0.04f) * spacing
    val lineColor = color.copy(alpha = opacity * 0.45f)
    var x = horizontalShift
    while (x <= width) {
        drawLine(lineColor, Offset(x, 0f), Offset(x, height), strokeWidth = 1f)
        x += spacing
    }
    var y = verticalShift
    while (y <= height) {
        drawLine(lineColor, Offset(0f, y), Offset(width, y), strokeWidth = 1f)
        y += spacing
    }
}

/** Keeps the old ambient glow drawing available for built-in palettes without pack effects. */
private fun DrawScope.drawAmbientGlows(
    angle: Float,
    width: Float,
    height: Float,
    primaryGlow: Color,
    secondaryGlow: Color,
    tertiaryGlow: Color,
) {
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
