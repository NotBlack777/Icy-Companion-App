package dev.hub.extensions.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** Pure helpers for QR codes. The ZXing matrix is plain data, so it is JVM-testable. */
object QrEngine {
    const val DEFAULT_SIZE = 320

    /** Returns a short problem text, or null when [text] can be encoded. */
    fun validate(text: String): String? =
        if (text.isBlank()) "Enter text to encode." else null

    /** Builds a QR code matrix for [text]. Throws for blank text. */
    fun encode(text: String, size: Int = DEFAULT_SIZE): BitMatrix {
        require(text.isNotBlank()) { "Text must not be blank." }
        val safeSize = size.coerceIn(128, 1024)
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 2,
        )
        return QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, safeSize, safeSize, hints)
    }

    /** A short label for a scanned or generated value. */
    fun shortLabel(text: String, max: Int = 80): String =
        if (text.length <= max) text else text.take(max) + "…"
}
