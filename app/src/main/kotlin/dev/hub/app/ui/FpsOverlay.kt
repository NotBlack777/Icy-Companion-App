package dev.hub.app.ui

import dev.hub.app.ui.theme.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A small frames-per-second pill for checking the refresh rate work.
 *
 * It counts real display frames with [withFrameNanos], so it reports what the screen actually
 * drew, not a guess. The counter is updated twice a second: the number is stable enough to read
 * and the overlay itself costs almost nothing.
 */
@Composable
fun FpsOverlay(modifier: Modifier = Modifier) {
    var fps by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        var frames = 0
        var windowStart = 0L
        while (true) {
            withFrameNanos { now ->
                if (windowStart == 0L) windowStart = now
                frames++
                val elapsed = now - windowStart
                if (elapsed >= NANOS_PER_HALF_SECOND) {
                    fps = ((frames.toLong() * NANOS_PER_SECOND) / elapsed).toInt()
                    frames = 0
                    windowStart = now
                }
            }
        }
    }

    Text(
        text = "$fps fps",
        fontSize = hubSp(11),
        fontWeight = FontWeight.SemiBold,
        fontFamily = FontFamily.Monospace,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .background(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                shape = RoundedCornerShape(50),
            )
            .border(
                width = hubDp(1),
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(50),
            )
            .padding(horizontal = hubDp(8), vertical = hubDp(3)),
    )
}

private const val NANOS_PER_SECOND = 1_000_000_000L
private const val NANOS_PER_HALF_SECOND = NANOS_PER_SECOND / 2
