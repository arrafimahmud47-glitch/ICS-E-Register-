package com.example.security

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import java.util.EnumMap

/**
 * Spec-compliant ISO/IEC 18004 QR Code encoder backed by ZXing Encoder (UTF-8, EC Level M).
 * Produces scannable finder patterns, Reed-Solomon ECC, BCH format info, and bitmap quiet zones.
 */
object QrCodeGenerator {

    data class QrMatrix(
        val size: Int,
        val modules: Array<BooleanArray>
    )

    fun encode(text: String): QrMatrix {
        val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
            put(EncodeHintType.CHARACTER_SET, "UTF-8")
        }
        val qrCode = Encoder.encode(text.ifEmpty { " " }, ErrorCorrectionLevel.M, hints)
        val byteMatrix = qrCode.matrix
        val width = byteMatrix.width
        val height = byteMatrix.height
        val size = maxOf(width, height)
        val modules = Array(size) { r ->
            BooleanArray(size) { c ->
                r < height && c < width && byteMatrix.get(c, r).toInt() == 1
            }
        }
        return QrMatrix(size = size, modules = modules)
    }

    fun renderBitmap(
        content: String,
        sizePx: Int = 512,
        darkColor: Int = Color.BLACK,
        lightColor: Int = Color.WHITE
    ): Bitmap {
        val matrix = encode(content)
        val quiet = 4
        val total = matrix.size + quiet * 2
        val scale = (sizePx / total).coerceAtLeast(2)
        val dim = total * scale
        val bmp = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(dim * dim) { lightColor }
        for (r in 0 until matrix.size) {
            for (c in 0 until matrix.size) {
                if (matrix.modules[r][c]) {
                    val startY = (r + quiet) * scale
                    val startX = (c + quiet) * scale
                    for (dy in 0 until scale) {
                        val rowBase = (startY + dy) * dim + startX
                        for (dx in 0 until scale) {
                            pixels[rowBase + dx] = darkColor
                        }
                    }
                }
            }
        }
        bmp.setPixels(pixels, 0, dim, 0, 0, dim, dim)
        return bmp
    }
}
