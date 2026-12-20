package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.model.AdminSystemOverview
import com.example.data.model.AppLanguage
import com.example.data.model.AppVersionManager
import com.example.data.model.BackupRecord
import com.example.data.model.QaItemStatus
import com.example.data.model.ReleaseReadinessEngine
import com.example.data.model.UserProfileSettings
import com.example.data.model.UserRole
import com.example.security.AppHealthMonitor
import com.example.security.SecurityRulesAuditEngine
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase19And20ReleaseQaTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `release readiness engine computes accurate QA metrics and escalates critical bugs`() {
        AppHealthMonitor.clear()
        val overviewClean = AdminSystemOverview(
            activeWorkspaces = 1,
            totalWorkspaces = 1,
            totalDocuments = 5,
            totalReports = 4,
            approvedReports = 3,
            healthOnline = true,
            healthBackupVerified = true,
            healthStorageHealthy = true,
            unresolvedErrorCount = 0
        )
        val profile = UserProfileSettings(
            userId = "uid_qa",
            role = UserRole.ADMIN.name,
            sessionTimeoutMinutes = 30L,
            phoneMasked = "+88017****1234"
        )
        val verifiedBackup = listOf(
            BackupRecord(id = "bk1", status = "VERIFIED", checksumSha256 = "f".repeat(64))
        )
        val audit = SecurityRulesAuditEngine.runAudit(
            profile = profile,
            activeRole = UserRole.ADMIN,
            backupRecords = verifiedBackup,
            systemLogs = emptyList(),
            storageUsagePercent = 12,
            sessionTimeoutMinutes = 30L
        )

        val cleanSummary = ReleaseReadinessEngine.evaluate(
            overview = overviewClean,
            securityAudit = audit,
            healthSnapshot = AppHealthMonitor.snapshot.value,
            backupRecords = verifiedBackup,
            reportsCount = 4,
            certificatesCount = 2,
            isOnline = true,
            debugApkVerified = true,
            language = AppLanguage.ENGLISH
        )

        assertEquals("1.5.0", cleanSummary.projectVersion)
        assertEquals(5, cleanSummary.buildNumber)
        assertEquals(AppVersionManager.releaseDate, cleanSummary.releaseDate)
        assertEquals(14, cleanSummary.totalFeatures)
        assertEquals(13, cleanSummary.implementedFeatures)
        assertEquals(1, cleanSummary.notApplicableCount)
        assertEquals(1, cleanSummary.pendingTests)
        assertEquals(0, cleanSummary.failedTests)
        assertEquals(0, cleanSummary.criticalBugsCount)
        assertTrue(cleanSummary.isReadyForDeployment)
        assertEquals(
            QaItemStatus.NOT_APPLICABLE,
            cleanSummary.checklist.first { it.id == "qa_sms_otp_paid" }.status
        )
        assertEquals(
            QaItemStatus.PENDING,
            cleanSummary.checklist.first { it.id == "qa_live_hosting_play_signing" }.status
        )
        assertTrue(cleanSummary.offlineCapableFeaturesEn.isNotEmpty())
        assertTrue(cleanSummary.onlineRequiredFeaturesEn.isNotEmpty())
        assertTrue(cleanSummary.pendingTasksEn.any { it.contains("firebase deploy") })

        // Inject runtime errors and verify automatic failure escalation
        AppHealthMonitor.recordEvent("SYNC", "ERROR", "Simulated network timeout")
        val degradedSummary = ReleaseReadinessEngine.evaluate(
            overview = overviewClean.copy(unresolvedErrorCount = 2),
            securityAudit = audit,
            healthSnapshot = AppHealthMonitor.snapshot.value,
            backupRecords = verifiedBackup,
            reportsCount = 4,
            certificatesCount = 2,
            isOnline = false,
            debugApkVerified = true,
            language = AppLanguage.ENGLISH
        )
        assertEquals(3, degradedSummary.criticalBugsCount)
        assertEquals(1, degradedSummary.failedTests)
        assertFalse(degradedSummary.isReadyForDeployment)
        assertEquals(
            QaItemStatus.FAILED,
            degradedSummary.checklist.first { it.id == "qa_error_monitoring" }.status
        )
        AppHealthMonitor.clear()
    }

    @Test
    fun `admin dashboard renders QA & Release tab with status filters and pending release items`() {
        AppHealthMonitor.clear()
        val overview = AdminSystemOverview(
            activeWorkspaces = 1,
            totalWorkspaces = 1,
            totalDocuments = 3,
            totalReports = 2,
            approvedReports = 2,
            healthOnline = true,
            healthBackupVerified = true,
            healthStorageHealthy = true,
            unresolvedErrorCount = 0
        )

        composeRule.setContent {
            IcsRegisterTheme {
                AdminSystemDashboardScreen(
                    language = AppLanguage.ENGLISH,
                    userRole = UserRole.ADMIN,
                    profile = UserProfileSettings(
                        userId = "uid_admin",
                        role = UserRole.ADMIN.name,
                        sessionTimeoutMinutes = 30L
                    ),
                    overview = overview,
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
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_tab_qa_release").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qa_release_dashboard_card").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_system_dashboard")
            .performScrollToNode(hasTestTag("qa_filter_pending"))
        composeRule.onNodeWithTag("qa_filter_pending").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_system_dashboard")
            .performScrollToNode(hasTestTag("qa_item_qa_live_hosting_play_signing"))
        composeRule.onNodeWithTag("qa_item_qa_live_hosting_play_signing").assertIsDisplayed()
    }
}
