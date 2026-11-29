package dev.hub.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import dev.hub.app.plugin.PermissionRequestHost
import dev.hub.app.ui.HubApp

class MainActivity : ComponentActivity(), PermissionRequestHost {

    private var pendingResult: ((Boolean) -> Unit)? = null

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            val granted = results.values.all { it }
            val callback = pendingResult
            pendingResult = null
            callback?.invoke(granted)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as HubApplication).container
        container.permissions.attach(this)
        setContent {
            HubApp(container)
        }
    }

    override fun request(permissions: List<String>, onResult: (Boolean) -> Unit) {
        if (permissions.isEmpty()) {
            onResult(true)
            return
        }
        pendingResult?.invoke(false)
        pendingResult = onResult
        val launched = runCatching { permissionLauncher.launch(permissions.toTypedArray()) }
        if (launched.isFailure) {
            pendingResult = null
            onResult(false)
        }
    }

    override fun onDestroy() {
        (application as HubApplication).container.permissions.detach(this)
        super.onDestroy()
    }
}
