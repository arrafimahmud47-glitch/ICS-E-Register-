package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class BackupType(val labelBn: String, val labelEn: String) {
    MANUAL("ম্যানুয়াল ব্যাকআপ", "Manual Backup"),
    SCHEDULED("নির্ধারিত ব্যাকআপ", "Scheduled Backup"),
    RECOVERY_POINT("পূর্ব-পুনরুদ্ধার সেফটি পয়েন্ট", "Pre-Restore Recovery Point");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): BackupType =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

enum class BackupFormat(val labelBn: String, val labelEn: String) {
    JSON("JSON (সম্পূর্ণ)", "JSON (Full)"),
    CSV("CSV (স্প্রেডশিট)", "CSV (Spreadsheet)"),
    PDF("PDF (আর্কাইভ)", "PDF (Archive)");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): BackupFormat =
            entries.firstOrNull { it.name == raw } ?: JSON
    }
}

enum class BackupScheduleFrequency(val labelBn: String, val labelEn: String, val intervalMillis: Long) {
    OFF("বন্ধ", "Off", 0L),
    DAILY("দৈনিক", "Daily", 24L * 60L * 60L * 1000L),
    WEEKLY("সাপ্তাহিক", "Weekly", 7L * 24L * 60L * 60L * 1000L),
    MONTHLY("মাসিক", "Monthly", 30L * 24L * 60L * 60L * 1000L);

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): BackupScheduleFrequency =
            entries.firstOrNull { it.name == raw } ?: OFF
    }
}

@Keep
@IgnoreExtraProperties
data class BackupRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val backupType: String = BackupType.MANUAL.name,
    val format: String = BackupFormat.JSON.name,
    val status: String = "VERIFIED",
    val checksumSha256: String = "",
    val schemaVersion: Long = 2L,
    val recordCount: Long = 0L,
    val sizeBytes: Long = 0L,
    val summaryNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun typeEnum(): BackupType = BackupType.fromRaw(backupType)
    fun formatEnum(): BackupFormat = BackupFormat.fromRaw(format)

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "backupType" to BackupType.fromRaw(backupType).name,
        "format" to BackupFormat.fromRaw(format).name,
        "status" to status.trim().ifBlank { "VERIFIED" }.take(30),
        "checksumSha256" to checksumSha256.trim().take(128),
        "schemaVersion" to schemaVersion.coerceIn(1L, 100L),
        "recordCount" to recordCount.coerceAtLeast(0L),
        "sizeBytes" to sizeBytes.coerceAtLeast(0L),
        "summaryNote" to summaryNote.trim().take(300),
        "createdAt" to FieldValue.serverTimestamp()
    )
}

data class BackupVerificationResult(
    val isValid: Boolean,
    val checksumMatched: Boolean,
    val accountCompatible: Boolean,
    val computedSha256: String,
    val declaredSha256: String,
    val schemaVersion: Int,
    val errorMessage: String = "",
    val preview: BackupRestorePreview? = null
)

data class BackupRestorePreview(
    val notesCount: Int = 0,
    val meetingsCount: Int = 0,
    val activitiesCount: Int = 0,
    val transactionsCount: Int = 0,
    val decisionsCount: Int = 0,
    val documentsCount: Int = 0,
    val customRegistersCount: Int = 0,
    val reportDesignsCount: Int = 0,
    val adminWorkspacesCount: Int = 0,
    val adminReportsCount: Int = 0,
    val columnTemplatesCount: Int = 0,
    val registerTemplatesCount: Int = 0,
    val membersCount: Int = 0,
    val libraryBooksCount: Int = 0,
    val profileIncluded: Boolean = false
) {
    val totalRecords: Int
        get() = notesCount + meetingsCount + activitiesCount + transactionsCount +
            decisionsCount + documentsCount + customRegistersCount +
            reportDesignsCount + adminWorkspacesCount + adminReportsCount

    val extendedTotalRecords: Int
        get() = totalRecords + columnTemplatesCount + registerTemplatesCount + membersCount + libraryBooksCount
}

enum class CalendarScheduleState(val labelBn: String, val labelEn: String) {
    APPROVED("অনুমোদিত", "Approved"),
    SUBMITTED("দাখিলকৃত", "Submitted"),
    RETURNED("সংশোধন প্রয়োজন", "Correction Needed"),
    DRAFT("খসড়া", "Draft"),
    DUE_SOON("আসন্ন শেষ তারিখ", "Due Soon"),
    OVERDUE("সময় উত্তীর্ণ", "Overdue");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn
}

data class CalendarDeadlineItem(
    val id: String,
    val workspaceId: String,
    val workspaceName: String,
    val workspaceLevel: AdminReportLevel,
    val periodType: ReportingPeriodType,
    val periodLabel: String,
    val startDate: String,
    val endDate: String,
    val dueDate: String,
    val scheduleState: CalendarScheduleState,
    val linkedReport: AdminReport? = null
)

data class ComparisonMetricRow(
    val key: String,
    val labelBn: String,
    val labelEn: String,
    val periodAValue: Double,
    val periodBValue: Double,
    val isCurrencyPaisa: Boolean = false,
    val isPercent: Boolean = false
) {
    val difference: Double get() = periodBValue - periodAValue
    val percentageChange: Double?
        get() = ReportCalculations.calculatePercentageChange(periodBValue, periodAValue)

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn
}

data class ReportComparisonSummary(
    val periodType: ReportingPeriodType,
    val periodALabel: String,
    val periodBLabel: String,
    val periodAReportCount: Int,
    val periodBReportCount: Int,
    val metrics: List<ComparisonMetricRow>
)

object Phase5Calculations {

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun sanitizeAuditText(raw: String): String {
        return raw
            .replace(Regex("(?i)(password|passwd|secret|token|apiKey|api_key|bearer)\\s*[:=]\\s*\\S+"), "$1=[REDACTED]")
            .trim()
    }

    fun isValidWorkflowTransition(
        fromStatus: ReportWorkflowStatus,
        toStatus: ReportWorkflowStatus,
        actorRole: UserRole
    ): Boolean {
        if (actorRole == UserRole.VIEWER) return false
        return when (toStatus) {
            ReportWorkflowStatus.DRAFT ->
                fromStatus == ReportWorkflowStatus.DRAFT || fromStatus == ReportWorkflowStatus.RETURNED_FOR_CORRECTION
            ReportWorkflowStatus.SUBMITTED ->
                fromStatus == ReportWorkflowStatus.DRAFT || fromStatus == ReportWorkflowStatus.RETURNED_FOR_CORRECTION
            ReportWorkflowStatus.UNDER_REVIEW ->
                actorRole.isAdminOrSuper() &&
                    (fromStatus == ReportWorkflowStatus.SUBMITTED || fromStatus == ReportWorkflowStatus.UNDER_REVIEW)
            ReportWorkflowStatus.RETURNED_FOR_CORRECTION ->
                actorRole.isAdminOrSuper() &&
                    (fromStatus == ReportWorkflowStatus.SUBMITTED || fromStatus == ReportWorkflowStatus.UNDER_REVIEW)
            ReportWorkflowStatus.APPROVED ->
                actorRole.isAdminOrSuper() &&
                    (fromStatus == ReportWorkflowStatus.SUBMITTED || fromStatus == ReportWorkflowStatus.UNDER_REVIEW)
            ReportWorkflowStatus.ARCHIVED ->
                actorRole.isAdminOrSuper() && fromStatus == ReportWorkflowStatus.APPROVED
        }
    }

    fun buildCalendarDeadlines(
        workspaces: List<AdminWorkspace>,
        reports: List<AdminReport>,
        periodType: ReportingPeriodType,
        anchorIsoDate: String,
        todayIsoDate: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    ): List<CalendarDeadlineItem> {
        val activeWorkspaces = workspaces.filter { it.active && !it.archived }
        return activeWorkspaces.map { ws ->
            val bounds = ReportCalculations.calculatePeriodBounds(
                periodType = periodType,
                anchorIsoDate = anchorIsoDate,
                deadlineDayOfMonth = ws.deadlineDayOfMonth.toInt().coerceIn(1, 28)
            )
            val customDue = if (periodType == ReportingPeriodType.WEEKLY) {
                computeWeeklyDueDate(bounds.endDate, ws.weeklyDeadlineDay)
            } else {
                bounds.defaultDeadlineDate
            }

            val match = reports.firstOrNull { rpt ->
                rpt.workspaceId == ws.id &&
                    rpt.periodEnum() == periodType &&
                    rpt.periodLabel == bounds.periodLabel
            } ?: reports.firstOrNull { rpt ->
                rpt.workspaceName.equals(ws.name, ignoreCase = true) &&
                    rpt.periodEnum() == periodType &&
                    rpt.periodLabel == bounds.periodLabel
            }

            val state = when (match?.statusEnum()) {
                ReportWorkflowStatus.APPROVED, ReportWorkflowStatus.ARCHIVED -> CalendarScheduleState.APPROVED
                ReportWorkflowStatus.SUBMITTED, ReportWorkflowStatus.UNDER_REVIEW -> CalendarScheduleState.SUBMITTED
                ReportWorkflowStatus.RETURNED_FOR_CORRECTION -> CalendarScheduleState.RETURNED
                ReportWorkflowStatus.DRAFT -> CalendarScheduleState.DRAFT
                null -> if (todayIsoDate > customDue) CalendarScheduleState.OVERDUE else CalendarScheduleState.DUE_SOON
            }

            CalendarDeadlineItem(
                id = "${ws.id}_${periodType.name}_${bounds.periodLabel}",
                workspaceId = ws.id,
                workspaceName = ws.name,
                workspaceLevel = ws.levelEnum(),
                periodType = periodType,
                periodLabel = bounds.periodLabel,
                startDate = bounds.startDate,
                endDate = bounds.endDate,
                dueDate = match?.submissionDeadline?.ifBlank { customDue } ?: customDue,
                scheduleState = state,
                linkedReport = match
            )
        }
    }

    private fun computeWeeklyDueDate(endIsoDate: String, weeklyDeadlineDay: String): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance(Locale.US)
        val parsed = runCatching { sdf.parse(endIsoDate) }.getOrNull() ?: return endIsoDate
        cal.time = parsed
        val targetDow = when (weeklyDeadlineDay.uppercase(Locale.US)) {
            "SUNDAY" -> Calendar.SUNDAY
            "MONDAY" -> Calendar.MONDAY
            "TUESDAY" -> Calendar.TUESDAY
            "WEDNESDAY" -> Calendar.WEDNESDAY
            "THURSDAY" -> Calendar.THURSDAY
            "FRIDAY" -> Calendar.FRIDAY
            "SATURDAY" -> Calendar.SATURDAY
            else -> Calendar.SUNDAY
        }
        for (i in 0..6) {
            if (cal.get(Calendar.DAY_OF_WEEK) == targetDow && i > 0) break
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return sdf.format(cal.time)
    }

    fun compareReportPeriods(
        reports: List<AdminReport>,
        transactions: List<FinancialTransaction>,
        meetings: List<MeetingRecord>,
        activities: List<ActivityRecord>,
        documents: List<ArchiveDocument>,
        periodType: ReportingPeriodType,
        periodALabel: String,
        periodBLabel: String,
        workspaceFilterId: String? = null,
        customStartA: String = "",
        customEndA: String = "",
        customStartB: String = "",
        customEndB: String = ""
    ): ReportComparisonSummary {
        val scopedReports = reports.filter {
            (workspaceFilterId.isNullOrBlank() || workspaceFilterId == "ALL" || it.workspaceId == workspaceFilterId)
        }

        fun matchesPeriod(rpt: AdminReport, label: String, cStart: String, cEnd: String): Boolean {
            if (periodType == ReportingPeriodType.CUSTOM && cStart.isNotBlank() && cEnd.isNotBlank()) {
                return rpt.startDate >= cStart && rpt.endDate <= cEnd
            }
            return rpt.periodEnum() == periodType && rpt.periodLabel.equals(label.trim(), ignoreCase = true)
        }

        fun matchesIsoPrefixOrRange(dateStr: String, label: String, cStart: String, cEnd: String): Boolean {
            if (dateStr.isBlank()) return false
            if (periodType == ReportingPeriodType.CUSTOM && cStart.isNotBlank() && cEnd.isNotBlank()) {
                return dateStr in cStart..cEnd
            }
            return when (periodType) {
                ReportingPeriodType.MONTHLY -> dateStr.startsWith(label.trim())
                ReportingPeriodType.ANNUAL -> dateStr.startsWith(label.trim().take(4))
                else -> {
                    val b = ReportCalculations.calculatePeriodBounds(periodType, "$label-01".take(10))
                    dateStr in b.startDate..b.endDate
                }
            }
        }

        val rptsA = scopedReports.filter { matchesPeriod(it, periodALabel, customStartA, customEndA) }
        val rptsB = scopedReports.filter { matchesPeriod(it, periodBLabel, customStartB, customEndB) }

        val incA = rptsA.sumOf { it.totalIncomePaisa() } + transactions.filter {
            it.typeEnum() == TransactionType.INCOME && matchesIsoPrefixOrRange(it.txDate, periodALabel, customStartA, customEndA)
        }.sumOf { it.amountPaisa }

        val incB = rptsB.sumOf { it.totalIncomePaisa() } + transactions.filter {
            it.typeEnum() == TransactionType.INCOME && matchesIsoPrefixOrRange(it.txDate, periodBLabel, customStartB, customEndB)
        }.sumOf { it.amountPaisa }

        val expA = rptsA.sumOf { it.totalExpensePaisa() } + transactions.filter {
            it.typeEnum() == TransactionType.EXPENDITURE && matchesIsoPrefixOrRange(it.txDate, periodALabel, customStartA, customEndA)
        }.sumOf { it.amountPaisa }

        val expB = rptsB.sumOf { it.totalExpensePaisa() } + transactions.filter {
            it.typeEnum() == TransactionType.EXPENDITURE && matchesIsoPrefixOrRange(it.txDate, periodBLabel, customStartB, customEndB)
        }.sumOf { it.amountPaisa }

        val mtgA = rptsA.sumOf { it.meetingsCount } + meetings.count {
            (workspaceFilterId.isNullOrBlank() || workspaceFilterId == "ALL" || it.workspaceId == workspaceFilterId) &&
                matchesIsoPrefixOrRange(it.meetingDate, periodALabel, customStartA, customEndA)
        }
        val mtgB = rptsB.sumOf { it.meetingsCount } + meetings.count {
            (workspaceFilterId.isNullOrBlank() || workspaceFilterId == "ALL" || it.workspaceId == workspaceFilterId) &&
                matchesIsoPrefixOrRange(it.meetingDate, periodBLabel, customStartB, customEndB)
        }

        val actA = rptsA.sumOf { it.activitiesCompleted } + activities.filter {
            (workspaceFilterId.isNullOrBlank() || workspaceFilterId == "ALL" || it.workspaceId == workspaceFilterId) &&
                it.statusEnum() == RecordStatus.COMPLETED &&
                matchesIsoPrefixOrRange(it.activityDate, periodALabel, customStartA, customEndA)
        }.sumOf { it.activityCount }

        val actB = rptsB.sumOf { it.activitiesCompleted } + activities.filter {
            (workspaceFilterId.isNullOrBlank() || workspaceFilterId == "ALL" || it.workspaceId == workspaceFilterId) &&
                it.statusEnum() == RecordStatus.COMPLETED &&
                matchesIsoPrefixOrRange(it.activityDate, periodBLabel, customStartB, customEndB)
        }.sumOf { it.activityCount }

        val docsA = rptsA.sumOf { it.documentsArchivedCount + it.publicationsDistributed } + documents.count {
            (workspaceFilterId.isNullOrBlank() || workspaceFilterId == "ALL" || it.workspaceId == workspaceFilterId) &&
                matchesIsoPrefixOrRange(it.uploadDate, periodALabel, customStartA, customEndA)
        }
        val docsB = rptsB.sumOf { it.documentsArchivedCount + it.publicationsDistributed } + documents.count {
            (workspaceFilterId.isNullOrBlank() || workspaceFilterId == "ALL" || it.workspaceId == workspaceFilterId) &&
                matchesIsoPrefixOrRange(it.uploadDate, periodBLabel, customStartB, customEndB)
        }

        val compRateA = if (rptsA.isEmpty()) 0.0 else {
            (rptsA.count { it.statusEnum() in setOf(ReportWorkflowStatus.APPROVED, ReportWorkflowStatus.ARCHIVED, ReportWorkflowStatus.SUBMITTED) }.toDouble() / rptsA.size) * 100.0
        }
        val compRateB = if (rptsB.isEmpty()) 0.0 else {
            (rptsB.count { it.statusEnum() in setOf(ReportWorkflowStatus.APPROVED, ReportWorkflowStatus.ARCHIVED, ReportWorkflowStatus.SUBMITTED) }.toDouble() / rptsB.size) * 100.0
        }

        return ReportComparisonSummary(
            periodType = periodType,
            periodALabel = if (periodType == ReportingPeriodType.CUSTOM) "$customStartA..$customEndA" else periodALabel,
            periodBLabel = if (periodType == ReportingPeriodType.CUSTOM) "$customStartB..$customEndB" else periodBLabel,
            periodAReportCount = rptsA.size,
            periodBReportCount = rptsB.size,
            metrics = listOf(
                ComparisonMetricRow("income", "মোট আয় (BDT)", "Total Income (BDT)", incA.toDouble(), incB.toDouble(), isCurrencyPaisa = true),
                ComparisonMetricRow("expense", "মোট ব্যয় (BDT)", "Total Expenditure (BDT)", expA.toDouble(), expB.toDouble(), isCurrencyPaisa = true),
                ComparisonMetricRow("meetings", "সভা সংখ্যা", "Meetings Held", mtgA.toDouble(), mtgB.toDouble()),
                ComparisonMetricRow("activities", "সম্পন্ন কার্যক্রম", "Completed Activities", actA.toDouble(), actB.toDouble()),
                ComparisonMetricRow("documents", "নথি ও প্রকাশনা", "Documents & Publications", docsA.toDouble(), docsB.toDouble()),
                ComparisonMetricRow("completion", "প্রতিবেদন সম্পন্নতা (%)", "Report Completion (%)", compRateA, compRateB, isPercent = true)
            )
        )
    }
}
