package dev.hub.app.rust

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** The debug crash hook must be debug-gated and must leave the crash marker for the reset. */
class RustDebugCrashTest {

    private fun repoRoot(): File =
        listOf(File(".."), File(".")).firstOrNull { File(it, "rust/src/lib.rs").isFile }
            ?: throw AssertionError("could not find the repository root from ${File(".").absolutePath}")

    @Test
    fun `debug crash calls native abort and is gated by BuildConfig DEBUG`() {
        val root = repoRoot()
        val rust = File(root, "rust/src/lib.rs").readText()
        assertTrue(rust.contains("Java_dev_hub_app_rust_RustBridge_crashOnPurpose"))
        assertTrue(rust.contains("std::process::abort()"))

        val bridge = File(root, "app/src/main/kotlin/dev/hub/app/rust/RustBridge.kt").readText()
        assertTrue(bridge.contains("fun crashOnPurposeForTest()"))
        assertTrue(bridge.contains("markRustCall()"))
        assertTrue(bridge.contains("crashOnPurpose()"))

        val screen = File(root, "app/src/main/kotlin/dev/hub/app/ui/BenchmarkScreen.kt").readText()
        val debugBlock = screen.substringAfter("if (BuildConfig.DEBUG)")
        assertTrue(debugBlock.contains("Crash Rust on purpose"))
        assertTrue(debugBlock.contains("RustBridge.crashOnPurposeForTest()"))
    }
}
