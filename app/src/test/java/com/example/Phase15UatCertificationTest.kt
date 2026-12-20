package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.firestore.RegisterRepository
import com.example.data.local.LocalAccountVaultStore
import com.example.data.local.LocalAccountWorkspaceStore
import com.example.data.local.LocalRepositoryDelegate
import com.example.data.model.AppLanguage
import com.example.data.model.BackupFormat
import com.example.data.model.BackupRecord
import com.example.data.model.BackupRetentionPolicy
import com.example.data.model.BackupType
import com.example.data.model.FinancialTransaction
import com.example.data.model.NoteRecord
import com.example.data.model.NotificationDeduplicator
import com.example.data.model.AppNotification
import com.example.data.model.NotificationCategory
import com.example.data.model.PhoneIdentityEngine
import com.example.data.model.PhoneOtpGuardSnapshot
import com.example.data.model.RetentionPolicyEngine
import com.example.data.model.TransactionType
import com.example.data.model.UserProfileSettings
import com.example.data.model.UserRole
import com.example.export.RegisterExportManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase15UatCertificationTest {

    @Test
    fun `uat-01 registration, role downgrade guard, password change, mobile update, and full account deletion`() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val vaultFile = File(ctx.filesDir, "ics_phone_account_vault.json")
        if (vaultFile.exists()) vaultFile.delete()

        val vault = LocalAccountVaultStore(ctx)
        val workspaceStore = LocalAccountWorkspaceStore(ctx)
        val delegate = LocalRepositoryDelegate(workspaceStore, vault)

        // 1. Mismatched double password confirmation rejected
        val mismatchRes = vault.registerAccount(
            fullName = "UAT Officer",
            workspaceName = "Dhaka Metro",
            role = UserRole.ADMIN,
            rawPhone = "01799887766",
            dialCode = "+880",
            password = "StrongPass#123",
            confirmPassword = "DifferentPass#123",
            language = AppLanguage.ENGLISH
        )
        assertTrue(mismatchRes.isFailure)

        // 2. Public registration attempting SUPER_ADMIN is safely downgraded to ADMIN
        val signupRes = vault.registerAccount(
            fullName = "UAT Officer",
            workspaceName = "Dhaka Metro",
            role = UserRole.SUPER_ADMIN,
            rawPhone = "01799887766",
            dialCode = "+880",
            password = "StrongPass#123",
            confirmPassword = "StrongPass#123",
            language = AppLanguage.ENGLISH
        )
        assertTrue(signupRes.isSuccess)
        val account = signupRes.getOrThrow()
        assertEquals(UserRole.ADMIN.name, account.role)

        // 3. Seed workspace note & profile, verify login
        delegate.ensureUserProfile(account.uid, account.displayName, "", account.phoneMasked)
        delegate.saveNote(
            uid = account.uid,
            note = NoteRecord(title = "UAT Meeting Draft", content = "Verify offline sync & export", dateLabel = "2026-12-11")
        )
        assertEquals(1, delegate.observeNotes(account.uid).first().size)

        val authRes = vault.authenticate("01799887766", "+880", "StrongPass#123", AppLanguage.ENGLISH)
        assertTrue(authRes.isSuccess)

        // 4. Password change & re-login verification
        val pwChangeRes = vault.changePassword(
            uid = account.uid,
            currentPassword = "StrongPass#123",
            newPassword = "UpdatedPass#456",
            confirmNewPassword = "UpdatedPass#456",
            language = AppLanguage.ENGLISH
        )
        assertTrue(pwChangeRes.isSuccess)
        assertTrue(vault.authenticate("01799887766", "+880", "StrongPass#123", AppLanguage.ENGLISH).isFailure)
        assertTrue(vault.authenticate("01799887766", "+880", "UpdatedPass#456", AppLanguage.ENGLISH).isSuccess)

        // 5. Mobile number update
        val phoneUpdateRes = vault.updateAccountPhone(
            uid = account.uid,
            currentPassword = "UpdatedPass#456",
            newRawPhone = "01811223344",
            newDialCode = "+880",
            language = AppLanguage.ENGLISH
        )
        assertTrue(phoneUpdateRes.isSuccess)
        assertTrue(vault.authenticate("01811223344", "+880", "UpdatedPass#456", AppLanguage.ENGLISH).isSuccess)

        // 6. Full account data export & complete local account deletion
        val delRes = delegate.deleteFullAccountAndData(account.uid)
        assertTrue(delRes.isSuccess)
        assertNull(vault.findByUid(account.uid))
        assertTrue(delegate.observeNotes(account.uid).first().isEmpty())
    }

    @Test
    fun `uat-02 otp guard enforces 60s cooldown, 5-send rate cap, and 300s expiry cleanly`() {
        val t0 = 1_700_000_000_000L
        var guard = PhoneOtpGuardSnapshot()

        // First dispatch allowed
        assertTrue(PhoneIdentityEngine.evaluateSendRateLimit(guard, t0).allowed)
        guard = PhoneIdentityEngine.recordOtpDispatched(guard, t0)

        // Immediate resend within 60s blocked
        val tooSoon = PhoneIdentityEngine.evaluateSendRateLimit(guard, t0 + 15_000L)
        assertFalse(tooSoon.allowed)
        assertTrue(tooSoon.retryAfterSeconds in 44..46)

        // OTP valid at +60s, expired after +301s
        assertFalse(PhoneIdentityEngine.isOtpExpired(guard, t0 + 60_000L))
        assertTrue(PhoneIdentityEngine.isOtpExpired(guard, t0 + 301_000L))

        // Exhaust 5 sends inside 15-minute window
        var curTs = t0
        repeat(4) {
            curTs += 65_000L
            assertTrue(PhoneIdentityEngine.evaluateSendRateLimit(guard, curTs).allowed)
            guard = PhoneIdentityEngine.recordOtpDispatched(guard, curTs)
        }
        val limitBlocked = PhoneIdentityEngine.evaluateSendRateLimit(guard, curTs + 70_000L)
        assertFalse(limitBlocked.allowed)
    }

    @Test
    fun `uat-03 role permissions, sanitized json backup export, retention guard, and xlsx export`() {
        // 4-Tier RBAC verification
        assertTrue(UserRole.SUPER_ADMIN.canManageSystemConfig())
        assertFalse(UserRole.ADMIN.canManageSystemConfig())
        assertTrue(UserRole.ADMIN.canManageSettings())
        assertFalse(UserRole.EDITOR.canManageSettings())
        assertTrue(UserRole.EDITOR.canEdit())
        assertFalse(UserRole.VIEWER.canEdit())

        // Sanitized JSON v3 backup verification (no sensitive fields)
        val profile = UserProfileSettings(
            userId = "uid_uat_1",
            displayName = "UAT Admin",
            workspaceName = "Central",
            role = UserRole.ADMIN.name,
            phoneMasked = "+88017****7766",
            phoneHash = "a".repeat(64)
        )
        val (jsonText, sha256) = RegisterRepository.buildBackupJsonPayload(
            ownerUid = "uid_uat_1",
            notes = listOf(NoteRecord(id = "n1", title = "Budget Brief", content = "Approved items", dateLabel = "2026-12-11")),
            meetings = emptyList(),
            activities = emptyList(),
            transactions = listOf(
                FinancialTransaction(
                    id = "tx1",
                    txType = TransactionType.INCOME.name,
                    txDate = "2026-12-11",
                    reference = "VCH-01",
                    category = "Grant",
                    amountPaisa = 50000L
                )
            ),
            decisions = emptyList(),
            documents = emptyList(),
            customRegisters = emptyList(),
            reportDesigns = emptyList(),
            adminWorkspaces = emptyList(),
            adminReports = emptyList(),
            columnTemplates = emptyList(),
            registerTemplates = emptyList(),
            members = emptyList(),
            profile = profile
        )
        assertEquals(64, sha256.length)
        assertFalse(jsonText.contains("passwordHash"))
        assertFalse(jsonText.contains("saltHex"))
        val parsed = JSONObject(jsonText)
        assertEquals(3, parsed.getInt("version"))

        // Retention invariant preserves latest verified RECOVERY_POINT
        val nowMs = 1_800_000_000_000L
        val backups = listOf(
            BackupRecord(id = "rp_latest", backupType = BackupType.RECOVERY_POINT.name, format = BackupFormat.JSON.name, status = "VERIFIED", createdAt = com.google.firebase.Timestamp(java.util.Date(nowMs - 40L * 86400000L))),
            BackupRecord(id = "man_1", backupType = BackupType.MANUAL.name, format = BackupFormat.JSON.name, status = "VERIFIED", createdAt = com.google.firebase.Timestamp(java.util.Date(nowMs - 1_000L))),
            BackupRecord(id = "man_2", backupType = BackupType.MANUAL.name, format = BackupFormat.JSON.name, status = "VERIFIED", createdAt = com.google.firebase.Timestamp(java.util.Date(nowMs - 2_000L))),
            BackupRecord(id = "man_3", backupType = BackupType.MANUAL.name, format = BackupFormat.JSON.name, status = "VERIFIED", createdAt = com.google.firebase.Timestamp(java.util.Date(nowMs - 3_000L)))
        )
        val obsolete = RetentionPolicyEngine.selectObsoleteBackups(
            records = backups,
            policy = BackupRetentionPolicy(dailyCount = 1, weeklyCount = 1, monthlyCount = 1),
            nowMillis = nowMs
        ).map { it.id }
        assertFalse(obsolete.contains("rp_latest"))
        assertFalse(obsolete.contains("man_1"))

        // XLSX OOXML & CSV UTF-8 BOM generation verification
        val xlsxBytes = RegisterExportManager.buildXlsxBytes(
            sheetName = "UAT Report",
            headers = listOf("Ref", "Title", "Amount"),
            rows = listOf(listOf("R-01", "Annual Summary", "500.00"))
        )
        assertTrue(xlsxBytes.size > 200)
        val zipEntries = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                zipEntries += entry.name
                entry = zis.nextEntry
            }
        }
        assertTrue(zipEntries.contains("[Content_Types].xml"))
        assertTrue(zipEntries.contains("xl/worksheets/sheet1.xml"))

        val csv = RegisterExportManager.exportCsvString(listOf("Title", "Note"), listOf(listOf("Budget, 2026", "OK")))
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("\"Budget, 2026\""))

        // Notification deduplication
        val existingNotifs = listOf(
            AppNotification(id = "1", title = "Backup Verified", body = "ok [bkp_1]", category = NotificationCategory.BACKUP.name, read = false)
        )
        assertFalse(NotificationDeduplicator.shouldEmit(existingNotifs, dedupKey = "bkp_1", title = "Backup Verified", category = NotificationCategory.BACKUP))
        assertNotNull(existingNotifs.firstOrNull())
    }
}
