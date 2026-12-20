package com.example.print

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.util.Base64
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.CertificateDashboardAnalytics
import com.example.data.model.CertificateLifecycleStatus
import com.example.data.model.CertificateRecord
import com.example.data.model.CertificateStyle
import com.example.data.model.CertificateVersion
import com.example.security.QrCodeGenerator
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CertificatePageDimensions(
    val widthPt: Int,
    val heightPt: Int,
    val outerMarginPt: Float,
    val innerInsetPt: Float,
    val qrSizePt: Float,
    val signatureBoxWidthPt: Float
)

object CertificateLayoutMetrics {

    fun computePageDimensions(
        paperSize: String,
        orientation: String,
        signatureCount: Int = 2
    ): CertificatePageDimensions {
        val baseW = if (paperSize.equals("A5", ignoreCase = true)) 420 else 595
        val baseH = if (paperSize.equals("A5", ignoreCase = true)) 595 else 842
        val isPortrait = orientation.equals("PORTRAIT", ignoreCase = true)
        val widthPt = if (isPortrait) minOf(baseW, baseH) else maxOf(baseW, baseH)
        val heightPt = if (isPortrait) maxOf(baseW, baseH) else minOf(baseW, baseH)
        val outerMargin = if (baseW == 420) 20f else 28f
        val innerInset = outerMargin + 8f
        val qrSize = if (baseW == 420) 56f else 74f
        val sigSlots = signatureCount.coerceIn(1, 4)
        val availableSigWidth = (widthPt - outerMargin * 2f - qrSize - 44f).coerceAtLeast(140f)
        val sigBoxW = (availableSigWidth / sigSlots).coerceIn(70f, 165f)
        return CertificatePageDimensions(
            widthPt = widthPt,
            heightPt = heightPt,
            outerMarginPt = outerMargin,
            innerInsetPt = innerInset,
            qrSizePt = qrSize,
            signatureBoxWidthPt = sigBoxW
        )
    }

    fun buildVerificationQrPayload(verificationCode: String): String {
        return com.example.data.model.Phase6VerificationUtils.buildPublicVerificationUrl(verificationCode)
    }

    fun wrapParagraph(text: String, maxCharsPerLine: Int): List<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
        val limit = maxCharsPerLine.coerceAtLeast(18)
        val words = trimmed.split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            if (current.isEmpty()) {
                current.append(word)
            } else if (current.length + 1 + word.length <= limit) {
                current.append(' ').append(word)
            } else {
                lines += current.toString()
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines += current.toString()
        return lines
    }
}

object CertificatePdfGenerator {

    fun decodeSignatureDataUri(dataUri: String): Bitmap? {
        val raw = dataUri.trim()
        if (raw.isEmpty()) return null
        return try {
            val base64Part = if (raw.contains("base64,")) {
                raw.substringAfter("base64,")
            } else {
                raw
            }
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun encodeSignatureUriToBase64(context: Context, uri: Uri, maxChars: Int = 14_800): Result<String> {
        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Result.failure(IllegalStateException("Unable to open signature image"))
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 360 || bounds.outHeight / sample > 140) {
                sample *= 2
            }
            val decoded = BitmapFactory.decodeByteArray(
                rawBytes,
                0,
                rawBytes.size,
                BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return Result.failure(IllegalStateException("Could not decode image file"))

            val targetW = decoded.width.coerceIn(40, 220)
            val ratio = decoded.height.toFloat() / decoded.width.coerceAtLeast(1).toFloat()
            val targetH = (targetW * ratio).toInt().coerceIn(20, 84)
            val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            if (scaled !== decoded) decoded.recycle()

            // Flatten alpha onto white background so JPEG is crisp and clean
            val flat = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(flat)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(scaled, 0f, 0f, null)
            scaled.recycle()

            var quality = 76
            var dataUri = ""
            while (quality >= 25) {
                val baos = ByteArrayOutputStream()
                flat.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                dataUri = "data:image/jpeg;base64,$b64"
                if (dataUri.length <= maxChars) break
                quality -= 12
            }
            flat.recycle()
            if (dataUri.length > maxChars) {
                return Result.failure(IllegalArgumentException("Signature image too complex. Please choose a simpler signature crop."))
            }
            Result.success(dataUri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun safeColor(hex: String?, fallback: String): Int {
        return try {
            if (!hex.isNullOrBlank() && hex.startsWith("#")) Color.parseColor(hex)
            else Color.parseColor(fallback)
        } catch (_: Exception) {
            Color.parseColor(fallback)
        }
    }

    fun generateCertificatePdf(
        context: Context,
        certificate: CertificateRecord,
        version: CertificateVersion,
        workspaceName: String
    ): Result<File> {
        return try {
            val signatures = certificate.typedSignatures()
            val metrics = CertificateLayoutMetrics.computePageDimensions(
                paperSize = version.paperSize,
                orientation = version.orientation,
                signatureCount = signatures.size.coerceAtLeast(1)
            )
            val pdf = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(metrics.widthPt, metrics.heightPt, 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            val bengaliTypeface = ResourcesCompat.getFont(context, R.font.noto_sans_bengali) ?: Typeface.DEFAULT
            val interTypeface = ResourcesCompat.getFont(context, R.font.inter) ?: Typeface.DEFAULT
            val baseTypeface = when (version.language) {
                "en" -> if (version.fontStyle == "SERIF_CLASSIC") Typeface.SERIF else interTypeface
                else -> bengaliTypeface
            }

            val style = CertificateStyle.fromRaw(version.style)
            val primaryColor = safeColor(version.primaryColorHex, style.primaryHex)
            val accentColor = safeColor(version.accentColorHex, style.accentHex)

            // Cream-tinted certificate canvas
            canvas.drawColor(Color.parseColor("#FDFCF8"))

            val outer = metrics.outerMarginPt
            val inner = metrics.innerInsetPt
            val rightOuter = metrics.widthPt - outer
            val bottomOuter = metrics.heightPt - outer
            val rightInner = metrics.widthPt - inner
            val bottomInner = metrics.heightPt - inner
            val centerX = metrics.widthPt / 2f

            val outerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryColor
                this.style = Paint.Style.STROKE
                strokeWidth = if (version.borderStyle == "MINIMAL_THIN") 1.8f else 3.2f
            }
            val innerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                this.style = Paint.Style.STROKE
                strokeWidth = 1.2f
            }
            canvas.drawRect(outer, outer, rightOuter, bottomOuter, outerStroke)
            if (version.borderStyle != "MINIMAL_THIN") {
                canvas.drawRect(inner, inner, rightInner, bottomInner, innerStroke)
            }

            // Corner emblem accents for Classic/Premium styles
            if (style == CertificateStyle.CLASSIC || style == CertificateStyle.PREMIUM) {
                val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    this.style = Paint.Style.FILL
                }
                val r = 4.5f
                canvas.drawCircle(inner + 8f, inner + 8f, r, cornerPaint)
                canvas.drawCircle(rightInner - 8f, inner + 8f, r, cornerPaint)
                canvas.drawCircle(inner + 8f, bottomInner - 8f, r, cornerPaint)
                canvas.drawCircle(rightInner - 8f, bottomInner - 8f, r, cornerPaint)
            }

            // Optional app logo emblem top-center
            val logoBmp = runCatching {
                BitmapFactory.decodeResource(context.resources, R.drawable.ic_ics_brand_symbol)
            }.getOrNull()
            var cursorY = inner + 22f
            if (logoBmp != null) {
                val logoSize = if (metrics.widthPt < 500) 28f else 36f
                canvas.drawBitmap(
                    logoBmp,
                    null,
                    RectF(centerX - logoSize / 2f, cursorY, centerX + logoSize / 2f, cursorY + logoSize),
                    Paint(Paint.FILTER_BITMAP_FLAG)
                )
                logoBmp.recycle()
                cursorY += logoSize + 10f
            }

            val orgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryColor
                textSize = if (metrics.widthPt < 500) 11f else 13f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(baseTypeface, Typeface.BOLD)
            }
            val headerLabel = version.headerNote.ifBlank { workspaceName.ifBlank { "E-Register" } }
            canvas.drawText(headerLabel, centerX, cursorY, orgPaint)
            cursorY += 16f

            val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = if (metrics.widthPt < 500) 8.5f else 10f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(baseTypeface, Typeface.BOLD)
            }
            val cat = certificate.categoryEnum()
            val catText = when (version.language) {
                "bn" -> cat.labelBn
                "en" -> cat.labelEn.uppercase(Locale.US)
                else -> "${cat.labelBn} • ${cat.labelEn.uppercase(Locale.US)}"
            }
            canvas.drawText(catText, centerX, cursorY, subtitlePaint)
            cursorY += 24f

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryColor
                textSize = if (metrics.widthPt < 500) 17f else 22f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(baseTypeface, Typeface.BOLD)
            }
            val headingText = when (version.language) {
                "bn" -> cat.defaultTitleBn
                "en" -> certificate.title.ifBlank { cat.defaultTitleEn }
                else -> certificate.title.ifBlank { "${cat.defaultTitleBn} / ${cat.defaultTitleEn}" }
            }
            canvas.drawText(headingText.take(64), centerX, cursorY, titlePaint)
            cursorY += 18f

            val introPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#475569")
                textSize = if (metrics.widthPt < 500) 9.5f else 11f
                textAlign = Paint.Align.CENTER
                typeface = baseTypeface
            }
            val presentedText = when (version.language) {
                "bn" -> "এই সম্মাননা সনদ সাদরে প্রদান করা হলো"
                else -> "THIS CERTIFICATE IS PROUDLY PRESENTED TO"
            }
            canvas.drawText(presentedText, centerX, cursorY, introPaint)
            cursorY += 28f

            val recipientPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = if (metrics.widthPt < 500) 19f else 25f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(baseTypeface, Typeface.BOLD)
            }
            canvas.drawText(certificate.recipientDisplayName.take(48), centerX, cursorY, recipientPaint)
            cursorY += 10f

            // Accent underline beneath recipient name
            val lineHalf = (metrics.widthPt * 0.24f).coerceAtLeast(80f)
            canvas.drawLine(centerX - lineHalf, cursorY, centerX + lineHalf, cursorY, innerStroke)
            cursorY += 16f

            if (certificate.recipientOrgUnit.isNotBlank()) {
                canvas.drawText(certificate.recipientOrgUnit.take(64), centerX, cursorY, introPaint)
                cursorY += 18f
            }

            // Achievement body paragraph
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
                textSize = if (metrics.widthPt < 500) 9.5f else 11f
                textAlign = Paint.Align.CENTER
                typeface = baseTypeface
            }
            val maxChars = if (version.orientation == "PORTRAIT") 52 else 82
            val bodyLines = CertificateLayoutMetrics.wrapParagraph(certificate.description, maxChars).take(4)
            for (line in bodyLines) {
                canvas.drawText(line, centerX, cursorY, bodyPaint)
                cursorY += 15f
            }

            // Metadata row (Certificate No, Issuing Date, Period)
            cursorY += 8f
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#334155")
                textSize = if (metrics.widthPt < 500) 8f else 9.2f
                textAlign = Paint.Align.CENTER
                typeface = baseTypeface
            }
            val metaLine = buildString {
                append("Cert No: ${certificate.certificateNumber}")
                append("   •   Issued: ${certificate.issuingDate}")
                if (certificate.periodLabel.isNotBlank()) append("   •   Period: ${certificate.periodLabel}")
                append("   •   v${version.versionNumber}")
            }
            canvas.drawText(metaLine, centerX, cursorY, metaPaint)

            // Bottom section: Approver Signatures + Gold Seal + QR Verification Code
            val sigBaselineY = bottomInner - 42f
            val qrSize = metrics.qrSizePt
            val qrLeft = rightInner - qrSize - 16f
            val qrTop = bottomInner - qrSize - 24f

            if (version.showSignatures) {
                val sigList = signatures.take(3)
                val sigCount = sigList.size.coerceAtLeast(1)
                val sigGap = 14f
                val sigAreaLeft = inner + 18f
                val sigAreaWidth = ((if (version.showQrCode) qrLeft - 18f else rightInner - 18f) - sigAreaLeft).coerceAtLeast(120f)
                val boxW = ((sigAreaWidth - sigGap * (sigCount - 1)) / sigCount).coerceAtLeast(64f)
                val sigLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = primaryColor
                    strokeWidth = 1f
                }
                val sigTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#1E293B")
                    textSize = if (metrics.widthPt < 500) 7f else 8.2f
                    typeface = Typeface.create(baseTypeface, Typeface.BOLD)
                }
                val sigSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#475569")
                    textSize = if (metrics.widthPt < 500) 6.5f else 7.5f
                    typeface = baseTypeface
                }
                sigList.forEachIndexed { idx, sig ->
                    val sx = sigAreaLeft + idx * (boxW + sigGap)
                    val sigBmp = decodeSignatureDataUri(sig.signatureImageData)
                    if (sigBmp != null) {
                        val dest = RectF(sx + 4f, sigBaselineY - 30f, sx + minOf(boxW - 4f, 92f), sigBaselineY - 3f)
                        canvas.drawBitmap(sigBmp, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
                        sigBmp.recycle()
                    }
                    canvas.drawLine(sx, sigBaselineY, sx + boxW, sigBaselineY, sigLinePaint)
                    canvas.drawText(sig.approverName.take(24), sx, sigBaselineY + 10f, sigTextPaint)
                    canvas.drawText(
                        "${sig.approverDesignation.take(20)} • ${sig.signedDate}",
                        sx,
                        sigBaselineY + 19f,
                        sigSubPaint
                    )
                }
            }

            if (version.showQrCode && certificate.verificationCode.isNotBlank()) {
                val qrPayload = CertificateLayoutMetrics.buildVerificationQrPayload(certificate.verificationCode)
                val qrBmp = QrCodeGenerator.renderBitmap(
                    content = qrPayload,
                    sizePx = 320,
                    darkColor = primaryColor,
                    lightColor = Color.WHITE
                )
                canvas.drawBitmap(
                    qrBmp,
                    null,
                    RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize),
                    Paint(Paint.FILTER_BITMAP_FLAG)
                )
                qrBmp.recycle()

                val qrLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = primaryColor
                    textSize = 7.2f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(interTypeface, Typeface.BOLD)
                }
                canvas.drawText(
                    certificate.verificationCode,
                    qrLeft + qrSize / 2f,
                    qrTop + qrSize + 10f,
                    qrLabelPaint
                )
            }

            // Footer verification digest
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 7f
                textAlign = Paint.Align.LEFT
                typeface = interTypeface
            }
            val footerNote = version.footerNote.ifBlank { "Verified via E-Register QR Ledger" }
            canvas.drawText(
                "$footerNote  •  SHA-256: ${certificate.sha256Digest.take(16)}...",
                inner + 14f,
                bottomInner - 8f,
                footerPaint
            )

            // Revoked / Superseded status watermark
            val statusEnum = certificate.statusEnum()
            if (statusEnum != CertificateLifecycleStatus.ISSUED) {
                canvas.save()
                canvas.rotate(-22f, centerX, metrics.heightPt / 2f)
                val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(65, 185, 28, 28)
                    textSize = 44f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(interTypeface, Typeface.BOLD)
                }
                canvas.drawText(statusEnum.name, centerX, metrics.heightPt / 2f, wmPaint)
                canvas.restore()
            }

            pdf.finishPage(page)

            val dir = File(context.cacheDir, "certificates").apply { mkdirs() }
            val cleanNo = certificate.certificateNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val outFile = File(dir, "${cleanNo}_v${version.versionNumber}.pdf")
            FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
            pdf.close()
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun generateCertificateHistoryPdf(
        context: Context,
        certificates: List<CertificateRecord>,
        analytics: CertificateDashboardAnalytics,
        workspaceName: String,
        language: AppLanguage
    ): Result<File> {
        return try {
            val pdf = PdfDocument()
            val pageW = 595
            val pageH = 842
            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val tf = ResourcesCompat.getFont(
                context,
                if (language == AppLanguage.BENGALI) R.font.noto_sans_bengali else R.font.inter
            ) ?: Typeface.DEFAULT

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0D3B66")
                textSize = 16f
                typeface = Typeface.create(tf, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#475569")
                textSize = 10f
                typeface = tf
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
                textSize = 9.5f
                typeface = tf
            }
            val margin = 36f
            var y = 48f

            val heading = if (language == AppLanguage.BENGALI) {
                "ই-রেজিস্টার সার্টিফিকেট ইতিহাস ও পরিসংখ্যান"
            } else {
                "E-Register Certificate History & Analytics"
            }
            canvas.drawText(heading, margin, y, titlePaint)
            y += 18f
            val dateNow = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            canvas.drawText("${workspaceName.ifBlank { "E-Register" }} • Exported $dateNow", margin, y, subPaint)
            y += 22f

            canvas.drawText(
                "Issued: ${analytics.totalIssued} | Pending: ${analytics.pendingApproval} | Approved Ready: ${analytics.approvedReadyToIssue} | Rejected: ${analytics.rejectedApplications} | Revoked/Superseded: ${analytics.revokedOrSuperseded}",
                margin,
                y,
                bodyPaint
            )
            y += 20f

            val divPaint = Paint().apply {
                color = Color.parseColor("#CBD5E1")
                strokeWidth = 1f
            }
            canvas.drawLine(margin, y, pageW - margin, y, divPaint)
            y += 16f

            certificates.take(28).forEach { cert ->
                if (y < pageH - 42f) {
                    val line = "${cert.certificateNumber} | ${cert.verificationCode} | ${cert.recipientDisplayName.take(22)} | ${cert.categoryEnum().label(language)} | ${cert.issuingDate} | ${cert.status}"
                    canvas.drawText(line, margin, y, bodyPaint)
                    y += 16f
                }
            }

            pdf.finishPage(page)
            val dir = File(context.cacheDir, "certificates").apply { mkdirs() }
            val outFile = File(dir, "certificate_history_${System.currentTimeMillis()}.pdf")
            FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
            pdf.close()
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun printCertificatePdf(context: Context, pdfFile: File, jobName: String, orientation: String = "LANDSCAPE") {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(jobName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        val mediaSize = if (orientation.equals("PORTRAIT", ignoreCase = true)) {
            PrintAttributes.MediaSize.ISO_A4
        } else {
            PrintAttributes.MediaSize.ISO_A4.asLandscape()
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(mediaSize)
            .build()
        printManager.print(jobName, adapter, attrs)
    }
}
