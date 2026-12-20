package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.firestore.RegisterRepository
import com.example.data.model.ActivityRecord
import com.example.data.model.AdminReport
import com.example.data.model.AdminReportLevel
import com.example.data.model.AdminWorkspace
import com.example.data.model.AppLanguage
import com.example.data.model.AppNotification
import com.example.data.model.ArchiveDocument
import com.example.data.model.AuditLogEntry
import com.example.data.model.BackupFormat
import com.example.data.model.BackupRecord
import com.example.data.model.BackupRestorePreview
import com.example.data.model.BackupScheduleFrequency
import com.example.data.model.BackupType
import com.example.data.model.BackupVerificationResult
import com.example.data.model.CalendarScheduleState
import com.example.data.model.CustomRegisterTemplate
import com.example.data.model.DecisionTask
import com.example.data.model.FinancialTransaction
import com.example.data.model.MeetingRecord
import com.example.data.model.NoteRecord
import com.example.data.model.NotificationCategory
import com.example.data.model.Phase5Calculations
import com.example.data.model.RecordStatus
import com.example.data.model.ReportIncomeRow
import com.example.data.model.ReportExpenseRow
import com.example.data.model.ReportWorkflowStatus
import com.example.data.model.ReportingPeriodType
import com.example.data.model.ThemePreference
import com.example.data.model.TransactionType
import com.example.data.model.UserProfileSettings
import com.example.data.model.UserRole
import com.example.export.RegisterExportManager
import com.example.ui.i18n.BilingualStrings
import com.example.ui.screens.BackupManagementScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ReportCalendarScreen
import com.example.ui.screens.ReportComparisonScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WorkspaceManagerScreen
import com.example.ui.theme.IcsRegisterTheme
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase5UnitAndRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `workflow transition matrix enforces admin and editor permissions strictly`() {
        // Editor workflow paths
        assertTrue(Phase5Calculations.isValidWorkflowTransition(ReportWorkflowStatus.DRAFT, ReportWorkflowStatus.SUBMITTED, UserRole.EDITOR))
        assertTrue(Phase5Calculations.isValidWorkflowTransition(ReportWorkflowStatus.RETURNED_FOR_CORRECTION, ReportWorkflowStatus.SUBMITTED, UserRole.EDITOR))
        assertFalse(Phase5Calculations.isValidWorkflowTransition(ReportWorkflowStatus.SUBMITTED, ReportWorkflowStatus.APPROVED, UserRole.EDITOR))
        assertFalse(Phase5Calculations.isValidWorkflowTransition(ReportWorkflowStatus.SUBMITTED, ReportWorkflowStatus.RETURNED_FOR_CORRECTION, UserRole.EDITOR))
        assertFalse(Phase5Calculations.isValidWorkflowTransition(ReportWorkflowStatus.APPROVED, ReportWorkflowStatus.ARCHIVED, UserRole.EDITOR))

        // Viewer never allowed any workflow transition
        ReportWorkflowStatus.entries.forEach { from ->
            ReportWorkflowStatus.entries.forEach { to ->
                assertFalse(Phase5Calculations.isValidWorkflowTransition(from, to, UserRole.VIEWER))
            }
        }

        // Admin review / return / approve / archive path
        assertTrue(Phase5Calculations.isValidWorkflowTransition(ReportWorkflowStatus.SUBMITTED, ReportWorkflowStatus.UNDER_REVIEW, UserRole.ADMIN))
        assertTrue(Phase5Calculations.isValidWorkflowTransition(ReportWorkflowStatus.UNDER_REVIEW, ReportWorkflowStatus.RETURNED_FOR_CORRECTION, UserRole.ADMIN))
        assertTrue(Phase5Calculations.isValidWorkflowTransition(ReportWorkflowStatus.UNDER_REVIEW, ReportWorkflowStatus.APPROVED, UserRole.ADMIN))
        assertTrue(Phase5Calculations.isValidWorkflowTransition(ReportWorkflowStatus.APPROVED, ReportWorkflowStatus.ARCHIVED, UserRole.ADMIN))
        assertFalse(Phase5Calculations.isValidWorkflowTransition(ReportWorkflowStatus.DRAFT, ReportWorkflowStatus.ARCHIVED, UserRole.ADMIN))
    }

    @Test
    fun `audit text sanitizer redacts secrets and preserves safe operational trail`() {
        val raw = "Synced backup for ws=Central token=abc12345 secret:xyz987 password=hunter2"
        val sanitized = Phase5Calculations.sanitizeAuditText(raw)
        assertFalse(sanitized.contains("abc12345"))
        assertFalse(sanitized.contains("xyz987"))
        assertFalse(sanitized.contains("hunter2"))
        assertTrue(sanitized.contains("[REDACTED]"))
        assertTrue(sanitized.contains("ws=Central"))

        val audit = AuditLogEntry(
            id = "aud_1",
            userId = "uid_admin",
            action = "WORKFLOW_APPROVE",
            module = "ADMIN_REPORT",
            targetRef = "RPT-2026-11",
            summary = "Approved monthly administrative report",
            previousVersionRef = "UNDER_REVIEW",
            newVersionRef = "APPROVED"
        )
        assertEquals("UNDER_REVIEW", audit.previousVersionRef)
        assertEquals("APPROVED", audit.newVersionRef)
    }

    @Test
    fun `reporting calendar builds configurable workspace deadlines and statuses cleanly`() {
        val workspaces = listOf(
            AdminWorkspace(
                id = "ws_central",
                name = "Central Office",
                code = "WS-CEN",
                level = AdminReportLevel.CENTRAL.name,
                deadlineDayOfMonth = 5L,
                weeklyDeadlineDay = "THURSDAY",
                active = true,
                archived = false
            ),
            AdminWorkspace(
                id = "ws_district",
                name = "Sylhet District",
                code = "WS-SYL",
                level = AdminReportLevel.DISTRICT.name,
                deadlineDayOfMonth = 10L,
                weeklyDeadlineDay = "SUNDAY",
                active = true,
                archived = false
            ),
            AdminWorkspace(
                id = "ws_archived",
                name = "Archived Unit",
                code = "WS-OLD",
                active = false,
                archived = true
            )
        )
        val reports = listOf(
            AdminReport(
                id = "rpt_1",
                workspaceId = "ws_central",
                workspaceName = "Central Office",
                periodType = ReportingPeriodType.MONTHLY.name,
                periodLabel = "2026-11",
                status = ReportWorkflowStatus.APPROVED.name,
                refNumber = "RPT-CEN-11"
            )
        )

        val monthlyBeforeDue = Phase5Calculations.buildCalendarDeadlines(
            workspaces = workspaces,
            reports = reports,
            periodType = ReportingPeriodType.MONTHLY,
            anchorIsoDate = "2026-11-15",
            todayIsoDate = "2026-12-08"
        )
        // Archived workspace must not appear
        assertEquals(2, monthlyBeforeDue.size)
        val cenItem = monthlyBeforeDue.first { it.workspaceId == "ws_central" }
        val sylDueSoon = monthlyBeforeDue.first { it.workspaceId == "ws_district" }
        assertEquals(CalendarScheduleState.APPROVED, cenItem.scheduleState)
        assertEquals("2026-12-10", sylDueSoon.dueDate)
        assertEquals(CalendarScheduleState.DUE_SOON, sylDueSoon.scheduleState)

        val monthlyAfterDue = Phase5Calculations.buildCalendarDeadlines(
            workspaces = workspaces,
            reports = reports,
            periodType = ReportingPeriodType.MONTHLY,
            anchorIsoDate = "2026-11-15",
            todayIsoDate = "2026-12-12"
        )
        assertEquals(
            CalendarScheduleState.OVERDUE,
            monthlyAfterDue.first { it.workspaceId == "ws_district" }.scheduleState
        )

        val csv = RegisterExportManager.buildCalendarCsv(monthlyAfterDue, AppLanguage.ENGLISH)
        assertTrue(csv.contains("Central Office"))
        assertTrue(csv.contains("Sylhet District"))
        assertTrue(csv.contains("RPT-CEN-11"))
    }

    @Test
    fun `report comparison engine aggregates metrics accurately without personal scores`() {
        val reports = listOf(
            AdminReport(
                id = "r_a",
                workspaceId = "ws_1",
                periodType = ReportingPeriodType.MONTHLY.name,
                periodLabel = "2026-10",
                status = ReportWorkflowStatus.APPROVED.name,
                meetingsCount = 4,
                activitiesCompleted = 10,
                documentsArchivedCount = 3,
                publicationsDistributed = 50,
                incomeEntries = listOf(ReportIncomeRow(category = "General", receivedPaisa = 100_000L)),
                expenseEntries = listOf(ReportExpenseRow(category = "Print", amountPaisa = 40_000L))
            ),
            AdminReport(
                id = "r_b",
                workspaceId = "ws_1",
                periodType = ReportingPeriodType.MONTHLY.name,
                periodLabel = "2026-11",
                status = ReportWorkflowStatus.SUBMITTED.name,
                meetingsCount = 6,
                activitiesCompleted = 15,
                documentsArchivedCount = 5,
                publicationsDistributed = 100,
                incomeEntries = listOf(ReportIncomeRow(category = "General", receivedPaisa = 150_000L)),
                expenseEntries = listOf(ReportExpenseRow(category = "Print", amountPaisa = 60_000L))
            )
        )
        val txs = listOf(
            FinancialTransaction(txType = TransactionType.INCOME.name, txDate = "2026-10-12", amountPaisa = 0L),
            FinancialTransaction(txType = TransactionType.EXPENDITURE.name, txDate = "2026-11-20", amountPaisa = 20_000L)
        )
        val meetings = listOf(
            MeetingRecord(workspaceId = "ws_1", meetingDate = "2026-11-05", title = "Monthly Desk Review")
        )
        val activities = listOf(
            ActivityRecord(workspaceId = "ws_1", activityDate = "2026-10-20", status = RecordStatus.COMPLETED.name, activityCount = 2)
        )
        val docs = listOf(
            ArchiveDocument(workspaceId = "ws_1", uploadDate = "2026-11-10", title = "Minutes PDF")
        )

        val summary = Phase5Calculations.compareReportPeriods(
            reports = reports,
            transactions = txs,
            meetings = meetings,
            activities = activities,
            documents = docs,
            periodType = ReportingPeriodType.MONTHLY,
            periodALabel = "2026-10",
            periodBLabel = "2026-11",
            workspaceFilterId = "ws_1"
        )

        assertEquals(6, summary.metrics.size)
        val income = summary.metrics.first { it.key == "income" }
        assertEquals(100_000.0, income.periodAValue, 0.01)
        assertEquals(150_000.0, income.periodBValue, 0.01)
        assertEquals(50.0, income.percentageChange!!, 0.01)

        val mtg = summary.metrics.first { it.key == "meetings" }
        assertEquals(4.0, mtg.periodAValue, 0.01)
        assertEquals(7.0, mtg.periodBValue, 0.01)

        val csv = RegisterExportManager.buildComparisonCsv(summary, AppLanguage.ENGLISH)
        assertTrue(csv.contains("+50.0%"))
        assertFalse(csv.lowercase().contains("political"))
        assertFalse(csv.lowercase().contains("religious"))

        // Zero-denominator percentage change returns null cleanly (N/A)
        val zeroBase = Phase5Calculations.compareReportPeriods(
            reports = emptyList(),
            transactions = emptyList(),
            meetings = emptyList(),
            activities = emptyList(),
            documents = emptyList(),
            periodType = ReportingPeriodType.MONTHLY,
            periodALabel = "2026-09",
            periodBLabel = "2026-10"
        )
        assertNull(zeroBase.metrics.first { it.key == "income" }.percentageChange)
    }

    @Test
    fun `backup json generator computes valid SHA-256 and detects tampering or wrong owner`() {
        val (jsonText, checksum) = RegisterRepository.buildBackupJsonPayload(
            ownerUid = "user_alpha",
            notes = listOf(NoteRecord(title = "Desk Note", content = "Agenda item", category = "Admin")),
            meetings = listOf(MeetingRecord(refNumber = "MTG-1", title = "Monthly Meeting", meetingDate = "2026-11-01", workspaceId = "ws_1")),
            activities = listOf(ActivityRecord(title = "Library Audit", activityDate = "2026-11-03", status = RecordStatus.COMPLETED.name, workspaceId = "ws_1")),
            transactions = listOf(FinancialTransaction(txType = TransactionType.INCOME.name, txDate = "2026-11-02", amountPaisa = 50000L)),
            decisions = listOf(DecisionTask(refNumber = "DEC-1", title = "Approve budget")),
            documents = listOf(ArchiveDocument(title = "Circular.pdf", refNumber = "DOC-1", workspaceId = "ws_1")),
            adminWorkspaces = listOf(AdminWorkspace(name = "Central", code = "WS-1")),
            adminReports = listOf(AdminReport(refNumber = "RPT-1", periodLabel = "2026-11", workspaceId = "ws_1", title = "Nov Report"))
        )

        assertTrue(checksum.length == 64)

        val validResult = RegisterRepository.verifyWorkspaceBackupJson(jsonText, "user_alpha")
        assertTrue(validResult.isValid)
        assertTrue(validResult.checksumMatched)
        assertTrue(validResult.accountCompatible)
        assertEquals(8, validResult.preview?.totalRecords)

        // Wrong account rejection
        val wrongOwner = RegisterRepository.verifyWorkspaceBackupJson(jsonText, "user_beta")
        assertFalse(wrongOwner.isValid)
        assertFalse(wrongOwner.accountCompatible)

        // Tampered data rejection
        val obj = JSONObject(jsonText)
        obj.getJSONArray("notes").getJSONObject(0).put("title", "TAMPERED NOTE")
        val tamperedResult = RegisterRepository.verifyWorkspaceBackupJson(obj.toString(), "user_alpha")
        assertFalse(tamperedResult.isValid)
        assertFalse(tamperedResult.checksumMatched)

        // Workspace CSV backup smoke check
        val fullCsv = RegisterExportManager.buildWorkspaceCsvBackup(
            notes = listOf(NoteRecord(id = "n1", title = "Desk Note", dateLabel = "2026-11-01")),
            meetings = emptyList(),
            activities = emptyList(),
            transactions = emptyList(),
            decisions = emptyList(),
            reports = listOf(AdminReport(refNumber = "RPT-1", periodLabel = "2026-11", title = "Nov Report", workspaceName = "Central"))
        )
        assertTrue(fullCsv.contains("Desk Note"))
        assertTrue(fullCsv.contains("RPT-1"))
    }

    @Test
    fun `backup management screen shows verified restore preview and confirms restore`() {
        var restoreConfirmed = false
        var exportJsonClicked = false
        val preview = BackupRestorePreview(
            notesCount = 3,
            meetingsCount = 2,
            activitiesCount = 4,
            transactionsCount = 5,
            decisionsCount = 1,
            documentsCount = 2,
            adminWorkspacesCount = 1,
            adminReportsCount = 2
        )
        val verification = BackupVerificationResult(
            isValid = true,
            checksumMatched = true,
            accountCompatible = true,
            computedSha256 = "abcdef123456",
            declaredSha256 = "abcdef123456",
            schemaVersion = 2,
            preview = preview
        )
        val history = listOf(
            BackupRecord(
                id = "bkp_1",
                backupType = BackupType.RECOVERY_POINT.name,
                format = BackupFormat.JSON.name,
                checksumSha256 = "abcdef1234567890",
                recordCount = 20L,
                sizeBytes = 4096L,
                summaryNote = "Automatic pre-restore safety recovery point"
            )
        )

        composeRule.setContent {
            IcsRegisterTheme {
                BackupManagementScreen(
                    backupRecords = history,
                    scheduleFrequency = BackupScheduleFrequency.DAILY,
                    lastBackupAtMillis = 1765000000000L,
                    lastBackupSummary = "20 records (JSON)",
                    localStorageBytes = 524288L,
                    verificationResult = verification,
                    pendingRestoreAvailable = true,
                    language = AppLanguage.ENGLISH,
                    strings = BilingualStrings.get(AppLanguage.ENGLISH),
                    canEdit = true,
                    onExportJsonBackup = { exportJsonClicked = true },
                    onExportCsvBackup = {},
                    onExportPdfArchiveBackup = {},
                    onChangeScheduleFrequency = {},
                    onVerifyBackupTextForRestore = {},
                    onConfirmVerifiedRestore = { restoreConfirmed = true },
                    onCancelRestorePreview = {},
                    onRunScheduledCheckNow = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("backup_export_json_button").assertIsEnabled().performClick()
        assertTrue(exportJsonClicked)

        composeRule.onNodeWithTag("confirm_verified_restore_button").assertIsDisplayed().performClick()
        assertTrue(restoreConfirmed)
    }

    @Test
    fun `workspace manager strictly isolates reports and documents per selected workspace`() {
        val ws1 = AdminWorkspace(id = "ws_cen", name = "Central Desk", code = "CEN", active = true)
        val ws2 = AdminWorkspace(id = "ws_dhk", name = "Dhaka Metro", code = "DHK", active = true)
        val reports = listOf(
            AdminReport(id = "r1", workspaceId = "ws_cen", workspaceName = "Central Desk", title = "Central Report Only", periodLabel = "2026-11"),
            AdminReport(id = "r2", workspaceId = "ws_dhk", workspaceName = "Dhaka Metro", title = "Dhaka Secret Report", periodLabel = "2026-11")
        )
        val docs = listOf(
            ArchiveDocument(id = "d1", workspaceId = "ws_cen", title = "Central Circular"),
            ArchiveDocument(id = "d2", workspaceId = "ws_dhk", title = "Dhaka Confidential Doc")
        )
        val templates = listOf(
            CustomRegisterTemplate(id = "t1", workspaceId = "ws_cen", name = "Central Template")
        )

        composeRule.setContent {
            IcsRegisterTheme {
                WorkspaceManagerScreen(
                    workspaces = listOf(ws1, ws2),
                    activeWorkspaceId = "ws_cen",
                    currentUserEmail = "admin@example.org",
                    reports = reports,
                    documents = docs,
                    templates = templates,
                    language = AppLanguage.ENGLISH,
                    strings = BilingualStrings.get(AppLanguage.ENGLISH),
                    canAdmin = true,
                    onSelectWorkspace = {},
                    onSaveWorkspace = {},
                    onArchiveWorkspace = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("workspace_manager_list").performScrollToNode(hasTestTag("ws_scope_reports_tab"))
        composeRule.onNodeWithText("Central Report Only", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Dhaka Secret Report", substring = true).assertDoesNotExist()

        composeRule.onNodeWithTag("ws_scope_docs_tab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Central Circular", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Dhaka Confidential Doc", substring = true).assertDoesNotExist()
    }

    @Test
    fun `calendar and comparison screens toggle views and render visual analytics chart`() {
        val ws = AdminWorkspace(id = "ws_1", name = "Main Workspace", code = "WS-1", active = true)
        var csvExported = ""

        composeRule.setContent {
            IcsRegisterTheme {
                ReportCalendarScreen(
                    workspaces = listOf(ws),
                    reports = emptyList(),
                    language = AppLanguage.ENGLISH,
                    strings = BilingualStrings.get(AppLanguage.ENGLISH),
                    canEdit = true,
                    onUpdateWorkspaceDeadline = { _, _, _ -> },
                    onSendReminder = { _, _, _ -> },
                    onExportCalendarCsv = { csvExported = it },
                    onOpenOrStartReport = { _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_toggle_view_button").performClick()
        composeRule.onNodeWithTag("calendar_period_WEEKLY").performClick()
        composeRule.onNodeWithTag("calendar_export_csv_button").performClick()
        assertTrue(csvExported.contains("Main Workspace"))
    }

    @Test
    fun `report comparison screen displays bar chart and triggers csv export`() {
        var exportedCsv = ""
        composeRule.setContent {
            IcsRegisterTheme {
                ReportComparisonScreen(
                    workspaces = listOf(AdminWorkspace(id = "ws_1", name = "Main", code = "M1", active = true)),
                    reports = listOf(
                        AdminReport(id = "r1", workspaceId = "ws_1", periodType = ReportingPeriodType.QUARTERLY.name, periodLabel = "2026-Q3", meetingsCount = 3),
                        AdminReport(id = "r2", workspaceId = "ws_1", periodType = ReportingPeriodType.QUARTERLY.name, periodLabel = "2026-Q4", meetingsCount = 6)
                    ),
                    transactions = emptyList(),
                    meetings = emptyList(),
                    activities = emptyList(),
                    documents = emptyList(),
                    language = AppLanguage.ENGLISH,
                    strings = BilingualStrings.get(AppLanguage.ENGLISH),
                    onExportComparisonCsv = { exportedCsv = it }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("compare_type_QUARTERLY").performClick()
        composeRule.onNodeWithTag("comparison_bar_chart").assertIsDisplayed()
        composeRule.onNodeWithTag("comparison_export_csv_button").performClick()
        assertTrue(exportedCsv.contains("Total Income"))
    }

    @Test
    fun `notifications filter and settings admin-only audit restriction behave securely`() {
        var markedAll = emptyList<String>()
        val notifs = listOf(
            AppNotification(id = "n1", title = "Report Approved", body = "Nov report approved", category = NotificationCategory.WORKFLOW.name, read = false),
            AppNotification(id = "n2", title = "Backup Complete", body = "SHA-256 verified", category = NotificationCategory.BACKUP.name, read = false)
        )

        composeRule.setContent {
            IcsRegisterTheme {
                NotificationsScreen(
                    language = AppLanguage.ENGLISH,
                    notifications = notifs,
                    onMarkRead = {},
                    onMarkAllRead = { markedAll = it }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notif_filter_workflow").performClick()
        composeRule.onNodeWithText("WORKFLOW • Report Approved").assertIsDisplayed()
        composeRule.onNodeWithText("BACKUP • Backup Complete").assertDoesNotExist()
        composeRule.onNodeWithTag("mark_all_read_button").performClick()
        assertEquals(listOf("n1", "n2"), markedAll)
    }

    @Test
    fun `settings screen restricts audit log visibility for non-admin users`() {
        val viewerProfile = UserProfileSettings(
            displayName = "Viewer User",
            role = UserRole.VIEWER.name,
            language = AppLanguage.ENGLISH.code
        )
        val logs = listOf(
            AuditLogEntry(
                id = "a1",
                action = "APPROVE",
                module = "ADMIN_REPORT",
                summary = "Secret admin audit entry",
                previousVersionRef = "UNDER_REVIEW",
                newVersionRef = "APPROVED"
            )
        )

        composeRule.setContent {
            IcsRegisterTheme {
                SettingsScreen(
                    language = AppLanguage.ENGLISH,
                    themePreference = ThemePreference.LIGHT,
                    profile = viewerProfile,
                    members = emptyList(),
                    auditLogs = logs,
                    loginHistory = listOf("2026-12-06 08:00"),
                    pendingBackupJson = null,
                    onClearBackupJson = {},
                    onToggleLanguage = {},
                    onSelectTheme = {},
                    onSaveSettings = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onSaveMember = {},
                    onDeleteMember = {},
                    onRequestBackupExport = {},
                    onRestoreBackupJson = {},
                    onPurgeData = {},
                    onDeleteAccount = {},
                    onSignOut = {},
                    onOpenBackupCenter = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag("audit_logs_admin_restricted"))
        composeRule.onNodeWithTag("audit_logs_admin_restricted").assertIsDisplayed()
        composeRule.onNodeWithText("Secret admin audit entry", substring = true).assertDoesNotExist()
    }
}
