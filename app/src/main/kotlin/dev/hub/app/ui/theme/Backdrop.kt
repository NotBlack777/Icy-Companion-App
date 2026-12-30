package dev.hub.app.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.hub.app.theme.EffectSpec
import dev.hub.app.theme.EffectTypes
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

internal const val TWO_PI = (2.0 * PI).toFloat()

/** Seconds for one full drift loop; slow enough that the glows seem almost still. */
internal const val BACKDROP_PERIOD_SECONDS = 42f

/** The backdrop redraws about 12 times a second; the rest of the time nothing runs. */
internal const val BACKDROP_TICK_MS = 83L

/** Moves the drift angle forward by [elapsedSeconds], wrapping around one full loop. */
internal fun advanceBackdropDrift(current: Float, elapsedSeconds: Float): Float =
    (current + elapsedSeconds.coerceAtLeast(0f) * TWO_PI / BACKDROP_PERIOD_SECONDS) % TWO_PI

/**
 * The ambient layer behind Hub's content. With no pack effects it draws the three slow palette
 * glows; when the active theme pack asks for background effects it draws those layers instead.
 *
 * Every layer is drawn on one Canvas and reads the clock inside the draw pass, so a tick
 * invalidates the canvas only and never recomposes the screen. The clock stops when the app is
 * not in front, when reduced motion is on, when battery saver is on, or when the off switch is
 * turned off; the canvas then keeps a still frame (or just the solid background when off).
 */
@Composable
fun HubBackdrop(
    enabled: Boolean,
    effects: List<EffectSpec> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scheme = MaterialTheme.colorScheme
    if (!enabled) {
        Box(modifier.fillMaxSize().background(scheme.background))
        return
    }

    var onScreen by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            onScreen = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // Re-read when Hub comes back to the front so a changed system setting is honoured at once.
    val reducedMotion = remember(onScreen) { isReducedMotion(context) }
    val batterySaver = remember(onScreen) { isBatterySaver(context) }
    val animate = effectMotionActive(
        enabled = enabled,
        onScreen = onScreen,
        reducedMotion = reducedMotion,
        batterySaver = batterySaver,
    )
    val layers = remember(effects) { effects.take(EffectTypes.MAX_LAYERS) }
    val clock = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(animate, layers) {
        if (!animate) return@LaunchedEffect
        var last = System.nanoTime()
        while (true) {
            delay(if (layers.isEmpty()) BACKDROP_TICK_MS else EFFECT_TICK_MS)
            val now = System.nanoTime()
            val elapsed = ((now - last) / 1_000_000_000f).coerceAtLeast(0f)
            last = now
            clock.floatValue = if (layers.isEmpty()) {
                advanceBackdropDrift(clock.floatValue, elapsed)
            } else {
                advanceEffectTime(clock.floatValue, elapsed)
            }
        }
    }

    val primaryGlow = scheme.primary.copy(alpha = 0.22f)
    val secondaryGlow = scheme.secondary.copy(alpha = 0.16f)
    val tertiaryGlow = scheme.tertiary.copy(alpha = 0.12f)
    val background = scheme.background
    val defaultEffectColor = scheme.primary

    Canvas(modifier.fillMaxSize()) {
        drawRect(background)

        val t = clock.floatValue
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        if (layers.isEmpty()) {
            drawAmbientGlows(t, w, h, primaryGlow, secondaryGlow, tertiaryGlow)
        } else {
            layers.forEach { effect ->
                drawEffectLayer(effect, t, w, h, defaultEffectColor)
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAmbientGlows(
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
