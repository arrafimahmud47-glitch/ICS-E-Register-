package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.model.AdminReport
import com.example.data.model.AdminWorkspace
import com.example.data.model.AdvancedSearchEngine
import com.example.data.model.AdvancedSearchFilter
import com.example.data.model.AdvancedSearchHit
import com.example.data.model.AppLanguage
import com.example.data.model.ArchiveDocument
import com.example.data.model.DocumentCategory
import com.example.data.model.SearchHitModule
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.MutedGold

@Composable
fun GlobalSearchScreen(
    language: AppLanguage,
    filter: AdvancedSearchFilter,
    results: List<AdvancedSearchHit>,
    workspaces: List<AdminWorkspace>,
    documents: List<ArchiveDocument>,
    reports: List<AdminReport>,
    onUpdateFilter: (AdvancedSearchFilter) -> Unit,
    onNavigateHit: (AdvancedSearchHit) -> Unit,
    onOpenGoogleSearch: (String) -> Unit = {}
) {
    val bn = language == AppLanguage.BENGALI
    var showFilters by remember { mutableStateOf(false) }

    val suggestions = remember(documents, reports, language) {
        AdvancedSearchEngine.suggestionsFor(documents, reports, language)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("global_search_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = filter.query,
                onValueChange = { onUpdateFilter(filter.copy(query = it)) },
                placeholder = {
                    Text(
                        if (bn) "প্রতিবেদন, নথি, রেজিস্টার, সভা বা রেফারেন্স খুঁজুন..."
                        else "Search reports, documents, registers, meetings, or references..."
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    Row {
                        IconButton(onClick = { showFilters = !showFilters }) {
                            Icon(Icons.Filled.FilterList, contentDescription = "Toggle Filters")
                        }
                        if (filter.query.isNotBlank()) {
                            IconButton(onClick = { onUpdateFilter(filter.copy(query = "")) }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear")
                            }
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("global_search_input")
            )
        }

        // Suggestions Strip
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestions.forEach { sug ->
                    FilterChip(
                        selected = filter.query.equals(sug, ignoreCase = true),
                        onClick = { onUpdateFilter(filter.copy(query = sug)) },
                        label = { Text(sug, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onOpenGoogleSearch(filter.query.trim()) },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("global_to_google_search_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (bn) {
                            if (filter.query.isNotBlank()) "Google Search-এ '${filter.query.take(24)}' খুঁজুন"
                            else "Google সার্চ-গ্রাউন্ডেড রিসার্চ খুলুন"
                        } else {
                            if (filter.query.isNotBlank()) "Search Google for '${filter.query.take(24)}'"
                            else "Open Google Search Grounded Research"
                        }
                    )
                }
            }
        }

        // 7-Dimension Filter Panel (Date, Month, Year, Category, Workspace, Language, Approval Status)
        if (showFilters) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (bn) "উন্নত ফিল্টার (৭টি মাধ্যম)" else "Advanced Filters", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = filter.exactDate,
                                onValueChange = { onUpdateFilter(filter.copy(exactDate = it)) },
                                label = { Text(if (bn) "তারিখ (YYYY-MM-DD)" else "Date (YYYY-MM-DD)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = filter.month,
                                onValueChange = { onUpdateFilter(filter.copy(month = it)) },
                                label = { Text(if (bn) "মাস (MM)" else "Month (YYYY-MM)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = filter.year,
                                onValueChange = { onUpdateFilter(filter.copy(year = it)) },
                                label = { Text(if (bn) "বছর" else "Year") },
                                singleLine = true,
                                modifier = Modifier.weight(0.8f)
                            )
                        }
                        Text(if (bn) "বিভাগ" else "Category", style = MaterialTheme.typography.labelSmall)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = filter.category.isBlank(),
                                onClick = { onUpdateFilter(filter.copy(category = "")) },
                                label = { Text(if (bn) "সব" else "All") }
                            )
                            DocumentCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = filter.category == cat.key,
                                    onClick = { onUpdateFilter(filter.copy(category = cat.key)) },
                                    label = { Text(cat.label(language), style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Text(if (bn) "ওয়ার্কস্পেস / ভাষা / অনুমোদন" else "Workspace / Language / Status", style = MaterialTheme.typography.labelSmall)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = filter.workspaceId.isBlank(),
                                onClick = { onUpdateFilter(filter.copy(workspaceId = "")) },
                                label = { Text(if (bn) "সব ওয়ার্কস্পেস" else "All Workspaces") }
                            )
                            workspaces.filter { !it.archived && it.active }.forEach { ws ->
                                FilterChip(
                                    selected = filter.workspaceId == ws.id,
                                    onClick = { onUpdateFilter(filter.copy(workspaceId = ws.id)) },
                                    label = { Text(ws.name) }
                                )
                            }
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("", "bn", "en", "bilingual").forEach { lc ->
                                FilterChip(
                                    selected = filter.languageCode == lc,
                                    onClick = { onUpdateFilter(filter.copy(languageCode = lc)) },
                                    label = { Text(if (lc.isBlank()) (if (bn) "সব ভাষা" else "All Langs") else lc.uppercase()) }
                                )
                            }
                            listOf("", "DRAFT", "SUBMITTED", "APPROVED", "ARCHIVED").forEach { st ->
                                FilterChip(
                                    selected = filter.approvalStatus == st,
                                    onClick = { onUpdateFilter(filter.copy(approvalStatus = st)) },
                                    label = { Text(if (st.isBlank()) (if (bn) "সব অবস্থা" else "All Status") else st) }
                                )
                            }
                        }
                        OutlinedButton(onClick = { onUpdateFilter(AdvancedSearchFilter()) }) {
                            Text(if (bn) "ফিল্টার রিসেট করুন" else "Reset All Filters")
                        }
                    }
                }
            }
        }

        if (results.isEmpty()) {
            item {
                EmptyRegisterState(
                    title = if (bn) "অনুমোদিত কোনো ফলাফল পাওয়া যায়নি" else "No Authorized Matching Records",
                    hint = if (bn) "সার্চ শব্দ পরিবর্তন করুন বা উপরের সাজেশন চিপে চাপ দিন।" else "Try another keyword, date, or tap a suggested chip above.",
                    icon = Icons.Filled.SearchOff
                )
            }
        } else {
            item {
                Text(
                    text = if (bn) "মোট ${results.size}টি অনুমোদিত ফলাফল" else "${results.size} authorized matches",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(results.take(80), key = { "${it.module.name}_${it.id}" }) { hit ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth().clickable { onNavigateHit(hit) }
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(6.dp), color = DeepForestGreen.copy(alpha = 0.14f)) {
                                Text(
                                    text = hit.module.label(language),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DeepForestGreen,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Surface(shape = RoundedCornerShape(6.dp), color = MutedGold.copy(alpha = 0.25f)) {
                                Text(
                                    text = hit.approvalStatus,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(hit.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (hit.description.isNotBlank()) {
                            Text(hit.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "${hit.refNumber.ifBlank { "-" }} • ${hit.category} • ${hit.dateLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

fun SearchHitModule.toAppRoute(): AppRoute = when (this) {
    SearchHitModule.DOCUMENT -> AppRoute.ARCHIVE
    SearchHitModule.ADMIN_REPORT -> AppRoute.REPORTS
    SearchHitModule.CUSTOM_REGISTER -> AppRoute.REGISTER_BUILDER
    SearchHitModule.MEETING -> AppRoute.MEETINGS
    SearchHitModule.FINANCE -> AppRoute.FINANCE
    SearchHitModule.NOTEBOOK -> AppRoute.NOTEBOOK
    SearchHitModule.ACTIVITY -> AppRoute.ACTIVITIES
    SearchHitModule.DECISION -> AppRoute.DECISIONS
    SearchHitModule.LIBRARY -> AppRoute.LIBRARY_INVENTORY
}
