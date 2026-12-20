package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.data.model.ActivityRecord
import com.example.data.model.AdminReport
import com.example.data.model.AdminWorkspace
import com.example.data.model.AnalyticsGranularity
import com.example.data.model.AppLanguage
import com.example.data.model.AppNotification
import com.example.data.model.ArchiveDocument
import com.example.data.model.AuditLogEntry
import com.example.data.model.BackupRecord
import com.example.data.model.FinancialTransaction
import com.example.data.model.MeetingRecord
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationDeduplicator
import com.example.data.model.Phase5Calculations
import com.example.data.model.Phase9AdminAnalyticsEngine
import com.example.data.model.ReportExpenseRow
import com.example.data.model.ReportIncomeRow
import com.example.data.model.ReportWorkflowStatus
import com.example.data.model.StorageQuotaMetrics
import com.example.data.model.SystemMaintenanceLog
import com.example.data.model.TransactionType
import com.example.data.model.UserProfileSettings
import com.example.data.model.UserRole
import com.example.export.RegisterExportManager
import com.example.ui.screens.AdminSystemDashboardScreen
import com.example.ui.theme.IcsRegisterTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase8To10AdminRbacAndQaTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `four-tier RBAC permissions and workflow transitions strictly enforce roles`() {
        assertTrue(UserRole.SUPER_ADMIN.isAdminOrSuper())
        assertTrue(UserRole.SUPER_ADMIN.canManageRoles())
        assertTrue(UserRole.SUPER_ADMIN.canManageSystemConfig())
        assertTrue(UserRole.SUPER_ADMIN.canRunAutomation())

        assertTrue(UserRole.ADMIN.isAdminOrSuper())
        assertFalse(UserRole.ADMIN.canManageSystemConfig())
        assertTrue(UserRole.ADMIN.canRunAutomation())

        assertFalse(UserRole.EDITOR.isAdminOrSuper())
        assertTrue(UserRole.EDITOR.canEdit())
        assertFalse(UserRole.EDITOR.canRunAutomation())

        assertFalse(UserRole.VIEWER.isAdminOrSuper())
        assertFalse(UserRole.VIEWER.canEdit())

        assertTrue(
            Phase5Calculations.isValidWorkflowTransition(
                ReportWorkflowStatus.UNDER_REVIEW,
                ReportWorkflowStatus.APPROVED,
                UserRole.SUPER_ADMIN
            )
        )
        assertFalse(
            Phase5Calculations.isValidWorkflowTransition(
                ReportWorkflowStatus.UNDER_REVIEW,
                ReportWorkflowStatus.APPROVED,
                UserRole.EDITOR
            )
        )
        assertFalse(
            Phase5Calculations.isValidWorkflowTransition(
                ReportWorkflowStatus.DRAFT,
                ReportWorkflowStatus.SUBMITTED,
                UserRole.VIEWER
            )
        )
    }

    @Test
    fun `notification deduplicator suppresses duplicate unread alerts cleanly`() {
        val key = NotificationDeduplicator.buildDedupKey(NotificationCategory.DEADLINE, "ws_1", "2026-12-07")
        val existing = listOf(
            AppNotification(
                id = "n1",
                title = "Deadline Alert: Central",
                body = "Due today [$key]",
                category = NotificationCategory.DEADLINE.name,
                read = false
            )
        )
        assertFalse(NotificationDeduplicator.shouldEmit(existing, key, "Deadline Alert: Central", NotificationCategory.DEADLINE))
        assertTrue(
            NotificationDeduplicator.shouldEmit(
                listOf(existing.first().copy(read = true)),
                key,
                "Deadline Alert: Central",
                NotificationCategory.DEADLINE
            )
        )
        assertTrue(NotificationDeduplicator.shouldEmit(existing, "other_key_1", "Different Alert", NotificationCategory.AUTOMATION))
    }

    @Test
    fun `aggregate analytics groups weekly monthly quarterly yearly and generates valid OOXML xlsx`() {
        val docs = listOf(
            ArchiveDocument(id = "d1", title = "Audit PDF", category = "PDF_REPORTS", fileType = "PDF", fileSizeBytes = 2_000_000L, compressedSizeBytes = 1_500_000L, uploadDate = "2026-04-10"),
            ArchiveDocument(id = "d2", title = "Scan IMG", category = "SCANNED_DOCUMENTS", fileType = "JPG", fileSizeBytes = 1_000_000L, compressedSizeBytes = 500_000L, uploadDate = "2026-05-15")
        )
        val reports = listOf(
            AdminReport(
                id = "r1",
                startDate = "2026-04-01",
                status = ReportWorkflowStatus.APPROVED.name,
                incomeEntries = listOf(ReportIncomeRow(category = "Fee", receivedPaisa = 100_000L)),
                expenseEntries = listOf(ReportExpenseRow(category = "Print", amountPaisa = 30_000L))
            )
        )
        val meetings = listOf(MeetingRecord(id = "m1", title = "Monthly Meet", meetingDate = "2026-04-20"))
        val activities = listOf(ActivityRecord(id = "a1", title = "Training", activityDate = "2026-05-02", activityCount = 4L))
        val txs = listOf(FinancialTransaction(id = "t1", txType = TransactionType.INCOME.name, txDate = "2026-05-12", amountPaisa = 50_000L))

        val quarterly = Phase9AdminAnalyticsEngine.buildAggregateAnalytics(
            granularity = AnalyticsGranularity.QUARTERLY,
            startDate = "2026-01-01",
            endDate = "2026-12-31",
            documents = docs,
            reports = reports,
            meetings = meetings,
            activities = activities,
            transactions = txs
        )
        assertEquals(1, quarterly.buckets.size)
        assertEquals("2026-Q2", quarterly.buckets.first().bucketLabel)
        assertEquals(2, quarterly.totalDocuments)
        assertEquals(4, quarterly.totalActivities)
        assertEquals(150_000L, quarterly.totalIncomePaisa)
        assertEquals(30_000L, quarterly.totalExpensePaisa)

        val (headers, rows) = Phase9AdminAnalyticsEngine.buildAnalyticsTable(quarterly, AppLanguage.ENGLISH)
        val xlsxBytes = RegisterExportManager.buildXlsxBytes("Aggregate_QUARTERLY", headers, rows)
        assertTrue(xlsxBytes.size > 500)

        val entries = mutableSetOf<String>()
        ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                entries += e.name
                e = zis.nextEntry
            }
        }
        assertTrue(entries.contains("[Content_Types].xml"))
        assertTrue(entries.contains("xl/worksheets/sheet1.xml"))
    }

    @Test
    fun `admin system dashboard blocks viewer and enables analytics automation and log retry for super admin`() {
        composeRule.setContent {
            IcsRegisterTheme {
                AdminSystemDashboardScreen(
                    language = AppLanguage.ENGLISH,
                    userRole = UserRole.VIEWER,
                    profile = UserProfileSettings(role = UserRole.VIEWER.name),
                    overview = Phase9AdminAnalyticsEngine.buildAdminSystemOverview(
                        activeRole = UserRole.VIEWER,
                        workspaces = emptyList(),
                        members = emptyList(),
                        documents = emptyList(),
                        reports = emptyList(),
                        meetings = emptyList(),
                        notes = emptyList(),
                        activities = emptyList(),
                        transactions = emptyList(),
                        customRegisters = emptyList(),
                        backupRecords = emptyList(),
                        systemLogs = emptyList(),
                        storageQuota = StorageQuotaMetrics(),
                        storageSoftLimitMb = 250L,
                        isOnline = true
                    ),
                    documents = emptyList(),
                    reports = emptyList(),
                    meetings = emptyList(),
                    activities = emptyList(),
                    transactions = emptyList(),
                    members = emptyList(),
                    auditLogs = emptyList(),
                    systemLogs = emptyList(),
                    onSaveAutomationPrefs = { _, _, _, _ -> },
                    onRunAutomatedBackupCheck = {},
                    onRunDeadlineReminders = {},
                    onRetrySystemLog = {},
                    onExportAnalyticsXlsx = { _, _, _ -> },
                    onOpenSettings = {}
                )
            }
        }
        composeRule.onNodeWithTag("admin_dashboard_restricted").assertIsDisplayed()
    }

    @Test
    fun `super admin console switches tabs exports xlsx runs automation and retries error logs`() {
        var exported = false
        var backupChecked = false
        var reminderSent = false
        var retriedId = ""

        val sampleLog = SystemMaintenanceLog(
            id = "log_err_1",
            module = "BACKUP_CHECK",
            severity = "ERROR",
            message = "Transient timeout",
            retryCount = 0L,
            resolved = false
        )
        val docs = listOf(ArchiveDocument(id = "d1", title = "Report", fileType = "PDF", fileSizeBytes = 1024L, uploadDate = "2026-06-01"))
        val overview = Phase9AdminAnalyticsEngine.buildAdminSystemOverview(
            activeRole = UserRole.SUPER_ADMIN,
            workspaces = listOf(AdminWorkspace(id = "ws1", name = "Central", active = true)),
            members = emptyList(),
            documents = docs,
            reports = emptyList(),
            meetings = emptyList(),
            notes = emptyList(),
            activities = emptyList(),
            transactions = emptyList(),
            customRegisters = emptyList(),
            backupRecords = listOf(BackupRecord(id = "b1", status = "VERIFIED", checksumSha256 = "f".repeat(64))),
            systemLogs = listOf(sampleLog),
            storageQuota = StorageQuotaMetrics(indexedBytes = 1024L),
            storageSoftLimitMb = 250L,
            isOnline = true
        )

        composeRule.setContent {
            IcsRegisterTheme {
                AdminSystemDashboardScreen(
                    language = AppLanguage.ENGLISH,
                    userRole = UserRole.SUPER_ADMIN,
                    profile = UserProfileSettings(role = UserRole.SUPER_ADMIN.name, storageSoftLimitMb = 250L),
                    overview = overview,
                    documents = docs,
                    reports = emptyList(),
                    meetings = emptyList(),
                    activities = emptyList(),
                    transactions = emptyList(),
                    members = emptyList(),
                    auditLogs = listOf(AuditLogEntry(id = "a1", action = "ROLE_CHANGE", module = "SETTINGS", summary = "Role updated")),
                    systemLogs = listOf(sampleLog),
                    onSaveAutomationPrefs = { _, _, _, _ -> },
                    onRunAutomatedBackupCheck = { backupChecked = true },
                    onRunDeadlineReminders = { reminderSent = true },
                    onRetrySystemLog = { retriedId = it.id },
                    onExportAnalyticsXlsx = { _, _, _ -> exported = true },
                    onOpenSettings = {}
                )
            }
        }

        composeRule.onNodeWithTag("admin_system_dashboard").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_tab_analytics").performScrollTo().performClick()
        composeRule.onNodeWithTag("admin_system_dashboard").performScrollToNode(hasTestTag("export_analytics_xlsx_btn"))
        composeRule.onNodeWithTag("export_analytics_xlsx_btn").performClick()
        assertTrue(exported)

        composeRule.onNodeWithTag("admin_system_dashboard").performScrollToNode(hasTestTag("admin_tab_automation"))
        composeRule.onNodeWithTag("admin_tab_automation").performScrollTo().performClick()
        composeRule.onNodeWithTag("admin_system_dashboard").performScrollToNode(hasTestTag("run_auto_backup_check_btn"))
        composeRule.onNodeWithTag("run_auto_backup_check_btn").performClick()
        composeRule.onNodeWithTag("run_auto_reminders_btn").performClick()
        composeRule.onNodeWithTag("admin_system_dashboard").performScrollToNode(hasTestTag("retry_log_log_err_1"))
        composeRule.onNodeWithTag("retry_log_log_err_1").performClick()

        assertTrue(backupChecked)
        assertTrue(reminderSent)
        assertEquals("log_err_1", retriedId)
    }
}
