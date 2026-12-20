package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminReport
import com.example.data.model.AdminWorkspace
import com.example.data.model.AppLanguage
import com.example.data.model.ColumnTemplate
import com.example.data.model.ConsolidatedReportSummary
import com.example.data.model.ReportCalculations
import com.example.data.model.ReportColumnDefinition
import com.example.data.model.ReportColumnType
import com.example.data.model.ReportWorkflowStatus
import com.example.data.model.ReportingPeriodType
import com.example.data.model.UserRole
import com.example.ui.i18n.BilingualStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.StatusExpense
import com.example.ui.theme.StatusIncome
import com.example.ui.theme.StatusWarning
import java.util.Locale

@Composable
fun ColumnEngineScreen(
    language: AppLanguage,
    userRole: UserRole,
    templates: List<ColumnTemplate>,
    onSaveTemplate: (ColumnTemplate) -> Unit,
    onDeleteTemplate: (String) -> Unit
) {
    val strings = BilingualStrings.get(language)
    val bn = language == AppLanguage.BENGALI
    val isAdmin = userRole == UserRole.ADMIN

    var selectedId by remember(templates) { mutableStateOf(templates.firstOrNull()?.id ?: "") }
    val activeTemplate = templates.firstOrNull { it.id == selectedId }
        ?: templates.firstOrNull()
        ?: ColumnTemplate(name = "Custom Reporting Columns", columns = ReportCalculations.defaultAdminColumns())

    var draftName by remember(activeTemplate.id) { mutableStateOf(activeTemplate.name) }
    var draftColumns by remember(activeTemplate.id, activeTemplate.columns) {
        mutableStateOf(activeTemplate.columns.ifEmpty { ReportCalculations.defaultAdminColumns() })
    }
    var showAddColumnDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("column_engine_screen"),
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
                    Text(
                        text = if (bn) "রিপোর্টিং কলাম ইঞ্জিন (১২ ধরনের কলাম)" else "Reporting Column Engine (12 Column Types)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (!isAdmin) {
                        Surface(color = StatusWarning.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = if (bn) "শুধুমাত্র অ্যাডমিনিস্ট্রেটর কলাম গঠন পরিবর্তন ও টেমপ্লেট সংরক্ষণ করতে পারেন।" else "Only Administrator role can modify column schemas and save reusable templates.",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusWarning,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        templates.forEach { tpl ->
                            FilterChip(
                                selected = activeTemplate.id == tpl.id,
                                onClick = { selectedId = tpl.id },
                                label = { Text(tpl.name) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        enabled = isAdmin,
                        label = { Text(if (bn) "টেমপ্লেটের নাম" else "Template Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isAdmin) {
                            OutlinedButton(onClick = { showAddColumnDialog = true }) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (bn) "কলাম যোগ" else "Add Column")
                            }
                            Button(
                                onClick = {
                                    onSaveTemplate(
                                        activeTemplate.copy(
                                            name = draftName.trim().ifBlank { "Custom Table" },
                                            columns = draftColumns.mapIndexed { i, c -> c.copy(sortOrder = i.toLong()) }
                                        )
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen)
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.save)
                            }
                            if (activeTemplate.id.isNotBlank() && templates.size > 1) {
                                OutlinedButton(onClick = { onDeleteTemplate(activeTemplate.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Formula Live Calculator Preview
        item {
            var samplePrev by remember { mutableStateOf("100") }
            var sampleCur by remember { mutableStateOf("125") }
            var sampleTgt by remember { mutableStateOf("140") }
            var sampleAch by remember { mutableStateOf("125") }
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (bn) "ফর্মুলা প্রিভিউ ক্যালকুলেটর" else "Formula Live Preview",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = samplePrev, onValueChange = { samplePrev = it }, label = { Text("Prev") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = sampleCur, onValueChange = { sampleCur = it }, label = { Text("Cur") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = sampleTgt, onValueChange = { sampleTgt = it }, label = { Text("Target") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = sampleAch, onValueChange = { sampleAch = it }, label = { Text("Ach") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    val numMap = mapOf(
                        "PREVIOUS" to (samplePrev.toDoubleOrNull() ?: 0.0),
                        "CURRENT" to (sampleCur.toDoubleOrNull() ?: 0.0),
                        "TARGET" to (sampleTgt.toDoubleOrNull() ?: 0.0),
                        "ACHIEVEMENT" to (sampleAch.toDoubleOrNull() ?: 0.0)
                    )
                    draftColumns.filter { it.typeEnum() == ReportColumnType.CALCULATED_FIELD }.forEach { calc ->
                        val res = ReportCalculations.evaluateColumnFormula(calc.formula, numMap)
                        val display = res?.let { String.format(Locale.US, "%.2f", it) } ?: if (bn) "প্রযোজ্য নয়" else "N/A"
                        Text("${calc.label(language)} [${calc.formula}] => $display", style = MaterialTheme.typography.labelMedium, color = DeepForestGreen)
                    }
                }
            }
        }

        itemsIndexed(draftColumns, key = { idx, col -> "${col.key}_$idx" }) { idx, col ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${idx + 1}. ${col.label(language)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${col.typeEnum().label(language)} • Key: ${col.key}${if (col.required) " • Required" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (col.formula.isNotBlank()) {
                                Text("Formula: ${col.formula}", style = MaterialTheme.typography.labelSmall, color = DeepForestGreen)
                            }
                        }
                        if (isAdmin) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val list = draftColumns.toMutableList()
                                            val item = list.removeAt(idx)
                                            list.add(idx - 1, item)
                                            draftColumns = list
                                        }
                                    },
                                    enabled = idx > 0
                                ) { Icon(Icons.Filled.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(18.dp)) }
                                IconButton(
                                    onClick = {
                                        if (idx < draftColumns.lastIndex) {
                                            val list = draftColumns.toMutableList()
                                            val item = list.removeAt(idx)
                                            list.add(idx + 1, item)
                                            draftColumns = list
                                        }
                                    },
                                    enabled = idx < draftColumns.lastIndex
                                ) { Icon(Icons.Filled.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(18.dp)) }
                                IconButton(onClick = {
                                    draftColumns = draftColumns.mapIndexed { i, c ->
                                        if (i == idx) c.copy(visible = !c.visible) else c
                                    }
                                }) {
                                    Icon(
                                        if (col.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                        contentDescription = "Toggle visibility",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (!col.required) {
                                    IconButton(onClick = {
                                        draftColumns = draftColumns.filterIndexed { i, _ -> i != idx }
                                    }) {
                                        Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                    if (isAdmin) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (bn) "আবশ্যক কলাম" else "Required Field", style = MaterialTheme.typography.labelSmall)
                            Switch(
                                checked = col.required,
                                onCheckedChange = { req ->
                                    draftColumns = draftColumns.mapIndexed { i, c -> if (i == idx) c.copy(required = req) else c }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddColumnDialog && isAdmin) {
        var key by remember { mutableStateOf("custom_${draftColumns.size + 1}") }
        var labelBn by remember { mutableStateOf("") }
        var labelEn by remember { mutableStateOf("") }
        var colType by remember { mutableStateOf(ReportColumnType.TEXT) }
        var formula by remember { mutableStateOf("") }
        var required by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddColumnDialog = false },
            title = { Text(if (bn) "নতুন কলাম যুক্ত করুন" else "Add Custom Column") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = key, onValueChange = { key = it }, label = { Text("Key ID") }, singleLine = true)
                    OutlinedTextField(value = labelBn, onValueChange = { labelBn = it }, label = { Text(if (bn) "বাংলা শিরোনাম" else "Bengali Label") }, singleLine = true)
                    OutlinedTextField(value = labelEn, onValueChange = { labelEn = it }, label = { Text(if (bn) "ইংরেজি শিরোনাম" else "English Label") }, singleLine = true)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReportColumnType.entries.forEach { t ->
                            FilterChip(selected = colType == t, onClick = { colType = t }, label = { Text(t.label(language), style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    if (colType == ReportColumnType.CALCULATED_FIELD) {
                        OutlinedTextField(
                            value = formula,
                            onValueChange = { formula = it },
                            label = { Text("Formula (e.g. CURRENT - PREVIOUS)") },
                            singleLine = true
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(if (bn) "আবশ্যক?" else "Required?")
                        Switch(checked = required, onCheckedChange = { required = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (labelBn.isNotBlank() || labelEn.isNotBlank()) {
                        draftColumns = draftColumns + ReportColumnDefinition(
                            key = key.trim().ifBlank { "col_${draftColumns.size + 1}" },
                            labelBn = labelBn.trim().ifBlank { labelEn.trim() },
                            labelEn = labelEn.trim().ifBlank { labelBn.trim() },
                            columnType = colType.name,
                            required = required,
                            visible = true,
                            formula = formula.trim(),
                            sortOrder = draftColumns.size.toLong()
                        )
                        showAddColumnDialog = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAddColumnDialog = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
fun ConsolidationScreen(
    language: AppLanguage,
    reports: List<AdminReport>,
    workspaces: List<AdminWorkspace>,
    onExportConsolidatedPdf: (ConsolidatedReportSummary) -> Unit,
    onOpenReportInWizard: (AdminReport) -> Unit
) {
    val bn = language == AppLanguage.BENGALI
    var periodType by remember { mutableStateOf(ReportingPeriodType.MONTHLY) }
    var periodFilter by remember { mutableStateOf("") }

    val summary = remember(reports, workspaces, periodType, periodFilter) {
        ReportCalculations.consolidateReports(
            reports = reports,
            workspaces = workspaces,
            periodType = periodType,
            periodFilter = periodFilter
        )
    }

    val matchingReports = remember(reports, periodType, periodFilter) {
        reports.filter { r ->
            r.periodEnum() == periodType &&
                (periodFilter.isBlank() || r.periodLabel.contains(periodFilter.trim(), ignoreCase = true)) &&
                r.statusEnum() != ReportWorkflowStatus.ARCHIVED
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("consolidation_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = DeepForestGreen)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (bn) "বহু-স্তরীয় প্রতিবেদন সমন্বয় ও সারসংক্ষেপ" else "Cross-Workspace Report Consolidation",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (bn) "ব্যক্তিগত নথি বাদ দিয়ে অনুমোদিত ওয়ার্কস্পেসের সমন্বিত পরিসংখ্যান ও আর্থিক হিসাব।" else "Aggregates authorized workspace totals while strictly excluding private documents.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Button(
                        onClick = { onExportConsolidatedPdf(summary) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = DeepForestGreen),
                        modifier = Modifier.testTag("export_consolidated_pdf_btn")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (bn) "সমন্বিত PDF তৈরি করুন" else "Export Consolidated PDF")
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReportingPeriodType.entries.forEach { pt ->
                            FilterChip(selected = periodType == pt, onClick = { periodType = pt }, label = { Text(pt.label(language)) })
                        }
                    }
                    OutlinedTextField(
                        value = periodFilter,
                        onValueChange = { periodFilter = it },
                        label = { Text(if (bn) "সময়কাল ফিল্টার (যেমন 2026-12 বা ঐচ্ছিক)" else "Period Filter (e.g. 2026-12 or blank)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(if (bn) "মোট প্রতিবেদন" else "Total Reports", style = MaterialTheme.typography.labelSmall)
                        Text("${summary.totalReports}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("${if (bn) "অনুমোদিত" else "Approved"}: ${summary.approvedReports} | ${if (bn) "অপেক্ষমান" else "Pending"}: ${summary.pendingReports}", style = MaterialTheme.typography.labelSmall, color = StatusIncome)
                    }
                }
                Card(modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(if (bn) "কার্যক্রম ও সভা" else "Activities & Meetings", style = MaterialTheme.typography.labelSmall)
                        Text("${summary.totalActivitiesCompleted}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("${if (bn) "সভা" else "Meetings"}: ${summary.totalMeetings} (${summary.totalAggregateAttendance} att.)", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (bn) "সমন্বিত আর্থিক হিসাব (BDT)" else "Consolidated Financial Totals (BDT)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${if (bn) "মোট প্রারম্ভিক" else "Total Opening"}: ${BilingualStrings.formatBdt(summary.totalOpeningPaisa, language)}", style = MaterialTheme.typography.bodySmall)
                    Text("+ ${if (bn) "মোট আয়" else "Total Income"}: ${BilingualStrings.formatBdt(summary.totalIncomePaisa, language)}", style = MaterialTheme.typography.bodySmall, color = StatusIncome)
                    Text("- ${if (bn) "মোট ব্যয়" else "Total Expenditure"}: ${BilingualStrings.formatBdt(summary.totalExpensePaisa, language)}", style = MaterialTheme.typography.bodySmall, color = StatusExpense)
                    HorizontalDivider()
                    Text("${if (bn) "সমন্বিত সমাপনী জের" else "Consolidated Closing Balance"}: ${BilingualStrings.formatBdt(summary.totalClosingPaisa, language)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DeepForestGreen)
                }
            }
        }

        if (summary.missingWorkspaceNames.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = StatusWarning.copy(alpha = 0.14f)),
                    border = BorderStroke(1.dp, StatusWarning)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = StatusWarning)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(if (bn) "অপ্রেরিত প্রতিবেদন সতর্কতা" else "Missing Report Notification", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, color = StatusWarning)
                            Text(summary.missingWorkspaceNames.joinToString(", "), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        itemsIndexed(matchingReports, key = { _, r -> r.id }) { _, report ->
            Card(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(report.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${report.workspaceName} (${report.levelEnum().label(language)}) • ${report.periodLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${report.statusEnum().label(language)} • Closing: ${BilingualStrings.formatBdt(report.closingBalancePaisa(), language)}", style = MaterialTheme.typography.labelSmall, color = DeepForestGreen)
                    }
                    TextButton(onClick = { onOpenReportInWizard(report) }) {
                        Text(if (bn) "খুলুন" else "Open")
                    }
                }
            }
        }
    }
}
