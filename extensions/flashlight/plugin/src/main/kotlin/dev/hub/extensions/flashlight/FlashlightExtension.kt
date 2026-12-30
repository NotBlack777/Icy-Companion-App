package dev.hub.extensions.flashlight

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hub.sdk.HubContext
import dev.hub.sdk.HubExtension
import dev.hub.sdk.HubPermission

/** A flashlight extension. It uses the camera permission only to control the torch. */
class FlashlightExtension : HubExtension {

    private lateinit var hub: HubContext
    private var cameraManager: CameraManager? = null
    private var cameraId: String? = null
    private var hasFlash by mutableStateOf(false)
    private var isOn by mutableStateOf(false)
    private var error by mutableStateOf<String?>(null)

    override fun onCreate(ctx: HubContext) {
        hub = ctx
        cameraManager = ctx.context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        refreshCamera()
    }

    override fun onPause() {
        turnOff()
    }

    override fun onDestroy() {
        turnOff()
    }

    private fun refreshCamera() {
        val manager = cameraManager ?: return
        if (!hub.isPermissionGranted(HubPermission.CAMERA)) return
        try {
            cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            hasFlash = cameraId != null
            if (cameraId == null) error = "This device has no flashlight."
            else error = null
        } catch (t: Throwable) {
            error = t.message ?: "Could not read the camera."
        }
    }

    private fun turnOff() {
        val id = cameraId ?: return
        if (!isOn) return
        try {
            cameraManager?.setTorchMode(id, false)
        } catch (_: Throwable) {
        }
        isOn = false
    }

    private fun toggle() {
        if (!hub.isPermissionGranted(HubPermission.CAMERA)) {
            hub.requestPermission(HubPermission.CAMERA) { granted ->
                if (granted) {
                    refreshCamera()
                    if (FlashlightEngine.canToggle(hasFlash, true)) toggleNow()
                } else {
                    error = "Camera permission was not granted."
                }
            }
            return
        }
        if (!FlashlightEngine.canToggle(hasFlash, true)) {
            error = if (!hasFlash) "This device has no flashlight." else "Camera permission is needed."
            return
        }
        toggleNow()
    }

    private fun toggleNow() {
        val id = cameraId ?: return
        val next = FlashlightEngine.nextState(isOn)
        try {
            cameraManager?.setTorchMode(id, next)
            isOn = next
            error = null
        } catch (t: Throwable) {
            error = t.message ?: "Could not change the torch."
        }
    }

    @Composable
    override fun Content() {
        val colors = MaterialTheme.colorScheme
        val theme = hub.theme
        val gap = theme.spacing.medium.dp
        val pad = theme.spacing.large.dp

        var permissionGranted by remember { mutableStateOf(hub.isPermissionGranted(HubPermission.CAMERA)) }
        LaunchedEffect(permissionGranted) {
            if (permissionGranted) refreshCamera()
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
                text = "Flashlight",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                color = colors.onBackground,
            )
            Spacer(Modifier.height(gap))
            Text(
                text = "🔦",
                fontSize = 96.sp,
                color = if (isOn) colors.primary else colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(gap))
            Text(
                text = FlashlightEngine.statusText(hasFlash, permissionGranted, isOn, error),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(gap))
            if (!permissionGranted) {
                Button(
                    onClick = {
                        hub.requestPermission(HubPermission.CAMERA) { granted ->
                            permissionGranted = granted
                            if (granted) refreshCamera()
                        }
                    },
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text("Allow camera")
                }
            } else {
                Button(
                    onClick = { toggle() },
                    enabled = hasFlash,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(if (isOn) "Turn off" else "Turn on")
                }
                if (isOn) {
                    Spacer(Modifier.height(smallGap(gap)))
                    OutlinedButton(
                        onClick = { turnOff() },
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text("Off")
                    }
                }
            }
        }
    }

    private fun smallGap(gap: androidx.compose.ui.unit.Dp) = gap / 2
}
