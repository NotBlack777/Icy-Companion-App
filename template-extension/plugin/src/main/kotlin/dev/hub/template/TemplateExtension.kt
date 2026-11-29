package dev.hub.template

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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

/**
 * A minimal, complete Hub plugin. Fork this repository, rename the extension id and class in
 * `manifest.json`, publish a tag, and Hub can install it.
 */
class TemplateExtension : HubExtension {

    private lateinit var hub: HubContext

    override fun onCreate(ctx: HubContext) {
        hub = ctx
        // Good place to restore state from ctx.filesDir, register listeners, start timers.
    }

    @Composable
    override fun Content() {
        var taps by remember { mutableIntStateOf(0) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                // Keeps the Close button reachable on short screens and in landscape.
                .verticalScroll(rememberScrollState())
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("🧩", fontSize = 56.sp)
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Template Extension",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Native Kotlin, native Compose, no WebView.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(24.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Taps: $taps", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = {
                            taps++
                            if (HubPermission.VIBRATE in hub.approvedPermissions) hub.vibrate(30)
                        }) { Text("Tap me") }

                        OutlinedButton(onClick = {
                            hub.toast("Hello from a plugin")
                        }) { Text("Toast") }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Private storage: ${hub.filesDir.absolutePath}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(24.dp))

            OutlinedButton(onClick = { hub.close() }) { Text("Close and return to Hub") }
        }
    }

    override fun onResume() = Unit

    override fun onPause() = Unit

    override fun onDestroy() {
        // Release sensors, coroutines and files here.
    }
}
