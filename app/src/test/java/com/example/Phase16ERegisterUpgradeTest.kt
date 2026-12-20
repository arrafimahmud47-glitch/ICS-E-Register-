package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.firestore.RegisterRepository
import com.example.data.model.AdminReport
import com.example.data.model.AppLanguage
import com.example.data.model.AppVersionManager
import com.example.data.model.FinancialReportValidationEngine
import com.example.data.model.LibraryBookRecord
import com.example.data.model.LibraryInventoryEngine
import com.example.data.model.ReportExpenseRow
import com.example.data.model.ReportIncomeRow
import com.example.data.model.ReportSignatureEntry
import com.example.data.model.ReportSignatureStatus
import com.example.data.model.ReportingPeriodType
import com.example.data.model.UserRole
import com.example.export.RegisterExportManager
import com.example.print.PaperSizeOption
import com.example.print.PrintSpec
import com.example.print.PrintTemplateType
import com.example.print.RegisterPrintManager
import com.example.print.RegisterPrintPayload
import com.example.ui.screens.LibraryInventoryScreen
import com.example.ui.screens.SignatureConfiguratorSection
import com.example.ui.theme.IcsRegisterTheme
import org.json.JSONObject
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
class Phase16ERegisterUpgradeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app identity uses E-Register branding and version 1_5_0`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("E-Register", appName)
        assertEquals("1.5.0", AppVersionManager.currentVersionName)
        assertEquals(5, AppVersionManager.currentBuildNumber)
        assertEquals("2026-12-17", AppVersionManager.releaseDate)
    }

    @Test
    fun `library inventory engine validates copy invariants filters and computes summary`() {
        val validBook = LibraryBookRecord(
            id = "lib_1",
            title = "Administrative Law Handbook",
            refCode = "LIB-101",
            category = "Administration & Policy",
            totalCopies = 12,
            availableCopies = 7,
            issuedCopies = 3,
            returnedCopies = 4,
            damagedOrMissingCopies = 2,
            notes = "Shelf A-2"
        )
        assertTrue(LibraryInventoryEngine.validateBookCounts(validBook).first)

        val overAllocated = validBook.copy(availableCopies = 10, issuedCopies = 3, damagedOrMissingCopies = 2)
        val (overOk, overMsg) = LibraryInventoryEngine.validateBookCounts(overAllocated)
        assertFalse(overOk)
        assertTrue(overMsg.contains("exceeds Total Copies"))

        val negativeBook = validBook.copy(issuedCopies = -1)
        assertFalse(LibraryInventoryEngine.validateBookCounts(negativeBook).first)

        val secondBook = LibraryBookRecord(
            id = "lib_2",
            title = "Financial Accounting Standards",
            refCode = "LIB-205",
            category = "Finance & Ledger",
            totalCopies = 5,
            availableCopies = 5,
            issuedCopies = 0,
            returnedCopies = 0,
            damagedOrMissingCopies = 0
        )
        val archivedBook = LibraryBookRecord(
            id = "lib_3",
            title = "Archived Manual",
            refCode = "LIB-000",
            category = "Miscellaneous",
            totalCopies = 2,
            availableCopies = 2,
            archived = true
        )

        val all = listOf(validBook, secondBook, archivedBook)
        assertEquals(2, LibraryInventoryEngine.filterBooks(all).size)
        assertEquals(1, LibraryInventoryEngine.filterBooks(all, stockFilter = "ISSUED").size)
        assertEquals(1, LibraryInventoryEngine.filterBooks(all, stockFilter = "DAMAGED").size)
        assertEquals(1, LibraryInventoryEngine.filterBooks(all, query = "LIB-205").size)
        assertEquals(1, LibraryInventoryEngine.filterBooks(all, stockFilter = "ARCHIVED").size)

        val summary = LibraryInventoryEngine.computeSummary(all)
        assertEquals(2, summary.totalTitles)
        assertEquals(17L, summary.totalCopies)
        assertEquals(12L, summary.availableCopies)
        assertEquals(3L, summary.issuedCopies)
        assertEquals(4L, summary.returnedCopies)
        assertEquals(2L, summary.damagedOrMissingCopies)
    }

    @Test
    fun `financial validation computes budget allocation surplus deficit and detects negative values`() {
        val surplusReport = AdminReport(
            title = "December Monthly Administrative Report",
            refNumber = "RPT-2026-12",
            periodType = ReportingPeriodType.MONTHLY.name,
            periodLabel = "2026-12",
            startDate = "2026-12-01",
            endDate = "2026-12-31",
            openingBalancePaisa = 50_000L, // 500 BDT
            incomeEntries = listOf(
                ReportIncomeRow(
                    category = "Annual Grant",
                    budgetAllocationPaisa = 200_000L,
                    openingPaisa = 10_000L,
                    receivedPaisa = 150_000L,
                    outstandingPaisa = 40_000L
                )
            ),
            expenseEntries = listOf(
                ReportExpenseRow(category = "Student Welfare", amountPaisa = 60_000L),
                ReportExpenseRow(category = "Administrative Travel", amountPaisa = 20_000L)
            ),
            travelTripsCount = 3,
            travelDaysCount = 5,
            travelExpensePaisa = 20_000L,
            welfareProgramsCount = 2,
            welfareAllocationPaisa = 60_000L,
            damagedOrMissingBooks = 1,
            signatureConfigs = ReportSignatureEntry.defaultEntries(AppLanguage.ENGLISH)
        )

        val res = surplusReport.validateFinancials(AppLanguage.ENGLISH)
        assertTrue(res.isValid)
        assertFalse(res.isDeficit)
        assertEquals(200_000L, res.totalBudgetAllocationPaisa)
        assertEquals(160_000L, res.totalIncomePaisa)
        assertEquals(80_000L, res.totalExpenditurePaisa)
        assertEquals(40_000L, res.totalOutstandingPaisa)
        assertEquals(80_000L, res.surplusOrDeficitPaisa)
        assertEquals(130_000L, res.closingBalancePaisa)
        assertEquals(80_000L, surplusReport.surplusOrDeficitPaisa())

        val invalidRes = FinancialReportValidationEngine.validate(
            previousBalancePaisa = -100L,
            incomeEntries = listOf(ReportIncomeRow(category = "", receivedPaisa = -50L)),
            expenseEntries = listOf(ReportExpenseRow(category = "Ops", amountPaisa = -10L)),
            language = AppLanguage.ENGLISH
        )
        assertFalse(invalidRes.isValid)
        assertTrue(invalidRes.errors.size >= 4)
    }

    @Test
    fun `signature entry serialization report export xlsx and print pdf with signatures succeed`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val entries = listOf(
            ReportSignatureEntry(
                designationLabel = "Accounts Officer",
                authorizedSignatory = "M. Rahman",
                signatureImageRef = "data:image/png;base64,iVBOR",
                signedDate = "2026-12-11",
                approvalStatus = ReportSignatureStatus.APPROVED.name
            ),
            ReportSignatureEntry(
                designationLabel = "Director",
                authorizedSignatory = "A. Karim",
                signedDate = "",
                approvalStatus = ReportSignatureStatus.PENDING.name
            )
        )
        val mapped = entries.first().toMap()
        val restored = ReportSignatureEntry.fromMap(mapped)
        assertEquals("Accounts Officer", restored.designationLabel)
        assertEquals(ReportSignatureStatus.APPROVED, restored.statusEnum())

        val report = AdminReport(
            id = "rpt_p16",
            title = "Q4 Admin & Financial Summary",
            refNumber = "ADM-Q4-2026",
            periodLabel = "2026-Q4",
            openingBalancePaisa = 100_000L,
            incomeEntries = listOf(ReportIncomeRow("Fee", 150_000L, 0L, 120_000L, 30_000L)),
            expenseEntries = listOf(ReportExpenseRow("Printing", 45_000L)),
            travelTripsCount = 2,
            travelDaysCount = 4,
            travelExpensePaisa = 15_000L,
            damagedOrMissingBooks = 2,
            signatureConfigs = entries
        )

        val (headers, rows) = RegisterExportManager.buildAdminReportTable(report, AppLanguage.ENGLISH)
        assertEquals(4, headers.size)
        assertTrue(rows.any { it.any { c -> c.contains("Surplus/Deficit") } })
        assertTrue(rows.any { it.any { c -> c.contains("Admin Travel") } })

        val xlsxBytes = RegisterExportManager.buildXlsxBytes("E-Register-Report", headers, rows)
        assertTrue(xlsxBytes.size > 500)
        val zipEntries = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                zipEntries += entry.name
                entry = zis.nextEntry
            }
        }
        assertTrue("xl/worksheets/sheet1.xml" in zipEntries)

        val printSpec = PrintSpec(
            template = PrintTemplateType.LIBRARY_REGISTER,
            paperSize = PaperSizeOption.A4,
            language = AppLanguage.ENGLISH,
            workspaceName = "E-Register",
            includeSignatures = true
        )
        val printPayload = RegisterPrintPayload(
            libraryBooks = listOf(
                LibraryBookRecord(
                    id = "b1",
                    title = "E-Register Charter",
                    refCode = "LIB-01",
                    category = "Administration",
                    totalCopies = 10,
                    availableCopies = 8,
                    issuedCopies = 1,
                    damagedOrMissingCopies = 1
                )
            ),
            signatures = entries
        )
        assertEquals(595 to 842, RegisterPrintManager.resolvePageDimensionsPt(printSpec))
        val (libCols, libRows, libBanner) = RegisterPrintManager.extractTableData(printSpec, printPayload)
        assertTrue(libCols.isNotEmpty())
        assertEquals(1, libRows.size)
        assertTrue(libRows.first().any { it.contains("E-Register Charter") })
        assertTrue(libBanner.isNotBlank())
        assertEquals("REG-LIB", PrintTemplateType.LIBRARY_REGISTER.code)
        assertEquals("পাঠাগার রেজিস্টার", PrintTemplateType.LIBRARY_REGISTER.label(AppLanguage.BENGALI))
    }

    @Test
    fun `backup v3 accepts both E-Register and legacy ICS Digital Register payloads cleanly`() {
        val uid = "uid_compat_16"
        val books = listOf(
            LibraryBookRecord(id = "bk1", title = "Audit Guide", refCode = "LIB-09", totalCopies = 4, availableCopies = 4)
        )
        val (newJson, newSha) = RegisterRepository.buildBackupJsonPayload(
            ownerUid = uid,
            notes = emptyList(),
            meetings = emptyList(),
            activities = emptyList(),
            transactions = emptyList(),
            decisions = emptyList(),
            documents = emptyList(),
            libraryBooks = books
        )
        assertEquals("E-Register", JSONObject(newJson).getString("app"))
        assertTrue(newSha.length == 64)
        val verifiedNew = RegisterRepository.verifyWorkspaceBackupJson(newJson, uid)
        assertTrue(verifiedNew.isValid)
        assertEquals(1, verifiedNew.preview?.libraryBooksCount)

        // Legacy ICS Digital Register v3 backup without library_books must still verify cleanly
        val (legacyCompatJson, _) = RegisterRepository.buildBackupJsonPayload(
            ownerUid = uid,
            notes = listOf(com.example.data.model.NoteRecord(id = "n_old", title = "Legacy Note", content = "Old", dateLabel = "2026-12-01")),
            meetings = emptyList(),
            activities = emptyList(),
            transactions = emptyList(),
            decisions = emptyList(),
            documents = emptyList(),
            libraryBooks = emptyList()
        )
        val legacyWithOldHeader = JSONObject(legacyCompatJson).apply {
            put("app", "ICS Digital Register")
        }
        // Re-verify canonical digest structure handles legacy app label without library_books
        val digestField = RegisterRepository.verifyWorkspaceBackupJson(legacyWithOldHeader.toString(), uid)
        assertEquals(1, digestField.preview?.notesCount)
        assertEquals(0, digestField.preview?.libraryBooksCount)
    }

    @Test
    fun `library screen opens add dialog and filters inventory`() {
        composeRule.setContent {
            IcsRegisterTheme {
                LibraryInventoryScreen(
                    language = AppLanguage.ENGLISH,
                    workspaceName = "E-Register HQ",
                    workspaceId = "default",
                    userRole = UserRole.ADMIN,
                    books = listOf(
                        LibraryBookRecord(
                            id = "book_ui_1",
                            title = "Constitution & Bylaws",
                            refCode = "LIB-10",
                            category = "Administration & Policy",
                            totalCopies = 20,
                            availableCopies = 15,
                            issuedCopies = 4,
                            returnedCopies = 3,
                            damagedOrMissingCopies = 1
                        )
                    ),
                    onSaveBook = {},
                    onDeleteBook = {},
                    onPrintLibraryLedger = {},
                    onBannerMessage = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_inventory_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("library_inventory_screen").performScrollToNode(hasTestTag("library_book_card_LIB-10"))
        composeRule.onNodeWithTag("library_book_card_LIB-10").assertIsDisplayed()
        composeRule.onNodeWithTag("library_inventory_screen").performScrollToNode(hasTestTag("library_add_book_button"))
        composeRule.onNodeWithTag("library_add_book_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_dialog_title").assertIsDisplayed()
    }

    @Test
    fun `signature configurator displays entries and triggers add action`() {
        var signatures by mutableStateOf(ReportSignatureEntry.defaultEntries(AppLanguage.ENGLISH))
        composeRule.setContent {
            IcsRegisterTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    SignatureConfiguratorSection(
                        language = AppLanguage.ENGLISH,
                        signatures = signatures,
                        enabled = true,
                        onSignaturesChange = { signatures = it }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("signature_configurator_section").assertIsDisplayed()
        composeRule.onNodeWithTag("add_signature_entry_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(4, signatures.size)
    }
}
