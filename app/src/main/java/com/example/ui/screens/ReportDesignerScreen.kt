package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminReport
import com.example.data.model.AdminReportLevel
import com.example.data.model.AdminWorkspace
import com.example.data.model.AppLanguage
import com.example.data.model.CustomReportDesign
import com.example.data.model.ReportCalculations
import com.example.data.model.ReportPrintLayoutStyle
import com.example.data.model.ReportSectionKey
import com.example.data.model.ReportingPeriodType
import com.example.data.model.UserRole
import com.example.export.RegisterExportManager
import com.example.print.PageOrientationOption
import com.example.print.PaperSizeOption
import com.example.print.PrintSpec
import com.example.print.PrintTemplateType
import com.example.print.RegisterPrintManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReportDesignerScreen(
    language: AppLanguage,
    userRole: UserRole,
    savedDesigns: List<CustomReportDesign>,
    workspaces: List<AdminWorkspace>,
    adminReports: List<AdminReport>,
    initialDesign: CustomReportDesign? = null,
    onSaveDesign: (CustomReportDesign) -> Unit,
    onDeleteDesign: (String) -> Unit,
    onBannerMessage: (String) -> Unit
) {
    val bn = language == AppLanguage.BENGALI
    val canEdit = userRole.canEdit()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    var design by remember(initialDesign) {
        mutableStateOf(
            initialDesign ?: CustomReportDesign(
                periodLabel = todayIso.take(7),
                startDate = "${todayIso.take(7)}-01",
                endDate = todayIso,
                workspaceId = workspaces.firstOrNull()?.id ?: "default"
            )
        )
    }

    var liveReportData by remember {
        mutableStateOf(
            adminReports.firstOrNull() ?: AdminReport(
                workspaceName = workspaces.firstOrNull()?.name ?: "E-Register Central",
                periodLabel = todayIso.take(7),
                startDate = "${todayIso.take(7)}-01",
                endDate = todayIso,
                title = design.title,
                refNumber = "FORM-01",
                meetingsCount = 4L,
                totalAggregateAttendance = 46L,
                activitiesTarget = 10L,
                activitiesCompleted = 8L,
                eduSessionsCount = 6L,
                eduTarget = 8L,
                eduAchieved = 7L,
                publicationsDistributed = 95L,
                booksAvailable = 250L,
                booksIssued = 38L,
                openingBalancePaisa = 250_000L
            )
        )
    }

    var monochromeMode by remember { mutableStateOf(false) }
    var previewTrigger by remember { mutableIntStateOf(0) }
    var previewLoading by remember { mutableStateOf(false) }
    var previewPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var previewError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(design, liveReportData, language, monochromeMode, previewTrigger) {
        previewLoading = true
        previewError = null
        val rendered = withContext(Dispatchers.IO) {
            runCatching {
                val file = RegisterPrintManager.buildReportDesignPdf(
                    context = context,
                    design = design,
                    sourceReport = liveReportData,
                    language = language,
                    printOnlyMonochrome = monochromeMode
                )
                RegisterPrintManager.renderPreviewPages(file)
            }
        }
        rendered.fold(
            onSuccess = { previewPages = it },
            onFailure = { previewError = it.localizedMessage ?: "Preview error" }
        )
        previewLoading = false
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    val file = RegisterPrintManager.buildReportDesignPdf(
                        context = context,
                        design = design,
                        sourceReport = liveReportData,
                        language = language,
                        printOnlyMonochrome = monochromeMode
                    )
                    RegisterPrintManager.copyPdfToUri(context, file, uri)
                }
                onBannerMessage(
                    res.fold(
                        onSuccess = { if (bn) "রিপোর্ট PDF ডাউনলোড সম্পন্ন" else "Report PDF downloaded" },
                        onFailure = { it.localizedMessage ?: "PDF failed" }
                    )
                )
            }
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    val (headers, rows) = RegisterExportManager.buildAdminReportTable(liveReportData, language)
                    val csv = RegisterExportManager.exportCsvString(headers, rows, includeUtf8Bom = true)
                    RegisterExportManager.writeBytesToUri(context, uri, csv.toByteArray(StandardCharsets.UTF_8))
                }
                onBannerMessage(res.fold(onSuccess = { "CSV saved" }, onFailure = { it.localizedMessage ?: "CSV error" }))
            }
        }
    }

    val xlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    val (headers, rows) = RegisterExportManager.buildAdminReportTable(liveReportData, language)
                    val bytes = RegisterExportManager.buildXlsxBytes(design.title, headers, rows)
                    RegisterExportManager.writeBytesToUri(context, uri, bytes)
                }
                onBannerMessage(res.fold(onSuccess = { "Excel (.xlsx) saved" }, onFailure = { it.localizedMessage ?: "XLSX error" }))
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("report_designer_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live Interactive PDF Preview Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.testTag("report_designer_live_preview")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val (wPt, hPt) = design.resolvedDimensionsPt()
                        Text(
                            text = if (bn) "লাইভ প্রিন্ট প্রিভিউ (${previewPages.size} পৃষ্ঠা • ${wPt}x${hPt}pt)"
                            else "Live Print Preview (${previewPages.size} pages • ${wPt}x${hPt}pt)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(
                            onClick = { previewTrigger++ },
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh Preview")
                        }
                    }

                    if (previewLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    } else if (previewError != null) {
                        Text(previewError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    } else if (previewPages.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(previewPages) { bmp ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    tonalElevation = 2.dp
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Report Preview Page",
                                        modifier = Modifier
                                            .height(220.dp)
                                            .aspectRatio(bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat())
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { pdfLauncher.launch("${design.title.take(24).ifBlank { "report_design" }}.pdf") },
                            modifier = Modifier.testTag("designer_export_pdf_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (bn) "PDF ডাউনলোড" else "Export PDF")
                        }
                        FilledTonalButton(
                            onClick = {
                                scope.launch {
                                    val file = withContext(Dispatchers.IO) {
                                        RegisterPrintManager.buildReportDesignPdf(
                                            context = context,
                                            design = design,
                                            sourceReport = liveReportData,
                                            language = language,
                                            printOnlyMonochrome = monochromeMode
                                        )
                                    }
                                    val pSize = when (design.paperSize) {
                                        "A5" -> PaperSizeOption.A5
                                        "CUSTOM" -> PaperSizeOption.CUSTOM
                                        else -> PaperSizeOption.A4
                                    }
                                    val orient = if (design.orientation == "LANDSCAPE") PageOrientationOption.LANDSCAPE else PageOrientationOption.PORTRAIT
                                    RegisterPrintManager.printPdfFile(
                                        context,
                                        file,
                                        design.title.ifBlank { "Designed Report" },
                                        PrintSpec(
                                            template = PrintTemplateType.MONTHLY_REPORT,
                                            paperSize = pSize,
                                            orientation = orient,
                                            customWidthPt = design.customWidthPt.toInt(),
                                            customHeightPt = design.customHeightPt.toInt(),
                                            printOnlyMonochrome = monochromeMode
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.testTag("designer_print_button")
                        ) {
                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (bn) "প্রিন্ট" else "Print")
                        }
                        OutlinedButton(
                            onClick = { csvLauncher.launch("${design.title.take(24).ifBlank { "report" }}.csv") },
                            modifier = Modifier.testTag("designer_export_csv_button")
                        ) {
                            Icon(Icons.Filled.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV")
                        }
                        OutlinedButton(
                            onClick = { xlsxLauncher.launch("${design.title.take(24).ifBlank { "report" }}.xlsx") },
                            modifier = Modifier.testTag("designer_export_xlsx_button")
                        ) {
                            Icon(Icons.Filled.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("XLSX")
                        }
                    }
                }
            }
        }

        // 2. Layout Style & Paper Configuration
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (bn) "রিপোর্ট ডিজাইন ও ফর্ম লেআউট" else "Report Layout & Page Settings",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    // Style Selector (Two-Page Original Bengali Form vs Modern Premium vs Minimal)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReportPrintLayoutStyle.entries.forEach { st ->
                            FilterChip(
                                selected = design.styleEnum() == st,
                                onClick = {
                                    design = if (st == ReportPrintLayoutStyle.ORIGINAL_FORM) {
                                        design.copy(templateStyle = st.name, paperSize = "A4", orientation = "LANDSCAPE")
                                    } else {
                                        design.copy(templateStyle = st.name)
                                    }
                                },
                                label = { Text(st.label(language)) },
                                modifier = Modifier.testTag("designer_style_${st.name.lowercase()}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = design.title,
                        onValueChange = { design = design.copy(title = it) },
                        label = { Text(if (bn) "প্রতিবেদনের শিরোনাম" else "Report Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("designer_title_input")
                    )
                    OutlinedTextField(
                        value = design.subtitle,
                        onValueChange = { design = design.copy(subtitle = it) },
                        label = { Text(if (bn) "উপশিরোনাম" else "Subtitle") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Workspace Category & Period Auto-Bounds
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AdminReportLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = design.workspaceCategory == lvl.name,
                                onClick = {
                                    design = design.copy(workspaceCategory = lvl.name)
                                    liveReportData = liveReportData.copy(reportLevel = lvl.name)
                                },
                                label = { Text(lvl.label(language)) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReportingPeriodType.entries.forEach { pt ->
                            FilterChip(
                                selected = design.periodEnum() == pt,
                                onClick = {
                                    val bounds = ReportCalculations.calculatePeriodBounds(pt, todayIso)
                                    design = design.copy(
                                        periodType = pt.name,
                                        periodLabel = bounds.periodLabel,
                                        startDate = bounds.startDate,
                                        endDate = bounds.endDate
                                    )
                                    liveReportData = liveReportData.copy(
                                        periodType = pt.name,
                                        periodLabel = bounds.periodLabel,
                                        startDate = bounds.startDate,
                                        endDate = bounds.endDate
                                    )
                                },
                                label = { Text(pt.label(language)) }
                            )
                        }
                    }

                    // Page Size & Orientation
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("A4", "A5", "CUSTOM").forEach { ps ->
                            FilterChip(
                                selected = design.paperSize == ps,
                                onClick = { design = design.copy(paperSize = ps) },
                                label = { Text(ps) }
                            )
                        }
                        listOf("PORTRAIT", "LANDSCAPE").forEach { orient ->
                            FilterChip(
                                selected = design.orientation == orient,
                                onClick = { design = design.copy(orientation = orient) },
                                label = {
                                    Text(if (orient == "PORTRAIT") (if (bn) "পোর্ট্রেট" else "Portrait") else (if (bn) "ল্যান্ডস্কেপ" else "Landscape"))
                                }
                            )
                        }
                    }

                    if (design.paperSize == "CUSTOM") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = design.customWidthPt.toString(),
                                onValueChange = { v ->
                                    v.toLongOrNull()?.let { design = design.copy(customWidthPt = it.coerceIn(250L, 2000L)) }
                                },
                                label = { Text("Width (pt)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = design.customHeightPt.toString(),
                                onValueChange = { v ->
                                    v.toLongOrNull()?.let { design = design.copy(customHeightPt = it.coerceIn(250L, 3000L)) }
                                },
                                label = { Text("Height (pt)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = design.headerText,
                        onValueChange = { design = design.copy(headerText = it) },
                        label = { Text(if (bn) "পৃষ্ঠার হেডার" else "Page Header Text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = design.footerText,
                        onValueChange = { design = design.copy(footerText = it) },
                        label = { Text(if (bn) "পৃষ্ঠার ফুটার" else "Page Footer Text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = design.notesAndRemarks,
                        onValueChange = { design = design.copy(notesAndRemarks = it) },
                        label = { Text(if (bn) "নোট ও মন্তব্য" else "Notes & Remarks") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = design.showPageNumbers, onCheckedChange = { design = design.copy(showPageNumbers = it) })
                            Spacer(Modifier.width(4.dp))
                            Text(if (bn) "পৃষ্ঠা নম্বর" else "Page #", style = MaterialTheme.typography.labelMedium)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = design.showSignatures, onCheckedChange = { design = design.copy(showSignatures = it) })
                            Spacer(Modifier.width(4.dp))
                            Text(if (bn) "স্বাক্ষর এলাকা" else "Signatures", style = MaterialTheme.typography.labelMedium)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = monochromeMode, onCheckedChange = { monochromeMode = it })
                            Spacer(Modifier.width(4.dp))
                            Text(if (bn) "সাদা-কালো" else "B&W", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // 3. Section Toggles & Editable Form Statistics
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (bn) "প্রতিবেদনের বিভাগ নির্বাচন ও সরাসরি তথ্য সম্পাদনা" else "Toggle Report Sections & Edit Live Data",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    ReportSectionKey.entries.forEach { sec ->
                        val checked = sec.name in design.includedSections
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val updated = if (checked) {
                                        design.includedSections - sec.name
                                    } else {
                                        design.includedSections + sec.name
                                    }
                                    design = design.copy(includedSections = updated)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { on ->
                                    val updated = if (on) design.includedSections + sec.name else design.includedSections - sec.name
                                    design = design.copy(includedSections = updated)
                                }
                            )
                            Text(sec.label(language), style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = liveReportData.workspaceName,
                            onValueChange = { liveReportData = liveReportData.copy(workspaceName = it) },
                            label = { Text(if (bn) "ওয়ার্কস্পেস নাম" else "Workspace Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = liveReportData.periodLabel,
                            onValueChange = {
                                liveReportData = liveReportData.copy(periodLabel = it)
                                design = design.copy(periodLabel = it)
                            },
                            label = { Text(if (bn) "মাস ও বছর" else "Month & Year") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    SignatureConfiguratorSection(
                        language = language,
                        signatures = design.signatureConfigs,
                        enabled = canEdit,
                        onSignaturesChange = { updated ->
                            design = design.copy(
                                signatureConfigs = updated,
                                signatureLabels = updated.map { it.designationLabel }.ifEmpty { design.signatureLabels }
                            )
                            liveReportData = liveReportData.copy(signatureConfigs = updated)
                        }
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSaveDesign(design) },
                            enabled = canEdit,
                            modifier = Modifier.testTag("designer_save_button")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (bn) "ডিজাইন সংরক্ষণ" else "Save Design")
                        }
                        FilledTonalButton(
                            onClick = {
                                val dup = design.copy(id = "", title = "${design.title} (Copy)")
                                design = dup
                                onSaveDesign(dup)
                            },
                            enabled = canEdit
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (bn) "ডুপ্লিকেট" else "Duplicate")
                        }
                    }
                }
            }
        }

        // 4. Saved Report Designs List
        items(savedDesigns, key = { it.id }) { itemDesign ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { design = itemDesign }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(itemDesign.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${itemDesign.styleEnum().label(language)} • ${itemDesign.paperSize} ${itemDesign.orientation}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (canEdit && itemDesign.id.isNotBlank()) {
                        IconButton(
                            onClick = { onDeleteDesign(itemDesign.id) },
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete Design", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
