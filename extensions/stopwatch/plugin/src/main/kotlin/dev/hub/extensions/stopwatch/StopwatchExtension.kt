package dev.hub.extensions.stopwatch

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.hub.sdk.HubContext
import dev.hub.sdk.HubExtension
import kotlinx.coroutines.delay

/**
 * A stopwatch with laps and a countdown timer with presets. It asks for no permissions and works
 * fully offline. The ticking coroutine runs only while a clock is running and the extension is in
 * front; elapsed time comes from the monotonic clock, so pausing or leaving Hub never drifts.
 */
class StopwatchExtension : HubExtension {

    private lateinit var hub: HubContext
    private var active by mutableStateOf(true)

    override fun onCreate(ctx: HubContext) {
        hub = ctx
    }

    override fun onPause() {
        active = false
    }

    override fun onResume() {
        active = true
    }

    override fun onDestroy() {
        active = false
    }

    @Composable
    override fun Content() {
        StopwatchScreen(hub, active)
    }
}

@Composable
private fun StopwatchScreen(hub: HubContext, active: Boolean) {
    val colors = MaterialTheme.colorScheme
    // Spacing comes from Hub's active theme snapshot, so a theme pack's spacing scale applies.
    val theme = hub.theme
    val gap = theme.spacing.medium.dp
    val pad = theme.spacing.large.dp
    val smallGap = theme.spacing.small.dp

    var mode by remember { mutableIntStateOf(0) }
    var stopwatch by remember { mutableStateOf(StopwatchState()) }
    var countdown by remember { mutableStateOf(CountdownState()) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

    val ticking = active && (stopwatch.running || countdown.running)
    LaunchedEffect(ticking) {
        if (!ticking) return@LaunchedEffect
        while (true) {
            val time = SystemClock.elapsedRealtime()
            now = time
            if (countdown.running) countdown = countdown.tick(time)
            delay(33)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(pad),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(smallGap),
        ) {
            FilterChip(
                selected = mode == 0,
                onClick = { mode = 0 },
                shape = MaterialTheme.shapes.small,
                label = { Text("Stopwatch") },
            )
            FilterChip(
                selected = mode == 1,
                onClick = { mode = 1 },
                shape = MaterialTheme.shapes.small,
                label = { Text("Timer") },
            )
        }

        if (mode == 0) {
            StopwatchPanel(
                state = stopwatch,
                now = now,
                gap = gap,
                onChange = { stopwatch = it; now = SystemClock.elapsedRealtime() },
            )
        } else {
            TimerPanel(
                state = countdown,
                now = now,
                gap = gap,
                onChange = { countdown = it; now = SystemClock.elapsedRealtime() },
            )
        }
    }
}

@Composable
private fun ColumnScope.StopwatchPanel(
    state: StopwatchState,
    now: Long,
    gap: androidx.compose.ui.unit.Dp,
    onChange: (StopwatchState) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val smallGap = gap / 2
    val elapsed = state.elapsedMs(now)

    Text(
        text = formatStopwatch(elapsed),
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.displayMedium.copy(fontFamily = FontFamily.Monospace),
        fontWeight = FontWeight.Medium,
        color = colors.onBackground,
        textAlign = TextAlign.Center,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(smallGap),
    ) {
        Button(
            onClick = {
                val time = SystemClock.elapsedRealtime()
                onChange(if (state.running) state.pause(time) else state.start(time))
            },
            modifier = Modifier.weight(1f),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(if (state.running) "Pause" else "Start")
        }
        OutlinedButton(
            onClick = { onChange(state.lap(SystemClock.elapsedRealtime())) },
            modifier = Modifier.weight(1f),
            enabled = elapsed > 0L,
            shape = MaterialTheme.shapes.medium,
        ) {
            Text("Lap")
        }
        OutlinedButton(
            onClick = { onChange(state.reset()) },
            modifier = Modifier.weight(1f),
            enabled = elapsed > 0L || state.laps.isNotEmpty(),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text("Reset")
        }
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        verticalArrangement = Arrangement.spacedBy(smallGap),
    ) {
        itemsIndexed(state.laps.indices.reversed().toList()) { _, index ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Lap ${index + 1}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "+${formatStopwatch(lapSplitMs(state.laps, index))}",
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                    color = colors.primary,
                )
                Spacer(Modifier.width(smallGap))
                Text(
                    text = formatStopwatch(state.laps[index]),
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                    color = colors.onBackground,
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.TimerPanel(
    state: CountdownState,
    now: Long,
    gap: androidx.compose.ui.unit.Dp,
    onChange: (CountdownState) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val smallGap = gap / 2
    val remaining = state.remainingMs(now)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(smallGap),
    ) {
        TIMER_PRESETS_MS.forEach { preset ->
            FilterChip(
                selected = state.totalMs == preset,
                onClick = {
                    if (!state.running) onChange(state.reset(preset))
                },
                enabled = !state.running,
                shape = MaterialTheme.shapes.small,
                label = { Text(formatTimerLabel(preset)) },
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(smallGap),
    ) {
        OutlinedButton(
            onClick = { onChange(state.reset(adjustTimerTotal(state.totalMs, -TIMER_STEP_MS))) },
            modifier = Modifier.weight(1f),
            enabled = !state.running && state.totalMs > MIN_TIMER_MS,
            shape = MaterialTheme.shapes.medium,
        ) {
            Text("−30 s")
        }
        OutlinedButton(
            onClick = { onChange(state.reset(adjustTimerTotal(state.totalMs, TIMER_STEP_MS))) },
            modifier = Modifier.weight(1f),
            enabled = !state.running && state.totalMs < MAX_TIMER_MS,
            shape = MaterialTheme.shapes.medium,
        ) {
            Text("+30 s")
        }
    }

    Text(
        text = formatCountdown(remaining),
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.displayMedium.copy(fontFamily = FontFamily.Monospace),
        fontWeight = FontWeight.Medium,
        color = if (state.finished) colors.error else colors.onBackground,
        textAlign = TextAlign.Center,
    )
    if (state.finished) {
        Text(
            text = "Time's up!",
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.error,
            textAlign = TextAlign.Center,
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(smallGap),
    ) {
        Button(
            onClick = {
                val time = SystemClock.elapsedRealtime()
                onChange(if (state.running) state.pause(time) else state.start(time))
            },
            modifier = Modifier.weight(1f),
            enabled = !state.finished && remaining > 0L,
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(if (state.running) "Pause" else if (remaining < state.totalMs) "Resume" else "Start")
        }
        OutlinedButton(
            onClick = { onChange(state.reset(state.totalMs)) },
            modifier = Modifier.weight(1f),
            enabled = state.running || state.finished || remaining < state.totalMs,
            shape = MaterialTheme.shapes.medium,
        ) {
            Text("Reset")
        }
    }
}
