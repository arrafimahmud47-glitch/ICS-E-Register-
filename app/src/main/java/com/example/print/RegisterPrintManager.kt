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
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.ActivityRecord
import com.example.data.model.AdminReport
import com.example.data.model.AdminSystemOverview
import com.example.data.model.AggregateAnalyticsSummary
import com.example.data.model.AppLanguage
import com.example.data.model.ArchiveDocument
import com.example.data.model.ColumnTemplate
import com.example.data.model.ConsolidatedReportSummary
import com.example.data.model.CustomRegisterSchema
import com.example.data.model.CustomReportDesign
import com.example.data.model.DecisionTask
import com.example.data.model.FinancialTransaction
import com.example.data.model.LibraryBookRecord
import com.example.data.model.MeetingRecord
import com.example.data.model.NoteRecord
import com.example.data.model.NotebookDesignConfig
import com.example.data.model.NotebookDesignPreset
import com.example.data.model.NotebookPageStyle
import com.example.data.model.Phase9AdminAnalyticsEngine
import com.example.data.model.ReportCalculations
import com.example.data.model.ReportPrintLayoutStyle
import com.example.data.model.ReportSectionKey
import com.example.data.model.ReportSignatureEntry
import com.example.data.model.ReportWorkflowStatus
import com.example.data.model.TransactionType
import com.example.export.RegisterExportManager
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PrintTemplateType(
    val titleBn: String,
    val titleEn: String,
    val code: String
) {
    WEEKLY_REPORT("সাপ্তাহিক প্রতিবেদন", "Weekly Report", "RPT-WK"),
    MONTHLY_REPORT("মাসিক প্রশাসনিক প্রতিবেদন", "Monthly Report", "RPT-MON"),
    ANNUAL_REPORT("বার্ষিক প্রতিবেদন", "Annual Report", "RPT-ANN"),
    MEETING_REGISTER("সভা রেজিস্টার", "Meeting Register", "REG-MTG"),
    GENERAL_NOTEBOOK("সাধারণ নোটবুক", "General Notebook", "REG-NB"),
    ACTIVITY_REGISTER("সাধারণ কার্যক্রম রেজিস্টার", "General Activity Register", "REG-ACT"),
    INCOME_REGISTER("আয় রেজিস্টার", "Income Register", "REG-INC"),
    EXPENDITURE_REGISTER("ব্যয় রেজিস্টার", "Expense Register", "REG-EXP"),
    CASHBOOK("নগদ বহি (ক্যাশবুক)", "Cashbook", "REG-CB"),
    DOCUMENT_INDEX("নথি রেজিস্টার", "Document Register", "REG-DOC"),
    LIBRARY_REGISTER("পাঠাগার রেজিস্টার", "Library Register", "REG-LIB"),
    GENERAL_ADMIN_SUMMARY("সাধারণ প্রশাসনিক সারসংক্ষেপ", "General Administrative Summary", "RPT-ADM"),
    DECISION_REGISTER("সিদ্ধান্ত ও কার্যবিবরণী রেজিস্টার", "Decision Register", "REG-DEC");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) titleBn else titleEn
}

enum class PaperSizeOption(val label: String, val widthPt: Int, val heightPt: Int) {
    A4("A4", 595, 842),
    A5("A5", 420, 595),
    CUSTOM("Custom", 595, 842)
}

enum class PageOrientationOption(val labelBn: String, val labelEn: String) {
    PORTRAIT("পোর্ট্রেট", "Portrait"),
    LANDSCAPE("ল্যান্ডস্কেপ", "Landscape");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn
}

data class PrintSpec(
    val template: PrintTemplateType,
    val paperSize: PaperSizeOption = PaperSizeOption.A4,
    val orientation: PageOrientationOption = PageOrientationOption.PORTRAIT,
    val language: AppLanguage = AppLanguage.BENGALI,
    val workspaceName: String = "E-Register",
    val dateRangeLabel: String = "2026-12",
    val includeSignatures: Boolean = true,
    val selectedPageIndices: Set<Int> = emptySet(),
    val openingBalancePaisa: Long = 0L,
    val customTitle: String? = null,
    val customHeaderColorHex: String? = null,
    val customFooterText: String? = null,
    val fontSizePt: Int? = null,
    val customWidthPt: Int = 595,
    val customHeightPt: Int = 842,
    val blankTemplateMode: Boolean = false,
    val printOnlyMonochrome: Boolean = false,
    val selectedSections: Set<String> = emptySet()
)

data class RegisterPrintPayload(
    val notes: List<NoteRecord> = emptyList(),
    val meetings: List<MeetingRecord> = emptyList(),
    val activities: List<ActivityRecord> = emptyList(),
    val transactions: List<FinancialTransaction> = emptyList(),
    val decisions: List<DecisionTask> = emptyList(),
    val documents: List<ArchiveDocument> = emptyList(),
    val libraryBooks: List<LibraryBookRecord> = emptyList(),
    val signatures: List<ReportSignatureEntry> = emptyList(),
    val singleNote: NoteRecord? = null,
    val singleMeeting: MeetingRecord? = null,
    val adminReports: List<AdminReport> = emptyList()
)

object RegisterPrintManager {

    private fun formatBdt(paisa: Long): String {
        val sign = if (paisa < 0) "-" else ""
        val abs = kotlin.math.abs(paisa)
        val taka = abs / 100
        val rem = abs % 100
        return String.format(Locale.US, "%s৳ %,d.%02d", sign, taka, rem)
    }

    fun resolvePageDimensionsPt(spec: PrintSpec): Pair<Int, Int> {
        val baseW = if (spec.paperSize == PaperSizeOption.CUSTOM) spec.customWidthPt.coerceIn(250, 2000) else spec.paperSize.widthPt
        val baseH = if (spec.paperSize == PaperSizeOption.CUSTOM) spec.customHeightPt.coerceIn(250, 3000) else spec.paperSize.heightPt
        return if (spec.orientation == PageOrientationOption.PORTRAIT) {
            minOf(baseW, baseH) to maxOf(baseW, baseH)
        } else {
            maxOf(baseW, baseH) to minOf(baseW, baseH)
        }
    }

    fun buildPdfFile(
        context: Context,
        spec: PrintSpec,
        payload: RegisterPrintPayload
    ): File {
        val outFile = File(context.cacheDir, "ics_register_preview.pdf")
        val pdf = PdfDocument()

        val (pageWidth, pageHeight) = resolvePageDimensionsPt(spec)

        val bengaliTypeface = ResourcesCompat.getFont(context, R.font.noto_sans_bengali) ?: Typeface.DEFAULT
        val interTypeface = ResourcesCompat.getFont(context, R.font.inter) ?: Typeface.DEFAULT
        val bodyTypeface = if (spec.language == AppLanguage.BENGALI) bengaliTypeface else interTypeface

        val margin = if (spec.paperSize == PaperSizeOption.A5) 26f else 36f
        val headerHeight = 68f
        val footerHeight = if (spec.includeSignatures) 64f else 34f
        val contentWidth = pageWidth - margin * 2f

        val (columns, rows, summaryBanner) = extractTableData(spec, payload)

        val primaryColor = if (spec.printOnlyMonochrome) {
            Color.parseColor("#111827")
        } else {
            safeParseColor(spec.customHeaderColorHex, "#1B4332")
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            textSize = if (spec.paperSize == PaperSizeOption.A5) 13f else 16f
            typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#374151")
            textSize = if (spec.paperSize == PaperSizeOption.A5) 8.5f else 10f
            typeface = bodyTypeface
        }
        val headerCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (spec.paperSize == PaperSizeOption.A5) 8f else 9.5f
            typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
        }
        val baseBodyPt = spec.fontSizePt?.toFloat()?.coerceIn(7f, 14f)
            ?: if (spec.paperSize == PaperSizeOption.A5) 7.5f else 9f
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = baseBodyPt
            typeface = bodyTypeface
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(if (spec.printOnlyMonochrome) "#374151" else "#9CA3AF")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val headerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            style = Paint.Style.FILL
        }
        val zebraFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(if (spec.printOnlyMonochrome) "#F3F4F6" else "#F5F2EB")
            style = Paint.Style.FILL
        }
        val goldLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(if (spec.printOnlyMonochrome) "#111827" else "#C9A227")
            strokeWidth = 1.6f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B5563")
            textSize = if (spec.paperSize == PaperSizeOption.A5) 7.5f else 8.5f
            typeface = bodyTypeface
        }

        val colWidths = computeColumnWidths(columns.size, contentWidth)
        val tableHeaderH = 24f
        val lineHeight = (baseBodyPt + 4f).coerceAtLeast(11f)

        // Paginate rows dynamically based on wrapped text height
        val pagesRows = mutableListOf<List<List<String>>>()
        var currentRows = mutableListOf<List<String>>()
        val maxContentBottom = pageHeight - margin - footerHeight
        var cursorY = margin + headerHeight + (if (summaryBanner.isNotBlank()) 24f else 0f) + tableHeaderH

        for (row in rows) {
            val rowH = measureRowHeight(row, colWidths, cellPaint, lineHeight)
            if (cursorY + rowH > maxContentBottom && currentRows.isNotEmpty()) {
                pagesRows.add(currentRows)
                currentRows = mutableListOf()
                cursorY = margin + headerHeight + tableHeaderH
            }
            currentRows.add(row)
            cursorY += rowH
        }
        if (currentRows.isNotEmpty() || pagesRows.isEmpty()) {
            pagesRows.add(currentRows)
        }

        val totalPages = pagesRows.size
        val nowDate = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

        val selectedIndices = if (spec.selectedPageIndices.isEmpty()) {
            (0 until totalPages).toSet()
        } else {
            spec.selectedPageIndices.filter { it in 0 until totalPages }.toSet()
                .ifEmpty { (0 until totalPages).toSet() }
        }

        var outputPageNum = 1
        pagesRows.forEachIndexed { idx, pageRowList ->
            if (idx !in selectedIndices) return@forEachIndexed

            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, outputPageNum).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            // Draw subtle page frame
            canvas.drawColor(Color.WHITE)

            // Header
            canvas.drawText(spec.workspaceName, margin, margin + 16f, titlePaint)
            val rightMeta = "${spec.template.code} | ${spec.dateRangeLabel}"
            val metaW = subtitlePaint.measureText(rightMeta)
            canvas.drawText(rightMeta, pageWidth - margin - metaW, margin + 16f, subtitlePaint)

            canvas.drawText(spec.customTitle?.ifBlank { null } ?: spec.template.label(spec.language), margin, margin + 36f, subtitlePaint)
            val dateLabel = if (spec.language == AppLanguage.BENGALI) "তারিখ: $nowDate" else "Generated: $nowDate"
            val dateW = subtitlePaint.measureText(dateLabel)
            canvas.drawText(dateLabel, pageWidth - margin - dateW, margin + 36f, subtitlePaint)

            canvas.drawLine(margin, margin + 46f, pageWidth - margin, margin + 46f, goldLinePaint)

            var y = margin + headerHeight - 8f
            if (idx == 0 && summaryBanner.isNotBlank()) {
                val bannerRect = RectF(margin, y, pageWidth - margin, y + 20f)
                canvas.drawRect(bannerRect, zebraFillPaint)
                canvas.drawRect(bannerRect, borderPaint)
                canvas.drawText(summaryBanner, margin + 8f, y + 13.5f, cellPaint)
                y += 26f
            }

            // Repeated Table Header on every page
            drawRow(
                canvas = canvas,
                cells = columns,
                colWidths = colWidths,
                startX = margin,
                topY = y,
                rowHeight = tableHeaderH,
                textPaint = headerCellPaint,
                fillPaint = headerFillPaint,
                borderPaint = borderPaint,
                lineHeight = lineHeight
            )
            y += tableHeaderH

            // Data rows
            pageRowList.forEachIndexed { rIdx, row ->
                val rowH = measureRowHeight(row, colWidths, cellPaint, lineHeight)
                drawRow(
                    canvas = canvas,
                    cells = row,
                    colWidths = colWidths,
                    startX = margin,
                    topY = y,
                    rowHeight = rowH,
                    textPaint = cellPaint,
                    fillPaint = if (rIdx % 2 == 1) zebraFillPaint else null,
                    borderPaint = borderPaint,
                    lineHeight = lineHeight
                )
                y += rowH
            }

            // Footer & Signatures
            val footerTop = pageHeight - margin - footerHeight
            if (spec.includeSignatures) {
                drawConfiguredSignatures(
                    canvas = canvas,
                    entries = payload.signatures,
                    fallbackLabels = if (spec.language == AppLanguage.BENGALI) {
                        listOf("প্রস্তুতকারীর স্বাক্ষর", "যাচাইকারীর স্বাক্ষর", "অনুমোদনকারীর স্বাক্ষর")
                    } else {
                        listOf("Prepared By", "Verified By", "Approved By")
                    },
                    margin = margin,
                    contentWidth = contentWidth,
                    baselineY = footerTop + 26f,
                    language = spec.language,
                    borderPaint = borderPaint,
                    textPaint = footerPaint
                )
            }

            val pageNumText = if (spec.language == AppLanguage.BENGALI) {
                "পৃষ্ঠা ${idx + 1} / $totalPages (${spec.paperSize.label})"
            } else {
                "Page ${idx + 1} of $totalPages (${spec.paperSize.label})"
            }
            val pnW = footerPaint.measureText(pageNumText)
            val footerBottomY = pageHeight - margin + 6f
            canvas.drawLine(margin, footerBottomY - 14f, pageWidth - margin, footerBottomY - 14f, borderPaint)
            canvas.drawText(spec.customFooterText?.ifBlank { null } ?: "E-Register", margin, footerBottomY, footerPaint)
            canvas.drawText(pageNumText, pageWidth - margin - pnW, footerBottomY, footerPaint)

            pdf.finishPage(page)
            outputPageNum++
        }

        FileOutputStream(outFile).use { fos ->
            pdf.writeTo(fos)
        }
        pdf.close()
        return outFile
    }

    private fun safeParseColor(hex: String?, fallback: String): Int {
        return try {
            Color.parseColor(hex?.takeIf { it.startsWith("#") } ?: fallback)
        } catch (_: Exception) {
            Color.parseColor(fallback)
        }
    }

    fun buildDesignedNotebookPdf(
        context: Context,
        design: NotebookDesignConfig,
        notes: List<NoteRecord>,
        language: AppLanguage
    ): File {
        val outFile = File(context.cacheDir, "ics_designed_notebook.pdf")
        val pdf = PdfDocument()

        val paper = if (design.paperSize == "A5") PaperSizeOption.A5 else PaperSizeOption.A4
        val portrait = design.orientation != "LANDSCAPE"
        val pageWidth = if (portrait) paper.widthPt else paper.heightPt
        val pageHeight = if (portrait) paper.heightPt else paper.widthPt

        val bengaliTypeface = ResourcesCompat.getFont(context, R.font.noto_sans_bengali) ?: Typeface.DEFAULT
        val interTypeface = ResourcesCompat.getFont(context, R.font.inter) ?: Typeface.DEFAULT
        val bodyTypeface = if (language == AppLanguage.BENGALI) bengaliTypeface else interTypeface

        val preset = design.presetEnum()
        val primaryColor = safeParseColor(design.primaryColorHex, preset.primaryHex)
        val accentColor = safeParseColor(design.accentColorHex, preset.accentHex)
        val paperBgColor = safeParseColor(preset.paperHex, "#FFFFFF")

        val margin = design.marginPt.toFloat().coerceIn(16f, 72f)
        val contentWidth = (pageWidth - margin * 2f).coerceAtLeast(120f)
        val fontSize = design.fontSizePt.toFloat().coerceIn(8f, 18f)
        val lineHeight = (fontSize * 1.65f).coerceAtLeast(15f)
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        val coverTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (fontSize * 2.1f).coerceIn(18f, 30f)
            typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
        }
        val coverSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E5E7EB")
            textSize = (fontSize * 1.15f).coerceIn(10f, 16f)
            typeface = bodyTypeface
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            textSize = (fontSize * 1.25f).coerceIn(11f, 20f)
            typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = fontSize
            typeface = bodyTypeface
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B5563")
            textSize = (fontSize * 0.85f).coerceIn(7.5f, 12f)
            typeface = bodyTypeface
        }
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.7f
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            strokeWidth = 1.8f
        }

        var pageNo = 1

        // 1. Optional Cover Page
        if (design.includeCoverPage) {
            val coverInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNo++).create()
            val coverPage = pdf.startPage(coverInfo)
            val c = coverPage.canvas
            c.drawColor(primaryColor)

            // Outer gold/accent border
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            c.drawRect(margin * 0.7f, margin * 0.7f, pageWidth - margin * 0.7f, pageHeight - margin * 0.7f, borderPaint)

            // Accent spine bar
            val spinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                style = Paint.Style.FILL
            }
            c.drawRect(margin * 0.7f, margin * 0.7f, margin * 0.7f + 12f, pageHeight - margin * 0.7f, spinePaint)

            val titleLines = wrapText(design.coverTitle, coverTitlePaint, contentWidth - 40f)
            var ty = pageHeight * 0.34f
            titleLines.forEach { line ->
                c.drawText(line, margin + 20f, ty, coverTitlePaint)
                ty += coverTitlePaint.textSize * 1.35f
            }
            c.drawLine(margin + 20f, ty + 6f, pageWidth - margin - 20f, ty + 6f, accentPaint)
            ty += 28f
            if (design.coverSubtitle.isNotBlank()) {
                val subLines = wrapText(design.coverSubtitle, coverSubPaint, contentWidth - 40f)
                subLines.forEach { line ->
                    c.drawText(line, margin + 20f, ty, coverSubPaint)
                    ty += coverSubPaint.textSize * 1.4f
                }
            }

            val badgeText = "${preset.label(language)} • ${paper.label} • ${design.pageStyleEnum().label(language)}"
            c.drawText(badgeText, margin + 20f, pageHeight - margin - 36f, coverSubPaint)
            c.drawText("E-Register • ${if (design.showDateField) todayStr else ""}", margin + 20f, pageHeight - margin - 14f, coverSubPaint)

            pdf.finishPage(coverPage)
        }

        // 2. Inner Ruled / Blank / Grid Pages with Notes or Blank Printable Lines
        val wrappedBodyLines = mutableListOf<String>()
        if (notes.isNotEmpty()) {
            notes.take(25).forEach { note ->
                wrappedBodyLines.add("■ ${note.title} (${note.dateLabel})")
                wrappedBodyLines.addAll(wrapText(note.content, bodyPaint, contentWidth))
                wrappedBodyLines.add("")
            }
        }

        val headerAreaH = 44f
        val footerAreaH = 28f
        val usableTop = margin + headerAreaH
        val usableBottom = pageHeight - margin - footerAreaH
        val linesPerPage = ((usableBottom - usableTop) / lineHeight).toInt().coerceAtLeast(8)

        val chunks = if (wrappedBodyLines.isEmpty()) {
            listOf(emptyList<String>())
        } else {
            wrappedBodyLines.chunked(linesPerPage)
        }

        val totalInner = chunks.size
        chunks.forEachIndexed { idx, linesForPage ->
            val pInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNo++).create()
            val p = pdf.startPage(pInfo)
            val c = p.canvas
            c.drawColor(paperBgColor)

            // Draw page background grid / rules
            when (design.pageStyleEnum()) {
                NotebookPageStyle.RULED -> {
                    var ry = usableTop + lineHeight
                    while (ry <= usableBottom) {
                        c.drawLine(margin, ry, pageWidth - margin, ry, rulePaint)
                        ry += lineHeight
                    }
                    // Left red/accent margin rule
                    val marginRule = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = accentColor
                        alpha = 140
                        strokeWidth = 1.0f
                    }
                    c.drawLine(margin + 18f, usableTop, margin + 18f, usableBottom, marginRule)
                }
                NotebookPageStyle.GRID -> {
                    val step = lineHeight.coerceIn(14f, 24f)
                    var gy = usableTop
                    while (gy <= usableBottom) {
                        c.drawLine(margin, gy, pageWidth - margin, gy, rulePaint)
                        gy += step
                    }
                    var gx = margin
                    while (gx <= pageWidth - margin) {
                        c.drawLine(gx, usableTop, gx, usableBottom, rulePaint)
                        gx += step
                    }
                }
                NotebookPageStyle.BLANK -> {
                    val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = rulePaint.color
                        style = Paint.Style.STROKE
                        strokeWidth = 0.7f
                    }
                    c.drawRect(margin, usableTop, pageWidth - margin, usableBottom, boxPaint)
                }
            }

            // Header
            val heading = design.pageHeading.ifBlank { design.coverTitle }
            c.drawText(heading, margin, margin + 16f, headingPaint)
            if (design.showDateField) {
                val dateTxt = if (language == AppLanguage.BENGALI) "তারিখ: $todayStr" else "Date: $todayStr"
                val dw = metaPaint.measureText(dateTxt)
                c.drawText(dateTxt, pageWidth - margin - dw, margin + 16f, metaPaint)
            }
            c.drawLine(margin, margin + 26f, pageWidth - margin, margin + 26f, accentPaint)

            // Body lines
            val textStartX = if (design.pageStyleEnum() == NotebookPageStyle.RULED) margin + 24f else margin + 6f
            var y = usableTop + lineHeight - 4f
            linesForPage.forEach { line ->
                if (y <= usableBottom) {
                    c.drawText(line, textStartX, y, bodyPaint)
                    y += lineHeight
                }
            }

            // Footer & Page Numbers
            val footerY = pageHeight - margin + 6f
            c.drawLine(margin, footerY - 14f, pageWidth - margin, footerY - 14f, rulePaint)
            if (design.footerText.isNotBlank()) {
                c.drawText(design.footerText, margin, footerY, metaPaint)
            }
            if (design.showPageNumbers) {
                val pTxt = if (language == AppLanguage.BENGALI) {
                    "পৃষ্ঠা ${idx + 1} / $totalInner"
                } else {
                    "Page ${idx + 1} / $totalInner"
                }
                val pw = metaPaint.measureText(pTxt)
                c.drawText(pTxt, pageWidth - margin - pw, footerY, metaPaint)
            }

            pdf.finishPage(p)
        }

        FileOutputStream(outFile).use { fos ->
            pdf.writeTo(fos)
        }
        pdf.close()
        return outFile
    }

    fun buildAdminReportPdf(
        context: Context,
        report: AdminReport,
        layoutStyle: ReportPrintLayoutStyle = ReportPrintLayoutStyle.ORIGINAL_FORM,
        paperSize: PaperSizeOption = PaperSizeOption.A4,
        orientation: PageOrientationOption = PageOrientationOption.PORTRAIT,
        language: AppLanguage = AppLanguage.BENGALI,
        includeSignatures: Boolean = true,
        selectedPageIndices: Set<Int> = emptySet(),
        columnTemplate: ColumnTemplate? = null,
        selectedSections: Set<ReportSectionKey> = emptySet(),
        printOnlyMonochrome: Boolean = false,
        customWidthPt: Int = 595,
        customHeightPt: Int = 842
    ): File {
        if (layoutStyle == ReportPrintLayoutStyle.ORIGINAL_FORM && columnTemplate == null) {
            return buildTwoPageOriginalFormPdf(
                context = context,
                report = report,
                design = CustomReportDesign(
                    title = report.title,
                    subtitle = "${report.workspaceName} • ${report.levelEnum().label(language)}",
                    periodType = report.periodType,
                    periodLabel = report.periodLabel,
                    startDate = report.startDate,
                    endDate = report.endDate,
                    workspaceCategory = report.reportLevel,
                    templateStyle = layoutStyle.name,
                    includedSections = if (selectedSections.isEmpty()) ReportSectionKey.defaultAllNames() else selectedSections.map { it.name },
                    paperSize = paperSize.name,
                    customWidthPt = customWidthPt.toLong(),
                    customHeightPt = customHeightPt.toLong(),
                    orientation = orientation.name,
                    showSignatures = includeSignatures,
                    signatureConfigs = report.signatureConfigs,
                    includeBismillahOptional = report.includeBismillahHeader
                ),
                language = language,
                selectedPageIndices = selectedPageIndices,
                printOnlyMonochrome = printOnlyMonochrome
            )
        }
        if (layoutStyle == ReportPrintLayoutStyle.MODERN_PREMIUM && columnTemplate == null) {
            return buildModernPremiumReportPdf(
                context = context,
                report = report,
                design = CustomReportDesign(
                    title = report.title,
                    subtitle = "${report.workspaceName} • ${report.levelEnum().label(language)}",
                    periodType = report.periodType,
                    periodLabel = report.periodLabel,
                    startDate = report.startDate,
                    endDate = report.endDate,
                    workspaceCategory = report.reportLevel,
                    templateStyle = layoutStyle.name,
                    includedSections = if (selectedSections.isEmpty()) ReportSectionKey.defaultAllNames() else selectedSections.map { it.name },
                    paperSize = paperSize.name,
                    customWidthPt = customWidthPt.toLong(),
                    customHeightPt = customHeightPt.toLong(),
                    orientation = orientation.name,
                    showSignatures = includeSignatures,
                    signatureConfigs = report.signatureConfigs,
                    includeBismillahOptional = report.includeBismillahHeader
                ),
                language = language,
                selectedPageIndices = selectedPageIndices,
                printOnlyMonochrome = printOnlyMonochrome
            )
        }

        val outFile = File(context.cacheDir, "ics_admin_report.pdf")
        val pdf = PdfDocument()

        val (pageWidth, pageHeight) = resolvePageDimensionsPt(
            PrintSpec(
                template = PrintTemplateType.MONTHLY_REPORT,
                paperSize = paperSize,
                orientation = orientation,
                customWidthPt = customWidthPt,
                customHeightPt = customHeightPt
            )
        )
        val bn = language == AppLanguage.BENGALI

        val bengaliTypeface = ResourcesCompat.getFont(context, R.font.noto_sans_bengali) ?: Typeface.DEFAULT
        val interTypeface = ResourcesCompat.getFont(context, R.font.inter) ?: Typeface.DEFAULT
        val bodyTypeface = if (bn) bengaliTypeface else interTypeface

        val accentColor = if (printOnlyMonochrome) {
            Color.parseColor("#111827")
        } else when (layoutStyle) {
            ReportPrintLayoutStyle.ORIGINAL_FORM -> Color.parseColor("#1B4332")
            ReportPrintLayoutStyle.MODERN_PREMIUM -> Color.parseColor("#143D2C")
            ReportPrintLayoutStyle.MINIMAL_ADMIN -> Color.parseColor("#1F2937")
        }
        val goldColor = Color.parseColor(if (printOnlyMonochrome) "#111827" else "#C9A227")

        val margin = if (paperSize == PaperSizeOption.A5) 24f else 34f
        val contentWidth = pageWidth - margin * 2f
        val topHeaderH = if (report.includeBismillahHeader) 86f else 70f
        val footerH = if (includeSignatures) 64f else 32f

        val baseSize = if (paperSize == PaperSizeOption.A5) 7.5f else 8.8f
        val lineHeight = baseSize + 3.5f
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = if (paperSize == PaperSizeOption.A5) 12.5f else 15f
            typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#374151")
            textSize = if (paperSize == PaperSizeOption.A5) 8.2f else 9.5f
            typeface = bodyTypeface
        }
        val headerCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = baseSize + 0.5f
            typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = baseSize
            typeface = bodyTypeface
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9CA3AF")
            style = Paint.Style.STROKE
            strokeWidth = 0.75f
        }
        val headerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }
        val zebraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (layoutStyle == ReportPrintLayoutStyle.MODERN_PREMIUM) Color.parseColor("#F4F1EA") else Color.parseColor("#F8FAFC")
            style = Paint.Style.FILL
        }
        val goldLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (layoutStyle == ReportPrintLayoutStyle.MINIMAL_ADMIN) Color.parseColor("#9CA3AF") else goldColor
            strokeWidth = 1.6f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B5563")
            textSize = baseSize - 0.5f
            typeface = bodyTypeface
        }

        // Build full structured 12-module table rows (4 columns)
        val tableHeader = if (bn) {
            listOf("ক্রমিক", "প্রতিবেদনের খাত / বিভাগ", "সংখ্যা / পরিমাণ", "বিস্তারিত / মন্তব্য")
        } else {
            listOf("#", "Administrative Section / Item", "Metric / Amount", "Details / Remarks")
        }

        val rows = mutableListOf<List<String>>()
        rows += listOf("১", if (bn) "সাধারণ তথ্য" else "1. General Information", "${report.levelEnum().label(language)} • ${report.periodEnum().label(language)}", "${report.workspaceName} (${report.startDate} .. ${report.endDate}) | Desk: ${report.reportingDesk.ifBlank { "-" }}\n${report.generalSummary.take(180)}")
        rows += listOf("২", if (bn) "সভা সারসংক্ষেপ" else "2. Meeting Summary", "${report.meetingsCount} mtg / ${report.totalAggregateAttendance} att.", "${if (bn) "সিদ্ধান্ত" else "Resolutions"}: ${report.resolutionsCount}\n${report.meetingHighlights.take(180)}")
        rows += listOf("৩", if (bn) "সাধারণ কার্যক্রম" else "3. General Activity Summary", "${report.activitiesCompleted}/${report.activitiesTarget}", "${if (bn) "চলমান" else "In progress"}: ${report.activitiesInProgress}\n${report.activityHighlights.take(180)}")
        val eduRate = ReportCalculations.formatPercentOrNa(ReportCalculations.calculateAchievementRate(report.eduAchieved.toDouble(), report.eduTarget.toDouble()), language)
        rows += listOf("৪", if (bn) "শিক্ষা ও প্রশিক্ষণ" else "4. Academic & Educational", "${report.eduSessionsCount} sess / ${report.eduWorkshopsCount} ws", "${if (bn) "লক্ষ্য/অর্জন" else "Target/Achieved"}: ${report.eduAchieved}/${report.eduTarget} ($eduRate)\n${report.eduNotes.take(160)}")
        rows += listOf("৫", if (bn) "প্রকাশনা ও নথি বিতরণ" else "5. Publication & Distribution", "${report.publicationsDistributed} pub / ${report.circularsIssued} circ", "${if (bn) "আর্কাইভ নথি" else "Archived Docs"}: ${report.documentsArchivedCount}\n${report.distributionNotes.take(160)}")
        rows += listOf("৬", if (bn) "প্রাতিষ্ঠানিক প্রশাসন" else "6. Institutional Administration", "${report.officeDeskDays} days / ${report.administrativeReviewsCount} rev", report.administrativeInitiatives.take(180).ifBlank { "-" })
        rows += listOf("৭", if (bn) "পাঠাগার ও শিক্ষা উপকরণ" else "7. Library & Reading Resources", "${report.booksAvailable} avail / ${report.booksIssued} iss", "${if (bn) "ফেরত" else "Returned"}: ${report.booksReturned} | ${if (bn) "ক্ষতি/নিখোঁজ" else "Damaged"}: ${report.damagedOrMissingBooks} | ${if (bn) "উপকরণ" else "Resources"}: ${report.readingResourcesCount}")
        val surplusLabel = if (report.surplusOrDeficitPaisa() < 0L) (if (bn) "ঘাটতি" else "Deficit") else (if (bn) "উদ্বৃত্ত" else "Surplus")
        rows += listOf("৮", if (bn) "আর্থিক প্রতিবেদন (BDT)" else "8. Financial Report (BDT)", formatBdt(report.closingBalancePaisa()), "${if (bn) "বাজেট" else "Budget"}: ${formatBdt(report.totalBudgetAllocationPaisa())} | ${if (bn) "আয়" else "Inc"}: ${formatBdt(report.totalIncomePaisa())} - ${if (bn) "ব্যয়" else "Exp"}: ${formatBdt(report.totalExpensePaisa())} | $surplusLabel: ${formatBdt(report.surplusOrDeficitPaisa())}")

        if (report.incomeEntries.isNotEmpty()) {
            report.incomeEntries.forEachIndexed { idx, inc ->
                rows += listOf("৮.ক.${idx + 1}", if (bn) "আয় খাত: ${inc.category}" else "Income: ${inc.category}", formatBdt(inc.totalPaisa()), "${if (bn) "বাজেট" else "Budget"}: ${formatBdt(inc.budgetAllocationPaisa)} | ${if (bn) "প্রাপ্তি" else "Rec"}: ${formatBdt(inc.receivedPaisa)} | ${if (bn) "বকেয়া" else "Due"}: ${formatBdt(inc.outstandingPaisa)} | Ref: ${inc.receiptRef.ifBlank { "-" }}")
            }
        }
        if (report.expenseEntries.isNotEmpty()) {
            report.expenseEntries.forEachIndexed { idx, exp ->
                rows += listOf("৮.খ.${idx + 1}", if (bn) "ব্যয় খাত: ${exp.category}" else "Expense: ${exp.category}", formatBdt(exp.amountPaisa), "${exp.paymentDate} | Ref: ${exp.receiptRef.ifBlank { "-" }} | ${exp.description.take(120)}")
            }
        }

        rows += listOf("৯", if (bn) "কল্যাণ ও প্রশাসনিক ভ্রমণ" else "9. Welfare & Admin Travel", "${report.welfareProgramsCount} prog / ${report.travelTripsCount} trips", "${if (bn) "কল্যাণ" else "Welfare"}: ${formatBdt(report.welfareAllocationPaisa)} | ${if (bn) "ভ্রমণ ব্যয়" else "Travel"}: ${formatBdt(report.travelExpensePaisa)} (${report.travelDaysCount}d)\n${report.travelNotes.ifBlank { report.welfareNotes }.take(140)}")
        rows += listOf("১০", if (bn) "সমস্যা ও সম্ভাবনা" else "10. Problems & Opportunities", "-", "${if (bn) "চ্যালেঞ্জ" else "Challenges"}: ${report.challengesFaced.take(100)}\n${if (bn) "সম্ভাবনা" else "Opportunities"}: ${report.opportunitiesIdentified.take(100)}\n${if (bn) "করনীয়" else "Action"}: ${report.proposedActions.take(100)}")
        rows += listOf("১১", if (bn) "প্রশাসনিক দায়িত্ব" else "11. Administrative Responsibilities", "${report.completedTasksCount}/${report.completedTasksCount + report.pendingTasksCount}", report.assignedResponsibilitiesSummary.take(180).ifBlank { "-" })
        val incStr = String.format(Locale.US, "%+.1f", report.increaseValue())
        val pctStr = ReportCalculations.formatPercentOrNa(report.percentageChange(), language)
        val achStr = ReportCalculations.formatPercentOrNa(report.achievementRate(), language)
        rows += listOf("১২", if (bn) "বার্ষিক অগ্রগতি মূল্যায়ন" else "12. Performance Summary", "Δ $incStr ($pctStr)", "${if (bn) "অর্জন হার" else "Achievement"}: $achStr (${report.achievementValue}/${report.targetValue})\n${report.annualHighlights.take(160)}")

        if (columnTemplate != null && report.customColumnRows.isNotEmpty()) {
            val visibleCols = columnTemplate.columns.filter { it.visible }.sortedBy { it.sortOrder }
            report.customColumnRows.forEachIndexed { rIdx, customRow ->
                val summaryCells = visibleCols.joinToString(" | ") { col ->
                    val rawVal = if (col.typeEnum() == com.example.data.model.ReportColumnType.CALCULATED_FIELD) {
                        val numMap = mapOf(
                            "PREVIOUS" to (customRow["previous"]?.toDoubleOrNull() ?: 0.0),
                            "CURRENT" to (customRow["current"]?.toDoubleOrNull() ?: 0.0),
                            "TARGET" to (customRow["target"]?.toDoubleOrNull() ?: 0.0),
                            "ACHIEVEMENT" to (customRow["achievement"]?.toDoubleOrNull() ?: 0.0)
                        )
                        ReportCalculations.evaluateColumnFormula(col.formula, numMap)
                            ?.let { String.format(Locale.US, "%.1f", it) } ?: "N/A"
                    } else {
                        customRow[col.key].orEmpty().ifBlank { "-" }
                    }
                    "${col.label(language)}: $rawVal"
                }
                rows += listOf("C.${rIdx + 1}", columnTemplate.name.take(32), "${visibleCols.size} cols", summaryCells.take(220))
            }
        }

        if (report.attachmentRefs.isNotEmpty()) {
            rows += listOf("•", if (bn) "সংযুক্ত নথিপত্র" else "Supporting Documents", "${report.attachmentRefs.size}", report.attachmentRefs.joinToString(", ").take(200))
        }

        val colWidths = listOf(
            contentWidth * 0.09f,
            contentWidth * 0.25f,
            contentWidth * 0.22f,
            contentWidth * 0.44f
        )
        val tableHeaderH = 22f
        val maxContentBottom = pageHeight - margin - footerH
        val pagesRows = mutableListOf<List<List<String>>>()
        var currentRows = mutableListOf<List<String>>()
        var cursorY = margin + topHeaderH + tableHeaderH
        for (row in rows) {
            val rowH = measureRowHeight(row, colWidths, cellPaint, lineHeight)
            if (cursorY + rowH > maxContentBottom && currentRows.isNotEmpty()) {
                pagesRows.add(currentRows)
                currentRows = mutableListOf()
                cursorY = margin + topHeaderH + tableHeaderH
            }
            currentRows.add(row)
            cursorY += rowH
        }
        if (currentRows.isNotEmpty()) pagesRows.add(currentRows)

        val totalPages = pagesRows.size
        val activeIndices = if (selectedPageIndices.isEmpty()) (0 until totalPages).toSet()
        else selectedPageIndices.filter { it in 0 until totalPages }.toSet().ifEmpty { (0 until totalPages).toSet() }

        var pageCounter = 1
        pagesRows.forEachIndexed { idx, pageRows ->
            if (idx !in activeIndices) return@forEachIndexed
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageCounter++).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            var headerCursorY = margin + 12f
            if (report.includeBismillahHeader) {
                val bisText = if (bn) "বিসমিল্লাহির রাহমানির রাহিম" else "Bismillahir Rahmanir Rahim"
                val bw = subtitlePaint.measureText(bisText)
                canvas.drawText(bisText, (pageWidth - bw) / 2f, headerCursorY, subtitlePaint)
                headerCursorY += 15f
            }
            canvas.drawText(report.title, margin, headerCursorY + 4f, titlePaint)
            val statusText = "${report.refNumber} | ${report.statusEnum().label(language)}"
            val sw = subtitlePaint.measureText(statusText)
            canvas.drawText(statusText, pageWidth - margin - sw, headerCursorY + 4f, subtitlePaint)
            headerCursorY += 18f

            val metaLine = "${report.workspaceName} (${report.levelEnum().label(language)}) • ${report.periodEnum().label(language)}: ${report.periodLabel}"
            canvas.drawText(metaLine, margin, headerCursorY, subtitlePaint)
            canvas.drawLine(margin, headerCursorY + 8f, pageWidth - margin, headerCursorY + 8f, goldLinePaint)

            var y = margin + topHeaderH
            drawRow(
                canvas = canvas,
                cells = tableHeader,
                colWidths = colWidths,
                startX = margin,
                topY = y,
                rowHeight = tableHeaderH,
                textPaint = headerCellPaint,
                fillPaint = headerFillPaint,
                borderPaint = borderPaint,
                lineHeight = lineHeight
            )
            y += tableHeaderH

            pageRows.forEachIndexed { rIdx, row ->
                val rowH = measureRowHeight(row, colWidths, cellPaint, lineHeight)
                drawRow(
                    canvas = canvas,
                    cells = row,
                    colWidths = colWidths,
                    startX = margin,
                    topY = y,
                    rowHeight = rowH,
                    textPaint = cellPaint,
                    fillPaint = if (rIdx % 2 == 1) zebraPaint else null,
                    borderPaint = borderPaint,
                    lineHeight = lineHeight
                )
                y += rowH
            }

            val footerTop = pageHeight - margin - footerH
            if (includeSignatures) {
                val fallbackLabels = if (bn) {
                    listOf("প্রস্তুতকারীর স্বাক্ষর (${report.preparedByRole})", "পর্যালোচনাকারীর স্বাক্ষর", "অনুমোদনকারীর স্বাক্ষর")
                } else {
                    listOf("Prepared (${report.preparedByRole})", "Reviewed By", "Approved By")
                }
                drawConfiguredSignatures(
                    canvas = canvas,
                    entries = report.signatureConfigs,
                    fallbackLabels = fallbackLabels,
                    margin = margin,
                    contentWidth = contentWidth,
                    baselineY = footerTop + 24f,
                    language = language,
                    borderPaint = borderPaint,
                    textPaint = footerPaint
                )
            }

            val pageNumText = if (bn) "পৃষ্ঠা ${idx + 1} / $totalPages (${paperSize.label})" else "Page ${idx + 1} of $totalPages (${paperSize.label})"
            val pnw = footerPaint.measureText(pageNumText)
            val footerBottomY = pageHeight - margin + 5f
            canvas.drawLine(margin, footerBottomY - 13f, pageWidth - margin, footerBottomY - 13f, borderPaint)
            canvas.drawText("E-Register • ${report.levelEnum().label(language)}", margin, footerBottomY, footerPaint)
            canvas.drawText(pageNumText, pageWidth - margin - pnw, footerBottomY, footerPaint)

            pdf.finishPage(page)
        }

        FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
        pdf.close()
        return outFile
    }

    fun buildConsolidationPdf(
        context: Context,
        summary: ConsolidatedReportSummary,
        reports: List<AdminReport>,
        layoutStyle: ReportPrintLayoutStyle = ReportPrintLayoutStyle.MODERN_PREMIUM,
        paperSize: PaperSizeOption = PaperSizeOption.A4,
        orientation: PageOrientationOption = PageOrientationOption.PORTRAIT,
        language: AppLanguage = AppLanguage.BENGALI
    ): File {
        val outFile = File(context.cacheDir, "ics_consolidated_report.pdf")
        val pdf = PdfDocument()
        val pageWidth = if (orientation == PageOrientationOption.PORTRAIT) paperSize.widthPt else paperSize.heightPt
        val pageHeight = if (orientation == PageOrientationOption.PORTRAIT) paperSize.heightPt else paperSize.widthPt
        val bn = language == AppLanguage.BENGALI

        val bodyTypeface = ResourcesCompat.getFont(context, if (bn) R.font.noto_sans_bengali else R.font.inter) ?: Typeface.DEFAULT
        val margin = if (paperSize == PaperSizeOption.A5) 24f else 34f
        val contentWidth = pageWidth - margin * 2f
        val baseSize = if (paperSize == PaperSizeOption.A5) 7.5f else 9f
        val lineHeight = baseSize + 3.5f

        val primaryColor = if (layoutStyle == ReportPrintLayoutStyle.MINIMAL_ADMIN) Color.parseColor("#1F2937") else Color.parseColor("#1B4332")
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            textSize = 15f
            typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#374151"); textSize = 9.5f; typeface = bodyTypeface }
        val headerCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = baseSize; typeface = Typeface.create(bodyTypeface, Typeface.BOLD) }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#111827"); textSize = baseSize; typeface = bodyTypeface }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#9CA3AF"); style = Paint.Style.STROKE; strokeWidth = 0.75f }
        val headerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryColor; style = Paint.Style.FILL }
        val zebraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F5F2EB"); style = Paint.Style.FILL }

        val cols = if (bn) {
            listOf("ওয়ার্কস্পেস ও স্তর", "অবস্থা", "কার্যক্রম ও সভা", "আয় / ব্যয় (BDT)", "সমাপনী জের")
        } else {
            listOf("Workspace & Level", "Status", "Meetings / Activities", "Income / Expense", "Closing Balance")
        }
        val scoped = reports.filter {
            it.periodEnum() == summary.periodType &&
                (summary.periodLabel == summary.periodType.labelEn || it.periodLabel.contains(summary.periodLabel, ignoreCase = true)) &&
                it.statusEnum() != ReportWorkflowStatus.ARCHIVED
        }
        val rows = scoped.map { r ->
            listOf(
                "${r.workspaceName}\n(${r.levelEnum().label(language)})",
                r.statusEnum().label(language),
                "${r.meetingsCount} mtg / ${r.activitiesCompleted} act",
                "+${formatBdt(r.totalIncomePaisa())}\n-${formatBdt(r.totalExpensePaisa())}",
                formatBdt(r.closingBalancePaisa())
            )
        }.ifEmpty {
            listOf(listOf("-", "-", "-", "-", formatBdt(0L)))
        }

        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val title = if (bn) "সমন্বিত প্রশাসনিক প্রতিবেদন সারসংক্ষেপ" else "Consolidated Administrative Summary"
        c.drawText(title, margin, margin + 16f, titlePaint)
        c.drawText("${summary.periodType.label(language)} • ${summary.periodLabel}", margin, margin + 32f, subtitlePaint)
        val kpi = if (bn) {
            "মোট প্রতিবেদন: ${summary.totalReports} | অনুমোদিত: ${summary.approvedReports} | মুলতুবি: ${summary.pendingReports} | সমাপনী জের: ${formatBdt(summary.totalClosingPaisa)}"
        } else {
            "Reports: ${summary.totalReports} | Approved: ${summary.approvedReports} | Pending: ${summary.pendingReports} | Closing: ${formatBdt(summary.totalClosingPaisa)}"
        }
        c.drawText(kpi, margin, margin + 50f, cellPaint)

        val colWidths = computeColumnWidths(5, contentWidth)
        var y = margin + 62f
        drawRow(c, cols, colWidths, margin, y, 22f, headerCellPaint, headerFillPaint, borderPaint, lineHeight)
        y += 22f
        rows.forEachIndexed { idx, row ->
            val rh = measureRowHeight(row, colWidths, cellPaint, lineHeight)
            if (y + rh <= pageHeight - margin - 24f) {
                drawRow(c, row, colWidths, margin, y, rh, cellPaint, if (idx % 2 == 1) zebraPaint else null, borderPaint, lineHeight)
                y += rh
            }
        }
        if (summary.missingWorkspaceNames.isNotEmpty()) {
            val missingTxt = (if (bn) "অপ্রেরিত ওয়ার্কস্পেস: " else "Missing Workspaces: ") + summary.missingWorkspaceNames.joinToString(", ")
            c.drawText(missingTxt.take(90), margin, pageHeight - margin - 6f, subtitlePaint)
        }
        pdf.finishPage(page)
        FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
        pdf.close()
        return outFile
    }

    fun renderPreviewPages(pdfFile: File): List<Bitmap> {
        val bitmaps = mutableListOf<Bitmap>()
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        val scale = 2
                        val bmp = Bitmap.createBitmap(
                            page.width * scale,
                            page.height * scale,
                            Bitmap.Config.ARGB_8888
                        )
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmaps.add(bmp)
                    }
                }
            }
        }
        return bitmaps
    }

    fun copyPdfToUri(context: Context, pdfFile: File, targetUri: Uri): Result<Unit> {
        return try {
            context.contentResolver.openOutputStream(targetUri)?.use { os ->
                FileInputStream(pdfFile).use { input ->
                    input.copyTo(os)
                }
            } ?: return Result.failure(IllegalStateException("Unable to open output stream"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun printPdfFile(
        context: Context,
        pdfFile: File,
        jobName: String,
        spec: PrintSpec
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val mediaSize = when (spec.paperSize) {
            PaperSizeOption.A4 -> PrintAttributes.MediaSize.ISO_A4
            PaperSizeOption.A5 -> PrintAttributes.MediaSize.ISO_A5
            PaperSizeOption.CUSTOM -> {
                val (wPt, hPt) = resolvePageDimensionsPt(spec)
                val wMils = ((wPt / 72f) * 1000f).toInt().coerceIn(3000, 30000)
                val hMils = ((hPt / 72f) * 1000f).toInt().coerceIn(3000, 40000)
                PrintAttributes.MediaSize("ICS_CUSTOM", "Custom", minOf(wMils, hMils), maxOf(wMils, hMils))
            }
        }
        val orientedMediaSize = if (spec.orientation == PageOrientationOption.LANDSCAPE) {
            mediaSize.asLandscape()
        } else {
            mediaSize.asPortrait()
        }
        val attributes = PrintAttributes.Builder()
            .setMediaSize(orientedMediaSize)
            .setColorMode(if (spec.printOnlyMonochrome) PrintAttributes.COLOR_MODE_MONOCHROME else PrintAttributes.COLOR_MODE_COLOR)
            .build()

        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination!!.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, attributes)
    }

    fun extractTableData(
        spec: PrintSpec,
        payload: RegisterPrintPayload
    ): Triple<List<String>, List<List<String>>, String> {
        val bn = spec.language == AppLanguage.BENGALI
        return when (spec.template) {
            PrintTemplateType.GENERAL_NOTEBOOK -> {
                val cols = if (bn) listOf("ক্রম", "তারিখ", "শিরোনাম ও নোট", "বিভাগ", "ধরন")
                else listOf("#", "Date", "Title & Content", "Category", "Template")
                val list = payload.singleNote?.let { listOf(it) } ?: payload.notes
                val rows = list.mapIndexed { idx, n ->
                    listOf(
                        "${idx + 1}",
                        n.dateLabel,
                        "${n.title}\n${n.content.take(260)}",
                        n.category,
                        n.templateName
                    )
                }.ifEmpty { listOf(listOf("-", "-", if (bn) "কোনো নোট নেই" else "No notes recorded", "-", "-")) }
                Triple(cols, rows, if (bn) "মোট নোট: ${list.size}" else "Total Notes: ${list.size}")
            }

            PrintTemplateType.MEETING_REGISTER -> {
                val cols = if (bn) listOf("নং", "তারিখ ও সময়", "সভার বিষয়", "সিদ্ধান্তসমূহ", "পরবর্তী করণীয়")
                else listOf("Ref", "Date & Time", "Title & Location", "Resolutions", "Follow-up")
                val list = payload.singleMeeting?.let { listOf(it) } ?: payload.meetings
                val rows = list.map { m ->
                    listOf(
                        m.refNumber,
                        "${m.meetingDate}\n${m.startTime}-${m.endTime}",
                        "${m.title}\n(${m.location})",
                        m.decisions.ifBlank { m.summary.take(160) },
                        m.followUpTasks.ifBlank { "-" }
                    )
                }.ifEmpty { listOf(listOf("-", "-", if (bn) "কোনো সভা নেই" else "No meetings recorded", "-", "-")) }
                Triple(cols, rows, if (bn) "মোট সভা: ${list.size}" else "Total Meetings: ${list.size}")
            }

            PrintTemplateType.ACTIVITY_REGISTER -> {
                val cols = if (bn) listOf("ক্রম", "তারিখ", "কার্যক্রমের শিরোনাম", "বাজেট/স্থান", "অবস্থা")
                else listOf("#", "Date", "Activity & Description", "Location / Budget", "Status")
                val rows = payload.activities.mapIndexed { idx, a ->
                    listOf(
                        "${idx + 1}",
                        a.activityDate,
                        "${a.title}\n${a.description.take(160)}",
                        "${a.location.ifBlank { "-" }} / ${a.budgetRef.ifBlank { "-" }}",
                        a.status
                    )
                }.ifEmpty { listOf(listOf("-", "-", if (bn) "কোনো কার্যক্রম নেই" else "No activities recorded", "-", "-")) }
                Triple(cols, rows, if (bn) "মোট কার্যক্রম: ${payload.activities.size}" else "Total Activities: ${payload.activities.size}")
            }

            PrintTemplateType.INCOME_REGISTER -> {
                val cols = if (bn) listOf("সূত্র", "তারিখ", "খাত", "বিবরণ", "পরিমাণ (৳)")
                else listOf("Ref", "Date", "Category", "Description", "Amount (BDT)")
                val inc = payload.transactions.filter { it.typeEnum() == TransactionType.INCOME }
                val total = inc.sumOf { it.amountPaisa }
                val rows = inc.map { t ->
                    listOf(t.reference, t.txDate, t.category, t.description.ifBlank { "-" }, formatBdt(t.amountPaisa))
                }.ifEmpty { listOf(listOf("-", "-", "-", if (bn) "কোনো আয় নেই" else "No income entries", formatBdt(0L))) }
                Triple(cols, rows, if (bn) "মোট আয়: ${formatBdt(total)}" else "Total Income: ${formatBdt(total)}")
            }

            PrintTemplateType.EXPENDITURE_REGISTER -> {
                val cols = if (bn) listOf("সূত্র", "তারিখ", "ব্যয়ের খাত", "উদ্দেশ্য", "পরিমাণ (৳)")
                else listOf("Ref", "Date", "Category", "Purpose", "Amount (BDT)")
                val exp = payload.transactions.filter { it.typeEnum() == TransactionType.EXPENDITURE }
                val total = exp.sumOf { it.amountPaisa }
                val rows = exp.map { t ->
                    listOf(t.reference, t.txDate, t.category, t.description.ifBlank { "-" }, formatBdt(t.amountPaisa))
                }.ifEmpty { listOf(listOf("-", "-", "-", if (bn) "কোনো ব্যয় নেই" else "No expenditure entries", formatBdt(0L))) }
                Triple(cols, rows, if (bn) "মোট ব্যয়: ${formatBdt(total)}" else "Total Expenditure: ${formatBdt(total)}")
            }

            PrintTemplateType.CASHBOOK -> {
                val cols = if (bn) listOf("তারিখ ও সূত্র", "বিবরণ", "আয় (+৳)", "ব্যয় (-৳)", "জের (৳)")
                else listOf("Date & Ref", "Particulars", "Income (+)", "Expense (-)", "Balance")
                var running = spec.openingBalancePaisa
                val ordered = payload.transactions.sortedBy { it.txDate }
                val rows = ordered.map { t ->
                    val isInc = t.typeEnum() == TransactionType.INCOME
                    running += if (isInc) t.amountPaisa else -t.amountPaisa
                    listOf(
                        "${t.txDate}\n${t.reference}",
                        "${t.category}: ${t.description}",
                        if (isInc) formatBdt(t.amountPaisa) else "-",
                        if (!isInc) formatBdt(t.amountPaisa) else "-",
                        formatBdt(running)
                    )
                }.ifEmpty { listOf(listOf("-", if (bn) "প্রারম্ভিক জের" else "Opening Balance", "-", "-", formatBdt(running))) }
                val totalInc = ordered.filter { it.typeEnum() == TransactionType.INCOME }.sumOf { it.amountPaisa }
                val totalExp = ordered.filter { it.typeEnum() == TransactionType.EXPENDITURE }.sumOf { it.amountPaisa }
                val bal = spec.openingBalancePaisa + totalInc - totalExp
                val summary = if (bn) {
                    "প্রারম্ভিক: ${formatBdt(spec.openingBalancePaisa)} | মোট আয়: ${formatBdt(totalInc)} | মোট ব্যয়: ${formatBdt(totalExp)} | বর্তমান স্থিতি: ${formatBdt(bal)}"
                } else {
                    "Opening: ${formatBdt(spec.openingBalancePaisa)} | Income: ${formatBdt(totalInc)} | Expense: ${formatBdt(totalExp)} | Balance: ${formatBdt(bal)}"
                }
                Triple(cols, rows, summary)
            }

            PrintTemplateType.DECISION_REGISTER -> {
                val cols = if (bn) listOf("রেফারেন্স", "তারিখ", "সিদ্ধান্ত / কাজ", "দায়িত্বশীল পদ", "অবস্থা")
                else listOf("Ref", "Date", "Decision / Task", "Responsible Role", "Status")
                val rows = payload.decisions.map { d ->
                    listOf(d.refNumber, d.decisionDate, "${d.title}\n${d.description.take(140)}", d.responsibleRole, "${d.status} (${d.deadline})")
                }.ifEmpty { listOf(listOf("-", "-", if (bn) "কোনো সিদ্ধান্ত নেই" else "No decisions recorded", "-", "-")) }
                Triple(cols, rows, if (bn) "মোট সিদ্ধান্ত/কাজ: ${payload.decisions.size}" else "Total Decisions & Tasks: ${payload.decisions.size}")
            }

            PrintTemplateType.DOCUMENT_INDEX -> {
                val cols = if (bn) listOf("রেফারেন্স", "তারিখ", "নথির শিরোনাম", "বিভাগ", "ধরন ও শেয়ার")
                else listOf("Ref", "Upload Date", "Document Title", "Category", "Format & Scope")
                val rows = payload.documents.map { d ->
                    listOf(d.refNumber, d.uploadDate, d.title, d.category, "${d.fileType} (${d.sharedScope})")
                }.ifEmpty { listOf(listOf("-", "-", if (bn) "কোনো নথি নেই" else "No archived documents", "-", "-")) }
                Triple(cols, rows, if (bn) "মোট নথি: ${payload.documents.size}" else "Total Documents: ${payload.documents.size}")
            }

            PrintTemplateType.WEEKLY_REPORT -> {
                val cols = if (bn) listOf("ক্রম", "ওয়ার্কস্পেস ও সময়", "মোট সভা", "সম্পন্ন কাজ", "মন্তব্য")
                else listOf("#", "Workspace & Week", "Meetings", "Activities Done", "Remarks")
                val weeklyReports = payload.adminReports.filter { it.periodType == "WEEKLY" }
                val rows = if (spec.blankTemplateMode) {
                    (1..12).map { listOf("$it", "", "", "", "") }
                } else if (weeklyReports.isNotEmpty()) {
                    weeklyReports.mapIndexed { idx, r ->
                        listOf("${idx + 1}", "${r.workspaceName}\n${r.periodLabel}", "${r.meetingsCount}", "${r.activitiesCompleted}/${r.activitiesTarget}", r.generalSummary.take(120).ifBlank { r.statusEnum().label(spec.language) })
                    }
                } else {
                    listOf(
                        listOf("১", spec.workspaceName, "${payload.meetings.size}", "${payload.activities.count { it.status == "COMPLETED" }}/${payload.activities.size}", spec.dateRangeLabel)
                    )
                }
                val summary = if (bn) "সাপ্তাহিক সারসংক্ষেপ: ${spec.dateRangeLabel}" else "Weekly Summary: ${spec.dateRangeLabel}"
                Triple(cols, rows, summary)
            }

            PrintTemplateType.LIBRARY_REGISTER -> {
                val cols = if (bn) {
                    listOf("রেফারেন্স", "বইয়ের শিরোনাম ও বিভাগ", "মোট / উপলব্ধ", "ইস্যু / ফেরত", "ক্ষতি/নিখোঁজ ও মন্তব্য")
                } else {
                    listOf("Ref", "Book Title & Category", "Total / Avail.", "Issued / Ret.", "Damaged / Notes")
                }
                val rows = if (spec.blankTemplateMode) {
                    (1..12).map { listOf("$it", "", "", "", "") }
                } else if (payload.libraryBooks.isNotEmpty()) {
                    payload.libraryBooks.map { bk ->
                        listOf(
                            bk.refCode,
                            "${bk.title}\n(${bk.category})",
                            "${bk.totalCopies} / ${bk.availableCopies}",
                            "${bk.issuedCopies} / ${bk.returnedCopies}",
                            "${bk.damagedOrMissingCopies} | ${bk.notes.take(80).ifBlank { "-" }}"
                        )
                    }
                } else if (payload.adminReports.isNotEmpty()) {
                    payload.adminReports.mapIndexed { idx, r ->
                        listOf("${idx + 1}", "${r.workspaceName} (${r.periodLabel})", "${r.booksAvailable}", "${r.booksIssued}", "Ret: ${r.booksReturned} | Dmg: ${r.damagedOrMissingBooks} | Res: ${r.readingResourcesCount}")
                    }
                } else {
                    listOf(listOf("-", spec.workspaceName, "0", "0", if (bn) "তথ্য পাওয়া যায়নি" else "No library entries yet"))
                }
                val summary = if (bn) {
                    "পাঠাগার রেজিস্টার • মোট বইয়ের ধরন: ${payload.libraryBooks.size}"
                } else {
                    "Library Inventory Register • Total Titles: ${payload.libraryBooks.size}"
                }
                Triple(cols, rows, summary)
            }

            PrintTemplateType.MONTHLY_REPORT, PrintTemplateType.ANNUAL_REPORT, PrintTemplateType.GENERAL_ADMIN_SUMMARY -> {
                val cols = if (bn) listOf("মডিউল", "মোট রেকর্ড", "সক্রিয় / সম্পন্ন", "সারসংক্ষেপ", "মন্তব্য")
                else listOf("Module", "Total Records", "Active / Completed", "Summary", "Remarks")
                val totalInc = payload.transactions.filter { it.typeEnum() == TransactionType.INCOME }.sumOf { it.amountPaisa }
                val totalExp = payload.transactions.filter { it.typeEnum() == TransactionType.EXPENDITURE }.sumOf { it.amountPaisa }
                val bal = spec.openingBalancePaisa + totalInc - totalExp
                val rows = if (spec.blankTemplateMode) {
                    (1..12).map { listOf("$it", "", "", "", "") }
                } else {
                    listOf(
                        listOf(if (bn) "ডিজিটাল নোটবুক" else "Digital Notebook", "${payload.notes.size}", "${payload.notes.count { !it.archived }}", "${payload.notes.count { it.favorite }} starred", "OK"),
                        listOf(if (bn) "সভা রেজিস্টার" else "Meeting Register", "${payload.meetings.size}", "${payload.meetings.count { !it.archived }}", "Minutes logged", "OK"),
                        listOf(if (bn) "কার্যক্রম রেজিস্টার" else "Activity Register", "${payload.activities.size}", "${payload.activities.count { it.status == "COMPLETED" }}", "Tracked", "OK"),
                        listOf(if (bn) "আর্থিক রেজিস্টার" else "Financial Register", "${payload.transactions.size}", formatBdt(bal), "Inc ${formatBdt(totalInc)} / Exp ${formatBdt(totalExp)}", "Audited"),
                        listOf(if (bn) "সিদ্ধান্ত ও কাজ" else "Decisions & Tasks", "${payload.decisions.size}", "${payload.decisions.count { it.status == "COMPLETED" }}", "${payload.decisions.count { it.status == "PENDING" }} pending", "OK"),
                        listOf(if (bn) "নথি আর্কাইভ" else "Document Archive", "${payload.documents.size}", "${payload.documents.count { !it.archived }}", "Indexed", "OK")
                    )
                }
                val summary = if (bn) {
                    "সময়কাল: ${spec.dateRangeLabel} | বর্তমান স্থিতি: ${formatBdt(bal)}"
                } else {
                    "Period: ${spec.dateRangeLabel} | Current Balance: ${formatBdt(bal)}"
                }
                Triple(cols, rows, summary)
            }
        }.let { (cols, rawRows, banner) ->
            if (spec.blankTemplateMode && spec.template !in setOf(
                    PrintTemplateType.WEEKLY_REPORT,
                    PrintTemplateType.LIBRARY_REGISTER,
                    PrintTemplateType.MONTHLY_REPORT,
                    PrintTemplateType.ANNUAL_REPORT,
                    PrintTemplateType.GENERAL_ADMIN_SUMMARY
                )
            ) {
                val blankRows = (1..12).map { rowIdx ->
                    cols.mapIndexed { colIdx, _ -> if (colIdx == 0) rowIdx.toString() else "" }
                }
                Triple(cols, blankRows, if (bn) "খালি মুদ্রণযোগ্য রেজিস্টার শীট" else "Blank Printable Register Sheet")
            } else {
                Triple(cols, rawRows, banner)
            }
        }
    }

    /**
     * Phase 4: Traditional Two-Page Bengali Original-Style Administrative Report (A4 Landscape default).
     */
    fun buildTwoPageOriginalFormPdf(
        context: Context,
        report: AdminReport,
        design: CustomReportDesign = CustomReportDesign(),
        language: AppLanguage = AppLanguage.BENGALI,
        selectedPageIndices: Set<Int> = emptySet(),
        printOnlyMonochrome: Boolean = false
    ): File {
        val outFile = File(context.cacheDir, "ics_original_2page_report.pdf")
        val pdf = PdfDocument()
        val (pageWidth, pageHeight) = design.copy(
            orientation = design.orientation.ifBlank { "LANDSCAPE" }
        ).resolvedDimensionsPt()

        val bn = language == AppLanguage.BENGALI
        val bodyTypeface = ResourcesCompat.getFont(
            context,
            if (bn) R.font.noto_sans_bengali else R.font.inter
        ) ?: Typeface.DEFAULT

        val inkColor = if (printOnlyMonochrome) Color.BLACK else Color.parseColor("#111827")
        val headerBg = if (printOnlyMonochrome) Color.parseColor("#E5E7EB") else Color.parseColor("#EDF2EF")
        val titleColor = if (printOnlyMonochrome) Color.BLACK else Color.parseColor("#1B4332")

        val margin = 24f
        val contentWidth = pageWidth - margin * 2f
        val sections = design.includedSections.mapNotNull { ReportSectionKey.fromRaw(it) }.toSet()
            .ifEmpty { ReportSectionKey.entries.toSet() }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = titleColor
            textSize = 13.5f
            typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 9f
            typeface = bodyTypeface
        }
        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = titleColor
            textSize = 9.5f
            typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
        }
        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 8f
            typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
        }
        val tdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 8f
            typeface = bodyTypeface
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#374151")
            style = Paint.Style.STROKE
            strokeWidth = 0.65f
        }
        val thFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = headerBg
            style = Paint.Style.FILL
        }

        val wantedPages = if (selectedPageIndices.isEmpty()) setOf(0, 1) else selectedPageIndices
        var pageOutNum = 1

        // ===== PAGE 1 (General Info, Meetings, Activities, Education & Publications) =====
        if (0 in wantedPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageOutNum++).create()
            val page = pdf.startPage(pageInfo)
            val c = page.canvas
            c.drawColor(Color.WHITE)

            var y = margin
            if (design.includeBismillahOptional || report.includeBismillahHeader) {
                val bis = if (bn) "বিসমিল্লাহির রাহমানির রাহিম" else "Bismillahir Rahmanir Rahim"
                c.drawText(bis, (pageWidth - subPaint.measureText(bis)) / 2f, y + 8f, subPaint)
                y += 14f
            }

            val mainTitle = design.title.ifBlank { report.title }
            c.drawText(mainTitle, margin, y + 12f, titlePaint)
            val rightHeader = "${report.workspaceName} | ${design.periodLabel.ifBlank { report.periodLabel }} | ${report.refNumber}"
            c.drawText(rightHeader, pageWidth - margin - subPaint.measureText(rightHeader), y + 12f, subPaint)
            y += 18f

            val subLine = "${design.subtitle} • ${report.levelEnum().label(language)} • ${report.startDate} .. ${report.endDate}"
            c.drawText(subLine, margin, y + 8f, subPaint)
            y += 14f
            c.drawLine(margin, y, pageWidth - margin, y, borderPaint)
            y += 8f

            // Section 1: General Info compact grid
            if (ReportSectionKey.GENERAL_INFO in sections) {
                c.drawText(if (bn) "১. সাধারণ প্রশাসনিক তথ্য" else "1. General Administrative Information", margin, y + 9f, secPaint)
                y += 12f
                val w4 = listOf(contentWidth * 0.25f, contentWidth * 0.25f, contentWidth * 0.25f, contentWidth * 0.25f)
                drawRow(
                    c,
                    if (bn) listOf("ওয়ার্কস্পেস", "প্রতিবেদন স্তর", "সময়কাল", "প্রস্তুতকারীর পদ") else listOf("Workspace", "Report Level", "Period", "Prepared Role"),
                    w4, margin, y, 18f, thPaint, thFill, borderPaint, 10f
                )
                y += 18f
                drawRow(
                    c,
                    listOf(report.workspaceName, report.levelEnum().label(language), report.periodLabel.ifBlank { design.periodLabel }, report.preparedByRole),
                    w4, margin, y, 20f, tdPaint, null, borderPaint, 10f
                )
                y += 26f
            }

            // Section 2 & 3 side-by-side tables
            val halfW = (contentWidth - 10f) / 2f
            val rowStartY = y
            var leftEndY = rowStartY
            var rightEndY = rowStartY

            if (ReportSectionKey.MEETINGS in sections) {
                c.drawText(if (bn) "২. সভা ও উপস্থিতি সারসংক্ষেপ" else "2. Meeting Summary", margin, leftEndY + 9f, secPaint)
                leftEndY += 12f
                val mw = listOf(halfW * 0.55f, halfW * 0.22f, halfW * 0.23f)
                drawRow(c, if (bn) listOf("সভার বিবরণ", "সংখ্যা", "উপস্থিতি") else listOf("Item", "Count", "Aggregate"), mw, margin, leftEndY, 18f, thPaint, thFill, borderPaint, 10f)
                leftEndY += 18f
                drawRow(c, listOf(if (bn) "মোট সভা ও সিদ্ধান্ত (${report.resolutionsCount})" else "Meetings & Resolutions (${report.resolutionsCount})", "${report.meetingsCount}", "${report.totalAggregateAttendance}"), mw, margin, leftEndY, 22f, tdPaint, null, borderPaint, 10f)
                leftEndY += 22f
                drawRow(c, listOf(report.meetingHighlights.ifBlank { "-" }, "-", "-"), mw, margin, leftEndY, 26f, tdPaint, null, borderPaint, 10f)
                leftEndY += 26f
            }

            if (ReportSectionKey.ACTIVITIES in sections) {
                val rx = margin + halfW + 10f
                c.drawText(if (bn) "৩. সাধারণ কার্যক্রম সারসংক্ষেপ" else "3. Activity Summary", rx, rightEndY + 9f, secPaint)
                rightEndY += 12f
                val aw = listOf(halfW * 0.45f, halfW * 0.18f, halfW * 0.18f, halfW * 0.19f)
                drawRow(c, if (bn) listOf("বিবরণ", "লক্ষ্য", "সম্পন্ন", "চলমান") else listOf("Activity", "Target", "Done", "Ongoing"), aw, rx, rightEndY, 18f, thPaint, thFill, borderPaint, 10f)
                rightEndY += 18f
                drawRow(c, listOf(if (bn) "নির্ধারিত কর্মসূচি" else "Scheduled", "${report.activitiesTarget}", "${report.activitiesCompleted}", "${report.activitiesInProgress}"), aw, rx, rightEndY, 22f, tdPaint, null, borderPaint, 10f)
                rightEndY += 22f
                drawRow(c, listOf(report.activityHighlights.ifBlank { "-" }, "", "", ""), aw, rx, rightEndY, 26f, tdPaint, null, borderPaint, 10f)
                rightEndY += 26f
            }

            y = maxOf(leftEndY, rightEndY) + 8f

            // Section 4 & 5 Compact Table
            if (ReportSectionKey.EDUCATION in sections || ReportSectionKey.PUBLICATIONS in sections) {
                c.drawText(if (bn) "৪-৫. শিক্ষা কর্মসূচি ও প্রকাশনা পরিসংখ্যান" else "4-5. Education & Publication Statistics", margin, y + 9f, secPaint)
                y += 12f
                val w5 = listOf(contentWidth * 0.28f, contentWidth * 0.16f, contentWidth * 0.16f, contentWidth * 0.18f, contentWidth * 0.22f)
                drawRow(
                    c,
                    if (bn) listOf("খাত", "সেশন / বিতরণ", "কর্মশালা / বিজ্ঞপ্তি", "লক্ষ্য ও অর্জন", "মন্তব্য")
                    else listOf("Sector", "Sessions / Dist.", "Workshops / Circ.", "Target / Achieved", "Notes"),
                    w5, margin, y, 18f, thPaint, thFill, borderPaint, 10f
                )
                y += 18f
                if (ReportSectionKey.EDUCATION in sections) {
                    val eduRate = ReportCalculations.formatPercentOrNa(
                        ReportCalculations.calculateAchievementRate(report.eduAchieved.toDouble(), report.eduTarget.toDouble()),
                        language
                    )
                    drawRow(c, listOf(if (bn) "শিক্ষা ও প্রশিক্ষণ" else "Education Programs", "${report.eduSessionsCount}", "${report.eduWorkshopsCount}", "${report.eduAchieved}/${report.eduTarget} ($eduRate)", report.eduNotes.take(60).ifBlank { "-" }), w5, margin, y, 24f, tdPaint, null, borderPaint, 10f)
                    y += 24f
                }
                if (ReportSectionKey.PUBLICATIONS in sections) {
                    drawRow(c, listOf(if (bn) "প্রকাশনা ও নথি বিতরণ" else "Publications & Docs", "${report.publicationsDistributed}", "${report.circularsIssued}", "${report.documentsArchivedCount} archived", report.distributionNotes.take(60).ifBlank { "-" }), w5, margin, y, 24f, tdPaint, null, borderPaint, 10f)
                }
            }

            // Page 1 Footer
            val fY = pageHeight - margin + 2f
            c.drawLine(margin, fY - 11f, pageWidth - margin, fY - 11f, borderPaint)
            c.drawText(design.footerText.ifBlank { "E-Register" }, margin, fY, subPaint)
            if (design.showPageNumbers) {
                val pTxt = if (bn) "পৃষ্ঠা ১ / ২ (A4 মূল ফর্ম)" else "Page 1 / 2 (Original Form)"
                c.drawText(pTxt, pageWidth - margin - subPaint.measureText(pTxt), fY, subPaint)
            }
            pdf.finishPage(page)
        }

        // ===== PAGE 2 (Library, Financial Ledger, Problems & Opportunities, Remarks & Signatures) =====
        if (1 in wantedPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageOutNum).create()
            val page = pdf.startPage(pageInfo)
            val c = page.canvas
            c.drawColor(Color.WHITE)

            var y = margin
            val contHeader = if (bn) "${design.title.ifBlank { report.title }} — দ্বিতীয় পৃষ্ঠা (${report.workspaceName})" else "${design.title.ifBlank { report.title }} — Page 2 (${report.workspaceName})"
            c.drawText(contHeader, margin, y + 11f, titlePaint)
            c.drawText(report.periodLabel.ifBlank { design.periodLabel }, pageWidth - margin - subPaint.measureText(report.periodLabel.ifBlank { design.periodLabel }), y + 11f, subPaint)
            y += 18f
            c.drawLine(margin, y, pageWidth - margin, y, borderPaint)
            y += 8f

            // Library table
            if (ReportSectionKey.LIBRARY in sections) {
                c.drawText(if (bn) "৬-৭. পাঠাগার ও প্রাতিষ্ঠানিক পরিসংখ্যান" else "6-7. Library & Institutional Resources", margin, y + 9f, secPaint)
                y += 12f
                val w5 = listOf(contentWidth * 0.2f, contentWidth * 0.2f, contentWidth * 0.2f, contentWidth * 0.2f, contentWidth * 0.2f)
                drawRow(
                    c,
                    if (bn) listOf("মোট বই", "ইস্যুকৃত বই", "ফেরত বই", "ক্ষতি/নিখোঁজ", "ভ্রমণ ও দিন")
                    else listOf("Avail. Books", "Issued", "Returned", "Dmg/Lost", "Travel (Trips/Days)"),
                    w5, margin, y, 18f, thPaint, thFill, borderPaint, 10f
                )
                y += 18f
                drawRow(
                    c,
                    listOf("${report.booksAvailable}", "${report.booksIssued}", "${report.booksReturned}", "${report.damagedOrMissingBooks}", "${report.travelTripsCount} / ${report.travelDaysCount}d"),
                    w5, margin, y, 20f, tdPaint, null, borderPaint, 10f
                )
                y += 28f
            }

            // Section 8: Financial Tables side by side + balance strip
            if (ReportSectionKey.FINANCE in sections) {
                c.drawText(if (bn) "৮. আর্থিক হিসাব সারসংক্ষেপ (BDT)" else "8. Financial Ledger Summary (BDT)", margin, y + 9f, secPaint)
                y += 12f
                val wFin = listOf(contentWidth * 0.2f, contentWidth * 0.2f, contentWidth * 0.2f, contentWidth * 0.2f, contentWidth * 0.2f)
                drawRow(
                    c,
                    if (bn) listOf("বাজেট বরাদ্দ", "মোট আয়", "মোট ব্যয়", "উদ্বৃত্ত/ঘাটতি", "সমাপনী জের")
                    else listOf("Budget Alloc.", "Total Income", "Total Expense", "Surplus/Deficit", "Closing Bal."),
                    wFin, margin, y, 18f, thPaint, thFill, borderPaint, 10f
                )
                y += 18f
                drawRow(
                    c,
                    listOf(
                        formatBdt(report.totalBudgetAllocationPaisa()),
                        formatBdt(report.totalIncomePaisa()),
                        formatBdt(report.totalExpensePaisa()),
                        formatBdt(report.surplusOrDeficitPaisa()),
                        formatBdt(report.closingBalancePaisa())
                    ),
                    wFin, margin, y, 20f, tdPaint, null, borderPaint, 10f
                )
                y += 26f
            }

            // Section 10: Problems, Opportunities, Remarks
            if (ReportSectionKey.PROBLEMS_OPPORTUNITIES in sections) {
                c.drawText(if (bn) "৯-১০. সাধারণ সমস্যা, সম্ভাবনা ও মন্তব্য" else "9-10. Problems, Opportunities & Remarks", margin, y + 9f, secPaint)
                y += 12f
                val w3 = listOf(contentWidth * 0.33f, contentWidth * 0.33f, contentWidth * 0.34f)
                drawRow(
                    c,
                    if (bn) listOf("চিহ্নিত সমস্যা", "সম্ভাবনা", "মন্তব্য / প্রস্তাবিত পদক্ষেপ")
                    else listOf("Challenges", "Opportunities", "Notes & Actions"),
                    w3, margin, y, 18f, thPaint, thFill, borderPaint, 10f
                )
                y += 18f
                val noteCombine = listOf(report.proposedActions, design.notesAndRemarks).filter { it.isNotBlank() }.joinToString(" | ").ifBlank { "-" }
                val rh = measureRowHeight(listOf(report.challengesFaced.ifBlank { "-" }, report.opportunitiesIdentified.ifBlank { "-" }, noteCombine), w3, tdPaint, 10.5f).coerceIn(32f, 80f)
                drawRow(c, listOf(report.challengesFaced.ifBlank { "-" }, report.opportunitiesIdentified.ifBlank { "-" }, noteCombine), w3, margin, y, rh, tdPaint, null, borderPaint, 10.5f)
                y += rh + 12f
            }

            // Signatures
            if (design.showSignatures && ReportSectionKey.SIGNATURES in sections) {
                val sigEntries = design.signatureConfigs.ifEmpty { report.signatureConfigs }
                drawConfiguredSignatures(
                    canvas = c,
                    entries = sigEntries,
                    fallbackLabels = design.signatureLabels.ifEmpty {
                        listOf("প্রস্তুতকারীর স্বাক্ষর", "পর্যালোচনাকারীর স্বাক্ষর", "অনুমোদনকারীর স্বাক্ষর")
                    },
                    margin = margin,
                    contentWidth = contentWidth,
                    baselineY = pageHeight - margin - 34f,
                    language = language,
                    borderPaint = borderPaint,
                    textPaint = tdPaint
                )
            }

            val fY = pageHeight - margin + 2f
            c.drawLine(margin, fY - 11f, pageWidth - margin, fY - 11f, borderPaint)
            c.drawText(design.footerText.ifBlank { "E-Register" }, margin, fY, subPaint)
            if (design.showPageNumbers) {
                val pTxt = if (bn) "পৃষ্ঠা ২ / ২ (A4 মূল ফর্ম)" else "Page 2 / 2 (Original Form)"
                c.drawText(pTxt, pageWidth - margin - subPaint.measureText(pTxt), fY, subPaint)
            }
            pdf.finishPage(page)
        }

        FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
        pdf.close()
        return outFile
    }

    /**
     * Phase 4: Modern Premium Report with Forest Green & Gold accents, KPI summary cards, and Canvas chart.
     */
    fun buildModernPremiumReportPdf(
        context: Context,
        report: AdminReport,
        design: CustomReportDesign = CustomReportDesign(templateStyle = ReportPrintLayoutStyle.MODERN_PREMIUM.name),
        language: AppLanguage = AppLanguage.BENGALI,
        selectedPageIndices: Set<Int> = emptySet(),
        printOnlyMonochrome: Boolean = false
    ): File {
        val outFile = File(context.cacheDir, "ics_modern_premium_report.pdf")
        val pdf = PdfDocument()
        val (pageWidth, pageHeight) = design.resolvedDimensionsPt()
        val bn = language == AppLanguage.BENGALI
        val bodyTypeface = ResourcesCompat.getFont(context, if (bn) R.font.noto_sans_bengali else R.font.inter) ?: Typeface.DEFAULT

        val forestGreen = if (printOnlyMonochrome) Color.parseColor("#111827") else Color.parseColor("#1B4332")
        val gold = if (printOnlyMonochrome) Color.parseColor("#374151") else Color.parseColor("#C9A227")
        val softCream = if (printOnlyMonochrome) Color.parseColor("#F3F4F6") else Color.parseColor("#F5F2EB")
        val darkInk = Color.parseColor("#111827")

        val margin = 28f
        val contentWidth = pageWidth - margin * 2f

        val bannerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = forestGreen; style = Paint.Style.FILL }
        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; style = Paint.Style.FILL }
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = softCream; style = Paint.Style.FILL }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#9CA3AF"); style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 14f; typeface = Typeface.create(bodyTypeface, Typeface.BOLD) }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E5E7EB"); textSize = 9f; typeface = bodyTypeface }
        val kpiTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#4B5563"); textSize = 8f; typeface = bodyTypeface }
        val kpiValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = forestGreen; textSize = 11.5f; typeface = Typeface.create(bodyTypeface, Typeface.BOLD) }
        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 8.5f; typeface = Typeface.create(bodyTypeface, Typeface.BOLD) }
        val tdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darkInk; textSize = 8.5f; typeface = bodyTypeface }

        val wanted = if (selectedPageIndices.isEmpty()) setOf(0) else selectedPageIndices
        if (0 in wanted) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            val page = pdf.startPage(pageInfo)
            val c = page.canvas
            c.drawColor(Color.WHITE)

            // Hero Header Banner
            c.drawRoundRect(RectF(margin, margin, pageWidth - margin, margin + 52f), 8f, 8f, bannerFill)
            c.drawRect(margin, margin + 49f, pageWidth - margin, margin + 52f, goldPaint)
            c.drawText(design.title.ifBlank { report.title }, margin + 14f, margin + 22f, whiteBold)
            c.drawText("${report.workspaceName} • ${report.levelEnum().label(language)} • ${report.periodLabel}", margin + 14f, margin + 39f, whiteSub)

            var y = margin + 62f

            // 4 KPI Summary Cards
            val cardW = (contentWidth - 24f) / 4f
            val kpis = listOf(
                (if (bn) "মোট সভা" else "Meetings") to "${report.meetingsCount} (${report.totalAggregateAttendance})",
                (if (bn) "কার্যক্রম সম্পন্ন" else "Activities") to "${report.activitiesCompleted}/${report.activitiesTarget}",
                (if (bn) "মোট আয়" else "Income") to formatBdt(report.totalIncomePaisa()),
                (if (bn) "সমাপনী জের" else "Closing") to formatBdt(report.closingBalancePaisa())
            )
            kpis.forEachIndexed { idx, (label, valText) ->
                val cx = margin + idx * (cardW + 8f)
                c.drawRoundRect(RectF(cx, y, cx + cardW, y + 40f), 6f, 6f, cardFill)
                c.drawRoundRect(RectF(cx, y, cx + cardW, y + 40f), 6f, 6f, borderPaint)
                c.drawText(label, cx + 8f, y + 14f, kpiTitlePaint)
                c.drawText(valText.take(18), cx + 8f, y + 31f, kpiValuePaint)
            }
            y += 52f

            // Embedded Canvas Vector Bar Chart
            val chartRect = RectF(margin, y, pageWidth - margin, y + 72f)
            c.drawRoundRect(chartRect, 6f, 6f, borderPaint)
            c.drawText(if (bn) "কার্যক্রম ও আর্থিক তুলনামূলক চিত্র" else "Performance & Financial Snapshot Chart", margin + 10f, y + 14f, kpiTitlePaint)
            val metrics = listOf(
                (if (bn) "সভা" else "Mtg") to report.meetingsCount.toFloat(),
                (if (bn) "কার্যক্রম" else "Act") to report.activitiesCompleted.toFloat(),
                (if (bn) "শিক্ষা" else "Edu") to report.eduSessionsCount.toFloat(),
                (if (bn) "আয় (k)" else "Inc(k)") to (report.totalIncomePaisa() / 100_000f),
                (if (bn) "ব্যয় (k)" else "Exp(k)") to (report.totalExpensePaisa() / 100_000f)
            )
            val maxVal = metrics.maxOf { it.second }.coerceAtLeast(1f)
            val barSlot = (contentWidth - 40f) / metrics.size
            metrics.forEachIndexed { idx, (lbl, rawV) ->
                val bx = margin + 20f + idx * barSlot
                val barH = ((rawV / maxVal) * 34f).coerceAtLeast(3f)
                val barTop = y + 54f - barH
                val paint = if (idx % 2 == 0) bannerFill else goldPaint
                c.drawRect(bx, barTop, bx + (barSlot * 0.48f), y + 54f, paint)
                c.drawText(lbl, bx, y + 66f, kpiTitlePaint)
            }
            y += 82f

            // Table Section filtered by design.includedSections
            val cols = design.columnHeadings.take(4).ifEmpty {
                if (bn) listOf("বিভাগ", "লক্ষ্য/সূচক", "অর্জন/পরিমাণ", "মন্তব্য")
                else listOf("Section", "Target / Metric", "Achieved / Amount", "Remarks")
            }
            val cw = computeColumnWidths(cols.size, contentWidth)
            drawRow(c, cols, cw, margin, y, 22f, thPaint, bannerFill, borderPaint, 11f)
            y += 22f

            val sections = design.includedSections.mapNotNull { ReportSectionKey.fromRaw(it) }.toSet()
                .ifEmpty { ReportSectionKey.entries.toSet() }
            val (tblHeaders, tblRows) = RegisterExportManager.buildAdminReportTable(report, language)
            tblRows.forEachIndexed { idx, r ->
                val rowHeight = measureRowHeight(r, cw, tdPaint, 11f)
                if (y + rowHeight <= pageHeight - margin - 46f) {
                    val trimmedRow = if (r.size >= cols.size) r.take(cols.size) else r + List(cols.size - r.size) { "" }
                    drawRow(c, trimmedRow, cw, margin, y, rowHeight, tdPaint, if (idx % 2 == 1) cardFill else null, borderPaint, 11f)
                    y += rowHeight
                }
            }
            if (sections.contains(ReportSectionKey.SIGNATURES) && design.showSignatures) {
                val sigEntries = design.signatureConfigs.ifEmpty { report.signatureConfigs }
                drawConfiguredSignatures(
                    canvas = c,
                    entries = sigEntries,
                    fallbackLabels = design.signatureLabels.ifEmpty { listOf("Prepared By", "Reviewed By", "Approved By") },
                    margin = margin,
                    contentWidth = contentWidth,
                    baselineY = pageHeight - margin - 22f,
                    language = language,
                    borderPaint = borderPaint,
                    textPaint = kpiTitlePaint
                )
            }

            val fY = pageHeight - margin + 4f
            c.drawText(design.footerText.ifBlank { "E-Register" }, margin, fY, kpiTitlePaint)
            if (design.showPageNumbers) {
                val pTxt = if (bn) "পৃষ্ঠা ১ / ১" else "Page 1 / 1"
                c.drawText(pTxt, pageWidth - margin - kpiTitlePaint.measureText(pTxt), fY, kpiTitlePaint)
            }
            pdf.finishPage(page)
        }

        FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
        pdf.close()
        return outFile
    }

    /**
     * Phase 4: Print Custom Register Builder Schema (Blank & Filled modes, exact widthWeight ratios).
     */
    fun buildCustomRegisterPdf(
        context: Context,
        schema: CustomRegisterSchema,
        language: AppLanguage = AppLanguage.BENGALI,
        paperSize: PaperSizeOption = PaperSizeOption.A4,
        orientation: PageOrientationOption = PageOrientationOption.LANDSCAPE,
        blankOnly: Boolean = false,
        printOnlyMonochrome: Boolean = false,
        customWidthPt: Int = 595,
        customHeightPt: Int = 842
    ): File {
        val outFile = File(context.cacheDir, "ics_custom_register.pdf")
        val pdf = PdfDocument()
        val (pageWidth, pageHeight) = resolvePageDimensionsPt(
            PrintSpec(
                template = PrintTemplateType.GENERAL_NOTEBOOK,
                paperSize = paperSize,
                orientation = orientation,
                customWidthPt = customWidthPt,
                customHeightPt = customHeightPt
            )
        )
        val bn = language == AppLanguage.BENGALI
        val bodyTypeface = ResourcesCompat.getFont(context, if (bn) R.font.noto_sans_bengali else R.font.inter) ?: Typeface.DEFAULT

        val margin = if (paperSize == PaperSizeOption.A5) 22f else 30f
        val contentWidth = pageWidth - margin * 2f
        val sortedCols = schema.columns.sortedBy { it.sortOrder }
        val totalWeight = sortedCols.sumOf { it.widthWeight }.coerceAtLeast(1L).toFloat()
        val colWidths = sortedCols.map { (it.widthWeight / totalWeight) * contentWidth }

        val (headers, rows) = RegisterExportManager.buildCustomRegisterTable(schema, language, blankOnly = blankOnly)

        val primaryColor = if (printOnlyMonochrome) Color.BLACK else Color.parseColor("#1B4332")
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryColor; textSize = 14f; typeface = Typeface.create(bodyTypeface, Typeface.BOLD) }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#374151"); textSize = 9f; typeface = bodyTypeface }
        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 8.5f; typeface = Typeface.create(bodyTypeface, Typeface.BOLD) }
        val tdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#111827"); textSize = 8.5f; typeface = bodyTypeface }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#4B5563"); style = Paint.Style.STROKE; strokeWidth = 0.7f }
        val thFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryColor; style = Paint.Style.FILL }
        val zebraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F3F4F6"); style = Paint.Style.FILL }

        val lineH = 12f
        val topH = 48f
        val bottomY = pageHeight - margin - 22f
        val pages = mutableListOf<List<List<String>>>()
        var current = mutableListOf<List<String>>()
        var cy = margin + topH + 22f
        rows.forEach { row ->
            val rh = measureRowHeight(row, colWidths, tdPaint, lineH)
            if (cy + rh > bottomY && current.isNotEmpty()) {
                pages.add(current)
                current = mutableListOf()
                cy = margin + topH + 22f
            }
            current.add(row)
            cy += rh
        }
        if (current.isNotEmpty() || pages.isEmpty()) pages.add(current)

        pages.forEachIndexed { idx, pRows ->
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create()
            val page = pdf.startPage(info)
            val c = page.canvas
            c.drawColor(Color.WHITE)

            c.drawText(schema.name.ifBlank { "Custom Register" }, margin, margin + 14f, titlePaint)
            c.drawText("${schema.category} • ${if (blankOnly) "Blank Sheet" else "${rows.size} rows"}", margin, margin + 28f, subPaint)
            c.drawLine(margin, margin + 35f, pageWidth - margin, margin + 35f, borderPaint)

            var y = margin + topH
            drawRow(c, headers, colWidths, margin, y, 22f, thPaint, thFill, borderPaint, lineH)
            y += 22f
            pRows.forEachIndexed { rIdx, row ->
                val rh = measureRowHeight(row, colWidths, tdPaint, lineH)
                drawRow(c, row, colWidths, margin, y, rh, tdPaint, if (rIdx % 2 == 1) zebraPaint else null, borderPaint, lineH)
                y += rh
            }

            val fY = pageHeight - margin + 4f
            c.drawText("E-Register • Custom Builder", margin, fY, subPaint)
            val pTxt = if (bn) "পৃষ্ঠা ${idx + 1} / ${pages.size}" else "Page ${idx + 1} / ${pages.size}"
            c.drawText(pTxt, pageWidth - margin - subPaint.measureText(pTxt), fY, subPaint)
            pdf.finishPage(page)
        }

        FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
        pdf.close()
        return outFile
    }

    /**
     * Phase 4: Build Smart Report Designer PDF for Live Preview & Export.
     */
    fun buildReportDesignPdf(
        context: Context,
        design: CustomReportDesign,
        sourceReport: AdminReport?,
        language: AppLanguage = AppLanguage.BENGALI,
        printOnlyMonochrome: Boolean = false
    ): File {
        val sample = sourceReport ?: AdminReport(
            workspaceName = "E-Register ${design.categoryEnum().label(language)}",
            reportLevel = design.workspaceCategory,
            periodType = design.periodType,
            periodLabel = design.periodLabel.ifBlank { "2026-12" },
            startDate = design.startDate.ifBlank { "2026-12-01" },
            endDate = design.endDate.ifBlank { "2026-12-31" },
            title = design.title,
            refNumber = "DES-001",
            generalSummary = design.notesAndRemarks,
            meetingsCount = 4,
            totalAggregateAttendance = 48,
            activitiesTarget = 10,
            activitiesCompleted = 9,
            eduSessionsCount = 6,
            eduTarget = 8,
            eduAchieved = 7,
            publicationsDistributed = 120,
            booksAvailable = 340,
            booksIssued = 42,
            openingBalancePaisa = 500_000L
        )
        return when (design.styleEnum()) {
            ReportPrintLayoutStyle.ORIGINAL_FORM -> buildTwoPageOriginalFormPdf(
                context = context,
                report = sample,
                design = design,
                language = language,
                printOnlyMonochrome = printOnlyMonochrome
            )
            ReportPrintLayoutStyle.MODERN_PREMIUM, ReportPrintLayoutStyle.MINIMAL_ADMIN -> buildModernPremiumReportPdf(
                context = context,
                report = sample,
                design = design,
                language = language,
                printOnlyMonochrome = printOnlyMonochrome || design.styleEnum() == ReportPrintLayoutStyle.MINIMAL_ADMIN
            )
        }
    }

    fun buildAnalyticsSummaryPdf(
        context: Context,
        summary: AggregateAnalyticsSummary,
        overview: AdminSystemOverview,
        language: AppLanguage
    ): File {
        val bn = language == AppLanguage.BENGALI
        val outFile = File(context.cacheDir, "e_register_analytics_${summary.granularity.name.lowercase(Locale.US)}.pdf")
        val pdf = PdfDocument()
        val pageWidth = PaperSizeOption.A4.heightPt // 842pt Landscape for multi-column analytics clarity
        val pageHeight = PaperSizeOption.A4.widthPt // 595pt
        val margin = 32f
        val contentWidth = pageWidth - margin * 2f

        val bengaliTypeface = ResourcesCompat.getFont(context, R.font.noto_sans_bengali) ?: Typeface.DEFAULT
        val interTypeface = ResourcesCompat.getFont(context, R.font.inter) ?: Typeface.DEFAULT
        val tf = if (bn) bengaliTypeface else interTypeface

        val primaryColor = Color.parseColor("#0D3B66")
        val accentGreen = Color.parseColor("#1B7F5C")
        val amberColor = Color.parseColor("#D97706")
        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryColor; style = Paint.Style.FILL }
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9"); style = Paint.Style.FILL }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val whiteTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 15f; typeface = Typeface.create(tf, Typeface.BOLD) }
        val whiteSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0"); textSize = 9.5f; typeface = tf }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryColor; textSize = 11f; typeface = Typeface.create(tf, Typeface.BOLD) }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B"); textSize = 8.5f; typeface = tf }
        val hdrCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 8f; typeface = Typeface.create(tf, Typeface.BOLD) }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1F2937"); textSize = 7.8f; typeface = tf }
        val zebraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC"); style = Paint.Style.FILL }
        val barBluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryColor; style = Paint.Style.FILL }
        val barGreenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentGreen; style = Paint.Style.FILL }
        val barAmberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = amberColor; style = Paint.Style.FILL }

        val (headers, rows) = Phase9AdminAnalyticsEngine.buildAnalyticsTable(summary, language)
        val colWeights = listOf(1.25f, 0.7f, 0.85f, 0.85f, 0.8f, 0.9f, 0.95f, 0.7f, 0.8f, 1.1f, 1.1f)
        val totalWeight = colWeights.sum()
        val colWidths = colWeights.map { (it / totalWeight) * contentWidth }

        val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val footerH = 26f
        val lineHeight = 11.5f
        val maxBottom = pageHeight - margin - footerH

        fun drawPageHeader(canvas: Canvas, pageNum: Int) {
            canvas.drawColor(Color.WHITE)
            canvas.drawRoundRect(RectF(margin, margin, pageWidth - margin, margin + 48f), 8f, 8f, headerBgPaint)
            val title = if (bn) {
                "E-Register — স্মার্ট অ্যানালিটিক্স ও প্রতিবেদন মান নিয়ন্ত্রণ সারসংক্ষেপ"
            } else {
                "E-Register — Smart Analytics & Quality Control Summary"
            }
            val sub = if (bn) {
                "ধরন: ${summary.granularity.label(language)} • সময়সীমা: ${summary.startDate} .. ${summary.endDate} • তৈরি: $nowStr • পৃষ্ঠা $pageNum"
            } else {
                "Granularity: ${summary.granularity.label(language)} • Range: ${summary.startDate} .. ${summary.endDate} • Generated: $nowStr • Page $pageNum"
            }
            canvas.drawText(title, margin + 12f, margin + 21f, whiteTitlePaint)
            canvas.drawText(sub, margin + 12f, margin + 37f, whiteSubPaint)
        }

        // Page 1 starts with KPI cards + Native Chart + as many table rows as fit
        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas
        drawPageHeader(canvas, pageNum)
        var y = margin + 58f

        // 4 KPI Summary Cards
        val cardGap = 10f
        val cardW = (contentWidth - cardGap * 3) / 4f
        val cardH = 44f
        val kpis = if (bn) {
            listOf(
                "মোট প্রতিবেদন: ${summary.totalReports}" to "অনুমোদিত: ${summary.approvedReportsCount} (${summary.approvalRatePercent}%)",
                "মান ও পূর্ণতা গড়" to "পূর্ণতা ${summary.avgCompletenessPercent}% • মান ${summary.avgQualityScorePercent}%",
                "সংশোধন ও মুলতবি" to "সংশোধন ${summary.revisionCount} (${summary.revisionRatePercent}%) • অপেক্ষমাণ ${summary.pendingReportsCount}",
                "আর্থিক প্রবাহ (BDT)" to "আয় ${formatBdt(summary.totalIncomePaisa)} | ব্যয় ${formatBdt(summary.totalExpensePaisa)}"
            )
        } else {
            listOf(
                "Total Reports: ${summary.totalReports}" to "Approved: ${summary.approvedReportsCount} (${summary.approvalRatePercent}%)",
                "Avg Quality & Completeness" to "Completeness ${summary.avgCompletenessPercent}% • Quality ${summary.avgQualityScorePercent}%",
                "Revisions & Pending" to "Revisions ${summary.revisionCount} (${summary.revisionRatePercent}%) • Pending ${summary.pendingReportsCount}",
                "Financial Flow (BDT)" to "Inc ${formatBdt(summary.totalIncomePaisa)} | Exp ${formatBdt(summary.totalExpensePaisa)}"
            )
        }
        kpis.forEachIndexed { i, (kTitle, kSub) ->
            val cx = margin + i * (cardW + cardGap)
            val rect = RectF(cx, y, cx + cardW, y + cardH)
            canvas.drawRoundRect(rect, 6f, 6f, cardFillPaint)
            canvas.drawRoundRect(rect, 6f, 6f, cardBorderPaint)
            canvas.drawText(kTitle.take(30), cx + 8f, y + 17f, sectionPaint)
            canvas.drawText(kSub.take(38), cx + 8f, y + 33f, bodyPaint)
        }
        y += cardH + 10f

        // Native Chart Box (Top 8 Buckets: Reports, Approved, Quality %)
        val chartBuckets = summary.buckets.takeLast(8)
        if (chartBuckets.isNotEmpty()) {
            val chartH = 92f
            val chartRect = RectF(margin, y, pageWidth - margin, y + chartH)
            canvas.drawRoundRect(chartRect, 6f, 6f, cardFillPaint)
            canvas.drawRoundRect(chartRect, 6f, 6f, cardBorderPaint)
            val chartHeading = if (bn) {
                "পর্যায়ভিত্তিক প্রতিবেদন, অনুমোদন ও মান (%) চার্ট"
            } else {
                "Period-wise Reports, Approvals & Quality (%) Overview"
            }
            canvas.drawText(chartHeading, margin + 10f, y + 15f, sectionPaint)
            val legend = if (bn) "নীল: মোট প্রতিবেদন  |  সবুজ: অনুমোদিত  |  কমলা: গড় মান (%)" else "Blue: Reports  |  Green: Approved  |  Amber: Avg Quality %"
            canvas.drawText(legend, pageWidth - margin - 260f, y + 15f, bodyPaint)

            val maxCount = maxOf(1, chartBuckets.maxOf { maxOf(it.reportsCount, it.approvedReportsCount, 1) })
            val plotTop = y + 24f
            val plotBottom = y + chartH - 18f
            val plotHeight = (plotBottom - plotTop).coerceAtLeast(20f)
            val slotW = (contentWidth - 20f) / chartBuckets.size.coerceAtLeast(1)
            chartBuckets.forEachIndexed { idx, b ->
                val bx = margin + 12f + idx * slotW
                val barW = (slotW * 0.2f).coerceIn(6f, 16f)
                val h1 = (b.reportsCount.toFloat() / maxCount) * plotHeight
                val h2 = (b.approvedReportsCount.toFloat() / maxCount) * plotHeight
                val h3 = (b.avgQualityScorePercent.coerceIn(0, 100) / 100f) * plotHeight
                canvas.drawRect(RectF(bx, plotBottom - h1, bx + barW, plotBottom), barBluePaint)
                canvas.drawRect(RectF(bx + barW + 2f, plotBottom - h2, bx + barW * 2f + 2f, plotBottom), barGreenPaint)
                canvas.drawRect(RectF(bx + barW * 2f + 4f, plotBottom - h3, bx + barW * 3f + 4f, plotBottom), barAmberPaint)
                canvas.drawText(b.bucketLabel.take(9), bx, plotBottom + 11f, cellPaint)
            }
            y += chartH + 10f
        }

        // Table Header + Rows across pages
        fun drawAnalyticsTableHeader(c: Canvas, topY: Float): Float {
            val h = measureRowHeight(headers, colWidths, hdrCellPaint, lineHeight)
            drawRow(c, headers, colWidths, margin, topY, h, hdrCellPaint, headerBgPaint, cardBorderPaint, lineHeight)
            return topY + h
        }

        y = drawAnalyticsTableHeader(canvas, y)
        rows.forEachIndexed { rIdx, row ->
            val rowH = measureRowHeight(row, colWidths, cellPaint, lineHeight)
            if (y + rowH > maxBottom) {
                canvas.drawText(
                    if (bn) "ওয়ার্কস্পেস সদস্য: ${overview.totalAuthorizedMembers} • নথি: ${overview.totalDocuments} • অমীমাংসিত ত্রুটি: ${overview.unresolvedErrorCount}"
                    else "Members: ${overview.totalAuthorizedMembers} • Docs: ${overview.totalDocuments} • Unresolved Errors: ${overview.unresolvedErrorCount}",
                    margin,
                    pageHeight - margin + 6f,
                    bodyPaint
                )
                pdf.finishPage(page)
                pageNum += 1
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas
                drawPageHeader(canvas, pageNum)
                y = drawAnalyticsTableHeader(canvas, margin + 58f)
            }
            val fill = if (rIdx % 2 == 1) zebraPaint else null
            drawRow(canvas, row, colWidths, margin, y, rowH, cellPaint, fill, cardBorderPaint, lineHeight)
            y += rowH
        }
        canvas.drawText(
            if (bn) "ওয়ার্কস্পেস সদস্য: ${overview.totalAuthorizedMembers} • নথি: ${overview.totalDocuments} • অমীমাংসিত ত্রুটি: ${overview.unresolvedErrorCount}"
            else "Members: ${overview.totalAuthorizedMembers} • Docs: ${overview.totalDocuments} • Unresolved Errors: ${overview.unresolvedErrorCount}",
            margin,
            pageHeight - margin + 6f,
            bodyPaint
        )
        pdf.finishPage(page)

        FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
        pdf.close()
        return outFile
    }

    private fun computeColumnWidths(colCount: Int, totalWidth: Float): List<Float> {
        return when (colCount) {
            5 -> listOf(
                totalWidth * 0.13f,
                totalWidth * 0.16f,
                totalWidth * 0.31f,
                totalWidth * 0.22f,
                totalWidth * 0.18f
            )
            else -> List(colCount) { totalWidth / colCount }
        }
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        val paragraphs = text.ifBlank { "-" }.split("\n")
        for (para in paragraphs) {
            if (para.isEmpty()) {
                result.add("")
                continue
            }
            var remaining = para
            while (remaining.isNotEmpty()) {
                val count = paint.breakText(remaining, true, maxWidth, null).coerceAtLeast(1)
                if (count >= remaining.length) {
                    result.add(remaining)
                    remaining = ""
                } else {
                    var splitAt = remaining.lastIndexOf(' ', count)
                    if (splitAt <= 0) splitAt = count
                    result.add(remaining.substring(0, splitAt).trimEnd())
                    remaining = remaining.substring(splitAt).trimStart()
                }
            }
        }
        return result.take(8)
    }

    private fun measureRowHeight(
        cells: List<String>,
        colWidths: List<Float>,
        paint: Paint,
        lineHeight: Float
    ): Float {
        var maxLines = 1
        cells.forEachIndexed { idx, value ->
            val availW = (colWidths[idx] - 8f).coerceAtLeast(24f)
            val lines = wrapText(value, paint, availW).size
            if (lines > maxLines) maxLines = lines
        }
        return (maxLines * lineHeight + 10f).coerceAtLeast(22f)
    }

    private fun drawRow(
        canvas: Canvas,
        cells: List<String>,
        colWidths: List<Float>,
        startX: Float,
        topY: Float,
        rowHeight: Float,
        textPaint: Paint,
        fillPaint: Paint?,
        borderPaint: Paint,
        lineHeight: Float
    ) {
        var x = startX
        cells.forEachIndexed { idx, value ->
            val w = colWidths[idx]
            val rect = RectF(x, topY, x + w, topY + rowHeight)
            if (fillPaint != null) {
                canvas.drawRect(rect, fillPaint)
            }
            canvas.drawRect(rect, borderPaint)

            val availW = (w - 8f).coerceAtLeast(24f)
            val lines = wrapText(value, textPaint, availW)
            var textY = topY + lineHeight + 2f
            for (line in lines) {
                canvas.drawText(line, x + 4f, textY, textPaint)
                textY += lineHeight
            }
            x += w
        }
    }

    private fun drawConfiguredSignatures(
        canvas: Canvas,
        entries: List<ReportSignatureEntry>,
        fallbackLabels: List<String>,
        margin: Float,
        contentWidth: Float,
        baselineY: Float,
        language: AppLanguage,
        borderPaint: Paint,
        textPaint: Paint
    ) {
        val normalized = entries.take(3).ifEmpty {
            fallbackLabels.take(3).map { lbl ->
                ReportSignatureEntry(designationLabel = lbl)
            }
        }
        val count = normalized.size.coerceAtLeast(1)
        val gap = 16f
        val boxW = (contentWidth - gap * (count - 1)) / count
        normalized.forEachIndexed { idx, sig ->
            val sx = margin + idx * (boxW + gap)
            if (sig.signatureImageRef.isNotBlank()) {
                val file = File(sig.signatureImageRef)
                if (file.exists()) {
                    val bmp = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
                    if (bmp != null) {
                        val dest = RectF(sx + 6f, baselineY - 22f, sx + minOf(boxW - 6f, 76f), baselineY - 2f)
                        canvas.drawBitmap(bmp, null, dest, null)
                        bmp.recycle()
                    }
                }
            }
            canvas.drawLine(sx, baselineY, sx + boxW, baselineY, borderPaint)
            val labelText = sig.designationLabel.ifBlank { fallbackLabels.getOrNull(idx) ?: "Signature" }
            canvas.drawText(labelText.take(26), sx, baselineY + 10f, textPaint)
            val meta = buildString {
                if (sig.authorizedSignatory.isNotBlank()) append(sig.authorizedSignatory.take(18))
                if (sig.signedDate.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(sig.signedDate)
                }
                if (entries.isNotEmpty()) {
                    if (isNotEmpty()) append(" ")
                    append("[${sig.statusEnum().label(language)}]")
                }
            }
            if (meta.isNotBlank()) {
                canvas.drawText(meta.take(34), sx, baselineY + 19f, textPaint)
            }
        }
    }
}
