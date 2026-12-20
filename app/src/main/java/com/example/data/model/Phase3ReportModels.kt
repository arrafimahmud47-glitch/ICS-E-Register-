package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class AdminReportLevel(val labelBn: String, val labelEn: String) {
    CENTRAL("কেন্দ্রীয়", "Central"),
    DISTRICT("জেলা", "District"),
    METROPOLITAN("মহানগর", "Metropolitan"),
    THANA("থানা", "Thana"),
    WARD("ওয়ার্ড", "Ward"),
    SUB_BRANCH("উপশাখা", "Sub-branch");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): AdminReportLevel =
            entries.firstOrNull { it.name == raw } ?: CENTRAL
    }
}

enum class ReportingPeriodType(val labelBn: String, val labelEn: String) {
    WEEKLY("সাপ্তাহিক প্রতিবেদন", "Weekly Report"),
    MONTHLY("মাসিক প্রতিবেদন", "Monthly Report"),
    QUARTERLY("ত্রৈমাসিক প্রতিবেদন", "Quarterly Report"),
    HALF_YEARLY("ষাণ্মাসিক প্রতিবেদন", "Half-Yearly Report"),
    ANNUAL("বার্ষিক প্রতিবেদন", "Annual Report"),
    CUSTOM("কাস্টম সময়সীমা", "Custom Date-Range");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): ReportingPeriodType =
            entries.firstOrNull { it.name == raw } ?: MONTHLY
    }
}

enum class ReportWorkflowStatus(val labelBn: String, val labelEn: String) {
    DRAFT("খসড়া", "Draft"),
    SUBMITTED("দাখিলকৃত", "Submitted"),
    UNDER_REVIEW("পর্যালোচনাধীন", "Under Review"),
    APPROVED("অনুমোদিত", "Approved"),
    RETURNED_FOR_CORRECTION("সংশোধনের জন্য ফেরত", "Returned for Correction"),
    ARCHIVED("আর্কাইভকৃত", "Archived");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn
    fun isPendingReview(): Boolean = this == SUBMITTED || this == UNDER_REVIEW

    companion object {
        fun fromRaw(raw: String?): ReportWorkflowStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class ReportPrintLayoutStyle(val labelBn: String, val labelEn: String) {
    ORIGINAL_FORM("মূল ফর্ম-ভিত্তিক টেবিল লেআউট", "Original Form Table Layout"),
    MODERN_PREMIUM("আধুনিক প্রিমিয়াম লেআউট", "Modern Premium Layout"),
    MINIMAL_ADMIN("মিনিমাল প্রশাসনিক লেআউট", "Minimal Administrative Layout");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn
}

enum class ReportColumnType(val labelBn: String, val labelEn: String) {
    SERIAL_NUMBER("ক্রমিক নং", "Serial Number"),
    DATE("তারিখ", "Date"),
    TEXT("টেক্সট", "Text"),
    NUMBER("সংখ্যা", "Number"),
    DECIMAL("দশমিক", "Decimal"),
    CURRENCY("টাকা (BDT)", "Currency"),
    PERCENTAGE("শতাংশ (%)", "Percentage"),
    DROPDOWN("ড্রপডাউন", "Dropdown"),
    MULTILINE_DESCRIPTION("বিস্তারিত বিবরণ", "Multiline Description"),
    ATTACHMENT("সংযুক্তি", "Attachment"),
    STATUS("অবস্থা", "Status"),
    CALCULATED_FIELD("স্বয়ংক্রিয় হিসাব", "Calculated Field");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): ReportColumnType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

@Keep
@IgnoreExtraProperties
data class AdminWorkspace(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "E-Register Central",
    val code: String = "WS-CENTRAL",
    val level: String = AdminReportLevel.CENTRAL.name,
    val parentWorkspaceName: String = "",
    val description: String = "",
    val deadlineDayOfMonth: Long = 5L,
    val weeklyDeadlineDay: String = "THURSDAY",
    val authorizedEmails: List<String> = emptyList(),
    val active: Boolean = true,
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun levelEnum(): AdminReportLevel = AdminReportLevel.fromRaw(level)

    fun isEmailAuthorized(email: String?): Boolean {
        if (authorizedEmails.isEmpty()) return true
        val norm = email?.trim()?.lowercase(Locale.US).orEmpty()
        return norm.isNotBlank() && authorizedEmails.any { it.trim().lowercase(Locale.US) == norm }
    }

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name.trim().ifBlank { "ICS Workspace" }.take(120),
        "code" to code.trim().ifBlank { "WS-01" }.take(40),
        "level" to AdminReportLevel.fromRaw(level).name,
        "parentWorkspaceName" to parentWorkspaceName.trim().take(120),
        "description" to description.trim().take(500),
        "deadlineDayOfMonth" to deadlineDayOfMonth.coerceIn(1L, 28L),
        "weeklyDeadlineDay" to weeklyDeadlineDay.trim().ifBlank { "THURSDAY" }.take(20),
        "authorizedEmails" to authorizedEmails.map { it.trim() }.filter { it.isNotEmpty() }.take(30),
        "active" to active,
        "archived" to archived,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().ifBlank { "ICS Workspace" }.take(120),
        "code" to code.trim().ifBlank { "WS-01" }.take(40),
        "level" to AdminReportLevel.fromRaw(level).name,
        "parentWorkspaceName" to parentWorkspaceName.trim().take(120),
        "description" to description.trim().take(500),
        "deadlineDayOfMonth" to deadlineDayOfMonth.coerceIn(1L, 28L),
        "weeklyDeadlineDay" to weeklyDeadlineDay.trim().ifBlank { "THURSDAY" }.take(20),
        "authorizedEmails" to authorizedEmails.map { it.trim() }.filter { it.isNotEmpty() }.take(30),
        "active" to active,
        "archived" to archived,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ReportIncomeRow(
    val category: String = "",
    val budgetAllocationPaisa: Long = 0L,
    val openingPaisa: Long = 0L,
    val receivedPaisa: Long = 0L,
    val outstandingPaisa: Long = 0L,
    val receiptRef: String = ""
) {
    fun totalPaisa(): Long = openingPaisa + receivedPaisa

    fun toMap(): Map<String, Any> = mapOf(
        "category" to category.trim().ifBlank { "General" }.take(80),
        "budgetAllocationPaisa" to budgetAllocationPaisa.coerceAtLeast(0L),
        "openingPaisa" to openingPaisa.coerceAtLeast(0L),
        "receivedPaisa" to receivedPaisa.coerceAtLeast(0L),
        "outstandingPaisa" to outstandingPaisa.coerceAtLeast(0L),
        "receiptRef" to receiptRef.trim().take(80)
    )
}

@Keep
@IgnoreExtraProperties
data class ReportExpenseRow(
    val category: String = "",
    val amountPaisa: Long = 0L,
    val paymentDate: String = "",
    val description: String = "",
    val receiptRef: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "category" to category.trim().ifBlank { "General" }.take(80),
        "amountPaisa" to amountPaisa.coerceAtLeast(0L),
        "paymentDate" to paymentDate.trim().take(30),
        "description" to description.trim().take(300),
        "receiptRef" to receiptRef.trim().take(80)
    )
}

@Keep
@IgnoreExtraProperties
data class ReportColumnDefinition(
    val key: String = "",
    val labelBn: String = "",
    val labelEn: String = "",
    val columnType: String = ReportColumnType.TEXT.name,
    val required: Boolean = false,
    val visible: Boolean = true,
    val formula: String = "",
    val dropdownOptions: List<String> = emptyList(),
    val sortOrder: Long = 0L
) {
    fun typeEnum(): ReportColumnType = ReportColumnType.fromRaw(columnType)
    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn.ifBlank { labelEn } else labelEn.ifBlank { labelBn }

    fun toMap(): Map<String, Any> = mapOf(
        "key" to key.trim().ifBlank { "col" }.take(40),
        "labelBn" to labelBn.trim().take(80),
        "labelEn" to labelEn.trim().take(80),
        "columnType" to ReportColumnType.fromRaw(columnType).name,
        "required" to required,
        "visible" to visible,
        "formula" to formula.trim().take(120),
        "dropdownOptions" to dropdownOptions.map { it.trim() }.filter { it.isNotEmpty() }.take(20),
        "sortOrder" to sortOrder
    )
}

@Keep
@IgnoreExtraProperties
data class ColumnTemplate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val moduleScope: String = "ADMIN_REPORT",
    val columns: List<ReportColumnDefinition> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name.trim().ifBlank { "Standard Administrative Table" }.take(120),
        "moduleScope" to moduleScope.trim().ifBlank { "ADMIN_REPORT" }.take(60),
        "columns" to columns.take(30).mapIndexed { index, col ->
            col.copy(sortOrder = index.toLong()).toMap()
        },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().ifBlank { "Standard Administrative Table" }.take(120),
        "moduleScope" to moduleScope.trim().ifBlank { "ADMIN_REPORT" }.take(60),
        "columns" to columns.take(30).mapIndexed { index, col ->
            col.copy(sortOrder = index.toLong()).toMap()
        },
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AdminReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workspaceId: String = "default",
    val workspaceName: String = "E-Register",
    val reportLevel: String = AdminReportLevel.CENTRAL.name,
    val periodType: String = ReportingPeriodType.MONTHLY.name,
    val periodLabel: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val submissionDeadline: String = "",
    val title: String = "",
    val refNumber: String = "",
    val reportingDesk: String = "",
    val preparedByRole: String = "Administrator",
    val includeBismillahHeader: Boolean = false,
    val status: String = ReportWorkflowStatus.DRAFT.name,
    val reviewerComments: String = "",
    val submittedDateLabel: String = "",
    val reviewedDateLabel: String = "",
    val isRevision: Boolean = false,
    val revisionNote: String = "",
    val revisionHistory: List<String> = emptyList(),

    // Section 1 & 2: General & Meeting Summary (aggregate counts only)
    val generalSummary: String = "",
    val meetingsCount: Long = 0L,
    val totalAggregateAttendance: Long = 0L,
    val resolutionsCount: Long = 0L,
    val meetingHighlights: String = "",

    // Section 3: General Activity Summary
    val activitiesTarget: Long = 0L,
    val activitiesCompleted: Long = 0L,
    val activitiesInProgress: Long = 0L,
    val activityHighlights: String = "",

    // Section 4, 5, 6, 7: Educational, Publication, Institutional Admin, Library
    val eduSessionsCount: Long = 0L,
    val eduWorkshopsCount: Long = 0L,
    val eduTarget: Long = 0L,
    val eduAchieved: Long = 0L,
    val eduNotes: String = "",
    val publicationsDistributed: Long = 0L,
    val circularsIssued: Long = 0L,
    val documentsArchivedCount: Long = 0L,
    val distributionNotes: String = "",
    val officeDeskDays: Long = 0L,
    val administrativeReviewsCount: Long = 0L,
    val administrativeInitiatives: String = "",
    val booksAvailable: Long = 0L,
    val booksIssued: Long = 0L,
    val booksReturned: Long = 0L,
    val damagedOrMissingBooks: Long = 0L,
    val readingResourcesCount: Long = 0L,
    val eduDocumentsArchived: Long = 0L,

    // Section 8: Financial Report (Income + Expenditure tables)
    val openingBalancePaisa: Long = 0L,
    val incomeEntries: List<ReportIncomeRow> = emptyList(),
    val expenseEntries: List<ReportExpenseRow> = emptyList(),

    // Section 9, 10, 11, 12: Welfare, General Admin Travel, Problems/Opportunities, Responsibilities, Performance
    val welfareProgramsCount: Long = 0L,
    val welfareAllocationPaisa: Long = 0L,
    val welfareNotes: String = "",
    val travelTripsCount: Long = 0L,
    val travelDaysCount: Long = 0L,
    val travelExpensePaisa: Long = 0L,
    val travelNotes: String = "",
    val challengesFaced: String = "",
    val opportunitiesIdentified: String = "",
    val proposedActions: String = "",
    val assignedResponsibilitiesSummary: String = "",
    val pendingTasksCount: Long = 0L,
    val completedTasksCount: Long = 0L,
    val previousPeriodValue: Double = 0.0,
    val currentPeriodValue: Double = 0.0,
    val targetValue: Double = 0.0,
    val achievementValue: Double = 0.0,
    val annualHighlights: String = "",

    // Supporting documents, Column Engine rows & Configurable Signatures
    val attachmentRefs: List<String> = emptyList(),
    val columnTemplateId: String = "",
    val customColumnRows: List<Map<String, String>> = emptyList(),
    val signatureConfigs: List<ReportSignatureEntry> = emptyList(),

    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun levelEnum(): AdminReportLevel = AdminReportLevel.fromRaw(reportLevel)
    fun periodEnum(): ReportingPeriodType = ReportingPeriodType.fromRaw(periodType)
    fun statusEnum(): ReportWorkflowStatus = ReportWorkflowStatus.fromRaw(status)

    fun totalBudgetAllocationPaisa(): Long = incomeEntries.sumOf { it.budgetAllocationPaisa.coerceAtLeast(0L) }
    fun totalReceivedPaisa(): Long = incomeEntries.sumOf { it.receivedPaisa.coerceAtLeast(0L) }
    fun totalOutstandingPaisa(): Long = incomeEntries.sumOf { it.outstandingPaisa.coerceAtLeast(0L) }
    fun totalIncomePaisa(): Long = incomeEntries.sumOf { it.totalPaisa() }
    fun totalExpensePaisa(): Long = expenseEntries.sumOf { it.amountPaisa }
    fun surplusOrDeficitPaisa(): Long = totalIncomePaisa() - totalExpensePaisa()
    fun validateFinancials(language: AppLanguage): FinancialArithmeticValidationResult =
        FinancialReportValidationEngine.validate(
            previousBalancePaisa = openingBalancePaisa,
            incomeEntries = incomeEntries,
            expenseEntries = expenseEntries,
            welfareAllocationPaisa = welfareAllocationPaisa,
            travelExpensePaisa = travelExpensePaisa,
            language = language
        )
    fun closingBalancePaisa(): Long =
        ReportCalculations.calculateClosingBalancePaisa(
            openingBalancePaisa = openingBalancePaisa,
            totalIncomePaisa = totalIncomePaisa(),
            totalExpensePaisa = totalExpensePaisa()
        )

    fun increaseValue(): Double =
        ReportCalculations.calculateIncrease(currentPeriodValue, previousPeriodValue)

    fun percentageChange(): Double? =
        ReportCalculations.calculatePercentageChange(currentPeriodValue, previousPeriodValue)

    fun achievementRate(): Double? =
        ReportCalculations.calculateAchievementRate(achievementValue, targetValue)

    fun toCreateMap(uid: String): Map<String, Any> =
        mutableMapOf<String, Any>(
            "userId" to uid,
            "createdAt" to FieldValue.serverTimestamp()
        ).apply {
            putAll(toUpdateMap())
        }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "workspaceId" to workspaceId.trim().ifBlank { "default" }.take(60),
        "workspaceName" to workspaceName.trim().ifBlank { "E-Register" }.take(120),
        "reportLevel" to AdminReportLevel.fromRaw(reportLevel).name,
        "periodType" to ReportingPeriodType.fromRaw(periodType).name,
        "periodLabel" to periodLabel.trim().take(80),
        "startDate" to startDate.trim().take(30),
        "endDate" to endDate.trim().take(30),
        "submissionDeadline" to submissionDeadline.trim().take(30),
        "title" to title.trim().ifBlank { "Monthly Administrative Report" }.take(160),
        "refNumber" to refNumber.trim().ifBlank { "RPT-001" }.take(60),
        "reportingDesk" to reportingDesk.trim().take(100),
        "preparedByRole" to preparedByRole.trim().ifBlank { "Administrator" }.take(80),
        "includeBismillahHeader" to includeBismillahHeader,
        "status" to ReportWorkflowStatus.fromRaw(status).name,
        "reviewerComments" to reviewerComments.take(2000),
        "submittedDateLabel" to submittedDateLabel.trim().take(40),
        "reviewedDateLabel" to reviewedDateLabel.trim().take(40),
        "isRevision" to isRevision,
        "revisionNote" to revisionNote.trim().take(400),
        "revisionHistory" to revisionHistory.take(50),
        "generalSummary" to generalSummary.take(5000),
        "meetingsCount" to meetingsCount.coerceAtLeast(0L),
        "totalAggregateAttendance" to totalAggregateAttendance.coerceAtLeast(0L),
        "resolutionsCount" to resolutionsCount.coerceAtLeast(0L),
        "meetingHighlights" to meetingHighlights.take(3000),
        "activitiesTarget" to activitiesTarget.coerceAtLeast(0L),
        "activitiesCompleted" to activitiesCompleted.coerceAtLeast(0L),
        "activitiesInProgress" to activitiesInProgress.coerceAtLeast(0L),
        "activityHighlights" to activityHighlights.take(3000),
        "eduSessionsCount" to eduSessionsCount.coerceAtLeast(0L),
        "eduWorkshopsCount" to eduWorkshopsCount.coerceAtLeast(0L),
        "eduTarget" to eduTarget.coerceAtLeast(0L),
        "eduAchieved" to eduAchieved.coerceAtLeast(0L),
        "eduNotes" to eduNotes.take(3000),
        "publicationsDistributed" to publicationsDistributed.coerceAtLeast(0L),
        "circularsIssued" to circularsIssued.coerceAtLeast(0L),
        "documentsArchivedCount" to documentsArchivedCount.coerceAtLeast(0L),
        "distributionNotes" to distributionNotes.take(3000),
        "officeDeskDays" to officeDeskDays.coerceAtLeast(0L),
        "administrativeReviewsCount" to administrativeReviewsCount.coerceAtLeast(0L),
        "administrativeInitiatives" to administrativeInitiatives.take(3000),
        "booksAvailable" to booksAvailable.coerceAtLeast(0L),
        "booksIssued" to booksIssued.coerceAtLeast(0L),
        "booksReturned" to booksReturned.coerceAtLeast(0L),
        "damagedOrMissingBooks" to damagedOrMissingBooks.coerceAtLeast(0L),
        "readingResourcesCount" to readingResourcesCount.coerceAtLeast(0L),
        "eduDocumentsArchived" to eduDocumentsArchived.coerceAtLeast(0L),
        "openingBalancePaisa" to openingBalancePaisa.coerceAtLeast(0L),
        "incomeEntries" to incomeEntries.take(50).map { it.toMap() },
        "expenseEntries" to expenseEntries.take(50).map { it.toMap() },
        "welfareProgramsCount" to welfareProgramsCount.coerceAtLeast(0L),
        "welfareAllocationPaisa" to welfareAllocationPaisa.coerceAtLeast(0L),
        "welfareNotes" to welfareNotes.take(3000),
        "travelTripsCount" to travelTripsCount.coerceAtLeast(0L),
        "travelDaysCount" to travelDaysCount.coerceAtLeast(0L),
        "travelExpensePaisa" to travelExpensePaisa.coerceAtLeast(0L),
        "travelNotes" to travelNotes.take(3000),
        "challengesFaced" to challengesFaced.take(3000),
        "opportunitiesIdentified" to opportunitiesIdentified.take(3000),
        "proposedActions" to proposedActions.take(3000),
        "assignedResponsibilitiesSummary" to assignedResponsibilitiesSummary.take(3000),
        "pendingTasksCount" to pendingTasksCount.coerceAtLeast(0L),
        "completedTasksCount" to completedTasksCount.coerceAtLeast(0L),
        "previousPeriodValue" to previousPeriodValue,
        "currentPeriodValue" to currentPeriodValue,
        "targetValue" to targetValue,
        "achievementValue" to achievementValue,
        "annualHighlights" to annualHighlights.take(3000),
        "attachmentRefs" to attachmentRefs.take(20),
        "columnTemplateId" to columnTemplateId.trim().take(80),
        "customColumnRows" to customColumnRows.take(50),
        "signatureConfigs" to signatureConfigs.take(6).map { it.toMap() },
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

data class PeriodBounds(
    val periodLabel: String,
    val startDate: String,
    val endDate: String,
    val defaultDeadlineDate: String
)

data class ConsolidatedReportSummary(
    val periodType: ReportingPeriodType,
    val periodLabel: String,
    val totalReports: Int,
    val approvedReports: Int,
    val pendingReports: Int,
    val returnedReports: Int,
    val draftReports: Int,
    val totalMeetings: Long,
    val totalAggregateAttendance: Long,
    val totalActivitiesCompleted: Long,
    val totalEduSessions: Long,
    val totalPublicationsDistributed: Long,
    val totalOpeningPaisa: Long,
    val totalIncomePaisa: Long,
    val totalExpensePaisa: Long,
    val totalClosingPaisa: Long,
    val missingWorkspaceNames: List<String>,
    val statusBreakdown: Map<ReportWorkflowStatus, Int>
)

object ReportCalculations {

    fun calculateIncrease(currentValue: Double, previousValue: Double): Double =
        currentValue - previousValue

    fun calculatePercentageChange(currentValue: Double, previousValue: Double): Double? {
        if (previousValue == 0.0) return null
        val increase = calculateIncrease(currentValue, previousValue)
        return (increase / previousValue) * 100.0
    }

    fun calculateAchievementRate(achievement: Double, target: Double): Double? {
        if (target == 0.0) return null
        return (achievement / target) * 100.0
    }

    fun calculateClosingBalancePaisa(
        openingBalancePaisa: Long,
        totalIncomePaisa: Long,
        totalExpensePaisa: Long
    ): Long = openingBalancePaisa + totalIncomePaisa - totalExpensePaisa

    fun formatPercentOrNa(value: Double?, language: AppLanguage): String {
        if (value == null) return if (language == AppLanguage.BENGALI) "প্রযোজ্য নয়" else "N/A"
        val formatted = String.format(Locale.US, "%.1f%%", value)
        return if (language == AppLanguage.BENGALI) {
            toBengaliDigitsLocal(formatted)
        } else {
            formatted
        }
    }

    fun hasDuplicatePeriodSubmission(
        existingReports: List<AdminReport>,
        candidate: AdminReport
    ): AdminReport? {
        if (candidate.isRevision) return null
        val targetWs = candidate.workspaceId.trim().lowercase(Locale.US)
        val targetPeriod = candidate.periodType.trim().uppercase(Locale.US)
        val targetLabel = candidate.periodLabel.trim().lowercase(Locale.US)
        if (targetLabel.isBlank()) return null

        return existingReports.firstOrNull { existing ->
            existing.id != candidate.id &&
                existing.workspaceId.trim().lowercase(Locale.US) == targetWs &&
                existing.periodType.trim().uppercase(Locale.US) == targetPeriod &&
                existing.periodLabel.trim().lowercase(Locale.US) == targetLabel &&
                existing.statusEnum() in setOf(
                    ReportWorkflowStatus.SUBMITTED,
                    ReportWorkflowStatus.UNDER_REVIEW,
                    ReportWorkflowStatus.APPROVED
                )
        }
    }

    fun buildCalculationAuditTrail(report: AdminReport, language: AppLanguage): List<String> {
        val bn = language == AppLanguage.BENGALI
        val openTaka = String.format(Locale.US, "%.2f", report.openingBalancePaisa / 100.0)
        val incTaka = String.format(Locale.US, "%.2f", report.totalIncomePaisa() / 100.0)
        val expTaka = String.format(Locale.US, "%.2f", report.totalExpensePaisa() / 100.0)
        val closeTaka = String.format(Locale.US, "%.2f", report.closingBalancePaisa() / 100.0)
        val increase = calculateIncrease(report.currentPeriodValue, report.previousPeriodValue)
        val pctStr = formatPercentOrNa(report.percentageChange(), language)
        val achStr = formatPercentOrNa(report.achievementRate(), language)
        return if (bn) {
            listOf(
                "সমাপনী জের = প্রারম্ভিক ($openTaka) + মোট আয় ($incTaka) - মোট ব্যয় ($expTaka) = ৳ $closeTaka",
                "বৃদ্ধি/ঘাটতি = বর্তমান (${report.currentPeriodValue}) - পূর্ববর্তী (${report.previousPeriodValue}) = ${String.format(Locale.US, "%+.2f", increase)}",
                "শতাংশ পরিবর্তন = (বৃদ্ধি / পূর্ববর্তী) × ১০০ = $pctStr",
                "অর্জন হার = (অর্জন ${report.achievementValue} / লক্ষ্য ${report.targetValue}) × ১০০ = $achStr"
            )
        } else {
            listOf(
                "Closing Balance = Opening ($openTaka) + Income ($incTaka) - Expense ($expTaka) = BDT $closeTaka",
                "Increase = Current (${report.currentPeriodValue}) - Previous (${report.previousPeriodValue}) = ${String.format(Locale.US, "%+.2f", increase)}",
                "% Change = (Increase / Previous) × 100 = $pctStr",
                "Achievement % = (${report.achievementValue} / ${report.targetValue}) × 100 = $achStr"
            )
        }
    }

    fun evaluateColumnFormula(formula: String, values: Map<String, Double>): Double? {
        val norm = formula.trim().uppercase(Locale.US)
        if (norm.isEmpty()) return null
        return when {
            norm == "CURRENT - PREVIOUS" -> {
                val cur = values["CURRENT"] ?: 0.0
                val prev = values["PREVIOUS"] ?: 0.0
                calculateIncrease(cur, prev)
            }
            norm == "(INCREASE / PREVIOUS) * 100" -> {
                val cur = values["CURRENT"] ?: 0.0
                val prev = values["PREVIOUS"] ?: 0.0
                calculatePercentageChange(cur, prev)
            }
            norm == "(ACHIEVEMENT / TARGET) * 100" -> {
                val ach = values["ACHIEVEMENT"] ?: 0.0
                val tgt = values["TARGET"] ?: 0.0
                calculateAchievementRate(ach, tgt)
            }
            norm == "OPENING + INCOME - EXPENDITURE" -> {
                (values["OPENING"] ?: 0.0) + (values["INCOME"] ?: 0.0) - (values["EXPENDITURE"] ?: 0.0)
            }
            norm.contains("+") -> {
                val parts = norm.split("+").map { it.trim() }
                parts.sumOf { values[it] ?: it.toDoubleOrNull() ?: 0.0 }
            }
            norm.contains("-") -> {
                val parts = norm.split("-").map { it.trim() }
                if (parts.size >= 2) {
                    val first = values[parts[0]] ?: parts[0].toDoubleOrNull() ?: 0.0
                    val second = values[parts[1]] ?: parts[1].toDoubleOrNull() ?: 0.0
                    first - second
                } else null
            }
            else -> values[norm]
        }
    }

    fun calculatePeriodBounds(
        periodType: ReportingPeriodType,
        anchorIsoDate: String,
        customStart: String = "",
        customEnd: String = "",
        deadlineDayOfMonth: Int = 5
    ): PeriodBounds {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance(Locale.US)
        val parsed = runCatching { sdf.parse(anchorIsoDate.trim()) }.getOrNull()
        if (parsed != null) cal.time = parsed

        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) // 0-based

        return when (periodType) {
            ReportingPeriodType.WEEKLY -> {
                val startCal = (cal.clone() as Calendar).apply {
                    firstDayOfWeek = Calendar.SATURDAY
                    set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
                }
                val endCal = (startCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 6) }
                val deadlineCal = (endCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 2) }
                val weekNo = startCal.get(Calendar.WEEK_OF_YEAR)
                PeriodBounds(
                    periodLabel = "$year-W${weekNo.toString().padStart(2, '0')}",
                    startDate = sdf.format(startCal.time),
                    endDate = sdf.format(endCal.time),
                    defaultDeadlineDate = sdf.format(deadlineCal.time)
                )
            }

            ReportingPeriodType.MONTHLY -> {
                val startCal = Calendar.getInstance(Locale.US).apply { set(year, month, 1) }
                val endCal = Calendar.getInstance(Locale.US).apply {
                    set(year, month, startCal.getActualMaximum(Calendar.DAY_OF_MONTH))
                }
                val deadlineCal = (endCal.clone() as Calendar).apply {
                    add(Calendar.MONTH, 1)
                    set(Calendar.DAY_OF_MONTH, deadlineDayOfMonth.coerceIn(1, 28))
                }
                PeriodBounds(
                    periodLabel = String.format(Locale.US, "%04d-%02d", year, month + 1),
                    startDate = sdf.format(startCal.time),
                    endDate = sdf.format(endCal.time),
                    defaultDeadlineDate = sdf.format(deadlineCal.time)
                )
            }

            ReportingPeriodType.QUARTERLY -> {
                val q = (month / 3) + 1
                val startMonth = (q - 1) * 3
                val endMonth = startMonth + 2
                val startCal = Calendar.getInstance(Locale.US).apply { set(year, startMonth, 1) }
                val endCal = Calendar.getInstance(Locale.US).apply {
                    set(year, endMonth, 1)
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                }
                val deadlineCal = (endCal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, 10)
                }
                PeriodBounds(
                    periodLabel = "$year-Q$q",
                    startDate = sdf.format(startCal.time),
                    endDate = sdf.format(endCal.time),
                    defaultDeadlineDate = sdf.format(deadlineCal.time)
                )
            }

            ReportingPeriodType.HALF_YEARLY -> {
                val half = if (month < 6) 1 else 2
                val startMonth = if (half == 1) 0 else 6
                val endMonth = if (half == 1) 5 else 11
                val startCal = Calendar.getInstance(Locale.US).apply { set(year, startMonth, 1) }
                val endCal = Calendar.getInstance(Locale.US).apply {
                    set(year, endMonth, 1)
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                }
                val deadlineCal = (endCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 15) }
                PeriodBounds(
                    periodLabel = "$year-H$half",
                    startDate = sdf.format(startCal.time),
                    endDate = sdf.format(endCal.time),
                    defaultDeadlineDate = sdf.format(deadlineCal.time)
                )
            }

            ReportingPeriodType.ANNUAL -> {
                val startCal = Calendar.getInstance(Locale.US).apply { set(year, Calendar.JANUARY, 1) }
                val endCal = Calendar.getInstance(Locale.US).apply { set(year, Calendar.DECEMBER, 31) }
                val deadlineCal = Calendar.getInstance(Locale.US).apply { set(year + 1, Calendar.JANUARY, 15) }
                PeriodBounds(
                    periodLabel = "$year",
                    startDate = sdf.format(startCal.time),
                    endDate = sdf.format(endCal.time),
                    defaultDeadlineDate = sdf.format(deadlineCal.time)
                )
            }

            ReportingPeriodType.CUSTOM -> {
                val s = customStart.trim().ifBlank { sdf.format(cal.time) }
                val e = customEnd.trim().ifBlank { sdf.format(cal.time) }
                PeriodBounds(
                    periodLabel = "$s .. $e",
                    startDate = s,
                    endDate = e,
                    defaultDeadlineDate = e
                )
            }
        }
    }

    fun consolidateReports(
        reports: List<AdminReport>,
        workspaces: List<AdminWorkspace>,
        periodType: ReportingPeriodType,
        periodFilter: String
    ): ConsolidatedReportSummary {
        val scoped = reports.filter { r ->
            r.periodEnum() == periodType &&
                (periodFilter.isBlank() || r.periodLabel.contains(periodFilter.trim(), ignoreCase = true)) &&
                r.statusEnum() != ReportWorkflowStatus.ARCHIVED
        }
        val activeWorkspaceNames = workspaces.filter { it.active }.map { it.name.trim() }.distinct()
        val reportedNames = scoped.map { it.workspaceName.trim() }.toSet()
        val missing = activeWorkspaceNames.filter { it !in reportedNames }

        val breakdown = ReportWorkflowStatus.entries.associateWith { st ->
            scoped.count { it.statusEnum() == st }
        }

        val totalOpening = scoped.sumOf { it.openingBalancePaisa }
        val totalIncome = scoped.sumOf { it.totalIncomePaisa() }
        val totalExpense = scoped.sumOf { it.totalExpensePaisa() }
        val totalClosing = calculateClosingBalancePaisa(totalOpening, totalIncome, totalExpense)

        return ConsolidatedReportSummary(
            periodType = periodType,
            periodLabel = periodFilter.ifBlank { periodType.labelEn },
            totalReports = scoped.size,
            approvedReports = breakdown[ReportWorkflowStatus.APPROVED] ?: 0,
            pendingReports = (breakdown[ReportWorkflowStatus.SUBMITTED] ?: 0) +
                (breakdown[ReportWorkflowStatus.UNDER_REVIEW] ?: 0),
            returnedReports = breakdown[ReportWorkflowStatus.RETURNED_FOR_CORRECTION] ?: 0,
            draftReports = breakdown[ReportWorkflowStatus.DRAFT] ?: 0,
            totalMeetings = scoped.sumOf { it.meetingsCount },
            totalAggregateAttendance = scoped.sumOf { it.totalAggregateAttendance },
            totalActivitiesCompleted = scoped.sumOf { it.activitiesCompleted },
            totalEduSessions = scoped.sumOf { it.eduSessionsCount },
            totalPublicationsDistributed = scoped.sumOf { it.publicationsDistributed },
            totalOpeningPaisa = totalOpening,
            totalIncomePaisa = totalIncome,
            totalExpensePaisa = totalExpense,
            totalClosingPaisa = totalClosing,
            missingWorkspaceNames = missing,
            statusBreakdown = breakdown
        )
    }

    fun defaultAdminColumns(): List<ReportColumnDefinition> = listOf(
        ReportColumnDefinition("sl", "ক্রমিক নং", "Serial No.", ReportColumnType.SERIAL_NUMBER.name, required = true, visible = true, sortOrder = 0L),
        ReportColumnDefinition("section", "কার্যক্রমের খাত", "Activity Category", ReportColumnType.TEXT.name, required = true, visible = true, sortOrder = 1L),
        ReportColumnDefinition("previous", "পূর্ববর্তী সংখ্যা", "Previous", ReportColumnType.NUMBER.name, required = false, visible = true, sortOrder = 2L),
        ReportColumnDefinition("current", "বর্তমান সংখ্যা", "Current", ReportColumnType.NUMBER.name, required = true, visible = true, sortOrder = 3L),
        ReportColumnDefinition("target", "লক্ষ্যমাত্রা", "Target", ReportColumnType.NUMBER.name, required = false, visible = true, sortOrder = 4L),
        ReportColumnDefinition("achievement", "অর্জন", "Achievement", ReportColumnType.NUMBER.name, required = false, visible = true, sortOrder = 5L),
        ReportColumnDefinition("increase", "বৃদ্ধি/ঘাটতি", "Increase", ReportColumnType.CALCULATED_FIELD.name, required = false, visible = true, formula = "CURRENT - PREVIOUS", sortOrder = 6L),
        ReportColumnDefinition("rate", "অর্জন হার (%)", "Achievement %", ReportColumnType.CALCULATED_FIELD.name, required = false, visible = true, formula = "(ACHIEVEMENT / TARGET) * 100", sortOrder = 7L),
        ReportColumnDefinition("status", "অবস্থা", "Status", ReportColumnType.STATUS.name, required = false, visible = true, dropdownOptions = listOf("COMPLETED", "IN_PROGRESS", "PENDING"), sortOrder = 8L),
        ReportColumnDefinition("notes", "মন্তব্য", "Remarks", ReportColumnType.MULTILINE_DESCRIPTION.name, required = false, visible = true, sortOrder = 9L)
    )

    private fun toBengaliDigitsLocal(input: String): String {
        val bn = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        return buildString(input.length) {
            for (c in input) {
                if (c in '0'..'9') append(bn[c - '0']) else append(c)
            }
        }
    }
}
