package com.example.export

import android.content.Context
import android.net.Uri
import com.example.data.model.ActivityRecord
import com.example.data.model.AdminReport
import com.example.data.model.AppLanguage
import com.example.data.model.BuilderFieldType
import com.example.data.model.CalendarDeadlineItem
import com.example.data.model.CustomRegisterSchema
import com.example.data.model.DecisionTask
import com.example.data.model.FinancialTransaction
import com.example.data.model.MeetingRecord
import com.example.data.model.NoteRecord
import com.example.data.model.ReportCalculations
import com.example.data.model.ReportComparisonSummary
import com.example.print.PrintSpec
import com.example.print.RegisterPrintManager
import com.example.print.RegisterPrintPayload
import com.example.ui.i18n.BilingualStrings
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object RegisterExportManager {

    fun escapeCsvCell(raw: String): String {
        val clean = raw.replace("\r\n", "\n").replace("\r", "\n")
        return if (clean.contains(',') || clean.contains('"') || clean.contains('\n')) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    fun exportCsvString(
        headers: List<String>,
        rows: List<List<String>>,
        includeUtf8Bom: Boolean = true
    ): String {
        val sb = StringBuilder()
        if (includeUtf8Bom) sb.append('\uFEFF')
        sb.append(headers.joinToString(",") { escapeCsvCell(it) }).append("\r\n")
        for (row in rows) {
            val padded = headers.indices.map { i -> escapeCsvCell(row.getOrElse(i) { "" }) }
            sb.append(padded.joinToString(",")).append("\r\n")
        }
        return sb.toString()
    }

    fun buildXlsxBytes(
        sheetName: String,
        headers: List<String>,
        rows: List<List<String>>
    ): ByteArray {
        val safeSheet = sheetName.replace(Regex("[\\\\/*?:\\[\\]]"), "_").take(31).ifBlank { "Register" }
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            fun addEntry(path: String, xml: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(xml.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }

            addEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
            )

            addEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )

            addEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="${escapeXml(safeSheet)}" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""
            )

            addEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )

            addEntry(
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Noto Sans Bengali"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Noto Sans Bengali"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF1B4332"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border><left style="thin"><color rgb="FFCBD5E1"/></left><right style="thin"><color rgb="FFCBD5E1"/></right><top style="thin"><color rgb="FFCBD5E1"/></top><bottom style="thin"><color rgb="FFCBD5E1"/></bottom></border>
  </borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
  </cellXfs>
</styleSheet>"""
            )

            val sheetXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                // Row 1: Headers
                append("""<row r="1">""")
                headers.forEachIndexed { colIdx, text ->
                    val ref = "${colLetters(colIdx)}1"
                    append("""<c r="$ref" s="1" t="inlineStr"><is><t>${escapeXml(text)}</t></is></c>""")
                }
                append("</row>")

                // Data rows
                rows.forEachIndexed { rIdx, row ->
                    val excelRow = rIdx + 2
                    append("""<row r="$excelRow">""")
                    headers.indices.forEach { colIdx ->
                        val cell = row.getOrElse(colIdx) { "" }
                        val ref = "${colLetters(colIdx)}$excelRow"
                        val trimmed = cell.trim()
                        val num = trimmed.toDoubleOrNull()
                        if (num != null && (!trimmed.startsWith("0") || trimmed == "0" || trimmed.startsWith("0."))) {
                            append("""<c r="$ref" s="0" t="n"><v>$num</v></c>""")
                        } else {
                            append("""<c r="$ref" s="0" t="inlineStr"><is><t>${escapeXml(cell)}</t></is></c>""")
                        }
                    }
                    append("</row>")
                }
                append("</sheetData></worksheet>")
            }
            addEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
        return baos.toByteArray()
    }

    fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray): Result<Unit> {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { os ->
                os.write(bytes)
                os.flush()
            } ?: return Result.failure(IllegalStateException("Unable to open destination file"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildCustomRegisterTable(
        schema: CustomRegisterSchema,
        language: AppLanguage,
        blankOnly: Boolean = false
    ): Pair<List<String>, List<List<String>>> {
        val sortedCols = schema.columns.sortedBy { it.sortOrder }
        val headers = sortedCols.map { it.label(language) }
        val rows = if (blankOnly || schema.rows.isEmpty()) {
            (1..12).map { rowIdx ->
                sortedCols.map { col ->
                    if (col.typeEnum() == BuilderFieldType.SERIAL_NUMBER) rowIdx.toString() else ""
                }
            }
        } else {
            schema.rows.mapIndexed { rIdx, rowMap ->
                sortedCols.map { col ->
                    when (col.typeEnum()) {
                        BuilderFieldType.SERIAL_NUMBER -> rowMap[col.key]?.ifBlank { "${rIdx + 1}" } ?: "${rIdx + 1}"
                        BuilderFieldType.CALCULATED_FIELD -> {
                            val numMap = mapOf(
                                "PREVIOUS" to (rowMap["prev_qty"]?.toDoubleOrNull() ?: rowMap["previous"]?.toDoubleOrNull() ?: 0.0),
                                "CURRENT" to (rowMap["curr_qty"]?.toDoubleOrNull() ?: rowMap["current"]?.toDoubleOrNull() ?: 0.0),
                                "TARGET" to (rowMap["target"]?.toDoubleOrNull() ?: 0.0),
                                "ACHIEVEMENT" to (rowMap["achievement"]?.toDoubleOrNull() ?: 0.0)
                            )
                            ReportCalculations.evaluateColumnFormula(col.formula, numMap)
                                ?.let { String.format(Locale.US, "%.2f", it) }
                                ?: "N/A"
                        }
                        else -> rowMap[col.key].orEmpty()
                    }
                }
            }
        }
        return headers to rows
    }

    fun buildAdminReportTable(
        report: AdminReport,
        language: AppLanguage
    ): Pair<List<String>, List<List<String>>> {
        val bn = language == AppLanguage.BENGALI
        val headers = if (bn) {
            listOf("ক্রমিক", "বিভাগ / খাত", "পরিমাণ / সংখ্যা", "বিস্তারিত / মন্তব্য")
        } else {
            listOf("#", "Section / Category", "Metric / Amount (BDT)", "Details / Remarks")
        }
        val rows = mutableListOf<List<String>>()
        rows += listOf("1", if (bn) "সাধারণ তথ্য" else "General Information", report.periodLabel, "${report.workspaceName} (${report.levelEnum().label(language)}) • ${report.startDate} .. ${report.endDate}")
        rows += listOf("2", if (bn) "সভা সারসংক্ষেপ" else "Meeting Summary", "${report.meetingsCount} mtg / ${report.totalAggregateAttendance} att", report.meetingHighlights.ifBlank { "-" })
        rows += listOf("3", if (bn) "সাধারণ কার্যক্রম" else "General Activity Summary", "${report.activitiesCompleted}/${report.activitiesTarget}", report.activityHighlights.ifBlank { "-" })
        rows += listOf("4", if (bn) "শিক্ষা কর্মসূচি" else "Educational Program Stats", "${report.eduSessionsCount} sess / ${report.eduAchieved}/${report.eduTarget}", report.eduNotes.ifBlank { "-" })
        rows += listOf("5", if (bn) "প্রকাশনা ও নথি" else "Publications & Documents", "${report.publicationsDistributed} pub / ${report.circularsIssued} circ", report.distributionNotes.ifBlank { "-" })
        rows += listOf("6", if (bn) "পাঠাগার পরিসংখ্যান" else "Library Statistics", "${report.booksAvailable} avail / ${report.booksIssued} issued", "Returned: ${report.booksReturned} | Damaged/Missing: ${report.damagedOrMissingBooks} | Resources: ${report.readingResourcesCount}")
        rows += listOf("7", if (bn) "প্রারম্ভিক জের ও বাজেট বরাদ্দ (BDT)" else "Opening & Budget Allocation (BDT)", BilingualStrings.formatBdt(report.openingBalancePaisa, AppLanguage.ENGLISH), "Budget: ${BilingualStrings.formatBdt(report.totalBudgetAllocationPaisa(), AppLanguage.ENGLISH)} | Ref: ${report.refNumber}")
        rows += listOf("8", if (bn) "মোট আয় (BDT)" else "Total Income (BDT)", BilingualStrings.formatBdt(report.totalIncomePaisa(), AppLanguage.ENGLISH), "${report.incomeEntries.size} entries (Outstanding: ${BilingualStrings.formatBdt(report.totalOutstandingPaisa(), AppLanguage.ENGLISH)})")
        rows += listOf("9", if (bn) "মোট ব্যয় (BDT)" else "Total Expense (BDT)", BilingualStrings.formatBdt(report.totalExpensePaisa(), AppLanguage.ENGLISH), "${report.expenseEntries.size} entries")
        rows += listOf("10", if (bn) "সমাপনী জের ও উদ্বৃত্ত/ঘাটতি (BDT)" else "Closing & Surplus/Deficit (BDT)", BilingualStrings.formatBdt(report.closingBalancePaisa(), AppLanguage.ENGLISH), "${if (report.surplusOrDeficitPaisa() < 0) "Deficit" else "Surplus"}: ${BilingualStrings.formatBdt(report.surplusOrDeficitPaisa(), AppLanguage.ENGLISH)}")
        rows += listOf("11", if (bn) "প্রশাসনিক সফর ও কল্যাণ" else "Admin Travel & Welfare", "${report.travelTripsCount} trips / ${report.travelDaysCount} days", "Travel Exp: ${BilingualStrings.formatBdt(report.travelExpensePaisa, AppLanguage.ENGLISH)} | Welfare: ${BilingualStrings.formatBdt(report.welfareAllocationPaisa, AppLanguage.ENGLISH)} | ${report.travelNotes.ifBlank { report.welfareNotes }}")
        rows += listOf("12", if (bn) "সমস্যা ও সম্ভাবনা" else "Problems & Opportunities", "-", "Challenges: ${report.challengesFaced} | Opportunities: ${report.opportunitiesIdentified}")
        rows += listOf("13", if (bn) "বার্ষিক / অগ্রগতি মূল্যায়ন" else "Performance Evaluation", ReportCalculations.formatPercentOrNa(report.achievementRate(), AppLanguage.ENGLISH), report.annualHighlights.ifBlank { "-" })
        return headers to rows
    }

    fun extractStandardTable(
        spec: PrintSpec,
        payload: RegisterPrintPayload
    ): Pair<List<String>, List<List<String>>> {
        val (cols, rows, _) = RegisterPrintManager.extractTableData(spec, payload)
        return cols to rows
    }

    fun buildCalendarCsv(
        items: List<CalendarDeadlineItem>,
        language: AppLanguage
    ): String {
        val bn = language == AppLanguage.BENGALI
        val headers = if (bn) {
            listOf("ওয়ার্কস্পেস", "ধাপ", "সময়কাল", "সময়সীমা লেবেল", "শুরু", "শেষ", "শেষ তারিখ", "অবস্থা", "প্রতিবেদন নম্বর")
        } else {
            listOf("Workspace", "Level", "Period Type", "Period Label", "Start Date", "End Date", "Due Date", "Status", "Report Ref")
        }
        val rows = items.map { item ->
            listOf(
                item.workspaceName,
                item.workspaceLevel.label(language),
                item.periodType.label(language),
                item.periodLabel,
                item.startDate,
                item.endDate,
                item.dueDate,
                item.scheduleState.label(language),
                item.linkedReport?.refNumber ?: "-"
            )
        }
        return exportCsvString(headers, rows)
    }

    fun buildComparisonCsv(
        summary: ReportComparisonSummary,
        language: AppLanguage
    ): String {
        val bn = language == AppLanguage.BENGALI
        val headers = if (bn) {
            listOf("সূচক", summary.periodALabel, summary.periodBLabel, "পার্থক্য %")
        } else {
            listOf("Metric", summary.periodALabel, summary.periodBLabel, "Delta %")
        }
        val rows = summary.metrics.map { row ->
            val pct = row.percentageChange?.let { String.format(Locale.US, "%+.1f%%", it) } ?: "N/A"
            val valA = when {
                row.isCurrencyPaisa -> BilingualStrings.formatBdt(row.periodAValue.toLong(), AppLanguage.ENGLISH)
                row.isPercent -> String.format(Locale.US, "%.1f%%", row.periodAValue)
                else -> row.periodAValue.toLong().toString()
            }
            val valB = when {
                row.isCurrencyPaisa -> BilingualStrings.formatBdt(row.periodBValue.toLong(), AppLanguage.ENGLISH)
                row.isPercent -> String.format(Locale.US, "%.1f%%", row.periodBValue)
                else -> row.periodBValue.toLong().toString()
            }
            listOf(
                row.label(language),
                valA,
                valB,
                pct
            )
        }
        return exportCsvString(headers, rows)
    }

    fun buildWorkspaceCsvBackup(
        notes: List<NoteRecord>,
        meetings: List<MeetingRecord>,
        activities: List<ActivityRecord>,
        transactions: List<FinancialTransaction>,
        decisions: List<DecisionTask>,
        reports: List<AdminReport>
    ): String {
        val headers = listOf("Module", "ID/Ref", "Date", "Title/Category", "Status/Type", "Amount_BDT", "Summary")
        val rows = mutableListOf<List<String>>()
        notes.forEach {
            rows += listOf("NOTE", it.id.take(12), it.dateLabel, it.title, it.category, "-", it.content.take(200))
        }
        meetings.forEach {
            rows += listOf("MEETING", it.refNumber, it.meetingDate, it.title, it.category, "-", "Attendance: ${it.aggregateAttendance}; Decisions: ${it.decisions.take(120)}")
        }
        activities.forEach {
            rows += listOf("ACTIVITY", it.id.take(12), it.activityDate, it.title, it.status, "-", "Count: ${it.activityCount}; ${it.description.take(120)}")
        }
        transactions.forEach {
            rows += listOf("FINANCE", it.reference, it.txDate, it.category, it.txType, BilingualStrings.formatBdt(it.amountPaisa, AppLanguage.ENGLISH), it.description.take(120))
        }
        decisions.forEach {
            rows += listOf(it.itemType, it.refNumber, it.decisionDate, it.title, it.status, "-", it.responsibleRole)
        }
        reports.forEach {
            rows += listOf("ADMIN_REPORT", it.refNumber, it.periodLabel, it.title, it.status, BilingualStrings.formatBdt(it.closingBalancePaisa(), AppLanguage.ENGLISH), "${it.workspaceName} (${it.reportLevel})")
        }
        return exportCsvString(headers, rows)
    }

    private fun escapeXml(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private fun colLetters(index: Int): String {
        var idx = index
        val sb = StringBuilder()
        while (idx >= 0) {
            sb.insert(0, ('A' + (idx % 26)))
            idx = (idx / 26) - 1
        }
        return sb.toString()
    }
}
