package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LocalAccountVaultStore
import com.example.data.local.LocalAccountWorkspaceStore
import com.example.data.local.LocalRepositoryDelegate
import com.example.data.model.AppLanguage
import com.example.data.model.NoteRecord
import com.example.data.model.PhoneIdentityEngine
import com.example.data.model.PhonePasswordAccountEngine
import com.example.data.model.ThemePreference
import com.example.data.model.UserProfileSettings
import com.example.data.model.UserRole
import com.example.ui.auth.AuthScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.IcsRegisterTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase11PhoneAuthAndIdentityTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `bangladesh +880 and international phone normalization, bengali digits, masking, and sha256 work accurately`() {
        assertEquals("01712345678", PhoneIdentityEngine.convertBengaliDigitsToAscii("০১৭১২৩৪৫৬৭৮"))

        val bdLocal = PhoneIdentityEngine.normalizeAndValidate("01712-345 678", "+880")
        assertTrue(bdLocal.valid)
        assertEquals("+8801712345678", bdLocal.e164)
        assertEquals("+88017****5678", bdLocal.masked)
        assertEquals(64, bdLocal.phoneHash.length)

        val bdBengali = PhoneIdentityEngine.normalizeAndValidate("০১৮১৯ ২২৩৩৪৪", "+880")
        assertTrue(bdBengali.valid)
        assertEquals("+8801819223344", bdBengali.e164)

        val bdDoubleZero = PhoneIdentityEngine.normalizeAndValidate("+88001911223344", "+880")
        assertTrue(bdDoubleZero.valid)
        assertEquals("+8801911223344", bdDoubleZero.e164)

        val bdShort10 = PhoneIdentityEngine.normalizeAndValidate("1712345678", "+880")
        assertTrue(bdShort10.valid)
        assertEquals("+8801712345678", bdShort10.e164)

        assertFalse(PhoneIdentityEngine.normalizeAndValidate("01212345678", "+880").valid)
        assertFalse(PhoneIdentityEngine.normalizeAndValidate("01712345", "+880").valid)
        assertFalse(PhoneIdentityEngine.normalizeAndValidate("017abcd5678", "+880").valid)

        val uk = PhoneIdentityEngine.normalizeAndValidate("07123456789", "+44")
        assertTrue(uk.valid)
        assertEquals("+447123456789", uk.e164)
        assertNotEquals(bdLocal.phoneHash, uk.phoneHash)
    }

    @Test
    fun `pbkdf2 hashing, signup validation, and double password confirmation rules work accurately`() {
        val salt1 = PhonePasswordAccountEngine.generateSaltHex()
        val salt2 = PhonePasswordAccountEngine.generateSaltHex()
        assertNotEquals(salt1, salt2)

        val hash1 = PhonePasswordAccountEngine.derivePasswordHashHex("SecurePass#2026", salt1)
        assertEquals(64, hash1.length)
        assertTrue(PhonePasswordAccountEngine.verifyPassword("SecurePass#2026", salt1, hash1))
        assertFalse(PhonePasswordAccountEngine.verifyPassword("WrongPass#2026", salt1, hash1))

        assertFalse(PhonePasswordAccountEngine.validatePasswordPair("short", "short").valid)
        assertFalse(PhonePasswordAccountEngine.validatePasswordPair("ValidPass123", "Different123").valid)
        assertTrue(PhonePasswordAccountEngine.validatePasswordPair("ValidPass123", "ValidPass123").valid)

        assertFalse(
            PhonePasswordAccountEngine.validateSignupInputs(
                fullName = "A",
                workspaceName = "Central",
                rawPhone = "01712345678",
                countryDialCode = "+880",
                password = "ValidPass123",
                confirmPassword = "ValidPass123"
            ).valid
        )
        assertTrue(
            PhonePasswordAccountEngine.validateSignupInputs(
                fullName = "Tariqul Islam",
                workspaceName = "Dhaka Metro",
                rawPhone = "০১৭১২৩৪৫৬৭৮",
                countryDialCode = "+880",
                password = "ValidPass123",
                confirmPassword = "ValidPass123"
            ).valid
        )
    }

    @Test
    fun `vault registration blocks duplicate mobile, locks brute-force, never stores plaintext, and isolates workspace`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        File(context.filesDir, "ics_phone_account_vault.json").delete()

        val vault = LocalAccountVaultStore(context)
        val wsStore = LocalAccountWorkspaceStore(context)
        val delegate = LocalRepositoryDelegate(wsStore, vault)

        // Create account with full name, office, mobile, and double password
        val regRes = vault.registerAccount(
            fullName = "Hasan Mahmud",
            workspaceName = "Sylhet Metro",
            role = UserRole.ADMIN,
            rawPhone = "০১৭১২৩৪৫৬৭৮",
            dialCode = "+880",
            password = "MyStrongPassword#99",
            confirmPassword = "MyStrongPassword#99",
            language = AppLanguage.ENGLISH
        )
        assertTrue(regRes.isSuccess)
        val acc = regRes.getOrThrow()
        assertTrue(PhonePasswordAccountEngine.isLocalPhoneUid(acc.uid))
        assertEquals("+88017****5678", acc.phoneMasked)

        // Ensure zero plaintext password or raw E.164 on disk
        val vaultRaw = File(context.filesDir, "ics_phone_account_vault.json").readText()
        assertFalse(vaultRaw.contains("MyStrongPassword#99"))
        assertFalse(vaultRaw.contains("+8801712345678"))

        // Duplicate mobile blocked
        val dupRes = vault.registerAccount(
            fullName = "Duplicate User",
            workspaceName = "Other",
            role = UserRole.EDITOR,
            rawPhone = "+8801712345678",
            dialCode = "+880",
            password = "AnotherPassword#11",
            confirmPassword = "AnotherPassword#11",
            language = AppLanguage.ENGLISH
        )
        assertTrue(dupRes.isFailure)

        // Workspace isolation & CRUD without FirebaseAuth
        delegate.ensureUserProfile(acc.uid, acc.displayName, "", acc.phoneMasked)
        delegate.saveNote(acc.uid, NoteRecord(id = "n_1", title = "Audit Meeting", content = "Verify cash ledger"))
        val loadedNotes = delegate.observeNotes(acc.uid).first()
        assertEquals(1, loadedNotes.size)
        assertEquals("Audit Meeting", loadedNotes.first().title)

        // Brute-force lockout after 5 wrong attempts
        repeat(PhonePasswordAccountEngine.MAX_FAILED_LOGIN_ATTEMPTS) {
            val bad = vault.authenticate("01712345678", "+880", "WrongPass!", AppLanguage.ENGLISH)
            assertTrue(bad.isFailure)
        }
        val blocked = vault.authenticate("01712345678", "+880", "MyStrongPassword#99", AppLanguage.ENGLISH)
        assertTrue(blocked.isFailure)
    }

    @Test
    fun `auth screen shows mobile+password login, signup with name and double password confirmation, and google sign-in without OTP`() {
        var lang = AppLanguage.ENGLISH
        composeRule.setContent {
            IcsRegisterTheme(language = lang) {
                AuthScreen(
                    language = lang,
                    onToggleLanguage = {
                        lang = if (lang == AppLanguage.BENGALI) AppLanguage.ENGLISH else AppLanguage.BENGALI
                    },
                    onAuthSuccess = {},
                    onLocalPhoneAuthSuccess = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Default login mode: mobile + password + country selector + google sign-in below divider
        composeRule.onNodeWithTag("auth_mode_login").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("country_code_selector").performScrollTo().assertTextContains("+880", substring = true)
        composeRule.onNodeWithTag("phone_number_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login_password_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("phone_password_login_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()

        // Switch to Create Account mode -> verify Name, Workspace, Mobile, Password x2
        composeRule.onNodeWithTag("auth_mode_signup").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("signup_full_name_input").performScrollTo().performTextInput("Tariqul Islam")
        composeRule.onNodeWithTag("signup_workspace_input").performScrollTo().performTextInput("Central Office")
        composeRule.onNodeWithTag("phone_number_input").performScrollTo().performTextInput("01712345678")
        composeRule.onNodeWithTag("signup_password_input").performScrollTo().performTextInput("Password123")
        composeRule.onNodeWithTag("signup_confirm_password_input").performScrollTo().performTextInput("Mismatch999")
        composeRule.waitForIdle()

        assertTrue(
            composeRule.onAllNodes(hasText("Passwords do not match", substring = true)).fetchSemanticsNodes().isNotEmpty()
        )

        composeRule.onNodeWithTag("account_recovery_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Duplicate mobile accounts", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("OK").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `settings screen shows mobile+password identity actions and google cloud sync without sms otp controls`() {
        composeRule.setContent {
            IcsRegisterTheme(language = AppLanguage.ENGLISH) {
                SettingsScreen(
                    language = AppLanguage.ENGLISH,
                    themePreference = ThemePreference.LIGHT,
                    profile = UserProfileSettings(
                        userId = "local_ph_1234567890",
                        displayName = "Admin",
                        email = "",
                        phoneMasked = "+88017****5678",
                        phoneHash = "a".repeat(64),
                        phoneVerified = true,
                        authProviders = listOf("phone_password"),
                        role = UserRole.ADMIN.name
                    ),
                    members = emptyList(),
                    auditLogs = emptyList(),
                    loginHistory = emptyList(),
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
                    isLocalPhoneSession = true,
                    onChangePassword = { _, _, _, cb -> cb(Result.success(Unit)) },
                    onUpdatePhoneWithPassword = { _, _, _, cb -> cb(Result.success("+88018****3344")) },
                    onLinkGoogleCloudSync = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_screen")
            .performScrollToNode(hasTestTag("identity_mobile_linking_card"))
        composeRule.onNodeWithTag("identity_mobile_linking_card").assertIsDisplayed()
        composeRule.onNodeWithText("+88017****5678", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("change_password_button").assertIsDisplayed()
        composeRule.onNodeWithTag("update_mobile_button").assertIsDisplayed()
        composeRule.onNodeWithTag("link_google_sync_button").assertIsDisplayed()

        // Confirm obsolete SMS OTP / Phone Auth Provider config UI is absent
        assertTrue(composeRule.onAllNodes(hasTestTag("save_phone_provider_button")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `google search diagnostic formatting and advanced search category matching work properly`() {
        val bnAppCheck = com.example.data.ai.RegisterAiService.formatSearchErrorMessage(
            IllegalStateException("403 App Check token is invalid"),
            languageIsBengali = true
        )
        assertTrue(bnAppCheck.contains("App Check") && bnAppCheck.contains("Google.com"))

        val enNet = com.example.data.ai.RegisterAiService.formatSearchErrorMessage(
            IllegalStateException("Unable to resolve host generativelanguage.googleapis.com"),
            languageIsBengali = false
        )
        assertTrue(enNet.contains("network", ignoreCase = true))

        val doc = com.example.data.model.ArchiveDocument(
            id = "d_pdf_1",
            title = "Yearly Ledger Summary",
            category = "PDF Reports",
            refNumber = "PDF-2026-01",
            uploadDate = "2026-12-08",
            approvalStatus = "APPROVED"
        )
        val hits = com.example.data.model.AdvancedSearchEngine.searchAuthorized(
            filter = com.example.data.model.AdvancedSearchFilter(
                query = "Ledger",
                category = "PDF_REPORTS"
            ),
            authorizedWorkspaceIds = setOf("default"),
            reports = emptyList(),
            documents = listOf(doc),
            customRegisters = emptyList(),
            meetings = emptyList(),
            transactions = emptyList(),
            notes = emptyList(),
            activities = emptyList(),
            decisions = emptyList()
        )
        assertEquals(1, hits.size)
        assertEquals("d_pdf_1", hits.first().id)
    }
}
