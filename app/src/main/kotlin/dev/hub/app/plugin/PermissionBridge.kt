package dev.hub.app.plugin

/** Implemented by MainActivity, which owns the runtime permission launcher. */
interface PermissionRequestHost {
    /** Launches the OS dialog. [onResult] must always be called exactly once. */
    fun request(permissions: List<String>, onResult: (Boolean) -> Unit)
}

/**
 * The container-level bridge: plugins hold this, the activity attaches itself while it is alive.
 * Outside an activity every request resolves to `false` instead of throwing.
 */
class PermissionBridge : PermissionRequestHost {

    @Volatile
    private var host: PermissionRequestHost? = null

    fun attach(host: PermissionRequestHost) {
        this.host = host
    }

    fun detach(host: PermissionRequestHost) {
        if (this.host === host) this.host = null
    }

    override fun request(permissions: List<String>, onResult: (Boolean) -> Unit) {
        val current = host
        if (current == null) {
            onResult(false)
        } else {
            current.request(permissions, onResult)
        }
    }
}
