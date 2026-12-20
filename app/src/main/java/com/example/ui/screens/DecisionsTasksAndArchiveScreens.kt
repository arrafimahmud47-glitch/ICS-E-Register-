package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AppLanguage
import com.example.data.model.ArchiveDocument
import com.example.data.model.ArchiveFileType
import com.example.data.model.DecisionItemType
import com.example.data.model.DecisionTask
import com.example.data.model.RecordStatus
import com.example.data.model.SharedScope
import com.example.data.model.UserRole
import com.example.ui.i18n.BilingualStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.MutedGold
import com.example.ui.theme.StatusIncome
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.OptimizedUploadResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DecisionTaskScreen(
    language: AppLanguage,
    userRole: UserRole,
    defaultItemType: DecisionItemType,
    items: List<DecisionTask>,
    onSaveDecision: (DecisionTask) -> Unit,
    onDeleteDecision: (String) -> Unit,
    onPrintDecisions: () -> Unit
) {
    val strings = BilingualStrings.get(language)
    val bn = language == AppLanguage.BENGALI
    var statusFilter by remember { mutableStateOf("ALL") }
    var editing by remember { mutableStateOf<DecisionTask?>(null) }
    var deleteCandidate by remember { mutableStateOf<DecisionTask?>(null) }
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    val filtered = remember(items, defaultItemType, statusFilter) {
        items.filter { d ->
            d.itemTypeEnum() == defaultItemType &&
                (statusFilter == "ALL" || d.status == statusFilter)
        }
    }

    val pendingCount = items.count { it.itemTypeEnum() == defaultItemType && it.statusEnum() == RecordStatus.PENDING }
    val completedCount = items.count { it.itemTypeEnum() == defaultItemType && it.statusEnum() == RecordStatus.COMPLETED }

    Scaffold(
        floatingActionButton = {
            if (userRole.canEdit()) {
                FloatingActionButton(
                    onClick = {
                        val prefix = if (defaultItemType == DecisionItemType.DECISION) "DEC" else "TSK"
                        editing = DecisionTask(
                            itemType = defaultItemType.name,
                            refNumber = "$prefix-${today.take(4)}-${(items.size + 1).toString().padStart(3, '0')}",
                            decisionDate = today,
                            deadline = today
                        )
                    },
                    containerColor = DeepForestGreen,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_decision_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = strings.newEntry)
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatSummaryCard(
                    title = if (bn) "অপেক্ষমাণ" else "Pending",
                    value = BilingualStrings.formatNumber(pendingCount, language),
                    icon = Icons.Filled.Gavel,
                    accentColor = StatusWarning,
                    modifier = Modifier.weight(1f)
                )
                StatSummaryCard(
                    title = if (bn) "সম্পন্ন" else "Completed",
                    value = BilingualStrings.formatNumber(completedCount, language),
                    icon = Icons.Filled.CheckCircle,
                    accentColor = StatusIncome,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onPrintDecisions) {
                    Icon(Icons.Filled.Print, contentDescription = strings.printNow)
                }
            }

            Spacer(Modifier.height(10.dp))
            FilterChipStrip(
                options = listOf(
                    "ALL" to strings.allFilter,
                    "PENDING" to "Pending",
                    "IN_PROGRESS" to "In Progress",
                    "COMPLETED" to "Completed",
                    "ARCHIVED" to "Archived"
                ),
                selectedKey = statusFilter,
                onSelect = { statusFilter = it }
            )
            Spacer(Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                EmptyRegisterState(strings.emptyStateTitle, strings.emptyStateHint, Icons.Filled.Gavel)
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                        Text(item.refNumber, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                    }
                                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                        Text(item.status, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${item.responsibleRole} • ${if (bn) "সময়সীমা" else "Deadline"}: ${BilingualStrings.formatDateDisplay(item.deadline.ifBlank { item.decisionDate }, language)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (item.description.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(item.description, style = MaterialTheme.typography.bodyMedium)
                                }
                                if (userRole.canEdit()) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        if (item.statusEnum() != RecordStatus.COMPLETED) {
                                            TextButton(onClick = { onSaveDecision(item.copy(status = RecordStatus.COMPLETED.name)) }) {
                                                Text(if (bn) "সম্পন্ন" else "Complete")
                                            }
                                        }
                                        IconButton(onClick = { editing = item }) {
                                            Icon(Icons.Filled.Edit, contentDescription = strings.edit)
                                        }
                                        IconButton(onClick = { deleteCandidate = item }) {
                                            Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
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

    editing?.let { initial ->
        var refNumber by remember { mutableStateOf(initial.refNumber) }
        var title by remember { mutableStateOf(initial.title) }
        var date by remember { mutableStateOf(initial.decisionDate) }
        var desc by remember { mutableStateOf(initial.description) }
        var roleResp by remember { mutableStateOf(initial.responsibleRole) }
        var deadline by remember { mutableStateOf(initial.deadline) }
        var status by remember { mutableStateOf(initial.statusEnum()) }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (initial.id.isBlank()) strings.newEntry else strings.edit) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (err != null) Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                    OutlinedTextField(value = refNumber, onValueChange = { refNumber = it }, label = { Text(if (bn) "রেফারেন্স নং *" else "Reference No *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(if (bn) "শিরোনাম *" else "Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = roleResp, onValueChange = { roleResp = it }, label = { Text(if (bn) "দায়িত্বশীল প্রশাসনিক পদ *" else "Responsible Role *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text(if (bn) "তারিখ" else "Date") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = deadline, onValueChange = { deadline = it }, label = { Text(if (bn) "সময়সীমা" else "Deadline") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text(if (bn) "বিবরণ" else "Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RecordStatus.entries.forEach { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.name, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.trim().isEmpty()) { err = strings.titleRequiredError; return@Button }
                    if (refNumber.trim().isEmpty()) { err = strings.refRequiredError; return@Button }
                    onSaveDecision(
                        initial.copy(
                            refNumber = refNumber,
                            title = title,
                            decisionDate = date.ifBlank { today },
                            description = desc,
                            responsibleRole = roleResp.ifBlank { "Coordinator" },
                            deadline = deadline,
                            status = status.name
                        )
                    )
                    editing = null
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text(strings.cancel) } }
        )
    }

    deleteCandidate?.let { candidate ->
        ConfirmActionDialog(
            title = strings.delete,
            message = "${strings.confirmDelete}\n(${candidate.title})",
            confirmText = strings.delete,
            cancelText = strings.cancel,
            onConfirm = {
                onDeleteDecision(candidate.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}
