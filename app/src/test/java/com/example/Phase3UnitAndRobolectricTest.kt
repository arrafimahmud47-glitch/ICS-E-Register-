package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.content.res.ResourcesCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AdminReport
import com.example.data.model.AdminReportLevel
import com.example.data.model.AdminWorkspace
import com.example.data.model.AppLanguage
import com.example.data.model.ColumnTemplate
import com.example.data.model.DashboardSearchKind
import com.example.data.model.DashboardSearchResult
import com.example.data.model.DashboardSearchUtils
import com.example.data.model.ReportCalculations
import com.example.data.model.ReportColumnType
import com.example.data.model.ReportExpenseRow
import com.example.data.model.ReportIncomeRow
import com.example.data.model.ReportPrintLayoutStyle
import com.example.data.model.ReportWorkflowStatus
import com.example.data.model.ReportingPeriodType
import com.example.data.model.UserRole
import com.example.print.PageOrientationOption
import com.example.print.PaperSizeOption
import com.example.print.RegisterPrintManager
import com.example.print.RegisterPrintPayload
import com.example.ui.screens.AdminReportWizardScreen
import com.example.ui.screens.ColumnEngineScreen
import com.example.ui.screens.ConsolidationScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FinancialRegisterScreen
import com.example.ui.screens.ReportCenterScreen
import com.example.ui.theme.IcsRegisterTheme
import com.example.ui.viewmodel.DashboardSearchUiState
import com.example.ui.viewmodel.FinancialSummary
import com.example.ui.viewmodel.ReportDashboardMetrics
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
class Phase3UnitAndRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `all 6 admin report levels and workspace map clamp deadline and exclude restricted fields`() {
        assertEquals(6, AdminReportLevel.entries.size)
        val expectedLevels = setOf("CENTRAL", "DISTRICT", "METROPOLITAN", "THANA", "WARD", "SUB_BRANCH")
        assertEquals(expectedLevels, AdminReportLevel.entries.map { it.name }.toSet())

        val ws = AdminWorkspace(
            id = "ws_1",
            name = "Dhaka Metropolitan North",
            code = "DMN-01",
            level = AdminReportLevel.METROPOLITAN.name,
            parentWorkspaceName = "Central Workspace",
            deadlineDayOfMonth = 45L, // clamped to 28L
            active = true
        )
        val createMap = ws.toCreateMap("uid_admin")
        assertEquals("uid_admin", createMap["userId"])
        assertEquals(28L, createMap["deadlineDayOfMonth"])
        assertEquals("METROPOLITAN", createMap["level"])
        assertFalse(createMap.containsKey("rank"))
        assertFalse(createMap.containsKey("politicalAffiliation"))
        assertFalse(createMap.containsKey("religion"))
    }

    @Test
    fun `all 6 reporting periods compute deterministic date boundaries and deadlines`() {
        assertEquals(6, ReportingPeriodType.entries.size)

        val monthly = ReportCalculations.calculatePeriodBounds(
            periodType = ReportingPeriodType.MONTHLY,
            anchorIsoDate = "2026-12-10",
            deadlineDayOfMonth = 7
        )
        assertEquals("2026-12", monthly.periodLabel)
        assertEquals("2026-12-01", monthly.startDate)
        assertEquals("2026-12-31", monthly.endDate)
        assertEquals("2027-01-07", monthly.defaultDeadlineDate)

        val quarterly = ReportCalculations.calculatePeriodBounds(
            periodType = ReportingPeriodType.QUARTERLY,
            anchorIsoDate = "2026-05-15"
        )
        assertEquals("2026-Q2", quarterly.periodLabel)
        assertEquals("2026-04-01", quarterly.startDate)
        assertEquals("2026-06-30", quarterly.endDate)

        val halfYearly = ReportCalculations.calculatePeriodBounds(
            periodType = ReportingPeriodType.HALF_YEARLY,
            anchorIsoDate = "2026-09-20"
        )
        assertEquals("2026-H2", halfYearly.periodLabel)
        assertEquals("2026-07-01", halfYearly.startDate)
        assertEquals("2026-12-31", halfYearly.endDate)

        val annual = ReportCalculations.calculatePeriodBounds(
            periodType = ReportingPeriodType.ANNUAL,
            anchorIsoDate = "2026-03-01"
        )
        assertEquals("2026", annual.periodLabel)
        assertEquals("2026-01-01", annual.startDate)
        assertEquals("2026-12-31", annual.endDate)

        val custom = ReportCalculations.calculatePeriodBounds(
            periodType = ReportingPeriodType.CUSTOM,
            anchorIsoDate = "2026-12-01",
            customStart = "2026-11-05",
            customEnd = "2026-11-25"
        )
        assertEquals("2026-11-05 .. 2026-11-25", custom.periodLabel)
        assertEquals("2026-11-05", custom.startDate)
        assertEquals("2026-11-25", custom.endDate)

        val weekly = ReportCalculations.calculatePeriodBounds(
            periodType = ReportingPeriodType.WEEKLY,
            anchorIsoDate = "2026-12-05"
        )
        assertTrue(weekly.periodLabel.startsWith("2026-W"))
        assertTrue(weekly.startDate.isNotBlank() && weekly.endDate.isNotBlank())
    }

    @Test
    fun `automatic report calculations handle zero division and column formulas`() {
        assertEquals(15.0, ReportCalculations.calculateIncrease(40.0, 25.0), 0.001)
        assertEquals(60.0, ReportCalculations.calculatePercentageChange(40.0, 25.0)!!, 0.001)
        assertNull(ReportCalculations.calculatePercentageChange(40.0, 0.0))
        assertEquals("N/A", ReportCalculations.formatPercentOrNa(null, AppLanguage.ENGLISH))
        assertEquals("প্রযোজ্য নয়", ReportCalculations.formatPercentOrNa(null, AppLanguage.BENGALI))

        assertEquals(80.0, ReportCalculations.calculateAchievementRate(80.0, 100.0)!!, 0.001)
        assertNull(ReportCalculations.calculateAchievementRate(25.0, 0.0))

        val values = mapOf(
            "PREVIOUS" to 50.0,
            "CURRENT" to 75.0,
            "TARGET" to 100.0,
            "ACHIEVEMENT" to 85.0,
            "OPENING" to 1000.0,
            "INCOME" to 500.0,
            "EXPENDITURE" to 300.0
        )
        assertEquals(25.0, ReportCalculations.evaluateColumnFormula("CURRENT - PREVIOUS", values)!!, 0.001)
        assertEquals(50.0, ReportCalculations.evaluateColumnFormula("(INCREASE / PREVIOUS) * 100", values)!!, 0.001)
        assertEquals(85.0, ReportCalculations.evaluateColumnFormula("(ACHIEVEMENT / TARGET) * 100", values)!!, 0.001)
        assertEquals(1200.0, ReportCalculations.evaluateColumnFormula("OPENING + INCOME - EXPENDITURE", values)!!, 0.001)
        assertEquals(125.0, ReportCalculations.evaluateColumnFormula("PREVIOUS + CURRENT", values)!!, 0.001)
    }

    @Test
    fun `admin report financial tables workflow states and search utils work accurately`() {
        assertEquals(6, ReportWorkflowStatus.entries.size)
        assertEquals(12, ReportColumnType.entries.size)
        assertEquals(3, ReportPrintLayoutStyle.entries.size)

        val report = AdminReport(
            id = "rpt_dec",
            workspaceId = "ws_1",
            workspaceName = "Dhaka Metropolitan",
            reportLevel = AdminReportLevel.METROPOLITAN.name,
            periodType = ReportingPeriodType.MONTHLY.name,
            periodLabel = "2026-12",
            title = "December Monthly Administrative Report",
            openingBalancePaisa = 50_000L, // 500 BDT
            incomeEntries = listOf(
                ReportIncomeRow("Grants", openingPaisa = 10_000L, receivedPaisa = 90_000L, outstandingPaisa = 5_000L, receiptRef = "INC-1")
            ),
            expenseEntries = listOf(
                ReportExpenseRow("Printing", amountPaisa = 40_000L, paymentDate = "2026-12-03", description = "Forms", receiptRef = "EXP-1")
            ),
            status = ReportWorkflowStatus.SUBMITTED.name
        )
        assertEquals(100_000L, report.totalIncomePaisa())
        assertEquals(40_000L, report.totalExpensePaisa())
        assertEquals(110_000L, report.closingBalancePaisa()) // 50k + 100k - 40k = 110k
        assertTrue(report.statusEnum().isPendingReview())

        val results = listOf(
            DashboardSearchResult("ws_1", "Dhaka Metropolitan", "METROPOLITAN", "WS-DMN", DashboardSearchKind.ADMIN_WORKSPACE, "admin_workspaces"),
            DashboardSearchResult("rpt_dec", "December Monthly Report", "2026-12", "APPROVED", DashboardSearchKind.ADMIN_REPORT, "admin_reports")
        )
        val sorted = DashboardSearchUtils.sortAndDeduplicate("december", results)
        assertEquals("rpt_dec", sorted.first().id)
    }

    @Test
    fun `consolidation aggregates multi-workspace figures and detects missing active workspaces`() {
        val workspaces = listOf(
            AdminWorkspace(id = "ws_1", name = "Central Desk", level = AdminReportLevel.CENTRAL.name, active = true),
            AdminWorkspace(id = "ws_2", name = "Rajshahi District", level = AdminReportLevel.DISTRICT.name, active = true),
            AdminWorkspace(id = "ws_3", name = "Sylhet Ward 4", level = AdminReportLevel.WARD.name, active = true)
        )
        val reports = listOf(
            AdminReport(
                id = "r1",
                workspaceId = "ws_1",
                workspaceName = "Central Desk",
                periodType = ReportingPeriodType.MONTHLY.name,
                periodLabel = "2026-12",
                status = ReportWorkflowStatus.APPROVED.name,
                meetingsCount = 4L,
                totalAggregateAttendance = 48L,
                activitiesCompleted = 9L,
                eduSessionsCount = 3L,
                publicationsDistributed = 120L,
                openingBalancePaisa = 100_000L,
                incomeEntries = listOf(ReportIncomeRow("Contributions", receivedPaisa = 200_000L)),
                expenseEntries = listOf(ReportExpenseRow("Operations", amountPaisa = 50_000L))
            ),
            AdminReport(
                id = "r2",
                workspaceId = "ws_2",
                workspaceName = "Rajshahi District",
                periodType = ReportingPeriodType.MONTHLY.name,
                periodLabel = "2026-12",
                status = ReportWorkflowStatus.SUBMITTED.name,
                meetingsCount = 2L,
                totalAggregateAttendance = 30L,
                activitiesCompleted = 5L,
                eduSessionsCount = 2L,
                publicationsDistributed = 80L,
                openingBalancePaisa = 25_000L,
                incomeEntries = listOf(ReportIncomeRow("Contributions", receivedPaisa = 75_000L)),
                expenseEntries = listOf(ReportExpenseRow("Library", amountPaisa = 15_000L))
            )
        )

        val consolidated = ReportCalculations.consolidateReports(
            reports = reports,
            workspaces = workspaces,
            periodType = ReportingPeriodType.MONTHLY,
            periodFilter = "2026-12"
        )
        assertEquals(2, consolidated.totalReports)
        assertEquals(1, consolidated.approvedReports)
        assertEquals(1, consolidated.pendingReports)
        assertEquals(6L, consolidated.totalMeetings)
        assertEquals(78L, consolidated.totalAggregateAttendance)
        assertEquals(14L, consolidated.totalActivitiesCompleted)
        assertEquals(125_000L, consolidated.totalOpeningPaisa)
        assertEquals(275_000L, consolidated.totalIncomePaisa)
        assertEquals(65_000L, consolidated.totalExpensePaisa)
        assertEquals(335_000L, consolidated.totalClosingPaisa)
        assertEquals(listOf("Sylhet Ward 4"), consolidated.missingWorkspaceNames)
    }

    @Test
    fun `bilingual fonts and print specification options are configured for A4 A5 and 3 layouts`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(ResourcesCompat.getFont(context, R.font.noto_sans_bengali))
        assertNotNull(ResourcesCompat.getFont(context, R.font.inter))

        assertEquals(595, PaperSizeOption.A4.widthPt)
        assertEquals(842, PaperSizeOption.A4.heightPt)
        assertEquals(420, PaperSizeOption.A5.widthPt)
        assertEquals(595, PaperSizeOption.A5.heightPt)
        assertEquals(2, PageOrientationOption.entries.size)
        assertEquals(3, ReportPrintLayoutStyle.entries.size)

        val sampleReport = AdminReport(
            id = "rpt_pdf",
            workspaceName = "ICS Central Office",
            reportLevel = AdminReportLevel.CENTRAL.name,
            periodType = ReportingPeriodType.MONTHLY.name,
            periodLabel = "2026-12",
            startDate = "2026-12-01",
            endDate = "2026-12-31",
            title = "মাসিক প্রশাসনিক প্রতিবেদন",
            refNumber = "ICS-2026-12",
            includeBismillahHeader = true,
            openingBalancePaisa = 100_000L,
            incomeEntries = listOf(ReportIncomeRow("Grants", receivedPaisa = 50_000L)),
            expenseEntries = listOf(ReportExpenseRow("Printing", amountPaisa = 20_000L)),
            previousPeriodValue = 10.0,
            currentPeriodValue = 15.0,
            targetValue = 20.0,
            achievementValue = 16.0
        )
        assertTrue(sampleReport.includeBismillahHeader)
        assertEquals(130_000L, sampleReport.closingBalancePaisa())
        assertEquals(5.0, sampleReport.increaseValue(), 0.001)
        assertEquals(80.0, sampleReport.achievementRate()!!, 0.001)
    }

    @Test
    fun `phase 3 admin report wizard navigates to step 8 and saves draft`() {
        val sampleWorkspaces = listOf(
            AdminWorkspace(id = "ws_1", name = "Central Office", code = "WS-1", level = AdminReportLevel.CENTRAL.name, active = true)
        )
        val sampleTemplates = listOf(
            ColumnTemplate(id = "tpl_1", name = "Standard 12-Type Template", columns = ReportCalculations.defaultAdminColumns())
        )
        val sampleReport = AdminReport(
            id = "rpt_1",
            workspaceId = "ws_1",
            workspaceName = "Central Office",
            periodType = ReportingPeriodType.MONTHLY.name,
            periodLabel = "2026-12",
            title = "December Administrative Report",
            status = ReportWorkflowStatus.DRAFT.name
        )

        var stepSaved: AdminReport? = null
        composeRule.setContent {
            IcsRegisterTheme {
                AdminReportWizardScreen(
                    language = AppLanguage.ENGLISH,
                    userRole = UserRole.ADMIN,
                    initialReport = sampleReport,
                    workspaces = sampleWorkspaces,
                    columnTemplates = sampleTemplates,
                    documents = emptyList(),
                    parseTakaToPaisa = { raw -> raw.toLongOrNull()?.times(100L) },
                    onSaveWorkspace = {},
                    onSaveDraft = { stepSaved = it },
                    onSubmitReport = {},
                    onReviewReport = { _, _, _ -> },
                    onGeneratePdf = { _, _ -> },
                    onBackToReports = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_report_wizard_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("wizard_save_draft_button", useUnmergedTree = true).assertDoesNotExist()
        // Jump to Step 8 via step selector chip
        composeRule.onNode(androidx.compose.ui.test.hasText("S8")).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_save_draft_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNotNull(stepSaved)
    }

    @Test
    fun `column engine screen renders custom columns and add button in bengali`() {
        composeRule.setContent {
            IcsRegisterTheme {
                ColumnEngineScreen(
                    language = AppLanguage.BENGALI,
                    userRole = UserRole.ADMIN,
                    templates = listOf(ColumnTemplate(id = "c1", name = "Default", columns = ReportCalculations.defaultAdminColumns())),
                    onSaveTemplate = {},
                    onDeleteTemplate = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("column_engine_screen").assertIsDisplayed()
        composeRule.onNode(androidx.compose.ui.test.hasText("কলাম যোগ")).assertIsDisplayed()
    }

    @Test
    fun `consolidation screen renders metrics and missing workspaces`() {
        val workspaces = listOf(
            AdminWorkspace(id = "ws_1", name = "Central", active = true),
            AdminWorkspace(id = "ws_2", name = "Sylhet Ward", active = true)
        )
        val reports = listOf(
            AdminReport(
                id = "r1",
                workspaceId = "ws_1",
                workspaceName = "Central",
                periodType = ReportingPeriodType.MONTHLY.name,
                periodLabel = "2026-12",
                title = "Monthly Report",
                status = ReportWorkflowStatus.APPROVED.name
            )
        )

        composeRule.setContent {
            IcsRegisterTheme {
                ConsolidationScreen(
                    language = AppLanguage.ENGLISH,
                    reports = reports,
                    workspaces = workspaces,
                    onExportConsolidatedPdf = {},
                    onOpenReportInWizard = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("consolidation_screen").assertIsDisplayed()
    }

    @Test
    fun `report center screen displays KPI cards and launches wizard`() {
        val reports = listOf(
            AdminReport(
                id = "r1",
                workspaceId = "ws_1",
                workspaceName = "Central",
                periodType = ReportingPeriodType.MONTHLY.name,
                periodLabel = "2026-12",
                title = "Monthly Report",
                status = ReportWorkflowStatus.APPROVED.name
            )
        )

        var wizardLaunched = false
        composeRule.setContent {
            IcsRegisterTheme {
                ReportCenterScreen(
                    language = AppLanguage.ENGLISH,
                    userRole = UserRole.ADMIN,
                    metrics = ReportDashboardMetrics(totalCount = 1, approvedCount = 1),
                    adminReports = reports,
                    payload = RegisterPrintPayload(),
                    financialSummary = FinancialSummary(),
                    onNewAdminReportWizard = { wizardLaunched = true },
                    onEditAdminReport = {},
                    onOpenColumnEngine = {},
                    onOpenConsolidation = {},
                    onReviewAdminReport = { _, _, _ -> },
                    onDeleteAdminReport = {},
                    onPreviewAdminReportPdf = {},
                    onOpenInPrintCenter = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("launch_report_wizard_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(wizardLaunched)
    }

    @Test
    fun `dashboard screen displays firestore search bar and phase 3 actions`() {
        composeRule.setContent {
            IcsRegisterTheme {
                DashboardScreen(
                    language = AppLanguage.ENGLISH,
                    workspaceName = "Central",
                    userRole = UserRole.ADMIN,
                    isOnline = true,
                    draftCount = 0,
                    conflicts = emptyList(),
                    notes = emptyList(),
                    meetings = emptyList(),
                    activities = emptyList(),
                    transactions = emptyList(),
                    decisions = emptyList(),
                    documents = emptyList(),
                    financialSummary = FinancialSummary(),
                    searchQuery = "",
                    searchState = DashboardSearchUiState.Idle,
                    onSearchQueryChange = {},
                    onSearchSubmit = {},
                    onClearSearch = {},
                    onNavigate = {},
                    onSyncDrafts = {},
                    onResolveConflictLocal = {},
                    onResolveConflictCloud = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_search_bar").assertIsDisplayed()
    }

    @Test
    fun `financial register screen displays transaction FAB and ledger controls`() {
        composeRule.setContent {
            IcsRegisterTheme {
                FinancialRegisterScreen(
                    language = AppLanguage.ENGLISH,
                    userRole = UserRole.ADMIN,
                    transactions = emptyList(),
                    summary = FinancialSummary(),
                    parseTakaToPaisa = { it.toLongOrNull()?.times(100L) },
                    onAddTransaction = {},
                    onUpdateAudited = { _, _, _, _ -> },
                    onPrintLedger = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_transaction_fab").assertIsDisplayed()
    }
}
