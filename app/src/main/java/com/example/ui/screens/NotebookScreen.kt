package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.LocalDraftNote
import com.example.data.model.NoteRecord
import com.example.data.model.UserRole
import com.example.ui.i18n.BilingualStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.MutedGold
import com.example.ui.theme.MutedGoldSoft
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val NOTE_TEMPLATES = listOf(
    "Standard Register",
    "Formal Memo",
    "Inspection Checklist",
    "Summary Brief"
)

@Composable
fun NotebookScreen(
    language: AppLanguage,
    userRole: UserRole,
    notes: List<NoteRecord>,
    offlineDrafts: List<LocalDraftNote>,
    onSaveNote: (NoteRecord, Boolean) -> Unit,
    onDeleteNote: (String) -> Unit,
    onExportNotePdf: (NoteRecord) -> Unit,
    onPrintNote: (NoteRecord) -> Unit,
    canLoadMore: Boolean = false,
    onLoadMore: () -> Unit = {}
) {
    val strings = BilingualStrings.get(language)
    var searchQuery by remember { mutableStateOf("") }
    var filterKey by remember { mutableStateOf("ALL") }
    var editingNote by remember { mutableStateOf<NoteRecord?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<NoteRecord?>(null) }

    val filtered = remember(notes, searchQuery, filterKey) {
        notes.filter { note ->
            val matchesFilter = when (filterKey) {
                "FAV" -> note.favorite && !note.archived
                "ARCHIVED" -> note.archived
                else -> !note.archived
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                note.title.lowercase().contains(q) ||
                note.content.lowercase().contains(q) ||
                note.category.lowercase().contains(q) ||
                note.tags.any { it.lowercase().contains(q) }
            matchesFilter && matchesQuery
        }
    }

    Scaffold(
        floatingActionButton = {
            if (userRole.canEdit()) {
                FloatingActionButton(
                    onClick = {
                        editingNote = NoteRecord(
                            dateLabel = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                        )
                        showEditorDialog = true
                    },
                    containerColor = DeepForestGreen,
                    contentColor = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier.testTag("add_note_fab")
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
            if (!userRole.canEdit()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Text(
                        strings.viewerReadOnlyNotice,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchHint) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("notebook_search_input")
            )

            Spacer(Modifier.height(8.dp))

            FilterChipStrip(
                options = listOf(
                    "ALL" to strings.allFilter,
                    "FAV" to strings.favoritesFilter,
                    "ARCHIVED" to strings.archivedFilter
                ),
                selectedKey = filterKey,
                onSelect = { filterKey = it }
            )

            if (offlineDrafts.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MutedGoldSoft,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${strings.offlineDraftsPending}: ${offlineDrafts.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                EmptyRegisterState(
                    title = strings.emptyStateTitle,
                    hint = strings.emptyStateHint,
                    icon = Icons.Filled.MenuBook
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { note ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (note.highlighted) MutedGoldSoft.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (note.highlighted) MutedGold else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = note.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${note.category} • ${note.templateName} • ${BilingualStrings.formatDateDisplay(note.dateLabel, language)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (userRole.canEdit()) {
                                        IconButton(onClick = {
                                            onSaveNote(note.copy(favorite = !note.favorite), false)
                                        }) {
                                            Icon(
                                                imageVector = if (note.favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                                contentDescription = strings.favoritesFilter,
                                                tint = if (note.favorite) MutedGold else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = note.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )

                                if (note.tags.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        note.tags.forEach { tag ->
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    text = "#$tag",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    IconButton(onClick = { onExportNotePdf(note) }) {
                                        Icon(Icons.Filled.PictureAsPdf, contentDescription = strings.exportPdf)
                                    }
                                    IconButton(onClick = { onPrintNote(note) }) {
                                        Icon(Icons.Filled.Print, contentDescription = strings.printNow)
                                    }
                                    if (userRole.canEdit()) {
                                        IconButton(onClick = {
                                            onSaveNote(note.copy(archived = !note.archived), false)
                                        }) {
                                            Icon(Icons.Filled.Archive, contentDescription = strings.archivedFilter)
                                        }
                                        IconButton(onClick = {
                                            editingNote = note
                                            showEditorDialog = true
                                        }) {
                                            Icon(Icons.Filled.Edit, contentDescription = strings.edit)
                                        }
                                        IconButton(onClick = { deleteCandidate = note }) {
                                            Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (canLoadMore) {
                        item {
                            OutlinedButton(
                                onClick = onLoadMore,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .testTag("load_more_notes_button")
                            ) {
                                Text(if (language == AppLanguage.BENGALI) "আরও নোট লোড করুন" else "Load More Notes")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditorDialog && editingNote != null) {
        NoteEditorDialog(
            initial = editingNote!!,
            language = language,
            onDismiss = { showEditorDialog = false },
            onSave = { updated, saveOffline ->
                onSaveNote(updated, saveOffline)
                showEditorDialog = false
            }
        )
    }

    deleteCandidate?.let { candidate ->
        ConfirmActionDialog(
            title = strings.delete,
            message = "${strings.confirmDelete}\n(${candidate.title})",
            confirmText = strings.delete,
            cancelText = strings.cancel,
            onConfirm = {
                onDeleteNote(candidate.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}

@Composable
private fun NoteEditorDialog(
    initial: NoteRecord,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (NoteRecord, Boolean) -> Unit
) {
    val strings = BilingualStrings.get(language)
    var title by remember { mutableStateOf(initial.title) }
    var content by remember { mutableStateOf(initial.content) }
    var category by remember { mutableStateOf(initial.category) }
    var tagsText by remember { mutableStateOf(initial.tags.joinToString(", ")) }
    var template by remember { mutableStateOf(initial.templateName) }
    var highlighted by remember { mutableStateOf(initial.highlighted) }
    var draftStatus by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    // Automatic local draft indicator while typing
    LaunchedEffect(title, content) {
        if (title.isNotBlank() || content.isNotBlank()) {
            delay(1200L)
            draftStatus = if (language == AppLanguage.BENGALI) "খসড়া প্রস্তুত" else "Draft auto-buffered"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (initial.id.isBlank()) strings.newEntry else strings.edit)
                if (draftStatus.isNotEmpty()) {
                    Text(draftStatus, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (validationError != null) {
                    Text(validationError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text(if (language == AppLanguage.BENGALI) "শিরোনাম *" else "Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("note_title_input")
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text(if (language == AppLanguage.BENGALI) "বিভাগ" else "Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = if (language == AppLanguage.BENGALI) "নোটবুক টেমপ্লেট" else "Page Template",
                    style = MaterialTheme.typography.labelMedium
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NOTE_TEMPLATES.forEach { tpl ->
                        FilterChip(
                            selected = template == tpl,
                            onClick = {
                                template = tpl
                                if (content.isBlank()) {
                                    content = when (tpl) {
                                        "Formal Memo" -> "# MEMORANDUM\nRef:\nTo:\nSubject:\n\n1. Background\n2. Action Items"
                                        "Inspection Checklist" -> "# Inspection Log\n- [ ] Register Integrity\n- [ ] Voucher Filing\n- [ ] Backup Verified"
                                        "Summary Brief" -> "# Executive Brief\n| Item | Status |\n| --- | --- |\n| Review | Pending |"
                                        else -> ""
                                    }
                                }
                            },
                            label = { Text(tpl) }
                        )
                    }
                }

                // Rich-Text Formatting Toolbar
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val snippets = listOf(
                        "H1" to "\n# ",
                        "• List" to "\n• ",
                        "1. Num" to "\n1. ",
                        "Table" to "\n| Column 1 | Column 2 |\n| --- | --- |\n| Data | Data |\n"
                    )
                    snippets.forEach { (label, snippet) ->
                        OutlinedButton(
                            onClick = { content += snippet },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(if (language == AppLanguage.BENGALI) "বিস্তারিত নোট" else "Rich Content") },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth().testTag("note_content_input")
                )

                OutlinedTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = { Text(if (language == AppLanguage.BENGALI) "ট্যাগ (কমা দিয়ে)" else "Tags (comma separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (language == AppLanguage.BENGALI) "হাইলাইট করুন" else "Highlight Page")
                    Switch(checked = highlighted, onCheckedChange = { highlighted = it })
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = {
                    if (title.trim().isEmpty()) {
                        validationError = strings.titleRequiredError
                        return@TextButton
                    }
                    val tags = tagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(
                        initial.copy(
                            title = title,
                            content = content,
                            category = category,
                            tags = tags,
                            templateName = template,
                            highlighted = highlighted,
                            dateLabel = initial.dateLabel.ifBlank {
                                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                            }
                        ),
                        true
                    )
                }) {
                    Text(if (language == AppLanguage.BENGALI) "অফলাইন খসড়া" else "Draft")
                }
                Button(
                    onClick = {
                        if (title.trim().isEmpty()) {
                            validationError = strings.titleRequiredError
                            return@Button
                        }
                        val tags = tagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        onSave(
                            initial.copy(
                                title = title,
                                content = content,
                                category = category,
                                tags = tags,
                                templateName = template,
                                highlighted = highlighted,
                                dateLabel = initial.dateLabel.ifBlank {
                                    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                                }
                            ),
                            false
                        )
                    },
                    modifier = Modifier.testTag("save_note_button")
                ) {
                    Text(strings.save)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
