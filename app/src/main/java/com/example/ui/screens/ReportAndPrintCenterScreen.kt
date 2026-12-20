package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesignServices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminReport
import com.example.data.model.AppLanguage
import com.example.data.model.ColumnTemplate
import com.example.data.model.ConsolidatedReportSummary
import com.example.data.model.Phase5Calculations
import com.example.data.model.ReportPrintLayoutStyle
import com.example.data.model.ReportSectionKey
import com.example.data.model.ReportWorkflowStatus
import com.example.data.model.UserRole
import com.example.export.RegisterExportManager
import com.example.print.PageOrientationOption
import com.example.print.PaperSizeOption
import com.example.print.PrintSpec
import com.example.print.PrintTemplateType
import com.example.print.RegisterPrintManager
import com.example.print.RegisterPrintPayload
import com.example.ui.i18n.BilingualStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.MutedGold
import com.example.ui.theme.StatusExpense
import com.example.ui.theme.StatusIncome
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.FinancialSummary
import com.example.ui.viewmodel.ReportDashboardMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets

@Composable
fun ReportCenterScreen(
    language: AppLanguage,
    userRole: UserRole,
    metrics: ReportDashboardMetrics,
    adminReports: List<AdminReport>,
    payload: RegisterPrintPayload,
    financialSummary: FinancialSummary,
    onNewAdminReportWizard: () -> Unit,
    onEditAdminReport: (AdminReport) -> Unit,
    onOpenColumnEngine: () -> Unit,
    onOpenConsolidation: () -> Unit,
    onReviewAdminReport: (AdminReport, ReportWorkflowStatus, String) -> Unit,
    onDeleteAdminReport: (String) -> Unit,
    onPreviewAdminReportPdf: (AdminReport) -> Unit,
    onOpenInPrintCenter: (PrintTemplateType, String) -> Unit,
    onLoadMoreReports: () -> Unit = {},
    onOpenRegisterBuilder: () -> Unit = {},
    onOpenReportDesigner: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onOpenComparison: () -> Unit = {},
    onOpenWorkspaces: () -> Unit = {},
    onAddReviewComment: (AdminReport, String) -> Unit = { _, _ -> },
    onResubmitReport: (AdminReport, String) -> Unit = { _, _ -> }
) {
    val strings = BilingualStrings.get(language)
    val bn = language == AppLanguage.BENGALI
    var dateRange by remember { mutableStateOf("2026-12") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var searchFilter by remember { mutableStateOf("") }
    var workspaceFilter by remember { mutableStateOf("ALL") }
    var periodDateFilter by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }
    var returnDialogReport by remember { mutableStateOf<AdminReport?>(null) }
    var commentDialogReport by remember { mutableStateOf<AdminReport?>(null) }

    val distinctWorkspaces = remember(adminReports) {
        adminReports.map { it.workspaceName.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    val filteredReports = remember(adminReports, statusFilter, searchFilter, workspaceFilter, periodDateFilter, showArchived) {
        val q = searchFilter.trim().lowercase()
        val pFilter = periodDateFilter.trim().lowercase()
        adminReports.filter { rpt ->
            val archivedMatch = showArchived || rpt.statusEnum() != ReportWorkflowStatus.ARCHIVED
            val stMatch = statusFilter == "ALL" || rpt.status == statusFilter
            val wsMatch = workspaceFilter == "ALL" || rpt.workspaceName.equals(workspaceFilter, ignoreCase = true)
            val dateMatch = pFilter.isEmpty() ||
                rpt.periodLabel.lowercase().contains(pFilter) ||
                rpt.startDate.lowercase().contains(pFilter)
            val queryMatch = q.isEmpty() ||
                rpt.title.lowercase().contains(q) ||
                rpt.refNumber.lowercase().contains(q) ||
                rpt.workspaceName.lowercase().contains(q) ||
                rpt.periodLabel.lowercase().contains(q)
            archivedMatch && stMatch && wsMatch && dateMatch && queryMatch
        }
    }

    val reportTemplates = listOf(
        PrintTemplateType.WEEKLY_REPORT to (if (bn) "সাপ্তাহিক প্রশাসনিক সারসংক্ষেপ" else "Weekly Operational Summary"),
        PrintTemplateType.MONTHLY_REPORT to (if (bn) "মাসিক নোটবুক ও প্রশাসনিক সারসংক্ষেপ" else "Monthly Notebook & Admin Summary"),
        PrintTemplateType.MEETING_REGISTER to (if (bn) "সভা রেজিস্টার প্রতিবেদন" else "Meeting Summary Report"),
        PrintTemplateType.ACTIVITY_REGISTER to (if (bn) "সাধারণ কার্যক্রম প্রতিবেদন" else "General Activity Summary"),
        PrintTemplateType.CASHBOOK to (if (bn) "আয়-ব্যয় ও ক্যাশবুক প্রতিবেদন" else "Income & Expenditure Statement"),
        PrintTemplateType.ANNUAL_REPORT to (if (bn) "বার্ষিক প্রশাসনিক প্রতিবেদন" else "Annual Administrative Summary"),
        PrintTemplateType.DOCUMENT_INDEX to (if (bn) "নথি আর্কাইভ সূচী" else "Document Archive Index")
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("report_center_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Phase 3 Report Dashboard KPIs & Charts
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = DeepForestGreen)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (bn) "প্রশাসনিক প্রতিবেদন ড্যাশবোর্ড" else "Administrative Report Dashboard",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (bn) "দাখিল, অপেক্ষমাণ, অনুমোদিত ও সংশোধন ফেরত পরিসংখ্যান" else "Submitted, Pending, Approved & Returned report counts",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                        if (userRole.canEdit()) {
                            Button(
                                onClick = onNewAdminReportWizard,
                                colors = ButtonDefaults.buttonColors(containerColor = MutedGold, contentColor = Color(0xFF1A1F1D)),
                                modifier = Modifier.testTag("launch_report_wizard_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (bn) "নতুন প্রতিবেদন" else "New Report")
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DashboardKpiBox(if (bn) "দাখিলকৃত" else "Submitted", metrics.submittedCount, Color(0xFF93C5FD), Modifier.weight(1f))
                        DashboardKpiBox(if (bn) "অপেক্ষমাণ" else "Pending", metrics.pendingReviewCount, Color(0xFFFDE68A), Modifier.weight(1f))
                        DashboardKpiBox(if (bn) "অনুমোদিত" else "Approved", metrics.approvedCount, Color(0xFFA7F3D0), Modifier.weight(1f))
                        DashboardKpiBox(if (bn) "ফেরত" else "Returned", metrics.returnedCount, Color(0xFFFECACA), Modifier.weight(1f))
                    }

                    // Stacked Status Distribution Chart
                    val totalBar = metrics.totalCount.coerceAtLeast(1)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                    ) {
                        drawRect(color = Color.White.copy(alpha = 0.2f), size = size)
                        var startX = 0f
                        val segments = listOf(
                            metrics.approvedCount to Color(0xFF34D399),
                            metrics.pendingReviewCount to Color(0xFFFBBF24),
                            metrics.returnedCount to Color(0xFFF87171),
                            metrics.draftCount to Color(0xFF9CA3AF)
                        )
                        segments.forEach { (count, segColor) ->
                            val w = (count.toFloat() / totalBar.toFloat()) * size.width
                            if (w > 0f) {
                                drawRect(color = segColor, topLeft = Offset(startX, 0f), size = Size(w, size.height))
                                startX += w
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = if (bn) "সাপ্তাহিক কার্যক্রম: ${metrics.weeklyActivitiesCount}" else "Weekly Activities: ${metrics.weeklyActivitiesCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Text(
                            text = if (bn) "বার্ষিক সম্পন্ন: ${metrics.annualCompletedActivities}" else "Annual Completed: ${metrics.annualCompletedActivities}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "+ ${if (bn) "মাসিক আয়" else "Monthly Inc"}: ${BilingualStrings.formatBdt(metrics.monthlyIncomePaisa, language)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFB7E4C7)
                        )
                        Text(
                            text = "- ${if (bn) "মাসিক ব্যয়" else "Monthly Exp"}: ${BilingualStrings.formatBdt(metrics.monthlyExpensePaisa, language)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFDAD6)
                        )
                    }
                }
            }
        }

        // Hub Navigation Shortcuts: Column Engine, Consolidation, Register Builder & Report Designer
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenRegisterBuilder,
                        modifier = Modifier.weight(1f).testTag("open_register_builder_btn")
                    ) {
                        Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (bn) "রেজিস্টার বিল্ডার" else "Register Builder", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenReportDesigner,
                        modifier = Modifier.weight(1f).testTag("open_report_designer_btn")
                    ) {
                        Icon(Icons.Filled.DesignServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (bn) "রিপোর্ট ডিজাইনার" else "Report Designer", maxLines = 1)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenColumnEngine,
                        modifier = Modifier.weight(1f).testTag("open_column_engine_btn")
                    ) {
                        Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (bn) "কলাম ইঞ্জিন" else "Column Engine", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenConsolidation,
                        modifier = Modifier.weight(1f).testTag("open_consolidation_btn")
                    ) {
                        Icon(Icons.Filled.Hub, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (bn) "সমন্বয়" else "Consolidation", maxLines = 1)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenCalendar,
                        modifier = Modifier.weight(1f).testTag("open_calendar_btn")
                    ) {
                        Icon(Icons.Filled.EventNote, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.reportCalendar, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenComparison,
                        modifier = Modifier.weight(1f).testTag("open_comparison_btn")
                    ) {
                        Icon(Icons.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.reportComparison, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenWorkspaces,
                        modifier = Modifier.weight(1f).testTag("open_workspaces_btn")
                    ) {
                        Icon(Icons.Filled.Business, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.workspaceManager, maxLines = 1)
                    }
                }
            }
        }

        // Saved Multi-Level Reports Search, Workspace, Date & Status Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (bn) "সংরক্ষিত প্রশাসনিক প্রতিবেদন (${filteredReports.size})" else "Saved Multi-Level Reports (${filteredReports.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchFilter,
                        onValueChange = { searchFilter = it },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        label = { Text(if (bn) "শিরোনাম / রেফ নং" else "Search reports") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f).testTag("report_center_search")
                    )
                    OutlinedTextField(
                        value = periodDateFilter,
                        onValueChange = { periodDateFilter = it },
                        label = { Text(if (bn) "সময়/তারিখ" else "Period (2026-12)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("report_center_date_filter")
                    )
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = showArchived,
                        onClick = { showArchived = !showArchived },
                        label = { Text(if (bn) "আর্কাইভ দেখুন" else "Show Archived") }
                    )
                    FilterChip(
                        selected = workspaceFilter == "ALL",
                        onClick = { workspaceFilter = "ALL" },
                        label = { Text(if (bn) "সব ওয়ার্কস্পেস" else "All Workspaces") }
                    )
                    distinctWorkspaces.forEach { ws ->
                        FilterChip(
                            selected = workspaceFilter == ws,
                            onClick = { workspaceFilter = ws },
                            label = { Text(ws, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = statusFilter == "ALL", onClick = { statusFilter = "ALL" }, label = { Text(strings.allFilter) })
                    ReportWorkflowStatus.entries.forEach { st ->
                        FilterChip(
                            selected = statusFilter == st.name,
                            onClick = { statusFilter = st.name },
                            label = { Text(st.label(language), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        if (filteredReports.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (bn) "এই ফিল্টারে কোনো বহু-স্তরীয় প্রতিবেদন নেই।" else "No multi-level reports match this filter.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        if (userRole.canEdit()) {
                            TextButton(onClick = onNewAdminReportWizard) {
                                Text(if (bn) "উইজার্ড খুলুন" else "Create via Wizard")
                            }
                        }
                    }
                }
            }
        } else {
            items(filteredReports, key = { it.id }) { report ->
                val st = report.statusEnum()
                val stColor = when (st) {
                    ReportWorkflowStatus.APPROVED -> StatusIncome
                    ReportWorkflowStatus.RETURNED_FOR_CORRECTION -> StatusExpense
                    ReportWorkflowStatus.SUBMITTED, ReportWorkflowStatus.UNDER_REVIEW -> StatusWarning
                    else -> MaterialTheme.colorScheme.secondary
                }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(report.refNumber, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = DeepForestGreen)
                            Surface(shape = RoundedCornerShape(8.dp), color = stColor.copy(alpha = 0.15f)) {
                                Text(
                                    text = if (report.isRevision) "${st.label(language)} • Rev" else st.label(language),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = stColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(report.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${report.workspaceName} (${report.levelEnum().label(language)}) • ${report.periodEnum().label(language)}: ${report.periodLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "${if (bn) "সমাপনী জের" else "Closing Balance"}: ${BilingualStrings.formatBdt(report.closingBalancePaisa(), language)} • ${if (bn) "কার্যক্রম" else "Activities"}: ${report.activitiesCompleted}/${report.activitiesTarget}",
                            style = MaterialTheme.typography.labelSmall,
                            color = DeepForestGreen
                        )
                        if (report.reviewerComments.isNotBlank()) {
                            Text("${if (bn) "পর্যালোচনা মন্তব্য" else "Reviewer Note"}: ${report.reviewerComments}", style = MaterialTheme.typography.labelSmall, color = StatusWarning)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { onPreviewAdminReportPdf(report) }) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = strings.exportPdf, tint = DeepForestGreen)
                            }
                            if (userRole.canEdit()) {
                                IconButton(onClick = { onEditAdminReport(report) }) {
                                    Icon(Icons.Filled.Edit, contentDescription = strings.edit)
                                }
                                IconButton(onClick = { commentDialogReport = report }) {
                                    Icon(Icons.Filled.Comment, contentDescription = if (bn) "মন্তব্য" else "Comment")
                                }
                                if (Phase5Calculations.isValidWorkflowTransition(st, ReportWorkflowStatus.SUBMITTED, userRole) &&
                                    st == ReportWorkflowStatus.RETURNED_FOR_CORRECTION
                                ) {
                                    TextButton(onClick = { onResubmitReport(report, "Corrected and resubmitted") }) {
                                        Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (bn) "পুনঃদাখিল" else "Resubmit")
                                    }
                                }
                                if (Phase5Calculations.isValidWorkflowTransition(st, ReportWorkflowStatus.UNDER_REVIEW, userRole) &&
                                    st == ReportWorkflowStatus.SUBMITTED
                                ) {
                                    TextButton(onClick = { onReviewAdminReport(report, ReportWorkflowStatus.UNDER_REVIEW, "Under review") }) {
                                        Text(if (bn) "পর্যালোচনা" else "Review")
                                    }
                                }
                                if (Phase5Calculations.isValidWorkflowTransition(st, ReportWorkflowStatus.APPROVED, userRole)) {
                                    TextButton(onClick = { onReviewAdminReport(report, ReportWorkflowStatus.APPROVED, "Approved from Report Center") }) {
                                        Text(if (bn) "অনুমোদন" else "Approve")
                                    }
                                }
                                if (Phase5Calculations.isValidWorkflowTransition(st, ReportWorkflowStatus.RETURNED_FOR_CORRECTION, userRole)) {
                                    TextButton(onClick = { returnDialogReport = report }) {
                                        Text(if (bn) "সংশোধন ফেরত" else "Return")
                                    }
                                }
                                if (Phase5Calculations.isValidWorkflowTransition(st, ReportWorkflowStatus.ARCHIVED, userRole)) {
                                    TextButton(onClick = { onReviewAdminReport(report, ReportWorkflowStatus.ARCHIVED, "Archived by Admin") }) {
                                        Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (bn) "আর্কাইভ" else "Archive")
                                    }
                                }
                                IconButton(onClick = { onDeleteAdminReport(report.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onLoadMoreReports,
                    modifier = Modifier.fillMaxWidth().testTag("load_more_reports_button")
                ) {
                    Icon(Icons.Filled.ExpandMore, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (bn) "আরো পুরোনো প্রতিবেদন লোড করুন" else "Load More Reports")
                }
            }
        }

        // Standard Quick Register Reports
        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (bn) "তাৎক্ষণিক রেজিস্টার প্রতিবেদন" else "Quick Register Summary Reports",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = dateRange,
                        onValueChange = { dateRange = it },
                        label = { Text(if (bn) "সময়কাল (YYYY-MM বা YYYY)" else "Period (YYYY-MM or YYYY)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "${strings.totalNotes}: ${payload.notes.size} • ${strings.totalMeetings}: ${payload.meetings.size} • ${strings.currentBalance}: ${BilingualStrings.formatBdt(financialSummary.currentBalancePaisa, language)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        reportTemplates.forEach { (tpl, desc) ->
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Assessment, contentDescription = null, tint = DeepForestGreen, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tpl.label(language), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = { onOpenInPrintCenter(tpl, dateRange) }) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("A4")
                        }
                    }
                }
            }
        }
    }

    val returnTarget = returnDialogReport
    if (returnTarget != null) {
        var reasonText by remember(returnTarget.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { returnDialogReport = null },
            title = { Text(if (bn) "সংশোধনের জন্য ফেরত" else "Return Report for Correction") },
            text = {
                OutlinedTextField(
                    value = reasonText,
                    onValueChange = { reasonText = it },
                    label = { Text(if (bn) "সংশোধনের কারণ লিখুন *" else "Required Correction Reason *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = reasonText.trim().isNotEmpty(),
                    onClick = {
                        onReviewAdminReport(returnTarget, ReportWorkflowStatus.RETURNED_FOR_CORRECTION, reasonText.trim())
                        returnDialogReport = null
                    }
                ) {
                    Text(if (bn) "ফেরত পাঠান" else "Return")
                }
            },
            dismissButton = {
                TextButton(onClick = { returnDialogReport = null }) { Text(strings.cancel) }
            }
        )
    }

    val commentTarget = commentDialogReport
    if (commentTarget != null) {
        var commentText by remember(commentTarget.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { commentDialogReport = null },
            title = { Text(if (bn) "পর্যালোচনা মন্তব্য যোগ করুন" else "Add Workflow Review Comment") },
            text = {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it },
                    label = { Text(if (bn) "মন্তব্য লিখুন *" else "Comment *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = commentText.trim().isNotEmpty(),
                    onClick = {
                        onAddReviewComment(commentTarget, commentText.trim())
                        commentDialogReport = null
                    }
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { commentDialogReport = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun DashboardKpiBox(label: String, count: Int, tint: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.12f)
    ) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$count", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tint)
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
        }
    }
}

@Composable
fun PrintCenterScreen(
    language: AppLanguage,
    workspaceName: String,
    initialTemplate: PrintTemplateType,
    initialDateRange: String,
    openingBalancePaisa: Long,
    payload: RegisterPrintPayload,
    initialPaperSize: PaperSizeOption = PaperSizeOption.A4,
    initialOrientation: PageOrientationOption = PageOrientationOption.PORTRAIT,
    initialIncludeSignatures: Boolean = true,
    initialCustomTitle: String? = null,
    initialCustomFooterText: String? = null,
    selectedAdminReport: AdminReport? = null,
    selectedConsolidation: ConsolidatedReportSummary? = null,
    adminReportsForConsolidation: List<AdminReport> = emptyList(),
    activeColumnTemplate: ColumnTemplate? = null,
    initialAdminLayoutStyle: ReportPrintLayoutStyle = ReportPrintLayoutStyle.ORIGINAL_FORM,
    onClearAdminPrintSelection: () -> Unit = {},
    onBannerMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = BilingualStrings.get(language)
    val bn = language == AppLanguage.BENGALI

    var selectedTemplate by remember(initialTemplate) { mutableStateOf(initialTemplate) }
    var layoutStyle by remember(initialAdminLayoutStyle) { mutableStateOf(initialAdminLayoutStyle) }
    var paperSize by remember(initialPaperSize) { mutableStateOf(initialPaperSize) }
    var orientation by remember(initialOrientation) { mutableStateOf(initialOrientation) }
    var customWidthPt by remember { mutableIntStateOf(595) }
    var customHeightPt by remember { mutableIntStateOf(842) }
    var includeSignatures by remember(initialIncludeSignatures) { mutableStateOf(initialIncludeSignatures) }
    var blankTemplateMode by remember { mutableStateOf(false) }
    var printOnlyMonochrome by remember { mutableStateOf(false) }
    var selectedSectionKeys by remember { mutableStateOf(ReportSectionKey.defaultAllNames().toSet()) }
    var dateRange by remember(initialDateRange) { mutableStateOf(initialDateRange) }
    var selectedPages by remember { mutableStateOf<Set<Int>>(emptySet()) }

    var previewBitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isRendering by remember { mutableStateOf(false) }

    fun currentSpec(pageIndices: Set<Int> = selectedPages): PrintSpec = PrintSpec(
        template = selectedTemplate,
        paperSize = paperSize,
        orientation = orientation,
        language = language,
        workspaceName = workspaceName,
        dateRangeLabel = dateRange,
        includeSignatures = includeSignatures,
        selectedPageIndices = pageIndices,
        openingBalancePaisa = openingBalancePaisa,
        customTitle = initialCustomTitle,
        customFooterText = initialCustomFooterText,
        customWidthPt = customWidthPt,
        customHeightPt = customHeightPt,
        blankTemplateMode = blankTemplateMode,
        printOnlyMonochrome = printOnlyMonochrome,
        selectedSections = selectedSectionKeys
    )

    fun generateCurrentPdfFile(pageIndices: Set<Int> = selectedPages): File {
        return when {
            selectedAdminReport != null -> RegisterPrintManager.buildAdminReportPdf(
                context = context,
                report = selectedAdminReport,
                layoutStyle = layoutStyle,
                paperSize = paperSize,
                orientation = orientation,
                language = language,
                includeSignatures = includeSignatures,
                selectedPageIndices = pageIndices,
                columnTemplate = activeColumnTemplate
            )
            selectedConsolidation != null -> RegisterPrintManager.buildConsolidationPdf(
                context = context,
                summary = selectedConsolidation,
                reports = adminReportsForConsolidation,
                layoutStyle = layoutStyle,
                paperSize = paperSize,
                orientation = orientation,
                language = language
            )
            else -> RegisterPrintManager.buildPdfFile(context, currentSpec(pageIndices), payload)
        }
    }

    fun exportHeadersAndRows(): Pair<List<String>, List<List<String>>> {
        if (selectedAdminReport != null) {
            return RegisterExportManager.buildAdminReportTable(selectedAdminReport, language)
        }
        return RegisterExportManager.extractStandardTable(currentSpec(emptySet()), payload)
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    val file = generateCurrentPdfFile(selectedPages)
                    RegisterPrintManager.copyPdfToUri(context, file, uri)
                }
                onBannerMessage(
                    res.fold(
                        onSuccess = { if (bn) "PDF সংরক্ষিত হয়েছে" else "PDF exported successfully" },
                        onFailure = { it.localizedMessage ?: "PDF export failed" }
                    )
                )
            }
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    val (headers, rows) = exportHeadersAndRows()
                    val csv = RegisterExportManager.exportCsvString(headers, rows, includeUtf8Bom = true)
                    RegisterExportManager.writeBytesToUri(context, uri, csv.toByteArray(StandardCharsets.UTF_8))
                }
                onBannerMessage(
                    res.fold(
                        onSuccess = { if (bn) "CSV সংরক্ষিত হয়েছে" else "CSV exported with UTF-8 BOM" },
                        onFailure = { it.localizedMessage ?: "CSV export failed" }
                    )
                )
            }
        }
    }

    val saveXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    val (headers, rows) = exportHeadersAndRows()
                    val sheetName = selectedAdminReport?.refNumber ?: selectedTemplate.code
                    val xlsx = RegisterExportManager.buildXlsxBytes(sheetName, headers, rows)
                    RegisterExportManager.writeBytesToUri(context, uri, xlsx)
                }
                onBannerMessage(
                    res.fold(
                        onSuccess = { if (bn) "Excel (.xlsx) সংরক্ষিত হয়েছে" else "Excel (.xlsx) exported" },
                        onFailure = { it.localizedMessage ?: "Excel export failed" }
                    )
                )
            }
        }
    }

    LaunchedEffect(
        selectedTemplate, layoutStyle, paperSize, orientation, customWidthPt, customHeightPt,
        includeSignatures, blankTemplateMode, printOnlyMonochrome, selectedSectionKeys,
        dateRange, language, payload, initialCustomTitle, initialCustomFooterText,
        selectedAdminReport, selectedConsolidation
    ) {
        isRendering = true
        val bitmaps = withContext(Dispatchers.IO) {
            runCatching {
                val pdfFile = generateCurrentPdfFile(emptySet())
                RegisterPrintManager.renderPreviewPages(pdfFile)
            }.getOrDefault(emptyList())
        }
        previewBitmaps = bitmaps
        selectedPages = emptySet()
        isRendering = false
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("print_center_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (selectedAdminReport != null || selectedConsolidation != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = DeepForestGreen.copy(alpha = 0.1f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedAdminReport?.title
                                            ?: if (bn) "সমন্বিত প্রতিবেদন (${selectedConsolidation?.periodLabel})" else "Consolidated Report (${selectedConsolidation?.periodLabel})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = DeepForestGreen
                                    )
                                    Text(
                                        text = if (bn) "৩টি ফর্ম লেআউট সমর্থিত" else "3 Printable Form Layouts Supported",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                TextButton(onClick = onClearAdminPrintSelection) {
                                    Text(if (bn) "স্ট্যান্ডার্ড টেমপ্লেট" else "Standard Mode")
                                }
                            }
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReportPrintLayoutStyle.entries.forEach { st ->
                                FilterChip(
                                    selected = layoutStyle == st,
                                    onClick = { layoutStyle = st },
                                    label = { Text(st.label(language), style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    } else {
                        Text(
                            text = if (bn) "রেজিস্টার টেমপ্লেট নির্বাচন (${PrintTemplateType.entries.size}টি ফ্রি)" else "Free Register Templates (${PrintTemplateType.entries.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PrintTemplateType.entries.forEach { tpl ->
                                FilterChip(
                                    selected = selectedTemplate == tpl,
                                    onClick = { selectedTemplate = tpl },
                                    label = { Text(tpl.label(language)) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaperSizeOption.entries.forEach { size ->
                            FilterChip(
                                selected = paperSize == size,
                                onClick = { paperSize = size },
                                label = { Text(size.label) }
                            )
                        }
                        PageOrientationOption.entries.forEach { orient ->
                            FilterChip(
                                selected = orientation == orient,
                                onClick = { orientation = orient },
                                label = { Text(orient.label(language)) }
                            )
                        }
                    }

                    if (paperSize == PaperSizeOption.CUSTOM) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = customWidthPt.toString(),
                                onValueChange = { raw ->
                                    raw.toIntOrNull()?.let { customWidthPt = it.coerceIn(250, 2000) }
                                },
                                label = { Text(if (bn) "প্রস্থ (pt)" else "Width (pt)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = customHeightPt.toString(),
                                onValueChange = { raw ->
                                    raw.toIntOrNull()?.let { customHeightPt = it.coerceIn(250, 3000) }
                                },
                                label = { Text(if (bn) "উচ্চতা (pt)" else "Height (pt)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Advanced Print Engine Switches: Blank Form, Print-Only B&W, Signatures
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (bn) "ফাঁকা খাতা / ফর্ম মোড (Blank Template)" else "Blank Printable Form Mode")
                        Switch(
                            checked = blankTemplateMode,
                            onCheckedChange = { blankTemplateMode = it },
                            modifier = Modifier.testTag("print_blank_mode_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (bn) "সাদা-কালো প্রিন্ট মোড (Print-Only B&W)" else "Print-Only Monochrome (B&W)")
                        Switch(
                            checked = printOnlyMonochrome,
                            onCheckedChange = { printOnlyMonochrome = it },
                            modifier = Modifier.testTag("print_monochrome_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (bn) "স্বাক্ষরের ঘর যুক্ত করুন" else "Include Signature Fields")
                        Switch(checked = includeSignatures, onCheckedChange = { includeSignatures = it })
                    }

                    // Section Selection Chips
                    Text(
                        text = if (bn) "প্রিন্টের বিভাগ নির্বাচন" else "Included Sections",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReportSectionKey.entries.forEach { sec ->
                            val isSel = sec.name in selectedSectionKeys
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    selectedSectionKeys = if (isSel && selectedSectionKeys.size > 1) {
                                        selectedSectionKeys - sec.name
                                    } else {
                                        selectedSectionKeys + sec.name
                                    }
                                },
                                label = { Text(sec.label(language), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    if (previewBitmaps.isNotEmpty()) {
                        Text(
                            text = if (bn) "পৃষ্ঠা নির্বাচন (${previewBitmaps.size}টি পৃষ্ঠা)" else "Select Pages (${previewBitmaps.size} pages)",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedPages.isEmpty(),
                                onClick = { selectedPages = emptySet() },
                                label = { Text(if (bn) "সব পৃষ্ঠা" else "Entire Register") }
                            )
                            previewBitmaps.indices.forEach { idx ->
                                val isSel = idx in selectedPages
                                FilterChip(
                                    selected = isSel,
                                    onClick = {
                                        selectedPages = if (isSel) selectedPages - idx else selectedPages + idx
                                    },
                                    label = { Text("${idx + 1}") }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val filePrefix = selectedAdminReport?.refNumber ?: selectedTemplate.code
                                savePdfLauncher.launch("${filePrefix}_$dateRange.pdf")
                            },
                            modifier = Modifier.weight(1f).testTag("download_pdf_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.exportPdf)
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    val fileToPrint = withContext(Dispatchers.IO) {
                                        generateCurrentPdfFile(selectedPages)
                                    }
                                    RegisterPrintManager.printPdfFile(
                                        context = context,
                                        pdfFile = fileToPrint,
                                        jobName = "${selectedAdminReport?.refNumber ?: selectedTemplate.code}_$dateRange",
                                        spec = currentSpec(selectedPages)
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                            modifier = Modifier.weight(1f).testTag("print_register_button")
                        ) {
                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (selectedPages.isEmpty()) strings.printNow
                                else if (bn) "নির্বাচিত পৃষ্ঠা প্রিন্ট" else "Print Selected"
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val filePrefix = selectedAdminReport?.refNumber ?: selectedTemplate.code
                                saveCsvLauncher.launch("${filePrefix}_$dateRange.csv")
                            },
                            modifier = Modifier.weight(1f).testTag("export_csv_button")
                        ) {
                            Icon(Icons.Filled.TableView, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (bn) "CSV (বাংলা BOM)" else "Export CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                val filePrefix = selectedAdminReport?.refNumber ?: selectedTemplate.code
                                saveXlsxLauncher.launch("${filePrefix}_$dateRange.xlsx")
                            },
                            modifier = Modifier.weight(1f).testTag("export_xlsx_button")
                        ) {
                            Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (bn) "Excel (.xlsx)" else "Export Excel (.xlsx)")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = strings.printPreview,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (isRendering) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        } else {
            previewBitmaps.forEachIndexed { idx, bmp ->
                val isIncluded = selectedPages.isEmpty() || idx in selectedPages
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(
                            if (isIncluded) 2.dp else 1.dp,
                            if (isIncluded) DeepForestGreen else MaterialTheme.colorScheme.outline
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${if (bn) "পৃষ্ঠা" else "Page"} ${idx + 1} / ${previewBitmaps.size} (${paperSize.label} ${orientation.label(language)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DeepForestGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isIncluded) DeepForestGreen else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = if (isIncluded) (if (bn) "নির্বাচিত" else "Included") else (if (bn) "বাদ" else "Skipped"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isIncluded) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Print preview page ${idx + 1}",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White),
                                contentScale = ContentScale.FillWidth
                            )
                        }
                    }
                }
            }
        }
    }
}

