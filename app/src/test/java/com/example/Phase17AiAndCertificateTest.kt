package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ActivityRecord
import com.example.data.model.AdminReport
import com.example.data.model.AiAssistantMode
import com.example.data.model.AiChatTurn
import com.example.data.model.AiSafetyContextBuilder
import com.example.data.model.AppLanguage
import com.example.data.model.AppVersionManager
import com.example.data.model.CertificateAnalyticsEngine
import com.example.data.model.CertificateApplication
import com.example.data.model.CertificateApplicationStatus
import com.example.data.model.CertificateApproval
import com.example.data.model.CertificateCategory
import com.example.data.model.CertificateEligibilityEngine
import com.example.data.model.CertificateLifecycleStatus
import com.example.data.model.CertificateRecord
import com.example.data.model.CertificateStyle
import com.example.data.model.CertificateTemplateCatalog
import com.example.data.model.CertificateVerificationRecord
import com.example.data.model.RecordStatus
import com.example.data.model.ReportExpenseRow
import com.example.data.model.ReportIncomeRow
import com.example.data.model.ReportWorkflowStatus
import com.example.data.model.ReportingPeriodType
import com.example.data.model.UserRole
import com.example.print.CertificateLayoutMetrics
import com.example.security.QrCodeGenerator
import com.example.ui.screens.CertificateCenterScreen
import com.example.ui.screens.SmartAiAssistantScreen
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
class Phase17AiAndCertificateTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app identity preserves E-Register and version 1_5_0`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("E-Register", context.getString(R.string.app_name))
        assertEquals("1.5.0", AppVersionManager.currentVersionName)
        assertEquals(5, AppVersionManager.currentBuildNumber)
        assertEquals("2026-12-17", AppVersionManager.releaseDate)
    }

    @Test
    fun `ai safety builder redacts pii extracts draft tags and checks form completeness`() {
        assertTrue(AiSafetyContextBuilder.SYSTEM_SAFETY_RULES.contains("NEVER claim that you submitted"))
        assertTrue(AiSafetyContextBuilder.SYSTEM_SAFETY_RULES.contains("never include any Roll field"))

        val redactedPrompt = AiSafetyContextBuilder.buildRedactedPrompt(
            userQuery = "Summarize for +8801712345678 and ops@eregister.org token=abc12345",
            mode = AiAssistantMode.REPORT_SUMMARY,
            language = AppLanguage.ENGLISH,
            reports = listOf(
                AdminReport(
                    id = "r1",
                    refNumber = "RPT-17",
                    title = "December Admin Report",
                    periodLabel = "2026-12",
                    status = ReportWorkflowStatus.APPROVED.name,
                    generalSummary = "Routine governance, budget audit, and library tracking completed."
                )
            ),
            transactions = emptyList(),
            books = emptyList()
        )
        assertFalse(redactedPrompt.contains("+8801712345678"))
        assertFalse(redactedPrompt.contains("ops@eregister.org"))
        assertFalse(redactedPrompt.contains("abc12345"))

        val issues = AiSafetyContextBuilder.inspectFormCompleteness(
            title = "A",
            periodLabel = "",
            summary = "tiny",
            incomeRows = listOf(ReportIncomeRow(category = "", receivedPaisa = -100L)),
            expenseRows = listOf(ReportExpenseRow(category = "Misc", amountPaisa = -50L)),
            language = AppLanguage.ENGLISH
        )
        assertTrue(issues.size >= 4)

        val draft = AiSafetyContextBuilder.extractSuggestedDraft(
            "Here is a cleaner paragraph:\n[SUGGESTED_DRAFT]\nMonthly administrative summary refined cleanly.\n[/SUGGESTED_DRAFT]\nApply if desired."
        )
        assertEquals("Monthly administrative summary refined cleanly.", draft)
    }

    @Test
    fun `certificate catalog covers 9 categories 4 styles and models exclude roll field`() {
        assertEquals(9, CertificateCategory.entries.size)
        assertEquals(4, CertificateStyle.entries.size)
        val templates = CertificateTemplateCatalog.defaultTemplates()
        assertEquals(18, templates.size)
        assertEquals(
            CertificateCategory.entries.toSet(),
            templates.map { it.categoryEnum() }.toSet()
        )

        // Enforce strict constraint: ZERO roll fields on certificate entities
        val modelClasses = listOf(
            CertificateApplication::class.java,
            CertificateRecord::class.java,
            CertificateVerificationRecord::class.java
        )
        modelClasses.forEach { clazz ->
            val propNames = clazz.declaredFields.map { it.name.lowercase() }
            assertFalse("${clazz.simpleName} must not have a roll field", propNames.any { it.contains("roll") })
        }
    }

    @Test
    fun `eligibility engine blocks auto-issue and requires approved complete reports`() {
        val submittedOnly = AdminReport(
            id = "rpt_sub",
            refNumber = "RPT-SUB-01",
            title = "Submitted December Register",
            periodLabel = "2026-12",
            status = ReportWorkflowStatus.SUBMITTED.name,
            eduAchieved = 5,
            eduTarget = 5,
            generalSummary = "Completed monthly administrative sessions and library stock audit."
        )
        val resSubmitted = CertificateEligibilityEngine.evaluateMonthlyEligibility(
            periodLabel = "2026-12",
            reports = listOf(submittedOnly),
            activities = listOf(ActivityRecord(id = "a1", activityDate = "2026-12-02", status = RecordStatus.COMPLETED.name)),
            language = AppLanguage.ENGLISH
        )
        assertTrue(resSubmitted.autoIssueBlocked)
        assertFalse(resSubmitted.eligible)

        val approvedReport = submittedOnly.copy(
            id = "rpt_app",
            refNumber = "RPT-APP-01",
            status = ReportWorkflowStatus.APPROVED.name,
            incomeEntries = listOf(ReportIncomeRow(category = "Grant", budgetAllocationPaisa = 50_000L, receivedPaisa = 40_000L, outstandingPaisa = 10_000L)),
            expenseEntries = listOf(ReportExpenseRow(category = "Training", amountPaisa = 15_000L))
        )
        val resApproved = CertificateEligibilityEngine.evaluateMonthlyEligibility(
            periodLabel = "2026-12",
            reports = listOf(approvedReport),
            activities = listOf(
                ActivityRecord(id = "a1", activityDate = "2026-12-02", status = RecordStatus.COMPLETED.name),
                ActivityRecord(id = "a2", activityDate = "2026-12-08", status = RecordStatus.COMPLETED.name)
            ),
            language = AppLanguage.ENGLISH
        )
        assertTrue(resApproved.autoIssueBlocked)
        assertTrue(resApproved.eligible)
        assertTrue(resApproved.score >= 70)

        val code = CertificateEligibilityEngine.generateCertCode()
        assertTrue(code.startsWith("CERT_"))
        assertEquals("ER-2026-0005", CertificateEligibilityEngine.generateCertificateNumber(4, "2026"))

        val digest = CertificateEligibilityEngine.computeCertificateDigest(
            certificateNumber = "ER-2026-0005",
            verificationCode = code,
            recipientDisplayName = "Tariqul Islam",
            category = CertificateCategory.DIGITAL_SKILLS.name,
            title = "Certificate of Digital Skills",
            issuingDate = "2026-12-12",
            approverCount = 1L
        )
        assertEquals(64, digest.length)
    }

    @Test
    fun `analytics metrics layout dimensions and qr generator work cleanly`() {
        val analytics = CertificateAnalyticsEngine.compute(
            applications = listOf(
                CertificateApplication(id = "a1", status = CertificateApplicationStatus.PENDING.name),
                CertificateApplication(id = "a2", status = CertificateApplicationStatus.APPROVED.name),
                CertificateApplication(id = "a3", status = CertificateApplicationStatus.REJECTED.name)
            ),
            certificates = listOf(
                CertificateRecord(id = "c1", status = CertificateLifecycleStatus.ISSUED.name, category = CertificateCategory.EXCELLENCE.name, periodLabel = "2026-12"),
                CertificateRecord(id = "c2", status = CertificateLifecycleStatus.REVOKED.name, category = CertificateCategory.PARTICIPATION.name, periodLabel = "2026-11")
            )
        )
        assertEquals(1, analytics.totalIssued)
        assertEquals(1, analytics.pendingApproval)
        assertEquals(1, analytics.approvedReadyToIssue)
        assertEquals(1, analytics.rejectedApplications)
        assertEquals(1, analytics.revokedOrSuperseded)

        val a4Landscape = CertificateLayoutMetrics.computePageDimensions("A4", "LANDSCAPE", 2)
        assertEquals(842, a4Landscape.widthPt)
        assertEquals(595, a4Landscape.heightPt)

        val a5Portrait = CertificateLayoutMetrics.computePageDimensions("A5", "PORTRAIT", 1)
        assertEquals(420, a5Portrait.widthPt)
        assertEquals(595, a5Portrait.heightPt)

        val qrUrl = CertificateLayoutMetrics.buildVerificationQrPayload("CERT_TEST9988")
        assertTrue(qrUrl.contains("code=CERT_TEST9988"))

        val qrBmp = QrCodeGenerator.renderBitmap(qrUrl, sizePx = 180)
        assertEquals(180, qrBmp.width)
        assertEquals(180, qrBmp.height)
        qrBmp.recycle()
    }

    @Test
    fun `smart ai screen gates prompt submission behind privacy consent and renders manual confirm draft button`() {
        var consent = false
        composeRule.setContent {
            IcsRegisterTheme {
                SmartAiAssistantScreen(
                    language = AppLanguage.ENGLISH,
                    privacyConsentAccepted = consent,
                    chatTurns = listOf(
                        AiChatTurn(
                            role = "assistant",
                            text = "Summary advice [SUGGESTED_DRAFT]Polished paragraph.[/SUGGESTED_DRAFT]",
                            mode = AiAssistantMode.SPELL_GRAMMAR.name,
                            timestampLabel = "10:30",
                            suggestedDraftText = "Polished paragraph.",
                            appliedToDraft = false
                        )
                    ),
                    streamingText = "",
                    isLoading = false,
                    formIssues = listOf("Report title is missing or too short."),
                    savedSessions = emptyList(),
                    activeDraftReport = null,
                    onSetPrivacyConsent = { consent = it },
                    onAskAssistant = { _, _, _, _ -> },
                    onRunFormCheck = { _, _, _ -> },
                    onApplySuggestionToDraft = { _, _ -> },
                    onLoadSession = {},
                    onNewSession = {},
                    onDeleteSession = {},
                    onOpenReportWizard = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_ai_assistant_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_ai_assistant_screen").performScrollToNode(hasTestTag("ai_send_button"))
        composeRule.onNodeWithTag("ai_send_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("smart_ai_assistant_screen").performScrollToNode(hasTestTag("ai_privacy_consent_switch"))
        composeRule.onNodeWithTag("ai_privacy_consent_switch").performClick()
        assertTrue(consent)
        composeRule.onNodeWithTag("smart_ai_assistant_screen").performScrollToNode(hasTestTag("ai_apply_suggestion_0"))
        composeRule.onNodeWithTag("ai_apply_suggestion_0").assertIsDisplayed()
    }

    @Test
    fun `certificate center enforces approval gating before issuance across ui tabs`() {
        val pendingApp = CertificateApplication(
            id = "app_pend",
            recipientDisplayName = "Nadia Rahman",
            title = "Certificate of Course Completion",
            periodLabel = "2026-12",
            status = CertificateApplicationStatus.PENDING.name,
            requiredApprovalsCount = 1L,
            approvalsCompletedCount = 0L
        )
        val approvedApp = CertificateApplication(
            id = "app_ready",
            recipientDisplayName = "Sajid Hossain",
            title = "Certificate of Digital Skills",
            periodLabel = "2026-12",
            status = CertificateApplicationStatus.APPROVED.name,
            requiredApprovalsCount = 1L,
            approvalsCompletedCount = 1L
        )
        composeRule.setContent {
            IcsRegisterTheme {
                CertificateCenterScreen(
                    language = AppLanguage.ENGLISH,
                    userRole = UserRole.ADMIN,
                    workspaceName = "E-Register",
                    defaultApproverName = "Admin User",
                    customTemplates = emptyList(),
                    applications = listOf(pendingApp, approvedApp),
                    approvals = listOf(
                        CertificateApproval(
                            id = "appr_1",
                            applicationId = "app_ready",
                            approverName = "Admin User",
                            approverDesignation = "Director",
                            decision = "APPROVED",
                            signedDate = "2026-12-12"
                        )
                    ),
                    certificates = emptyList(),
                    versions = emptyList(),
                    auditLogs = emptyList(),
                    analytics = CertificateAnalyticsEngine.compute(listOf(pendingApp, approvedApp), emptyList()),
                    eligibilityResult = null,
                    selectedCertificateForStudio = null,
                    onEvaluateEligibility = {},
                    onSaveTemplate = {},
                    onDeleteTemplate = {},
                    onSubmitApplication = {},
                    onRecordApprovalDecision = { _, _, _, _, _, _ -> },
                    onIssueCertificate = { _, _ -> },
                    onSelectCertificateForStudio = {},
                    onSaveCustomizationVersion = { _, _ -> },
                    onUpdateCertificateStatus = { _, _, _, _ -> },
                    onExportCertificatePdf = { _, _, _ -> },
                    onExportHistoryPdf = {},
                    onOpenQrVerifyCode = {},
                    onBannerMessage = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("certificate_center_screen").assertIsDisplayed()

        // Check Approvals tab gating
        composeRule.onNodeWithTag("cert_tab_3").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("certificate_center_screen").performScrollToNode(hasTestTag("cert_issue_button_app_pend"))
        composeRule.onNodeWithTag("cert_issue_button_app_pend").assertIsNotEnabled()
        composeRule.onNodeWithTag("certificate_center_screen").performScrollToNode(hasTestTag("cert_issue_button_app_ready"))
        composeRule.onNodeWithTag("cert_issue_button_app_ready").assertIsEnabled()

        // Check Apply tab displays recipient input cleanly without Roll field
        composeRule.onNodeWithTag("cert_tab_2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("certificate_center_screen").performScrollToNode(hasTestTag("cert_recipient_name_input"))
        composeRule.onNodeWithTag("cert_recipient_name_input").assertIsDisplayed()
    }
}
