package dev.hub.extensions.compass

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hub.sdk.HubContext
import dev.hub.sdk.HubExtension
import dev.hub.sdk.HubPermission
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt

/**
 * A compass plugin. It is a normal Hub plugin: one class implementing [HubExtension], all sensors
 * coming from [HubContext], all UI in plain Compose.
 */
class CompassExtension : HubExtension {

    private lateinit var hub: HubContext

    override fun onCreate(ctx: HubContext) {
        hub = ctx
    }

    @Composable
    override fun Content() {
        CompassScreen(hub)
    }
}

@Composable
private fun CompassScreen(hub: HubContext) {
    var heading by remember { mutableFloatStateOf(0f) }
    var hasReading by remember { mutableFloatStateOf(0f) }
    val sensorsApproved = HubPermission.SENSORS in hub.approvedPermissions
    val hasSensor = remember(sensorsApproved) { sensorsApproved && hub.sensors.hasRotationVector() }

    // Hub's activity rotates, so the sensor axes are remapped to the way the screen is currently
    // held before the heading means anything. The rotation is read for every reading: caching it
    // would leave the needle wrong after the device is turned.
    val windowManager = remember(hub) {
        hub.context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    }

    LaunchedEffect(hasSensor) {
        if (!hasSensor) return@LaunchedEffect
        var smoothed = 0f
        hub.sensors.stream(Sensor.TYPE_ROTATION_VECTOR).collect { values ->
            val displayRotation = screenRotation(windowManager)
            val rotation = FloatArray(9)
            SensorManager.getRotationMatrixFromVector(rotation, values)
            val adjusted = FloatArray(9)
            val remapped = when (displayRotation) {
                Surface.ROTATION_90 ->
                    SensorManager.remapCoordinateSystem(rotation, SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, adjusted)
                Surface.ROTATION_180 ->
                    SensorManager.remapCoordinateSystem(rotation, SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Y, adjusted)
                Surface.ROTATION_270 ->
                    SensorManager.remapCoordinateSystem(rotation, SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X, adjusted)
                else -> false
            }
            val orientation = FloatArray(3)
            SensorManager.getOrientation(if (remapped) adjusted else rotation, orientation)
            val degrees = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
            // Follow the shortest path so crossing north does not spin the needle.
            var delta = degrees - smoothed
            if (delta > 180f) delta -= 360f
            if (delta < -180f) delta += 360f
            smoothed = (smoothed + delta * 0.22f + 360f) % 360f
            heading = smoothed
            hasReading = 1f
        }
    }

    val background = MaterialTheme.colorScheme.background
    val dialColor = MaterialTheme.colorScheme.outline
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
    val needleColor = MaterialTheme.colorScheme.primary
    val tailColor = MaterialTheme.colorScheme.surfaceVariant
    val hubColor = MaterialTheme.colorScheme.onBackground

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = if (hasReading > 0f) "${heading.roundToInt()}°" else "—",
            fontSize = 56.sp,
            fontWeight = FontWeight.Light,
            color = hubColor,
        )
        Text(
            text = if (hasReading > 0f) cardinalOf(heading) else "Waiting for sensor",
            fontSize = 18.sp,
            color = needleColor,
            fontWeight = FontWeight.Medium,
        )

        Spacer(Modifier.height(28.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2f - 6.dp.toPx()
                val center = Offset(size.width / 2f, size.height / 2f)

                drawCircle(color = dialColor, radius = radius, center = center, style = Stroke(width = 2.dp.toPx()))

                for (index in 0 until 72) {
                    val angle = Math.toRadians(index * 5.0)
                    val isMajor = index % 18 == 0
                    val isMedium = index % 6 == 0
                    val outer = radius - 4.dp.toPx()
                    val inner = outer - if (isMajor) 22.dp.toPx() else if (isMedium) 12.dp.toPx() else 6.dp.toPx()
                    val stroke = if (isMajor) 3.dp.toPx() else 1.dp.toPx()
                    drawLine(
                        color = if (isMajor) needleColor else tickColor,
                        start = center + Offset((sin(angle) * inner).toFloat(), (-cos(angle) * inner).toFloat()),
                        end = center + Offset((sin(angle) * outer).toFloat(), (-cos(angle) * outer).toFloat()),
                        strokeWidth = stroke,
                    )
                }

                rotate(degrees = -heading, pivot = center) {
                    val needleLength = radius - 34.dp.toPx()
                    val tailLength = radius * 0.32f
                    val width = radius * 0.09f

                    val north = Path().apply {
                        moveTo(center.x, center.y - needleLength)
                        lineTo(center.x - width, center.y)
                        lineTo(center.x + width, center.y)
                        close()
                    }
                    val south = Path().apply {
                        moveTo(center.x, center.y + tailLength)
                        lineTo(center.x - width, center.y)
                        lineTo(center.x + width, center.y)
                        close()
                    }
                    drawPath(north, color = needleColor)
                    drawPath(south, color = tailColor)
                    drawCircle(color = hubColor, radius = radius * 0.045f, center = center)
                }
            }

            Text(
                text = "N",
                color = needleColor,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
            )
            Text("S", color = tickColor, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp))
            Text("E", color = tickColor, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp))
            Text("W", color = tickColor, modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp))
        }

        Spacer(Modifier.height(28.dp))

        Text(
            text = when {
                !sensorsApproved -> "Sensors permission was not approved for this extension. Reinstall it to grant access."
                !hasSensor -> "This device has no rotation vector sensor, so the compass cannot move."
                else -> "Hold the phone flat. Wave it in a figure-eight if the heading drifts."
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
    }
}

/** The display's current rotation, or ROTATION_0 when the device does not report one. */
@Suppress("DEPRECATION")
private fun screenRotation(manager: WindowManager?): Int =
    runCatching { manager?.defaultDisplay?.rotation }.getOrNull() ?: Surface.ROTATION_0

private fun cardinalOf(degrees: Float): String {
    val sectors = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val index = (((degrees + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)
    return sectors[index]
}
