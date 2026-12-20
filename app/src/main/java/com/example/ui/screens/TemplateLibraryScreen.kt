package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.CustomRegisterTemplate
import com.example.data.model.UserRole
import com.example.print.PageOrientationOption
import com.example.print.PaperSizeOption
import com.example.print.PrintSpec
import com.example.print.PrintTemplateType
import com.example.print.RegisterPrintManager
import com.example.print.RegisterPrintPayload
import com.example.ui.theme.DeepForestGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TemplateLibraryScreen(
    language: AppLanguage,
    workspaceName: String,
    userRole: UserRole,
    customTemplates: List<CustomRegisterTemplate>,
    payload: RegisterPrintPayload,
    openingBalancePaisa: Long,
    onSaveCustomTemplate: (CustomRegisterTemplate) -> Unit,
    onDeleteCustomTemplate: (String) -> Unit,
    onUseTemplateInPrintCenter: (PrintTemplateType, PaperSizeOption, PageOrientationOption, Boolean, String?, String?) -> Unit,
    onOpenInReportDesigner: (PrintTemplateType, AppLanguage) -> Unit = { _, _ -> },
    onBannerMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bn = language == AppLanguage.BENGALI
    val canEdit = userRole.canEdit()

    var searchQuery by remember { mutableStateOf("") }
    var templateLanguage by remember(language) { mutableStateOf(language) }
    var previewingTarget by remember { mutableStateOf<PrintSpec?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoadingPreview by remember { mutableStateOf(false) }
    var customizingTemplate by remember { mutableStateOf<CustomRegisterTemplate?>(null) }
    var pendingPdfSpec by remember { mutableStateOf<PrintSpec?>(null) }

    val directPdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val spec = pendingPdfSpec
        if (uri != null && spec != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    val file = RegisterPrintManager.buildPdfFile(context, spec, payload)
                    RegisterPrintManager.copyPdfToUri(context, file, uri)
                }
                onBannerMessage(
                    res.fold(
                        onSuccess = { if (bn) "টেমপ্লেট PDF ডাউনলোড হয়েছে" else "Template PDF downloaded" },
                        onFailure = { it.localizedMessage ?: "PDF export failed" }
                    )
                )
                pendingPdfSpec = null
            }
        }
    }

    val builtInDescriptionsBn = mapOf(
        PrintTemplateType.WEEKLY_REPORT to "সাপ্তাহিক প্রশাসনিক কার্যক্রম ও হিসাব সারসংক্ষেপ।",
        PrintTemplateType.MONTHLY_REPORT to "মাসিক প্রশাসনিক ও আর্থিক সারসংক্ষেপ।",
        PrintTemplateType.ANNUAL_REPORT to "বার্ষিক পূর্ণাঙ্গ রেজিস্টার প্রতিবেদন।",
        PrintTemplateType.MEETING_REGISTER to "এজেন্ডা, সভার আলোচ্যসূচি ও সিদ্ধান্ত তালিকা।",
        PrintTemplateType.GENERAL_NOTEBOOK to "সাধারণ নোট, স্মারক ও অফিসিয়াল খাতা।",
        PrintTemplateType.ACTIVITY_REGISTER to "দৈনন্দিন কার্যক্রম ও বাস্তবায়ন সূচী।",
        PrintTemplateType.INCOME_REGISTER to "আয়ের খাতভিত্তিক তালিকা ও রশিদ নম্বর।",
        PrintTemplateType.EXPENDITURE_REGISTER to "ব্যয়ের খাত ও অনুমোদিত ভাউচার তালিকা।",
        PrintTemplateType.CASHBOOK to "দৈনিক আয়-ব্যয় ও চলমান জের (BDT ৳)।",
        PrintTemplateType.DOCUMENT_INDEX to "আর্কাইভকৃত নথির ক্রমিক সূচী।",
        PrintTemplateType.LIBRARY_REGISTER to "পাঠাগারের বই সংগ্রহ, ইস্যু ও ফেরত রেজিস্টার।",
        PrintTemplateType.GENERAL_ADMIN_SUMMARY to "সামগ্রিক প্রাতিষ্ঠানিক ও বিভাগীয় প্রশাসনিক সারসংক্ষেপ।",
        PrintTemplateType.DECISION_REGISTER to "গৃহীত সিদ্ধান্ত, দায়িত্ব ও সময়সীমা।"
    )
    val builtInDescriptionsEn = mapOf(
        PrintTemplateType.WEEKLY_REPORT to "Weekly workspace operations, meetings, and activity brief.",
        PrintTemplateType.MONTHLY_REPORT to "Monthly cross-module administrative summary.",
        PrintTemplateType.ANNUAL_REPORT to "Full annual register review and closing summary.",
        PrintTemplateType.MEETING_REGISTER to "Formal agenda, summary, resolutions, and follow-up table.",
        PrintTemplateType.GENERAL_NOTEBOOK to "Structured pages for office notes and general documentation.",
        PrintTemplateType.ACTIVITY_REGISTER to "Chronological activity tracking with budget/location refs.",
        PrintTemplateType.INCOME_REGISTER to "Categorized BDT income vouchers and totals.",
        PrintTemplateType.EXPENDITURE_REGISTER to "Categorized BDT expenditure records and receipts.",
        PrintTemplateType.CASHBOOK to "Double-entry style running balance cashbook ledger.",
        PrintTemplateType.DOCUMENT_INDEX to "Indexed catalog of archived workspace files.",
        PrintTemplateType.LIBRARY_REGISTER to "Library catalog, book circulation, and study resources register.",
        PrintTemplateType.GENERAL_ADMIN_SUMMARY to "Comprehensive administrative desk & compliance overview.",
        PrintTemplateType.DECISION_REGISTER to "Approved resolutions, responsible role, and deadlines."
    )

    val filteredBuiltIn = remember(searchQuery, templateLanguage) {
        val q = searchQuery.trim().lowercase()
        PrintTemplateType.entries.filter { tpl ->
            q.isEmpty() ||
                tpl.titleBn.lowercase().contains(q) ||
                tpl.titleEn.lowercase().contains(q) ||
                tpl.code.lowercase().contains(q)
        }
    }

    val filteredCustom = remember(searchQuery, customTemplates) {
        val q = searchQuery.trim().lowercase()
        customTemplates.filter { tpl ->
            q.isEmpty() ||
                tpl.name.lowercase().contains(q) ||
                tpl.subtitle.lowercase().contains(q) ||
                tpl.baseTemplateType.lowercase().contains(q)
        }
    }

    LaunchedEffect(previewingTarget) {
        val spec = previewingTarget ?: return@LaunchedEffect
        isLoadingPreview = true
        previewBitmap = withContext(Dispatchers.IO) {
            val file = RegisterPrintManager.buildPdfFile(context, spec, payload)
            RegisterPrintManager.renderPreviewPages(file).firstOrNull()
        }
        isLoadingPreview = false
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("template_library_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(if (bn) "১৩টি ফ্রি রেজিস্টার টেমপ্লেট খুঁজুন..." else "Search 12+ free register templates...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("template_search_field")
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (bn) "টেমপ্লেট ও প্রিন্টের ভাষা" else "Template Output Language",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = templateLanguage == AppLanguage.BENGALI,
                        onClick = { templateLanguage = AppLanguage.BENGALI },
                        label = { Text("বাংলা") }
                    )
                    FilterChip(
                        selected = templateLanguage == AppLanguage.ENGLISH,
                        onClick = { templateLanguage = AppLanguage.ENGLISH },
                        label = { Text("English") }
                    )
                }
            }
        }

        if (filteredCustom.isNotEmpty()) {
            item {
                Text(
                    text = if (bn) "কাস্টমাইজড টেমপ্লেট (${filteredCustom.size})" else "My Customized Templates (${filteredCustom.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(filteredCustom, key = { it.id }) { custom ->
                val baseType = PrintTemplateType.entries.firstOrNull { it.name == custom.baseTemplateType }
                    ?: PrintTemplateType.GENERAL_NOTEBOOK
                val pSize = when (custom.paperSize) {
                    "A5" -> PaperSizeOption.A5
                    "CUSTOM" -> PaperSizeOption.CUSTOM
                    else -> PaperSizeOption.A4
                }
                val pOrient = if (custom.orientation == "LANDSCAPE") PageOrientationOption.LANDSCAPE else PageOrientationOption.PORTRAIT

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, DeepForestGreen.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(custom.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${baseType.label(templateLanguage)} • ${custom.paperSize} ${custom.orientation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canEdit) {
                                IconButton(onClick = { customizingTemplate = custom }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit template")
                                }
                                IconButton(onClick = { onDeleteCustomTemplate(custom.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete template", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    previewingTarget = PrintSpec(
                                        template = baseType,
                                        paperSize = pSize,
                                        orientation = pOrient,
                                        language = templateLanguage,
                                        workspaceName = workspaceName,
                                        includeSignatures = custom.includeSignatures,
                                        openingBalancePaisa = openingBalancePaisa,
                                        customTitle = custom.name,
                                        customFooterText = custom.footerNote
                                    )
                                }
                            ) {
                                Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (bn) "প্রিভিউ" else "Preview")
                            }
                            OutlinedButton(
                                onClick = {
                                    val spec = PrintSpec(
                                        template = baseType,
                                        paperSize = pSize,
                                        orientation = pOrient,
                                        language = templateLanguage,
                                        workspaceName = workspaceName,
                                        includeSignatures = custom.includeSignatures,
                                        openingBalancePaisa = openingBalancePaisa,
                                        customTitle = custom.name,
                                        customFooterText = custom.footerNote
                                    )
                                    pendingPdfSpec = spec
                                    directPdfExportLauncher.launch("${baseType.code}_custom.pdf")
                                }
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF")
                            }
                            Button(
                                onClick = {
                                    onUseTemplateInPrintCenter(
                                        baseType,
                                        pSize,
                                        pOrient,
                                        custom.includeSignatures,
                                        custom.name,
                                        custom.footerNote
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen)
                            ) {
                                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (bn) "প্রিন্ট সেন্টার" else "Use")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = if (bn) "প্রাতিষ্ঠানিক রেজিস্টার লাইব্রেরি (${filteredBuiltIn.size}টি ফ্রি)" else "Standard Register Library (${filteredBuiltIn.size} Free)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(filteredBuiltIn, key = { it.name }) { tpl ->
            val currentSpec = PrintSpec(
                template = tpl,
                paperSize = PaperSizeOption.A4,
                orientation = PageOrientationOption.PORTRAIT,
                language = templateLanguage,
                workspaceName = workspaceName,
                openingBalancePaisa = openingBalancePaisa
            )
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tpl.label(templateLanguage), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = (if (templateLanguage == AppLanguage.BENGALI) builtInDescriptionsBn[tpl] else builtInDescriptionsEn[tpl]) ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = if (bn) "ফ্রি • ${tpl.code}" else "FREE • ${tpl.code}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { previewingTarget = currentSpec },
                            modifier = Modifier.testTag("preview_tpl_${tpl.name.lowercase()}")
                        ) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (bn) "প্রিভিউ" else "Preview")
                        }
                        if (canEdit) {
                            OutlinedButton(
                                onClick = {
                                    customizingTemplate = CustomRegisterTemplate(
                                        baseTemplateType = tpl.name,
                                        name = "${tpl.label(templateLanguage)} (Custom)",
                                        subtitle = workspaceName,
                                        paperSize = "A4",
                                        orientation = "PORTRAIT",
                                        includeSignatures = true,
                                        footerNote = "E-Register"
                                    )
                                },
                                modifier = Modifier.testTag("duplicate_tpl_${tpl.name.lowercase()}")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (bn) "কপি" else "Duplicate")
                            }
                            OutlinedButton(
                                onClick = { onOpenInReportDesigner(tpl, templateLanguage) },
                                modifier = Modifier.testTag("edit_tpl_${tpl.name.lowercase()}")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (bn) "সম্পাদনা" else "Edit")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val pdfFile = withContext(Dispatchers.IO) {
                                        RegisterPrintManager.buildPdfFile(context, currentSpec, payload)
                                    }
                                    RegisterPrintManager.printPdfFile(
                                        context = context,
                                        pdfFile = pdfFile,
                                        jobName = "${tpl.code}_${workspaceName.take(20)}",
                                        spec = currentSpec
                                    )
                                }
                            },
                            modifier = Modifier.testTag("print_tpl_${tpl.name.lowercase()}")
                        ) {
                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (bn) "প্রিন্ট" else "Print")
                        }
                        OutlinedButton(
                            onClick = {
                                pendingPdfSpec = currentSpec
                                directPdfExportLauncher.launch("${tpl.code}.pdf")
                            },
                            modifier = Modifier.testTag("pdf_tpl_${tpl.name.lowercase()}")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF")
                        }
                        Button(
                            onClick = {
                                onUseTemplateInPrintCenter(
                                    tpl,
                                    PaperSizeOption.A4,
                                    PageOrientationOption.PORTRAIT,
                                    true,
                                    null,
                                    null
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen)
                        ) {
                            Text(if (bn) "ব্যবহার" else "Use")
                        }
                    }
                }
            }
        }
    }

    // Live Template Preview Modal
    if (previewingTarget != null) {
        AlertDialog(
            onDismissRequest = {
                previewingTarget = null
                previewBitmap = null
            },
            title = {
                Text(previewingTarget?.customTitle ?: previewingTarget?.template?.label(templateLanguage) ?: "")
            },
            text = {
                if (isLoadingPreview) {
                    Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap!!.asImageBitmap(),
                        contentDescription = "Template preview page",
                        modifier = Modifier.fillMaxWidth().background(Color.White),
                        contentScale = ContentScale.FillWidth
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val spec = previewingTarget!!
                    previewingTarget = null
                    onUseTemplateInPrintCenter(
                        spec.template,
                        spec.paperSize,
                        spec.orientation,
                        spec.includeSignatures,
                        spec.customTitle,
                        spec.customFooterText
                    )
                }) {
                    Text(if (bn) "প্রিন্ট সেন্টারে খুলুন" else "Use in Print Center")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    previewingTarget = null
                    previewBitmap = null
                }) {
                    Text(if (bn) "বন্ধ করুন" else "Close")
                }
            }
        )
    }

    // Duplicate & Customize / Edit Dialog
    if (customizingTemplate != null) {
        val draft = customizingTemplate!!
        var name by remember(draft) { mutableStateOf(draft.name) }
        var subtitle by remember(draft) { mutableStateOf(draft.subtitle) }
        var paperSize by remember(draft) { mutableStateOf(draft.paperSize) }
        var orientation by remember(draft) { mutableStateOf(draft.orientation) }
        var includeSignatures by remember(draft) { mutableStateOf(draft.includeSignatures) }
        var footerNote by remember(draft) { mutableStateOf(draft.footerNote) }

        AlertDialog(
            onDismissRequest = { customizingTemplate = null },
            title = {
                Text(
                    if (draft.id.isNotBlank()) (if (bn) "টেমপ্লেট সম্পাদনা" else "Edit Custom Template")
                    else (if (bn) "টেমপ্লেট কাস্টমাইজ করুন" else "Duplicate & Customize Template")
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (bn) "টেমপ্লেটের নাম" else "Template Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = subtitle,
                        onValueChange = { subtitle = it },
                        label = { Text(if (bn) "উপ-শিরোনাম" else "Subtitle") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = footerNote,
                        onValueChange = { footerNote = it },
                        label = { Text(if (bn) "ফুটার নোট" else "Footer Note") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("A4", "A5").forEach { sz ->
                            FilterChip(selected = paperSize == sz, onClick = { paperSize = sz }, label = { Text(sz) })
                        }
                        listOf("PORTRAIT", "LANDSCAPE").forEach { or ->
                            FilterChip(selected = orientation == or, onClick = { orientation = or }, label = { Text(or) })
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (bn) "স্বাক্ষরের ঘর" else "Include Signatures")
                        Switch(checked = includeSignatures, onCheckedChange = { includeSignatures = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        onSaveCustomTemplate(
                            draft.copy(
                                name = name,
                                subtitle = subtitle,
                                paperSize = paperSize,
                                orientation = orientation,
                                includeSignatures = includeSignatures,
                                footerNote = footerNote
                            )
                        )
                        customizingTemplate = null
                    }
                ) {
                    Text(if (bn) "সংরক্ষণ করুন" else "Save Custom")
                }
            },
            dismissButton = {
                TextButton(onClick = { customizingTemplate = null }) {
                    Text(if (bn) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

