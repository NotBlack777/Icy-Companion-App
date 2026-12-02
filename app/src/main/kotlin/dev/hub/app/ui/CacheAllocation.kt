package dev.hub.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hub.app.data.CacheLimits
import kotlin.math.roundToInt

/** Number of intermediate slider stops, so the slider lands on whole 16 MB steps. */
private const val SLIDER_STEPS = (CacheLimits.MAX_MB - CacheLimits.MIN_MB) / CacheLimits.STEP_MB

/**
 * The cache limit control, styled like a game launcher's memory slider: a slider on the left, a
 * rounded stepper box on the right with a left arrow, the value, and a right arrow.
 *
 * The value shown is always the value that will be saved. Dragging the slider only writes the
 * setting when the finger lifts (so a drag is one save instead of one save per pixel), the arrows
 * save immediately, and tapping the number opens a small keyboard field that is clamped to the
 * allowed range. When [enabled] is false (Auto is on) the whole control is dimmed and inert.
 */
@Composable
fun MemoryAllocation(
    enabled: Boolean,
    limitMb: Int,
    usedBytes: Long,
    modifier: Modifier = Modifier,
    onCommit: (Int) -> Unit,
) {
    var value by remember { mutableIntStateOf(limitMb) }
    // Anything saved elsewhere (Auto being turned on, a restore) wins over the local value.
    LaunchedEffect(limitMb) { value = limitMb }

    Column(modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Memory allocation", fontSize = 14.sp)
            Spacer(Modifier.weight(1f))
            Text(
                text = if (enabled) "you set it" else "automatic",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(4.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = value.toFloat(),
                onValueChange = { raw -> value = CacheLimits.snapMb(raw.roundToInt()) },
                onValueChangeFinished = { onCommit(value) },
                valueRange = CacheLimits.MIN_MB.toFloat()..CacheLimits.MAX_MB.toFloat(),
                steps = SLIDER_STEPS,
                enabled = enabled,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                    // The locked state uses one flat neutral so it reads as "off", not broken.
                    disabledThumbColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                    disabledActiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.20f),
                    disabledInactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                ),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            Stepper(
                enabled = enabled,
                value = value,
                onStep = { direction ->
                    val next = CacheLimits.stepMb(value, direction)
                    if (next != value) {
                        value = next
                        onCommit(next)
                    }
                },
                onType = { typed ->
                    // Typing is clamped, not snapped: 100 stays 100 so the number never changes
                    // under the finger.
                    val next = CacheLimits.clampMb(typed)
                    value = next
                    onCommit(next)
                },
            )
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = "${CacheLimits.MIN_MB} to ${CacheLimits.MAX_MB} MB in ${CacheLimits.STEP_MB} MB steps. " +
                "Tap the number to type it.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(12.dp))
        UsageBar(usedBytes = usedBytes, limitMb = limitMb)
    }
}

/** The rounded box holding the arrows and the value. */
@Composable
private fun Stepper(
    enabled: Boolean,
    value: Int,
    onStep: (Int) -> Unit,
    onType: (Int) -> Unit,
) {
    var typing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var hadFocus by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .height(48.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (enabled) 1f else 0.5f), shape)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArrowButton(
            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            description = "Decrease by ${CacheLimits.STEP_MB} MB",
            enabled = enabled,
        ) { onStep(-1) }

        Box(
            modifier = Modifier
                .widthIn(min = 60.dp)
                .height(48.dp)
                .clickable(enabled = enabled) {
                    draft = value.toString()
                    typing = true
                },
            contentAlignment = Alignment.Center,
        ) {
            if (typing) {
                BasicTextField(
                    value = draft,
                    onValueChange = { raw -> draft = raw.filter { it.isDigit() }.take(3) },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = {
                        draft.toIntOrNull()?.let(onType)
                        typing = false
                    }),
                    modifier = Modifier
                        .width(52.dp)
                        .focusRequester(focusRequester)
                        .onFocusChanged { focus ->
                            if (focus.isFocused) {
                                hadFocus = true
                            } else if (hadFocus) {
                                // Tapping anywhere else saves what was typed, so no edit is lost.
                                draft.toIntOrNull()?.let(onType)
                                typing = false
                                hadFocus = false
                            }
                        },
                )
                LaunchedEffect(Unit) { focusRequester.requestFocus() }
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "$value",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.5f),
                    )
                    Text(
                        text = " MB",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.5f),
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
            }
        }

        ArrowButton(
            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            description = "Increase by ${CacheLimits.STEP_MB} MB",
            enabled = enabled,
        ) { onStep(1) }
    }
}

@Composable
private fun ArrowButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.width(22.dp).height(22.dp),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 0.85f else 0.3f),
        )
    }
}

/** "Cached: approx. X / Limit: approx. Y" plus a bar filled by how much of the limit is used. */
@Composable
private fun UsageBar(usedBytes: Long, limitMb: Int) {
    val limitBytes = limitMb.toLong() * 1024L * 1024L
    val fraction = CacheLimits.usageFraction(usedBytes, limitBytes)

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Cached: approx. ${formatBytes(usedBytes)}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "/ Limit: approx. $limitMb MB",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(50)),
        ) {
            if (fraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50)),
                )
            }
        }
    }
}
