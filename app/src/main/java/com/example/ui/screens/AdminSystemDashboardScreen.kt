package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ActivityRecord
import com.example.data.model.AdminReport
import com.example.data.model.AdminSystemOverview
import com.example.data.model.AggregateAnalyticsBucket
import com.example.data.model.AggregateAnalyticsSummary
import com.example.data.model.AnalyticsGranularity
import com.example.data.model.AppLanguage
import com.example.data.model.ArchiveDocument
import com.example.data.model.AuditLogEntry
import com.example.data.model.FinancialTransaction
import com.example.data.model.MeetingRecord
import com.example.data.model.Phase9AdminAnalyticsEngine
import com.example.data.model.QaItemStatus
import com.example.data.model.ReleaseReadinessEngine
import com.example.data.model.SystemMaintenanceLog
import com.example.data.model.UserProfileSettings
import com.example.data.model.UserRole
import com.example.data.model.WorkspaceMember
import com.example.security.AppHealthMonitor
import com.example.security.SecurityRulesAuditEngine
import com.example.security.SecurityRulesAuditReport
import androidx.compose.ui.graphics.Brush
import com.example.ui.i18n.BilingualStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.DeepRoyalBlue
import com.example.ui.theme.DeepRoyalBlueDark
import com.example.ui.theme.DeepRoyalBlueLight
import com.example.ui.theme.EmeraldAccentLight
import com.example.ui.theme.MutedGold
import com.example.ui.theme.StatusExpense
import com.example.ui.theme.StatusIncome
import com.example.ui.theme.StatusWarning
import java.util.Locale

private enum class AdminConsoleTab(val labelBn: String, val labelEn: String) {
    OVERVIEW("সিস্টেম ওভারভিউ", "Overview"),
    ANALYTICS("অ্যানালিটিক্স ও এক্সপোর্ট", "Analytics"),
    STORAGE("স্টোরেজ ও কোটা", "Storage"),
    AUTOMATION("অটোমেশন ও লগ", "Automation"),
    RBAC("ভূমিকা ও অডিট", "RBAC & Audit"),
    QA_RELEASE("QA ও রিলিজ", "QA & Release");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn
}

@Composable
fun AdminSystemDashboardScreen(
    language: AppLanguage,
    userRole: UserRole,
    profile: UserProfileSettings?,
    overview: AdminSystemOverview,
    documents: List<ArchiveDocument>,
    reports: List<AdminReport>,
    meetings: List<MeetingRecord>,
    activities: List<ActivityRecord>,
    transactions: List<FinancialTransaction>,
    members: List<WorkspaceMember>,
    auditLogs: List<AuditLogEntry>,
    systemLogs: List<SystemMaintenanceLog>,
    onSaveAutomationPrefs: (Boolean, Boolean, Boolean, Long) -> Unit,
    onRunAutomatedBackupCheck: () -> Unit,
    onRunDeadlineReminders: () -> Unit,
    onRetrySystemLog: (SystemMaintenanceLog) -> Unit,
    onExportAnalyticsXlsx: (AnalyticsGranularity, String, String) -> Unit,
    onOpenSettings: () -> Unit,
    securityAuditReport: SecurityRulesAuditReport? = null,
    onRunSecurityAudit: () -> Unit = {},
    onLockSessionNow: () -> Unit = {},
    onExportAnalyticsPdf: (AnalyticsGranularity, String, String, Boolean) -> Unit = { _, _, _, _ -> }
) {
    val bn = language == AppLanguage.BENGALI
    val strings = BilingualStrings.get(language)
    val healthSnapshot by AppHealthMonitor.snapshot.collectAsStateWithLifecycle()

    if (!userRole.isAdminOrSuper()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .testTag("admin_dashboard_restricted"),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = StatusExpense,
                modifier = Modifier.size(48.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (bn) "অ্যাডমিন ও সিস্টেম কন্ট্রোল সীমাবদ্ধ" else "Administrator Access Required",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (bn) {
                    "এই প্যানেলটি কেবল অ্যাডমিনিস্ট্রেটর বা সুপার অ্যাডমিন ভূমিকার জন্য অনুমোদিত। বর্তমান ভূমিকা: ${roleLocalizedLabel(userRole, language)}"
                } else {
                    "System administration, storage controls, RBAC audit logs, and automation rules require Administrator or Super Administrator access. Active role: ${userRole.name}"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    var activeTab by remember { mutableStateOf(AdminConsoleTab.OVERVIEW) }
    var granularity by remember { mutableStateOf(AnalyticsGranularity.MONTHLY) }
    var startDateFilter by remember { mutableStateOf("2026-01-01") }
    var endDateFilter by remember { mutableStateOf("2026-12-31") }
    var selectedChartBucketLabel by remember { mutableStateOf<String?>(null) }
    var auditSearchQuery by remember { mutableStateOf("") }
    var auditModuleFilter by remember { mutableStateOf("ALL") }
    var qaStatusFilter by remember { mutableStateOf<QaItemStatus?>(null) }

    val effectiveSecurityAudit = securityAuditReport ?: remember(
        profile, userRole, overview, systemLogs
    ) {
        SecurityRulesAuditEngine.runAudit(
            profile = profile,
            activeRole = userRole,
            backupRecords = emptyList(),
            systemLogs = systemLogs,
            storageUsagePercent = overview.usagePercentOfSoftLimit,
            sessionTimeoutMinutes = profile?.sessionTimeoutMinutes ?: 60L
        )
    }
    val releaseSummary = remember(
        overview, effectiveSecurityAudit, healthSnapshot, reports.size, overview.healthBackupVerified, overview.healthOnline, language
    ) {
        ReleaseReadinessEngine.evaluate(
            overview = overview,
            securityAudit = effectiveSecurityAudit,
            healthSnapshot = healthSnapshot,
            backupRecords = if (overview.healthBackupVerified) {
                listOf(com.example.data.model.BackupRecord(status = "VERIFIED", checksumSha256 = "0".repeat(64)))
            } else {
                emptyList()
            },
            reportsCount = reports.size,
            certificatesCount = 0,
            isOnline = overview.healthOnline,
            debugApkVerified = true,
            language = language
        )
    }

    var notifyMaintenance by remember(profile) { mutableStateOf(profile?.notifyMaintenance ?: true) }
    var autoBackupEnabled by remember(profile) { mutableStateOf(profile?.autoBackupEnabled ?: false) }
    var autoReminderEnabled by remember(profile) { mutableStateOf(profile?.autoReportReminderEnabled ?: true) }
    var softLimitMbInput by remember(profile) { mutableStateOf((profile?.storageSoftLimitMb ?: 250L).toString()) }

    val analyticsSummary = remember(
        granularity, startDateFilter, endDateFilter, documents, reports, meetings, activities, transactions
    ) {
        Phase9AdminAnalyticsEngine.buildAggregateAnalytics(
            granularity = granularity,
            startDate = startDateFilter,
            endDate = endDateFilter,
            documents = documents,
            reports = reports,
            meetings = meetings,
            activities = activities,
            transactions = transactions
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_system_dashboard"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Banner
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = DeepRoyalBlue)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(DeepRoyalBlueDark, DeepRoyalBlue, DeepRoyalBlueLight)
                            )
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            BrandLogoBadge(
                                size = 40.dp,
                                cornerRadius = 11.dp,
                                modifier = Modifier.testTag("admin_brand_logo")
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = strings.systemAdmin,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "v${com.example.data.model.AppVersionManager.currentVersionName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldAccentLight
                                )
                            }
                        }
                        RoleBadge(role = userRole, strings = strings)
                    }
                    Text(
                        text = if (bn) {
                            "সামগ্রিক সিস্টেম স্বাস্থ্য, ভূমিকা নিয়ন্ত্রণ, স্টোরেজ বিশ্লেষণ ও স্বচ্ছ অটোমেশন (কোনো ব্যক্তিগত আদর্শিক প্রোফাইলিং ছাড়া)।"
                        } else {
                            "Aggregate operational KPIs, 4-tier RBAC, storage metrics, and transparent automation (strictly zero personal profiling)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }
            }
        }

        // Section Selector Tabs
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminConsoleTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab.label(language)) },
                        modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        when (activeTab) {
            AdminConsoleTab.OVERVIEW -> {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (bn) "সিস্টেম হেলথ ইন্ডিকেটর" else "System Health Indicators",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            HealthStatusRow(
                                label = if (bn) "ক্লাউড সংযোগ ও সিঙ্ক" else "Cloud Connection & Sync",
                                healthy = overview.healthOnline,
                                okText = if (bn) "অনলাইন সক্রিয়" else "Online Active",
                                warnText = if (bn) "অফলাইন কিউ সক্রিয়" else "Offline Queue Active"
                            )
                            HealthStatusRow(
                                label = if (bn) "SHA-256 ব্যাকআপ যাচাই" else "SHA-256 Backup Verification",
                                healthy = overview.healthBackupVerified,
                                okText = if (bn) "যাচাইকৃত" else "Verified",
                                warnText = if (bn) "কোনো যাচাইকৃত ব্যাকআপ নেই" else "No verified snapshot yet"
                            )
                            HealthStatusRow(
                                label = if (bn) "স্টোরেজ কোটা স্বাস্থ্য" else "Storage Quota Health (${overview.usagePercentOfSoftLimit}%)",
                                healthy = overview.healthStorageHealthy,
                                okText = if (bn) "নিরাপদ সীমার মধ্যে" else "Within Soft Limit",
                                warnText = if (bn) "সতর্ক সীমার কাছাকাছি" else "Near Soft Cap"
                            )
                            HealthStatusRow(
                                label = if (bn) "অমীমাংসিত ত্রুটি" else "Unresolved System Errors",
                                healthy = overview.unresolvedErrorCount == 0,
                                okText = if (bn) "০টি ত্রুটি" else "0 Errors",
                                warnText = if (bn) "${overview.unresolvedErrorCount}টি ত্রুটি রিট্রাই প্রয়োজন" else "${overview.unresolvedErrorCount} errors pending"
                            )
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatSummaryCard(
                                title = if (bn) "সক্রিয় ওয়ার্কস্পেস" else "Active Workspaces",
                                value = "${overview.activeWorkspaces}/${overview.totalWorkspaces}",
                                icon = Icons.Filled.CloudDone,
                                accentColor = DeepForestGreen,
                                modifier = Modifier.weight(1f)
                            )
                            StatSummaryCard(
                                title = if (bn) "মোট প্রতিবেদন" else "Total Reports",
                                value = "${overview.totalReports} (${overview.approvedReports} OK)",
                                icon = Icons.Filled.Analytics,
                                accentColor = MutedGold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatSummaryCard(
                                title = if (bn) "মোট নথি" else "Total Documents",
                                value = overview.totalDocuments.toString(),
                                icon = Icons.Filled.Storage,
                                accentColor = StatusIncome,
                                modifier = Modifier.weight(1f)
                            )
                            StatSummaryCard(
                                title = if (bn) "সভা ও কার্যক্রম" else "Meetings & Activities",
                                value = "${overview.totalMeetings} / ${overview.totalActivities}",
                                icon = Icons.Filled.CheckCircle,
                                accentColor = DeepForestGreen,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatSummaryCard(
                                title = if (bn) "অনুমোদন হার" else "Approval Rate",
                                value = "${analyticsSummary.approvalRatePercent}%",
                                icon = Icons.Filled.VerifiedUser,
                                accentColor = StatusIncome,
                                modifier = Modifier.weight(1f)
                            )
                            StatSummaryCard(
                                title = if (bn) "গড় রিপোর্ট মান" else "Avg Quality Score",
                                value = "${analyticsSummary.avgQualityScorePercent}%",
                                icon = Icons.Filled.Analytics,
                                accentColor = DeepRoyalBlue,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Runtime Error Monitoring & Session Security Control
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.testTag("runtime_error_monitor_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (bn) "রানটাইম ত্রুটি পর্যবেক্ষণ ও সেশন নিয়ন্ত্রণ" else "Runtime Error Monitoring & Session Security",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (bn) {
                                    "ইভেন্ট: ${healthSnapshot.totalEvents} • ত্রুটি: ${healthSnapshot.errorCount} • সতর্কতা: ${healthSnapshot.warnCount} • সফল রিট্রাই: ${healthSnapshot.retrySuccessCount}"
                                } else {
                                    "Tracked Events: ${healthSnapshot.totalEvents} • Errors: ${healthSnapshot.errorCount} • Warnings: ${healthSnapshot.warnCount} • Retry Recoveries: ${healthSnapshot.retrySuccessCount}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (healthSnapshot.lastErrorSummary.isNotBlank()) {
                                Text(
                                    text = if (bn) "সর্বশেষ ত্রুটি (রিড্যাক্টেড): ${healthSnapshot.lastErrorSummary}" else "Latest Error (Redacted): ${healthSnapshot.lastErrorSummary}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusWarning
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onLockSessionNow,
                                    modifier = Modifier.weight(1f).testTag("lock_session_button")
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (bn) "এখনই সেশন লক করুন" else "Lock Session Now")
                                }
                                OutlinedButton(
                                    onClick = onRunSecurityAudit,
                                    modifier = Modifier.weight(1f).testTag("run_security_audit_button")
                                ) {
                                    Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (bn) "নিরাপত্তা অডিট" else "Security Audit")
                                }
                            }
                        }
                    }
                }

                // Security Rules Audit Card
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.testTag("security_rules_audit_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (bn) "সিকিউরিটি রুলস ও গোপনীয়তা অডিট" else "Security Rules & Privacy Audit",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (securityAuditReport != null) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (securityAuditReport.scorePercent >= 90) StatusIncome.copy(alpha = 0.14f) else StatusWarning.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = "${securityAuditReport.scorePercent}% (${securityAuditReport.passedCount}/${securityAuditReport.totalChecks})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (securityAuditReport.scorePercent >= 90) StatusIncome else StatusWarning,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            if (securityAuditReport == null) {
                                Text(
                                    text = if (bn) "RBAC, সেশন টাইমআউট, SHA-256 ব্যাকআপ ও PII গোপনীয়তা যাচাই করতে 'নিরাপত্তা অডিট' চাপুন।" else "Tap Security Audit to verify 4-tier RBAC, idle timeout, SHA-256 backup coverage, and PII redaction.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    text = securityAuditReport.statusLabel(language),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DeepForestGreen
                                )
                                securityAuditReport.checks.forEach { chk ->
                                    HealthStatusRow(
                                        label = chk.title(language),
                                        healthy = chk.passed,
                                        okText = chk.severity,
                                        warnText = chk.severity
                                    )
                                    Text(
                                        text = chk.detail(language),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AdminConsoleTab.ANALYTICS -> {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (bn) "সমষ্টিগত প্রশাসনিক অ্যানালিটিক্স" else "Aggregate Administrative Analytics",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AnalyticsGranularity.entries.forEach { g ->
                                    FilterChip(
                                        selected = granularity == g,
                                        onClick = { granularity = g },
                                        label = { Text(g.label(language)) },
                                        modifier = Modifier.testTag("analytics_granularity_${g.name.lowercase()}")
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = startDateFilter,
                                    onValueChange = { startDateFilter = it },
                                    label = { Text(if (bn) "শুরুর তারিখ" else "Start Date") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = endDateFilter,
                                    onValueChange = { endDateFilter = it },
                                    label = { Text(if (bn) "শেষ তারিখ" else "End Date") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text(
                                text = if (bn) {
                                    "সর্বমোট: ${analyticsSummary.totalDocuments} নথি • ${analyticsSummary.totalReports} প্রতিবেদন • ${analyticsSummary.totalMeetings} সভা • ${analyticsSummary.totalActivities} কার্যক্রম"
                                } else {
                                    "Totals: ${analyticsSummary.totalDocuments} Docs • ${analyticsSummary.totalReports} Reports • ${analyticsSummary.totalMeetings} Meetings • ${analyticsSummary.totalActivities} Activities"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = DeepForestGreen
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AnalyticsMetricChip(
                                    label = if (bn) "অনুমোদন হার" else "Approval Rate",
                                    value = "${analyticsSummary.approvalRatePercent}% (${analyticsSummary.approvedReportsCount})"
                                )
                                AnalyticsMetricChip(
                                    label = if (bn) "সংশোধন হার" else "Revision Rate",
                                    value = "${analyticsSummary.revisionRatePercent}% (${analyticsSummary.revisionCount})"
                                )
                                AnalyticsMetricChip(
                                    label = if (bn) "গড় পূর্ণতা" else "Completeness",
                                    value = "${analyticsSummary.avgCompletenessPercent}%"
                                )
                                AnalyticsMetricChip(
                                    label = if (bn) "মান স্কোর" else "Quality Score",
                                    value = "${analyticsSummary.avgQualityScorePercent}%"
                                )
                            }
                            Button(
                                onClick = { onExportAnalyticsXlsx(granularity, startDateFilter, endDateFilter) },
                                colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                                modifier = Modifier.fillMaxWidth().testTag("export_analytics_xlsx_btn")
                            ) {
                                Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (bn) "Excel (.xlsx) এক্সপোর্ট করুন" else "Export Excel (.xlsx)")
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onExportAnalyticsPdf(granularity, startDateFilter, endDateFilter, false) },
                                    modifier = Modifier.weight(1f).testTag("export_analytics_pdf_btn")
                                ) {
                                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (bn) "PDF সংরক্ষণ" else "Save PDF")
                                }
                                OutlinedButton(
                                    onClick = { onExportAnalyticsPdf(granularity, startDateFilter, endDateFilter, true) },
                                    modifier = Modifier.weight(1f).testTag("print_analytics_pdf_btn")
                                ) {
                                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (bn) "প্রিন্ট" else "Print")
                                }
                            }
                        }
                    }
                }

                if (analyticsSummary.buckets.isNotEmpty()) {
                    item {
                        InteractiveAnalyticsChartCard(
                            summary = analyticsSummary,
                            selectedBucketLabel = selectedChartBucketLabel,
                            onSelectBucket = { selectedChartBucketLabel = it },
                            language = language
                        )
                    }
                }

                if (analyticsSummary.buckets.isEmpty()) {
                    item {
                        EmptyRegisterState(
                            title = if (bn) "নির্বাচিত তারিখে কোনো পরিসংখ্যান নেই" else "No records in selected date range",
                            hint = if (bn) "তারিখ পরিসীমা পরিবর্তন করে আবার চেষ্টা করুন।" else "Adjust start/end dates or add workspace records.",
                            icon = Icons.Filled.Analytics
                        )
                    }
                } else {
                    items(analyticsSummary.buckets, key = { it.bucketLabel }) { bucket ->
                        val isHighlighted = selectedChartBucketLabel == bucket.bucketLabel
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isHighlighted) DeepRoyalBlue.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.dp, if (isHighlighted) DeepRoyalBlue else MaterialTheme.colorScheme.outline),
                            modifier = Modifier.clickable { selectedChartBucketLabel = bucket.bucketLabel }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(bucket.bucketLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (bn) "মান: ${bucket.avgQualityScorePercent}% • পূর্ণতা: ${bucket.avgCompletenessPercent}%" else "Quality: ${bucket.avgQualityScorePercent}% • Comp: ${bucket.avgCompletenessPercent}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = DeepRoyalBlue
                                    )
                                }
                                Text(
                                    text = if (bn) {
                                        "নথি: ${bucket.documentsCount} | প্রতিবেদন: ${bucket.reportsCount} (অনুমোদিত: ${bucket.approvedReportsCount}, সংশোধন: ${bucket.revisionCount}) | সভা: ${bucket.meetingsCount} | কার্যক্রম: ${bucket.activitiesCount}"
                                    } else {
                                        "Docs: ${bucket.documentsCount} | Reports: ${bucket.reportsCount} (Approved: ${bucket.approvedReportsCount}, Rev: ${bucket.revisionCount}) | Meetings: ${bucket.meetingsCount} | Activities: ${bucket.activitiesCount}"
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "${strings.monthlyIncome}: ${BilingualStrings.formatBdt(bucket.incomePaisa, language)} • ${strings.monthlyExpense}: ${BilingualStrings.formatBdt(bucket.expensePaisa, language)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            AdminConsoleTab.STORAGE -> {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (bn) "স্টোরেজ ব্যবহার ও কনফিগারেশন" else "Storage Usage & Quota Management",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            val totalMb = (overview.totalIndexedBytes + overview.localCacheBytes) / (1024.0 * 1024.0)
                            val savedMb = overview.savedByCompressionBytes / (1024.0 * 1024.0)
                            Text(
                                text = String.format(
                                    Locale.US,
                                    if (bn) "ব্যবহৃত: %.2f MB / সীমা: %d MB (%d%%) • কম্প্রেশনে সাশ্রয়: %.2f MB" else "Used: %.2f MB / Limit: %d MB (%d%%) • Saved via compression: %.2f MB",
                                    totalMb, overview.storageSoftLimitMb, overview.usagePercentOfSoftLimit, savedMb
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            LinearProgressIndicator(
                                progress = { (overview.usagePercentOfSoftLimit / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                color = if (overview.usagePercentOfSoftLimit >= 85) StatusWarning else DeepForestGreen
                            )
                            OutlinedTextField(
                                value = softLimitMbInput,
                                onValueChange = { softLimitMbInput = it },
                                label = { Text(if (bn) "নিরাপদ স্টোরেজ সীমা (৫০ - ১০২৪ MB)" else "Soft Storage Limit (50 - 1024 MB)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    val limit = softLimitMbInput.toLongOrNull()?.coerceIn(50L, 1024L) ?: 250L
                                    onSaveAutomationPrefs(notifyMaintenance, autoBackupEnabled, autoReminderEnabled, limit)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                                modifier = Modifier.fillMaxWidth().testTag("save_storage_limit_btn")
                            ) {
                                Text(strings.save)
                            }
                        }
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (bn) "ফাইল ধরন অনুযায়ী স্টোরেজ" else "Storage Breakdown by File Type",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (overview.storageByFileType.isEmpty()) {
                                Text(if (bn) "কোনো ফাইল সংরক্ষিত নেই" else "No indexed files yet.", style = MaterialTheme.typography.bodySmall)
                            } else {
                                overview.storageByFileType.forEach { item ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${item.label} (${item.itemCount})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text(String.format(Locale.US, "%.2f MB", item.compressedBytes / (1024.0 * 1024.0)), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AdminConsoleTab.AUTOMATION -> {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.AutoMode, contentDescription = null, tint = DeepForestGreen)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (bn) "স্বচ্ছ অটোমেশন ও মেইনটেন্যান্স সেটিংস" else "Transparent Automation Controls",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            ToggleSettingLine(
                                label = if (bn) "স্বয়ংক্রিয় ব্যাকআপ ও অখণ্ডতা যাচাই" else "Scheduled Backup & SHA-256 Integrity Check",
                                checked = autoBackupEnabled,
                                onCheckedChange = { autoBackupEnabled = it }
                            )
                            ToggleSettingLine(
                                label = if (bn) "স্বয়ংক্রিয় প্রতিবেদন সময়সীমা রিমাইন্ডার" else "Automated Report Deadline Reminders",
                                checked = autoReminderEnabled,
                                onCheckedChange = { autoReminderEnabled = it }
                            )
                            ToggleSettingLine(
                                label = if (bn) "মেইনটেন্যান্স ও ত্রুটি বিজ্ঞপ্তি" else "Maintenance & Error Notifications",
                                checked = notifyMaintenance,
                                onCheckedChange = { notifyMaintenance = it }
                            )
                            Button(
                                onClick = {
                                    val limit = softLimitMbInput.toLongOrNull()?.coerceIn(50L, 1024L) ?: 250L
                                    onSaveAutomationPrefs(notifyMaintenance, autoBackupEnabled, autoReminderEnabled, limit)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                                modifier = Modifier.fillMaxWidth().testTag("save_automation_prefs_btn")
                            ) {
                                Text(strings.save)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onRunAutomatedBackupCheck,
                                    modifier = Modifier.weight(1f).testTag("run_auto_backup_check_btn")
                                ) {
                                    Text(if (bn) "ব্যাকআপ যাচাই চালান" else "Run Backup Check", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = onRunDeadlineReminders,
                                    modifier = Modifier.weight(1f).testTag("run_auto_reminders_btn")
                                ) {
                                    Text(if (bn) "রিমাইন্ডার পাঠান" else "Send Reminders", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = if (bn) "ত্রুটি ও মেইনটেন্যান্স লগ (${systemLogs.size})" else "Error & Maintenance Logs (${systemLogs.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (systemLogs.isEmpty()) {
                    item {
                        EmptyRegisterState(
                            title = if (bn) "কোনো ত্রুটি বা মেইনটেন্যান্স লগ নেই" else "No maintenance or error logs recorded",
                            hint = if (bn) "স্বয়ংক্রিয় যাচাই চালালে ফলাফল এখানে সংরক্ষিত হবে।" else "Automation runs and system health checks are logged here.",
                            icon = Icons.Filled.AutoMode
                        )
                    }
                } else {
                    items(systemLogs.take(25), key = { it.id.ifBlank { it.message } }) { log ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "[${log.severity}] ${log.module} • Retry #${log.retryCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (log.severity == "ERROR" && !log.resolved) StatusExpense else DeepForestGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(log.message, style = MaterialTheme.typography.bodySmall)
                                }
                                if (!log.resolved) {
                                    TextButton(
                                        onClick = { onRetrySystemLog(log) },
                                        modifier = Modifier.testTag("retry_log_${log.id}")
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (bn) "রিট্রাই" else "Retry")
                                    }
                                } else {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusIncome, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            AdminConsoleTab.RBAC -> {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Security, contentDescription = null, tint = DeepForestGreen)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (bn) "৪-স্তর ভূমিকা ম্যাট্রিক্স (RBAC)" else "4-Tier Role Matrix (RBAC)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                TextButton(onClick = onOpenSettings) {
                                    Text(if (bn) "সদস্য সম্পাদনা" else "Manage Members")
                                }
                            }
                            Text("• SUPER_ADMIN: Full system configuration, role management, workflow approvals, automation & logs.", style = MaterialTheme.typography.bodySmall)
                            Text("• ADMIN: Workspace settings, member permissions, approvals & verification.", style = MaterialTheme.typography.bodySmall)
                            Text("• EDITOR: Create/edit registers, submit reports, upload documents.", style = MaterialTheme.typography.bodySmall)
                            Text("• VIEWER: Strict read-only & print access; blocked from writes/admin actions.", style = MaterialTheme.typography.bodySmall)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text(
                                text = if (bn) "নিবন্ধিত সদস্য: ${members.size} | অপরিবর্তনীয় অডিট লগ: ${auditLogs.size}" else "Workspace Members: ${members.size} | Immutable Audit Logs: ${auditLogs.size}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = DeepForestGreen
                            )
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = auditSearchQuery,
                            onValueChange = { auditSearchQuery = it },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            label = { Text(if (bn) "অডিট লগ খুঁজুন (ক্রিয়া, মডিউল বা সারসংক্ষেপ)" else "Search Audit Logs") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("audit_log_search_input")
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("ALL", "REPORTS", "BACKUP", "CERTIFICATES", "SETTINGS", "DOCUMENTS").forEach { mod ->
                                FilterChip(
                                    selected = auditModuleFilter == mod,
                                    onClick = { auditModuleFilter = mod },
                                    label = { Text(mod, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("audit_filter_${mod.lowercase()}")
                                )
                            }
                        }
                    }
                }

                val filteredAuditLogs = auditLogs.filter { log ->
                    val modMatch = auditModuleFilter == "ALL" || log.module.contains(auditModuleFilter, ignoreCase = true)
                    val q = auditSearchQuery.trim()
                    val qMatch = q.isBlank() ||
                        log.module.contains(q, ignoreCase = true) ||
                        log.action.contains(q, ignoreCase = true) ||
                        log.summary.contains(q, ignoreCase = true)
                    modMatch && qMatch
                }.take(30)

                items(filteredAuditLogs, key = { it.id.ifBlank { "${it.action}_${it.summary}" } }) { log ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("${log.module} • ${log.action}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = DeepForestGreen)
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                            if (log.previousVersionRef.isNotBlank() || log.newVersionRef.isNotBlank()) {
                                Text(
                                    text = "${log.previousVersionRef.ifBlank { "-" }} -> ${log.newVersionRef.ifBlank { "-" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            AdminConsoleTab.QA_RELEASE -> {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.testTag("qa_release_dashboard_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (bn) "চূড়ান্ত QA ও প্রোডাকশন রিলিজ ড্যাশবোর্ড" else "Final QA & Production Release Dashboard",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (releaseSummary.isReadyForDeployment) StatusIncome.copy(alpha = 0.14f) else StatusWarning.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "v${releaseSummary.projectVersion} (#${releaseSummary.buildNumber})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (releaseSummary.isReadyForDeployment) StatusIncome else StatusWarning,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (bn) releaseSummary.releaseReadinessBn else releaseSummary.releaseReadinessEn,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (releaseSummary.isReadyForDeployment) DeepForestGreen else StatusExpense
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AnalyticsMetricChip(if (bn) "মোট ফিচার" else "Total", "${releaseSummary.totalFeatures}")
                                AnalyticsMetricChip(if (bn) "বাস্তবায়িত" else "Implemented", "${releaseSummary.implementedFeatures}")
                                AnalyticsMetricChip(if (bn) "পরীক্ষিত" else "Tested", "${releaseSummary.testedFeatures}")
                                AnalyticsMetricChip(if (bn) "উত্তীর্ণ (Passed)" else "Passed", "${releaseSummary.passedTests}")
                                AnalyticsMetricChip(if (bn) "ব্যর্থ (Failed)" else "Failed", "${releaseSummary.failedTests}")
                                AnalyticsMetricChip(if (bn) "মুলতবি (Pending)" else "Pending", "${releaseSummary.pendingTests}")
                                AnalyticsMetricChip(if (bn) "গুরুতর বাগ" else "Critical Bugs", "${releaseSummary.criticalBugsCount}")
                            }
                            HorizontalDivider()
                            HealthStatusRow(
                                label = if (bn) "ডেটাবেস অবস্থা" else "Database Status",
                                healthy = true,
                                okText = if (bn) releaseSummary.databaseStatusBn else releaseSummary.databaseStatusEn,
                                warnText = if (bn) releaseSummary.databaseStatusBn else releaseSummary.databaseStatusEn
                            )
                            HealthStatusRow(
                                label = if (bn) "সিকিউরিটি অডিট" else "Security Audit",
                                healthy = releaseSummary.securityAuditScorePercent >= 80,
                                okText = "${releaseSummary.securityAuditScorePercent}%",
                                warnText = "${releaseSummary.securityAuditScorePercent}%"
                            )
                            HealthStatusRow(
                                label = if (bn) "ব্যাকআপ অবস্থা" else "Backup Status",
                                healthy = overview.healthBackupVerified,
                                okText = if (bn) releaseSummary.backupStatusBn else releaseSummary.backupStatusEn,
                                warnText = if (bn) releaseSummary.backupStatusBn else releaseSummary.backupStatusEn
                            )
                            Text(
                                text = if (bn) {
                                    "• Web: ${releaseSummary.webReleaseStatusBn}\n• PWA: ${releaseSummary.pwaReleaseStatusBn}\n• Android: ${releaseSummary.androidBuildStatusBn}"
                                } else {
                                    "• Web: ${releaseSummary.webReleaseStatusEn}\n• PWA: ${releaseSummary.pwaReleaseStatusEn}\n• Android: ${releaseSummary.androidBuildStatusEn}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = qaStatusFilter == null,
                            onClick = { qaStatusFilter = null },
                            label = { Text(if (bn) "সব (${releaseSummary.checklist.size})" else "All (${releaseSummary.checklist.size})") },
                            modifier = Modifier.testTag("qa_filter_all")
                        )
                        listOf(
                            QaItemStatus.PASSED,
                            QaItemStatus.TESTED,
                            QaItemStatus.PENDING,
                            QaItemStatus.FAILED,
                            QaItemStatus.NOT_APPLICABLE
                        ).forEach { st ->
                            FilterChip(
                                selected = qaStatusFilter == st,
                                onClick = { qaStatusFilter = st },
                                label = { Text(st.label(language)) },
                                modifier = Modifier.testTag("qa_filter_${st.name.lowercase()}")
                            )
                        }
                    }
                }

                val filteredQaItems = releaseSummary.checklist.filter { qaStatusFilter == null || it.status == qaStatusFilter }
                items(filteredQaItems, key = { it.id }) { item ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.testTag("qa_item_${item.id}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            HealthStatusRow(
                                label = item.moduleTitle(language),
                                healthy = item.status == QaItemStatus.PASSED || item.status == QaItemStatus.NOT_APPLICABLE,
                                okText = item.status.label(language),
                                warnText = item.status.label(language)
                            )
                            Text(
                                text = item.detail(language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (bn) "অফলাইন বনাম অনলাইন ও বাকি রিলিজ ধাপ" else "Offline vs Online Scope & Pending Release Steps",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val offlineList = if (bn) releaseSummary.offlineCapableFeaturesBn else releaseSummary.offlineCapableFeaturesEn
                            val onlineList = if (bn) releaseSummary.onlineRequiredFeaturesBn else releaseSummary.onlineRequiredFeaturesEn
                            val pendingList = if (bn) releaseSummary.pendingTasksBn else releaseSummary.pendingTasksEn
                            Text(
                                text = (if (bn) "অফলাইন সক্রিয়:\n" else "Offline Ready:\n") + offlineList.joinToString("\n") { "✓ $it" },
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusIncome
                            )
                            Text(
                                text = (if (bn) "ইন্টারনেট প্রয়োজন:\n" else "Internet Required:\n") + onlineList.joinToString("\n") { "• $it" },
                                style = MaterialTheme.typography.bodySmall
                            )
                            HorizontalDivider()
                            Text(
                                text = (if (bn) "মেইনটেইনার মুলতবি ধাপ (ডিপ্লয় ও রোলব্যাক):\n" else "Pending Maintainer Steps (Deploy & Rollback Ready):\n") + pendingList.joinToString("\n") { "⏳ $it" },
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusWarning
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthStatusRow(label: String, healthy: Boolean, okText: String, warnText: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (healthy) StatusIncome.copy(alpha = 0.14f) else StatusWarning.copy(alpha = 0.16f)
        ) {
            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (healthy) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = if (healthy) StatusIncome else StatusWarning,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (healthy) okText else warnText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (healthy) StatusIncome else StatusWarning,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun ToggleSettingLine(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AnalyticsMetricChip(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = DeepRoyalBlue.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, DeepRoyalBlue.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = DeepRoyalBlue)
        }
    }
}

@Composable
private fun InteractiveAnalyticsChartCard(
    summary: AggregateAnalyticsSummary,
    selectedBucketLabel: String?,
    onSelectBucket: (String) -> Unit,
    language: AppLanguage
) {
    val bn = language == AppLanguage.BENGALI
    val chartBuckets = remember(summary.buckets) { summary.buckets.take(8).reversed() }
    val activeBucket: AggregateAnalyticsBucket? = chartBuckets.firstOrNull { it.bucketLabel == selectedBucketLabel } ?: chartBuckets.lastOrNull()
    val maxVolume = remember(chartBuckets) {
        chartBuckets.maxOfOrNull { maxOf(it.reportsCount, it.documentsCount, 1) } ?: 1
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.testTag("analytics_interactive_chart")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (bn) "ইন্টারেক্টিভ প্রতিবেদন ও মান চার্ট" else "Interactive Reports & Quality Chart",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                ChartLegendDot(color = DeepRoyalBlue, label = if (bn) "মোট প্রতিবেদন" else "Reports")
                ChartLegendDot(color = StatusIncome, label = if (bn) "অনুমোদিত" else "Approved")
                ChartLegendDot(color = MutedGold, label = if (bn) "মান স্কোর %" else "Quality %")
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                val count = chartBuckets.size.coerceAtLeast(1)
                val groupWidth = size.width / count
                val barWidth = (groupWidth * 0.22f).coerceIn(8f, 26f)
                val baseline = size.height - 10f
                val maxBarHeight = (size.height - 20f).coerceAtLeast(24f)

                drawLine(
                    color = Color(0x33778899),
                    start = Offset(0f, baseline),
                    end = Offset(size.width, baseline),
                    strokeWidth = 2f
                )

                chartBuckets.forEachIndexed { idx, bucket ->
                    val centerX = idx * groupWidth + groupWidth * 0.5f
                    val isSel = activeBucket?.bucketLabel == bucket.bucketLabel
                    if (isSel) {
                        drawRoundRect(
                            color = DeepRoyalBlue.copy(alpha = 0.08f),
                            topLeft = Offset(idx * groupWidth + 4f, 4f),
                            size = Size(groupWidth - 8f, baseline - 4f),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                    }
                    val totalH = ((bucket.reportsCount.toFloat() / maxVolume.toFloat()) * maxBarHeight).coerceAtLeast(4f)
                    val appH = ((bucket.approvedReportsCount.toFloat() / maxVolume.toFloat()) * maxBarHeight).coerceAtLeast(3f)
                    val qualH = ((bucket.avgQualityScorePercent.toFloat() / 100f) * maxBarHeight).coerceAtLeast(4f)

                    drawRoundRect(
                        color = DeepRoyalBlue,
                        topLeft = Offset(centerX - barWidth * 1.55f, baseline - totalH),
                        size = Size(barWidth, totalH),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawRoundRect(
                        color = StatusIncome,
                        topLeft = Offset(centerX - barWidth * 0.45f, baseline - appH),
                        size = Size(barWidth, appH),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawRoundRect(
                        color = MutedGold,
                        topLeft = Offset(centerX + barWidth * 0.65f, baseline - qualH),
                        size = Size(barWidth, qualH),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                chartBuckets.forEach { bucket ->
                    FilterChip(
                        selected = activeBucket?.bucketLabel == bucket.bucketLabel,
                        onClick = { onSelectBucket(bucket.bucketLabel) },
                        label = { Text(bucket.bucketLabel, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            activeBucket?.let { b ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = DeepRoyalBlue.copy(alpha = 0.08f)
                ) {
                    Text(
                        text = if (bn) {
                            "${b.bucketLabel}: প্রতিবেদন ${b.reportsCount}, অনুমোদিত ${b.approvedReportsCount}, সংশোধন ${b.revisionCount}, পূর্ণতা ${b.avgCompletenessPercent}%, মান ${b.avgQualityScorePercent}%"
                        } else {
                            "${b.bucketLabel}: Reports ${b.reportsCount}, Approved ${b.approvedReportsCount}, Revisions ${b.revisionCount}, Completeness ${b.avgCompletenessPercent}%, Quality ${b.avgQualityScorePercent}%"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth().padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}
