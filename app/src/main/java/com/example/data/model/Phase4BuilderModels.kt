package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class BuilderFieldType(val labelBn: String, val labelEn: String) {
    SERIAL_NUMBER("ক্রমিক নং", "Serial Number"),
    DATE("তারিখ", "Date"),
    TEXT("টেক্সট", "Text"),
    LONG_TEXT("দীর্ঘ বিবরণ", "Long Text"),
    NUMBER("সংখ্যা", "Number"),
    DECIMAL("দশমিক", "Decimal"),
    CURRENCY("টাকা (BDT)", "Currency"),
    PERCENTAGE("শতাংশ (%)", "Percentage"),
    DROPDOWN("ড্রপডাউন", "Dropdown"),
    CHECKBOX("চেকবক্স", "Checkbox"),
    YES_NO("হ্যাঁ / না", "Yes / No"),
    ATTACHMENT("সংযুক্তি", "Attachment"),
    CALCULATED_FIELD("স্বয়ংক্রিয় হিসাব", "Calculated Field"),
    STATUS("অবস্থা", "Status");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): BuilderFieldType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class ReportSectionKey(val labelBn: String, val labelEn: String) {
    GENERAL_INFO("সাধারণ প্রশাসনিক তথ্য", "General Administrative Information"),
    MEETINGS("সভা সারসংক্ষেপ", "Meeting Summaries"),
    ACTIVITIES("সাধারণ কার্যক্রম সারসংক্ষেপ", "General Activity Summaries"),
    EDUCATION("শিক্ষা কর্মসূচি পরিসংখ্যান", "Educational Program Statistics"),
    PUBLICATIONS("প্রকাশনা ও নথি পরিসংখ্যান", "Publication & Document Statistics"),
    FINANCE("আর্থিক সারসংক্ষেপ (BDT)", "Financial Summaries (BDT)"),
    LIBRARY("পাঠাগার পরিসংখ্যান", "Library Statistics"),
    PROBLEMS_OPPORTUNITIES("সাধারণ সমস্যা ও সম্ভাবনা", "General Problems & Opportunities"),
    SIGNATURES("অনুমোদিত স্বাক্ষর", "Authorized Document Signatures");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun defaultAllNames(): List<String> = entries.map { it.name }
        fun fromRaw(raw: String?): ReportSectionKey? = entries.firstOrNull { it.name == raw }
    }
}

@Keep
@IgnoreExtraProperties
data class BuilderColumnSpec(
    val key: String = "col_1",
    val labelBn: String = "",
    val labelEn: String = "",
    val fieldType: String = BuilderFieldType.TEXT.name,
    val widthWeight: Long = 100L,
    val required: Boolean = false,
    val formula: String = "",
    val dropdownOptions: List<String> = emptyList(),
    val sortOrder: Long = 0L
) {
    fun typeEnum(): BuilderFieldType = BuilderFieldType.fromRaw(fieldType)

    fun label(lang: AppLanguage): String =
        if (lang == AppLanguage.BENGALI) labelBn.ifBlank { labelEn } else labelEn.ifBlank { labelBn }

    fun toMap(): Map<String, Any> = mapOf(
        "key" to key.trim().ifBlank { "col" }.take(40),
        "labelBn" to labelBn.trim().take(80),
        "labelEn" to labelEn.trim().take(80),
        "fieldType" to BuilderFieldType.fromRaw(fieldType).name,
        "widthWeight" to widthWeight.coerceIn(40L, 400L),
        "required" to required,
        "formula" to formula.trim().take(120),
        "dropdownOptions" to dropdownOptions.map { it.trim() }.filter { it.isNotEmpty() }.take(25),
        "sortOrder" to sortOrder
    )
}

@Keep
@IgnoreExtraProperties
data class CustomRegisterSchema(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "Administrative",
    val workspaceId: String = "default",
    val sharedScope: String = SharedScope.PRIVATE.name,
    val archived: Boolean = false,
    val columns: List<BuilderColumnSpec> = defaultBuilderColumns(),
    val rows: List<Map<String, String>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun sharedScopeEnum(): SharedScope = SharedScope.fromRaw(sharedScope)

    fun withReorderedColumns(fromIndex: Int, toIndex: Int): CustomRegisterSchema {
        if (fromIndex !in columns.indices || toIndex !in columns.indices || fromIndex == toIndex) return this
        val mutable = columns.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return copy(columns = mutable.mapIndexed { idx, c -> c.copy(sortOrder = idx.toLong()) })
    }

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name.trim().ifBlank { "Custom Register" }.take(140),
        "description" to description.trim().take(1000),
        "category" to category.trim().ifBlank { "Administrative" }.take(80),
        "workspaceId" to workspaceId.trim().ifBlank { "default" }.take(60),
        "sharedScope" to SharedScope.fromRaw(sharedScope).name,
        "archived" to archived,
        "columns" to columns.ifEmpty { defaultBuilderColumns() }.take(30).mapIndexed { i, col ->
            col.copy(sortOrder = i.toLong()).toMap()
        },
        "rows" to rows.take(200),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().ifBlank { "Custom Register" }.take(140),
        "description" to description.trim().take(1000),
        "category" to category.trim().ifBlank { "Administrative" }.take(80),
        "workspaceId" to workspaceId.trim().ifBlank { "default" }.take(60),
        "sharedScope" to SharedScope.fromRaw(sharedScope).name,
        "archived" to archived,
        "columns" to columns.ifEmpty { defaultBuilderColumns() }.take(30).mapIndexed { i, col ->
            col.copy(sortOrder = i.toLong()).toMap()
        },
        "rows" to rows.take(200),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        fun defaultBuilderColumns(): List<BuilderColumnSpec> = listOf(
            BuilderColumnSpec("sl", "ক্রমিক নং", "Serial No.", BuilderFieldType.SERIAL_NUMBER.name, 55L, true, sortOrder = 0L),
            BuilderColumnSpec("entry_date", "তারিখ", "Date", BuilderFieldType.DATE.name, 85L, true, sortOrder = 1L),
            BuilderColumnSpec("title", "কার্যক্রমের শিরোনাম", "Activity Title", BuilderFieldType.TEXT.name, 140L, true, sortOrder = 2L),
            BuilderColumnSpec("prev_qty", "পূর্ববর্তী", "Previous", BuilderFieldType.NUMBER.name, 75L, false, sortOrder = 3L),
            BuilderColumnSpec("curr_qty", "বর্তমান", "Current", BuilderFieldType.NUMBER.name, 75L, false, sortOrder = 4L),
            BuilderColumnSpec("diff_qty", "বৃদ্ধি", "Increase", BuilderFieldType.CALCULATED_FIELD.name, 75L, false, formula = "CURRENT - PREVIOUS", sortOrder = 5L),
            BuilderColumnSpec("verified", "যাচাইকৃত", "Verified", BuilderFieldType.YES_NO.name, 70L, false, sortOrder = 6L),
            BuilderColumnSpec("status", "অবস্থা", "Status", BuilderFieldType.STATUS.name, 85L, false, dropdownOptions = listOf("PENDING", "IN_PROGRESS", "COMPLETED"), sortOrder = 7L)
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CustomReportDesign(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "মাসিক প্রশাসনিক প্রতিবেদন",
    val subtitle: String = "প্রশাসনিক ও আর্থিক সারসংক্ষেপ ফর্ম",
    val periodType: String = ReportingPeriodType.MONTHLY.name,
    val periodLabel: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val workspaceId: String = "default",
    val workspaceCategory: String = AdminReportLevel.CENTRAL.name,
    val templateStyle: String = ReportPrintLayoutStyle.ORIGINAL_FORM.name,
    val includedSections: List<String> = ReportSectionKey.defaultAllNames(),
    val columnHeadings: List<String> = listOf("ক্রমিক", "বিভাগ / খাত", "পূর্ববর্তী / লক্ষ্য", "বর্তমান / অর্জন", "মন্তব্য / সূত্র"),
    val tableWidthWeights: List<Long> = listOf(10L, 30L, 20L, 20L, 20L),
    val paperSize: String = "A4", // A4, A5, CUSTOM
    val customWidthPt: Long = 595L,
    val customHeightPt: Long = 842L,
    val orientation: String = "LANDSCAPE", // PORTRAIT, LANDSCAPE
    val headerText: String = "E-Register",
    val footerText: String = "Administrative Register Archive",
    val showPageNumbers: Boolean = true,
    val showSignatures: Boolean = true,
    val signatureLabels: List<String> = listOf("প্রস্তুতকারীর স্বাক্ষর", "পর্যালোচনাকারীর স্বাক্ষর", "অনুমোদনকারীর স্বাক্ষর"),
    val signatureConfigs: List<ReportSignatureEntry> = emptyList(),
    val notesAndRemarks: String = "",
    val includeBismillahOptional: Boolean = false,
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun periodEnum(): ReportingPeriodType = ReportingPeriodType.fromRaw(periodType)
    fun categoryEnum(): AdminReportLevel = AdminReportLevel.fromRaw(workspaceCategory)
    fun styleEnum(): ReportPrintLayoutStyle =
        ReportPrintLayoutStyle.entries.firstOrNull { it.name == templateStyle } ?: ReportPrintLayoutStyle.ORIGINAL_FORM

    fun resolvedDimensionsPt(): Pair<Int, Int> {
        val (baseW, baseH) = when (paperSize) {
            "A5" -> 420 to 595
            "CUSTOM" -> customWidthPt.toInt().coerceIn(250, 2000) to customHeightPt.toInt().coerceIn(250, 3000)
            else -> 595 to 842
        }
        return if (orientation == "LANDSCAPE") {
            maxOf(baseW, baseH) to minOf(baseW, baseH)
        } else {
            minOf(baseW, baseH) to maxOf(baseW, baseH)
        }
    }

    fun toCreateMap(uid: String): Map<String, Any> = mutableMapOf<String, Any>(
        "userId" to uid,
        "createdAt" to FieldValue.serverTimestamp()
    ).apply {
        putAll(toUpdateMap())
    }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "title" to title.trim().ifBlank { "Administrative Report Design" }.take(160),
        "subtitle" to subtitle.trim().take(200),
        "periodType" to ReportingPeriodType.fromRaw(periodType).name,
        "periodLabel" to periodLabel.trim().take(80),
        "startDate" to startDate.trim().take(30),
        "endDate" to endDate.trim().take(30),
        "workspaceId" to workspaceId.trim().ifBlank { "default" }.take(60),
        "workspaceCategory" to AdminReportLevel.fromRaw(workspaceCategory).name,
        "templateStyle" to styleEnum().name,
        "includedSections" to includedSections.take(20),
        "columnHeadings" to columnHeadings.take(20),
        "tableWidthWeights" to tableWidthWeights.map { it.coerceIn(5L, 100L) }.take(20),
        "paperSize" to paperSize.let { if (it in listOf("A4", "A5", "CUSTOM")) it else "A4" },
        "customWidthPt" to customWidthPt.coerceIn(200L, 2000L),
        "customHeightPt" to customHeightPt.coerceIn(200L, 3000L),
        "orientation" to if (orientation == "LANDSCAPE") "LANDSCAPE" else "PORTRAIT",
        "headerText" to headerText.trim().take(160),
        "footerText" to footerText.trim().take(160),
        "showPageNumbers" to showPageNumbers,
        "showSignatures" to showSignatures,
        "signatureLabels" to signatureLabels.take(6),
        "signatureConfigs" to signatureConfigs.take(6).map { it.toMap() },
        "notesAndRemarks" to notesAndRemarks.take(3000),
        "includeBismillahOptional" to includeBismillahOptional,
        "archived" to archived,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
