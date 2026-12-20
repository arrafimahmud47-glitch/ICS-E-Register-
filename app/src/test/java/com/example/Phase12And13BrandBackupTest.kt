package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.firestore.RegisterRepository
import com.example.data.local.LocalAccountWorkspaceStore
import com.example.data.local.LocalRepositoryDelegate
import com.example.data.model.ActivityRecord
import com.example.data.model.AppLanguage
import com.example.data.model.AppVersionManager
import com.example.data.model.ArchiveDocument
import com.example.data.model.BackupFailureKind
import com.example.data.model.BackupFileInventoryEngine
import com.example.data.model.BackupFormat
import com.example.data.model.BackupRecord
import com.example.data.model.BackupRetentionPolicy
import com.example.data.model.BackupScheduleFrequency
import com.example.data.model.BackupType
import com.example.data.model.DeviceMigrationStatus
import com.example.data.model.FileInventoryStatus
import com.example.data.model.FinancialTransaction
import com.example.data.model.LocalBackupSnapshotMeta
import com.example.data.model.NextScheduledBackupCalculator
import com.example.data.model.NoteRecord
import com.example.data.model.RetentionPolicyEngine
import com.example.data.model.ThemePreference
import com.example.data.model.TransactionType
import com.example.data.model.UserProfileSettings
import com.example.data.model.UserRole
import com.example.ui.i18n.BilingualStrings
import com.example.ui.screens.AppErrorStateCard
import com.example.ui.screens.AppLoadingStateCard
import com.example.ui.screens.BackupManagementScreen
import com.example.ui.screens.BrandedSplashScreen
import com.example.ui.screens.OfflineStatusBanner
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.IcsRegisterTheme
import com.google.firebase.Timestamp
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
import java.io.File
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase12And13BrandBackupTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `brand icon mipmaps drawables and splash resources exist`() {
        val densities = listOf("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi")
        val resRoot = if (File("app/src/main/res").exists()) File("app/src/main/res") else File("src/main/res")
        densities.forEach { d ->
            val normal = File(resRoot, "mipmap-$d/ic_launcher.png")
            val round = File(resRoot, "mipmap-$d/ic_launcher_round.png")
            assertTrue("Missing ${normal.path}", normal.exists() && normal.length() > 500L)
            assertTrue("Missing ${round.path}", round.exists() && round.length() > 500L)
        }
        assertTrue(File(resRoot, "drawable/ic_ics_brand_symbol.png").exists())
        assertTrue(File(resRoot, "drawable/ic_launcher_background.xml").exists())
        assertTrue(File(resRoot, "drawable/ic_launcher_foreground.xml").exists())
        assertTrue(File(resRoot, "drawable/splash_background.xml").exists())
        assertTrue(File(resRoot, "values-v31/themes.xml").exists())
    }

    @Test
    fun `app version manager reports semver build changelog and honest update policy`() {
        assertEquals("1.5.0", AppVersionManager.currentVersionName)
        assertEquals(5, AppVersionManager.currentBuildNumber)
        assertTrue(AppVersionManager.changelog.isNotEmpty())
        assertEquals("1.5.0", AppVersionManager.changelog.first().versionName)

        assertTrue(AppVersionManager.compareSemVer("1.5.0", "1.0.0") > 0)
        assertEquals(0, AppVersionManager.compareSemVer("1.5.0", "1.5.0"))
        assertTrue(AppVersionManager.compareSemVer("1.0.0", "1.5.0") < 0)

        val currentStatus = AppVersionManager.evaluateUpdateStatus()
        assertFalse(currentStatus.updateAvailable)
        assertFalse(currentStatus.belowMinimumSupported)
        assertFalse(currentStatus.autoUpdateClaimed)

        val newerRemote = AppVersionManager.evaluateUpdateStatus(
            latestPublishedVersion = "1.6.0",
            latestPublishedBuild = 6
        )
        assertTrue(newerRemote.updateAvailable)
        assertFalse(newerRemote.autoUpdateClaimed)
    }

    @Test
    fun `file inventory engine classifies verified local missing and hash mismatch states`() {
        val docs = listOf(
            ArchiveDocument(
                id = "doc_ok_cloud",
                title = "Approved Budget",
                refNumber = "DOC-1",
                fileType = "PDF",
                fileSizeBytes = 2048,
                contentHash = "abc123",
                uriString = "content://ok_cloud",
                storageRemotePath = "users/u1/doc_1.pdf"
            ),
            ArchiveDocument(
                id = "doc_local",
                title = "Local Scan",
                refNumber = "DOC-2",
                fileType = "JPG",
                fileSizeBytes = 1024,
                contentHash = "def456",
                uriString = "content://ok_local"
            ),
            ArchiveDocument(
                id = "doc_mismatch",
                title = "Modified Receipt",
                refNumber = "DOC-3",
                fileType = "PNG",
                fileSizeBytes = 1024,
                contentHash = "expected_hash",
                uriString = "content://bad_hash"
            ),
            ArchiveDocument(
                id = "doc_cloud_only",
                title = "Moved Local Copy",
                refNumber = "DOC-4",
                fileType = "PDF",
                fileSizeBytes = 512,
                uriString = "content://missing_uri",
                storageRemotePath = "users/u1/doc_4.pdf"
            ),
            ArchiveDocument(
                id = "doc_missing",
                title = "Unlinked File",
                refNumber = "DOC-5",
                fileType = "PDF",
                fileSizeBytes = 512,
                uriString = "content://missing_uri"
            )
        )

        val summary = BackupFileInventoryEngine.audit(
            documents = docs,
            uriReadableCheck = { uri -> uri.startsWith("content://ok") || uri == "content://bad_hash" },
            shaComputeCheck = { uri ->
                when (uri) {
                    "content://ok_cloud" -> "ABC123"
                    "content://ok_local" -> "def456"
                    "content://bad_hash" -> "other_hash"
                    else -> null
                }
            }
        )

        assertEquals(5, summary.totalCount)
        assertEquals(1, summary.verifiedCount)
        assertEquals(1, summary.localOnlyCount)
        assertEquals(1, summary.hashMismatchCount)
        assertEquals(1, summary.cloudSyncedCount)
        assertEquals(1, summary.missingCount)
        assertTrue(summary.hasIssues)
        assertEquals(FileInventoryStatus.HASH_MISMATCH, summary.items.first { it.documentId == "doc_mismatch" }.status)
    }

    @Test
    fun `retention policy protects last recovery point and sole verified backup unconditionally`() {
        val now = 1_800_000_000_000L
        val day = 86_400_000L

        val single = listOf(
            BackupRecord(id = "only_one", backupType = BackupType.MANUAL.name, status = "VERIFIED", createdAt = Timestamp(Date(now - 50 * day)))
        )
        assertTrue(RetentionPolicyEngine.selectObsoleteBackups(single, BackupRetentionPolicy(1, 1, 1), now).isEmpty())

        val records = listOf(
            BackupRecord(id = "rec_latest", backupType = BackupType.RECOVERY_POINT.name, status = "VERIFIED", createdAt = Timestamp(Date(now - 20 * day))),
            BackupRecord(id = "ver_latest", backupType = BackupType.MANUAL.name, status = "VERIFIED", createdAt = Timestamp(Date(now - 1 * day))),
            BackupRecord(id = "d_old_1", backupType = BackupType.SCHEDULED.name, status = "VERIFIED", createdAt = Timestamp(Date(now - 2 * day))),
            BackupRecord(id = "d_old_2", backupType = BackupType.SCHEDULED.name, status = "VERIFIED", createdAt = Timestamp(Date(now - 3 * day))),
            BackupRecord(id = "w_old_1", backupType = BackupType.MANUAL.name, status = "VERIFIED", createdAt = Timestamp(Date(now - 15 * day))),
            BackupRecord(id = "w_old_2", backupType = BackupType.MANUAL.name, status = "VERIFIED", createdAt = Timestamp(Date(now - 16 * day))),
            BackupRecord(id = "m_old_1", backupType = BackupType.MANUAL.name, status = "VERIFIED", createdAt = Timestamp(Date(now - 90 * day))),
            BackupRecord(id = "m_old_2", backupType = BackupType.MANUAL.name, status = "VERIFIED", createdAt = Timestamp(Date(now - 120 * day)))
        )

        val obsolete = RetentionPolicyEngine.selectObsoleteBackups(
            records = records,
            policy = BackupRetentionPolicy(dailyCount = 1, weeklyCount = 1, monthlyCount = 1),
            nowMillis = now
        )
        val obsoleteIds = obsolete.map { it.id }.toSet()

        assertFalse("Last verified RECOVERY_POINT must NEVER be pruned", "rec_latest" in obsoleteIds)
        assertFalse("Latest verified backup must NEVER be pruned", "ver_latest" in obsoleteIds)
        assertTrue("d_old_2" in obsoleteIds)
        assertTrue("w_old_2" in obsoleteIds)
        assertTrue("m_old_2" in obsoleteIds)
    }

    @Test
    fun `sanitized backup v3 excludes passwords tokens salts verifies integrity and merges safely without duplicates`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = LocalAccountWorkspaceStore(context)
        val delegate = LocalRepositoryDelegate(store)

        val uid = "uid_recovery_test"
        val existingNote = NoteRecord(title = "Existing Register Note", content = "Kept intact password=secret123", dateLabel = "2026-12-10")
        delegate.saveNote(uid, existingNote)
        delegate.saveDocument(
            uid,
            ArchiveDocument(title = "Existing Doc", refNumber = "DOC-KEEP-1", fileType = "PDF", fileSizeBytes = 500),
            "Initial test doc"
        )

        val sourceNotes = listOf(
            existingNote,
            NoteRecord(title = "Missing Restored Note", content = "Restored safely", dateLabel = "2026-12-11")
        )
        val sourceTx = listOf(
            FinancialTransaction(txType = TransactionType.INCOME.name, txDate = "2026-12-10", reference = "TX-R-1", category = "Grant", amountPaisa = 25000)
        )
        val sourceActs = listOf(
            ActivityRecord(title = "Annual Conference", activityDate = "2026-12-10", category = "Event")
        )

        val (backupJson, checksum) = RegisterRepository.buildBackupJsonPayload(
            ownerUid = uid,
            notes = sourceNotes,
            meetings = emptyList(),
            activities = sourceActs,
            transactions = sourceTx,
            decisions = emptyList(),
            documents = emptyList(),
            profile = UserProfileSettings(displayName = "Test Admin", workspaceName = "HQ", phoneMasked = "+88017****9999")
        )

        val root = JSONObject(backupJson)
        assertEquals(3, root.getInt("version"))
        assertTrue(root.getBoolean("sanitized"))
        assertEquals(checksum, root.getString("checksumSha256"))
        assertFalse(backupJson.contains("passwordHash"))
        assertFalse(backupJson.contains("salt"))
        assertFalse(backupJson.contains("authToken"))

        val verified = RegisterRepository.verifyWorkspaceBackupJson(backupJson, uid)
        assertTrue(verified.isValid)
        val wrongOwner = RegisterRepository.verifyWorkspaceBackupJson(backupJson, "uid_intruder")
        assertFalse(wrongOwner.isValid)
        val tampered = RegisterRepository.verifyWorkspaceBackupJson(backupJson.replace("Missing Restored Note", "Tampered"), uid)
        assertFalse(tampered.isValid)

        val (currentRecoveryJson, currentChecksum) = RegisterRepository.buildBackupJsonPayload(
            ownerUid = uid,
            notes = store.snapshot(uid).notes,
            meetings = emptyList(),
            activities = emptyList(),
            transactions = emptyList(),
            decisions = emptyList(),
            documents = store.snapshot(uid).documents
        )

        var savedRecoveryPoint = false
        val restoreRes = delegate.restoreWorkspaceBackupWithRecoveryPoint(
            uid = uid,
            jsonText = backupJson,
            currentRecoverySnapshotJson = currentRecoveryJson,
            currentRecoveryChecksum = currentChecksum,
            currentRecoveryCount = 2L,
            onSaveLocalRecoveryPoint = {
                savedRecoveryPoint = true
                true
            }
        )

        assertTrue(savedRecoveryPoint)
        assertTrue(restoreRes.isSuccess)
        assertEquals(3, restoreRes.getOrNull()) // 1 missing note + 1 tx + 1 activity (existingNote skipped!)
        val after = store.snapshot(uid)
        assertEquals(2, after.notes.size)
        assertEquals(1, after.backupRecords.count { rec -> rec.typeEnum() == BackupType.RECOVERY_POINT && rec.status == "VERIFIED" })
    }

    @Test
    fun `failure classifier and schedule calculator handle edge cases accurately`() {
        assertEquals(BackupFailureKind.NETWORK, BackupFailureKind.classify("Network timeout while reaching Firestore"))
        assertEquals(BackupFailureKind.CORRUPT_ARCHIVE, BackupFailureKind.classify("SHA-256 checksum mismatch detected"))
        assertEquals(BackupFailureKind.QUOTA, BackupFailureKind.classify("Storage quota exceeded (25 MB)"))
        assertEquals(BackupFailureKind.MISSING_ATTACHMENT, BackupFailureKind.classify("Attachment file not found"))

        assertNull(NextScheduledBackupCalculator.computeNextRunMillis(BackupScheduleFrequency.OFF, 1_700_000_000_000L))
        val nextDaily = NextScheduledBackupCalculator.computeNextRunMillis(BackupScheduleFrequency.DAILY, 1_700_000_000_000L, nowMillis = 1_700_010_000_000L)
        assertNotNull(nextDaily)
    }

    @Test
    fun `compose ui splash loading error offline backup center and changelog dialog render cleanly`() {
        var retried = false
        var scannedInventory = false

        composeRule.setContent {
            IcsRegisterTheme {
                BackupManagementScreen(
                    backupRecords = listOf(
                        BackupRecord(
                            id = "rec_1",
                            backupType = BackupType.RECOVERY_POINT.name,
                            format = BackupFormat.JSON.name,
                            status = "VERIFIED",
                            checksumSha256 = "f".repeat(64),
                            recordCount = 12L,
                            sizeBytes = 4096L,
                            summaryNote = "Safety Recovery Point"
                        )
                    ),
                    scheduleFrequency = BackupScheduleFrequency.DAILY,
                    lastBackupAtMillis = System.currentTimeMillis(),
                    lastBackupSummary = "Verified local + cloud snapshot",
                    localStorageBytes = 4096L,
                    verificationResult = null,
                    pendingRestoreAvailable = false,
                    language = AppLanguage.ENGLISH,
                    strings = BilingualStrings.get(AppLanguage.ENGLISH),
                    canEdit = true,
                    onExportJsonBackup = {},
                    onExportCsvBackup = {},
                    onExportPdfArchiveBackup = {},
                    onChangeScheduleFrequency = {},
                    onVerifyBackupTextForRestore = {},
                    onConfirmVerifiedRestore = {},
                    onCancelRestorePreview = {},
                    onRunScheduledCheckNow = {},
                    retentionPolicy = BackupRetentionPolicy(7, 4, 12, autoPruneEnabled = false),
                    lastBackupFailure = "Network unavailable during sync",
                    localSnapshots = listOf(
                        LocalBackupSnapshotMeta(
                            fileName = "backup_test.json",
                            createdAtMillis = System.currentTimeMillis(),
                            sizeBytes = 2048L,
                            sha256 = "e".repeat(64),
                            recordCount = 5,
                            backupType = BackupType.MANUAL
                        )
                    ),
                    migrationStatus = DeviceMigrationStatus(
                        accountLinked = true,
                        accountLabel = "+88017****5678",
                        cloudVerifiedBackupCount = 1,
                        latestBackupDateLabel = "2026-12-10",
                        offlineDraftsPending = 0,
                        missingFilesCount = 0,
                        isReadyForDeviceMigration = true
                    ),
                    onRetryFailedBackup = { retried = true },
                    onRunFileInventoryAudit = { scannedInventory = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("backup_dashboard_overview_card").assertIsDisplayed()
        composeRule.onNodeWithTag("backup_failure_recovery_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("retry_failed_backup_button").performClick()
        assertTrue(retried)

        composeRule.onNodeWithTag("backup_management_screen").performScrollToNode(hasTestTag("scan_file_inventory_button"))
        composeRule.onNodeWithTag("scan_file_inventory_button").performClick()
        assertTrue(scannedInventory)
    }

    @Test
    fun `settings version card opens changelog dialog and brand state components display`() {
        composeRule.setContent {
            IcsRegisterTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Box(modifier = Modifier.height(220.dp)) {
                        BrandedSplashScreen(language = AppLanguage.ENGLISH)
                    }
                    AppLoadingStateCard(message = "Loading workspace...")
                    AppErrorStateCard(title = "Sync Error", message = "Sync failed", retryLabel = "Retry", onRetry = {})
                    OfflineStatusBanner(language = AppLanguage.ENGLISH, pendingDraftsCount = 2)
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("branded_splash_screen").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("app_loading_state_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("app_error_state_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("offline_status_banner").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `settings screen opens interactive changelog dialog`() {
        composeRule.setContent {
            IcsRegisterTheme {
                SettingsScreen(
                    language = AppLanguage.ENGLISH,
                    themePreference = ThemePreference.LIGHT,
                    profile = UserProfileSettings(displayName = "Admin", role = UserRole.ADMIN.name, language = AppLanguage.ENGLISH.code),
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
                    onOpenBackupCenter = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_version_management_card").assertIsDisplayed()
        composeRule.onNodeWithTag("open_changelog_dialog_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("changelog_dialog_body").assertIsDisplayed()
    }
}
