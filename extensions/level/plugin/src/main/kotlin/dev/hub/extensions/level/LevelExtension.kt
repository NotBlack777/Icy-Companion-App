package dev.hub.extensions.level

import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.hub.sdk.HubContext
import dev.hub.sdk.HubExtension
import dev.hub.sdk.HubPermission
import kotlinx.coroutines.flow.collect

/** A bubble level. It uses the sensors permission to read device tilt. */
class LevelExtension : HubExtension {

    private lateinit var hub: HubContext

    override fun onCreate(ctx: HubContext) {
        hub = ctx
    }

    @Composable
    override fun Content() {
        val colors = MaterialTheme.colorScheme
        val theme = hub.theme
        val gap = theme.spacing.medium.dp
        val pad = theme.spacing.large.dp

        var permissionGranted by remember { mutableStateOf(hub.isPermissionGranted(HubPermission.SENSORS)) }
        var hasSensor by remember { mutableStateOf(false) }
        var pitch by remember { mutableStateOf(0.0) }
        var roll by remember { mutableStateOf(0.0) }
        val hasRotation = remember { hub.sensors.hasRotationVector() || hub.sensors.hasSensor(Sensor.TYPE_ACCELEROMETER) }

        LaunchedEffect(permissionGranted, hasRotation) {
            hasSensor = hasRotation
            if (!permissionGranted || !hasRotation) return@LaunchedEffect
            val flow = if (hub.sensors.hasRotationVector()) {
                hub.sensors.stream(Sensor.TYPE_ROTATION_VECTOR)
            } else {
                hub.sensors.stream(Sensor.TYPE_ACCELEROMETER)
            }
            flow.collect { values ->
                val tilt = if (hub.sensors.hasRotationVector()) {
                    LevelEngine.tiltFromRotationVector(values)
                } else {
                    LevelEngine.tiltFromGravity(values.getOrElse(0) { 0f }, values.getOrElse(1) { 0f }, values.getOrElse(2) { 0f })
                }
                if (tilt != null) {
                    pitch = tilt.first
                    roll = tilt.second
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .padding(pad),
            verticalArrangement = Arrangement.spacedBy(gap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Level",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground,
            )
            if (!permissionGranted) {
                Text(
                    text = "Sensor permission is needed for the level.",
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = {
                        hub.requestPermission(HubPermission.SENSORS) { granted ->
                            permissionGranted = granted
                        }
                    },
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text("Allow sensors")
                }
            } else if (!hasSensor) {
                Text(
                    text = "This device has no suitable sensor.",
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            } else {
                val (bubbleX, bubbleY) = LevelEngine.bubbleOffset(pitch, roll)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(220.dp),
                ) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = minOf(size.width, size.height) / 2f - 8f
                    drawCircle(
                        color = colors.onSurfaceVariant,
                        radius = radius,
                        center = center,
                        style = Stroke(width = 3f),
                    )
                    drawCircle(
                        color = colors.primary,
                        radius = 18f,
                        center = Offset(
                            center.x + bubbleX * radius,
                            center.y + bubbleY * radius,
                        ),
                    )
                    drawLine(
                        color = colors.outline,
                        start = Offset(center.x - radius, center.y),
                        end = Offset(center.x + radius, center.y),
                        strokeWidth = 2f,
                    )
                    drawLine(
                        color = colors.outline,
                        start = Offset(center.x, center.y - radius),
                        end = Offset(center.x, center.y + radius),
                        strokeWidth = 2f,
                    )
                }
                Spacer(Modifier.height(gap / 2))
                Text(
                    text = "Pitch: ${String.format("%.1f", pitch)}°",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurface,
                )
                Text(
                    text = "Roll: ${String.format("%.1f", roll)}°",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurface,
                )
            }
        }
    }
}
