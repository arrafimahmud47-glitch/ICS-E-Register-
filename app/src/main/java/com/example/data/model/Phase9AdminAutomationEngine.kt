package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Keep
@IgnoreExtraProperties
data class SystemMaintenanceLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val module: String = "SYSTEM",
    val severity: String = "INFO",
    val message: String = "",
    val retryCount: Long = 0L,
    val resolved: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class StorageBreakdownItem(
    val key: String,
    val label: String,
    val itemCount: Int,
    val totalBytes: Long,
    val compressedBytes: Long
)

data class AdminSystemOverview(
    val activeRole: UserRole = UserRole.ADMIN,
    val totalWorkspaces: Int = 0,
    val activeWorkspaces: Int = 0,
    val totalAuthorizedMembers: Int = 0,
    val totalDocuments: Int = 0,
    val totalReports: Int = 0,
    val approvedReports: Int = 0,
    val pendingReports: Int = 0,
    val totalMeetings: Int = 0,
    val totalNotes: Int = 0,
    val totalActivities: Int = 0,
    val totalTransactions: Int = 0,
    val customRegistersCount: Int = 0,
    val totalIndexedBytes: Long = 0L,
    val localCacheBytes: Long = 0L,
    val savedByCompressionBytes: Long = 0L,
    val storageSoftLimitMb: Long = 250L,
    val usagePercentOfSoftLimit: Int = 0,
    val storageByFileType: List<StorageBreakdownItem> = emptyList(),
    val storageByCategory: List<StorageBreakdownItem> = emptyList(),
    val healthOnline: Boolean = true,
    val healthBackupVerified: Boolean = false,
    val healthRulesAligned: Boolean = true,
    val healthStorageHealthy: Boolean = true,
    val unresolvedErrorCount: Int = 0,
    val totalIncomePaisa: Long = 0L,
    val totalExpensePaisa: Long = 0L
)

enum class AnalyticsGranularity(val labelBn: String, val labelEn: String) {
    WEEKLY("সাপ্তাহিক", "Weekly"),
    MONTHLY("মাসিক", "Monthly"),
    QUARTERLY("ত্রৈমাসিক", "Quarterly"),
    YEARLY("বাৎসরিক", "Yearly");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn
}

data class AggregateAnalyticsBucket(
    val bucketLabel: String,
    val documentsCount: Int,
    val reportsCount: Int,
    val meetingsCount: Int,
    val activitiesCount: Int,
    val incomePaisa: Long,
    val expensePaisa: Long,
    val approvedReportsCount: Int = 0,
    val submittedOrReviewReportsCount: Int = 0,
    val returnedReportsCount: Int = 0,
    val draftReportsCount: Int = 0,
    val revisionCount: Int = 0,
    val avgCompletenessPercent: Int = 0,
    val avgQualityScorePercent: Int = 0
)

data class AggregateAnalyticsSummary(
    val granularity: AnalyticsGranularity,
    val startDate: String,
    val endDate: String,
    val buckets: List<AggregateAnalyticsBucket>,
    val totalDocuments: Int,
    val totalReports: Int,
    val totalMeetings: Int,
    val totalActivities: Int,
    val totalIncomePaisa: Long,
    val totalExpensePaisa: Long,
    val approvedReportsCount: Int = 0,
    val pendingReportsCount: Int = 0,
    val returnedReportsCount: Int = 0,
    val draftReportsCount: Int = 0,
    val revisionCount: Int = 0,
    val approvalRatePercent: Int = 0,
    val revisionRatePercent: Int = 0,
    val avgCompletenessPercent: Int = 0,
    val avgQualityScorePercent: Int = 0
)

object NotificationDeduplicator {
    fun buildDedupKey(category: NotificationCategory, targetRef: String, dateBucket: String): String {
        val cleanTarget = targetRef.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9_\\-]"), "_")
        val cleanDate = dateBucket.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return "${category.name.lowercase(Locale.US)}_${cleanTarget}_${cleanDate}".take(120)
    }

    fun shouldEmit(
        existingNotifications: List<AppNotification>,
        dedupKey: String,
        title: String,
        category: NotificationCategory
    ): Boolean {
        val cleanKey = dedupKey.trim()
        val cleanTitle = title.trim()
        return existingNotifications.none { existing ->
            !existing.read && (
                (cleanKey.isNotEmpty() &&
                    (existing.dedupKey.equals(cleanKey, ignoreCase = true) ||
                        existing.body.contains(cleanKey))) ||
                    (existing.category.equals(category.name, ignoreCase = true) &&
                        existing.title.equals(cleanTitle, ignoreCase = true))
                )
        }
    }
}

object Phase9AdminAnalyticsEngine {

    fun buildAdminSystemOverview(
        activeRole: UserRole,
        workspaces: List<AdminWorkspace>,
        members: List<WorkspaceMember>,
        documents: List<ArchiveDocument>,
        reports: List<AdminReport>,
        meetings: List<MeetingRecord>,
        notes: List<NoteRecord>,
        activities: List<ActivityRecord>,
        transactions: List<FinancialTransaction>,
        customRegisters: List<CustomRegisterSchema>,
        backupRecords: List<BackupRecord>,
        systemLogs: List<SystemMaintenanceLog>,
        storageQuota: StorageQuotaMetrics,
        storageSoftLimitMb: Long,
        isOnline: Boolean
    ): AdminSystemOverview {
        val safeSoftMb = storageSoftLimitMb.coerceIn(50L, 1024L)
        val totalBytes = storageQuota.indexedBytes + storageQuota.localCacheBytes
        val softBytes = safeSoftMb * 1024L * 1024L
        val usagePct = ((totalBytes.toDouble() / softBytes.coerceAtLeast(1L).toDouble()) * 100.0)
            .toInt()
            .coerceIn(0, 999)

        val byType = documents.groupBy { it.fileType.uppercase(Locale.US).ifBlank { "PDF" } }
            .entries
            .map { (type, list) ->
                val raw = list.sumOf { it.fileSizeBytes.coerceAtLeast(0L) }
                val comp = list.sumOf {
                    if (it.compressedSizeBytes > 0L) it.compressedSizeBytes else it.fileSizeBytes
                }
                StorageBreakdownItem(type, type, list.size, raw, comp)
            }
            .sortedByDescending { it.compressedBytes }

        val byCategory = documents.groupBy { it.category.ifBlank { "General" } }
            .entries
            .map { (cat, list) ->
                val raw = list.sumOf { it.fileSizeBytes.coerceAtLeast(0L) }
                val comp = list.sumOf {
                    if (it.compressedSizeBytes > 0L) it.compressedSizeBytes else it.fileSizeBytes
                }
                StorageBreakdownItem(cat, cat, list.size, raw, comp)
            }
            .sortedByDescending { it.compressedBytes }

        val latestBackupValid = backupRecords.any {
            it.status.equals("VERIFIED", ignoreCase = true) && it.checksumSha256.length == 64
        }
        val unresolvedErrors = systemLogs.count { it.severity.equals("ERROR", ignoreCase = true) && !it.resolved }

        return AdminSystemOverview(
            activeRole = activeRole,
            totalWorkspaces = workspaces.size,
            activeWorkspaces = workspaces.count { it.active && !it.archived },
            totalAuthorizedMembers = members.count { it.active },
            totalDocuments = documents.size,
            totalReports = reports.size,
            approvedReports = reports.count { it.statusEnum() == ReportWorkflowStatus.APPROVED },
            pendingReports = reports.count {
                it.statusEnum() in setOf(
                    ReportWorkflowStatus.SUBMITTED,
                    ReportWorkflowStatus.UNDER_REVIEW,
                    ReportWorkflowStatus.RETURNED_FOR_CORRECTION
                )
            },
            totalMeetings = meetings.size,
            totalNotes = notes.size,
            totalActivities = activities.size,
            totalTransactions = transactions.size,
            customRegistersCount = customRegisters.size,
            totalIndexedBytes = storageQuota.indexedBytes,
            localCacheBytes = storageQuota.localCacheBytes,
            savedByCompressionBytes = storageQuota.savedByCompressionBytes,
            storageSoftLimitMb = safeSoftMb,
            usagePercentOfSoftLimit = usagePct,
            storageByFileType = byType,
            storageByCategory = byCategory,
            healthOnline = isOnline,
            healthBackupVerified = latestBackupValid,
            healthRulesAligned = true,
            healthStorageHealthy = usagePct < 90,
            unresolvedErrorCount = unresolvedErrors,
            totalIncomePaisa = transactions.filter { it.typeEnum() == TransactionType.INCOME }.sumOf { it.amountPaisa },
            totalExpensePaisa = transactions.filter { it.typeEnum() == TransactionType.EXPENDITURE }.sumOf { it.amountPaisa }
        )
    }

    fun bucketKeyForIsoDate(isoDate: String, granularity: AnalyticsGranularity): String {
        val clean = isoDate.trim()
        if (clean.length < 7) return "Unknown"
        return when (granularity) {
            AnalyticsGranularity.YEARLY -> clean.take(4)
            AnalyticsGranularity.MONTHLY -> clean.take(7)
            AnalyticsGranularity.QUARTERLY -> {
                val year = clean.take(4)
                val month = clean.substring(5, 7).toIntOrNull() ?: 1
                val q = ((month - 1) / 3) + 1
                "$year-Q$q"
            }
            AnalyticsGranularity.WEEKLY -> {
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val date = runCatching { sdf.parse(clean.take(10)) }.getOrNull() ?: return clean.take(7)
                val cal = Calendar.getInstance(Locale.US).apply {
                    minimalDaysInFirstWeek = 4
                    firstDayOfWeek = Calendar.MONDAY
                    time = date
                }
                val weekYear = cal.get(Calendar.YEAR)
                val weekNo = cal.get(Calendar.WEEK_OF_YEAR)
                String.format(Locale.US, "%04d-W%02d", weekYear, weekNo)
            }
        }
    }

    fun buildAggregateAnalytics(
        granularity: AnalyticsGranularity,
        startDate: String,
        endDate: String,
        documents: List<ArchiveDocument>,
        reports: List<AdminReport>,
        meetings: List<MeetingRecord>,
        activities: List<ActivityRecord>,
        transactions: List<FinancialTransaction>
    ): AggregateAnalyticsSummary {
        val safeStart = startDate.trim().ifBlank { "2000-01-01" }
        val safeEnd = endDate.trim().ifBlank { "2099-12-31" }

        fun inRange(iso: String): Boolean {
            val d = iso.trim()
            return d.isNotEmpty() && d >= safeStart && d <= safeEnd
        }

        val docMap = mutableMapOf<String, Int>()
        val rptMap = mutableMapOf<String, Int>()
        val approvedRptMap = mutableMapOf<String, Int>()
        val pendingRptMap = mutableMapOf<String, Int>()
        val returnedRptMap = mutableMapOf<String, Int>()
        val draftRptMap = mutableMapOf<String, Int>()
        val revisionRptMap = mutableMapOf<String, Int>()
        val completenessSumMap = mutableMapOf<String, Int>()
        val qualitySumMap = mutableMapOf<String, Int>()
        val mtgMap = mutableMapOf<String, Int>()
        val actMap = mutableMapOf<String, Int>()
        val incMap = mutableMapOf<String, Long>()
        val expMap = mutableMapOf<String, Long>()
        val keys = linkedSetOf<String>()

        documents.filter { inRange(it.uploadDate) }.forEach { doc ->
            val k = bucketKeyForIsoDate(doc.uploadDate, granularity)
            keys += k
            docMap[k] = (docMap[k] ?: 0) + 1
        }
        val scopedReports = reports.filter {
            val d = it.startDate.ifBlank { it.submittedDateLabel }
            inRange(d)
        }
        scopedReports.forEach { rpt ->
            val d = rpt.startDate.ifBlank { rpt.submittedDateLabel }
            val k = bucketKeyForIsoDate(d, granularity)
            keys += k
            rptMap[k] = (rptMap[k] ?: 0) + 1
            when (rpt.statusEnum()) {
                ReportWorkflowStatus.APPROVED, ReportWorkflowStatus.ARCHIVED ->
                    approvedRptMap[k] = (approvedRptMap[k] ?: 0) + 1
                ReportWorkflowStatus.SUBMITTED, ReportWorkflowStatus.UNDER_REVIEW ->
                    pendingRptMap[k] = (pendingRptMap[k] ?: 0) + 1
                ReportWorkflowStatus.RETURNED_FOR_CORRECTION ->
                    returnedRptMap[k] = (returnedRptMap[k] ?: 0) + 1
                ReportWorkflowStatus.DRAFT ->
                    draftRptMap[k] = (draftRptMap[k] ?: 0) + 1
            }
            if (rpt.isRevision || rpt.revisionHistory.any { it.contains("RETURN", true) || it.contains("REVISION", true) }) {
                revisionRptMap[k] = (revisionRptMap[k] ?: 0) + 1
            }
            val qc = ReportQualityControlEngine.evaluate(rpt, reports, AppLanguage.ENGLISH)
            completenessSumMap[k] = (completenessSumMap[k] ?: 0) + qc.completenessPercent
            qualitySumMap[k] = (qualitySumMap[k] ?: 0) + qc.qualityScore
            incMap[k] = (incMap[k] ?: 0L) + rpt.totalIncomePaisa()
            expMap[k] = (expMap[k] ?: 0L) + rpt.totalExpensePaisa()
        }
        meetings.filter { inRange(it.meetingDate) }.forEach { mtg ->
            val k = bucketKeyForIsoDate(mtg.meetingDate, granularity)
            keys += k
            mtgMap[k] = (mtgMap[k] ?: 0) + 1
        }
        activities.filter { inRange(it.activityDate) }.forEach { act ->
            val k = bucketKeyForIsoDate(act.activityDate, granularity)
            keys += k
            actMap[k] = (actMap[k] ?: 0) + act.activityCount.toInt().coerceAtLeast(1)
        }
        transactions.filter { inRange(it.txDate) }.forEach { tx ->
            val k = bucketKeyForIsoDate(tx.txDate, granularity)
            keys += k
            if (tx.typeEnum() == TransactionType.INCOME) {
                incMap[k] = (incMap[k] ?: 0L) + tx.amountPaisa
            } else {
                expMap[k] = (expMap[k] ?: 0L) + tx.amountPaisa
            }
        }

        val buckets = keys.sorted().map { k ->
            val rCount = rptMap[k] ?: 0
            AggregateAnalyticsBucket(
                bucketLabel = k,
                documentsCount = docMap[k] ?: 0,
                reportsCount = rCount,
                meetingsCount = mtgMap[k] ?: 0,
                activitiesCount = actMap[k] ?: 0,
                incomePaisa = incMap[k] ?: 0L,
                expensePaisa = expMap[k] ?: 0L,
                approvedReportsCount = approvedRptMap[k] ?: 0,
                submittedOrReviewReportsCount = pendingRptMap[k] ?: 0,
                returnedReportsCount = returnedRptMap[k] ?: 0,
                draftReportsCount = draftRptMap[k] ?: 0,
                revisionCount = revisionRptMap[k] ?: 0,
                avgCompletenessPercent = if (rCount > 0) ((completenessSumMap[k] ?: 0) / rCount).coerceIn(0, 100) else 0,
                avgQualityScorePercent = if (rCount > 0) ((qualitySumMap[k] ?: 0) / rCount).coerceIn(0, 100) else 0
            )
        }

        val totalRpt = buckets.sumOf { it.reportsCount }
        val totalApp = buckets.sumOf { it.approvedReportsCount }
        val totalRev = buckets.sumOf { it.revisionCount }
        val approvalRate = if (totalRpt > 0) ((totalApp * 100.0) / totalRpt).toInt().coerceIn(0, 100) else 0
        val revisionRate = if (totalRpt > 0) ((totalRev * 100.0) / totalRpt).toInt().coerceIn(0, 100) else 0
        val avgComp = if (totalRpt > 0) ((completenessSumMap.values.sum().toDouble()) / totalRpt).toInt().coerceIn(0, 100) else 0
        val avgQual = if (totalRpt > 0) ((qualitySumMap.values.sum().toDouble()) / totalRpt).toInt().coerceIn(0, 100) else 0

        return AggregateAnalyticsSummary(
            granularity = granularity,
            startDate = safeStart,
            endDate = safeEnd,
            buckets = buckets,
            totalDocuments = buckets.sumOf { it.documentsCount },
            totalReports = totalRpt,
            totalMeetings = buckets.sumOf { it.meetingsCount },
            totalActivities = buckets.sumOf { it.activitiesCount },
            totalIncomePaisa = buckets.sumOf { it.incomePaisa },
            totalExpensePaisa = buckets.sumOf { it.expensePaisa },
            approvedReportsCount = totalApp,
            pendingReportsCount = buckets.sumOf { it.submittedOrReviewReportsCount },
            returnedReportsCount = buckets.sumOf { it.returnedReportsCount },
            draftReportsCount = buckets.sumOf { it.draftReportsCount },
            revisionCount = totalRev,
            approvalRatePercent = approvalRate,
            revisionRatePercent = revisionRate,
            avgCompletenessPercent = avgComp,
            avgQualityScorePercent = avgQual
        )
    }

    fun buildAnalyticsTable(
        summary: AggregateAnalyticsSummary,
        language: AppLanguage
    ): Pair<List<String>, List<List<String>>> {
        val bn = language == AppLanguage.BENGALI
        val headers = if (bn) {
            listOf(
                "সময়কাল", "নথি", "প্রতিবেদন", "অনুমোদিত", "সংশোধন",
                "পূর্ণতা (%)", "মান স্কোর (%)", "সভা", "কার্যক্রম", "মোট আয় (BDT)", "মোট ব্যয় (BDT)"
            )
        } else {
            listOf(
                "Period", "Documents", "Reports", "Approved", "Revisions",
                "Completeness (%)", "Quality Score (%)", "Meetings", "Activities", "Income (BDT)", "Expenditure (BDT)"
            )
        }
        val rows = summary.buckets.map { b ->
            listOf(
                b.bucketLabel,
                b.documentsCount.toString(),
                b.reportsCount.toString(),
                b.approvedReportsCount.toString(),
                b.revisionCount.toString(),
                b.avgCompletenessPercent.toString(),
                b.avgQualityScorePercent.toString(),
                b.meetingsCount.toString(),
                b.activitiesCount.toString(),
                String.format(Locale.US, "%.2f", b.incomePaisa / 100.0),
                String.format(Locale.US, "%.2f", b.expensePaisa / 100.0)
            )
        }
        return headers to rows
    }
}
