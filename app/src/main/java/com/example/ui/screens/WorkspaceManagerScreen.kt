package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminReport
import com.example.data.model.AdminReportLevel
import com.example.data.model.AdminWorkspace
import com.example.data.model.AppLanguage
import com.example.data.model.ArchiveDocument
import com.example.data.model.CustomRegisterTemplate
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.StatusIncome
import com.example.ui.theme.StatusWarning

@Composable
fun WorkspaceManagerScreen(
    workspaces: List<AdminWorkspace>,
    activeWorkspaceId: String,
    currentUserEmail: String,
    reports: List<AdminReport>,
    documents: List<ArchiveDocument>,
    templates: List<CustomRegisterTemplate>,
    language: AppLanguage,
    strings: AppStrings,
    canAdmin: Boolean,
    onSelectWorkspace: (String) -> Unit,
    onSaveWorkspace: (AdminWorkspace) -> Unit,
    onArchiveWorkspace: (AdminWorkspace, Boolean) -> Unit
) {
    val bn = language == AppLanguage.BENGALI
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var editingWorkspace by remember { mutableStateOf<AdminWorkspace?>(null) }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var inspectorTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Reports, 1 = Docs, 2 = Templates

    val filteredWorkspaces = remember(workspaces, showArchived) {
        workspaces.filter { it.archived == showArchived }
    }
    val selectedWorkspace = remember(workspaces, activeWorkspaceId) {
        workspaces.firstOrNull { it.id == activeWorkspaceId } ?: workspaces.firstOrNull { !it.archived }
    }

    // Strict Workspace-Level Isolation: strictly filter every child entity by selectedWorkspace.id
    val scopedReports = remember(reports, selectedWorkspace?.id) {
        val wsId = selectedWorkspace?.id ?: return@remember emptyList()
        reports.filter { it.workspaceId == wsId }
    }
    val scopedDocs = remember(documents, selectedWorkspace?.id) {
        val wsId = selectedWorkspace?.id ?: return@remember emptyList()
        documents.filter { it.workspaceId == wsId }
    }
    val scopedTemplates = remember(templates, selectedWorkspace?.id) {
        val wsId = selectedWorkspace?.id ?: return@remember emptyList()
        templates.filter { it.workspaceId == wsId }
    }

    Scaffold(
        floatingActionButton = {
            if (canAdmin) {
                FloatingActionButton(
                    onClick = {
                        editingWorkspace = null
                        showEditor = true
                    },
                    modifier = Modifier.testTag("add_workspace_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = strings.newEntry)
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1040.dp)
                    .align(Alignment.TopCenter)
                    .testTag("workspace_manager_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (bn) "মাল্টি-ওয়ার্কস্পেস ও পৃথকীকরণ (Isolation)" else "Multi-Workspace Isolation Center",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = if (bn) {
                                    "প্রতিটি ওয়ার্কস্পেসের প্রতিবেদন, নথি, টেমপ্লেট ও অনুমোদিত ইমেইল তালিকা সম্পূর্ণ আলাদা থাকে।"
                                } else {
                                    "Reports, documents, templates, deadlines, and authorized access remain strictly isolated per workspace."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !showArchived,
                                    onClick = { showArchived = false },
                                    label = { Text(if (bn) "সক্রিয় (${workspaces.count { !it.archived }})" else "Active (${workspaces.count { !it.archived }})") }
                                )
                                FilterChip(
                                    selected = showArchived,
                                    onClick = { showArchived = true },
                                    label = { Text("${strings.archivedFilter} (${workspaces.count { it.archived }})") }
                                )
                            }
                        }
                    }
                }

                if (filteredWorkspaces.isEmpty()) {
                    item {
                        EmptyRegisterState(
                            title = if (bn) "কোনো ওয়ার্কস্পেস পাওয়া যায়নি" else "No workspaces found",
                            hint = if (bn) "নতুন ওয়ার্কস্পেস তৈরি করতে '+' বাটনে চাপ দিন।" else "Tap '+' to create an administrative workspace."
                        )
                    }
                } else {
                    items(filteredWorkspaces, key = { it.id }) { ws ->
                        val isSelected = selectedWorkspace?.id == ws.id
                        val isAuthorized = ws.isEmailAuthorized(currentUserEmail)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectWorkspace(ws.id) }
                                .testTag("workspace_card_${ws.code}"),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                                else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(
                                            imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.Business,
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(ws.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${ws.code} • ${ws.levelEnum().label(language)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Row {
                                        if (canAdmin) {
                                            IconButton(
                                                onClick = {
                                                    editingWorkspace = ws
                                                    showEditor = true
                                                }
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = strings.edit)
                                            }
                                            IconButton(onClick = { onArchiveWorkspace(ws, !ws.archived) }) {
                                                Icon(
                                                    imageVector = if (ws.archived) Icons.Default.Unarchive else Icons.Default.Archive,
                                                    contentDescription = if (ws.archived) "Restore" else "Archive"
                                                )
                                            }
                                        }
                                    }
                                }
                                if (ws.description.isNotBlank()) {
                                    Text(ws.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                        Text(
                                            if (bn) "মাসিক দিন: ${ws.deadlineDayOfMonth}" else "Monthly Due: Day ${ws.deadlineDayOfMonth}",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                        Text(
                                            if (bn) "সাপ্তাহিক: ${ws.weeklyDeadlineDay}" else "Weekly: ${ws.weeklyDeadlineDay}",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isAuthorized) StatusIncome.copy(alpha = 0.14f) else StatusWarning.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            if (ws.authorizedEmails.isEmpty()) {
                                                if (bn) "অ্যাকাউন্ট স্বত্বাধিকার" else "Account Owner Scope"
                                            } else {
                                                if (bn) "অনুমোদিত ইমেইল: ${ws.authorizedEmails.size}" else "Authorized Emails: ${ws.authorizedEmails.size}"
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isAuthorized) StatusIncome else StatusWarning
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Isolated Workspace Data Inspector
                if (selectedWorkspace != null) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = if (bn) {
                                        "পৃথকীকৃত ওয়ার্কস্পেস তথ্য: ${selectedWorkspace.name}"
                                    } else {
                                        "Isolated Workspace Scope: ${selectedWorkspace.name}"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = inspectorTab == 0,
                                        onClick = { inspectorTab = 0 },
                                        label = { Text("${strings.reports} (${scopedReports.size})") },
                                        modifier = Modifier.testTag("ws_scope_reports_tab")
                                    )
                                    FilterChip(
                                        selected = inspectorTab == 1,
                                        onClick = { inspectorTab = 1 },
                                        label = { Text("${strings.archive} (${scopedDocs.size})") },
                                        modifier = Modifier.testTag("ws_scope_docs_tab")
                                    )
                                    FilterChip(
                                        selected = inspectorTab == 2,
                                        onClick = { inspectorTab = 2 },
                                        label = { Text("${strings.templateLibrary} (${scopedTemplates.size})") },
                                        modifier = Modifier.testTag("ws_scope_templates_tab")
                                    )
                                }

                                when (inspectorTab) {
                                    0 -> {
                                        if (scopedReports.isEmpty()) {
                                            Text(
                                                if (bn) "এই ওয়ার্কস্পেসে এখনো কোনো প্রতিবেদন নেই।" else "No reports scoped to this workspace yet.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            scopedReports.take(8).forEach { rpt ->
                                                Text(
                                                    "• ${rpt.refNumber} — ${rpt.title} (${rpt.statusEnum().label(language)})",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                    }
                                    1 -> {
                                        if (scopedDocs.isEmpty()) {
                                            Text(
                                                if (bn) "এই ওয়ার্কস্পেসে এখনো কোনো নথি সংযুক্ত নেই।" else "No documents scoped to this workspace yet.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            scopedDocs.take(8).forEach { doc ->
                                                Text("• ${doc.refNumber} — ${doc.title} (${doc.fileType})", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                    else -> {
                                        if (scopedTemplates.isEmpty()) {
                                            Text(
                                                if (bn) "এই ওয়ার্কস্পেসের নির্দিষ্ট কোনো টেমপ্লেট নেই।" else "No templates scoped specifically to this workspace yet.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            scopedTemplates.take(8).forEach { tpl ->
                                                Text("• ${tpl.name} (${tpl.baseTemplateType})", style = MaterialTheme.typography.bodySmall)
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
    }

    if (showEditor) {
        WorkspaceEditorDialog(
            initial = editingWorkspace,
            language = language,
            onDismiss = { showEditor = false },
            onSave = { saved ->
                onSaveWorkspace(saved)
                showEditor = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkspaceEditorDialog(
    initial: AdminWorkspace?,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (AdminWorkspace) -> Unit
) {
    val bn = language == AppLanguage.BENGALI
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var code by remember { mutableStateOf(initial?.code ?: "") }
    var level by remember { mutableStateOf(initial?.levelEnum() ?: AdminReportLevel.DISTRICT) }
    var parentName by remember { mutableStateOf(initial?.parentWorkspaceName ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var deadlineDay by remember { mutableStateOf((initial?.deadlineDayOfMonth ?: 5L).toString()) }
    var weeklyDay by remember { mutableStateOf(initial?.weeklyDeadlineDay?.ifBlank { "SUNDAY" } ?: "SUNDAY") }
    var emailsText by remember { mutableStateOf(initial?.authorizedEmails?.joinToString(", ") ?: "") }
    var levelExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) (if (bn) "নতুন ওয়ার্কস্পেস" else "Create Workspace") else (if (bn) "ওয়ার্কস্পেস সম্পাদনা" else "Edit Workspace")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (bn) "ওয়ার্কস্পেসের নাম *" else "Workspace Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("workspace_name_input")
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text(if (bn) "কোড (যেমন WS-DIST-01)" else "Code (e.g. WS-DIST-01)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("workspace_code_input")
                )
                ExposedDropdownMenuBox(expanded = levelExpanded, onExpandedChange = { levelExpanded = it }) {
                    OutlinedTextField(
                        value = level.label(language),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(if (bn) "প্রশাসনিক স্তর" else "Administrative Level") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(levelExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = levelExpanded, onDismissRequest = { levelExpanded = false }) {
                        AdminReportLevel.entries.forEach { lvl ->
                            DropdownMenuItem(
                                text = { Text(lvl.label(language)) },
                                onClick = {
                                    level = lvl
                                    levelExpanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = parentName,
                    onValueChange = { parentName = it },
                    label = { Text(if (bn) "ঊর্ধ্বতন ওয়ার্কস্পেস" else "Parent Workspace") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(if (bn) "বিবরণ" else "Description") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = deadlineDay,
                    onValueChange = { deadlineDay = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text(if (bn) "মাসিক শেষ দিন (১-২৮)" else "Monthly Due Day (1-28)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emailsText,
                    onValueChange = { emailsText = it },
                    label = { Text(if (bn) "অনুমোদিত ইমেইল (কমা দিয়ে আলাদা করুন)" else "Authorized Emails (comma-separated)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    val emails = emailsText.split(",").map { it.trim().lowercase() }.filter { it.contains("@") }.distinct()
                    val ws = (initial ?: AdminWorkspace()).copy(
                        name = name.trim(),
                        code = code.trim().ifBlank { "WS-${System.currentTimeMillis() % 10000}" },
                        level = level.name,
                        parentWorkspaceName = parentName.trim(),
                        description = description.trim(),
                        deadlineDayOfMonth = (deadlineDay.toLongOrNull() ?: 5L).coerceIn(1L, 28L),
                        weeklyDeadlineDay = weeklyDay,
                        authorizedEmails = emails,
                        active = true,
                        archived = initial?.archived ?: false
                    )
                    onSave(ws)
                },
                modifier = Modifier.testTag("workspace_save_button")
            ) {
                Text(if (bn) "সংরক্ষণ" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (bn) "বাতিল" else "Cancel")
            }
        }
    )
}
