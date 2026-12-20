package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DesignServices
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ActivityRecord
import com.example.data.model.AppLanguage
import com.example.data.model.ArchiveDocument
import com.example.data.model.DashboardSearchKind
import com.example.data.model.DashboardSearchResult
import com.example.data.model.DecisionTask
import com.example.data.model.FinancialTransaction
import com.example.data.model.MeetingRecord
import com.example.data.model.NoteRecord
import com.example.data.model.RecordStatus
import com.example.data.model.SyncConflict
import com.example.data.model.UserRole
import com.example.data.model.AppVersionManager
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.BilingualStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.DeepForestGreenLight
import com.example.ui.theme.DeepRoyalBlue
import com.example.ui.theme.DeepRoyalBlueDark
import com.example.ui.theme.DeepRoyalBlueLight
import com.example.ui.theme.EmeraldAccentLight
import com.example.ui.theme.MutedGold
import com.example.ui.theme.StatusExpense
import com.example.ui.theme.StatusIncome
import com.example.ui.viewmodel.DashboardSearchUiState
import com.example.ui.viewmodel.FinancialSummary

@Composable
fun DashboardScreen(
    language: AppLanguage,
    workspaceName: String,
    userRole: UserRole,
    isOnline: Boolean,
    draftCount: Int,
    conflicts: List<SyncConflict>,
    notes: List<NoteRecord>,
    meetings: List<MeetingRecord>,
    activities: List<ActivityRecord>,
    transactions: List<FinancialTransaction>,
    decisions: List<DecisionTask>,
    documents: List<ArchiveDocument>,
    financialSummary: FinancialSummary,
    searchQuery: String,
    searchState: DashboardSearchUiState,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onClearSearch: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
    onSyncDrafts: () -> Unit,
    onResolveConflictLocal: (SyncConflict) -> Unit,
    onResolveConflictCloud: (SyncConflict) -> Unit
) {
    val strings = BilingualStrings.get(language)
    val focusManager = LocalFocusManager.current
    val pendingDeadlines = decisions.filter {
        it.statusEnum() == RecordStatus.PENDING || it.statusEnum() == RecordStatus.IN_PROGRESS
    }.take(4)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Firestore Search Bar
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_search_bar"),
                    placeholder = {
                        Text(
                            text = strings.dashboardSearchPlaceholder,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = strings.dashboardSearchPlaceholder,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    onClearSearch()
                                    focusManager.clearFocus()
                                },
                                modifier = Modifier
                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("dashboard_search_clear")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = strings.clearSearch
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            onSearchSubmit()
                            focusManager.clearFocus()
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    )
                )
            }
        }

        // Firestore Search Results Card (shown whenever query is active)
        if (searchQuery.trim().isNotEmpty()) {
            item {
                DashboardSearchResultsCard(
                    language = language,
                    strings = strings,
                    searchState = searchState,
                    onRetry = onSearchSubmit,
                    onResultClick = { result ->
                        focusManager.clearFocus()
                        onNavigate(result.toRoute())
                    }
                )
            }
        }

        // Offline Status Banner
        if (!isOnline) {
            item {
                OfflineStatusBanner(
                    language = language,
                    pendingDraftsCount = draftCount,
                    onSyncNow = onSyncDrafts
                )
            }
        }

        // Hero Ledger Header Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = DeepRoyalBlue),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(DeepRoyalBlueDark, DeepRoyalBlue, DeepRoyalBlueLight)
                            )
                        )
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BrandLogoBadge(
                                size = 46.dp,
                                cornerRadius = 12.dp,
                                modifier = Modifier.testTag("dashboard_brand_logo")
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = workspaceName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = strings.tagline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldAccentLight
                                )
                                Spacer(Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = EmeraldAccentLight.copy(alpha = 0.22f)
                                ) {
                                    Text(
                                        text = "${strings.freeEditionBadge} • v${AppVersionManager.currentVersionName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        RoleBadge(role = userRole, strings = strings)
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = strings.currentBalance,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                text = BilingualStrings.formatBdt(financialSummary.currentBalancePaisa, language),
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        FilledTonalButton(
                            onClick = { onNavigate(AppRoute.PRINT_CENTER) },
                            modifier = Modifier.testTag("dashboard_print_shortcut")
                        ) {
                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.printCenter)
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SyncStatusChip(
                            isOnline = isOnline,
                            draftCount = draftCount,
                            conflictCount = conflicts.size,
                            strings = strings,
                            onClick = onSyncDrafts
                        )
                        if (draftCount > 0 && isOnline && conflicts.isEmpty()) {
                            FilledTonalButton(onClick = onSyncDrafts) {
                                Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.syncNow)
                            }
                        }
                    }
                }
            }
        }

        // Sync Conflict Banner if any
        if (conflicts.isNotEmpty()) {
            item {
                val conflict = conflicts.first()
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    border = BorderStroke(1.dp, MutedGold)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "${strings.resolveConflict}: ${conflict.draft.title}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onResolveConflictLocal(conflict) }) {
                                Text(strings.keepLocal)
                            }
                            FilledTonalButton(onClick = { onResolveConflictCloud(conflict) }) {
                                Text(strings.keepCloud)
                            }
                        }
                    }
                }
            }
        }

        // 4 KPI Cards (2x2 Grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatSummaryCard(
                        title = strings.totalNotes,
                        value = BilingualStrings.formatNumber(notes.size, language),
                        icon = Icons.Filled.MenuBook,
                        accentColor = DeepForestGreen,
                        onClick = { onNavigate(AppRoute.NOTEBOOK) },
                        modifier = Modifier.weight(1f)
                    )
                    StatSummaryCard(
                        title = strings.totalMeetings,
                        value = BilingualStrings.formatNumber(meetings.size, language),
                        icon = Icons.Filled.Groups,
                        accentColor = MutedGold,
                        onClick = { onNavigate(AppRoute.MEETINGS) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatSummaryCard(
                        title = strings.archivedDocs,
                        value = BilingualStrings.formatNumber(documents.size, language),
                        icon = Icons.Filled.FolderOpen,
                        accentColor = DeepForestGreenLight,
                        onClick = { onNavigate(AppRoute.ARCHIVE) },
                        modifier = Modifier.weight(1f)
                    )
                    StatSummaryCard(
                        title = strings.totalTransactions,
                        value = BilingualStrings.formatNumber(transactions.size, language),
                        icon = Icons.Filled.AccountBalanceWallet,
                        accentColor = StatusIncome,
                        onClick = { onNavigate(AppRoute.FINANCE) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Financial Overview Widget
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionTitleRow(
                        title = if (language == AppLanguage.BENGALI) "আর্থিক সারসংক্ষেপ (BDT ৳)" else "Financial Overview (BDT ৳)",
                        actionLabel = strings.finance,
                        onActionClick = { onNavigate(AppRoute.FINANCE) }
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(strings.monthlyIncome, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                BilingualStrings.formatBdt(financialSummary.totalIncomePaisa, language),
                                style = MaterialTheme.typography.titleMedium,
                                color = StatusIncome,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(strings.monthlyExpense, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                BilingualStrings.formatBdt(financialSummary.totalExpensePaisa, language),
                                style = MaterialTheme.typography.titleMedium,
                                color = StatusExpense,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val totalFlow = (financialSummary.totalIncomePaisa + financialSummary.totalExpensePaisa).coerceAtLeast(1L)
                    val incomeRatio = (financialSummary.totalIncomePaisa.toFloat() / totalFlow.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { incomeRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = StatusIncome,
                        trackColor = StatusExpense.copy(alpha = 0.35f)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${strings.openingBalance}: ${BilingualStrings.formatBdt(financialSummary.openingBalancePaisa, language)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Quick-Access Module Grid
        item {
            SectionTitleRow(title = strings.quickAccess)
            Spacer(Modifier.height(8.dp))
            val quickItems = listOf(
                Triple(strings.notebook, Icons.Filled.MenuBook, AppRoute.NOTEBOOK),
                Triple(strings.meetings, Icons.Filled.Groups, AppRoute.MEETINGS),
                Triple(strings.activities, Icons.Filled.CalendarMonth, AppRoute.ACTIVITIES),
                Triple(strings.finance, Icons.Filled.AccountBalanceWallet, AppRoute.FINANCE),
                Triple(strings.libraryInventory, Icons.Filled.LibraryBooks, AppRoute.LIBRARY_INVENTORY),
                Triple(strings.decisions, Icons.Filled.Gavel, AppRoute.DECISIONS),
                Triple(strings.tasks, Icons.AutoMirrored.Filled.Assignment, AppRoute.TASKS),
                Triple(strings.archive, Icons.Filled.FolderOpen, AppRoute.ARCHIVE),
                Triple(strings.docScanner, Icons.Filled.CameraAlt, AppRoute.DOC_SCANNER),
                Triple(strings.pdfViewer, Icons.Filled.PictureAsPdf, AppRoute.PDF_VIEWER),
                Triple(strings.qrVerify, Icons.Filled.QrCode2, AppRoute.QR_VERIFY),
                Triple(strings.globalSearch, Icons.Filled.Search, AppRoute.GLOBAL_SEARCH),
                Triple(strings.reports, Icons.Filled.Assessment, AppRoute.REPORTS),
                Triple(strings.reportWizard, Icons.Filled.EditNote, AppRoute.REPORT_WIZARD),
                Triple(strings.columnEngine, Icons.Filled.TableChart, AppRoute.COLUMN_ENGINE),
                Triple(strings.consolidation, Icons.Filled.Hub, AppRoute.CONSOLIDATION),
                Triple(strings.registerBuilder, Icons.Filled.Build, AppRoute.REGISTER_BUILDER),
                Triple(strings.reportDesigner, Icons.Filled.DesignServices, AppRoute.REPORT_DESIGNER),
                Triple(strings.reportCalendar, Icons.Filled.EventNote, AppRoute.REPORT_CALENDAR),
                Triple(strings.reportComparison, Icons.Filled.CompareArrows, AppRoute.REPORT_COMPARISON),
                Triple(strings.workspaceManager, Icons.Filled.Business, AppRoute.WORKSPACE_MANAGER),
                Triple(strings.backupCenter, Icons.Filled.Backup, AppRoute.BACKUP_CENTER),
                Triple(strings.printCenter, Icons.Filled.Print, AppRoute.PRINT_CENTER),
                Triple(strings.designCenter, Icons.Filled.Palette, AppRoute.DESIGN_CENTER),
                Triple(strings.templateLibrary, Icons.Filled.LibraryBooks, AppRoute.TEMPLATE_LIBRARY),
                Triple(strings.smartAiAssistant, Icons.Filled.Psychology, AppRoute.AI_ASSISTANT),
                Triple(strings.certificateCenter, Icons.Filled.WorkspacePremium, AppRoute.CERTIFICATES),
                Triple(strings.aiStudio, Icons.Filled.AutoAwesome, AppRoute.AI_STUDIO)
            ) + if (userRole.isAdminOrSuper()) {
                listOf(Triple(strings.systemAdmin, Icons.Filled.AdminPanelSettings, AppRoute.SYSTEM_ADMIN))
            } else {
                emptyList()
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                quickItems.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { (label, icon, route) ->
                            QuickAccessTile(
                                label = label,
                                icon = icon,
                                onClick = { onNavigate(route) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // Quick Notes Widget
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionTitleRow(
                        title = strings.quickNotes,
                        actionLabel = strings.notebook,
                        onActionClick = { onNavigate(AppRoute.NOTEBOOK) }
                    )
                    Spacer(Modifier.height(8.dp))
                    if (notes.isEmpty()) {
                        Text(strings.emptyStateTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        notes.take(3).forEachIndexed { idx, note ->
                            if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigate(AppRoute.NOTEBOOK) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(note.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${note.category} • ${BilingualStrings.formatDateDisplay(note.dateLabel, language)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Meetings & Upcoming Deadlines
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionTitleRow(
                        title = strings.recentMeetings,
                        actionLabel = strings.meetings,
                        onActionClick = { onNavigate(AppRoute.MEETINGS) }
                    )
                    Spacer(Modifier.height(8.dp))
                    if (meetings.isEmpty()) {
                        Text(strings.emptyStateTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        meetings.take(3).forEachIndexed { idx, mtg ->
                            if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigate(AppRoute.MEETINGS) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.EventNote, contentDescription = null, tint = MutedGold, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${mtg.refNumber} • ${mtg.title}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${BilingualStrings.formatDateDisplay(mtg.meetingDate, language)} • ${mtg.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Upcoming Deadlines & Recent Activity
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionTitleRow(
                        title = strings.upcomingDeadlines,
                        actionLabel = strings.tasks,
                        onActionClick = { onNavigate(AppRoute.TASKS) }
                    )
                    Spacer(Modifier.height(8.dp))
                    if (pendingDeadlines.isEmpty()) {
                        Text(strings.emptyStateTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        pendingDeadlines.forEachIndexed { idx, d ->
                            if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(d.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${d.responsibleRole} • ${d.deadline.ifBlank { d.decisionDate }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        d.status,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (activities.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        SectionTitleRow(
                            title = strings.recentActivity,
                            actionLabel = strings.activities,
                            onActionClick = { onNavigate(AppRoute.ACTIVITIES) }
                        )
                        Spacer(Modifier.height(6.dp))
                        activities.take(3).forEach { act ->
                            Text(
                                text = "• ${act.title} (${BilingualStrings.formatDateDisplay(act.activityDate, language)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        // Build Version & Cross-Platform Status Footer
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (language == AppLanguage.BENGALI) {
                            "ই-রেজিস্টার (E-Register) • v${AppVersionManager.currentVersionName} (বিল্ড ${AppVersionManager.currentBuildNumber})"
                        } else {
                            "E-Register • v${AppVersionManager.currentVersionName} (Build ${AppVersionManager.currentBuildNumber})"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (language == AppLanguage.BENGALI) "ফ্রি এডিশন" else "Free Edition",
                        style = MaterialTheme.typography.labelSmall,
                        color = DeepRoyalBlue,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickAccessTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("quick_tile_$label"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun DashboardSearchResultsCard(
    language: AppLanguage,
    strings: AppStrings,
    searchState: DashboardSearchUiState,
    onRetry: () -> Unit,
    onResultClick: (DashboardSearchResult) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_search_results_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.dashboardSearchResultsTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (searchState is DashboardSearchUiState.Success) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = BilingualStrings.formatNumber(searchState.results.size, language),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            when (searchState) {
                is DashboardSearchUiState.Idle,
                is DashboardSearchUiState.Loading -> {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }

                is DashboardSearchUiState.Error -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = searchState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onRetry,
                            modifier = Modifier.testTag("dashboard_search_retry")
                        ) {
                            Text(strings.dashboardSearchRetry)
                        }
                    }
                }

                is DashboardSearchUiState.Success -> {
                    if (searchState.results.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SearchOff,
                                contentDescription = strings.dashboardSearchEmpty,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = strings.dashboardSearchEmpty,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        searchState.results.take(15).forEachIndexed { index, item ->
                            if (index > 0) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onResultClick(item) }
                                    .padding(horizontal = 6.dp, vertical = 8.dp)
                                    .testTag("dashboard_search_result_${item.collection}_${item.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = item.kind.icon(),
                                        contentDescription = item.kind.label(strings),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val meta = buildString {
                                        if (item.category.isNotBlank()) append(item.category)
                                        if (item.subtitle.isNotBlank()) {
                                            if (isNotEmpty()) append(" • ")
                                            append(BilingualStrings.formatDateDisplay(item.subtitle, language))
                                        }
                                    }
                                    if (meta.isNotEmpty()) {
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = item.kind.label(strings),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun DashboardSearchResult.toRoute(): AppRoute = when (kind) {
    DashboardSearchKind.NOTEBOOK -> AppRoute.NOTEBOOK
    DashboardSearchKind.MEETING -> AppRoute.MEETINGS
    DashboardSearchKind.ACTIVITY -> AppRoute.ACTIVITIES
    DashboardSearchKind.FINANCE -> AppRoute.FINANCE
    DashboardSearchKind.DECISION -> AppRoute.DECISIONS
    DashboardSearchKind.TASK -> AppRoute.TASKS
    DashboardSearchKind.DOCUMENT -> AppRoute.ARCHIVE
    DashboardSearchKind.DESIGN -> AppRoute.DESIGN_CENTER
    DashboardSearchKind.TEMPLATE -> AppRoute.TEMPLATE_LIBRARY
    DashboardSearchKind.ADMIN_REPORT -> AppRoute.REPORTS
    DashboardSearchKind.ADMIN_WORKSPACE -> AppRoute.CONSOLIDATION
    DashboardSearchKind.CUSTOM_REGISTER -> AppRoute.REGISTER_BUILDER
    DashboardSearchKind.REPORT_DESIGN -> AppRoute.REPORT_DESIGNER
    DashboardSearchKind.LIBRARY -> AppRoute.LIBRARY_INVENTORY
}

private fun DashboardSearchKind.icon(): ImageVector = when (this) {
    DashboardSearchKind.NOTEBOOK -> Icons.Filled.MenuBook
    DashboardSearchKind.MEETING -> Icons.Filled.Groups
    DashboardSearchKind.ACTIVITY -> Icons.Filled.CalendarMonth
    DashboardSearchKind.FINANCE -> Icons.Filled.AccountBalanceWallet
    DashboardSearchKind.DECISION -> Icons.Filled.Gavel
    DashboardSearchKind.TASK -> Icons.AutoMirrored.Filled.Assignment
    DashboardSearchKind.DOCUMENT -> Icons.Filled.FolderOpen
    DashboardSearchKind.DESIGN -> Icons.Filled.Palette
    DashboardSearchKind.TEMPLATE -> Icons.Filled.LibraryBooks
    DashboardSearchKind.ADMIN_REPORT -> Icons.Filled.Assessment
    DashboardSearchKind.ADMIN_WORKSPACE -> Icons.Filled.Assessment
    DashboardSearchKind.CUSTOM_REGISTER -> Icons.Filled.Build
    DashboardSearchKind.REPORT_DESIGN -> Icons.Filled.DesignServices
    DashboardSearchKind.LIBRARY -> Icons.Filled.LibraryBooks
}

private fun DashboardSearchKind.label(strings: AppStrings): String = when (this) {
    DashboardSearchKind.NOTEBOOK -> strings.notebook
    DashboardSearchKind.MEETING -> strings.meetings
    DashboardSearchKind.ACTIVITY -> strings.activities
    DashboardSearchKind.FINANCE -> strings.finance
    DashboardSearchKind.DECISION -> strings.decisions
    DashboardSearchKind.TASK -> strings.tasks
    DashboardSearchKind.DOCUMENT -> strings.archive
    DashboardSearchKind.DESIGN -> strings.designCenter
    DashboardSearchKind.TEMPLATE -> strings.templateLibrary
    DashboardSearchKind.ADMIN_REPORT -> strings.reports
    DashboardSearchKind.ADMIN_WORKSPACE -> strings.consolidation
    DashboardSearchKind.CUSTOM_REGISTER -> strings.registerBuilder
    DashboardSearchKind.REPORT_DESIGN -> strings.reportDesigner
    DashboardSearchKind.LIBRARY -> strings.libraryInventory
}
