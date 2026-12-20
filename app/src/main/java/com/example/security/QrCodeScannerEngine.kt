package com.example.security

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.net.Uri
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import java.net.URI
import java.nio.ByteBuffer
import java.util.EnumMap
import java.util.Locale

enum class QrContentKind {
    WIFI,
    WEBSITE_URL,
    EREGISTER_VERIFY,
    EMAIL,
    PHONE,
    CONTACT_VCARD,
    PLAIN_TEXT
}

data class WifiQrDetails(
    val ssid: String,
    val password: String,
    val securityType: String,
    val isHidden: Boolean
) {
    val isOpenNetwork: Boolean
        get() = securityType.equals("nopass", ignoreCase = true) ||
            securityType.equals("Open", ignoreCase = true) ||
            (password.isEmpty() && securityType.equals("None", ignoreCase = true))
}

data class UrlQrDetails(
    val url: String,
    val host: String,
    val scheme: String,
    val isHttps: Boolean,
    val embeddedVerifyCode: String? = null
)

data class ParsedQrResult(
    val rawText: String,
    val kind: QrContentKind,
    val wifi: WifiQrDetails? = null,
    val urlDetails: UrlQrDetails? = null,
    val verificationCode: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val contactName: String? = null,
    val scannedAtMillis: Long = System.currentTimeMillis()
)

object QrPayloadParser {
    private val VERIFY_CODE_REGEX = Regex("""\b((?:VER|CERT)_[A-Z0-9_]{6,})\b""", RegexOption.IGNORE_CASE)
    private val BARE_DOMAIN_REGEX = Regex(
        """^(?:www\.)?[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\.[a-z0-9-]{2,})+(?::\d{1,5})?(?:/.*)?$""",
        RegexOption.IGNORE_CASE
    )

    fun parse(rawInput: String, timestampMillis: Long = System.currentTimeMillis()): ParsedQrResult {
        val raw = rawInput.trim()
        if (raw.isEmpty()) {
            return ParsedQrResult(rawText = "", kind = QrContentKind.PLAIN_TEXT, scannedAtMillis = timestampMillis)
        }

        // 1. Wi-Fi QR Code (WIFI:T:WPA;S:MyWifi;P:Secret;H:false;;)
        if (raw.startsWith("WIFI:", ignoreCase = true)) {
            val wifi = parseWifiPayload(raw)
            if (wifi != null) {
                return ParsedQrResult(
                    rawText = raw,
                    kind = QrContentKind.WIFI,
                    wifi = wifi,
                    scannedAtMillis = timestampMillis
                )
            }
        }

        // 2. Standalone E-Register verification code (VER_... or CERT_...)
        if (raw.matches(Regex("""^(?:VER|CERT)_[A-Z0-9_]{6,}$""", RegexOption.IGNORE_CASE))) {
            return ParsedQrResult(
                rawText = raw,
                kind = QrContentKind.EREGISTER_VERIFY,
                verificationCode = raw.uppercase(Locale.US),
                scannedAtMillis = timestampMillis
            )
        }

        // 3. E-Register custom deep link (icsregister://verify?code=...)
        if (raw.startsWith("icsregister://", ignoreCase = true)) {
            val extractedCode = extractVerifyCodeFromUrl(raw)
            return ParsedQrResult(
                rawText = raw,
                kind = QrContentKind.EREGISTER_VERIFY,
                verificationCode = extractedCode,
                scannedAtMillis = timestampMillis
            )
        }

        // 4. Explicit HTTP / HTTPS URLs (and E-Register public verification URLs)
        if (raw.startsWith("https://", ignoreCase = true) || raw.startsWith("http://", ignoreCase = true)) {
            val urlInfo = parseHttpUrl(raw)
            if (urlInfo != null) {
                val kind = if (!urlInfo.embeddedVerifyCode.isNullOrBlank()) {
                    QrContentKind.EREGISTER_VERIFY
                } else {
                    QrContentKind.WEBSITE_URL
                }
                return ParsedQrResult(
                    rawText = raw,
                    kind = kind,
                    urlDetails = urlInfo,
                    verificationCode = urlInfo.embeddedVerifyCode,
                    scannedAtMillis = timestampMillis
                )
            }
        }

        // 5. Bare website domain (e.g. www.example.com or example.org/page)
        if (!raw.contains(" ") && BARE_DOMAIN_REGEX.matches(raw)) {
            val normalized = "https://$raw"
            val urlInfo = parseHttpUrl(normalized)
            if (urlInfo != null) {
                val kind = if (!urlInfo.embeddedVerifyCode.isNullOrBlank()) {
                    QrContentKind.EREGISTER_VERIFY
                } else {
                    QrContentKind.WEBSITE_URL
                }
                return ParsedQrResult(
                    rawText = raw,
                    kind = kind,
                    urlDetails = urlInfo,
                    verificationCode = urlInfo.embeddedVerifyCode,
                    scannedAtMillis = timestampMillis
                )
            }
        }

        // 6. Email QR (mailto: / MATMSG:)
        if (raw.startsWith("mailto:", ignoreCase = true)) {
            val addr = raw.substringAfter(":").substringBefore("?").trim()
            if (addr.isNotBlank()) {
                return ParsedQrResult(
                    rawText = raw,
                    kind = QrContentKind.EMAIL,
                    email = addr,
                    scannedAtMillis = timestampMillis
                )
            }
        }
        if (raw.startsWith("MATMSG:", ignoreCase = true)) {
            val toAddr = Regex("""TO:([^;]+)""", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.getOrNull(1)?.trim()
            if (!toAddr.isNullOrBlank()) {
                return ParsedQrResult(
                    rawText = raw,
                    kind = QrContentKind.EMAIL,
                    email = toAddr,
                    scannedAtMillis = timestampMillis
                )
            }
        }

        // 7. Phone QR (tel:)
        if (raw.startsWith("tel:", ignoreCase = true)) {
            val tel = raw.substringAfter(":").trim()
            if (tel.isNotBlank()) {
                return ParsedQrResult(
                    rawText = raw,
                    kind = QrContentKind.PHONE,
                    phone = tel,
                    scannedAtMillis = timestampMillis
                )
            }
        }

        // 8. Contact vCard / MeCard
        if (raw.startsWith("BEGIN:VCARD", ignoreCase = true) || raw.startsWith("MECARD:", ignoreCase = true)) {
            val name = Regex("""^(?:FN|N):(.*)$""", setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE))
                .find(raw)?.groupValues?.getOrNull(1)?.replace(";", " ")?.trim()
                ?: Regex("""N:([^;]+)""", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.getOrNull(1)?.trim()
            val tel = Regex("""(?:TEL[^:]*):([^\r\n;]+)""", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.getOrNull(1)?.trim()
            val email = Regex("""(?:EMAIL[^:]*):([^\r\n;]+)""", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.getOrNull(1)?.trim()
            return ParsedQrResult(
                rawText = raw,
                kind = QrContentKind.CONTACT_VCARD,
                contactName = name?.ifBlank { null },
                phone = tel?.ifBlank { null },
                email = email?.ifBlank { null },
                scannedAtMillis = timestampMillis
            )
        }

        // 9. Plain text (also check if text embeds an E-Register verification code)
        val embeddedCode = VERIFY_CODE_REGEX.find(raw)?.groupValues?.getOrNull(1)?.uppercase(Locale.US)
        return ParsedQrResult(
            rawText = raw,
            kind = QrContentKind.PLAIN_TEXT,
            verificationCode = embeddedCode,
            scannedAtMillis = timestampMillis
        )
    }

    fun isSafeOpenableUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true) && !trimmed.startsWith("http://", ignoreCase = true)) {
            return false
        }
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
            (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    private fun parseHttpUrl(url: String): UrlQrDetails? {
        if (!isSafeOpenableUrl(url)) return null
        return try {
            val uri = URI(url)
            val scheme = (uri.scheme ?: "https").lowercase(Locale.US)
            val host = uri.host ?: return null
            val code = extractVerifyCodeFromUrl(url)
            UrlQrDetails(
                url = url,
                host = host,
                scheme = scheme,
                isHttps = scheme == "https",
                embeddedVerifyCode = code
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun extractVerifyCodeFromUrl(url: String): String? {
        return try {
            val parsed = Uri.parse(url)
            val queryCode = parsed.getQueryParameter("code")?.trim()
            if (!queryCode.isNullOrBlank()) {
                return queryCode.uppercase(Locale.US)
            }
            VERIFY_CODE_REGEX.find(url)?.groupValues?.getOrNull(1)?.uppercase(Locale.US)
        } catch (_: Exception) {
            VERIFY_CODE_REGEX.find(url)?.groupValues?.getOrNull(1)?.uppercase(Locale.US)
        }
    }

    private fun parseWifiPayload(raw: String): WifiQrDetails? {
        val body = raw.substring(5) // strip "WIFI:"
        val tokens = splitUnescapedSemicolons(body)
        var ssid = ""
        var password = ""
        var rawType = ""
        var hidden = false

        for (token in tokens) {
            if (token.isEmpty()) continue
            val colonIdx = token.indexOf(':')
            if (colonIdx <= 0) continue
            val key = token.substring(0, colonIdx).trim().uppercase(Locale.US)
            val value = unescapeWifiValue(token.substring(colonIdx + 1))
            when (key) {
                "S" -> ssid = value
                "P" -> password = value
                "T" -> rawType = value.trim()
                "H" -> hidden = value.trim().equals("true", ignoreCase = true) || value.trim() == "1"
            }
        }

        if (ssid.isBlank() && password.isBlank() && rawType.isBlank()) return null

        val normalizedSecurity = when (rawType.uppercase(Locale.US)) {
            "WPA", "WPA2", "WPA/WPA2", "WPA2-PSK", "WPA-PSK" -> "WPA/WPA2"
            "SAE", "WPA3" -> "WPA3 (SAE)"
            "WEP" -> "WEP"
            "NOPASS", "NONE", "" -> if (password.isNotEmpty()) "WPA/WPA2" else "nopass"
            else -> rawType
        }

        return WifiQrDetails(
            ssid = ssid,
            password = password,
            securityType = normalizedSecurity,
            isHidden = hidden
        )
    }

    private fun splitUnescapedSemicolons(input: String): List<String> {
        val parts = ArrayList<String>()
        val current = StringBuilder()
        var escaped = false
        for (ch in input) {
            if (escaped) {
                current.append('\\').append(ch)
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == ';') {
                parts.add(current.toString())
                current.setLength(0)
            } else {
                current.append(ch)
            }
        }
        if (escaped) current.append('\\')
        if (current.isNotEmpty()) parts.add(current.toString())
        return parts
    }

    private fun unescapeWifiValue(value: String): String {
        val out = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                val next = value[i + 1]
                if (next == '\\' || next == ';' || next == ',' || next == ':' || next == '"') {
                    out.append(next)
                    i += 2
                    continue
                }
            }
            out.append(ch)
            i++
        }
        return out.toString()
    }
}

object QrBitmapAndFrameDecoder {
    private val DECODE_HINTS: Map<DecodeHintType, Any> = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
        put(
            DecodeHintType.POSSIBLE_FORMATS,
            listOf(
                BarcodeFormat.QR_CODE,
                BarcodeFormat.DATA_MATRIX,
                BarcodeFormat.AZTEC,
                BarcodeFormat.CODE_128,
                BarcodeFormat.EAN_13
            )
        )
        put(DecodeHintType.TRY_HARDER, true)
        put(DecodeHintType.CHARACTER_SET, "UTF-8")
    }

    fun decodeBitmap(bitmap: Bitmap): String? {
        val candidates = ArrayList<Bitmap>(2)
        val scaled = scaleDownIfNeeded(bitmap, maxDim = 1400)
        candidates.add(scaled)
        if (bitmap.width != scaled.width && bitmap.width <= 2000 && bitmap.height <= 2000) {
            candidates.add(bitmap)
        }
        for (candidate in candidates) {
            val w = candidate.width
            val h = candidate.height
            if (w <= 0 || h <= 0) continue
            val pixels = IntArray(w * h)
            candidate.getPixels(pixels, 0, w, 0, 0, w, h)
            val source = RGBLuminanceSource(w, h, pixels)
            decodeLuminanceSource(source)?.let { return it }
            // Also try with added white quiet-zone padding for cropped gallery screenshots
            val padded = addWhiteMargin(candidate, marginPx = 28)
            val pw = padded.width
            val ph = padded.height
            val pPixels = IntArray(pw * ph)
            padded.getPixels(pPixels, 0, pw, 0, 0, pw, ph)
            decodeLuminanceSource(RGBLuminanceSource(pw, ph, pPixels))?.let { return it }
        }
        return null
    }

    fun decodeImageProxy(imageProxy: ImageProxy): String? {
        val yPlane = imageProxy.planes.firstOrNull() ?: return null
        val yBytes = extractTightYPlane(
            buffer = yPlane.buffer,
            width = imageProxy.width,
            height = imageProxy.height,
            rowStride = yPlane.rowStride,
            pixelStride = yPlane.pixelStride
        )
        val source = PlanarYUVLuminanceSource(
            yBytes,
            imageProxy.width,
            imageProxy.height,
            0,
            0,
            imageProxy.width,
            imageProxy.height,
            false
        )
        return decodeLuminanceSource(source)
    }

    fun decodeYuvPlane(
        yBytes: ByteArray,
        width: Int,
        height: Int
    ): String? {
        if (width <= 0 || height <= 0 || yBytes.size < width * height) return null
        val source = PlanarYUVLuminanceSource(yBytes, width, height, 0, 0, width, height, false)
        return decodeLuminanceSource(source)
    }

    private fun decodeLuminanceSource(source: LuminanceSource): String? {
        val reader = MultiFormatReader()
        val attempts = listOf(
            BinaryBitmap(HybridBinarizer(source)),
            BinaryBitmap(GlobalHistogramBinarizer(source)),
            BinaryBitmap(HybridBinarizer(source.invert()))
        )
        for (binary in attempts) {
            try {
                reader.reset()
                val res = reader.decode(binary, DECODE_HINTS)
                if (!res.text.isNullOrBlank()) return res.text
            } catch (_: NotFoundException) {
                // try next binarizer / inverted luminance
            } catch (_: Exception) {
                // try next attempt
            }
        }
        return null
    }

    private fun extractTightYPlane(
        buffer: ByteBuffer,
        width: Int,
        height: Int,
        rowStride: Int,
        pixelStride: Int
    ): ByteArray {
        buffer.rewind()
        if (pixelStride == 1 && rowStride == width) {
            val out = ByteArray(width * height)
            buffer.get(out, 0, out.size)
            return out
        }
        val out = ByteArray(width * height)
        val rowData = ByteArray(rowStride)
        for (row in 0 until height) {
            val remaining = buffer.remaining()
            if (remaining <= 0) break
            val toRead = minOf(rowStride, remaining)
            buffer.get(rowData, 0, toRead)
            val dstOffset = row * width
            if (pixelStride == 1) {
                System.arraycopy(rowData, 0, out, dstOffset, minOf(width, toRead))
            } else {
                for (col in 0 until width) {
                    val srcIdx = col * pixelStride
                    if (srcIdx < toRead) {
                        out[dstOffset + col] = rowData[srcIdx]
                    }
                }
            }
        }
        return out
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val matrix = Matrix().apply { postScale(ratio, ratio) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun addWhiteMargin(src: Bitmap, marginPx: Int): Bitmap {
        val out = Bitmap.createBitmap(src.width + marginPx * 2, src.height + marginPx * 2, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(src, marginPx.toFloat(), marginPx.toFloat(), null)
        return out
    }
}
