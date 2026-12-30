package dev.hub.sdk

/** The outcome of one [HubContext.execAsRoot] command. */
data class RootResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
) {
    val isSuccess: Boolean get() = exitCode == 0
}
