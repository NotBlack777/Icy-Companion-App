package dev.hub.extensions.qr

import com.google.zxing.common.BitMatrix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrEngineTest {

    @Test
    fun `blank text is rejected`() {
        assertEquals("Enter text to encode.", QrEngine.validate(""))
        assertEquals("Enter text to encode.", QrEngine.validate("   "))
        assertNull(QrEngine.validate("hello"))
    }

    @Test
    fun `encoding produces a square matrix of the requested size`() {
        val matrix: BitMatrix = QrEngine.encode("Hub", 256)
        assertEquals(256, matrix.width)
        assertEquals(256, matrix.height)
        assertTrue(matrix.width == matrix.height)
    }

    @Test
    fun `encoding rejects blank text`() {
        try {
            QrEngine.encode("   ")
            throw AssertionError("expected an exception")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun `the matrix contains both dark and light modules`() {
        val matrix = QrEngine.encode("https://example.com", 200)
        var dark = 0
        var light = 0
        for (x in 0 until matrix.width) {
            for (y in 0 until matrix.height) {
                if (matrix[x, y]) dark++ else light++
            }
        }
        assertTrue(dark > 0)
        assertTrue(light > 0)
    }

    @Test
    fun `short label truncates long values`() {
        assertEquals("abc", QrEngine.shortLabel("abc"))
        assertTrue(QrEngine.shortLabel("a".repeat(100)).endsWith("…"))
    }
}
