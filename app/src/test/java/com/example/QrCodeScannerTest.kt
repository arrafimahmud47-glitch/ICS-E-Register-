package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.model.AppLanguage
import com.example.data.model.ThemePreference
import com.example.data.model.UserProfileSettings
import com.example.data.model.UserRole
import com.example.security.QrBitmapAndFrameDecoder
import com.example.security.QrCodeGenerator
import com.example.security.QrContentKind
import com.example.security.QrPayloadParser
import com.example.ui.screens.QrCodeScannerScreen
import com.example.ui.screens.SettingsScreen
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QrCodeScannerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `parses escaped Wi-Fi QR payloads and open networks accurately`() {
        val wpaQr = """WIFI:T:WPA;S:ICS_Office\;Main;P:Pass\:word\\2026;H:true;;"""
        val parsed = QrPayloadParser.parse(wpaQr)

        assertEquals(QrContentKind.WIFI, parsed.kind)
        assertNotNull(parsed.wifi)
        assertEquals("ICS_Office;Main", parsed.wifi?.ssid)
        assertEquals("Pass:word\\2026", parsed.wifi?.password)
        assertEquals("WPA/WPA2", parsed.wifi?.securityType)
        assertTrue(parsed.wifi?.isHidden == true)
        assertFalse(parsed.wifi?.isOpenNetwork == true)

        val openQr = "WIFI:S:CampusGuest;T:nopass;;"
        val openParsed = QrPayloadParser.parse(openQr)
        assertEquals(QrContentKind.WIFI, openParsed.kind)
        assertEquals("CampusGuest", openParsed.wifi?.ssid)
        assertTrue(openParsed.wifi?.isOpenNetwork == true)
        assertEquals("", openParsed.wifi?.password)
    }

    @Test
    fun `parses website URLs, E-Register verify codes, and blocks unsafe schemes`() {
        val siteQr = "https://e-register.example.org/notices/annual-2026"
        val siteParsed = QrPayloadParser.parse(siteQr)
        assertEquals(QrContentKind.WEBSITE_URL, siteParsed.kind)
        assertEquals("e-register.example.org", siteParsed.urlDetails?.host)
        assertTrue(siteParsed.urlDetails?.isHttps == true)
        assertTrue(QrPayloadParser.isSafeOpenableUrl(siteQr))
        assertNull(siteParsed.verificationCode)

        val verifyQr = "https://ics-e-register.web.app/verify.html?code=VER_202612_ABC9"
        val verifyParsed = QrPayloadParser.parse(verifyQr)
        assertEquals(QrContentKind.EREGISTER_VERIFY, verifyParsed.kind)
        assertEquals("VER_202612_ABC9", verifyParsed.verificationCode)
        assertEquals("ics-e-register.web.app", verifyParsed.urlDetails?.host)

        val certCodeOnly = QrPayloadParser.parse("cert_2026_7788")
        assertEquals(QrContentKind.EREGISTER_VERIFY, certCodeOnly.kind)
        assertEquals("CERT_2026_7788", certCodeOnly.verificationCode)

        val unsafe = QrPayloadParser.parse("javascript:alert(1)")
        assertEquals(QrContentKind.PLAIN_TEXT, unsafe.kind)
        assertFalse(QrPayloadParser.isSafeOpenableUrl("javascript:alert(1)"))
        assertFalse(QrPayloadParser.isSafeOpenableUrl("file:///etc/passwd"))
    }

    @Test
    fun `real QR bitmap encoding and ZXing decoding round-trips Wi-Fi and website QR codes`() {
        val wifiPayload = "WIFI:T:WPA;S:RegisterRoomWiFi;P:Admin@2026;H:false;;"
        val wifiBitmap = QrCodeGenerator.renderBitmap(wifiPayload, sizePx = 420)
        val decodedWifi = QrBitmapAndFrameDecoder.decodeBitmap(wifiBitmap)
        assertEquals(wifiPayload, decodedWifi)

        val parsedWifi = QrPayloadParser.parse(decodedWifi!!)
        assertEquals(QrContentKind.WIFI, parsedWifi.kind)
        assertEquals("RegisterRoomWiFi", parsedWifi.wifi?.ssid)
        assertEquals("Admin@2026", parsedWifi.wifi?.password)

        val webPayload = "https://e-register.example.org/public?doc=42"
        val webBitmap = QrCodeGenerator.renderBitmap(webPayload, sizePx = 420)
        val decodedWeb = QrBitmapAndFrameDecoder.decodeBitmap(webBitmap)
        assertEquals(webPayload, decodedWeb)

        val parsedWeb = QrPayloadParser.parse(decodedWeb!!)
        assertEquals(QrContentKind.WEBSITE_URL, parsedWeb.kind)
        assertEquals("e-register.example.org", parsedWeb.urlDetails?.host)
    }

    @Test
    fun `settings screen shows QR code scanner option and navigates when clicked`() {
        var openedScanner = false
        val profile = UserProfileSettings(
            displayName = "Admin User",
            role = UserRole.ADMIN.name,
            language = AppLanguage.ENGLISH.code
        )

        composeRule.setContent {
            IcsRegisterTheme {
                SettingsScreen(
                    language = AppLanguage.ENGLISH,
                    themePreference = ThemePreference.LIGHT,
                    profile = profile,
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
                    onOpenQrScanner = { openedScanner = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_open_qr_scanner_button").assertIsDisplayed().performClick()
        assertTrue(openedScanner)
    }

    @Test
    fun `qr scanner screen displays decoded Wi-Fi credentials with reveal toggle and manual website decode`() {
        var verifiedCode = ""

        composeRule.setContent {
            IcsRegisterTheme {
                QrCodeScannerScreen(
                    language = AppLanguage.ENGLISH,
                    initialRawPayload = "WIFI:T:WPA;S:AdminWiFi;P:Secret#99;H:true;;",
                    onOpenVerifyCode = { verifiedCode = it }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qr_scanner_screen")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("qr_scan_result_card"))
        composeRule.onNodeWithTag("qr_scan_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("qr_scanner_screen")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("qr_result_wifi_ssid"))
        composeRule.onNodeWithTag("qr_result_wifi_ssid").assertIsDisplayed()
        composeRule.onNodeWithText("AdminWiFi").assertIsDisplayed()
        composeRule.onNodeWithTag("qr_scanner_screen")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("qr_result_wifi_security"))
        composeRule.onNodeWithText("WPA/WPA2").assertIsDisplayed()
        composeRule.onNodeWithText("Secret#99").assertDoesNotExist()

        composeRule.onNodeWithTag("qr_scanner_screen")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("qr_wifi_toggle_password_visibility"))
        composeRule.onNodeWithTag("qr_wifi_toggle_password_visibility").performClick()
        composeRule.onNodeWithText("Secret#99").assertIsDisplayed()

        // Test manual public E-Register URL decode -> Verify button callback
        composeRule.onNodeWithTag("qr_scanner_screen")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("qr_manual_decode_toggle"))
        composeRule.onNodeWithTag("qr_manual_decode_toggle").performClick()
        composeRule.onNodeWithTag("qr_scanner_screen")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("qr_manual_input_field"))
        composeRule.onNodeWithTag("qr_manual_input_field")
            .performTextInput("https://ics-e-register.web.app/verify.html?code=VER_2026_TEST1")
        composeRule.onNodeWithTag("qr_scanner_screen")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("qr_manual_decode_button"))
        composeRule.onNodeWithTag("qr_manual_decode_button").performClick()

        composeRule.onNodeWithTag("qr_scanner_screen")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("qr_result_url_host"))
        composeRule.onNodeWithText("ics-e-register.web.app").assertIsDisplayed()
        composeRule.onNodeWithTag("qr_scanner_screen")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("qr_verify_in_app_button"))
        composeRule.onNodeWithTag("qr_verify_in_app_button").performClick()
        assertEquals("VER_2026_TEST1", verifiedCode)
    }
}
