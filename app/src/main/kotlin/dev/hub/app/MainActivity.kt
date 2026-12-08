@file:Suppress("DEPRECATION")

package dev.hub.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dev.hub.app.data.DisplayMode
import dev.hub.app.data.RefreshRateMode
import dev.hub.app.data.effectiveRefreshRate
import dev.hub.app.display.DisplayTuning
import dev.hub.app.plugin.PermissionLauncher
import dev.hub.app.ui.HubApp
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity(), PermissionLauncher {

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            // The bridge owns the pending callback, so the answer still reaches the plugin after
            // the activity was recreated.
            (application as HubApplication).container.permissions.deliver(results)
        }

    // The display modes are read once: asking the display again on every settings change would
    // hand the window a fresh mode id it has to validate.
    private var displayModes = emptyList<DisplayMode>()
    private var appliedRate: RefreshRateMode? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as HubApplication).container
        container.permissions.attach(this)
        displayModes = DisplayTuning.modes(this)
        setContent {
            HubApp(container)
        }
        // Applied on start and whenever the choice changes. The open extension's own override wins
        // while it is on screen, and leaving it falls back to the global setting because the cache
        // publishes a null id again.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(container.settings.settings, container.cache.activeId) { settings, openId ->
                    effectiveRefreshRate(settings.refreshRate, settings.extensionRefreshRates, openId)
                }
                    .distinctUntilChanged()
                    .collect { mode -> applyRefreshRate(mode) }
            }
        }
    }

    /**
     * Requests a refresh rate. Re-applying the same value is skipped so a settings write for
     * another switch cannot reset the display mid-animation.
     */
    private fun applyRefreshRate(mode: RefreshRateMode) {
        if (displayModes.isEmpty()) displayModes = DisplayTuning.modes(this)
        if (appliedRate == mode) return
        appliedRate = mode
        DisplayTuning.apply(this, mode, displayModes)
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
