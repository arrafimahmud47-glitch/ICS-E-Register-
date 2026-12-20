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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.ActivityRecord
import com.example.data.model.AppLanguage
import com.example.data.model.MeetingRecord
import com.example.data.model.RecordStatus
import com.example.data.model.UserRole
import com.example.ui.i18n.BilingualStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.MutedGold
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MeetingRegisterScreen(
    language: AppLanguage,
    userRole: UserRole,
    meetings: List<MeetingRecord>,
    onSaveMeeting: (MeetingRecord) -> Unit,
    onDeleteMeeting: (String) -> Unit,
    onExportMeetingPdf: (MeetingRecord) -> Unit,
    onPrintMeeting: (MeetingRecord) -> Unit
) {
    val strings = BilingualStrings.get(language)
    var searchQuery by remember { mutableStateOf("") }
    var monthFilter by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }
    var editingMeeting by remember { mutableStateOf<MeetingRecord?>(null) }
    var deleteCandidate by remember { mutableStateOf<MeetingRecord?>(null) }

    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    val filtered = remember(meetings, searchQuery, monthFilter, showArchived) {
        meetings.filter { m ->
            m.archived == showArchived &&
                (monthFilter.isBlank() || m.meetingDate.startsWith(monthFilter.trim())) &&
                (searchQuery.isBlank() ||
                    m.title.contains(searchQuery, ignoreCase = true) ||
                    m.refNumber.contains(searchQuery, ignoreCase = true) ||
                    m.decisions.contains(searchQuery, ignoreCase = true))
        }
    }

    Scaffold(
        floatingActionButton = {
            if (userRole.canEdit()) {
                FloatingActionButton(
                    onClick = {
                        val nextRef = "MTG-${today.take(4)}-${(meetings.size + 1).toString().padStart(3, '0')}"
                        editingMeeting = MeetingRecord(
                            refNumber = nextRef,
                            meetingDate = today,
                            startTime = "10:00",
                            endTime = "11:30"
                        )
                    },
                    containerColor = DeepForestGreen,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_meeting_fab")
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchHint) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = monthFilter,
                    onValueChange = { monthFilter = it },
                    placeholder = { Text("YYYY-MM") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.8f)
                )
            }
            Spacer(Modifier.height(8.dp))
            FilterChipStrip(
                options = listOf(
                    "ACTIVE" to strings.allFilter,
                    "ARCHIVED" to strings.archivedFilter
                ),
                selectedKey = if (showArchived) "ARCHIVED" else "ACTIVE",
                onSelect = { showArchived = (it == "ARCHIVED") }
            )
            Spacer(Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                EmptyRegisterState(strings.emptyStateTitle, strings.emptyStateHint, Icons.Filled.Groups)
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { m ->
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
                                        Text(m.refNumber, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                    }
                                    Text("${BilingualStrings.formatDateDisplay(m.meetingDate, language)} • ${m.startTime}-${m.endTime}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(m.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                val attTxt = if (m.aggregateAttendance > 0L) {
                                    " • ${if (language == AppLanguage.BENGALI) "মোট উপস্থিতি" else "Total Attendance"}: ${BilingualStrings.formatNumber(m.aggregateAttendance.toInt(), language)}"
                                } else ""
                                Text("${m.category} • ${m.location}$attTxt", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (m.decisions.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(m.decisions, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    IconButton(onClick = { onExportMeetingPdf(m) }) {
                                        Icon(Icons.Filled.PictureAsPdf, contentDescription = strings.exportPdf)
                                    }
                                    IconButton(onClick = { onPrintMeeting(m) }) {
                                        Icon(Icons.Filled.Print, contentDescription = strings.printNow)
                                    }
                                    if (userRole.canEdit()) {
                                        IconButton(onClick = { onSaveMeeting(m.copy(archived = !m.archived)) }) {
                                            Icon(Icons.Filled.Archive, contentDescription = strings.archivedFilter)
                                        }
                                        IconButton(onClick = { editingMeeting = m }) {
                                            Icon(Icons.Filled.Edit, contentDescription = strings.edit)
                                        }
                                        IconButton(onClick = { deleteCandidate = m }) {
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

    editingMeeting?.let { initial ->
        MeetingEditorDialog(
            initial = initial,
            language = language,
            onDismiss = { editingMeeting = null },
            onSave = { updated ->
                onSaveMeeting(updated)
                editingMeeting = null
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
                onDeleteMeeting(candidate.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}

@Composable
private fun MeetingEditorDialog(
    initial: MeetingRecord,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (MeetingRecord) -> Unit
) {
    val strings = BilingualStrings.get(language)
    val bn = language == AppLanguage.BENGALI
    var refNumber by remember { mutableStateOf(initial.refNumber) }
    var title by remember { mutableStateOf(initial.title) }
    var meetingDate by remember { mutableStateOf(initial.meetingDate) }
    var startTime by remember { mutableStateOf(initial.startTime) }
    var endTime by remember { mutableStateOf(initial.endTime) }
    var location by remember { mutableStateOf(initial.location) }
    var category by remember { mutableStateOf(initial.category) }
    var attendanceText by remember { mutableStateOf(if (initial.aggregateAttendance > 0L) initial.aggregateAttendance.toString() else "") }
    var agenda by remember { mutableStateOf(initial.agenda) }
    var summary by remember { mutableStateOf(initial.summary) }
    var decisions by remember { mutableStateOf(initial.decisions) }
    var followUp by remember { mutableStateOf(initial.followUpTasks) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val presetCategories = remember(bn) {
        if (bn) listOf("সাধারণ সভা", "কার্যনির্বাহী", "পর্যালোচনা", "পরিকল্পনা", "কর্মশালা")
        else listOf("General", "Executive", "Review", "Planning", "Workshop")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) strings.newEntry else strings.edit) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (errorMsg != null) Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                OutlinedTextField(value = refNumber, onValueChange = { refNumber = it }, label = { Text(if (bn) "রেফারেন্স নং *" else "Reference No *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(if (bn) "সভার শিরোনাম *" else "Meeting Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = meetingDate, onValueChange = { meetingDate = it }, label = { Text(if (bn) "তারিখ" else "Date") }, singleLine = true, modifier = Modifier.weight(1.2f))
                    OutlinedTextField(value = startTime, onValueChange = { startTime = it }, label = { Text(if (bn) "শুরু" else "Start") }, singleLine = true, modifier = Modifier.weight(0.9f))
                    OutlinedTextField(value = endTime, onValueChange = { endTime = it }, label = { Text(if (bn) "শেষ" else "End") }, singleLine = true, modifier = Modifier.weight(0.9f))
                }
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text(if (bn) "স্থান" else "Location") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presetCategories.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text(if (bn) "সভার ধরন (কাস্টম)" else "Meeting Category") }, singleLine = true, modifier = Modifier.weight(1.2f))
                    OutlinedTextField(
                        value = attendanceText,
                        onValueChange = { attendanceText = it },
                        label = { Text(if (bn) "মোট উপস্থিতি (সংখ্যা)" else "Total Attendance") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                }
                OutlinedTextField(value = agenda, onValueChange = { agenda = it }, label = { Text(if (bn) "আলোচ্যসূচি" else "Agenda") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text(if (bn) "আলোচনার সারসংক্ষেপ" else "Discussion Summary") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = decisions, onValueChange = { decisions = it }, label = { Text(if (bn) "সিদ্ধান্তসমূহ" else "Decisions & Resolutions") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = followUp, onValueChange = { followUp = it }, label = { Text(if (bn) "পরবর্তী করণীয়" else "Follow-up Tasks") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.trim().isEmpty()) { errorMsg = strings.titleRequiredError; return@Button }
                if (refNumber.trim().isEmpty()) { errorMsg = strings.refRequiredError; return@Button }
                onSave(
                    initial.copy(
                        refNumber = refNumber,
                        title = title,
                        meetingDate = meetingDate.ifBlank { "2026-12-04" },
                        startTime = startTime.ifBlank { "10:00" },
                        endTime = endTime.ifBlank { "11:00" },
                        location = location,
                        category = category.ifBlank { "General" },
                        aggregateAttendance = attendanceText.trim().toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                        agenda = agenda,
                        summary = summary,
                        decisions = decisions,
                        followUpTasks = followUp
                    )
                )
            }) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

@Composable
fun ActivityRegisterScreen(
    language: AppLanguage,
    userRole: UserRole,
    activities: List<ActivityRecord>,
    onSaveActivity: (ActivityRecord) -> Unit,
    onDeleteActivity: (String) -> Unit,
    onOpenPrintActivities: () -> Unit
) {
    val strings = BilingualStrings.get(language)
    var calendarMode by remember { mutableStateOf(false) }
    var monthFilter by remember { mutableStateOf(SimpleDateFormat("yyyy-MM", Locale.US).format(Date())) }
    var selectedDayFilter by remember { mutableStateOf<Int?>(null) }
    var editingActivity by remember { mutableStateOf<ActivityRecord?>(null) }
    var deleteCandidate by remember { mutableStateOf<ActivityRecord?>(null) }

    val filtered = remember(activities, monthFilter, selectedDayFilter) {
        activities.filter { a ->
            val monthMatch = monthFilter.isBlank() || a.activityDate.startsWith(monthFilter.trim())
            val dayMatch = selectedDayFilter == null ||
                a.activityDate.endsWith("-${selectedDayFilter.toString().padStart(2, '0')}")
            monthMatch && dayMatch
        }
    }

    Scaffold(
        floatingActionButton = {
            if (userRole.canEdit()) {
                FloatingActionButton(
                    onClick = {
                        editingActivity = ActivityRecord(
                            activityDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        )
                    },
                    containerColor = DeepForestGreen,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_activity_fab")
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = monthFilter,
                    onValueChange = { monthFilter = it; selectedDayFilter = null },
                    label = { Text("YYYY-MM") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = !calendarMode,
                    onClick = { calendarMode = false; selectedDayFilter = null },
                    label = { Text(strings.listView) },
                    leadingIcon = { Icon(Icons.Filled.List, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = calendarMode,
                    onClick = { calendarMode = true },
                    label = { Text(strings.calendarView) },
                    leadingIcon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                IconButton(onClick = onOpenPrintActivities) {
                    Icon(Icons.Filled.Print, contentDescription = strings.printNow)
                }
            }

            if (calendarMode) {
                Spacer(Modifier.height(10.dp))
                val activityDays = remember(activities, monthFilter) {
                    activities.filter { monthFilter.isBlank() || it.activityDate.startsWith(monthFilter) }
                        .mapNotNull { it.activityDate.takeLast(2).toIntOrNull() }
                        .toSet()
                }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "${strings.calendarView}: $monthFilter",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        val days = (1..31).toList()
                        days.chunked(7).forEach { week ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                week.forEach { day ->
                                    val hasEvent = day in activityDays
                                    val isSelected = selectedDayFilter == day
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                when {
                                                    isSelected -> DeepForestGreen
                                                    hasEvent -> MutedGold.copy(alpha = 0.28f)
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .clickable {
                                                selectedDayFilter = if (selectedDayFilter == day) null else day
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = BilingualStrings.formatNumber(day, language),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                                repeat(7 - week.size) { Spacer(Modifier.size(38.dp)) }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                EmptyRegisterState(strings.emptyStateTitle, strings.emptyStateHint, Icons.Filled.CalendarMonth)
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { act ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(act.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                        Text(act.status, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                    }
                                }
                                Text("${BilingualStrings.formatDateDisplay(act.activityDate, language)} • ${act.category} • ${if (language == AppLanguage.BENGALI) "সংখ্যা" else "Count"}: ${act.activityCount}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (act.description.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(act.description, style = MaterialTheme.typography.bodyMedium)
                                }
                                if (act.location.isNotBlank() || act.budgetRef.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text("${act.location} | Budget: ${act.budgetRef}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (userRole.canEdit()) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        IconButton(onClick = { editingActivity = act }) {
                                            Icon(Icons.Filled.Edit, contentDescription = strings.edit)
                                        }
                                        IconButton(onClick = { deleteCandidate = act }) {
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

    editingActivity?.let { initial ->
        val bn = language == AppLanguage.BENGALI
        var title by remember { mutableStateOf(initial.title) }
        var date by remember { mutableStateOf(initial.activityDate) }
        var category by remember { mutableStateOf(initial.category) }
        var countText by remember { mutableStateOf(initial.activityCount.toString()) }
        var desc by remember { mutableStateOf(initial.description) }
        var location by remember { mutableStateOf(initial.location) }
        var relatedDocs by remember { mutableStateOf(initial.relatedDocs) }
        var budgetRef by remember { mutableStateOf(initial.budgetRef) }
        var status by remember { mutableStateOf(initial.statusEnum()) }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { editingActivity = null },
            title = { Text(if (initial.id.isBlank()) strings.newEntry else strings.edit) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (err != null) Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(if (bn) "কার্যক্রমের নাম *" else "Activity Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text(if (bn) "তারিখ" else "Date") }, singleLine = true, modifier = Modifier.weight(1.2f))
                        OutlinedTextField(
                            value = countText,
                            onValueChange = { countText = it },
                            label = { Text(if (bn) "কার্যক্রম সংখ্যা" else "Count") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text(if (bn) "বিভাগ" else "Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text(if (bn) "বিবরণ" else "Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text(if (bn) "স্থান" else "Location") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = relatedDocs, onValueChange = { relatedDocs = it }, label = { Text(if (bn) "সংশ্লিষ্ট নথি" else "Related Docs") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = budgetRef, onValueChange = { budgetRef = it }, label = { Text(if (bn) "বাজেট সূত্র" else "Budget Ref") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
                    onSaveActivity(
                        initial.copy(
                            title = title,
                            activityDate = date.ifBlank { "2026-12-04" },
                            category = category,
                            activityCount = countText.trim().toLongOrNull()?.coerceIn(1L, 10000L) ?: 1L,
                            description = desc,
                            location = location,
                            relatedDocs = relatedDocs,
                            budgetRef = budgetRef,
                            status = status.name
                        )
                    )
                    editingActivity = null
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { editingActivity = null }) { Text(strings.cancel) } }
        )
    }

    deleteCandidate?.let { candidate ->
        ConfirmActionDialog(
            title = strings.delete,
            message = "${strings.confirmDelete}\n(${candidate.title})",
            confirmText = strings.delete,
            cancelText = strings.cancel,
            onConfirm = {
                onDeleteActivity(candidate.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}
