package dev.hub.app.plugin

/** Implemented by plugins' host services. [onResult] must always be called exactly once. */
interface PermissionRequestHost {
    fun request(permissions: List<String>, onResult: (Boolean) -> Unit)
}

/** Implemented by MainActivity: shows the OS dialog and reports the result to the bridge. */
interface PermissionLauncher {
    fun launch(permissions: List<String>)
}

/**
 * The container-level bridge: plugins hold this, the activity attaches itself while it is alive.
 *
 * The pending callback lives here rather than in the activity, so a rotation or other recreation
 * between the request and the OS answer still resolves the plugin's callback exactly once.
 * Outside an activity every request resolves to `false` instead of throwing.
 */
class PermissionBridge : PermissionRequestHost {

    private val lock = Any()
    private var launcher: PermissionLauncher? = null
    private var pending: ((Boolean) -> Unit)? = null
    private var awaiting: List<String> = emptyList()

    fun attach(launcher: PermissionLauncher) {
        synchronized(lock) { this.launcher = launcher }
    }

    fun detach(launcher: PermissionLauncher) {
        synchronized(lock) {
            if (this.launcher === launcher) this.launcher = null
        }
    }

    override fun request(permissions: List<String>, onResult: (Boolean) -> Unit) {
        if (permissions.isEmpty()) {
            onResult(true)
            return
        }
        val current = synchronized(lock) { launcher }
        if (current == null) {
            onResult(false)
            return
        }
        val previous = synchronized(lock) {
            val old = pending
            pending = onResult
            awaiting = permissions
            old
        }
        // A second request supersedes the first; answer the abandoned one instead of dropping it.
        previous?.invoke(false)

        val launched = runCatching { current.launch(permissions) }
        if (launched.isFailure) {
            // Only answer when this request still owns the slot: a superseded or already
            // delivered request has had its single callback already.
            val claimed = synchronized(lock) {
                if (pending === onResult) {
                    pending = null
                    awaiting = emptyList()
                    true
                } else {
                    false
                }
            }
            if (claimed) onResult(false)
        }
    }

    /** Called by the activity with the OS result, whoever is the current instance. */
    fun deliver(results: Map<String, Boolean>) {
        val (callback, requested) = synchronized(lock) {
            val cb = pending
            val req = awaiting
            pending = null
            awaiting = emptyList()
            cb to req
        }
        callback?.invoke(requested.isNotEmpty() && requested.all { results[it] == true })
    }
}
