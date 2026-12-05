package dev.hub.app.plugin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashDetailsTest {

    private fun deepFailure(depth: Int): Throwable = try {
        if (depth == 0) throw IllegalStateException("token ghp_abcdefgh12345678 failed") else deepFailure(depth - 1)
    } catch (e: Throwable) {
        e
    }

    @Test
    fun `message and frames are redacted`() {
        val crash = CrashDetails.capture(deepFailure(3), version = "1.2.3")
        assertFalse(crash.message.contains("ghp_abcdefgh12345678"))
        assertTrue(crash.message.contains("[redacted]"))
        crash.frames.forEach { frame ->
            assertFalse(frame.contains("ghp_abcdefgh12345678"))
        }
    }

    @Test
    fun `the exception type is kept`() {
        val crash = CrashDetails.capture(deepFailure(1), version = "1.2.3")
        assertEquals("IllegalStateException", crash.exception)
        assertEquals("1.2.3", crash.version)
    }

    @Test
    fun `frames are bounded to eight short lines`() {
        val crash = CrashDetails.capture(deepFailure(20), version = "2.0.0")
        assertTrue(crash.frames.size <= CrashDetails.MAX_FRAMES)
        crash.frames.forEach { frame ->
            assertTrue(frame.length <= CrashDetails.MAX_FRAME_CHARS)
            assertFalse(frame.contains('\n'))
        }
    }

    @Test
    fun `a long message is truncated`() {
        val crash = CrashDetails.capture(IllegalArgumentException("x".repeat(2000)), version = "1.0.0")
        assertTrue(crash.message.length <= CrashDetails.MAX_MESSAGE_CHARS)
    }

    @Test
    fun `a failure without a throwable still produces a record`() {
        val crash = CrashDetails.capture(null, version = "1.0.0")
        assertEquals("Unknown error", crash.exception)
        assertTrue(crash.frames.isEmpty())
    }

    @Test
    fun `an InvocationTargetException is unwrapped to the cause before reading fields`() {
        val cause = IllegalStateException("boom-123")
        val frame = StackTraceElement("example.Plugin", "run", "Plugin.kt", 42)
        cause.stackTrace = arrayOf(frame)
        val wrapper = java.lang.reflect.InvocationTargetException(cause, "dummy")
        val crash = CrashDetails.capture(wrapper, version = "1.0.0")
        assertEquals("IllegalStateException", crash.exception)
        assertEquals("boom-123", crash.message)
        assertTrue(crash.frames.isNotEmpty())
        assertTrue(crash.frames.size <= CrashDetails.MAX_FRAMES)
        assertEquals(frame.toString(), crash.frames.first())
    }

    @Test
    fun `an ExecutionException is unwrapped to the cause before reading fields`() {
        val cause = NullPointerException("inner-null")
        val wrapper = java.util.concurrent.ExecutionException(cause)
        val crash = CrashDetails.capture(wrapper, version = "1.0.0")
        assertEquals("NullPointerException", crash.exception)
        assertEquals("inner-null", crash.message)
    }

    @Test
    fun `an UndeclaredThrowableException is unwrapped to the cause before reading fields`() {
        val cause = RuntimeException("proxy-call")
        val wrapper = java.lang.reflect.UndeclaredThrowableException(cause)
        val crash = CrashDetails.capture(wrapper, version = "1.0.0")
        assertEquals("RuntimeException", crash.exception)
        assertEquals("proxy-call", crash.message)
    }

    @Test
    fun `process death is described without a stack trace`() {
        val crash = CrashDetails.processDeath("3.1.0", timestamp = 1L)
        assertEquals("Process died", crash.exception)
        assertEquals("3.1.0", crash.version)
        assertTrue(crash.frames.isEmpty())
        assertTrue(CrashDetails.reportText("Compass", crash).startsWith("Compass crash"))
    }
}
