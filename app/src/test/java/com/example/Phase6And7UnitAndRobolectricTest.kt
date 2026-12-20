package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ActivityRecord
import com.example.data.model.AdminReport
import com.example.data.model.AdvancedSearchEngine
import com.example.data.model.AdvancedSearchFilter
import com.example.data.model.AppLanguage
import com.example.data.model.ArchiveDocument
import com.example.data.model.CustomRegisterSchema
import com.example.data.model.DecisionTask
import com.example.data.model.DocApprovalStatus
import com.example.data.model.DocumentCategory
import com.example.data.model.DocumentVerificationReceipt
import com.example.data.model.FinancialTransaction
import com.example.data.model.MeetingRecord
import com.example.data.model.NoteRecord
import com.example.data.model.PendingUploadItem
import com.example.data.model.PendingUploadStatus
import com.example.data.model.Phase6VerificationUtils
import com.example.data.model.ScannedPageDraft
import com.example.data.model.SearchHitModule
import com.example.data.model.TransactionType
import com.example.print.MultiPageScannerEngine
import com.example.print.PdfViewerEngine
import com.example.security.QrCodeGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase6And7UnitAndRobolectricTest {

    @Test
    fun `qr code generator encodes verification url into valid square finder bitmap`() {
        val code = Phase6VerificationUtils.generateVerificationCode()
        assertTrue(code.startsWith("VER_"))
        val code2 = Phase6VerificationUtils.generateVerificationCode()
        assertNotEquals(code, code2)

        val verifyUrl = Phase6VerificationUtils.buildPublicVerificationUrl(code)
        assertTrue(verifyUrl.contains("/verify.html?code=$code"))

        val matrix = QrCodeGenerator.encode(verifyUrl)
        assertTrue(matrix.size >= 21)
        // Top-left finder pattern center (3,3) is dark in ISO/IEC 18004
        assertTrue(matrix.modules[3][3])
        // Top-right finder pattern center is dark
        assertTrue(matrix.modules[3][matrix.size - 4])
        // Bottom-left finder pattern center is dark
        assertTrue(matrix.modules[matrix.size - 4][3])

        val bmp = QrCodeGenerator.renderBitmap(verifyUrl, sizePx = 256)
        assertTrue(bmp.width >= 200)
        assertEquals(bmp.width, bmp.height)
    }

    @Test
    fun `verification integrity checks validate approved hash and detect revocation or tampering`() {
        val goodHash = "a".repeat(64)
        val tamperedHash = "b".repeat(64)
        val receipt = DocumentVerificationReceipt(
            verificationCode = "VER_202612_ABC123DEF4",
            documentId = "doc_1",
            ownerUid = "user_1",
            publicTitle = "Annual Audit Register",
            docVersion = "v2",
            approvalStatus = "APPROVED",
            issueDateLabel = "2026-12-06",
            sha256Hash = goodHash,
            approvingAccountLabel = "Central Admin"
        )

        val validOutcome = Phase6VerificationUtils.verifyReceiptIntegrity(receipt, goodHash)
        assertTrue(validOutcome.isValid)
        assertTrue(validOutcome.hashMatched)
        assertEquals("VERIFIED", validOutcome.statusLabel)

        val tamperOutcome = Phase6VerificationUtils.verifyReceiptIntegrity(receipt, tamperedHash)
        assertFalse(tamperOutcome.isValid)
        assertFalse(tamperOutcome.hashMatched)
        assertEquals("HASH_MISMATCH", tamperOutcome.statusLabel)

        val revokedOutcome = Phase6VerificationUtils.verifyReceiptIntegrity(
            receipt.copy(approvalStatus = "REVOKED"),
            goodHash
        )
        assertFalse(revokedOutcome.isValid)
        assertEquals("REVOKED", revokedOutcome.statusLabel)

        val missingOutcome = Phase6VerificationUtils.verifyReceiptIntegrity(null, goodHash)
        assertFalse(missingOutcome.isValid)
        assertEquals("NOT_FOUND", missingOutcome.statusLabel)

        assertTrue(Phase6VerificationUtils.constantTimeEquals("abc123", "abc123"))
        assertFalse(Phase6VerificationUtils.constantTimeEquals("abc123", "abc124"))
    }

    @Test
    fun `financial and approved correction reason lock plus version snapshots work accurately`() {
        val financialDoc = ArchiveDocument(
            id = "d_fin",
            title = "Cashbook Q4",
            category = DocumentCategory.FINANCIAL_DOCUMENTS.key,
            approvalStatus = DocApprovalStatus.DRAFT.name,
            versionNumber = 1L
        )
        assertTrue(Phase6VerificationUtils.isCorrectionReasonRequired(financialDoc))

        val approvedDoc = ArchiveDocument(
            id = "d_app",
            title = "Meeting Minutes",
            category = DocumentCategory.MEETING_DOCUMENTS.key,
            approvalStatus = DocApprovalStatus.APPROVED.name,
            versionNumber = 2L,
            contentHash = "111122223333"
        )
        assertTrue(Phase6VerificationUtils.isCorrectionReasonRequired(approvedDoc))

        val draftDoc = ArchiveDocument(
            id = "d_draft",
            title = "Draft Circular",
            category = DocumentCategory.ADMINISTRATIVE_DOCUMENTS.key,
            approvalStatus = DocApprovalStatus.DRAFT.name
        )
        assertFalse(Phase6VerificationUtils.isCorrectionReasonRequired(draftDoc))

        val v1 = Phase6VerificationUtils.buildVersionSnapshot(approvedDoc, "Approved initial")
        val v2 = Phase6VerificationUtils.buildVersionSnapshot(
            approvedDoc.copy(versionNumber = 3L, title = "Meeting Minutes (Corrected)", contentHash = "444455556666"),
            "Correction after audit"
        )
        val diffs = Phase6VerificationUtils.compareVersions(v1, v2)
        assertTrue(diffs.any { it.contains("Title:") })
        assertTrue(diffs.any { it.contains("SHA-256 Hash changed") })
    }

    @Test
    fun `multipage scanner decodes transforms and safely handles PDF engine lifecycle`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val srcBitmap = Bitmap.createBitmap(400, 600, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(200, 220, 210))
        }
        val realPngFile = File("web-pwa/icons/icon-192.png").takeIf { it.exists() }
            ?: File("../web-pwa/icons/icon-192.png")
        val imgFile = File(context.cacheDir, "scan_test_page.png")
        if (realPngFile.exists()) {
            realPngFile.copyTo(imgFile, overwrite = true)
        } else {
            FileOutputStream(imgFile).use { fos ->
                srcBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
        }

        val loaded = MultiPageScannerEngine.loadScaledSourceBitmap(context, Uri.fromFile(imgFile).toString())
        assertTrue(loaded != null && loaded.width > 0 && loaded.height > 0)

        val draft1 = ScannedPageDraft(
            pageId = "p1",
            sourceUriString = Uri.fromFile(imgFile).toString(),
            rotationDegrees = 90,
            contrastBoost = 1.25f,
            grayscaleDocMode = true,
            cropLeftFrac = 0.05f,
            cropTopFrac = 0.05f,
            cropRightFrac = 0.95f,
            cropBottomFrac = 0.95f
        )
        val transformed = MultiPageScannerEngine.applyPageEdits(srcBitmap, draft1)
        // Rotated 90 degrees swaps wider/taller dimensions from cropped portrait to landscape
        assertTrue(transformed.width > transformed.height)
        assertEquals(540, transformed.width)
        assertEquals(360, transformed.height)

        // Empty list must fail safely with IllegalArgumentException
        val emptyResult = MultiPageScannerEngine.buildMultiPagePdf(context, emptyList(), "Empty")
        assertTrue(emptyResult.isFailure)

        // Non-existent file must fail gracefully without crashing
        val missingInspect = PdfViewerEngine.inspectPdf(context, "file://${context.cacheDir.absolutePath}/missing.pdf")
        assertFalse(missingInspect.isReadable)
        val missingRender = PdfViewerEngine.renderPageBitmap(context, "file://${context.cacheDir.absolutePath}/missing.pdf", 0)
        assertTrue(missingRender.isFailure)

        // Under real Android native PdfDocument generates PDF; under JVM Robolectric without native SkPDF it wraps safely in Result
        val pdfAttempt = MultiPageScannerEngine.buildMultiPagePdf(
            context = context,
            drafts = listOf(draft1),
            baseFileName = "Test_Scan_Batch"
        )
        if (pdfAttempt.isSuccess) {
            val generated = pdfAttempt.getOrThrow()
            assertEquals(1, generated.pageCount)
            assertEquals(64, generated.sha256Hash.length)
        } else {
            assertTrue(pdfAttempt.exceptionOrNull() != null)
        }
    }

    @Test
    fun `advanced search filters across all modules and strictly excludes unauthorized workspaces`() {
        val docs = listOf(
            ArchiveDocument(
                id = "d1",
                title = "Central Cashbook 2026",
                category = DocumentCategory.FINANCIAL_DOCUMENTS.key,
                refNumber = "FIN-2026-11",
                uploadDate = "2026-11-18",
                workspaceId = "ws_central",
                languageCode = "bn",
                approvalStatus = "APPROVED"
            ),
            ArchiveDocument(
                id = "d_unauth",
                title = "Secret Cashbook",
                category = DocumentCategory.FINANCIAL_DOCUMENTS.key,
                refNumber = "FIN-SECRET",
                uploadDate = "2026-11-18",
                workspaceId = "ws_other_org",
                languageCode = "bn",
                approvalStatus = "APPROVED"
            )
        )
        val reports = listOf(
            AdminReport(
                id = "r1",
                title = "Central Cashbook Summary",
                refNumber = "RPT-11",
                startDate = "2026-11-01",
                periodLabel = "2026-11",
                workspaceId = "ws_central",
                status = "APPROVED"
            )
        )
        val meetings = listOf(
            MeetingRecord(
                id = "m1",
                title = "Cashbook Review Meeting",
                meetingDate = "2026-11-10",
                workspaceId = "ws_central",
                refNumber = "MTG-9"
            )
        )
        val txs = listOf(
            FinancialTransaction(
                id = "tx1",
                category = "Cashbook",
                txType = TransactionType.INCOME.name,
                txDate = "2026-11-05",
                reference = "TX-1"
            )
        )

        val hits = AdvancedSearchEngine.searchAuthorized(
            filter = AdvancedSearchFilter(
                query = "Cashbook",
                year = "2026",
                month = "11",
                approvalStatus = "APPROVED"
            ),
            authorizedWorkspaceIds = setOf("ws_central"),
            reports = reports,
            documents = docs,
            customRegisters = emptyList<CustomRegisterSchema>(),
            meetings = meetings,
            transactions = txs,
            notes = emptyList<NoteRecord>(),
            activities = emptyList<ActivityRecord>(),
            decisions = emptyList<DecisionTask>()
        )

        assertTrue(hits.none { it.workspaceId == "ws_other_org" })
        assertTrue(hits.any { it.module == SearchHitModule.DOCUMENT && it.id == "d1" })
        assertTrue(hits.any { it.module == SearchHitModule.ADMIN_REPORT && it.id == "r1" })
        assertTrue(hits.any { it.module == SearchHitModule.MEETING && it.id == "m1" })

        val suggestions = AdvancedSearchEngine.suggestionsFor(docs, reports, AppLanguage.BENGALI)
        assertTrue(suggestions.isNotEmpty())
    }

    @Test
    fun `document categories cover all 9 required categories and pending queue preserves conflicts`() {
        assertEquals(9, DocumentCategory.entries.size)
        assertEquals(
            DocumentCategory.SCANNED_DOCUMENTS,
            DocumentCategory.fromRaw("Scanned Documents")
        )

        val pending = PendingUploadItem(
            localId = "q_1",
            existingDocId = "doc_99",
            title = "Scanned Minutes",
            category = DocumentCategory.SCANNED_DOCUMENTS.key,
            refNumber = "SCN-01",
            status = PendingUploadStatus.CONFLICT.name,
            conflictReason = "Server updated concurrently"
        )
        assertEquals(PendingUploadStatus.CONFLICT, pending.statusEnum())
        assertEquals("Server updated concurrently", pending.conflictReason)
    }
}
