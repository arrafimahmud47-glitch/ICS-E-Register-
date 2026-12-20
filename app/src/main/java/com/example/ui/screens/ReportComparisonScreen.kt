package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ActivityRecord
import com.example.data.model.AdminReport
import com.example.data.model.AdminWorkspace
import com.example.data.model.AppLanguage
import com.example.data.model.ArchiveDocument
import com.example.data.model.FinancialTransaction
import com.example.data.model.MeetingRecord
import com.example.data.model.Phase5Calculations
import com.example.data.model.ReportCalculations
import com.example.data.model.ReportingPeriodType
import com.example.export.RegisterExportManager
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.BilingualStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.MutedGold
import com.example.ui.theme.StatusExpense
import com.example.ui.theme.StatusIncome
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun ReportComparisonScreen(
    workspaces: List<AdminWorkspace>,
    reports: List<AdminReport>,
    transactions: List<FinancialTransaction>,
    meetings: List<MeetingRecord>,
    activities: List<ActivityRecord>,
    documents: List<ArchiveDocument>,
    language: AppLanguage,
    strings: AppStrings,
    onExportComparisonCsv: (String) -> Unit
) {
    val bn = language == AppLanguage.BENGALI
    val nowCal = remember { Calendar.getInstance(Locale.US) }
    val prevCal = remember { Calendar.getInstance(Locale.US).apply { add(Calendar.MONTH, -1) } }
    val currMonthLabel = remember { SimpleDateFormat("yyyy-MM", Locale.US).format(nowCal.time) }
    val prevMonthLabel = remember { SimpleDateFormat("yyyy-MM", Locale.US).format(prevCal.time) }
    val currYear = remember { nowCal.get(Calendar.YEAR).toString() }

    var periodType by rememberSaveable { mutableStateOf(ReportingPeriodType.MONTHLY) }
    var selectedWorkspaceId by rememberSaveable { mutableStateOf("ALL") }
    var periodALabel by rememberSaveable { mutableStateOf(prevMonthLabel) }
    var periodBLabel by rememberSaveable { mutableStateOf(currMonthLabel) }
    var customStartA by rememberSaveable { mutableStateOf("$currYear-10-01") }
    var customEndA by rememberSaveable { mutableStateOf("$currYear-10-31") }
    var customStartB by rememberSaveable { mutableStateOf("$currYear-11-01") }
    var customEndB by rememberSaveable { mutableStateOf("$currYear-11-30") }

    val comparison = remember(
        reports, transactions, meetings, activities, documents,
        periodType, periodALabel, periodBLabel, selectedWorkspaceId,
        customStartA, customEndA, customStartB, customEndB
    ) {
        Phase5Calculations.compareReportPeriods(
            reports = reports,
            transactions = transactions,
            meetings = meetings,
            activities = activities,
            documents = documents,
            periodType = periodType,
            periodALabel = periodALabel,
            periodBLabel = periodBLabel,
            workspaceFilterId = selectedWorkspaceId,
            customStartA = customStartA,
            customEndA = customEndA,
            customStartB = customStartB,
            customEndB = customEndB
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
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
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.CompareArrows, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (bn) "তুলনামূলক প্রতিবেদন বিশ্লেষণ" else "Comparative Operational Analytics",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (bn) {
                                            "দুটি সময়কালের আর্থিক, সভা, কার্যক্রম ও নথির সমষ্টিগত তুলনা (কোনো ব্যক্তিগত মূল্যায়ন ছাড়া)।"
                                        } else {
                                            "Aggregate comparison across income, expenditure, meetings, activities & documents (no personal scores)."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    onExportComparisonCsv(RegisterExportManager.buildComparisonCsv(comparison, language))
                                },
                                modifier = Modifier.testTag("comparison_export_csv_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = "Export CSV", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("CSV")
                            }
                        }

                        // Comparison Period Granularity
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                ReportingPeriodType.MONTHLY,
                                ReportingPeriodType.QUARTERLY,
                                ReportingPeriodType.HALF_YEARLY,
                                ReportingPeriodType.ANNUAL,
                                ReportingPeriodType.CUSTOM
                            ).forEach { pt ->
                                FilterChip(
                                    selected = periodType == pt,
                                    onClick = {
                                        periodType = pt
                                        when (pt) {
                                            ReportingPeriodType.MONTHLY -> {
                                                periodALabel = prevMonthLabel
                                                periodBLabel = currMonthLabel
                                            }
                                            ReportingPeriodType.QUARTERLY -> {
                                                periodALabel = "$currYear-Q3"
                                                periodBLabel = "$currYear-Q4"
                                            }
                                            ReportingPeriodType.HALF_YEARLY -> {
                                                periodALabel = "$currYear-H1"
                                                periodBLabel = "$currYear-H2"
                                            }
                                            ReportingPeriodType.ANNUAL -> {
                                                val prevYr = (currYear.toIntOrNull()?.minus(1)) ?: 2025
                                                periodALabel = prevYr.toString()
                                                periodBLabel = currYear
                                            }
                                            else -> {}
                                        }
                                    },
                                    label = { Text(pt.label(language)) },
                                    modifier = Modifier.testTag("compare_type_${pt.name}")
                                )
                            }
                        }

                        // Workspace Scope
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedWorkspaceId == "ALL",
                                onClick = { selectedWorkspaceId = "ALL" },
                                label = { Text(if (bn) "সব ওয়ার্কস্পেস" else "All Workspaces") }
                            )
                            workspaces.filter { !it.archived }.forEach { ws ->
                                FilterChip(
                                    selected = selectedWorkspaceId == ws.id,
                                    onClick = { selectedWorkspaceId = ws.id },
                                    label = { Text(ws.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }

                        if (periodType == ReportingPeriodType.CUSTOM) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = customStartA,
                                    onValueChange = { customStartA = it.take(10) },
                                    label = { Text(if (bn) "সময়কাল-ক শুরু" else "Period A Start") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = customEndA,
                                    onValueChange = { customEndA = it.take(10) },
                                    label = { Text(if (bn) "সময়কাল-ক শেষ" else "Period A End") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = customStartB,
                                    onValueChange = { customStartB = it.take(10) },
                                    label = { Text(if (bn) "সময়কাল-খ শুরু" else "Period B Start") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = customEndB,
                                    onValueChange = { customEndB = it.take(10) },
                                    label = { Text(if (bn) "সময়কাল-খ শেষ" else "Period B End") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = periodALabel,
                                    onValueChange = { periodALabel = it },
                                    label = { Text(if (bn) "তুলনামূলক সময়কাল ১ (বেস)" else "Period A (Baseline)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("compare_period_a_input")
                                )
                                OutlinedTextField(
                                    value = periodBLabel,
                                    onValueChange = { periodBLabel = it },
                                    label = { Text(if (bn) "তুলনামূলক সময়কাল ২ (বর্তমান)" else "Period B (Current)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("compare_period_b_input")
                                )
                            }
                        }
                    }
                }
            }

            // Grouped Bar Chart Card
            item {
                ComparisonChartCard(
                    periodALabel = comparison.periodALabel,
                    periodBLabel = comparison.periodBLabel,
                    metrics = comparison.metrics,
                    language = language
                )
            }

            // Detailed Metric Table Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (bn) "বিস্তারিত সূচক সারণী" else "Detailed Metrics Comparison",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                if (bn) "সূচক" else "Metric",
                                modifier = Modifier.weight(1.4f),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                comparison.periodALabel,
                                modifier = Modifier.weight(0.9f),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                comparison.periodBLabel,
                                modifier = Modifier.weight(0.9f),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (bn) "পরিবর্তন" else "Change",
                                modifier = Modifier.weight(0.8f),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        HorizontalDivider()

                        comparison.metrics.forEach { row ->
                            val fmtA = when {
                                row.isCurrencyPaisa -> BilingualStrings.formatBdt(row.periodAValue.toLong(), language)
                                row.isPercent -> String.format(Locale.US, "%.1f%%", row.periodAValue)
                                else -> BilingualStrings.formatNumber(row.periodAValue.toInt(), language)
                            }
                            val fmtB = when {
                                row.isCurrencyPaisa -> BilingualStrings.formatBdt(row.periodBValue.toLong(), language)
                                row.isPercent -> String.format(Locale.US, "%.1f%%", row.periodBValue)
                                else -> BilingualStrings.formatNumber(row.periodBValue.toInt(), language)
                            }
                            val pctText = ReportCalculations.formatPercentOrNa(row.percentageChange, language)
                            val deltaColor = when {
                                row.percentageChange == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                row.percentageChange!! >= 0.0 -> StatusIncome
                                else -> StatusExpense
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    row.label(language),
                                    modifier = Modifier.weight(1.4f),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(fmtA, modifier = Modifier.weight(0.9f), style = MaterialTheme.typography.bodySmall)
                                Text(fmtB, modifier = Modifier.weight(0.9f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Surface(
                                    modifier = Modifier.weight(0.8f),
                                    shape = RoundedCornerShape(6.dp),
                                    color = deltaColor.copy(alpha = 0.13f)
                                ) {
                                    Text(
                                        text = pctText,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = deltaColor,
                                        maxLines = 1
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        }

                        Text(
                            text = if (bn) {
                                "বিঃদ্রঃ এখানে শুধুমাত্র প্রাতিষ্ঠানিক আর্থিক, সভা, কার্যক্রম ও নথির সমষ্টিগত পরিসংখ্যান প্রদর্শিত হয়; কোনো ব্যক্তিগত আদর্শিক বা আচরণগত স্কোর তৈরি করা হয় না।"
                            } else {
                                "Note: Shows aggregate operational statistics only. No individual political, religious, or behavioral scoring is generated."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparisonChartCard(
    periodALabel: String,
    periodBLabel: String,
    metrics: List<com.example.data.model.ComparisonMetricRow>,
    language: AppLanguage
) {
    val bn = language == AppLanguage.BENGALI
    val colorA = MutedGold
    val colorB = DeepForestGreen

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (bn) "ভিজ্যুয়াল তুলনা চার্ট" else "Visual Comparison Chart",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(colorA, RoundedCornerShape(2.dp)))
                        Spacer(Modifier.width(4.dp))
                        Text(periodALabel, style = MaterialTheme.typography.labelSmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(colorB, RoundedCornerShape(2.dp)))
                        Spacer(Modifier.width(4.dp))
                        Text(periodBLabel, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .testTag("comparison_bar_chart")
            ) {
                if (metrics.isEmpty()) return@Canvas
                val slotWidth = size.width / metrics.size.coerceAtLeast(1)
                val barW = (slotWidth * 0.28f).coerceAtLeast(12f)
                val maxH = size.height - 20f

                // Baseline
                drawLine(
                    color = Color.Gray.copy(alpha = 0.35f),
                    start = Offset(0f, maxH),
                    end = Offset(size.width, maxH),
                    strokeWidth = 2f
                )

                metrics.forEachIndexed { idx, row ->
                    val localMax = maxOf(row.periodAValue, row.periodBValue, 1.0)
                    val hA = ((row.periodAValue / localMax) * (maxH * 0.85)).toFloat().coerceAtLeast(4f)
                    val hB = ((row.periodBValue / localMax) * (maxH * 0.85)).toFloat().coerceAtLeast(4f)
                    val centerX = idx * slotWidth + slotWidth / 2f

                    drawRoundRect(
                        color = colorA,
                        topLeft = Offset(centerX - barW - 3f, maxH - hA),
                        size = Size(barW, hA),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = colorB,
                        topLeft = Offset(centerX + 3f, maxH - hB),
                        size = Size(barW, hB),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                metrics.forEach { row ->
                    Text(
                        text = row.key.replaceFirstChar { it.uppercase() },
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
