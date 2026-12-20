package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminReport
import com.example.data.model.AdminWorkspace
import com.example.data.model.AppLanguage
import com.example.data.model.CalendarDeadlineItem
import com.example.data.model.CalendarScheduleState
import com.example.data.model.Phase5Calculations
import com.example.data.model.ReportingPeriodType
import com.example.export.RegisterExportManager
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.StatusExpense
import com.example.ui.theme.StatusIncome
import com.example.ui.theme.StatusWarning
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportCalendarScreen(
    workspaces: List<AdminWorkspace>,
    reports: List<AdminReport>,
    language: AppLanguage,
    strings: AppStrings,
    canEdit: Boolean,
    onUpdateWorkspaceDeadline: (AdminWorkspace, Long, String) -> Unit,
    onSendReminder: (String, String, String) -> Unit,
    onExportCalendarCsv: (String) -> Unit,
    onOpenOrStartReport: (AdminReport?, AdminWorkspace, ReportingPeriodType, String) -> Unit
) {
    val bn = language == AppLanguage.BENGALI
    var selectedPeriod by rememberSaveable { mutableStateOf(ReportingPeriodType.MONTHLY) }
    var isCalendarGridView by rememberSaveable { mutableStateOf(true) }
    var selectedStateFilter by rememberSaveable { mutableStateOf<CalendarScheduleState?>(null) }
    var selectedWorkspaceFilterId by rememberSaveable { mutableStateOf("ALL") }
    var selectedDayOfMonth by rememberSaveable { mutableIntStateOf(Calendar.getInstance().get(Calendar.DAY_OF_MONTH)) }
    var monthOffset by rememberSaveable { mutableIntStateOf(0) }
    var customAnchorDate by rememberSaveable {
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
    }
    var configWorkspace by remember { mutableStateOf<AdminWorkspace?>(null) }

    val displayCal = remember(monthOffset) {
        Calendar.getInstance(Locale.US).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }
    }
    val anchorDate = remember(monthOffset, customAnchorDate, selectedPeriod) {
        if (selectedPeriod == ReportingPeriodType.CUSTOM && customAnchorDate.length == 10) {
            customAnchorDate
        } else {
            val c = (displayCal.clone() as Calendar).apply {
                val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
                set(Calendar.DAY_OF_MONTH, selectedDayOfMonth.coerceIn(1, maxDay))
            }
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
        }
    }

    val allItems = remember(workspaces, reports, selectedPeriod, anchorDate) {
        Phase5Calculations.buildCalendarDeadlines(
            workspaces = workspaces,
            reports = reports,
            periodType = selectedPeriod,
            anchorIsoDate = anchorDate
        )
    }

    val filteredItems = remember(allItems, selectedStateFilter, selectedWorkspaceFilterId) {
        allItems.filter { item ->
            (selectedStateFilter == null || item.scheduleState == selectedStateFilter) &&
                (selectedWorkspaceFilterId == "ALL" || item.workspaceId == selectedWorkspaceFilterId)
        }
    }

    val dueDaysInMonth = remember(filteredItems, displayCal) {
        val ym = SimpleDateFormat("yyyy-MM", Locale.US).format(displayCal.time)
        filteredItems
            .filter { it.dueDate.startsWith(ym) && it.dueDate.length >= 10 }
            .groupBy { it.dueDate.substring(8, 10).toIntOrNull() ?: 1 }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 840.dp
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (bn) "প্রতিবেদন সময়সূচি ও ক্যালেন্ডার" else "Reporting Schedule & Calendar",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (bn) {
                                        "প্রতিটি ওয়ার্কস্পেসের জন্য আলাদা শেষ তারিখ ও জমার অবস্থা পর্যবেক্ষণ করুন।"
                                    } else {
                                        "Track configurable due dates and submission status per administrative workspace."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { isCalendarGridView = !isCalendarGridView },
                                    modifier = Modifier.testTag("calendar_toggle_view_button")
                                ) {
                                    Icon(
                                        imageVector = if (isCalendarGridView) Icons.Default.ViewAgenda else Icons.Default.CalendarMonth,
                                        contentDescription = strings.calendarView,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isCalendarGridView) strings.listView else strings.calendarView)
                                }
                                Button(
                                    onClick = {
                                        val csv = RegisterExportManager.buildCalendarCsv(filteredItems, language)
                                        onExportCalendarCsv(csv)
                                    },
                                    modifier = Modifier.testTag("calendar_export_csv_button")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = "Export CSV", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("CSV")
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        // Period type chips
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReportingPeriodType.entries.forEach { period ->
                                FilterChip(
                                    selected = selectedPeriod == period,
                                    onClick = { selectedPeriod = period },
                                    label = { Text(period.label(language)) },
                                    modifier = Modifier.testTag("calendar_period_${period.name}")
                                )
                            }
                        }

                        if (selectedPeriod == ReportingPeriodType.CUSTOM) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = customAnchorDate,
                                onValueChange = { customAnchorDate = it.take(10) },
                                label = { Text(if (bn) "তারিখ (YYYY-MM-DD)" else "Anchor Date (YYYY-MM-DD)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        // Status & Workspace Filters
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedStateFilter == null,
                                onClick = { selectedStateFilter = null },
                                label = { Text("${strings.allFilter} (${allItems.size})") }
                            )
                            CalendarScheduleState.entries.forEach { st ->
                                val count = allItems.count { it.scheduleState == st }
                                FilterChip(
                                    selected = selectedStateFilter == st,
                                    onClick = { selectedStateFilter = if (selectedStateFilter == st) null else st },
                                    label = { Text("${st.label(language)} ($count)") }
                                )
                            }
                        }

                        if (workspaces.size > 1) {
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = selectedWorkspaceFilterId == "ALL",
                                    onClick = { selectedWorkspaceFilterId = "ALL" },
                                    label = { Text(if (bn) "সকল ওয়ার্কস্পেস" else "All Workspaces") }
                                )
                                workspaces.filter { !it.archived }.forEach { ws ->
                                    FilterChip(
                                        selected = selectedWorkspaceFilterId == ws.id,
                                        onClick = { selectedWorkspaceFilterId = ws.id },
                                        label = { Text(ws.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isCalendarGridView) {
                item {
                    MonthDeadlineGridCard(
                        displayCal = displayCal,
                        selectedDay = selectedDayOfMonth,
                        dueDaysInMonth = dueDaysInMonth,
                        language = language,
                        onPrevMonth = { monthOffset -= 1 },
                        onNextMonth = { monthOffset += 1 },
                        onSelectDay = { selectedDayOfMonth = it }
                    )
                }
            }

            if (filteredItems.isEmpty()) {
                item {
                    EmptyRegisterState(
                        title = if (bn) "কোনো সময়সীমা রেকর্ড নেই" else "No calendar deadlines match filter",
                        hint = if (bn) "ওয়ার্কস্পেস যুক্ত করুন অথবা ফিল্টার পরিবর্তন করুন।" else "Create an active workspace or adjust filters.",
                        modifier = Modifier.testTag("calendar_empty_state")
                    )
                }
            } else {
                items(filteredItems, key = { it.id }) { item ->
                    val ws = workspaces.firstOrNull { it.id == item.workspaceId }
                    CalendarDeadlineCard(
                        item = item,
                        language = language,
                        canEdit = canEdit,
                        isWide = isWide,
                        onConfigureDeadline = { if (ws != null) configWorkspace = ws },
                        onRemind = { onSendReminder(item.workspaceName, item.periodLabel, item.dueDate) },
                        onOpenReport = {
                            if (ws != null) {
                                onOpenOrStartReport(item.linkedReport, ws, item.periodType, item.dueDate)
                            }
                        }
                    )
                }
            }
        }
    }

    val editingWs = configWorkspace
    if (editingWs != null) {
        ConfigureWorkspaceDeadlineDialog(
            workspace = editingWs,
            language = language,
            onDismiss = { configWorkspace = null },
            onSave = { monthlyDay, weeklyDay ->
                onUpdateWorkspaceDeadline(editingWs, monthlyDay, weeklyDay)
                configWorkspace = null
            }
        )
    }
}

@Composable
private fun MonthDeadlineGridCard(
    displayCal: Calendar,
    selectedDay: Int,
    dueDaysInMonth: Map<Int, List<CalendarDeadlineItem>>,
    language: AppLanguage,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (Int) -> Unit
) {
    val bn = language == AppLanguage.BENGALI
    val monthHeader = remember(displayCal.timeInMillis) {
        SimpleDateFormat("MMMM yyyy", Locale.US).format(displayCal.time)
    }
    val daysInMonth = displayCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDowOffset = (displayCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceAtLeast(0)
    val dayHeaders = if (bn) listOf("রবি", "সোম", "মঙ্গল", "বুধ", "বৃহঃ", "শুক্র", "শনি")
    else listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPrevMonth, modifier = Modifier.testTag("calendar_prev_month")) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Month")
                }
                Text(
                    text = monthHeader,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onNextMonth, modifier = Modifier.testTag("calendar_next_month")) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Next Month")
                }
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                dayHeaders.forEach { h ->
                    Text(
                        text = h,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            val totalCells = firstDowOffset + daysInMonth
            val rows = (totalCells + 6) / 7
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (c in 0..6) {
                        val idx = r * 7 + c
                        val dayNum = idx - firstDowOffset + 1
                        if (dayNum < 1 || dayNum > daysInMonth) {
                            Spacer(modifier = Modifier.weight(1f).height(42.dp))
                        } else {
                            val itemsForDay = dueDaysInMonth[dayNum].orEmpty()
                            val hasOverdue = itemsForDay.any { it.scheduleState == CalendarScheduleState.OVERDUE }
                            val hasPending = itemsForDay.any { it.scheduleState == CalendarScheduleState.DUE_SOON || it.scheduleState == CalendarScheduleState.RETURNED }
                            val hasApproved = itemsForDay.any { it.scheduleState == CalendarScheduleState.APPROVED }
                            val selected = dayNum == selectedDay
                            val bgColor = when {
                                selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                hasOverdue -> StatusExpense.copy(alpha = 0.14f)
                                hasPending -> StatusWarning.copy(alpha = 0.16f)
                                hasApproved -> StatusIncome.copy(alpha = 0.14f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(bgColor)
                                    .clickable { onSelectDay(dayNum) }
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = dayNum.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected || itemsForDay.isNotEmpty()) FontWeight.Bold else FontWeight.Normal
                                )
                                if (itemsForDay.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    hasOverdue -> StatusExpense
                                                    hasPending -> StatusWarning
                                                    else -> DeepForestGreen
                                                }
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun CalendarDeadlineCard(
    item: CalendarDeadlineItem,
    language: AppLanguage,
    canEdit: Boolean,
    isWide: Boolean,
    onConfigureDeadline: () -> Unit,
    onRemind: () -> Unit,
    onOpenReport: () -> Unit
) {
    val bn = language == AppLanguage.BENGALI
    val badgeColor = when (item.scheduleState) {
        CalendarScheduleState.APPROVED -> StatusIncome
        CalendarScheduleState.SUBMITTED -> MaterialTheme.colorScheme.primary
        CalendarScheduleState.RETURNED -> StatusWarning
        CalendarScheduleState.DRAFT -> MaterialTheme.colorScheme.secondary
        CalendarScheduleState.DUE_SOON -> StatusWarning
        CalendarScheduleState.OVERDUE -> StatusExpense
    }
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.workspaceName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${item.workspaceLevel.label(language)} • ${item.periodType.label(language)} (${item.periodLabel})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = item.scheduleState.label(language),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor
                    )
                }
            }
            Text(
                text = if (bn) {
                    "সময়কাল: ${item.startDate} থেকে ${item.endDate} • শেষ তারিখ: ${item.dueDate}"
                } else {
                    "Window: ${item.startDate} to ${item.endDate} • Due: ${item.dueDate}"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (item.linkedReport != null) {
                Text(
                    text = if (bn) {
                        "দাখিলকৃত প্রতিবেদন: ${item.linkedReport.refNumber} (${item.linkedReport.statusEnum().labelBn})"
                    } else {
                        "Linked Report: ${item.linkedReport.refNumber} (${item.linkedReport.statusEnum().labelEn})"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (isWide) Arrangement.End else Arrangement.spacedBy(8.dp)
            ) {
                if (canEdit) {
                    OutlinedButton(onClick = onConfigureDeadline) {
                        Icon(Icons.Default.EditCalendar, contentDescription = "Configure Deadline", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (bn) "শেষ তারিখ" else "Due Config")
                    }
                    OutlinedButton(onClick = onRemind) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = "Remind", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (bn) "রিমাইন্ডার" else "Remind")
                    }
                }
                Button(onClick = onOpenReport) {
                    Text(
                        if (item.linkedReport != null) {
                            if (bn) "প্রতিবেদন খুলুন" else "Open Report"
                        } else {
                            if (bn) "প্রতিবেদন তৈরি" else "Create Report"
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfigureWorkspaceDeadlineDialog(
    workspace: AdminWorkspace,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (Long, String) -> Unit
) {
    val bn = language == AppLanguage.BENGALI
    var monthlyDayText by remember { mutableStateOf(workspace.deadlineDayOfMonth.toString()) }
    var weeklyDay by remember { mutableStateOf(workspace.weeklyDeadlineDay.ifBlank { "SUNDAY" }) }
    var dayExpanded by remember { mutableStateOf(false) }
    val weekDays = listOf("SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (bn) "সময়সীমা কনফিগার: ${workspace.name}" else "Configure Deadlines: ${workspace.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = monthlyDayText,
                    onValueChange = { monthlyDayText = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text(if (bn) "মাসিক/ত্রৈমাসিক শেষ দিন (১-২৮)" else "Monthly/Period Due Day (1-28)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(expanded = dayExpanded, onExpandedChange = { dayExpanded = it }) {
                    OutlinedTextField(
                        value = weeklyDay,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(if (bn) "সাপ্তাহিক প্রতিবেদনের দিন" else "Weekly Due Day") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(dayExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = dayExpanded, onDismissRequest = { dayExpanded = false }) {
                        weekDays.forEach { d ->
                            DropdownMenuItem(
                                text = { Text(d) },
                                onClick = {
                                    weeklyDay = d
                                    dayExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val day = (monthlyDayText.toLongOrNull() ?: 5L).coerceIn(1L, 28L)
                    onSave(day, weeklyDay)
                }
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
