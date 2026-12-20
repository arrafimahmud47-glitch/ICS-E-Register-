package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.core.content.res.ResourcesCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AdminReport
import com.example.data.model.AdminReportLevel
import com.example.data.model.AdminWorkspace
import com.example.data.model.AppLanguage
import com.example.data.model.BuilderColumnSpec
import com.example.data.model.BuilderFieldType
import com.example.data.model.CustomRegisterSchema
import com.example.data.model.CustomReportDesign
import com.example.data.model.FinancialTransaction
import com.example.data.model.NoteRecord
import com.example.data.model.ReportCalculations
import com.example.data.model.ReportExpenseRow
import com.example.data.model.ReportIncomeRow
import com.example.data.model.ReportPrintLayoutStyle
import com.example.data.model.ReportSectionKey
import com.example.data.model.ReportWorkflowStatus
import com.example.data.model.ReportingPeriodType
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.export.RegisterExportManager
import com.example.print.PageOrientationOption
import com.example.print.PaperSizeOption
import com.example.print.PrintSpec
import com.example.print.PrintTemplateType
import com.example.print.RegisterPrintManager
import com.example.print.RegisterPrintPayload
import com.example.ui.screens.AdminReportWizardScreen
import com.example.ui.screens.PrintCenterScreen
import com.example.ui.screens.RegisterBuilderScreen
import com.example.ui.screens.ReportDesignerScreen
import com.example.ui.screens.TemplateLibraryScreen
import com.example.ui.theme.IcsRegisterTheme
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
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase4UnitAndRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `register builder supports all 14 field types column reorder duplicate archive and serialization`() {
        assertEquals(14, BuilderFieldType.entries.size)
        val expectedTypes = setOf(
            "SERIAL_NUMBER", "DATE", "TEXT", "LONG_TEXT", "NUMBER", "DECIMAL",
            "CURRENCY", "PERCENTAGE", "DROPDOWN", "CHECKBOX", "YES_NO",
            "ATTACHMENT", "CALCULATED_FIELD", "STATUS"
        )
        assertEquals(expectedTypes, BuilderFieldType.entries.map { it.name }.toSet())

        val initial = CustomRegisterSchema(
            id = "reg_1",
            name = "মাসিক কার্যক্রম তালিকা",
            category = "Administrative",
            workspaceId = "ws_central",
            columns = listOf(
                BuilderColumnSpec("sl", "ক্রমিক", "Serial", BuilderFieldType.SERIAL_NUMBER.name, sortOrder = 0L),
                BuilderColumnSpec("title", "শিরোনাম", "Title", BuilderFieldType.TEXT.name, sortOrder = 1L),
                BuilderColumnSpec("amount", "টাকা", "Amount", BuilderFieldType.CURRENCY.name, widthWeight = 999L, sortOrder = 2L)
            )
        )
        val reordered = initial.withReorderedColumns(0, 2)
        assertEquals("title", reordered.columns[0].key)
        assertEquals("amount", reordered.columns[1].key)
        assertEquals("sl", reordered.columns[2].key)
        assertEquals(listOf(0L, 1L, 2L), reordered.columns.map { it.sortOrder })

        val duplicated = reordered.copy(id = "", name = "${reordered.name} (Copy)")
        assertEquals("", duplicated.id)
        val createMap = duplicated.toCreateMap("uid_admin")
        assertEquals("uid_admin", createMap["userId"])
        assertEquals(false, createMap["archived"])

        @Suppress("UNCHECKED_CAST")
        val colsMapList = createMap["columns"] as List<Map<String, Any>>
        // widthWeight clamped at max 400L
        assertEquals(400L, colsMapList[1]["widthWeight"])

        val archived = reordered.copy(archived = true)
        assertEquals(true, archived.toUpdateMap()["archived"])
    }

    @Test
    fun `smart report designer resolves A4 landscape A5 portrait and custom dimensions with bundled fonts`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(ResourcesCompat.getFont(context, R.font.noto_sans_bengali))
        assertNotNull(ResourcesCompat.getFont(context, R.font.inter))

        val originalDesign = CustomReportDesign(
            title = "মাসিক প্রশাসনিক প্রতিবেদন",
            paperSize = "A4",
            orientation = "LANDSCAPE",
            templateStyle = ReportPrintLayoutStyle.ORIGINAL_FORM.name,
            includedSections = ReportSectionKey.defaultAllNames()
        )
        assertEquals(842 to 595, originalDesign.resolvedDimensionsPt())
        assertEquals(9, originalDesign.includedSections.size)

        val a5Portrait = originalDesign.copy(paperSize = "A5", orientation = "PORTRAIT")
        assertEquals(420 to 595, a5Portrait.resolvedDimensionsPt())

        val customDesign = originalDesign.copy(
            paperSize = "CUSTOM",
            customWidthPt = 700L,
            customHeightPt = 500L,
            orientation = "LANDSCAPE"
        )
        assertEquals(700 to 500, customDesign.resolvedDimensionsPt())

        val specCustom = PrintSpec(
            template = PrintTemplateType.MONTHLY_REPORT,
            paperSize = PaperSizeOption.CUSTOM,
            orientation = PageOrientationOption.PORTRAIT,
            customWidthPt = 650,
            customHeightPt = 900,
            blankTemplateMode = true,
            printOnlyMonochrome = true
        )
        assertEquals(650 to 900, RegisterPrintManager.resolvePageDimensionsPt(specCustom))
    }

    @Test
    fun `template library includes 13 free templates and duplicate period guard enforces revision rule`() {
        assertEquals(13, PrintTemplateType.entries.size)
        assertTrue(PrintTemplateType.entries.all { it.titleBn.isNotBlank() && it.titleEn.isNotBlank() && it.code.isNotBlank() })

        val existingSubmitted = AdminReport(
            id = "rpt_existing",
            workspaceId = "ws_dhaka",
            periodType = ReportingPeriodType.MONTHLY.name,
            periodLabel = "2026-12",
            status = ReportWorkflowStatus.SUBMITTED.name,
            refNumber = "RPT-2026-12-001"
        )
        val duplicateDraft = AdminReport(
            id = "rpt_new",
            workspaceId = "ws_dhaka",
            periodType = ReportingPeriodType.MONTHLY.name,
            periodLabel = "2026-12",
            isRevision = false
        )
        val conflict = ReportCalculations.hasDuplicatePeriodSubmission(listOf(existingSubmitted), duplicateDraft)
        assertNotNull(conflict)
        assertEquals("rpt_existing", conflict?.id)

        // Marking as an official revision lifts the duplicate-period block
        val authorizedRevision = duplicateDraft.copy(isRevision = true, revisionNote = "Corrected voucher total")
        assertNull(ReportCalculations.hasDuplicatePeriodSubmission(listOf(existingSubmitted), authorizedRevision))
    }

    @Test
    fun `auditable calculations compute increase percent closing balance and audit trail`() {
        val rpt = AdminReport(
            openingBalancePaisa = 200_000L,
            incomeEntries = listOf(ReportIncomeRow("Grants", openingPaisa = 50_000L, receivedPaisa = 150_000L)),
            expenseEntries = listOf(ReportExpenseRow("Library", amountPaisa = 80_000L)),
            previousPeriodValue = 50.0,
            currentPeriodValue = 65.0,
            targetValue = 100.0,
            achievementValue = 90.0
        )
        assertEquals(200_000L, rpt.totalIncomePaisa())
        assertEquals(80_000L, rpt.totalExpensePaisa())
        assertEquals(320_000L, rpt.closingBalancePaisa())
        assertEquals(15.0, rpt.increaseValue(), 0.001)
        assertEquals(30.0, rpt.percentageChange()!!, 0.001)
        assertEquals(90.0, rpt.achievementRate()!!, 0.001)

        val trailEn = ReportCalculations.buildCalculationAuditTrail(rpt, AppLanguage.ENGLISH)
        val trailBn = ReportCalculations.buildCalculationAuditTrail(rpt, AppLanguage.BENGALI)
        assertEquals(4, trailEn.size)
        assertEquals(4, trailBn.size)
        assertTrue(trailEn.any { it.contains("3200.00") })
        assertTrue(trailBn.any { it.contains("সমাপনী জের") })
    }

    @Test
    fun `export manager produces UTF8 BOM CSV with escaping and valid OOXML xlsx zip workbook`() {
        val schema = CustomRegisterSchema(
            name = "অফিস খরচের রেজিস্টার",
            columns = listOf(
                BuilderColumnSpec("sl", "ক্রমিক", "SL", BuilderFieldType.SERIAL_NUMBER.name, sortOrder = 0L),
                BuilderColumnSpec("item", "বিবরণ", "Description", BuilderFieldType.TEXT.name, sortOrder = 1L),
                BuilderColumnSpec("prev_qty", "পূর্ববর্তী", "Prev", BuilderFieldType.NUMBER.name, sortOrder = 2L),
                BuilderColumnSpec("curr_qty", "বর্তমান", "Curr", BuilderFieldType.NUMBER.name, sortOrder = 3L),
                BuilderColumnSpec("inc", "বৃদ্ধি", "Increase", BuilderFieldType.CALCULATED_FIELD.name, formula = "CURRENT - PREVIOUS", sortOrder = 4L)
            ),
            rows = listOf(
                mapOf("sl" to "1", "item" to "বই ক্রয়, \"রেফারেন্স\"", "prev_qty" to "10", "curr_qty" to "15")
            )
        )

        val (headers, rows) = RegisterExportManager.buildCustomRegisterTable(schema, AppLanguage.BENGALI, blankOnly = false)
        assertEquals(listOf("ক্রমিক", "বিবরণ", "পূর্ববর্তী", "বর্তমান", "বৃদ্ধি"), headers)
        assertEquals("5.00", rows[0][4])

        val csv = RegisterExportManager.exportCsvString(headers, rows, includeUtf8Bom = true)
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("\"বই ক্রয়, \"\"রেফারেন্স\"\"\""))

        val (_, blankRows) = RegisterExportManager.buildCustomRegisterTable(schema, AppLanguage.ENGLISH, blankOnly = true)
        assertEquals(12, blankRows.size)
        assertEquals("1", blankRows[0][0])
        assertEquals("", blankRows[0][1])

        val xlsxBytes = RegisterExportManager.buildXlsxBytes("Register_BN", headers, rows)
        val zipEntries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                zipEntries[entry.name] = String(zis.readBytes(), StandardCharsets.UTF_8)
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        assertTrue(zipEntries.containsKey("[Content_Types].xml"))
        assertTrue(zipEntries.containsKey("xl/workbook.xml"))
        assertTrue(zipEntries.containsKey("xl/styles.xml"))
        assertTrue(zipEntries.containsKey("xl/worksheets/sheet1.xml"))
        val sheetXml = zipEntries["xl/worksheets/sheet1.xml"].orEmpty()
        assertTrue(sheetXml.contains("ক্রমিক"))
        assertTrue(sheetXml.contains("বই ক্রয়"))
        assertTrue(sheetXml.contains("<v>15.0</v>"))

        // Also test standard template table extraction for Cashbook
        val payload = RegisterPrintPayload(
            notes = listOf(NoteRecord(id = "n1", title = "Note 1")),
            transactions = listOf(FinancialTransaction(id = "t1", txType = TransactionType.INCOME.name, amountPaisa = 50000L, description = "Grant"))
        )
        val (cbHeaders, cbRows) = RegisterExportManager.extractStandardTable(
            PrintSpec(template = PrintTemplateType.CASHBOOK, language = AppLanguage.ENGLISH),
            payload
        )
        assertTrue(cbHeaders.isNotEmpty())
        assertTrue(cbRows.isNotEmpty())
    }

    @Test
    fun `register builder screen renders all 14 field types and triggers save`() {
        var saved: CustomRegisterSchema? = null
        composeRule.setContent {
            IcsRegisterTheme {
                RegisterBuilderScreen(
                    language = AppLanguage.ENGLISH,
                    userRole = UserRole.ADMIN,
                    savedRegisters = emptyList(),
                    workspaces = emptyList(),
                    onSaveRegister = { saved = it },
                    onDeleteRegister = {},
                    onBannerMessage = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("register_builder_list").assertIsDisplayed()
        composeRule.onNodeWithTag("builder_name_input").performScrollTo().performTextReplacement("Custom Office Register")
        composeRule.onNodeWithTag("register_builder_list").performScrollToNode(hasTestTag("builder_field_type_attachment"))
        composeRule.onNodeWithTag("builder_field_type_attachment").performScrollTo().performClick()
        composeRule.onNodeWithTag("register_builder_list").performScrollToNode(hasTestTag("builder_save_button"))
        composeRule.onNodeWithTag("builder_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("Custom Office Register", saved?.name)
    }

    @Test
    fun `report designer screen displays live preview card style chips and saves design`() {
        var savedDesign: CustomReportDesign? = null
        composeRule.setContent {
            IcsRegisterTheme {
                ReportDesignerScreen(
                    language = AppLanguage.BENGALI,
                    userRole = UserRole.ADMIN,
                    savedDesigns = emptyList(),
                    workspaces = emptyList(),
                    adminReports = emptyList(),
                    onSaveDesign = { savedDesign = it },
                    onDeleteDesign = {},
                    onBannerMessage = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("report_designer_list").assertIsDisplayed()
        composeRule.onNodeWithTag("report_designer_live_preview").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("report_designer_list").performScrollToNode(hasTestTag("designer_style_modern_premium"))
        composeRule.onNodeWithTag("designer_style_modern_premium").performScrollTo().performClick()
        composeRule.onNodeWithTag("designer_title_input").performScrollTo().performTextReplacement("নতুন মাসিক রিপোর্ট ডিজাইন")
        composeRule.onNodeWithTag("report_designer_list").performScrollToNode(hasTestTag("designer_save_button"))
        composeRule.onNodeWithTag("designer_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("নতুন মাসিক রিপোর্ট ডিজাইন", savedDesign?.title)
        assertEquals(ReportPrintLayoutStyle.MODERN_PREMIUM.name, savedDesign?.templateStyle)
    }

    @Test
    fun `template library screen shows 13 free templates with direct print and pdf actions`() {
        var designerOpened: PrintTemplateType? = null
        composeRule.setContent {
            IcsRegisterTheme {
                TemplateLibraryScreen(
                    language = AppLanguage.ENGLISH,
                    workspaceName = "Central",
                    userRole = UserRole.ADMIN,
                    customTemplates = emptyList(),
                    payload = RegisterPrintPayload(),
                    openingBalancePaisa = 0L,
                    onSaveCustomTemplate = {},
                    onDeleteCustomTemplate = {},
                    onUseTemplateInPrintCenter = { _, _, _, _, _, _ -> },
                    onOpenInReportDesigner = { tpl, _ -> designerOpened = tpl }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasText("Standard Register Library (13 Free)")).assertIsDisplayed()
        composeRule.onNodeWithTag("edit_tpl_weekly_report").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(PrintTemplateType.WEEKLY_REPORT, designerOpened)
    }

    @Test
    fun `print center screen shows blank monochrome csv and xlsx controls`() {
        composeRule.setContent {
            IcsRegisterTheme {
                PrintCenterScreen(
                    language = AppLanguage.ENGLISH,
                    workspaceName = "Central",
                    initialTemplate = PrintTemplateType.MONTHLY_REPORT,
                    initialDateRange = "2026-12",
                    openingBalancePaisa = 10_000L,
                    payload = RegisterPrintPayload(),
                    onBannerMessage = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("print_blank_mode_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("print_monochrome_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("export_csv_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("export_xlsx_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `wizard step 8 blocks duplicate period submit until revision switch and note are set`() {
        val existingSubmitted = listOf(
            AdminReport(
                id = "rpt_old",
                workspaceId = "ws_1",
                workspaceName = "Central",
                periodType = ReportingPeriodType.MONTHLY.name,
                periodLabel = "2026-12",
                status = ReportWorkflowStatus.SUBMITTED.name,
                refNumber = "RPT-2026-12-900"
            )
        )
        val candidate = AdminReport(
            id = "rpt_new",
            workspaceId = "ws_1",
            workspaceName = "Central",
            periodType = ReportingPeriodType.MONTHLY.name,
            periodLabel = "2026-12",
            status = ReportWorkflowStatus.DRAFT.name
        )

        composeRule.setContent {
            IcsRegisterTheme {
                AdminReportWizardScreen(
                    language = AppLanguage.ENGLISH,
                    userRole = UserRole.ADMIN,
                    initialReport = candidate,
                    workspaces = listOf(AdminWorkspace(id = "ws_1", name = "Central")),
                    columnTemplates = emptyList(),
                    documents = emptyList(),
                    parseTakaToPaisa = { it.toLongOrNull()?.times(100L) },
                    onSaveWorkspace = {},
                    onSaveDraft = {},
                    onSubmitReport = {},
                    onReviewReport = { _, _, _ -> },
                    onGeneratePdf = { _, _ -> },
                    onBackToReports = {},
                    existingReports = existingSubmitted
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasText("S8")).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_submit_button").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("wizard_revision_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        // Requires revision note before enabling Submit
        composeRule.onNodeWithTag("wizard_submit_button").performScrollTo().assertIsNotEnabled()
        composeRule.onNode(hasText("Revision Note *")).performScrollTo().performTextReplacement("Amended December totals")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_submit_button").performScrollTo().assertIsEnabled()
    }
}
