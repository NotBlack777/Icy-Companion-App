package dev.hub.app.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The lock Hub shows before its own screens or before a root extension. It uses Android's own
 * confirm-device-credential screen, so the phone's PIN, pattern, password or biometrics are the
 * check: Hub never sees or stores any of them itself.
 */
@Composable
fun LockGate(onUnlocked: () -> Unit) {
    val context = LocalContext.current
    val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    var problem by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onUnlocked()
        } else {
            problem = "Hub stays locked."
        }
    }

    fun ask() {
        val intent = keyguard?.createConfirmDeviceCredentialIntent("Unlock Hub", "Confirm it is you")
        when {
            keyguard == null || !keyguard.isDeviceSecure ->
                problem = "Set a screen lock (PIN, pattern or biometrics) in Android Settings first."
            intent == null -> problem = "Android could not show its lock screen."
            else -> launcher.launch(intent)
        }
    }

    // Ask straight away; the button is there for a refused or cancelled attempt.
    LaunchedEffect(Unit) { ask() }

    // Scrollable so the lock text and button still fit on a small screen in landscape or with a
    // large system font. The Box centers the column whenever everything fits.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("🔒", fontSize = 44.sp)
            Spacer(Modifier.height(12.dp))
            Text("Hub is locked", fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Use your phone's PIN, pattern or biometrics to continue.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
            )
            problem?.let { message ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = message,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(18.dp))
            Button(onClick = { ask() }) { Text("Unlock") }
        }
    }
}
