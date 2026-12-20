package com.example.print

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.example.data.model.ScannedPageDraft
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class PdfRenderInfo(
    val pageCount: Int,
    val fileSizeBytes: Long,
    val isReadable: Boolean,
    val errorMessage: String? = null
)

data class GeneratedScanPdfResult(
    val storedUriString: String,
    val fileSizeBytes: Long,
    val sha256Hash: String,
    val pageCount: Int
)

object PdfViewerEngine {

    private fun openDescriptor(context: Context, uriString: String): ParcelFileDescriptor? {
        if (uriString.isBlank()) return null
        val uri = Uri.parse(uriString)
        return if (uri.scheme == "file" && uri.path != null) {
            val f = File(uri.path!!)
            if (f.exists()) ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY) else null
        } else {
            context.contentResolver.openFileDescriptor(uri, "r")
        }
    }

    fun inspectPdf(context: Context, uriString: String): PdfRenderInfo {
        return try {
            val pfd = openDescriptor(context, uriString)
                ?: return PdfRenderInfo(0, 0L, false, "PDF file not available on device")
            pfd.use { fd ->
                val size = fd.statSize.coerceAtLeast(0L)
                PdfRenderer(fd).use { renderer ->
                    PdfRenderInfo(
                        pageCount = renderer.pageCount,
                        fileSizeBytes = size,
                        isReadable = renderer.pageCount > 0
                    )
                }
            }
        } catch (e: Exception) {
            PdfRenderInfo(0, 0L, false, e.localizedMessage ?: "Unable to open PDF")
        }
    }

    fun renderPageBitmap(
        context: Context,
        uriString: String,
        pageIndex: Int,
        targetWidthPx: Int = 1080
    ): Result<Bitmap> {
        return try {
            val pfd = openDescriptor(context, uriString)
                ?: return Result.failure(IllegalStateException("PDF file unavailable"))
            pfd.use { fd ->
                PdfRenderer(fd).use { renderer ->
                    if (renderer.pageCount <= 0) {
                        return Result.failure(IllegalStateException("Empty PDF"))
                    }
                    val safeIdx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(safeIdx).use { page ->
                        val ratio = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val w = targetWidthPx.coerceIn(360, 2200)
                        val h = (w * ratio).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        Result.success(bmp)
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

object MultiPageScannerEngine {

    fun loadScaledSourceBitmap(context: Context, uriString: String, maxDim: Int = 1800): Bitmap? {
        return try {
            val uri = Uri.parse(uriString)
            val bytes = if (uri.scheme == "file" && uri.path != null) {
                val f = File(uri.path!!)
                if (f.exists()) f.readBytes() else return null
            } else {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: Exception) {
            null
        }
    }

    fun applyPageEdits(source: Bitmap, draft: ScannedPageDraft): Bitmap {
        val left = (draft.cropLeftFrac.coerceIn(0f, 0.85f) * source.width).toInt()
        val top = (draft.cropTopFrac.coerceIn(0f, 0.85f) * source.height).toInt()
        val right = (draft.cropRightFrac.coerceIn(draft.cropLeftFrac + 0.1f, 1f) * source.width).toInt()
        val bottom = (draft.cropBottomFrac.coerceIn(draft.cropTopFrac + 0.1f, 1f) * source.height).toInt()
        val cropW = (right - left).coerceAtLeast(16)
        val cropH = (bottom - top).coerceAtLeast(16)

        val cropped = Bitmap.createBitmap(source, left, top, cropW, cropH)
        val rotated = if (draft.rotationDegrees % 360 != 0) {
            val matrix = Matrix().apply { postRotate(draft.rotationDegrees.toFloat()) }
            Bitmap.createBitmap(cropped, 0, 0, cropped.width, cropped.height, matrix, true)
        } else {
            cropped
        }

        val c = draft.contrastBoost.coerceIn(0.8f, 2.2f)
        if (c == 1.0f && !draft.grayscaleDocMode) return rotated

        val result = Bitmap.createBitmap(rotated.width, rotated.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val cm = ColorMatrix()
        if (draft.grayscaleDocMode) {
            cm.setSaturation(0f)
        }
        val translate = (-0.5f * c + 0.5f) * 255f
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, translate,
                0f, c, 0f, 0f, translate,
                0f, 0f, c, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.postConcat(contrastMatrix)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(rotated, 0f, 0f, paint)
        return result
    }

    fun buildMultiPagePdf(
        context: Context,
        drafts: List<ScannedPageDraft>,
        baseFileName: String
    ): Result<GeneratedScanPdfResult> {
        if (drafts.isEmpty()) {
            return Result.failure(IllegalArgumentException("Add at least one scanned page before exporting PDF"))
        }
        return try {
            val doc = PdfDocument()
            val pageW = 595
            val pageH = 842
            val margin = 24
            var renderedPages = 0

            drafts.forEachIndexed { idx, draft ->
                val raw = loadScaledSourceBitmap(context, draft.sourceUriString) ?: return@forEachIndexed
                val processed = applyPageEdits(raw, draft)
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                val maxW = (pageW - margin * 2).toFloat()
                val maxH = (pageH - margin * 2 - 20).toFloat()
                val scale = minOf(maxW / processed.width, maxH / processed.height)
                val drawW = (processed.width * scale).toInt().coerceAtLeast(1)
                val drawH = (processed.height * scale).toInt().coerceAtLeast(1)
                val dx = (pageW - drawW) / 2
                val dy = margin + ((maxH - drawH) / 2f).toInt()

                canvas.drawBitmap(
                    processed,
                    null,
                    Rect(dx, dy, dx + drawW, dy + drawH),
                    Paint(Paint.FILTER_BITMAP_FLAG)
                )
                val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.DKGRAY
                    textSize = 9f
                }
                canvas.drawText(
                    "E-Register • Scanned Page ${idx + 1} / ${drafts.size}",
                    margin.toFloat(),
                    (pageH - 12).toFloat(),
                    footerPaint
                )
                doc.finishPage(page)
                renderedPages++
            }

            if (renderedPages == 0) {
                doc.close()
                return Result.failure(IllegalStateException("Could not decode any scanned page image"))
            }

            val cleanName = baseFileName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "scanned_doc" }
            val outDir = File(context.filesDir, "optimized_docs").apply { mkdirs() }
            val outFile = File(outDir, "${cleanName}_${System.currentTimeMillis()}.pdf")
            FileOutputStream(outFile).use { fos ->
                doc.writeTo(fos)
            }
            doc.close()

            val bytes = outFile.readBytes()
            val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            Result.success(
                GeneratedScanPdfResult(
                    storedUriString = Uri.fromFile(outFile).toString(),
                    fileSizeBytes = bytes.size.toLong(),
                    sha256Hash = sha,
                    pageCount = renderedPages
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
