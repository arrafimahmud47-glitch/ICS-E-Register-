package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PhonelinkSetup
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.AuditLogEntry
import com.example.data.model.BackupFailureKind
import com.example.data.model.BackupRecord
import com.example.data.model.BackupRetentionPolicy
import com.example.data.model.BackupScheduleFrequency
import com.example.data.model.BackupType
import com.example.data.model.BackupVerificationResult
import com.example.data.model.DeviceMigrationStatus
import com.example.data.model.FileInventoryAuditSummary
import com.example.data.model.FileInventoryStatus
import com.example.data.model.LocalBackupSnapshotMeta
import com.example.data.model.NextScheduledBackupCalculator
import com.example.data.model.RetentionPolicyEngine
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.StatusExpense
import com.example.ui.theme.StatusIncome
import com.example.ui.theme.StatusWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class BackupHistoryFilter(val labelBn: String, val labelEn: String) {
    ALL("সব", "All"),
    MANUAL("ম্যানুয়াল", "Manual"),
    SCHEDULED("নির্ধারিত", "Scheduled"),
    RECOVERY_POINT("রিকভারি পয়েন্ট", "Recovery Point");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn
}

@Composable
fun BackupManagementScreen(
    backupRecords: List<BackupRecord>,
    scheduleFrequency: BackupScheduleFrequency,
    lastBackupAtMillis: Long,
    lastBackupSummary: String,
    localStorageBytes: Long,
    verificationResult: BackupVerificationResult?,
    pendingRestoreAvailable: Boolean,
    language: AppLanguage,
    strings: AppStrings,
    canEdit: Boolean,
    onExportJsonBackup: () -> Unit,
    onExportCsvBackup: () -> Unit,
    onExportPdfArchiveBackup: () -> Unit,
    onChangeScheduleFrequency: (BackupScheduleFrequency) -> Unit,
    onVerifyBackupTextForRestore: (String) -> Unit,
    onConfirmVerifiedRestore: () -> Unit,
    onCancelRestorePreview: () -> Unit,
    onRunScheduledCheckNow: () -> Unit,
    retentionPolicy: BackupRetentionPolicy = BackupRetentionPolicy(),
    lastBackupFailure: String? = null,
    localSnapshots: List<LocalBackupSnapshotMeta> = emptyList(),
    fileInventorySummary: FileInventoryAuditSummary = FileInventoryAuditSummary(),
    migrationStatus: DeviceMigrationStatus = DeviceMigrationStatus(
        accountLinked = false,
        accountLabel = "",
        cloudVerifiedBackupCount = 0,
        latestBackupDateLabel = "-",
        offlineDraftsPending = 0,
        missingFilesCount = 0,
        isReadyForDeviceMigration = false
    ),
    onUpdateRetentionPolicy: (BackupRetentionPolicy) -> Unit = {},
    onRunRetentionCleanup: () -> Unit = {},
    onDeleteBackupRecord: (BackupRecord) -> Unit = {},
    onRetryFailedBackup: () -> Unit = {},
    onDismissFailureBanner: () -> Unit = {},
    onRunFileInventoryAudit: () -> Unit = {},
    onRelinkDocumentUri: (String, Uri) -> Unit = { _, _ -> },
    onDownloadLocalSnapshot: (String) -> Unit = {},
    onRestoreLocalSnapshot: (String) -> Unit = {},
    auditLogs: List<AuditLogEntry> = emptyList()
) {
    val bn = language == AppLanguage.BENGALI
    val context = LocalContext.current

    var historyFilter by remember { mutableStateOf(BackupHistoryFilter.ALL) }
    var dateSearchQuery by remember { mutableStateOf("") }
    var showRetentionCleanupConfirm by remember { mutableStateOf(false) }
    var pendingDeleteRecord by remember { mutableStateOf<BackupRecord?>(null) }
    var relinkTargetDocId by remember { mutableStateOf<String?>(null) }

    val jsonPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (!text.isNullOrBlank()) {
                onVerifyBackupTextForRestore(text)
            }
        }
    }

    val relinkFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val docId = relinkTargetDocId
        relinkTargetDocId = null
        if (uri != null && !docId.isNullOrBlank()) {
            onRelinkDocumentUri(docId, uri)
        }
    }

    val localMbText = String.format(Locale.US, "%.2f MB", localStorageBytes / (1024.0 * 1024.0))
    val lastBackupFormatted = if (lastBackupAtMillis > 0L) {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(lastBackupAtMillis))
    } else {
        if (bn) "এখনো সম্পন্ন হয়নি" else "Not yet created"
    }
    val nextRunFormatted = NextScheduledBackupCalculator.formatNextRun(
        frequency = scheduleFrequency,
        lastBackupAtMillis = lastBackupAtMillis,
        language = language
    )

    val protectedIds = remember(backupRecords) {
        buildSet {
            backupRecords
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                .firstOrNull { it.typeEnum() == BackupType.RECOVERY_POINT && it.status.equals("VERIFIED", true) && it.id.isNotBlank() }
                ?.let { add(it.id) }
            backupRecords
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                .firstOrNull { it.status.equals("VERIFIED", true) && it.id.isNotBlank() }
                ?.let { add(it.id) }
        }
    }
    val obsoletePreviewCount = remember(backupRecords, retentionPolicy) {
        RetentionPolicyEngine.selectObsoleteBackups(backupRecords, retentionPolicy).size
    }

    val filteredCloudRecords = remember(backupRecords, historyFilter, dateSearchQuery) {
        val q = dateSearchQuery.trim().lowercase(Locale.US)
        backupRecords.filter { rec ->
            val typeOk = when (historyFilter) {
                BackupHistoryFilter.ALL -> true
                BackupHistoryFilter.MANUAL -> rec.typeEnum() == BackupType.MANUAL
                BackupHistoryFilter.SCHEDULED -> rec.typeEnum() == BackupType.SCHEDULED
                BackupHistoryFilter.RECOVERY_POINT -> rec.typeEnum() == BackupType.RECOVERY_POINT
            }
            if (!typeOk) return@filter false
            if (q.isEmpty()) return@filter true
            val dateStr = rec.createdAt?.toDate()?.let {
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(it)
            }.orEmpty()
            dateStr.lowercase(Locale.US).contains(q) ||
                rec.summaryNote.lowercase(Locale.US).contains(q) ||
                rec.format.lowercase(Locale.US).contains(q)
        }
    }

    val filteredLocalSnapshots = remember(localSnapshots, historyFilter, dateSearchQuery) {
        val q = dateSearchQuery.trim().lowercase(Locale.US)
        localSnapshots.filter { snap ->
            val typeOk = when (historyFilter) {
                BackupHistoryFilter.ALL -> true
                BackupHistoryFilter.MANUAL -> snap.backupType == BackupType.MANUAL
                BackupHistoryFilter.SCHEDULED -> snap.backupType == BackupType.SCHEDULED
                BackupHistoryFilter.RECOVERY_POINT -> snap.backupType == BackupType.RECOVERY_POINT
            }
            if (!typeOk) return@filter false
            if (q.isEmpty()) return@filter true
            val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(snap.createdAtMillis))
            dateStr.lowercase(Locale.US).contains(q) ||
                snap.fileName.lowercase(Locale.US).contains(q) ||
                snap.backupType.name.lowercase(Locale.US).contains(q)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp)
                .align(Alignment.TopCenter)
                .testTag("backup_management_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Overview & Disaster Protection Status Dashboard
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.testTag("backup_dashboard_overview_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BrandLogoBadge(size = 34.dp, cornerRadius = 10.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (bn) "ব্যাকআপ ও দুর্যোগ পুনরুদ্ধার ড্যাশবোর্ড" else "Backup & Disaster Recovery Center",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (bn) {
                                        "স্যানিটাইজড JSON v3 • পাসওয়ার্ড/টোকেন সম্পূর্ণ বর্জিত"
                                    } else {
                                        "Sanitized JSON v3 • Zero passwords, hashes, or auth tokens exported"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BackupStatPill(
                                label = if (bn) "সর্বশেষ ব্যাকআপ" else "Last Backup",
                                value = lastBackupFormatted
                            )
                            BackupStatPill(
                                label = if (bn) "পরবর্তী অটো রান" else "Next Scheduled",
                                value = nextRunFormatted
                            )
                            BackupStatPill(
                                label = if (bn) "ক্লাউড / লোকাল" else "Cloud / Local",
                                value = "${backupRecords.size} / ${localSnapshots.size}"
                            )
                            BackupStatPill(
                                label = if (bn) "লোকাল আকার" else "Local Size",
                                value = localMbText
                            )
                        }

                        if (lastBackupSummary.isNotBlank()) {
                            Text(
                                text = if (bn) "সর্বশেষ সারসংক্ষেপ: $lastBackupSummary" else "Latest Summary: $lastBackupSummary",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            text = if (bn) {
                                "ফ্রি-টায়ার স্বচ্ছতা: Firebase Spark ফ্রি প্ল্যানে ব্যাকআপ লগ ও লোকাল স্ন্যাপশট সম্পূর্ণ ফ্রি। সার্ভার-সাইড Cloud Scheduler চাইলে Blaze প্ল্যানের প্রয়োজন হয়।"
                            } else {
                                "Quota Transparency: Cloud backup logs & local JSON/CSV/PDF snapshots work on Firebase Spark Free. Server-side Cloud Scheduler jobs are optional and require Blaze."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 1b. Failure Recovery Center Banner (only visible on error)
            if (!lastBackupFailure.isNullOrBlank()) {
                item {
                    val failureKind = BackupFailureKind.classify(lastBackupFailure)
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = StatusExpense.copy(alpha = 0.1f)),
                        border = BorderStroke(1.dp, StatusExpense.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("backup_failure_recovery_banner")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = StatusExpense)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = failureKind.title(language),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = StatusExpense
                                )
                            }
                            Text(
                                text = lastBackupFailure,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = failureKind.guidance(language),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = canEdit,
                                    onClick = onRetryFailedBackup,
                                    modifier = Modifier.testTag("retry_failed_backup_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (bn) "পুনরায় চেষ্টা করুন" else "Retry Backup")
                                }
                                TextButton(
                                    onClick = onDismissFailureBanner,
                                    modifier = Modifier.testTag("dismiss_failed_backup_button")
                                ) {
                                    Text(if (bn) "বাতিল" else "Dismiss")
                                }
                            }
                        }
                    }
                }
            }

            // 2. Manual Export & Verified 5-Step Restore Controls
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (bn) "সম্পূর্ণ ডাটাবেস এক্সপোর্ট ও পুনরুদ্ধার" else "Full Database Export & Verified Restore",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                enabled = canEdit,
                                onClick = onExportJsonBackup,
                                modifier = Modifier.testTag("backup_export_json_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (bn) "JSON (যাচাইকৃত v3)" else "JSON (Verified v3)")
                            }
                            OutlinedButton(
                                enabled = canEdit,
                                onClick = onExportCsvBackup,
                                modifier = Modifier.testTag("backup_export_csv_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (bn) "CSV স্প্রেডশিট" else "CSV Archive")
                            }
                            OutlinedButton(
                                enabled = canEdit,
                                onClick = onExportPdfArchiveBackup,
                                modifier = Modifier.testTag("backup_export_pdf_button")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (bn) "PDF আর্কাইভ" else "PDF Archive")
                            }
                        }

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (bn) "৫-ধাপের নিরাপদ পুনরুদ্ধার (Restore)" else "5-Step Verified Restore",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (bn) {
                                        "SHA-256 চেকসাম ও মালিকানা যাচাই, রেকর্ড প্রিভিউ, প্রি-রিস্টোর রিকভারি পয়েন্ট এবং ডুপ্লিকেটবিহীন নন-ডেস্ট্রাক্টিভ মার্জ।"
                                    } else {
                                        "Checks SHA-256 & ownership, previews counts, saves a pre-restore safety recovery point, and merges without overwriting or duplicating existing records."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                enabled = canEdit,
                                onClick = { jsonPicker.launch(arrayOf("application/json", "text/plain")) },
                                modifier = Modifier.testTag("backup_pick_restore_file_button")
                            ) {
                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (bn) "ফাইল যাচাই" else "Verify & Restore")
                            }
                        }
                    }
                }
            }

            // 3. Scheduled Backup Configuration (Daily / Weekly / Monthly / Off)
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (bn) "নির্ধারিত অটো ব্যাকআপ সময়সূচি (Android JobScheduler)" else "Scheduled Backup Automation",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = if (bn) "পরবর্তী নির্ধারিত সময়: $nextRunFormatted" else "Next Scheduled Run: $nextRunFormatted",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BackupScheduleFrequency.entries.forEach { freq ->
                                FilterChip(
                                    selected = scheduleFrequency == freq,
                                    onClick = { if (canEdit) onChangeScheduleFrequency(freq) },
                                    label = { Text(freq.label(language)) },
                                    modifier = Modifier.testTag("schedule_freq_${freq.name}")
                                )
                            }
                        }
                        if (scheduleFrequency != BackupScheduleFrequency.OFF && canEdit) {
                            OutlinedButton(
                                onClick = onRunScheduledCheckNow,
                                modifier = Modifier.testTag("run_scheduled_backup_now_button")
                            ) {
                                Text(if (bn) "এখনই নির্ধারিত ব্যাকআপ চালান" else "Run Scheduled Backup Now")
                            }
                        }
                    }
                }
            }

            // 4. Document File Storage Inventory & Missing Attachment Recovery
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("file_inventory_audit_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (bn) "ফাইল ও সংযুক্তি ইনভেন্টরি যাচাই" else "Document File Inventory & Integrity",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = onRunFileInventoryAudit,
                                modifier = Modifier.testTag("scan_file_inventory_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (bn) "স্ক্যান" else "Verify")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BackupStatPill(if (bn) "মোট নথি" else "Total", "${fileInventorySummary.totalCount}")
                            BackupStatPill(if (bn) "সঠিক (Verified)" else "Verified", "${fileInventorySummary.verifiedCount}")
                            BackupStatPill(if (bn) "শুধু লোকাল" else "Local Only", "${fileInventorySummary.localOnlyCount}")
                            BackupStatPill(if (bn) "ক্লাউড সিঙ্কড" else "Cloud", "${fileInventorySummary.cloudSyncedCount}")
                            BackupStatPill(if (bn) "অনুপস্থিত/ত্রুটি" else "Missing/Mismatch", "${fileInventorySummary.missingCount + fileInventorySummary.hashMismatchCount}")
                        }

                        val issueItems = fileInventorySummary.items.filter {
                            it.status == FileInventoryStatus.MISSING_FILE || it.status == FileInventoryStatus.HASH_MISMATCH
                        }
                        if (issueItems.isEmpty() && fileInventorySummary.totalCount > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = StatusIncome, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (bn) "সব নথির সংযুক্তি ও চেকসাম অক্ষত আছে।" else "All tracked document attachments passed integrity check.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusIncome
                                )
                            }
                        } else if (issueItems.isNotEmpty()) {
                            issueItems.take(6).forEach { item ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = StatusWarning.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${item.title} (${item.refNumber})",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${item.status.label(language)} • ${item.detail(language)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = StatusWarning
                                            )
                                        }
                                        if (canEdit) {
                                            Spacer(Modifier.width(8.dp))
                                            OutlinedButton(
                                                onClick = {
                                                    relinkTargetDocId = item.documentId
                                                    relinkFilePicker.launch(arrayOf("*/*"))
                                                },
                                                modifier = Modifier.testTag("relink_doc_${item.documentId}")
                                            ) {
                                                Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(if (bn) "পুনঃলিংক" else "Re-link")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Retention Policy & Obsolete Cleanup (Never deletes last recovery point)
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("retention_policy_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (bn) "সংরক্ষণ নীতি (Retention Policy) ও ক্লিনআপ" else "Backup Retention Policy & Cleanup",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = if (bn) {
                                "নিরাপত্তা নীতি: সর্বশেষ যাচাইকৃত রিকভারি পয়েন্ট এবং সর্বশেষ ব্যাকআপ কখনোই স্বয়ংক্রিয়ভাবে মোছা হবে না।"
                            } else {
                                "Protection Rule: The last verified recovery point and latest verified backup are always protected from deletion."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusIncome
                        )

                        RetentionStepperRow(
                            label = if (bn) "দৈনিক সংরক্ষণ সংখ্যা (Daily)" else "Daily backups kept",
                            value = retentionPolicy.dailyCount,
                            enabled = canEdit,
                            tagPrefix = "retention_daily",
                            onDecrease = {
                                onUpdateRetentionPolicy(retentionPolicy.copy(dailyCount = (retentionPolicy.dailyCount - 1).coerceAtLeast(1)))
                            },
                            onIncrease = {
                                onUpdateRetentionPolicy(retentionPolicy.copy(dailyCount = (retentionPolicy.dailyCount + 1).coerceAtMost(30)))
                            }
                        )
                        RetentionStepperRow(
                            label = if (bn) "সাপ্তাহিক সংরক্ষণ সংখ্যা (Weekly)" else "Weekly backups kept",
                            value = retentionPolicy.weeklyCount,
                            enabled = canEdit,
                            tagPrefix = "retention_weekly",
                            onDecrease = {
                                onUpdateRetentionPolicy(retentionPolicy.copy(weeklyCount = (retentionPolicy.weeklyCount - 1).coerceAtLeast(1)))
                            },
                            onIncrease = {
                                onUpdateRetentionPolicy(retentionPolicy.copy(weeklyCount = (retentionPolicy.weeklyCount + 1).coerceAtMost(24)))
                            }
                        )
                        RetentionStepperRow(
                            label = if (bn) "মাসিক সংরক্ষণ সংখ্যা (Monthly)" else "Monthly backups kept",
                            value = retentionPolicy.monthlyCount,
                            enabled = canEdit,
                            tagPrefix = "retention_monthly",
                            onDecrease = {
                                onUpdateRetentionPolicy(retentionPolicy.copy(monthlyCount = (retentionPolicy.monthlyCount - 1).coerceAtLeast(1)))
                            },
                            onIncrease = {
                                onUpdateRetentionPolicy(retentionPolicy.copy(monthlyCount = (retentionPolicy.monthlyCount + 1).coerceAtMost(36)))
                            }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (bn) "ব্যাকআপ শেষে স্বয়ংক্রিয় পুরোনো রেকর্ড পরিষ্কার" else "Auto-prune after new backup",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = retentionPolicy.autoPruneEnabled,
                                enabled = canEdit,
                                onCheckedChange = { checked ->
                                    onUpdateRetentionPolicy(retentionPolicy.copy(autoPruneEnabled = checked))
                                },
                                modifier = Modifier.testTag("retention_auto_prune_switch")
                            )
                        }

                        if (canEdit) {
                            OutlinedButton(
                                onClick = { showRetentionCleanupConfirm = true },
                                modifier = Modifier.testTag("prune_obsolete_backups_button")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (bn) "পুরোনো ব্যাকআপ পরিষ্কার করুন ($obsoletePreviewCount চিহ্নিত)"
                                    else "Clean Obsolete Backups ($obsoletePreviewCount eligible)"
                                )
                            }
                        }
                    }
                }
            }

            // 6. Device Migration & Cloud Readiness Checklist
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("device_migration_checklist_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PhonelinkSetup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (bn) "নতুন ডিভাইস মাইগ্রেশন ও সিঙ্ক অবস্থা" else "Device Migration & Sync Checklist",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        MigrationChecklistRow(
                            ok = migrationStatus.accountLinked,
                            label = if (bn) "অ্যাকাউন্ট সংযুক্ত (${migrationStatus.accountLabel.ifBlank { "-" }})" else "Account Linked (${migrationStatus.accountLabel.ifBlank { "-" }})"
                        )
                        MigrationChecklistRow(
                            ok = migrationStatus.cloudVerifiedBackupCount > 0,
                            label = if (bn) "যাচাইকৃত ক্লাউড ব্যাকআপ (${migrationStatus.cloudVerifiedBackupCount}টি, সর্বশেষ: ${migrationStatus.latestBackupDateLabel})" else "Verified Cloud Backups (${migrationStatus.cloudVerifiedBackupCount}, latest: ${migrationStatus.latestBackupDateLabel})"
                        )
                        MigrationChecklistRow(
                            ok = migrationStatus.offlineDraftsPending == 0,
                            label = if (bn) "অফলাইন ড্রাফট পেন্ডিং: ${migrationStatus.offlineDraftsPending}টি" else "Offline Drafts Pending: ${migrationStatus.offlineDraftsPending}"
                        )
                        MigrationChecklistRow(
                            ok = migrationStatus.missingFilesCount == 0,
                            label = if (bn) "অনুপস্থিত বা ত্রুটিপূর্ণ নথি: ${migrationStatus.missingFilesCount}টি" else "Missing/Mismatched Attachments: ${migrationStatus.missingFilesCount}"
                        )
                        if (canEdit) {
                            OutlinedButton(
                                onClick = onExportJsonBackup,
                                modifier = Modifier.testTag("export_migration_bundle_button")
                            ) {
                                Icon(Icons.Default.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (bn) "নতুন ডিভাইসের জন্য মাইগ্রেশন বান্ডেল এক্সপোর্ট" else "Export Device Migration Bundle (JSON)")
                            }
                        }
                    }
                }
            }

            // 7. Local Snapshot Archives (Offline Disaster Recovery)
            if (localSnapshots.isNotEmpty()) {
                item {
                    Text(
                        text = if (bn) "ডিভাইস লোকাল স্ন্যাপশট আর্কাইভ (${filteredLocalSnapshots.size})" else "On-Device Recovery Snapshots (${filteredLocalSnapshots.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(filteredLocalSnapshots, key = { it.fileName }) { snap ->
                    val snapDate = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(snap.createdAtMillis))
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${snap.backupType.label(language)} • $snapDate",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Records: ${snap.recordCount} • ${snap.sizeBytes} B • SHA: ${snap.sha256}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = { onDownloadLocalSnapshot(snap.fileName) },
                                    modifier = Modifier.testTag("download_local_snap_${snap.fileName}")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = if (bn) "স্ন্যাপশট এক্সপোর্ট" else "Export snapshot")
                                }
                                if (canEdit) {
                                    TextButton(
                                        onClick = { onRestoreLocalSnapshot(snap.fileName) },
                                        modifier = Modifier.testTag("restore_local_snap_${snap.fileName}")
                                    ) {
                                        Text(if (bn) "পুনরুদ্ধার" else "Restore")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7b. Recovery & Backup Audit Log
            item {
                val recoveryAuditLogs = remember(auditLogs) {
                    auditLogs.filter {
                        it.module.contains("BACKUP", ignoreCase = true) ||
                            it.action.contains("BACKUP", ignoreCase = true) ||
                            it.action.contains("RESTORE", ignoreCase = true) ||
                            it.action.contains("RECOVERY", ignoreCase = true)
                    }.take(15)
                }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("backup_recovery_audit_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (bn) "ব্যাকআপ ও পুনরুদ্ধার অডিট লগ (${recoveryAuditLogs.size})" else "Backup & Recovery Audit Log (${recoveryAuditLogs.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (recoveryAuditLogs.isEmpty()) {
                            Text(
                                text = if (bn) "ব্যাকআপ গ্রহণ, যাচাই ও পুনরুদ্ধার কার্যক্রম এখানে অপরিবর্তনীয়ভাবে সংরক্ষিত হবে।" else "All backup exports, verifications, and restore events are immutably audited here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            recoveryAuditLogs.forEach { log ->
                                val ts = log.createdAt?.toDate()?.let {
                                    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(it)
                                } ?: "-"
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("${log.action} • $ts", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(log.summary, style = MaterialTheme.typography.bodySmall)
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                            }
                        }
                    }
                }
            }

            // 8. Cloud Immutable Backup History with Filter & Safe Cleanup
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (bn) "ব্যাকআপ ও রিকভারি ইতিহাস (${filteredCloudRecords.size}/${backupRecords.size})" else "Cloud Backup & Recovery History (${filteredCloudRecords.size}/${backupRecords.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BackupHistoryFilter.entries.forEach { f ->
                            FilterChip(
                                selected = historyFilter == f,
                                onClick = { historyFilter = f },
                                label = { Text(f.label(language)) },
                                modifier = Modifier.testTag("backup_filter_${f.name}")
                            )
                        }
                    }
                    OutlinedTextField(
                        value = dateSearchQuery,
                        onValueChange = { dateSearchQuery = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("backup_history_search_input"),
                        label = { Text(if (bn) "তারিখ বা বিবরণ দিয়ে খুঁজুন (যেমন 2026-12)" else "Filter by date or summary (e.g. 2026-12)") }
                    )
                }
            }

            if (filteredCloudRecords.isEmpty()) {
                item {
                    EmptyRegisterState(
                        title = if (bn) "কোনো ব্যাকআপ রেকর্ড পাওয়া যায়নি" else "No matching backup records",
                        hint = if (bn) "উপরের বাটন থেকে প্রথম যাচাইকৃত JSON/CSV ব্যাকআপ নিন।" else "Use the export buttons above to create your first verified backup."
                    )
                }
            } else {
                items(filteredCloudRecords, key = { it.id }) { rec ->
                    val typeColor = when (rec.typeEnum()) {
                        BackupType.RECOVERY_POINT -> StatusWarning
                        BackupType.SCHEDULED -> MaterialTheme.colorScheme.secondary
                        BackupType.MANUAL -> StatusIncome
                    }
                    val dateStr = rec.createdAt?.toDate()?.let {
                        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(it)
                    } ?: "-"
                    val isProtected = rec.id in protectedIds || backupRecords.size <= 1
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(shape = RoundedCornerShape(6.dp), color = typeColor.copy(alpha = 0.14f)) {
                                    Text(
                                        text = "${rec.typeEnum().label(language)} • ${rec.format}" + if (isProtected) (if (bn) " • সুরক্ষিত" else " • Protected") else "",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = typeColor
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(dateStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (canEdit && !isProtected) {
                                        IconButton(
                                            onClick = { pendingDeleteRecord = rec },
                                            modifier = Modifier.size(48.dp).testTag("delete_backup_${rec.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = if (bn) "ব্যাকআপ মুছুন" else "Delete backup",
                                                tint = StatusExpense,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Text(rec.summaryNote, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text(
                                text = "Records: ${rec.recordCount} • Size: ${rec.sizeBytes} B • SHA-256: ${rec.checksumSha256.take(16)}...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    // Step 3-4: Verification & Confirmation Dialog
    if (verificationResult != null) {
        AlertDialog(
            onDismissRequest = onCancelRestorePreview,
            icon = {
                Icon(
                    imageVector = if (verificationResult.isValid) Icons.Default.Security else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (verificationResult.isValid) StatusIncome else StatusExpense
                )
            },
            title = {
                Text(
                    if (verificationResult.isValid) {
                        if (bn) "ব্যাকআপ যাচাইকরণ সফল" else "Backup Verification Passed"
                    } else {
                        if (bn) "ব্যাকআপ যাচাইকরণ ব্যর্থ" else "Backup Verification Failed"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!verificationResult.isValid) {
                        Text(verificationResult.errorMessage, color = StatusExpense, style = MaterialTheme.typography.bodySmall)
                    } else {
                        val p = verificationResult.preview
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusIncome, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (bn) "SHA-256 অখণ্ডতা ও অ্যাকাউন্ট মালিকানা সঠিক" else "SHA-256 checksum & account ownership verified",
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusIncome
                            )
                        }
                        if (p != null) {
                            Text(
                                text = if (bn) {
                                    "পুনরুদ্ধারযোগ্য মোট রেকর্ড: ${p.totalRecords}\n" +
                                        "নোট: ${p.notesCount}, সভা: ${p.meetingsCount}, কার্যক্রম: ${p.activitiesCount}, " +
                                        "লেনদেন: ${p.transactionsCount}, সিদ্ধান্ত: ${p.decisionsCount}, নথি: ${p.documentsCount}, " +
                                        "পাঠাগার: ${p.libraryBooksCount}, কাস্টম রেজিস্টার: ${p.customRegistersCount}, ডিজাইন: ${p.reportDesignsCount}, " +
                                        "ওয়ার্কস্পেস: ${p.adminWorkspacesCount}, টেমপ্লেট: ${p.registerTemplatesCount}, সদস্য: ${p.membersCount}"
                                } else {
                                    "Preview (${p.totalRecords} core records):\n" +
                                        "Notes: ${p.notesCount}, Meetings: ${p.meetingsCount}, Activities: ${p.activitiesCount}, " +
                                        "Finance: ${p.transactionsCount}, Decisions: ${p.decisionsCount}, Docs: ${p.documentsCount}, " +
                                        "Library: ${p.libraryBooksCount}, Registers: ${p.customRegistersCount}, Designs: ${p.reportDesignsCount}, " +
                                        "Workspaces: ${p.adminWorkspacesCount}, Templates: ${p.registerTemplatesCount}, Members: ${p.membersCount}"
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            text = if (bn) {
                                "নিশ্চিত করলে প্রথমে বর্তমান ডেটার একটি সেফটি রিকভারি পয়েন্ট সংরক্ষিত হবে এবং বিদ্যমান কোনো ডেটা না মুছে ডুপ্লিকেটবিহীন পুনরুদ্ধার সম্পন্ন হবে।"
                            } else {
                                "Confirming first saves a local & cloud safety recovery point of your current workspace, then restores missing records non-destructively."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                if (verificationResult.isValid && pendingRestoreAvailable) {
                    Button(
                        onClick = onConfirmVerifiedRestore,
                        modifier = Modifier.testTag("confirm_verified_restore_button")
                    ) {
                        Text(if (bn) "রিকভারি পয়েন্ট সহ পুনরুদ্ধার করুন" else "Save Recovery Point & Restore")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelRestorePreview) {
                    Text(if (bn) "বন্ধ করুন" else "Close")
                }
            }
        )
    }

    if (showRetentionCleanupConfirm) {
        AlertDialog(
            onDismissRequest = { showRetentionCleanupConfirm = false },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = StatusWarning) },
            title = { Text(if (bn) "পুরোনো ব্যাকআপ পরিষ্কার নিশ্চিত করুন" else "Confirm Obsolete Backup Cleanup") },
            text = {
                Text(
                    if (bn) {
                        "${obsoletePreviewCount}টি অতিরিক্ত পুরোনো ব্যাকআপ রেকর্ড মোছা হবে। আপনার সর্বশেষ যাচাইকৃত রিকভারি পয়েন্ট ও সর্বশেষ ব্যাকআপ সম্পূর্ণ সুরক্ষিত থাকবে।"
                    } else {
                        "$obsoletePreviewCount obsolete backup records exceeding your retention window will be removed. Your last verified recovery point and latest backup remain strictly protected."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRetentionCleanupConfirm = false
                        onRunRetentionCleanup()
                    },
                    modifier = Modifier.testTag("confirm_retention_cleanup_button")
                ) {
                    Text(if (bn) "পরিষ্কার করুন" else "Clean Up")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRetentionCleanupConfirm = false }) {
                    Text(if (bn) "বাতিল" else "Cancel")
                }
            }
        )
    }

    pendingDeleteRecord?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRecord = null },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = StatusExpense) },
            title = { Text(if (bn) "পুরোনো ব্যাকআপ মুছবেন?" else "Delete Obsolete Backup?") },
            text = { Text("${target.summaryNote}\nSHA-256: ${target.checksumSha256.take(16)}...") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StatusExpense),
                    onClick = {
                        val toDel = target
                        pendingDeleteRecord = null
                        onDeleteBackupRecord(toDel)
                    },
                    modifier = Modifier.testTag("confirm_single_backup_delete_button")
                ) {
                    Text(if (bn) "মুছে ফেলুন" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRecord = null }) {
                    Text(if (bn) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun BackupStatPill(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RetentionStepperRow(
    label: String,
    value: Int,
    enabled: Boolean,
    tagPrefix: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                enabled = enabled,
                onClick = onDecrease,
                modifier = Modifier.size(48.dp).testTag("${tagPrefix}_dec")
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease", modifier = Modifier.size(18.dp))
            }
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            IconButton(
                enabled = enabled,
                onClick = onIncrease,
                modifier = Modifier.size(48.dp).testTag("${tagPrefix}_inc")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Increase", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun MigrationChecklistRow(ok: Boolean, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(
            imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = if (ok) StatusIncome else StatusWarning,
            modifier = Modifier.size(16.dp)
        )
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}
