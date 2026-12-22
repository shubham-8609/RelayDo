package com.example.ui.components

import com.example.domain.model.RelayFormatters
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class QrCodeComponentsTest {

    @Test
    fun `qr writer and decodeQrFromYuvPlane extract relaydo invite code accurately`() {
        val code = "ABC234"
        val url = "https://relaydo.app/join/$code"
        val size = 256
        val matrix = QRCodeWriter().encode(
            url,
            BarcodeFormat.QR_CODE,
            size,
            size,
            mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to 2
            )
        )
        val yuv = ByteArray(size * size) { index ->
            val x = index % size
            val y = index / size
            if (matrix.get(x, y)) 16.toByte() else 240.toByte()
        }

        val decoded = decodeQrFromYuvPlane(yuv, size, size)
        assertEquals(url, decoded)

        val extracted = RelayFormatters.extractInviteCode(decoded.orEmpty())
        assertNotNull(extracted)
        assertEquals(code, extracted)
    }
}
