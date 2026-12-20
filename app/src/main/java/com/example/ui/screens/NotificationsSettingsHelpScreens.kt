package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.example.data.model.AppLanguage
import com.example.data.model.AppNotification
import com.example.data.model.AppVersionManager
import com.example.data.model.AuditLogEntry
import com.example.data.model.NotificationCategory
import com.example.data.model.PhoneAuthProviderType
import com.example.data.model.PhoneIdentityEngine
import com.example.data.model.PhonePasswordAccountEngine
import com.example.data.model.ThemePreference
import com.example.data.model.UserProfileSettings
import com.example.data.model.UserRole
import com.example.data.model.WorkspaceMember
import com.example.ui.i18n.BilingualStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.DeepRoyalBlue
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.MutedGold
import com.google.firebase.auth.PhoneAuthCredential

@Composable
fun NotificationsScreen(
    language: AppLanguage,
    notifications: List<AppNotification>,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: (List<String>) -> Unit = {}
) {
    val strings = BilingualStrings.get(language)
    val bn = language == AppLanguage.BENGALI
    var selectedCategory by remember { mutableStateOf("ALL") }
    var unreadOnly by remember { mutableStateOf(false) }
    val filteredNotifications = remember(notifications, selectedCategory, unreadOnly) {
        notifications.filter { n ->
            val catOk = selectedCategory == "ALL" || n.category.equals(selectedCategory, ignoreCase = true)
            val readOk = !unreadOnly || !n.read
            catOk && readOk
        }
    }
    val unreadIds = remember(notifications) { notifications.filter { !it.read }.map { it.id } }

    if (notifications.isEmpty()) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            EmptyRegisterState(strings.emptyStateTitle, strings.emptyStateHint, Icons.Filled.Notifications)
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("notifications_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (bn) "বিজ্ঞপ্তি (${filteredNotifications.size})" else "Notifications (${filteredNotifications.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (unreadIds.isNotEmpty()) {
                        TextButton(
                            onClick = { onMarkAllRead(unreadIds) },
                            modifier = Modifier.testTag("mark_all_read_button")
                        ) {
                            Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (bn) "সব পঠিত (${unreadIds.size})" else "Mark All Read (${unreadIds.size})")
                        }
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = unreadOnly,
                        onClick = { unreadOnly = !unreadOnly },
                        label = { Text(if (bn) "অপঠিত (${unreadIds.size})" else "Unread Only (${unreadIds.size})") },
                        modifier = Modifier.testTag("notif_filter_unread_only")
                    )
                    FilterChip(
                        selected = selectedCategory == "ALL",
                        onClick = { selectedCategory = "ALL" },
                        label = { Text(strings.allFilter) }
                    )
                    NotificationCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat.name,
                            onClick = { selectedCategory = cat.name },
                            label = { Text(cat.name, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("notif_filter_${cat.name.lowercase()}")
                        )
                    }
                }
            }
        }
        if (filteredNotifications.isEmpty()) {
            item {
                EmptyRegisterState(
                    title = if (bn) "এই বিভাগে কোনো বিজ্ঞপ্তি নেই" else "No notifications in this category",
                    hint = if (bn) "অন্য ফিল্টার বা 'সবগুলো' নির্বাচন করুন।" else "Select another category or 'All'.",
                    icon = Icons.Filled.Notifications
                )
            }
        } else {
            items(filteredNotifications, key = { it.id }) { notif ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (notif.read) MaterialTheme.colorScheme.surface
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Notifications, contentDescription = null, tint = if (notif.read) MaterialTheme.colorScheme.onSurfaceVariant else DeepForestGreen)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${notif.category} • ${notif.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(notif.body, style = MaterialTheme.typography.bodySmall)
                        }
                        if (!notif.read) {
                            IconButton(
                                onClick = { onMarkRead(notif.id) },
                                modifier = Modifier.testTag("mark_read_${notif.id}")
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = "Mark Read")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    language: AppLanguage,
    themePreference: ThemePreference,
    profile: UserProfileSettings?,
    members: List<WorkspaceMember>,
    auditLogs: List<AuditLogEntry>,
    loginHistory: List<String>,
    pendingBackupJson: String?,
    onClearBackupJson: () -> Unit,
    onToggleLanguage: () -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    onSaveSettings: (String, String, String, UserRole, String, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, Long, Long) -> Unit,
    onSaveMember: (WorkspaceMember) -> Unit,
    onDeleteMember: (String) -> Unit,
    onRequestBackupExport: () -> Unit,
    onRestoreBackupJson: (String) -> Unit,
    onPurgeData: () -> Unit,
    onDeleteAccount: () -> Unit,
    onSignOut: () -> Unit,
    onOpenBackupCenter: () -> Unit = {},
    onOpenSystemAdmin: () -> Unit = {},
    phoneProviderConfig: Pair<PhoneAuthProviderType, Boolean> = PhoneAuthProviderType.FIREBASE_PHONE_AUTH to true,
    onCheckPhoneAvailable: suspend (String) -> Result<Boolean> = { Result.success(true) },
    onLinkOrUpdateMobile: (
        credential: PhoneAuthCredential,
        e164: String,
        dialCode: String,
        isUpdate: Boolean,
        previousHash: String?,
        onDone: (Result<String>) -> Unit
    ) -> Unit = { _, _, _, _, _, _ -> },
    onUnlinkMobile: () -> Unit = {},
    onLinkGoogleAccount: () -> Unit = {},
    onSavePhoneProviderConfig: (PhoneAuthProviderType, Boolean) -> Unit = { _, _ -> },
    isLocalPhoneSession: Boolean = false,
    onChangePassword: (String, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onUpdatePhoneWithPassword: (String, String, String, (Result<String>) -> Unit) -> Unit = { _, _, _, _ -> },
    onLinkMobilePassword: (String, String, String, String, (Result<String>) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onLinkGoogleCloudSync: () -> Unit = {},
    onOpenQrScanner: () -> Unit = {},
    onSaveFullSettings: ((String, String, String, UserRole, String, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, Long, Long) -> Unit)? = null
) {
    val context = LocalContext.current
    val strings = BilingualStrings.get(language)
    val bn = language == AppLanguage.BENGALI

    var displayName by remember(profile) { mutableStateOf(profile?.displayName ?: "Administrator") }
    var workspaceName by remember(profile) { mutableStateOf(profile?.workspaceName ?: "E-Register") }
    var workspaceLabel by remember(profile) { mutableStateOf(profile?.workspaceLabel ?: "Primary Workspace") }
    var activeRole by remember(profile) { mutableStateOf(profile?.roleEnum() ?: UserRole.ADMIN) }
    var openingBalanceTaka by remember(profile) {
        mutableStateOf(((profile?.openingBalancePaisa ?: 0L) / 100.0).toString())
    }
    var mfaEnabled by remember(profile) { mutableStateOf(profile?.mfaEnabled ?: false) }
    var notifyTasks by remember(profile) { mutableStateOf(profile?.notifyTasks ?: true) }
    var notifyDeadlines by remember(profile) { mutableStateOf(profile?.notifyDeadlines ?: true) }
    var notifyBackup by remember(profile) { mutableStateOf(profile?.notifyBackup ?: true) }
    var notifySync by remember(profile) { mutableStateOf(profile?.notifySync ?: true) }
    var notifyDocs by remember(profile) { mutableStateOf(profile?.notifyDocs ?: true) }
    var notifyWorkflow by remember(profile) { mutableStateOf(profile?.notifyWorkflow ?: true) }
    var notifyMaintenance by remember(profile) { mutableStateOf(profile?.notifyMaintenance ?: true) }
    var notifyCertificates by remember(profile) { mutableStateOf(profile?.notifyCertificates ?: true) }
    var retentionDays by remember(profile) { mutableStateOf((profile?.retentionDays ?: 365L).toString()) }
    var sessionTimeoutMinutes by remember(profile) { mutableStateOf(profile?.sessionTimeoutMinutes ?: 60L) }

    var showAddMemberDialog by remember { mutableStateOf(false) }
    var showPurgeConfirm by remember { mutableStateOf(false) }
    var showDeleteAccountConfirm by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showUpdatePhoneDialog by remember { mutableStateOf(false) }
    var showLinkMobilePwDialog by remember { mutableStateOf(false) }
    var showChangelogDialog by remember { mutableStateOf(false) }
    var identityDialogError by remember { mutableStateOf<String?>(null) }
    var identityDialogBusy by remember { mutableStateOf(false) }
    val versionStatus = remember { AppVersionManager.evaluateUpdateStatus() }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingBackupJson
        if (uri != null && json != null) {
            context.contentResolver.openOutputStream(uri)?.use { os ->
                os.write(json.toByteArray())
            }
            onClearBackupJson()
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!content.isNullOrBlank()) {
                onRestoreBackupJson(content)
            }
        }
    }

    LaunchedEffect(pendingBackupJson) {
        if (pendingBackupJson != null) {
            createBackupLauncher.launch("e_register_backup.json")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand Identity, Version Management & Free Quota Policy
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                border = BorderStroke(1.dp, DeepRoyalBlue.copy(alpha = 0.35f)),
                modifier = Modifier.testTag("settings_version_management_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BrandLogoBadge(size = 42.dp, cornerRadius = 11.dp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (bn) "অ্যাপ ভার্সন ও আপডেট তথ্য" else "App Version & Update Info",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DeepRoyalBlue
                                )
                                Text(
                                    text = "v${versionStatus.currentVersion} (Build ${versionStatus.currentBuild}) • ${versionStatus.releaseDate}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = EmeraldAccent.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (versionStatus.updateAvailable) {
                                    if (bn) "আপডেট পাওয়া গেছে" else "Update Ready"
                                } else {
                                    if (bn) "সর্বশেষ" else "Up to Date"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldAccent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = if (bn) {
                            "• ন্যূনতম সমর্থিত সংস্করণ: v${versionStatus.minSupportedVersion} (Build ${versionStatus.minSupportedBuild})\n" +
                                "• বিতরণ মাধ্যম: ${versionStatus.distributionChannel} (যাচাই ছাড়া স্বয়ংক্রিয় APK আপডেট দাবি করা হয় না)\n" +
                                "• সকল ৮টি নোটবুক ডিজাইন, ১০টি রেজিস্টার টেমপ্লেট ও প্রিন্ট সম্পূর্ণ বিনামূল্যে • ক্লাউড কোটা (Spark): ৫০k রিড/দিন, ২০k রাইট/দিন, ১ GiB ডকুমেন্ট।"
                        } else {
                            "• Minimum Supported Version: v${versionStatus.minSupportedVersion} (Build ${versionStatus.minSupportedBuild})\n" +
                                "• Distribution Channel: ${versionStatus.distributionChannel} (updates install manually via verified release/Play Store)\n" +
                                "• All 8 notebook designs, 10 templates, and exports are 100% free • Spark quotas: 50k reads/day, 20k writes/day, 1 GiB store."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        onClick = { showChangelogDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("open_changelog_dialog_button")
                    ) {
                        Text(if (bn) "চেঞ্জলগ ও রিলিজ নোট দেখুন" else "View Version Changelog & Release Notes")
                    }
                }
            }
        }

        // Smart QR Code Scanner (Wi-Fi, Website & Public QR)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, DeepForestGreen.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("settings_open_qr_scanner_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = DeepForestGreen)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (bn) "কিউআর কোড স্ক্যানার (Wi-Fi ও ওয়েবসাইট)" else "QR Code Scanner (Wi-Fi & Public URL)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = DeepForestGreen
                        )
                    }
                    Text(
                        text = if (bn) {
                            "ওয়াইফাই QR কোড স্ক্যান করে নেটওয়ার্কের নাম (SSID) ও পাসওয়ার্ড বের করুন, অথবা ওয়েবসাইট / পাবলিক QR কোডের সঠিক লিংক ও তথ্য দেখুন।"
                        } else {
                            "Open the live camera or gallery scanner to extract Wi-Fi network names & passwords, website links, or public verification QR details."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onOpenQrScanner,
                        colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                        modifier = Modifier.fillMaxWidth().testTag("settings_open_qr_scanner_button")
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (bn) "কিউআর কোড স্ক্যানার খুলুন" else "Open QR Code Scanner")
                    }
                }
            }
        }

        // Profile, Workspace & Role Permissions
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (bn) "প্রোফাইল ও ওয়ার্কস্পেস সেটিংস" else "Profile & Workspace Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (!profile?.email.isNullOrBlank()) {
                        Text(
                            text = if (bn) "যাচাইকৃত Google ইমেইল: ${profile?.email}" else "Verified Google Account: ${profile?.email}",
                            style = MaterialTheme.typography.labelMedium,
                            color = DeepForestGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text(if (bn) "নাম" else "Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = workspaceName, onValueChange = { workspaceName = it }, label = { Text(if (bn) "রেজিস্টার ওয়ার্কস্পেসের নাম" else "Workspace Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = workspaceLabel, onValueChange = { workspaceLabel = it }, label = { Text(if (bn) "ওয়ার্কস্পেস বিভাগ/লেবেল" else "Workspace Desk / Selection Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = openingBalanceTaka,
                        onValueChange = { openingBalanceTaka = it },
                        label = { Text("${strings.openingBalance} (BDT)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(if (bn) "সফটওয়্যার অ্যাক্সেস ভূমিকা (শুধু অ্যাপের অনুমতির জন্য)" else "Software Access Level (App permissions only)", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UserRole.entries.forEach { role ->
                            FilterChip(
                                selected = activeRole == role,
                                onClick = { activeRole = role },
                                label = { Text(roleLocalizedLabel(role, language)) },
                                modifier = Modifier.testTag("settings_role_${role.name.lowercase()}")
                            )
                        }
                    }

                    Text(if (bn) "থিম ও ভাষা" else "Theme & Language", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemePreference.entries.forEach { t ->
                            FilterChip(selected = themePreference == t, onClick = { onSelectTheme(t) }, label = { Text(t.name) })
                        }
                        OutlinedButton(onClick = onToggleLanguage) { Text(strings.languageLabel) }
                    }
                }
            }
        }

        // Identity, Mobile+Password Credentials & Cloud Sync
        item {
            val hasPhoneLinked = profile?.phoneVerified == true && !profile.phoneMasked.isNullOrBlank()
            val hasGoogleLinked = !profile?.email.isNullOrBlank() ||
                (profile?.authProviders?.contains("google.com") == true)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.testTag("identity_mobile_linking_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (bn) "পরিচয়, মোবাইল নম্বর ও পাসওয়ার্ড" else "Identity, Mobile Number & Password",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (hasPhoneLinked) {
                            if (bn) "নিবন্ধিত মোবাইল নম্বর: ${profile?.phoneMasked}" else "Registered Mobile: ${profile?.phoneMasked}"
                        } else {
                            if (bn) "মোবাইল+পাসওয়ার্ড লগইন এখনও যুক্ত করা হয়নি।" else "Mobile + Password login not set yet."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (hasPhoneLinked) DeepForestGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )

                    if (isLocalPhoneSession || hasPhoneLinked) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    identityDialogError = null
                                    showChangePasswordDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                                modifier = Modifier.weight(1f).testTag("change_password_button")
                            ) {
                                Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (bn) "পাসওয়ার্ড পরিবর্তন" else "Change Password")
                            }
                            OutlinedButton(
                                onClick = {
                                    identityDialogError = null
                                    showUpdatePhoneDialog = true
                                },
                                modifier = Modifier.weight(1f).testTag("update_mobile_button")
                            ) {
                                Icon(Icons.Filled.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (bn) "নম্বর পরিবর্তন" else "Update Mobile")
                            }
                        }
                    } else {
                        Button(
                            onClick = {
                                identityDialogError = null
                                showLinkMobilePwDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                            modifier = Modifier.fillMaxWidth().testTag("link_mobile_password_button")
                        ) {
                            Icon(Icons.Filled.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (bn) "মোবাইল নম্বর ও পাসওয়ার্ড যুক্ত করুন" else "Set Up Mobile & Password Login")
                        }
                    }

                    if (isLocalPhoneSession && !hasGoogleLinked) {
                        OutlinedButton(
                            onClick = onLinkGoogleCloudSync,
                            modifier = Modifier.fillMaxWidth().testTag("link_google_sync_button")
                        ) {
                            Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (bn) "Google ক্লাউড সিঙ্ক যুক্ত করুন (ঐচ্ছিক)" else "Connect Google Cloud Sync (Optional)")
                        }
                    } else if (!hasGoogleLinked) {
                        OutlinedButton(
                            onClick = onLinkGoogleAccount,
                            modifier = Modifier.fillMaxWidth().testTag("link_google_button")
                        ) {
                            Text(if (bn) "অ্যাকাউন্ট রিকভারির জন্য Google যুক্ত করুন" else "Link Google Account for Recovery")
                        }
                    }

                    Text(
                        text = if (bn) {
                            "নিরাপত্তা: পাসওয়ার্ড কখনই প্লেইনটেক্সটে সংরক্ষিত হয় না (PBKDF2-SHA256 হ্যাশিং ব্যবহৃত)।"
                        } else {
                            "Security: Passwords are never stored in plaintext (secured via PBKDF2-HMAC-SHA256)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Security, MFA & Notifications
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = DeepForestGreen)
                        Spacer(Modifier.width(8.dp))
                        Text(if (bn) "নিরাপত্তা ও বিজ্ঞপ্তি" else "Security & Notifications", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    SettingToggleRow(if (bn) "অতিরিক্ত নিরাপত্তা যাচাই (MFA)" else "Multi-Factor Security Prompt", mfaEnabled) { mfaEnabled = it }
                    SettingToggleRow(if (bn) "অপেক্ষমাণ কাজের সতর্কতা" else "Pending Task Alerts", notifyTasks) { notifyTasks = it }
                    SettingToggleRow(if (bn) "সময়সীমা রিমাইন্ডার" else "Upcoming Deadline Alerts", notifyDeadlines) { notifyDeadlines = it }
                    SettingToggleRow(if (bn) "ব্যাকআপ স্ট্যাটাস" else "Backup Status Alerts", notifyBackup) { notifyBackup = it }
                    SettingToggleRow(if (bn) "সিঙ্ক ত্রুটি সতর্কতা" else "Sync Failure Alerts", notifySync) { notifySync = it }
                    SettingToggleRow(if (bn) "নথি আপডেট" else "Document Update Alerts", notifyDocs) { notifyDocs = it }
                    SettingToggleRow(if (bn) "প্রতিবেদন ও কর্মপ্রবাহ সতর্কতা" else "Workflow & Report Approvals", notifyWorkflow) { notifyWorkflow = it }
                    SettingToggleRow(
                        label = if (bn) "সিস্টেম মেইনটেন্যান্স সতর্কতা" else "Maintenance & System Alerts",
                        checked = notifyMaintenance,
                        tag = "setting_notify_maintenance"
                    ) { notifyMaintenance = it }
                    SettingToggleRow(
                        label = if (bn) "সার্টিফিকেট অবস্থা সতর্কতা" else "Certificate Status Alerts",
                        checked = notifyCertificates,
                        tag = "setting_notify_certificates"
                    ) { notifyCertificates = it }

                    OutlinedTextField(
                        value = retentionDays,
                        onValueChange = { retentionDays = it },
                        label = { Text(if (bn) "তথ্য সংরক্ষণ মেয়াদ (দিন)" else "Data Retention (Days)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(strings.sessionTimeoutLabel, style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15L, 30L, 60L, 240L).forEach { mins ->
                            FilterChip(
                                selected = sessionTimeoutMinutes == mins,
                                onClick = { sessionTimeoutMinutes = mins },
                                label = { Text("${mins}m") }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val ret = retentionDays.toLongOrNull() ?: 365L
                            val fullCb = onSaveFullSettings
                            if (fullCb != null) {
                                fullCb(
                                    displayName,
                                    workspaceName,
                                    workspaceLabel,
                                    activeRole,
                                    openingBalanceTaka,
                                    mfaEnabled,
                                    notifyTasks,
                                    notifyDeadlines,
                                    notifyBackup,
                                    notifySync,
                                    notifyDocs,
                                    notifyWorkflow,
                                    notifyMaintenance,
                                    notifyCertificates,
                                    ret,
                                    sessionTimeoutMinutes
                                )
                            } else {
                                onSaveSettings(
                                    displayName,
                                    workspaceName,
                                    workspaceLabel,
                                    activeRole,
                                    openingBalanceTaka,
                                    mfaEnabled,
                                    notifyTasks,
                                    notifyDeadlines,
                                    notifyBackup,
                                    notifySync,
                                    notifyDocs,
                                    notifyWorkflow,
                                    ret,
                                    sessionTimeoutMinutes
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                        modifier = Modifier.fillMaxWidth().testTag("save_settings_button")
                    ) {
                        Text(strings.save)
                    }
                }
            }
        }

        // Role Access Members (Admin Only)
        if (activeRole.canManageSettings()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitleRow(
                            title = if (bn) "অনুমোদিত ব্যবহারকারী তালিকা" else "Workspace Access Permissions",
                            actionLabel = if (bn) "যুক্ত করুন" else "Add",
                            onActionClick = { showAddMemberDialog = true }
                        )
                        if (members.isEmpty()) {
                            Text(if (bn) "শুধু আপনি (অ্যাডমিন) যুক্ত আছেন।" else "Only workspace Administrator configured.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            members.forEach { m ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${m.memberName} (${m.role})", style = MaterialTheme.typography.titleSmall)
                                        Text(m.memberEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { onDeleteMember(m.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Backup, Restore & Data Deletion
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (bn) "ব্যাকআপ ও তথ্য ব্যবস্থাপনা" else "Backup, Export & Data Control", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Button(
                        onClick = onOpenBackupCenter,
                        colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                        modifier = Modifier.fillMaxWidth().testTag("settings_open_backup_center")
                    ) {
                        Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.backupCenter)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onRequestBackupExport, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.exportBackupJson)
                        }
                        OutlinedButton(
                            onClick = { restoreBackupLauncher.launch(arrayOf("application/json")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.restoreBackupJson)
                        }
                    }
                    OutlinedButton(
                        onClick = { showPurgeConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.purgeData)
                    }
                    OutlinedButton(
                        onClick = { showDeleteAccountConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().testTag("delete_account_button")
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.deleteAccount)
                    }
                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().testTag("sign_out_button")
                    ) {
                        Text(strings.signOut)
                    }
                }
            }
        }

        // Login Activity & Admin-Restricted Audit Logs
        item {
            val isAuthorizedAdmin = (profile?.roleEnum() ?: activeRole).isAdminOrSuper()
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.History, contentDescription = null, tint = MutedGold)
                        Spacer(Modifier.width(8.dp))
                        Text(if (bn) "লগইন ও অডিট ইতিহাস" else "Login Activity & Audit Logs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    loginHistory.take(4).forEach { entry ->
                        Text("• $entry", style = MaterialTheme.typography.bodySmall)
                    }
                    if (!isAuthorizedAdmin) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 6.dp).testTag("audit_logs_admin_restricted")
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (bn) "অডিট লগ দেখতে অ্যাডমিনিস্ট্রেটর অনুমতি প্রয়োজন।" else "Administrator access required to inspect immutable audit logs.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        auditLogs.take(10).forEach { log ->
                            val verTrail = if (log.previousVersionRef.isNotBlank() || log.newVersionRef.isNotBlank()) {
                                " (${log.previousVersionRef.ifBlank { "-" }} -> ${log.newVersionRef.ifBlank { "-" }})"
                            } else ""
                            Text(
                                text = "[${log.module}] ${log.action}: ${log.summary}$verTrail",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddMemberDialog) {
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(UserRole.EDITOR) }
        AlertDialog(
            onDismissRequest = { showAddMemberDialog = false },
            title = { Text(if (bn) "সদস্য যুক্ত করুন" else "Add Authorized Member") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (bn) "নাম" else "Name") }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        UserRole.entries.forEach { r ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.name) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank() && email.contains("@")) {
                        onSaveMember(WorkspaceMember(memberName = name, memberEmail = email, role = role.name))
                        showAddMemberDialog = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAddMemberDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showPurgeConfirm) {
        ConfirmActionDialog(
            title = strings.purgeData,
            message = if (bn) "নোট, সভা, কার্যক্রম, সিদ্ধান্ত ও আর্কাইভ মেটাডাটা মুছে ফেলা হবে (আর্থিক ও অডিট রেকর্ড সুরক্ষিত থাকবে)।" else "Mutable notes, meetings, activities, decisions, and archive metadata will be deleted (financial & audit trails are preserved).",
            confirmText = strings.delete,
            cancelText = strings.cancel,
            onConfirm = {
                onPurgeData()
                showPurgeConfirm = false
            },
            onDismiss = { showPurgeConfirm = false }
        )
    }

    if (showDeleteAccountConfirm) {
        ConfirmActionDialog(
            title = strings.deleteAccount,
            message = if (bn) "আপনার অ্যাকাউন্ট প্রোফাইল ও মুছে ফেলাযোগ্য সকল ওয়ার্কস্পেস রেকর্ড স্থায়ীভাবে মুছে ফেলা হবে। এই কাজটি আর ফিরিয়ে আনা যাবে না।" else "Your user profile, designs, templates, and deletable workspace records will be permanently removed alongside Firebase account deletion.",
            confirmText = strings.deleteAccount,
            cancelText = strings.cancel,
            onConfirm = {
                showDeleteAccountConfirm = false
                onDeleteAccount()
            },
            onDismiss = { showDeleteAccountConfirm = false }
        )
    }

    if (showChangePasswordDialog) {
        var curPw by remember { mutableStateOf("") }
        var newPw by remember { mutableStateOf("") }
        var confirmPw by remember { mutableStateOf("") }
        var showPw by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!identityDialogBusy) showChangePasswordDialog = false },
            title = { Text(if (bn) "পাসওয়ার্ড পরিবর্তন করুন" else "Change Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!identityDialogError.isNullOrBlank()) {
                        Text(identityDialogError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedTextField(
                        value = curPw,
                        onValueChange = { curPw = it },
                        label = { Text(if (bn) "বর্তমান পাসওয়ার্ড" else "Current Password") },
                        visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPw,
                        onValueChange = { newPw = it },
                        label = { Text(if (bn) "নতুন পাসওয়ার্ড (কমপক্ষে ৮ অক্ষর)" else "New Password (min 8 chars)") },
                        visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPw = !showPw }) {
                                Icon(if (showPw) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = null)
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPw,
                        onValueChange = { confirmPw = it },
                        label = { Text(if (bn) "নতুন পাসওয়ার্ড পুনরায় দিন" else "Confirm New Password") },
                        visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !identityDialogBusy,
                    onClick = {
                        identityDialogError = null
                        identityDialogBusy = true
                        onChangePassword(curPw, newPw, confirmPw) { res ->
                            identityDialogBusy = false
                            if (res.isSuccess) showChangePasswordDialog = false
                            else identityDialogError = res.exceptionOrNull()?.localizedMessage
                        }
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(enabled = !identityDialogBusy, onClick = { showChangePasswordDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showUpdatePhoneDialog) {
        var curPw by remember { mutableStateOf("") }
        var newPhone by remember { mutableStateOf("") }
        var selectedCountry by remember { mutableStateOf(PhoneIdentityEngine.supportedCountries.first()) }
        var menuOpen by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!identityDialogBusy) showUpdatePhoneDialog = false },
            title = { Text(if (bn) "মোবাইল নম্বর পরিবর্তন করুন" else "Update Mobile Number") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!identityDialogError.isNullOrBlank()) {
                        Text(identityDialogError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            OutlinedButton(onClick = { menuOpen = true }) {
                                Text(selectedCountry.dialCode)
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                PhoneIdentityEngine.supportedCountries.forEach { opt ->
                                    DropdownMenuItem(
                                        text = { Text("${opt.dialCode} • ${if (bn) opt.nameBn else opt.nameEn}") },
                                        onClick = { selectedCountry = opt; menuOpen = false }
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = newPhone,
                            onValueChange = { newPhone = it },
                            label = { Text(if (bn) "নতুন মোবাইল নম্বর" else "New Mobile Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = curPw,
                        onValueChange = { curPw = it },
                        label = { Text(if (bn) "পাসওয়ার্ড দিয়ে নিশ্চিত করুন" else "Confirm With Current Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !identityDialogBusy,
                    onClick = {
                        identityDialogError = null
                        identityDialogBusy = true
                        onUpdatePhoneWithPassword(curPw, newPhone, selectedCountry.dialCode) { res ->
                            identityDialogBusy = false
                            if (res.isSuccess) showUpdatePhoneDialog = false
                            else identityDialogError = res.exceptionOrNull()?.localizedMessage
                        }
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(enabled = !identityDialogBusy, onClick = { showUpdatePhoneDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showLinkMobilePwDialog) {
        var phone by remember { mutableStateOf("") }
        var pw by remember { mutableStateOf("") }
        var confirmPw by remember { mutableStateOf("") }
        var selectedCountry by remember { mutableStateOf(PhoneIdentityEngine.supportedCountries.first()) }
        var menuOpen by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!identityDialogBusy) showLinkMobilePwDialog = false },
            title = { Text(if (bn) "মোবাইল নম্বর ও পাসওয়ার্ড যুক্ত করুন" else "Set Up Mobile & Password Login") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!identityDialogError.isNullOrBlank()) {
                        Text(identityDialogError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            OutlinedButton(onClick = { menuOpen = true }) {
                                Text(selectedCountry.dialCode)
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                PhoneIdentityEngine.supportedCountries.forEach { opt ->
                                    DropdownMenuItem(
                                        text = { Text("${opt.dialCode} • ${if (bn) opt.nameBn else opt.nameEn}") },
                                        onClick = { selectedCountry = opt; menuOpen = false }
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text(if (bn) "মোবাইল নম্বর" else "Mobile Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = pw,
                        onValueChange = { pw = it },
                        label = { Text(if (bn) "পাসওয়ার্ড (কমপক্ষে ৮ অক্ষর)" else "Password (min 8 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPw,
                        onValueChange = { confirmPw = it },
                        label = { Text(if (bn) "কনফার্ম পাসওয়ার্ড (পুনরায় দিন)" else "Confirm Password (Re-enter)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !identityDialogBusy,
                    onClick = {
                        identityDialogError = null
                        identityDialogBusy = true
                        onLinkMobilePassword(phone, selectedCountry.dialCode, pw, confirmPw) { res ->
                            identityDialogBusy = false
                            if (res.isSuccess) showLinkMobilePwDialog = false
                            else identityDialogError = res.exceptionOrNull()?.localizedMessage
                        }
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(enabled = !identityDialogBusy, onClick = { showLinkMobilePwDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showChangelogDialog) {
        AlertDialog(
            onDismissRequest = { showChangelogDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrandLogoBadge(size = 30.dp, cornerRadius = 8.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(if (bn) "সংস্করণ চেঞ্জলগ" else "Release Changelog")
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().testTag("changelog_dialog_body"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppVersionManager.changelog.forEach { entry ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "v${entry.versionName} (Build ${entry.buildNumber}) • ${entry.releaseDate}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = DeepRoyalBlue
                            )
                            Text(
                                text = if (bn) entry.titleBn else entry.titleEn,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            (if (bn) entry.highlightsBn else entry.highlightsEn).forEach { hl ->
                                Text("• $hl", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showChangelogDialog = false }) {
                    Text(if (bn) "বন্ধ করুন" else "Close")
                }
            }
        )
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    tag: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (tag != null) Modifier.testTag(tag) else Modifier
        )
    }
}

@Composable
fun HelpGuideScreen(language: AppLanguage) {
    val bn = language == AppLanguage.BENGALI
    val sections = if (bn) {
        listOf(
            "১. পরিচিতি ও নিরাপত্তা" to "ই-রেজিস্টার (E-Register) একটি নিরাপদ, দ্বিভাষিক প্রশাসনিক নোটবুক ও হিসাব রেজিস্টার। কোনো ব্যক্তিগত রাজনৈতিক বা ধর্মীয় প্রোফাইল সংরক্ষণ করা হয় না।",
            "২. নোটবুক ও অফলাইন খসড়া" to "ইন্টারনেট না থাকলেও নোট খসড়া হিসেবে সংরক্ষণ করা যায়। পুনরায় অনলাইনে আসলে ড্যাশবোর্ড থেকে সিঙ্ক ও বিরোধ সমাধান করা যাবে।",
            "৩. আর্থিক রেজিস্টার (BDT ৳)" to "বর্তমান স্থিতি = প্রারম্ভিক জের + মোট আয় - মোট ব্যয়। আর্থিক রেকর্ড নীরবে পরিবর্তন বা মুছে ফেলা যায় না; প্রতিটি সংশোধন অডিট ইতিহাসে সংরক্ষিত থাকে।",
            "৪. প্রিন্ট সেন্টার (A4 / A5)" to "১০টি রেজিস্টার টেমপ্লেট, পোর্ট্রেট/ল্যান্ডস্কেপ, বাংলা ফন্ট এম্বেডিং, স্বাক্ষরের ঘর, পৃষ্ঠা নম্বর ও সরাসরি PDF ডাউনলোড সুবিধা রয়েছে।",
            "৫. স্মার্ট রিসার্চ ও স্টুডিও" to "Google Search গ্রাউন্ডিং দিয়ে সর্বশেষ তথ্য যাচাই করুন এবং ১:১ থেকে ২১:৯ অনুপাতে কভার বা ব্যানার তৈরি করুন।"
        )
    } else {
        listOf(
            "1. Overview & Privacy" to "E-Register is a bilingual administrative documentation and bookkeeping app. No ideological, religious, or political profiling is collected.",
            "2. Digital Notebook & Offline Sync" to "Draft notes offline anytime. When connectivity returns, sync drafts or resolve timestamp conflicts cleanly from the Dashboard.",
            "3. Financial Bookkeeping (BDT ৳)" to "Current Balance = Opening Balance + Total Income - Total Expenditure. Amounts cannot be silently overwritten or deleted; corrections record an immutable audit trail.",
            "4. Professional Print Center (A4 / A5)" to "Includes 10 physical-register templates, Portrait/Landscape modes, embedded Bengali/English fonts, repeated table headers, signature lines, PDF export, and Android PrintManager integration.",
            "5. Smart Research & Visual Studio" to "Verify current circulars and exchange rates with Google Search Grounding and generate assets across 8 aspect ratios (1:1 to 21:9)."
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(sections) { (title, body) ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.HelpOutline, contentDescription = null, tint = DeepForestGreen)
                        Spacer(Modifier.width(8.dp))
                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(body, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
