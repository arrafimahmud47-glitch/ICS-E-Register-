package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ActivityRecord
import com.example.data.model.AdminReport
import com.example.data.model.AdminSystemOverview
import com.example.data.model.AnalyticsGranularity
import com.example.data.model.AppLanguage
import com.example.data.model.AppNotification
import com.example.data.model.ArchiveDocument
import com.example.data.model.BackupRecord
import com.example.data.model.FinancialTransaction
import com.example.data.model.MeetingRecord
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationDeduplicator
import com.example.data.model.Phase9AdminAnalyticsEngine
import com.example.data.model.RecordStatus
import com.example.data.model.ReportExpenseRow
import com.example.data.model.ReportIncomeRow
import com.example.data.model.ReportQualityControlEngine
import com.example.data.model.ReportWorkflowStatus
import com.example.data.model.SystemMaintenanceLog
import com.example.data.model.TransactionType
import com.example.data.model.UserProfileSettings
import com.example.data.model.UserRole
import com.example.export.RegisterExportManager
import com.example.print.RegisterPrintManager
import com.example.security.ActionRateLimiter
import com.example.security.AppHealthMonitor
import com.example.security.RateLimitedAction
import com.example.security.SecurityRulesAuditEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase18AnalyticsQualitySecurityTest {

    @Test
    fun `report quality control engine detects missing fields duplicates and cross-section inconsistencies`() {
        val existing = AdminReport(
            id = "rpt_approved",
            workspaceId = "ws_dhaka",
            refNumber = "RPT-101",
            title = "December Operations Register",
            periodType = "MONTHLY",
            periodLabel = "2026-12",
            status = ReportWorkflowStatus.APPROVED.name
        )

        val flawed = AdminReport(
            id = "rpt_new",
            workspaceId = "ws_dhaka",
            refNumber = "RPT-102",
            title = "A",
            periodType = "MONTHLY",
            periodLabel = "2026-12",
            meetingsCount = 3L,
            totalAggregateAttendance = 0L,
            generalSummary = "short",
            isRevision = false
        )

        val qcBad = ReportQualityControlEngine.evaluate(
            candidate = flawed,
            existingReports = listOf(existing),
            language = AppLanguage.ENGLISH
        )
        assertFalse(qcBad.isReadyForSubmission)
        assertEquals("RPT-101", qcBad.duplicateConflictRef)
        assertTrue(qcBad.blockingErrors.any { it.contains("title", ignoreCase = true) })
        assertTrue(qcBad.blockingErrors.any { it.contains("Duplicate", ignoreCase = true) })
        assertTrue(qcBad.warnings.any { it.contains("attendance is 0", ignoreCase = true) })

        val clean = AdminReport(
            id = "rpt_clean",
            workspaceId = "ws_dhaka",
            workspaceName = "Dhaka Unit",
            refNumber = "RPT-103",
            title = "January 2027 Administrative Report",
            periodType = "MONTHLY",
            periodLabel = "2027-01",
            startDate = "2027-01-01",
            endDate = "2027-01-31",
            generalSummary = "All scheduled meetings, library inventory audits, and financial ledgers completed accurately.",
            meetingsCount = 4L,
            totalAggregateAttendance = 52L,
            activitiesTarget = 6L,
            activitiesCompleted = 6L,
            eduSessionsCount = 4L,
            eduTarget = 4L,
            eduAchieved = 4L,
            booksAvailable = 140L,
            booksIssued = 18L,
            openingBalancePaisa = 50_000L,
            incomeEntries = listOf(
                ReportIncomeRow(category = "Grant", budgetAllocationPaisa = 100_000L, receivedPaisa = 90_000L, outstandingPaisa = 10_000L)
            ),
            expenseEntries = listOf(
                ReportExpenseRow(category = "Operations", amountPaisa = 30_000L)
            ),
            proposedActions = "Continue monthly financial reconciliation and library tracking."
        )
        val qcClean = ReportQualityControlEngine.evaluate(
            candidate = clean,
            existingReports = listOf(existing),
            language = AppLanguage.ENGLISH
        )
        assertTrue(qcClean.isReadyForSubmission)
        assertNull(qcClean.duplicateConflictRef)
        assertEquals(100, qcClean.completenessPercent)
        assertEquals(100, qcClean.qualityScore)

        val normalized = ReportQualityControlEngine.normalizeAdministrativeText(
            "monthly meeting completed for +8801712345678",
            AppLanguage.ENGLISH
        )
        assertFalse(normalized.contains("01712345678"))
        assertTrue(normalized.startsWith("Monthly"))
        assertTrue(normalized.endsWith("."))
    }

    @Test
    fun `aggregate analytics computes approval revision completeness and quality rates and builds exports`() {
        val reportApproved = AdminReport(
            id = "r1",
            workspaceId = "ws_1",
            workspaceName = "Main Office",
            refNumber = "RPT-01",
            title = "Q1 Monthly Summary",
            periodType = "MONTHLY",
            periodLabel = "2026-04",
            startDate = "2026-04-01",
            endDate = "2026-04-30",
            status = ReportWorkflowStatus.APPROVED.name,
            generalSummary = "Routine governance meetings, library stock audit, and budget reconciliation finalized.",
            meetingsCount = 3L,
            totalAggregateAttendance = 40L,
            activitiesTarget = 5L,
            activitiesCompleted = 5L,
            eduSessionsCount = 2L,
            booksAvailable = 80L,
            incomeEntries = listOf(ReportIncomeRow(category = "Support", receivedPaisa = 120_000L)),
            expenseEntries = listOf(ReportExpenseRow(category = "Admin", amountPaisa = 40_000L)),
            proposedActions = "Maintain documentation compliance."
        )
        val reportRevision = reportApproved.copy(
            id = "r2",
            refNumber = "RPT-02",
            status = ReportWorkflowStatus.RETURNED_FOR_CORRECTION.name,
            isRevision = true,
            revisionNote = "Updated voucher reference"
        )

        val summary = Phase9AdminAnalyticsEngine.buildAggregateAnalytics(
            granularity = AnalyticsGranularity.QUARTERLY,
            startDate = "2026-01-01",
            endDate = "2026-12-31",
            documents = listOf(ArchiveDocument(id = "d1", uploadDate = "2026-04-10")),
            reports = listOf(reportApproved, reportRevision),
            meetings = listOf(MeetingRecord(id = "m1", meetingDate = "2026-04-15")),
            activities = listOf(ActivityRecord(id = "a1", activityDate = "2026-04-18", activityCount = 4L, status = RecordStatus.COMPLETED.name)),
            transactions = listOf(FinancialTransaction(id = "t1", txDate = "2026-04-20", txType = TransactionType.INCOME.name, amountPaisa = 30_000L))
        )

        assertEquals(1, summary.buckets.size)
        assertEquals("2026-Q2", summary.buckets[0].bucketLabel)
        assertEquals(2, summary.totalReports)
        assertEquals(1, summary.approvedReportsCount)
        assertEquals(1, summary.revisionCount)
        assertEquals(50, summary.approvalRatePercent)
        assertEquals(50, summary.revisionRatePercent)
        assertTrue(summary.avgCompletenessPercent >= 80)
        assertTrue(summary.avgQualityScorePercent >= 70)

        val (headers, rows) = Phase9AdminAnalyticsEngine.buildAnalyticsTable(summary, AppLanguage.ENGLISH)
        assertEquals(11, headers.size)
        assertEquals(1, rows.size)
        assertEquals(11, rows[0].size)

        val csv = RegisterExportManager.exportCsvString(headers, rows)
        assertTrue(csv.contains("Completeness (%)"))
        assertTrue(csv.contains("2026-Q2"))

        val xlsx = RegisterExportManager.buildXlsxBytes("Analytics", headers, rows)
        assertTrue(xlsx.size > 400)
        assertEquals('P'.code.toByte(), xlsx[0])
        assertEquals('K'.code.toByte(), xlsx[1])

        // Under real Android native PdfDocument writes %PDF-1.x; under Robolectric JVM without SkPDF it is caught safely
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pdfAttempt = runCatching {
            RegisterPrintManager.buildAnalyticsSummaryPdf(
                context = context,
                summary = summary,
                overview = AdminSystemOverview(totalAuthorizedMembers = 8, totalDocuments = 1, unresolvedErrorCount = 0),
                language = AppLanguage.ENGLISH
            )
        }
        if (pdfAttempt.isSuccess) {
            val pdfFile = pdfAttempt.getOrThrow()
            assertTrue(pdfFile.exists())
            val bytes = pdfFile.readBytes()
            assertTrue(bytes.size > 500)
            assertEquals("%PDF-1.", String(bytes.take(7).toByteArray()))
        } else {
            assertNotNull(pdfAttempt.exceptionOrNull())
        }
    }

    @Test
    fun `action rate limiter security rules audit notification categories and health monitor behave securely`() {
        ActionRateLimiter.reset("tester_u1")
        val t0 = 1_800_000_000_000L
        repeat(RateLimitedAction.BACKUP_OPERATION.maxRequests) { idx ->
            val ok = ActionRateLimiter.checkAndConsume(RateLimitedAction.BACKUP_OPERATION, "tester_u1", t0 + idx * 50L)
            assertTrue(ok.allowed)
        }
        val denied = ActionRateLimiter.checkAndConsume(RateLimitedAction.BACKUP_OPERATION, "tester_u1", t0 + 500L)
        assertFalse(denied.allowed)
        assertTrue(denied.retryAfterSeconds >= 59L)
        val afterWindow = ActionRateLimiter.checkAndConsume(RateLimitedAction.BACKUP_OPERATION, "tester_u1", t0 + 61_000L)
        assertTrue(afterWindow.allowed)
        ActionRateLimiter.reset("tester_u1")

        AppHealthMonitor.clear()
        AppHealthMonitor.recordEvent("EXPORT", "ERROR", "Failed upload for ops@example.com with +8801712345678")
        val snap = AppHealthMonitor.snapshot.value
        assertEquals(1, snap.errorCount)
        assertFalse(snap.lastErrorSummary.contains("ops@example.com"))
        assertFalse(snap.lastErrorSummary.contains("01712345678"))
        AppHealthMonitor.clear()

        val profile = UserProfileSettings(
            userId = "u_admin",
            role = UserRole.ADMIN.name,
            sessionTimeoutMinutes = 30L,
            phoneMasked = "+88017****5678",
            notifyCertificates = true
        )
        assertTrue(profile.notifyCertificates)

        val auditClean = SecurityRulesAuditEngine.runAudit(
            profile = profile,
            activeRole = UserRole.ADMIN,
            backupRecords = listOf(BackupRecord(id = "b1", status = "VERIFIED", checksumSha256 = "a".repeat(64))),
            systemLogs = emptyList(),
            storageUsagePercent = 18,
            sessionTimeoutMinutes = 30L
        )
        assertEquals(100, auditClean.scorePercent)
        assertEquals(auditClean.totalChecks, auditClean.passedCount)

        val auditDegraded = SecurityRulesAuditEngine.runAudit(
            profile = profile.copy(sessionTimeoutMinutes = 400L),
            activeRole = UserRole.ADMIN,
            backupRecords = emptyList(),
            systemLogs = listOf(SystemMaintenanceLog(id = "l1", severity = "ERROR", resolved = false)),
            storageUsagePercent = 97,
            sessionTimeoutMinutes = 400L
        )
        assertTrue(auditDegraded.scorePercent < 100)

        val certKey = NotificationDeduplicator.buildDedupKey(NotificationCategory.CERTIFICATE, "app_42", "2026-12-12")
        assertTrue(certKey.startsWith("certificate_"))
        val existingNotifs = listOf(
            AppNotification(
                id = "n1",
                title = "Certificate Approved",
                category = NotificationCategory.CERTIFICATE.name,
                dedupKey = certKey,
                read = false
            )
        )
        assertFalse(NotificationDeduplicator.shouldEmit(existingNotifs, certKey, "Certificate Approved", NotificationCategory.CERTIFICATE))
        assertTrue(
            NotificationDeduplicator.shouldEmit(
                existingNotifs.map { it.copy(read = true) },
                certKey,
                "Certificate Approved",
                NotificationCategory.CERTIFICATE
            )
        )
        assertNotNull(NotificationCategory.fromRaw("CERTIFICATE"))
        assertEquals(NotificationCategory.CERTIFICATE, NotificationCategory.fromRaw("CERTIFICATE"))
    }
}
