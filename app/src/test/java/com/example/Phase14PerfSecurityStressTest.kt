package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LocalAccountVaultStore
import com.example.data.model.AdvancedSearchEngine
import com.example.data.model.AdvancedSearchFilter
import com.example.data.model.AppLanguage
import com.example.data.model.ArchiveDocument
import com.example.data.model.NoteRecord
import com.example.data.model.PhonePasswordAccountEngine
import com.example.data.model.UserRole
import com.example.security.AppHealthMonitor
import com.example.security.SecurityRedactor
import com.google.firebase.Timestamp
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase14PerfSecurityStressTest {

    @Test
    fun `dead drawable assets removed and active drawables remain bounded`() {
        val drawableDir = if (File("app/src/main/res/drawable").exists()) {
            File("app/src/main/res/drawable")
        } else {
            File("src/main/res/drawable")
        }
        assertFalse(File(drawableDir, "ic_register_symbol_1796375798318.jpg").exists())
        assertFalse(File(drawableDir, "img_register_banner_1796375798636.jpg").exists())
        assertTrue(File(drawableDir, "ic_ics_brand_symbol.png").exists())
    }

    @Test
    fun `security redactor masks emails phones bearer tokens api keys and secrets`() {
        assertEquals("a***@ics.example.org", SecurityRedactor.maskEmail("arrafi@ics.example.org"))
        assertEquals("***5678", SecurityRedactor.maskPhone("+8801712345678"))
        assertEquals("local_***abcd", SecurityRedactor.maskUid("local_ph_1234567890abcd"))

        val raw = "Login failure for arrafi@ics.example.org (+8801712345678) token=tok_secret_99 Bearer abcdefgh12345678 password=MySecret#1 AIzaSyDummyTestKey1234567890123456"
        val clean = SecurityRedactor.redact(raw)

        assertFalse(clean.contains("arrafi@ics.example.org"))
        assertFalse(clean.contains("+8801712345678"))
        assertFalse(clean.contains("tok_secret_99"))
        assertFalse(clean.contains("abcdefgh12345678"))
        assertFalse(clean.contains("MySecret#1"))
        assertFalse(clean.contains("AIzaSyDummyTestKey"))
        assertTrue(clean.contains("a***@ics.example.org"))
        assertTrue(clean.contains("[REDACTED]"))
        assertTrue(clean.contains("[REDACTED_KEY]"))
    }

    @Test
    fun `health monitor buffers bounded redacted events and retries transient failures cleanly`() = runBlocking {
        AppHealthMonitor.clear()
        AppHealthMonitor.recordEvent("Firestore", "ERROR", "Auth failed for user@domain.com password=secret_pw")
        val events = AppHealthMonitor.snapshotEvents()
        assertEquals(1, events.size)
        assertFalse(events.first().message.contains("user@domain.com"))
        assertFalse(events.first().message.contains("secret_pw"))

        var attempts = 0
        val value = AppHealthMonitor.withRetry(module = "TestSync", maxAttempts = 3, initialDelayMs = 10L) {
            attempts += 1
            if (attempts < 2) throw IllegalStateException("transient timeout")
            "ok"
        }
        assertEquals("ok", value)
        assertEquals(2, attempts)
        assertEquals(1, AppHealthMonitor.snapshot.value.retrySuccessCount)
    }

    @Test
    fun `load and stress test handles 500 records search and pagination within performance target`() {
        val now = Timestamp(Date())
        val docs = (0 until 500).map { i ->
            ArchiveDocument(
                id = "doc_$i",
                workspaceId = if (i % 2 == 0) "ws_allowed" else "ws_restricted",
                title = "Monthly Voucher Register #$i",
                category = "FINANCIAL_DOCUMENTS",
                refNumber = "REF-$i",
                uploadDate = "2026-12-10",
                languageCode = "bn",
                approvalStatus = if (i % 4 == 0) "APPROVED" else "DRAFT",
                archived = false,
                createdAt = now,
                updatedAt = now
            )
        }
        val notes = (0 until 500).map { i ->
            NoteRecord(
                id = "note_$i",
                title = "Committee Brief #$i",
                content = "Financial voucher reconciliation item $i",
                category = "Administration",
                dateLabel = "2026-12-10",
                createdAt = now,
                updatedAt = now
            )
        }

        val t0 = System.nanoTime()
        val hits = AdvancedSearchEngine.searchAuthorized(
            filter = AdvancedSearchFilter(
                query = "Voucher",
                year = "2026",
                month = "12",
                approvalStatus = "APPROVED"
            ),
            authorizedWorkspaceIds = setOf("ws_allowed"),
            reports = emptyList(),
            documents = docs,
            customRegisters = emptyList(),
            meetings = emptyList(),
            transactions = emptyList(),
            notes = notes,
            activities = emptyList(),
            decisions = emptyList()
        )
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000L

        assertTrue(hits.isNotEmpty())
        assertTrue(hits.none { it.workspaceId == "ws_restricted" })
        assertTrue("Search across 1,000 records took ${elapsedMs}ms", elapsedMs < 500L)
    }

    @Test
    fun `concurrent vault stress test prevents duplicate account creation and enforces brute force lockout`() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val vaultFile = File(ctx.filesDir, "ics_phone_account_vault.json")
        if (vaultFile.exists()) vaultFile.delete()

        val vault = LocalAccountVaultStore(ctx)
        val concurrentSignups = (0 until 4).map { idx ->
            async {
                vault.registerAccount(
                    fullName = "Concurrent Operator $idx",
                    workspaceName = "Dhaka Unit",
                    role = UserRole.ADMIN,
                    rawPhone = "01711223344",
                    dialCode = "+880",
                    password = "StrongPass#${idx}00",
                    confirmPassword = "StrongPass#${idx}00",
                    language = AppLanguage.ENGLISH
                )
            }
        }.awaitAll()

        assertEquals(1, concurrentSignups.count { it.isSuccess })
        assertEquals(3, concurrentSignups.count { it.isFailure })

        repeat(PhonePasswordAccountEngine.MAX_FAILED_LOGIN_ATTEMPTS) {
            val res = vault.authenticate("01711223344", "+880", "WrongPass#999", AppLanguage.ENGLISH)
            assertTrue(res.isFailure)
        }
        val lockedLogin = vault.authenticate("01711223344", "+880", "StrongPass#000", AppLanguage.ENGLISH)
        assertTrue(lockedLogin.isFailure)
    }
}
