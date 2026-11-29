package dev.hub.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import dev.hub.app.plugin.PermissionLauncher
import dev.hub.app.ui.HubApp

class MainActivity : ComponentActivity(), PermissionLauncher {

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            // The bridge owns the pending callback, so the answer still reaches the plugin after
            // the activity was recreated.
            (application as HubApplication).container.permissions.deliver(results)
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

    override fun launch(permissions: List<String>) {
        permissionLauncher.launch(permissions.toTypedArray())
    }

    override fun onDestroy() {
        // Only detach: a pending request must survive recreation, since the OS answer is
        // delivered to the next activity instance.
        (application as HubApplication).container.permissions.detach(this)
        super.onDestroy()
    }
}
