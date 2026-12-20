package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminReport
import com.example.data.model.AdminReportLevel
import com.example.data.model.AdminWorkspace
import com.example.data.model.AppLanguage
import com.example.data.model.ArchiveDocument
import com.example.data.model.ColumnTemplate
import com.example.data.model.NoteRecord
import com.example.data.model.Phase5Calculations
import com.example.data.model.ReportCalculations
import com.example.data.model.ReportColumnType
import com.example.data.model.ReportExpenseRow
import com.example.data.model.ReportIncomeRow
import com.example.data.model.ReportPrintLayoutStyle
import com.example.data.model.ReportQualityControlEngine
import com.example.data.model.ReportWorkflowStatus
import com.example.data.model.ReportingPeriodType
import com.example.data.model.UserRole
import com.example.ui.i18n.BilingualStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.MutedGold
import com.example.ui.theme.StatusExpense
import com.example.ui.theme.StatusIncome
import com.example.ui.theme.StatusWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminReportWizardScreen(
    language: AppLanguage,
    userRole: UserRole,
    initialReport: AdminReport?,
    workspaces: List<AdminWorkspace>,
    columnTemplates: List<ColumnTemplate>,
    documents: List<ArchiveDocument>,
    parseTakaToPaisa: (String) -> Long?,
    onSaveWorkspace: (AdminWorkspace) -> Unit,
    onSaveDraft: (AdminReport) -> Unit,
    onSubmitReport: (AdminReport) -> Unit,
    onReviewReport: (AdminReport, ReportWorkflowStatus, String) -> Unit,
    onGeneratePdf: (AdminReport, ReportPrintLayoutStyle) -> Unit,
    onBackToReports: () -> Unit,
    existingReports: List<AdminReport> = emptyList(),
    onResubmitReport: (AdminReport, String) -> Unit = { r, _ -> onSubmitReport(r) },
    onAddReviewComment: (AdminReport, String) -> Unit = { _, _ -> },
    onAiPolishSummary: (AdminReport, (String) -> Unit) -> Unit = { r, cb ->
        cb(ReportQualityControlEngine.normalizeAdministrativeText(r.generalSummary, language))
    }
) {
    val strings = BilingualStrings.get(language)
    val bn = language == AppLanguage.BENGALI
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    var draft by remember(initialReport?.id) {
        mutableStateOf(
            initialReport ?: run {
                val firstWs = workspaces.firstOrNull()
                val bounds = ReportCalculations.calculatePeriodBounds(
                    periodType = ReportingPeriodType.MONTHLY,
                    anchorIsoDate = today,
                    deadlineDayOfMonth = firstWs?.deadlineDayOfMonth?.toInt() ?: 5
                )
                AdminReport(
                    workspaceId = firstWs?.id?.ifBlank { "default" } ?: "default",
                    workspaceName = firstWs?.name ?: "E-Register Central",
                    reportLevel = firstWs?.level ?: AdminReportLevel.CENTRAL.name,
                    periodType = ReportingPeriodType.MONTHLY.name,
                    periodLabel = bounds.periodLabel,
                    startDate = bounds.startDate,
                    endDate = bounds.endDate,
                    submissionDeadline = bounds.defaultDeadlineDate,
                    title = if (bn) "মাসিক প্রশাসনিক প্রতিবেদন (${bounds.periodLabel})" else "Monthly Administrative Report (${bounds.periodLabel})",
                    refNumber = "RPT-${bounds.periodLabel}-${(100..999).random()}",
                    columnTemplateId = columnTemplates.firstOrNull()?.id ?: ""
                )
            }
        )
    }

    var currentStep by remember { mutableIntStateOf(1) }
    var activeModuleIdx by remember { mutableIntStateOf(1) }
    var showNewWorkspaceDialog by remember { mutableStateOf(false) }
    var reviewerNoteInput by remember(draft.id) { mutableStateOf(draft.reviewerComments) }
    var selectedPdfLayout by remember { mutableStateOf(ReportPrintLayoutStyle.ORIGINAL_FORM) }
    var aiSuggestedSummary by remember(draft.id) { mutableStateOf<String?>(null) }
    var aiPolishBusy by remember(draft.id) { mutableStateOf(false) }

    val stepTitles = if (bn) {
        listOf(
            "১. ওয়ার্কস্পেস নির্বাচন",
            "২. প্রশাসনিক স্তর",
            "৩. সময়কাল ও সময়সীমা",
            "৪. সাধারণ তথ্য",
            "৫. ১২টি প্রতিবেদন বিভাগ",
            "৬. স্বয়ংক্রিয় হিসাব পর্যালোচনা",
            "৭. সহায়ক নথি সংযুক্তি",
            "৮. খসড়া / দাখিল ও রিভিউ",
            "৯. পিডিএফ ও প্রিন্ট"
        )
    } else {
        listOf(
            "1. Workspace",
            "2. Admin Level",
            "3. Reporting Period",
            "4. General Info",
            "5. 12 Report Sections",
            "6. Review Totals",
            "7. Attachments",
            "8. Draft / Submit & Review",
            "9. Generate PDF"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_report_wizard_screen")
    ) {
        // Progress Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stepTitles[currentStep - 1],
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = DeepForestGreen
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${draft.statusEnum().label(language)} • $currentStep / 9",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { currentStep / 9f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = DeepForestGreen
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..9).forEach { s ->
                        FilterChip(
                            selected = currentStep == s,
                            onClick = { currentStep = s },
                            label = { Text(if (bn) "ধাপ $s" else "S$s", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (currentStep) {
                1 -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (bn) "প্রশাসনিক ওয়ার্কস্পেস নির্বাচন করুন" else "Select Administrative Workspace",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (userRole.isAdminOrSuper()) {
                                        TextButton(onClick = { showNewWorkspaceDialog = true }) {
                                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (bn) "নতুন ওয়ার্কস্পেস" else "New Workspace")
                                        }
                                    }
                                }
                                Text(
                                    text = if (bn) "এগুলো প্রশাসনিক কাজের পরিধি—কোনো ব্যক্তিগত সদস্যপদ শ্রেণিবিভাগ নয়।" else "Workspaces isolate records by administrative office tier (no personal membership classification).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                workspaces.forEach { ws ->
                                    val selected = draft.workspaceId == ws.id || (draft.workspaceId == "default" && ws == workspaces.firstOrNull())
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) DeepForestGreen.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        border = BorderStroke(1.dp, if (selected) DeepForestGreen else MaterialTheme.colorScheme.outline),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val bounds = ReportCalculations.calculatePeriodBounds(
                                                    periodType = draft.periodEnum(),
                                                    anchorIsoDate = today,
                                                    deadlineDayOfMonth = ws.deadlineDayOfMonth.toInt()
                                                )
                                                draft = draft.copy(
                                                    workspaceId = ws.id.ifBlank { ws.code },
                                                    workspaceName = ws.name,
                                                    reportLevel = ws.level,
                                                    submissionDeadline = bounds.defaultDeadlineDate
                                                )
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(ws.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    "${ws.code} • ${ws.levelEnum().label(language)} • Deadline day: ${ws.deadlineDayOfMonth}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (selected) {
                                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = DeepForestGreen)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (bn) "প্রশাসনিক প্রতিবেদন স্তর (৬টি স্তর)" else "Administrative Report Level (6 Tiers)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                AdminReportLevel.entries.forEach { lvl ->
                                    val sel = draft.levelEnum() == lvl
                                    FilterChip(
                                        selected = sel,
                                        onClick = { draft = draft.copy(reportLevel = lvl.name) },
                                        label = { Text("${lvl.labelBn} / ${lvl.labelEn}") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item {
                        val activeWs = workspaces.firstOrNull { it.id == draft.workspaceId }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = if (bn) "প্রতিবেদনের সময়কাল নির্বাচন" else "Select Reporting Period",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ReportingPeriodType.entries.forEach { pt ->
                                        FilterChip(
                                            selected = draft.periodEnum() == pt,
                                            onClick = {
                                                val bounds = ReportCalculations.calculatePeriodBounds(
                                                    periodType = pt,
                                                    anchorIsoDate = today,
                                                    customStart = draft.startDate,
                                                    customEnd = draft.endDate,
                                                    deadlineDayOfMonth = activeWs?.deadlineDayOfMonth?.toInt() ?: 5
                                                )
                                                draft = draft.copy(
                                                    periodType = pt.name,
                                                    periodLabel = bounds.periodLabel,
                                                    startDate = bounds.startDate,
                                                    endDate = bounds.endDate,
                                                    submissionDeadline = bounds.defaultDeadlineDate
                                                )
                                            },
                                            label = { Text(pt.label(language)) }
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = draft.periodLabel,
                                    onValueChange = { draft = draft.copy(periodLabel = it) },
                                    label = { Text(if (bn) "সময়কাল লেবেল" else "Period Label") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = draft.startDate,
                                        onValueChange = { draft = draft.copy(startDate = it) },
                                        label = { Text(if (bn) "শুরুর তারিখ" else "Start Date") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = draft.endDate,
                                        onValueChange = { draft = draft.copy(endDate = it) },
                                        label = { Text(if (bn) "শেষ তারিখ" else "End Date") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedTextField(
                                    value = draft.submissionDeadline,
                                    onValueChange = { draft = draft.copy(submissionDeadline = it) },
                                    enabled = userRole.isAdminOrSuper(),
                                    label = { Text(if (bn) "জমা দেওয়ার শেষ তারিখ (অ্যাডমিন)" else "Submission Deadline (Admin)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                4 -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = if (bn) "সাধারণ প্রশাসনিক তথ্য" else "General Administrative Information",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedTextField(
                                    value = draft.title,
                                    onValueChange = { draft = draft.copy(title = it) },
                                    label = { Text(if (bn) "প্রতিবেদনের শিরোনাম *" else "Report Title *") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = draft.refNumber,
                                        onValueChange = { draft = draft.copy(refNumber = it) },
                                        label = { Text(if (bn) "রেফারেন্স নং *" else "Reference No *") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = draft.reportingDesk,
                                        onValueChange = { draft = draft.copy(reportingDesk = it) },
                                        label = { Text(if (bn) "দায়িত্বশীল ডেস্ক" else "Reporting Desk") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedTextField(
                                    value = draft.preparedByRole,
                                    onValueChange = { draft = draft.copy(preparedByRole = it) },
                                    label = { Text(if (bn) "প্রস্তুতকারীর ভূমিকা" else "Prepared By Role") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = draft.generalSummary,
                                    onValueChange = { draft = draft.copy(generalSummary = it) },
                                    label = { Text(if (bn) "সাধারণ প্রশাসনিক সারসংক্ষেপ" else "General Administrative Overview") },
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedButton(
                                    enabled = userRole.canEdit() && !aiPolishBusy,
                                    onClick = {
                                        aiPolishBusy = true
                                        onAiPolishSummary(draft) { suggestion ->
                                            aiPolishBusy = false
                                            aiSuggestedSummary = suggestion
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("ai_polish_summary_button")
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (aiPolishBusy) (if (bn) "AI ভাষা যাচাই চলছে..." else "Polishing Language...")
                                        else (if (bn) "AI ভাষা, বানান ও বিন্যাস পরামর্শ" else "AI Language & Formatting Polish")
                                    )
                                }
                                aiSuggestedSummary?.let { suggested ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = DeepForestGreen.copy(alpha = 0.08f),
                                        border = BorderStroke(1.dp, DeepForestGreen.copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth().testTag("ai_polish_preview_card")
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = if (bn) "AI পরামর্শ (আপনার সম্মতি ছাড়া পরিবর্তন হবে না):" else "Advisory AI Suggestion (requires your confirmation):",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = DeepForestGreen
                                            )
                                            Text(suggested, style = MaterialTheme.typography.bodySmall)
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = {
                                                        draft = draft.copy(generalSummary = suggested)
                                                        aiSuggestedSummary = null
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                                                    modifier = Modifier.weight(1f).testTag("apply_ai_polish_button")
                                                ) {
                                                    Text(if (bn) "প্রয়োগ করুন" else "Apply Suggestion")
                                                }
                                                TextButton(
                                                    onClick = { aiSuggestedSummary = null },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text(strings.cancel)
                                                }
                                            }
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(strings.bismillahOptional, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = draft.includeBismillahHeader,
                                        onCheckedChange = { draft = draft.copy(includeBismillahHeader = it) }
                                    )
                                }
                            }
                        }
                    }
                }

                5 -> {
                    item {
                        val sectionLabels = if (bn) {
                            listOf(
                                "১. সাধারণ তথ্য", "২. সভা", "৩. কার্যক্রম", "৪. শিক্ষা",
                                "৫. প্রকাশনা", "৬. প্রাতিষ্ঠানিক", "৭. পাঠাগার", "৮. আর্থিক",
                                "৯. কল্যাণ", "১০. সমস্যা/সুযোগ", "১১. দায়িত্ব", "১২. বার্ষিক ও কলাম"
                            )
                        } else {
                            listOf(
                                "1. General", "2. Meetings", "3. Activities", "4. Education",
                                "5. Publications", "6. Admin", "7. Library", "8. Finance",
                                "9. Welfare", "10. Challenges", "11. Duties", "12. Perf & Columns"
                            )
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            sectionLabels.forEachIndexed { idx, lbl ->
                                FilterChip(
                                    selected = activeModuleIdx == (idx + 1),
                                    onClick = { activeModuleIdx = idx + 1 },
                                    label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                    item {
                        WizardSectionEditorCard(
                            moduleIndex = activeModuleIdx,
                            language = language,
                            draft = draft,
                            columnTemplates = columnTemplates,
                            parseTakaToPaisa = parseTakaToPaisa,
                            onDraftChange = { draft = it }
                        )
                    }
                }

                6 -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (bn) "স্বয়ংক্রিয় হিসাব পর্যালোচনা" else "Review Automatic Calculations",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                ReviewRow(
                                    if (bn) "প্রারম্ভিক জের" else "Opening Balance",
                                    BilingualStrings.formatBdt(draft.openingBalancePaisa, language)
                                )
                                ReviewRow(
                                    if (bn) "মোট আয়" else "Total Income",
                                    BilingualStrings.formatBdt(draft.totalIncomePaisa(), language),
                                    StatusIncome
                                )
                                ReviewRow(
                                    if (bn) "মোট ব্যয়" else "Total Expenditure",
                                    BilingualStrings.formatBdt(draft.totalExpensePaisa(), language),
                                    StatusExpense
                                )
                                HorizontalDivider()
                                ReviewRow(
                                    if (bn) "সমাপনী জের (Opening + Income - Expense)" else "Closing Balance (Opening + Income - Expense)",
                                    BilingualStrings.formatBdt(draft.closingBalancePaisa(), language),
                                    DeepForestGreen
                                )
                                HorizontalDivider()
                                val incStr = String.format(Locale.US, "%+.2f", draft.increaseValue())
                                ReviewRow(if (bn) "বৃদ্ধি (Current - Previous)" else "Increase (Current - Previous)", incStr)
                                ReviewRow(
                                    if (bn) "শতকরা পরিবর্তন (%)" else "Percentage Change (%)",
                                    ReportCalculations.formatPercentOrNa(draft.percentageChange(), language)
                                )
                                ReviewRow(
                                    if (bn) "অর্জন হার (%)" else "Achievement Rate (%)",
                                    ReportCalculations.formatPercentOrNa(draft.achievementRate(), language)
                                )
                                ReviewRow(
                                    if (bn) "শিক্ষা অর্জন হার" else "Education Achievement Rate",
                                    ReportCalculations.formatPercentOrNa(
                                        ReportCalculations.calculateAchievementRate(
                                            draft.eduAchieved.toDouble(),
                                            draft.eduTarget.toDouble()
                                        ),
                                        language
                                    )
                                )
                                HorizontalDivider()
                                Text(
                                    text = if (bn) "হিসাব নিরীক্ষা সূত্র (Audit Trail)" else "Calculation Audit Trail",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = DeepForestGreen
                                )
                                ReportCalculations.buildCalculationAuditTrail(draft, language).forEach { line ->
                                    Text(
                                        text = "• $line",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                7 -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (bn) "আর্কাইভ থেকে সহায়ক নথি সংযুক্ত করুন" else "Attach Supporting Archive Documents",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                val shareableDocs = documents.filter { it.sharedScope != "PRIVATE" }
                                if (shareableDocs.isEmpty()) {
                                    Text(
                                        text = if (bn) "নথি আর্কাইভে শেয়ারযোগ্য কোনো নথি নেই (ব্যক্তিগত নথি সুরক্ষিতভাবে বাদ রাখা হয়েছে)।" else "No shareable documents in Archive (Private docs are strictly excluded).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    shareableDocs.forEach { doc ->
                                        val refLabel = "${doc.refNumber}: ${doc.title}"
                                        val checked = refLabel in draft.attachmentRefs
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    val next = if (checked) draft.attachmentRefs - refLabel else draft.attachmentRefs + refLabel
                                                    draft = draft.copy(attachmentRefs = next)
                                                },
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = { isChecked ->
                                                    val next = if (isChecked) draft.attachmentRefs + refLabel else draft.attachmentRefs - refLabel
                                                    draft = draft.copy(attachmentRefs = next)
                                                }
                                            )
                                            Column {
                                                Text(doc.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                                Text("${doc.refNumber} • ${doc.fileType}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                8 -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = if (bn) "খসড়া সংরক্ষণ, দাখিল ও পর্যালোচনা কর্মপ্রবাহ" else "Draft Save, Submission & Review Workflow",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "${if (bn) "বর্তমান অবস্থা" else "Current Status"}: ${draft.statusEnum().label(language)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = DeepForestGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (draft.submittedDateLabel.isNotBlank()) {
                                    Text("${if (bn) "দাখিলের তারিখ" else "Submitted"}: ${draft.submittedDateLabel}", style = MaterialTheme.typography.labelSmall)
                                }
                                if (draft.reviewedDateLabel.isNotBlank()) {
                                    Text("${if (bn) "পর্যালোচনার তারিখ" else "Reviewed"}: ${draft.reviewedDateLabel}", style = MaterialTheme.typography.labelSmall)
                                }
                                val qualityReport = remember(draft, existingReports, language) {
                                    ReportQualityControlEngine.evaluate(draft, existingReports, language)
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (qualityReport.blockingErrors.isNotEmpty()) StatusExpense.copy(alpha = 0.08f)
                                    else if (qualityReport.warnings.isNotEmpty()) StatusWarning.copy(alpha = 0.1f)
                                    else StatusIncome.copy(alpha = 0.08f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (qualityReport.blockingErrors.isNotEmpty()) StatusExpense
                                        else if (qualityReport.warnings.isNotEmpty()) StatusWarning
                                        else StatusIncome
                                    ),
                                    modifier = Modifier.fillMaxWidth().testTag("report_quality_control_card")
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (bn) "রিপোর্ট মান নিয়ন্ত্রণ ও পূর্ণতা যাচাই" else "Report Quality Control",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (bn) "মান: ${qualityReport.qualityScore}% • পূর্ণতা: ${qualityReport.completenessPercent}%" else "Quality: ${qualityReport.qualityScore}% • Comp: ${qualityReport.completenessPercent}%",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (qualityReport.blockingErrors.isNotEmpty()) StatusExpense else DeepForestGreen
                                            )
                                        }
                                        qualityReport.blockingErrors.forEach { err ->
                                            Text("• [Error] $err", style = MaterialTheme.typography.labelSmall, color = StatusExpense)
                                        }
                                        qualityReport.warnings.take(4).forEach { warn ->
                                            Text("• $warn", style = MaterialTheme.typography.labelSmall, color = StatusWarning)
                                        }
                                        if (qualityReport.missingSections.isNotEmpty()) {
                                            Text(
                                                text = if (bn) "অনুপস্থিত/সংক্ষিপ্ত অংশ: ${qualityReport.missingSections.joinToString(", ")}" else "Incomplete sections: ${qualityReport.missingSections.joinToString(", ")}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                val duplicateConflict = remember(existingReports, draft) {
                                    ReportCalculations.hasDuplicatePeriodSubmission(existingReports, draft)
                                }
                                if (duplicateConflict != null) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = StatusWarning.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, StatusWarning)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = if (bn) {
                                                    "সতর্কতা: একই ওয়ার্কস্পেস ও সময়কালে (${draft.periodLabel}) ইতিমধ্যে একটি প্রতিবেদন (${duplicateConflict.refNumber}) দাখিল রয়েছে। অনুমোদিত সংশোধন ছাড়া ডুপ্লিকেট দাখিল ব্লক করা হয়েছে।"
                                                } else {
                                                    "Duplicate Period Guard: Report ${duplicateConflict.refNumber} is already submitted for ${draft.periodLabel}. Authorize a revision to submit an amended report."
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = StatusWarning,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (bn) "সংশোধিত প্রতিবেদন হিসেবে চিহ্নিত করুন (Revision)" else "Mark as Official Revision",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = draft.isRevision,
                                        onCheckedChange = { draft = draft.copy(isRevision = it) },
                                        modifier = Modifier.testTag("wizard_revision_switch")
                                    )
                                }
                                if (draft.isRevision) {
                                    OutlinedTextField(
                                        value = draft.revisionNote,
                                        onValueChange = { draft = draft.copy(revisionNote = it) },
                                        label = { Text(if (bn) "সংশোধনের কারণ *" else "Revision Note *") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                HorizontalDivider()
                                SignatureConfiguratorSection(
                                    language = language,
                                    signatures = draft.signatureConfigs,
                                    enabled = userRole.canEdit(),
                                    onSignaturesChange = { updated -> draft = draft.copy(signatureConfigs = updated) }
                                )
                                val currentWorkflowStatus = draft.statusEnum()
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { onSaveDraft(draft) },
                                        enabled = userRole.canEdit(),
                                        modifier = Modifier.weight(1f).testTag("wizard_save_draft_button")
                                    ) {
                                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.saveDraft)
                                    }
                                    if (currentWorkflowStatus == ReportWorkflowStatus.RETURNED_FOR_CORRECTION) {
                                        Button(
                                            onClick = { onResubmitReport(draft, reviewerNoteInput) },
                                            enabled = userRole.canEdit() &&
                                                Phase5Calculations.isValidWorkflowTransition(currentWorkflowStatus, ReportWorkflowStatus.SUBMITTED, userRole) &&
                                                duplicateConflict == null &&
                                                (!draft.isRevision || draft.revisionNote.isNotBlank()),
                                            colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                                            modifier = Modifier.weight(1f).testTag("wizard_resubmit_button")
                                        ) {
                                            Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (bn) "সংশোধিত পুনঃদাখিল" else "Resubmit Corrected")
                                        }
                                    } else {
                                        Button(
                                            onClick = { onSubmitReport(draft) },
                                            enabled = userRole.canEdit() &&
                                                Phase5Calculations.isValidWorkflowTransition(currentWorkflowStatus, ReportWorkflowStatus.SUBMITTED, userRole) &&
                                                duplicateConflict == null &&
                                                (!draft.isRevision || draft.revisionNote.isNotBlank()),
                                            colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                                            modifier = Modifier.weight(1f).testTag("wizard_submit_button")
                                        ) {
                                            Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(strings.submitForReview)
                                        }
                                    }
                                }
                                if (userRole.canEdit()) {
                                    HorizontalDivider()
                                    Text(
                                        text = if (userRole.isAdminOrSuper()) {
                                            if (bn) "অ্যাডমিন অনুমোদন ও মন্তব্য" else "Administrator Review Actions & Comments"
                                        } else {
                                            if (bn) "পর্যালোচনা মন্তব্য" else "Workflow Review Comments"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    OutlinedTextField(
                                        value = reviewerNoteInput,
                                        onValueChange = { reviewerNoteInput = it },
                                        label = { Text(if (bn) "পর্যালোচকের মন্তব্য (ফেরত পাঠাতে আবশ্যক)" else "Reviewer Comment (required for return)") },
                                        minLines = 2,
                                        modifier = Modifier.fillMaxWidth().testTag("wizard_reviewer_comment_input")
                                    )
                                    if (draft.id.isNotBlank()) {
                                        OutlinedButton(
                                            enabled = reviewerNoteInput.trim().isNotEmpty(),
                                            onClick = { onAddReviewComment(draft, reviewerNoteInput.trim()) },
                                            modifier = Modifier.testTag("wizard_add_comment_button")
                                        ) {
                                            Text(if (bn) "মন্তব্য যোগ করুন" else "Post Review Comment")
                                        }
                                    }
                                    if (userRole.isAdminOrSuper()) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                enabled = Phase5Calculations.isValidWorkflowTransition(currentWorkflowStatus, ReportWorkflowStatus.UNDER_REVIEW, userRole),
                                                onClick = { onReviewReport(draft, ReportWorkflowStatus.UNDER_REVIEW, reviewerNoteInput) },
                                                colors = ButtonDefaults.buttonColors(containerColor = MutedGold, contentColor = Color(0xFF1A1F1D))
                                            ) {
                                                Text(ReportWorkflowStatus.UNDER_REVIEW.label(language))
                                            }
                                            Button(
                                                enabled = Phase5Calculations.isValidWorkflowTransition(currentWorkflowStatus, ReportWorkflowStatus.APPROVED, userRole),
                                                onClick = { onReviewReport(draft, ReportWorkflowStatus.APPROVED, reviewerNoteInput) },
                                                colors = ButtonDefaults.buttonColors(containerColor = StatusIncome)
                                            ) {
                                                Text(ReportWorkflowStatus.APPROVED.label(language))
                                            }
                                            OutlinedButton(
                                                enabled = Phase5Calculations.isValidWorkflowTransition(currentWorkflowStatus, ReportWorkflowStatus.RETURNED_FOR_CORRECTION, userRole) &&
                                                    reviewerNoteInput.trim().isNotEmpty(),
                                                onClick = { onReviewReport(draft, ReportWorkflowStatus.RETURNED_FOR_CORRECTION, reviewerNoteInput.trim()) }
                                            ) {
                                                Text(ReportWorkflowStatus.RETURNED_FOR_CORRECTION.label(language))
                                            }
                                            OutlinedButton(
                                                enabled = Phase5Calculations.isValidWorkflowTransition(currentWorkflowStatus, ReportWorkflowStatus.ARCHIVED, userRole),
                                                onClick = { onReviewReport(draft, ReportWorkflowStatus.ARCHIVED, reviewerNoteInput) }
                                            ) {
                                                Text(ReportWorkflowStatus.ARCHIVED.label(language))
                                            }
                                        }
                                    }
                                }
                                if (draft.revisionHistory.isNotEmpty()) {
                                    HorizontalDivider()
                                    Text(if (bn) "সংশোধন ইতিহাস (${draft.revisionHistory.size})" else "Revision History (${draft.revisionHistory.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    draft.revisionHistory.reversed().forEach { entry ->
                                        Text("• $entry", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                9 -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = if (bn) "পিডিএফ লেআউট নির্বাচন ও প্রিভিউ" else "Select PDF Layout & Generate",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                ReportPrintLayoutStyle.entries.forEach { layout ->
                                    FilterChip(
                                        selected = selectedPdfLayout == layout,
                                        onClick = { selectedPdfLayout = layout },
                                        label = { Text(layout.label(language)) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Button(
                                    onClick = {
                                        onSaveDraft(draft)
                                        onGeneratePdf(draft, selectedPdfLayout)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                                    modifier = Modifier.fillMaxWidth().testTag("wizard_generate_pdf_button")
                                ) {
                                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (bn) "প্রিন্ট সেন্টারে PDF প্রিভিউ ও এক্সপোর্ট" else "Open PDF Preview & Print")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Wizard Navigation Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        if (currentStep > 1) currentStep-- else onBackToReports()
                    }
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (currentStep > 1) (if (bn) "পূর্ববর্তী" else "Previous") else (if (bn) "ফিরে যান" else "Reports"))
                }
                if (userRole.canEdit()) {
                    TextButton(onClick = { onSaveDraft(draft) }) {
                        Text(strings.saveDraft)
                    }
                }
                Button(
                    onClick = {
                        if (currentStep < 9) currentStep++ else onGeneratePdf(draft, selectedPdfLayout)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen)
                ) {
                    Text(if (currentStep < 9) (if (bn) "পরবর্তী" else "Next") else "PDF")
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }

    if (showNewWorkspaceDialog) {
        var wsName by remember { mutableStateOf("") }
        var wsCode by remember { mutableStateOf("WS-${(workspaces.size + 1).toString().padStart(2, '0')}") }
        var wsLevel by remember { mutableStateOf(AdminReportLevel.DISTRICT) }
        var wsDeadline by remember { mutableStateOf("5") }
        AlertDialog(
            onDismissRequest = { showNewWorkspaceDialog = false },
            title = { Text(if (bn) "নতুন প্রশাসনিক ওয়ার্কস্পেস" else "Create Administrative Workspace") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = wsName, onValueChange = { wsName = it }, label = { Text(if (bn) "নাম" else "Workspace Name") }, singleLine = true)
                    OutlinedTextField(value = wsCode, onValueChange = { wsCode = it }, label = { Text(if (bn) "কোড" else "Code") }, singleLine = true)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AdminReportLevel.entries.forEach { lvl ->
                            FilterChip(selected = wsLevel == lvl, onClick = { wsLevel = lvl }, label = { Text(lvl.label(language)) })
                        }
                    }
                    OutlinedTextField(
                        value = wsDeadline,
                        onValueChange = { wsDeadline = it },
                        label = { Text(if (bn) "মাসের শেষ তারিখ (১-২৮)" else "Deadline Day of Month (1-28)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (wsName.isNotBlank()) {
                        onSaveWorkspace(
                            AdminWorkspace(
                                name = wsName.trim(),
                                code = wsCode.trim(),
                                level = wsLevel.name,
                                deadlineDayOfMonth = wsDeadline.toLongOrNull()?.coerceIn(1L, 28L) ?: 5L
                            )
                        )
                        showNewWorkspaceDialog = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showNewWorkspaceDialog = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun WizardSectionEditorCard(
    moduleIndex: Int,
    language: AppLanguage,
    draft: AdminReport,
    columnTemplates: List<ColumnTemplate>,
    parseTakaToPaisa: (String) -> Long?,
    onDraftChange: (AdminReport) -> Unit
) {
    val bn = language == AppLanguage.BENGALI
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (moduleIndex) {
                1 -> {
                    Text(if (bn) "১. সাধারণ তথ্য" else "1. General Information", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = draft.generalSummary, onValueChange = { onDraftChange(draft.copy(generalSummary = it)) }, label = { Text(if (bn) "সারসংক্ষেপ" else "Overview") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                }
                2 -> {
                    Text(if (bn) "২. সভা সারসংক্ষেপ" else "2. Meeting Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberInputField(if (bn) "মোট সভা" else "Meetings", draft.meetingsCount, { onDraftChange(draft.copy(meetingsCount = it)) }, Modifier.weight(1f))
                        NumberInputField(if (bn) "মোট উপস্থিতি (সমষ্টিগত)" else "Aggregate Attendance", draft.totalAggregateAttendance, { onDraftChange(draft.copy(totalAggregateAttendance = it)) }, Modifier.weight(1f))
                    }
                    NumberInputField(if (bn) "গৃহীত সিদ্ধান্ত সংখ্যা" else "Resolutions Count", draft.resolutionsCount, { onDraftChange(draft.copy(resolutionsCount = it)) }, Modifier.fillMaxWidth())
                    OutlinedTextField(value = draft.meetingHighlights, onValueChange = { onDraftChange(draft.copy(meetingHighlights = it)) }, label = { Text(if (bn) "গুরুত্বপূর্ণ সিদ্ধান্ত ও আলোচনা" else "Meeting Highlights") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
                3 -> {
                    Text(if (bn) "৩. সাধারণ কার্যক্রম সারসংক্ষেপ" else "3. General Activity Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberInputField(if (bn) "লক্ষ্যমাত্রা" else "Target", draft.activitiesTarget, { onDraftChange(draft.copy(activitiesTarget = it)) }, Modifier.weight(1f))
                        NumberInputField(if (bn) "সম্পন্ন" else "Completed", draft.activitiesCompleted, { onDraftChange(draft.copy(activitiesCompleted = it)) }, Modifier.weight(1f))
                        NumberInputField(if (bn) "চলমান" else "In Progress", draft.activitiesInProgress, { onDraftChange(draft.copy(activitiesInProgress = it)) }, Modifier.weight(1f))
                    }
                    OutlinedTextField(value = draft.activityHighlights, onValueChange = { onDraftChange(draft.copy(activityHighlights = it)) }, label = { Text(if (bn) "কার্যক্রমের বিবরণ" else "Activity Highlights") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
                4 -> {
                    Text(if (bn) "৪. শিক্ষা ও প্রশিক্ষণ কর্মসূচি" else "4. Academic & Educational Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberInputField(if (bn) "শিক্ষামূলক সেশন" else "Edu Sessions", draft.eduSessionsCount, { onDraftChange(draft.copy(eduSessionsCount = it)) }, Modifier.weight(1f))
                        NumberInputField(if (bn) "কর্মশালা" else "Workshops", draft.eduWorkshopsCount, { onDraftChange(draft.copy(eduWorkshopsCount = it)) }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberInputField(if (bn) "লক্ষ্যমাত্রা" else "Target", draft.eduTarget, { onDraftChange(draft.copy(eduTarget = it)) }, Modifier.weight(1f))
                        NumberInputField(if (bn) "অর্জন" else "Achieved", draft.eduAchieved, { onDraftChange(draft.copy(eduAchieved = it)) }, Modifier.weight(1f))
                    }
                    OutlinedTextField(value = draft.eduNotes, onValueChange = { onDraftChange(draft.copy(eduNotes = it)) }, label = { Text(if (bn) "শিক্ষা বিষয়ক নোট" else "Academic Notes") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
                5 -> {
                    Text(if (bn) "৫. প্রকাশনা ও নথি বিতরণ" else "5. Publication & Document Distribution", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberInputField(if (bn) "বিতরণকৃত প্রকাশনা" else "Publications", draft.publicationsDistributed, { onDraftChange(draft.copy(publicationsDistributed = it)) }, Modifier.weight(1f))
                        NumberInputField(if (bn) "বিজ্ঞপ্তি / সার্কুলার" else "Circulars", draft.circularsIssued, { onDraftChange(draft.copy(circularsIssued = it)) }, Modifier.weight(1f))
                        NumberInputField(if (bn) "আর্কাইভ নথি" else "Archived Docs", draft.documentsArchivedCount, { onDraftChange(draft.copy(documentsArchivedCount = it)) }, Modifier.weight(1f))
                    }
                    OutlinedTextField(value = draft.distributionNotes, onValueChange = { onDraftChange(draft.copy(distributionNotes = it)) }, label = { Text(if (bn) "বিতরণ বিবরণ" else "Distribution Notes") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
                6 -> {
                    Text(if (bn) "৬. প্রাতিষ্ঠানিক প্রশাসনিক সারসংক্ষেপ" else "6. Institutional Administrative Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberInputField(if (bn) "অফিস কার্যদিবস" else "Office Days", draft.officeDeskDays, { onDraftChange(draft.copy(officeDeskDays = it)) }, Modifier.weight(1f))
                        NumberInputField(if (bn) "প্রশাসনিক পর্যালোচনা" else "Admin Reviews", draft.administrativeReviewsCount, { onDraftChange(draft.copy(administrativeReviewsCount = it)) }, Modifier.weight(1f))
                    }
                    OutlinedTextField(value = draft.administrativeInitiatives, onValueChange = { onDraftChange(draft.copy(administrativeInitiatives = it)) }, label = { Text(if (bn) "উদ্যোগ ও সমন্বয়" else "Administrative Initiatives") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
                7 -> {
                    Text(if (bn) "৭. পাঠাগার ও পঠন সামগ্রী" else "7. Library & Reading Resources", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberInputField(if (bn) "উপলব্ধ বই" else "Books Avail.", draft.booksAvailable, { onDraftChange(draft.copy(booksAvailable = it)) }, Modifier.weight(1f))
                        NumberInputField(if (bn) "বই ইস্যু" else "Books Issued", draft.booksIssued, { onDraftChange(draft.copy(booksIssued = it)) }, Modifier.weight(1f))
                        NumberInputField(if (bn) "বই ফেরত" else "Returned", draft.booksReturned, { onDraftChange(draft.copy(booksReturned = it)) }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberInputField(if (bn) "ক্ষতিগ্রস্ত/নিখোঁজ" else "Damaged/Missing", draft.damagedOrMissingBooks, { onDraftChange(draft.copy(damagedOrMissingBooks = it)) }, Modifier.weight(1f))
                        NumberInputField(if (bn) "পাঠ উপকরণ" else "Resources", draft.readingResourcesCount, { onDraftChange(draft.copy(readingResourcesCount = it)) }, Modifier.weight(1f))
                        NumberInputField(if (bn) "সংরক্ষিত নথি" else "Edu Docs", draft.eduDocumentsArchived, { onDraftChange(draft.copy(eduDocumentsArchived = it)) }, Modifier.weight(1f))
                    }
                }
                8 -> {
                    Text(if (bn) "৮. আর্থিক প্রতিবেদন (আয়, বাজেট বরাদ্দ ও ব্যয়)" else "8. Financial Report (Budget, Income & Expenditure)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    val finCheck = remember(draft, language) { draft.validateFinancials(language) }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (finCheck.errors.isNotEmpty()) StatusExpense.copy(alpha = 0.1f)
                        else if (finCheck.isDeficit) StatusWarning.copy(alpha = 0.12f)
                        else StatusIncome.copy(alpha = 0.1f),
                        border = BorderStroke(
                            1.dp,
                            if (finCheck.errors.isNotEmpty()) StatusExpense
                            else if (finCheck.isDeficit) StatusWarning
                            else StatusIncome
                        )
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (bn) {
                                    "বাজেট বরাদ্দ: ${BilingualStrings.formatBdt(finCheck.totalBudgetAllocationPaisa, language)} • " +
                                        "${if (finCheck.isDeficit) "ঘাটতি" else "উদ্বৃত্ত"}: ${BilingualStrings.formatBdt(finCheck.surplusOrDeficitPaisa, language)} • " +
                                        "সমাপনী জের: ${BilingualStrings.formatBdt(finCheck.closingBalancePaisa, language)}"
                                } else {
                                    "Budget: ${BilingualStrings.formatBdt(finCheck.totalBudgetAllocationPaisa, language)} • " +
                                        "${if (finCheck.isDeficit) "Deficit" else "Surplus"}: ${BilingualStrings.formatBdt(finCheck.surplusOrDeficitPaisa, language)} • " +
                                        "Closing: ${BilingualStrings.formatBdt(finCheck.closingBalancePaisa, language)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            finCheck.errors.forEach { err ->
                                Text("• $err", style = MaterialTheme.typography.labelSmall, color = StatusExpense)
                            }
                            finCheck.warnings.forEach { warn ->
                                Text("• $warn", style = MaterialTheme.typography.labelSmall, color = StatusWarning)
                            }
                        }
                    }
                    var openingText by remember(draft.id) { mutableStateOf((draft.openingBalancePaisa / 100.0).toString()) }
                    OutlinedTextField(
                        value = openingText,
                        onValueChange = {
                            openingText = it
                            val p = parseTakaToPaisa(it)
                            if (p != null) onDraftChange(draft.copy(openingBalancePaisa = p))
                        },
                        label = { Text(if (bn) "পূর্ববর্তী / প্রারম্ভিক জের (BDT ৳)" else "Previous / Opening Balance (BDT ৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Income Table
                    Text(if (bn) "আয় টেবিল (${draft.incomeEntries.size})" else "Income Table (${draft.incomeEntries.size})", style = MaterialTheme.typography.labelLarge, color = StatusIncome, fontWeight = FontWeight.Bold)
                    draft.incomeEntries.forEachIndexed { idx, row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${row.category} • Ref: ${row.receiptRef.ifBlank { "-" }}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "Budget: ${BilingualStrings.formatBdt(row.budgetAllocationPaisa, language)} • Total: ${BilingualStrings.formatBdt(row.totalPaisa(), language)} (Due: ${BilingualStrings.formatBdt(row.outstandingPaisa, language)})",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            IconButton(onClick = {
                                onDraftChange(draft.copy(incomeEntries = draft.incomeEntries.filterIndexed { i, _ -> i != idx }))
                            }) {
                                Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    var incCat by remember { mutableStateOf("") }
                    var incBudget by remember { mutableStateOf("0") }
                    var incOpen by remember { mutableStateOf("0") }
                    var incRec by remember { mutableStateOf("") }
                    var incDue by remember { mutableStateOf("0") }
                    var incRef by remember { mutableStateOf("") }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = incCat, onValueChange = { incCat = it }, label = { Text(if (bn) "আয় খাত" else "Category") }, singleLine = true, modifier = Modifier.weight(1.2f))
                        OutlinedTextField(value = incBudget, onValueChange = { incBudget = it }, label = { Text(if (bn) "বাজেট বরাদ্দ ৳" else "Budget ৳") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = incRec, onValueChange = { incRec = it }, label = { Text(if (bn) "প্রাপ্তি ৳" else "Received ৳") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = incOpen, onValueChange = { incOpen = it }, label = { Text(if (bn) "জের ৳" else "Opening ৳") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = incDue, onValueChange = { incDue = it }, label = { Text(if (bn) "বকেয়া ৳" else "Outstanding ৳") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = incRef, onValueChange = { incRef = it }, label = { Text(if (bn) "রশিদ" else "Receipt Ref") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedButton(onClick = {
                        val budgetP = parseTakaToPaisa(incBudget) ?: 0L
                        val recP = parseTakaToPaisa(incRec) ?: 0L
                        val openP = parseTakaToPaisa(incOpen) ?: 0L
                        val dueP = parseTakaToPaisa(incDue) ?: 0L
                        if (incCat.isNotBlank() && (recP > 0L || openP > 0L || budgetP > 0L)) {
                            onDraftChange(
                                draft.copy(
                                    incomeEntries = draft.incomeEntries + ReportIncomeRow(
                                        category = incCat.trim(),
                                        budgetAllocationPaisa = budgetP,
                                        openingPaisa = openP,
                                        receivedPaisa = recP,
                                        outstandingPaisa = dueP,
                                        receiptRef = incRef.trim()
                                    )
                                )
                            )
                            incCat = ""; incBudget = "0"; incRec = ""; incRef = ""
                        }
                    }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (bn) "আয় সারি যোগ" else "Add Income Row")
                    }

                    HorizontalDivider()

                    // Expense Table
                    Text(if (bn) "ব্যয় টেবিল (${draft.expenseEntries.size})" else "Expenditure Table (${draft.expenseEntries.size})", style = MaterialTheme.typography.labelLarge, color = StatusExpense, fontWeight = FontWeight.Bold)
                    draft.expenseEntries.forEachIndexed { idx, row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${row.category} (${row.paymentDate}) • Ref: ${row.receiptRef.ifBlank { "-" }}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                Text(BilingualStrings.formatBdt(row.amountPaisa, language), style = MaterialTheme.typography.labelSmall, color = StatusExpense)
                            }
                            IconButton(onClick = {
                                onDraftChange(draft.copy(expenseEntries = draft.expenseEntries.filterIndexed { i, _ -> i != idx }))
                            }) {
                                Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    var expCat by remember { mutableStateOf("") }
                    var expAmt by remember { mutableStateOf("") }
                    var expDate by remember { mutableStateOf(draft.endDate) }
                    var expRef by remember { mutableStateOf("") }
                    var expDesc by remember { mutableStateOf("") }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = expCat, onValueChange = { expCat = it }, label = { Text(if (bn) "ব্যয়ের খাত" else "Expense Category") }, singleLine = true, modifier = Modifier.weight(1.2f))
                        OutlinedTextField(value = expAmt, onValueChange = { expAmt = it }, label = { Text(if (bn) "পরিমাণ ৳" else "Amount ৳") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = expDate, onValueChange = { expDate = it }, label = { Text(if (bn) "তারিখ" else "Date") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = expRef, onValueChange = { expRef = it }, label = { Text(if (bn) "রশিদ" else "Receipt Ref") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = expDesc, onValueChange = { expDesc = it }, label = { Text(if (bn) "বিবরণ" else "Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = {
                        val amtP = parseTakaToPaisa(expAmt) ?: 0L
                        if (expCat.isNotBlank() && amtP > 0L) {
                            onDraftChange(
                                draft.copy(
                                    expenseEntries = draft.expenseEntries + ReportExpenseRow(expCat.trim(), amtP, expDate.trim(), expDesc.trim(), expRef.trim())
                                )
                            )
                            expCat = ""; expAmt = ""; expDesc = ""; expRef = ""
                        }
                    }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (bn) "ব্যয় সারি যোগ" else "Add Expense Row")
                    }
                }
                9 -> {
                    Text(if (bn) "৯. শিক্ষার্থী কল্যাণ ও সাধারণ প্রশাসনিক ভ্রমণ" else "9. Student Welfare & General Admin Travel", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    NumberInputField(if (bn) "সহায়তা কর্মসূচির সংখ্যা" else "Welfare Programs Count", draft.welfareProgramsCount, { onDraftChange(draft.copy(welfareProgramsCount = it)) }, Modifier.fillMaxWidth())
                    var allocText by remember(draft.id) { mutableStateOf((draft.welfareAllocationPaisa / 100.0).toString()) }
                    OutlinedTextField(
                        value = allocText,
                        onValueChange = {
                            allocText = it
                            parseTakaToPaisa(it)?.let { p -> onDraftChange(draft.copy(welfareAllocationPaisa = p)) }
                        },
                        label = { Text(if (bn) "কল্যাণ ব্যয় / বরাদ্দ (BDT ৳)" else "Welfare Expenditure / Allocation (BDT ৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = draft.welfareNotes, onValueChange = { onDraftChange(draft.copy(welfareNotes = it)) }, label = { Text(if (bn) "কল্যাণ বিবরণ" else "Welfare Notes") }, minLines = 2, modifier = Modifier.fillMaxWidth())

                    HorizontalDivider()
                    Text(if (bn) "সাধারণ প্রশাসনিক সফর ও ভ্রমণ রেকর্ড" else "General Administrative Travel Records", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberInputField(if (bn) "মোট ভ্রমণ" else "Trips Count", draft.travelTripsCount, { onDraftChange(draft.copy(travelTripsCount = it)) }, Modifier.weight(1f))
                        NumberInputField(if (bn) "মোট ভ্রমণ দিন" else "Travel Days", draft.travelDaysCount, { onDraftChange(draft.copy(travelDaysCount = it)) }, Modifier.weight(1f))
                    }
                    var travelExpText by remember(draft.id) { mutableStateOf((draft.travelExpensePaisa / 100.0).toString()) }
                    OutlinedTextField(
                        value = travelExpText,
                        onValueChange = {
                            travelExpText = it
                            parseTakaToPaisa(it)?.let { p -> onDraftChange(draft.copy(travelExpensePaisa = p)) }
                        },
                        label = { Text(if (bn) "প্রশাসনিক ভ্রমণ ব্যয় (BDT ৳)" else "Admin Travel Expense (BDT ৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = draft.travelNotes, onValueChange = { onDraftChange(draft.copy(travelNotes = it)) }, label = { Text(if (bn) "ভ্রমণের উদ্দেশ্য ও সারসংক্ষেপ" else "Travel Purpose & Summary") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
                10 -> {
                    Text(if (bn) "১০. সাধারণ সমস্যা ও সম্ভাবনা" else "10. General Problems & Opportunities", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = draft.challengesFaced, onValueChange = { onDraftChange(draft.copy(challengesFaced = it)) }, label = { Text(if (bn) "সমস্যা / চ্যালেঞ্জ" else "Challenges Faced") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = draft.opportunitiesIdentified, onValueChange = { onDraftChange(draft.copy(opportunitiesIdentified = it)) }, label = { Text(if (bn) "সম্ভাবনা" else "Opportunities Identified") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = draft.proposedActions, onValueChange = { onDraftChange(draft.copy(proposedActions = it)) }, label = { Text(if (bn) "প্রস্তাবিত সমাধান" else "Proposed Actions") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
                11 -> {
                    Text(if (bn) "১১. প্রশাসনিক দায়িত্ব" else "11. Administrative Responsibilities", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberInputField(if (bn) "চলমান কাজ" else "Pending Tasks", draft.pendingTasksCount, { onDraftChange(draft.copy(pendingTasksCount = it)) }, Modifier.weight(1f))
                        NumberInputField(if (bn) "সম্পন্ন কাজ" else "Completed Tasks", draft.completedTasksCount, { onDraftChange(draft.copy(completedTasksCount = it)) }, Modifier.weight(1f))
                    }
                    OutlinedTextField(value = draft.assignedResponsibilitiesSummary, onValueChange = { onDraftChange(draft.copy(assignedResponsibilitiesSummary = it)) }, label = { Text(if (bn) "দায়িত্ব বণ্টন সারসংক্ষেপ" else "Responsibilities Summary") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                }
                12 -> {
                    Text(if (bn) "১২. বার্ষিক ও সামগ্রিক অগ্রগতি মূল্যায়ন (অ-ব্যক্তিগত)" else "12. Aggregate Performance & Custom Columns", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DoubleInputField(if (bn) "পূর্ববর্তী মান" else "Previous", draft.previousPeriodValue, { onDraftChange(draft.copy(previousPeriodValue = it)) }, Modifier.weight(1f))
                        DoubleInputField(if (bn) "বর্তমান মান" else "Current", draft.currentPeriodValue, { onDraftChange(draft.copy(currentPeriodValue = it)) }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DoubleInputField(if (bn) "লক্ষ্যমাত্রা" else "Target", draft.targetValue, { onDraftChange(draft.copy(targetValue = it)) }, Modifier.weight(1f))
                        DoubleInputField(if (bn) "অর্জন" else "Achievement", draft.achievementValue, { onDraftChange(draft.copy(achievementValue = it)) }, Modifier.weight(1f))
                    }
                    OutlinedTextField(value = draft.annualHighlights, onValueChange = { onDraftChange(draft.copy(annualHighlights = it)) }, label = { Text(if (bn) "সারসংক্ষেপ মন্তব্য" else "Performance Highlights") }, minLines = 2, modifier = Modifier.fillMaxWidth())

                    if (columnTemplates.isNotEmpty()) {
                        HorizontalDivider()
                        Text(if (bn) "কাস্টম কলাম টেমপ্লেট সারি" else "Custom Column Template Rows", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            columnTemplates.forEach { tpl ->
                                FilterChip(
                                    selected = draft.columnTemplateId == tpl.id,
                                    onClick = { onDraftChange(draft.copy(columnTemplateId = tpl.id)) },
                                    label = { Text(tpl.name) }
                                )
                            }
                        }
                        val activeTpl = columnTemplates.firstOrNull { it.id == draft.columnTemplateId } ?: columnTemplates.firstOrNull()
                        if (activeTpl != null) {
                            var rowSection by remember { mutableStateOf("") }
                            var rowPrev by remember { mutableStateOf("0") }
                            var rowCur by remember { mutableStateOf("0") }
                            var rowTgt by remember { mutableStateOf("0") }
                            var rowAch by remember { mutableStateOf("0") }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(value = rowSection, onValueChange = { rowSection = it }, label = { Text(if (bn) "খাত" else "Category") }, singleLine = true, modifier = Modifier.weight(1.3f))
                                OutlinedTextField(value = rowPrev, onValueChange = { rowPrev = it }, label = { Text("Prev") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.8f))
                                OutlinedTextField(value = rowCur, onValueChange = { rowCur = it }, label = { Text("Cur") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.8f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(value = rowTgt, onValueChange = { rowTgt = it }, label = { Text("Target") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = rowAch, onValueChange = { rowAch = it }, label = { Text("Achieved") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                            }
                            OutlinedButton(onClick = {
                                if (rowSection.isNotBlank()) {
                                    val newRow = mapOf(
                                        "sl" to "${draft.customColumnRows.size + 1}",
                                        "section" to rowSection.trim(),
                                        "previous" to rowPrev.trim(),
                                        "current" to rowCur.trim(),
                                        "target" to rowTgt.trim(),
                                        "achievement" to rowAch.trim(),
                                        "status" to "COMPLETED"
                                    )
                                    onDraftChange(draft.copy(customColumnRows = draft.customColumnRows + newRow))
                                    rowSection = ""
                                }
                            }) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (bn) "কাস্টম সারি যোগ" else "Add Column Engine Row")
                            }
                            draft.customColumnRows.forEachIndexed { rIdx, rowMap ->
                                val preview = activeTpl.columns.filter { it.visible && it.typeEnum() != ReportColumnType.CALCULATED_FIELD }
                                    .joinToString(" | ") { "${it.label(language)}: ${rowMap[it.key] ?: "-"}" }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(preview, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                                    IconButton(onClick = {
                                        onDraftChange(draft.copy(customColumnRows = draft.customColumnRows.filterIndexed { i, _ -> i != rIdx }))
                                    }) {
                                        Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberInputField(
    label: String,
    value: Long,
    onChange: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var txt by remember(value) { mutableStateOf(if (value == 0L) "" else value.toString()) }
    OutlinedTextField(
        value = txt,
        onValueChange = { raw ->
            txt = raw
            onChange(raw.trim().toLongOrNull()?.coerceAtLeast(0L) ?: 0L)
        },
        label = { Text(label) },
        placeholder = { Text("0") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = modifier
    )
}

@Composable
private fun DoubleInputField(
    label: String,
    value: Double,
    onChange: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var txt by remember(value) { mutableStateOf(if (value == 0.0) "" else value.toString()) }
    OutlinedTextField(
        value = txt,
        onValueChange = { raw ->
            txt = raw
            onChange(raw.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0)
        },
        label = { Text(label) },
        placeholder = { Text("0.0") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier
    )
}

@Composable
private fun ReviewRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = valueColor)
    }
}
