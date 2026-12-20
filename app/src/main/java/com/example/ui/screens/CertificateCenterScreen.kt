package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Approval
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.CertificateApplication
import com.example.data.model.CertificateApplicationStatus
import com.example.data.model.CertificateApproval
import com.example.data.model.CertificateAuditLog
import com.example.data.model.CertificateCategory
import com.example.data.model.CertificateDashboardAnalytics
import com.example.data.model.CertificateEligibilityResult
import com.example.data.model.CertificateLifecycleStatus
import com.example.data.model.CertificateRecord
import com.example.data.model.CertificateStyle
import com.example.data.model.CertificateTemplate
import com.example.data.model.CertificateTemplateCatalog
import com.example.data.model.CertificateVersion
import com.example.data.model.UserRole
import com.example.print.CertificateLayoutMetrics
import com.example.print.CertificatePdfGenerator
import com.example.security.QrCodeGenerator
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.DeepRoyalBlue
import com.example.ui.theme.MutedGold
import com.example.ui.theme.StatusExpense
import com.example.ui.theme.StatusIncome
import com.example.ui.theme.StatusWarning
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CertificateCenterScreen(
    language: AppLanguage,
    userRole: UserRole,
    workspaceName: String,
    defaultApproverName: String,
    customTemplates: List<CertificateTemplate>,
    applications: List<CertificateApplication>,
    approvals: List<CertificateApproval>,
    certificates: List<CertificateRecord>,
    versions: List<CertificateVersion>,
    auditLogs: List<CertificateAuditLog>,
    analytics: CertificateDashboardAnalytics,
    eligibilityResult: CertificateEligibilityResult?,
    selectedCertificateForStudio: CertificateRecord?,
    onEvaluateEligibility: (String) -> Unit,
    onSaveTemplate: (CertificateTemplate) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onSubmitApplication: (CertificateApplication) -> Unit,
    onRecordApprovalDecision: (CertificateApplication, String, String, String, String, Uri?) -> Unit,
    onIssueCertificate: (CertificateApplication, String) -> Unit,
    onSelectCertificateForStudio: (CertificateRecord?) -> Unit,
    onSaveCustomizationVersion: (CertificateRecord, CertificateVersion) -> Unit,
    onUpdateCertificateStatus: (CertificateRecord, CertificateLifecycleStatus, String, String) -> Unit,
    onExportCertificatePdf: (CertificateRecord, CertificateVersion, Boolean) -> Unit,
    onExportHistoryPdf: () -> Unit,
    onOpenQrVerifyCode: (String) -> Unit,
    onBannerMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val bn = language == AppLanguage.BENGALI
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedCategoryFilter by remember { mutableStateOf("ALL") }
    var periodInput by remember { mutableStateOf(SimpleDateFormat("yyyy-MM", Locale.US).format(Date())) }

    var showTemplateDialog by remember { mutableStateOf(false) }
    var tplName by remember { mutableStateOf("") }
    var tplCategory by remember { mutableStateOf(CertificateCategory.COURSE_COMPLETION) }
    var tplStyle by remember { mutableStateOf(CertificateStyle.CLASSIC) }
    var tplTitleBn by remember { mutableStateOf("") }
    var tplTitleEn by remember { mutableStateOf("") }
    var tplReqCount by remember { mutableStateOf("1") }

    var recipientNameInput by remember { mutableStateOf("") }
    var recipientOrgInput by remember { mutableStateOf("") }
    var selectedTemplateId by remember { mutableStateOf("preset_course_completion_1") }
    var achievementSummaryInput by remember { mutableStateOf("") }

    var approvalTarget by remember { mutableStateOf<CertificateApplication?>(null) }
    var approverNameInput by remember(defaultApproverName) { mutableStateOf(defaultApproverName) }
    var approverDesigInput by remember { mutableStateOf(if (bn) "সমন্বয়কারী" else "Coordinator") }
    var decisionNoteInput by remember { mutableStateOf("") }
    var pickedSigUri by remember { mutableStateOf<Uri?>(null) }

    var statusTarget by remember { mutableStateOf<CertificateRecord?>(null) }
    var statusTargetEnum by remember { mutableStateOf(CertificateLifecycleStatus.REVOKED) }
    var statusReasonInput by remember { mutableStateOf("") }

    val sigPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> pickedSigUri = uri }

    val allTemplates = remember(customTemplates) {
        customTemplates + CertificateTemplateCatalog.defaultTemplates()
    }

    val tabTitles = if (bn) {
        listOf("সংক্ষিপ্ত", "টেমপ্লেট (৯)", "যোগ্যতা ও আবেদন", "অনুমোদন", "ইস্যু ও স্টুডিও", "অডিট লগ")
    } else {
        listOf("Overview", "Templates (9)", "Apply", "Approvals", "Issued & Studio", "Audit")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("certificate_center_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Sub-navigation tab chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabTitles.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(label) },
                        modifier = Modifier.testTag("cert_tab_$idx")
                    )
                }
            }
        }

        // TAB 0: OVERVIEW & ANALYTICS
        if (selectedTab == 0) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatSummaryCard(
                            title = if (bn) "ইস্যুকৃত" else "Issued",
                            value = analytics.totalIssued.toString(),
                            icon = Icons.Filled.Verified,
                            accentColor = StatusIncome,
                            modifier = Modifier.weight(1f)
                        )
                        StatSummaryCard(
                            title = if (bn) "অনুমোদনের অপেক্ষায়" else "Pending",
                            value = analytics.pendingApproval.toString(),
                            icon = Icons.Filled.Approval,
                            accentColor = StatusWarning,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatSummaryCard(
                            title = if (bn) "ইস্যুর জন্য প্রস্তুত" else "Ready to Issue",
                            value = analytics.approvedReadyToIssue.toString(),
                            icon = Icons.Filled.CardMembership,
                            accentColor = DeepForestGreen,
                            modifier = Modifier.weight(1f)
                        )
                        StatSummaryCard(
                            title = if (bn) "বাতিল / প্রত্যাখ্যাত" else "Revoked / Rejected",
                            value = "${analytics.revokedOrSuperseded + analytics.rejectedApplications}",
                            icon = Icons.Filled.Block,
                            accentColor = StatusExpense,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (bn) "বিভাগ ও মাসভিত্তিক সারসংক্ষেপ" else "Category & Monthly Breakdown",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (analytics.categoryCounts.isEmpty()) {
                                Text(
                                    text = if (bn) "এখনো কোনো সার্টিফিকেট ইস্যু হয়নি।" else "No issued certificates recorded yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                analytics.categoryCounts.forEach { (cat, cnt) ->
                                    Text("${cat.label(language)}: $cnt", style = MaterialTheme.typography.bodySmall)
                                }
                                HorizontalDivider()
                                analytics.monthlyCounts.forEach { (m, cnt) ->
                                    Text("$m: $cnt", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            OutlinedButton(
                                onClick = onExportHistoryPdf,
                                modifier = Modifier.fillMaxWidth().testTag("cert_export_history_pdf")
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (bn) "সার্টিফিকেট ইতিহাস PDF এক্সপোর্ট" else "Export Certificate History PDF")
                            }
                        }
                    }
                }
            }
        }

        // TAB 1: TEMPLATES (9 CATEGORIES)
        if (selectedTab == 1) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (bn) "৯টি ক্যাটাগরির সার্টিফিকেট টেমপ্লেট" else "9-Category Certificate Templates",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (userRole.canEdit()) {
                        Button(
                            onClick = { showTemplateDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                            modifier = Modifier.testTag("cert_new_template_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (bn) "নতুন" else "New")
                        }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategoryFilter == "ALL",
                        onClick = { selectedCategoryFilter = "ALL" },
                        label = { Text(if (bn) "সব (৯)" else "All (9)") }
                    )
                    CertificateCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryFilter == cat.name,
                            onClick = { selectedCategoryFilter = cat.name },
                            label = { Text(cat.label(language)) }
                        )
                    }
                }
            }
            val filteredTemplates = allTemplates.filter {
                selectedCategoryFilter == "ALL" || it.category == selectedCategoryFilter
            }
            items(filteredTemplates, key = { it.id }) { tpl ->
                val isCustom = !tpl.id.startsWith("preset_")
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tpl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = DeepRoyalBlue.copy(alpha = 0.1f)
                            ) {
                                Text(
                                    text = tpl.styleEnum().label(language),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DeepRoyalBlue,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "${tpl.categoryEnum().label(language)} • ${tpl.defaultPaperSize} ${tpl.defaultOrientation} • Approvals: ${tpl.requiredApprovalsCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(if (bn) tpl.bodyTemplateBn else tpl.bodyTemplateEn, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    selectedTemplateId = tpl.id
                                    achievementSummaryInput = if (bn) tpl.bodyTemplateBn else tpl.bodyTemplateEn
                                    selectedTab = 2
                                }
                            ) {
                                Text(if (bn) "এই টেমপ্লেটে আবেদন" else "Apply with Template")
                            }
                            if (isCustom && userRole.canEdit()) {
                                TextButton(onClick = { onDeleteTemplate(tpl.id) }) {
                                    Text(if (bn) "মুছুন" else "Delete", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        // TAB 2: MONTHLY ELIGIBILITY & APPLICATION SUBMISSION (NO AUTO-ISSUE)
        if (selectedTab == 2) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.FactCheck, contentDescription = null, tint = DeepRoyalBlue)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (bn) "মাসিক সার্টিফিকেট যোগ্যতা যাচাই (স্বয়ংক্রিয় ইস্যু নয়)" else "Monthly Certificate Eligibility Check (No Auto-Issue)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedTextField(
                            value = periodInput,
                            onValueChange = { periodInput = it },
                            label = { Text(if (bn) "মাস/সময়কাল (যেমন 2026-12)" else "Period Label (e.g. 2026-12)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("cert_eligibility_period_input")
                        )
                        Button(
                            onClick = { onEvaluateEligibility(periodInput) },
                            colors = ButtonDefaults.buttonColors(containerColor = DeepRoyalBlue),
                            modifier = Modifier.fillMaxWidth().testTag("cert_evaluate_eligibility_button")
                        ) {
                            Text(if (bn) "যোগ্যতা পরীক্ষা করুন" else "Evaluate Eligibility")
                        }
                        eligibilityResult?.let { res ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (res.eligible) StatusIncome.copy(alpha = 0.1f) else StatusWarning.copy(alpha = 0.12f),
                                modifier = Modifier.fillMaxWidth().testTag("cert_eligibility_result_box")
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = if (bn) res.summaryBn else res.summaryEn,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (res.matchingReportId.isNotBlank()) {
                                        Text(
                                            text = if (bn) "সংযুক্ত প্রতিবেদন মান যাচাই: ${res.score}/১০০ (Ref ID: ${res.matchingReportId.take(10)})" else "Linked Report Quality Verification: ${res.score}/100 (ID: ${res.matchingReportId.take(10)})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = DeepRoyalBlue
                                        )
                                    }
                                    res.criteriaBreakdown.forEach { line ->
                                        Text("• $line", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                val chosenTpl = allTemplates.firstOrNull { it.id == selectedTemplateId } ?: allTemplates.first()
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (bn) "সার্টিফিকেট আবেদন জমা (কোনো Roll নম্বর ছাড়া)" else "Submit Certificate Application (No Roll Field)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${if (bn) "নির্বাচিত টেমপ্লেট" else "Template"}: ${chosenTpl.name} (${chosenTpl.categoryEnum().label(language)})",
                            style = MaterialTheme.typography.labelMedium,
                            color = DeepRoyalBlue
                        )
                        OutlinedTextField(
                            value = recipientNameInput,
                            onValueChange = { recipientNameInput = it },
                            label = { Text(if (bn) "প্রাপকের নাম" else "Recipient Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("cert_recipient_name_input")
                        )
                        OutlinedTextField(
                            value = recipientOrgInput,
                            onValueChange = { recipientOrgInput = it },
                            label = { Text(if (bn) "শাখা / বিভাগ / ইউনিট (ঐচ্ছিক)" else "Unit / Department / Cohort (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = achievementSummaryInput,
                            onValueChange = { achievementSummaryInput = it },
                            label = { Text(if (bn) "অর্জন ও বিবরণ" else "Achievement Summary") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("cert_achievement_summary_input")
                        )
                        Button(
                            onClick = {
                                if (recipientNameInput.isBlank()) {
                                    onBannerMessage(if (bn) "প্রাপকের নাম লিখুন" else "Recipient name is required")
                                } else {
                                    onSubmitApplication(
                                        CertificateApplication(
                                            templateId = chosenTpl.id,
                                            category = chosenTpl.category,
                                            recipientDisplayName = recipientNameInput.trim(),
                                            recipientOrgUnit = recipientOrgInput.trim(),
                                            title = if (bn) chosenTpl.titleBn else chosenTpl.titleEn,
                                            achievementSummary = achievementSummaryInput.ifBlank {
                                                if (bn) chosenTpl.bodyTemplateBn else chosenTpl.bodyTemplateEn
                                            },
                                            periodLabel = periodInput.trim().ifBlank { "2026-12" },
                                            sourceReportId = eligibilityResult?.matchingReportId.orEmpty(),
                                            eligibilityScore = (eligibilityResult?.score ?: 0).toLong(),
                                            eligibilityPassed = eligibilityResult?.eligible ?: false,
                                            eligibilityNotes = if (bn) eligibilityResult?.summaryBn.orEmpty() else eligibilityResult?.summaryEn.orEmpty(),
                                            requiredApprovalsCount = chosenTpl.requiredApprovalsCount,
                                            status = CertificateApplicationStatus.PENDING.name
                                        )
                                    )
                                    recipientNameInput = ""
                                    recipientOrgInput = ""
                                }
                            },
                            enabled = userRole.canEdit(),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                            modifier = Modifier.fillMaxWidth().testTag("cert_submit_application_button")
                        ) {
                            Text(if (bn) "আবেদন জমা দিন (অনুমোদন বাধ্যতামূলক)" else "Submit Application (Approval Required)")
                        }
                    }
                }
            }
        }

        // TAB 3: APPROVALS & ISSUANCE GATE
        if (selectedTab == 3) {
            if (applications.isEmpty()) {
                item {
                    EmptyRegisterState(
                        title = if (bn) "কোনো সার্টিফিকেট আবেদন নেই" else "No Certificate Applications",
                        hint = if (bn) "নতুন আবেদন জমা দিতে 'যোগ্যতা ও আবেদন' ট্যাব ব্যবহার করুন।" else "Submit an application from the Apply tab first.",
                        icon = Icons.Filled.Approval
                    )
                }
            }
            items(applications, key = { it.id }) { app ->
                val appApprovals = approvals.filter { it.applicationId == app.id }
                val st = app.statusEnum()
                val canIssue = st == CertificateApplicationStatus.APPROVED && app.issuedCertificateId.isBlank()
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.recipientDisplayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${app.title} • ${app.periodLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = when (st) {
                                    CertificateApplicationStatus.ISSUED -> StatusIncome.copy(alpha = 0.14f)
                                    CertificateApplicationStatus.APPROVED -> DeepForestGreen.copy(alpha = 0.14f)
                                    CertificateApplicationStatus.REJECTED -> StatusExpense.copy(alpha = 0.14f)
                                    CertificateApplicationStatus.PENDING -> StatusWarning.copy(alpha = 0.14f)
                                }
                            ) {
                                Text(
                                    text = "${st.label(language)} (${app.approvalsCompletedCount}/${app.requiredApprovalsCount})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (appApprovals.isNotEmpty()) {
                            appApprovals.forEach { ap ->
                                Text(
                                    text = "L${ap.levelIndex} • ${ap.approverName} (${ap.approverDesignation}) • ${ap.decision} • ${ap.signedDate}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (st == CertificateApplicationStatus.PENDING && userRole.isAdminOrSuper()) {
                                OutlinedButton(
                                    onClick = {
                                        approvalTarget = app
                                        pickedSigUri = null
                                        decisionNoteInput = ""
                                    },
                                    modifier = Modifier.weight(1f).testTag("cert_record_approval_${app.id}")
                                ) {
                                    Text(if (bn) "অনুমোদন/স্বাক্ষর দিন" else "Approve / Sign")
                                }
                            }
                            Button(
                                onClick = { onIssueCertificate(app, language.code) },
                                enabled = canIssue && userRole.isAdminOrSuper(),
                                colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                                modifier = Modifier.weight(1f).testTag("cert_issue_button_${app.id}")
                            ) {
                                Text(if (bn) "সার্টিফিকেট ইস্যু করুন" else "Issue Certificate")
                            }
                        }
                    }
                }
            }
        }

        // TAB 4: ISSUED CERTIFICATES & IMMUTABLE CUSTOMIZATION STUDIO
        if (selectedTab == 4) {
            val activeCert = selectedCertificateForStudio ?: certificates.firstOrNull()
            if (activeCert != null) {
                item {
                    val existingVersions = versions.filter { it.certificateId == activeCert.id }
                    val latestVer = existingVersions.maxByOrNull { it.versionNumber } ?: CertificateVersion(certificateId = activeCert.id)
                    CertificateStudioPanel(
                        language = language,
                        workspaceName = workspaceName,
                        certificate = activeCert,
                        latestVersion = latestVer,
                        onSaveVersion = { customVer -> onSaveCustomizationVersion(activeCert, customVer) },
                        onExportPdf = { ver -> onExportCertificatePdf(activeCert, ver, false) },
                        onPrintNow = { ver -> onExportCertificatePdf(activeCert, ver, true) },
                        onVerifyQr = { onOpenQrVerifyCode(activeCert.verificationCode) },
                        onRequestStatusChange = { target ->
                            statusTarget = activeCert
                            statusTargetEnum = target
                            statusReasonInput = ""
                        },
                        canAdmin = userRole.isAdminOrSuper()
                    )
                }
            }

            if (certificates.isEmpty()) {
                item {
                    EmptyRegisterState(
                        title = if (bn) "এখনো কোনো সার্টিফিকেট ইস্যু হয়নি" else "No Issued Certificates Yet",
                        hint = if (bn) "আবেদন অনুমোদনের পর 'ইস্যু করুন' বাটনে চাপ দিন।" else "Approve an application first, then tap Issue Certificate.",
                        icon = Icons.Filled.CardMembership
                    )
                }
            } else {
                items(certificates, key = { it.id }) { cert ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (cert.id == activeCert?.id) DeepRoyalBlue else MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${cert.certificateNumber} • ${cert.recipientDisplayName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${cert.categoryEnum().label(language)} • ${cert.issuingDate} • ${cert.statusEnum().label(language)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { onSelectCertificateForStudio(cert) }) {
                                Text(if (bn) "স্টুডিও" else "Studio")
                            }
                        }
                    }
                }
            }
        }

        // TAB 5: APPEND-ONLY AUDIT LOGS
        if (selectedTab == 5) {
            if (auditLogs.isEmpty()) {
                item {
                    EmptyRegisterState(
                        title = if (bn) "কোনো সার্টিফিকেট অডিট লগ নেই" else "No Certificate Audit Events",
                        hint = if (bn) "টেমপ্লেট, আবেদন, অনুমোদন ও ইস্যুর সকল ইতিহাস এখানে সংরক্ষিত হবে।" else "All template, approval, issuance, and customization actions are logged here.",
                        icon = Icons.Filled.History
                    )
                }
            } else {
                items(auditLogs, key = { it.id }) { log ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("${log.action} • ${log.targetType}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = DeepRoyalBlue)
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                            Text("Actor: ${log.actorLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    // Create Template Dialog
    if (showTemplateDialog) {
        AlertDialog(
            onDismissRequest = { showTemplateDialog = false },
            title = { Text(if (bn) "নতুন সার্টিফিকেট টেমপ্লেট" else "New Certificate Template") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tplName,
                        onValueChange = { tplName = it },
                        label = { Text(if (bn) "টেমপ্লেটের নাম" else "Template Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CertificateCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = tplCategory == cat,
                                onClick = { tplCategory = cat },
                                label = { Text(cat.label(language)) }
                            )
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CertificateStyle.entries.forEach { st ->
                            FilterChip(
                                selected = tplStyle == st,
                                onClick = { tplStyle = st },
                                label = { Text(st.label(language)) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = tplTitleBn,
                        onValueChange = { tplTitleBn = it },
                        label = { Text(if (bn) "বাংলা শিরোনাম" else "Bengali Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tplTitleEn,
                        onValueChange = { tplTitleEn = it },
                        label = { Text(if (bn) "ইংরেজি শিরোনাম" else "English Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tplReqCount,
                        onValueChange = { tplReqCount = it.filter(Char::isDigit).take(1) },
                        label = { Text(if (bn) "প্রয়োজনীয় অনুমোদন সংখ্যা (১-৪)" else "Required Approvals (1-4)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (tplName.isNotBlank()) {
                            onSaveTemplate(
                                CertificateTemplate(
                                    name = tplName.trim(),
                                    category = tplCategory.name,
                                    style = tplStyle.name,
                                    titleBn = tplTitleBn.ifBlank { tplCategory.defaultTitleBn },
                                    titleEn = tplTitleEn.ifBlank { tplCategory.defaultTitleEn },
                                    bodyTemplateBn = "এই মর্মে প্রত্যয়ন করা যাচ্ছে যে তিনি ${tplCategory.labelBn} কার্যক্রম সাফল্যের সাথে সম্পন্ন করেছেন।",
                                    bodyTemplateEn = "Certified for verified completion of ${tplCategory.labelEn}.",
                                    primaryColorHex = tplStyle.primaryHex,
                                    accentColorHex = tplStyle.accentHex,
                                    requiredApprovalsCount = (tplReqCount.toLongOrNull() ?: 1L).coerceIn(1L, 4L)
                                )
                            )
                            tplName = ""
                            showTemplateDialog = false
                        }
                    }
                ) {
                    Text(if (bn) "সংরক্ষণ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTemplateDialog = false }) { Text(if (bn) "বাতিল" else "Cancel") }
            }
        )
    }

    // Approval & Signature Dialog (Photo Picker)
    approvalTarget?.let { app ->
        AlertDialog(
            onDismissRequest = { approvalTarget = null },
            title = { Text(if (bn) "সার্টিফিকেট অনুমোদন ও স্বাক্ষর" else "Approve Certificate & Attach Signature") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${app.recipientDisplayName} — ${app.title}", style = MaterialTheme.typography.labelMedium)
                    OutlinedTextField(
                        value = approverNameInput,
                        onValueChange = { approverNameInput = it },
                        label = { Text(if (bn) "অনুমোদনকারীর নাম" else "Approver Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = approverDesigInput,
                        onValueChange = { approverDesigInput = it },
                        label = { Text(if (bn) "পদবি" else "Designation") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            sigPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth().testTag("cert_pick_signature_button")
                    ) {
                        Text(
                            if (pickedSigUri != null) (if (bn) "স্বাক্ষর ইমেজ নির্বাচিত হয়েছে" else "Signature Image Selected")
                            else (if (bn) "স্বাক্ষরের ছবি নির্বাচন করুন (ঐচ্ছিক)" else "Pick Signature Image (optional)")
                        )
                    }
                    OutlinedTextField(
                        value = decisionNoteInput,
                        onValueChange = { decisionNoteInput = it },
                        label = { Text(if (bn) "মন্তব্য / প্রত্যাখ্যানের কারণ" else "Decision Note / Rejection Reason") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (decisionNoteInput.isBlank()) {
                                onBannerMessage(if (bn) "প্রত্যাখ্যানের কারণ লিখুন" else "Enter rejection reason")
                            } else {
                                onRecordApprovalDecision(app, approverNameInput, approverDesigInput, "REJECTED", decisionNoteInput, pickedSigUri)
                                approvalTarget = null
                            }
                        }
                    ) {
                        Text(if (bn) "প্রত্যাখ্যান" else "Reject", color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = {
                            onRecordApprovalDecision(app, approverNameInput, approverDesigInput, "APPROVED", decisionNoteInput, pickedSigUri)
                            approvalTarget = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                        modifier = Modifier.testTag("cert_confirm_approve_button")
                    ) {
                        Text(if (bn) "অনুমোদন" else "Approve")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { approvalTarget = null }) { Text(if (bn) "বন্ধ" else "Close") }
            }
        )
    }

    // Revoke / Supersede Status Dialog
    statusTarget?.let { cert ->
        AlertDialog(
            onDismissRequest = { statusTarget = null },
            title = {
                Text(
                    if (statusTargetEnum == CertificateLifecycleStatus.REVOKED) {
                        if (bn) "সার্টিফিকেট বাতিল (Revoke)" else "Revoke Certificate"
                    } else {
                        if (bn) "সার্টিফিকেট প্রতিস্থাপন (Supersede)" else "Supersede Certificate"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${cert.certificateNumber} (${cert.verificationCode})", style = MaterialTheme.typography.labelMedium)
                    OutlinedTextField(
                        value = statusReasonInput,
                        onValueChange = { statusReasonInput = it },
                        label = { Text(if (bn) "বাধ্যতামূলক কারণ" else "Mandatory Reason") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (statusReasonInput.isNotBlank()) {
                            onUpdateCertificateStatus(cert, statusTargetEnum, statusReasonInput, "")
                            statusTarget = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (bn) "নিশ্চিত করুন" else "Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { statusTarget = null }) { Text(if (bn) "বাতিল" else "Cancel") }
            }
        )
    }
}

@Composable
private fun CertificateStudioPanel(
    language: AppLanguage,
    workspaceName: String,
    certificate: CertificateRecord,
    latestVersion: CertificateVersion,
    onSaveVersion: (CertificateVersion) -> Unit,
    onExportPdf: (CertificateVersion) -> Unit,
    onPrintNow: (CertificateVersion) -> Unit,
    onVerifyQr: () -> Unit,
    onRequestStatusChange: (CertificateLifecycleStatus) -> Unit,
    canAdmin: Boolean
) {
    val bn = language == AppLanguage.BENGALI
    var style by remember(certificate.id, latestVersion.versionNumber) { mutableStateOf(CertificateStyle.fromRaw(latestVersion.style)) }
    var certLang by remember(certificate.id, latestVersion.versionNumber) { mutableStateOf(latestVersion.language) }
    var paperSize by remember(certificate.id, latestVersion.versionNumber) { mutableStateOf(latestVersion.paperSize) }
    var orientation by remember(certificate.id, latestVersion.versionNumber) { mutableStateOf(latestVersion.orientation) }
    var showQr by remember(certificate.id, latestVersion.versionNumber) { mutableStateOf(latestVersion.showQrCode) }
    var showSigs by remember(certificate.id, latestVersion.versionNumber) { mutableStateOf(latestVersion.showSignatures) }
    var headerNote by remember(certificate.id, latestVersion.versionNumber) { mutableStateOf(latestVersion.headerNote.ifBlank { workspaceName }) }

    val draftVersion = CertificateVersion(
        certificateId = certificate.id,
        versionNumber = latestVersion.versionNumber,
        style = style.name,
        language = certLang,
        paperSize = paperSize,
        orientation = orientation,
        primaryColorHex = style.primaryHex,
        accentColorHex = style.accentHex,
        headerNote = headerNote,
        showQrCode = showQr,
        showSignatures = showSigs
    )

    val qrBitmap = remember(certificate.verificationCode, showQr) {
        if (showQr && certificate.verificationCode.isNotBlank()) {
            QrCodeGenerator.renderBitmap(
                content = CertificateLayoutMetrics.buildVerificationQrPayload(certificate.verificationCode),
                sizePx = 220
            )
        } else null
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, Color(android.graphics.Color.parseColor(style.accentHex))),
        modifier = Modifier.fillMaxWidth().testTag("certificate_studio_panel")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Palette, contentDescription = null, tint = DeepRoyalBlue)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (bn) "সার্টিফিকেট কাস্টমাইজেশন স্টুডিও (v${latestVersion.versionNumber})" else "Customization Studio (v${latestVersion.versionNumber})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(certificate.certificateNumber, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }

            Text(
                text = if (bn) {
                    "মূল ইস্যুকৃত তথ্য (নাম, তারিখ, অনুমোদন ও স্বাক্ষর) অপরিবর্তনীয়। ভিজ্যুয়াল পরিবর্তন নতুন সংস্করণে সংরক্ষিত হবে।"
                } else {
                    "Core issued data & signatures remain immutable. Layout customizations save into a new CertificateVersion."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Live Preview Box
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFFDFCF8),
                border = BorderStroke(2.dp, Color(android.graphics.Color.parseColor(style.primaryHex))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(headerNote, style = MaterialTheme.typography.labelLarge, color = Color(android.graphics.Color.parseColor(style.primaryHex)), fontWeight = FontWeight.Bold)
                    Text(certificate.title, style = MaterialTheme.typography.titleMedium, color = Color(android.graphics.Color.parseColor(style.primaryHex)), fontWeight = FontWeight.Bold)
                    Text(certificate.recipientDisplayName, style = MaterialTheme.typography.titleLarge, color = Color(0xFF0F172A), fontWeight = FontWeight.Bold)
                    Text(certificate.description, style = MaterialTheme.typography.bodySmall, color = Color(0xFF334155))
                    Text("Issued: ${certificate.issuingDate} • Code: ${certificate.verificationCode} • ${certificate.status}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF475569))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            if (showSigs) {
                                certificate.typedSignatures().forEach { s ->
                                    Text("Signed: ${s.approverName} (${s.approverDesignation})", style = MaterialTheme.typography.labelSmall, color = Color(0xFF1E293B))
                                }
                            }
                        }
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "Certificate QR Code",
                                modifier = Modifier.size(64.dp)
                            )
                        }
                    }
                }
            }

            // Style & Layout Controls
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CertificateStyle.entries.forEach { st ->
                    FilterChip(selected = style == st, onClick = { style = st }, label = { Text(st.label(language)) })
                }
            }
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("bn" to "বাংলা", "en" to "English", "bilingual" to "Bilingual").forEach { (k, lbl) ->
                    FilterChip(selected = certLang == k, onClick = { certLang = k }, label = { Text(lbl) })
                }
                listOf("A4", "A5").forEach { sz ->
                    FilterChip(selected = paperSize == sz, onClick = { paperSize = sz }, label = { Text(sz) })
                }
                listOf("LANDSCAPE" to (if (bn) "আড়াআড়ি" else "Landscape"), "PORTRAIT" to (if (bn) "লম্বা" else "Portrait")).forEach { (k, lbl) ->
                    FilterChip(selected = orientation == k, onClick = { orientation = k }, label = { Text(lbl) })
                }
            }

            OutlinedTextField(
                value = headerNote,
                onValueChange = { headerNote = it },
                label = { Text(if (bn) "সংস্থা / শীর্ষ শিরোনাম" else "Header / Organization Note") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (bn) "QR কোড" else "QR", style = MaterialTheme.typography.labelMedium)
                    Switch(checked = showQr, onCheckedChange = { showQr = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (bn) "স্বাক্ষর" else "Signatures", style = MaterialTheme.typography.labelMedium)
                    Switch(checked = showSigs, onCheckedChange = { showSigs = it })
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onSaveVersion(draftVersion) },
                    modifier = Modifier.weight(1f).testTag("cert_save_custom_version")
                ) {
                    Text(if (bn) "সংস্করণ সংরক্ষণ" else "Save Version")
                }
                OutlinedButton(
                    onClick = onVerifyQr,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (bn) "QR যাচাই" else "Verify QR")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onExportPdf(draftVersion) },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepRoyalBlue),
                    modifier = Modifier.weight(1f).testTag("cert_export_pdf_button")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (bn) "PDF তৈরি" else "Export PDF")
                }
                Button(
                    onClick = { onPrintNow(draftVersion) },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                    modifier = Modifier.weight(1f).testTag("cert_print_button")
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (bn) "প্রিন্ট করুন" else "Print")
                }
            }
            if (canAdmin && certificate.statusEnum() == CertificateLifecycleStatus.ISSUED) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onRequestStatusChange(CertificateLifecycleStatus.REVOKED) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (bn) "বাতিল (Revoke)" else "Revoke", color = MaterialTheme.colorScheme.error)
                    }
                    OutlinedButton(
                        onClick = { onRequestStatusChange(CertificateLifecycleStatus.SUPERSEDED) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (bn) "প্রতিস্থাপন (Supersede)" else "Supersede")
                    }
                }
            }
        }
    }
}
