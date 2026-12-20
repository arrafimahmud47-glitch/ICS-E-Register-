package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.NoteRecord
import com.example.data.model.NotebookDesignConfig
import com.example.data.model.NotebookDesignPreset
import com.example.data.model.NotebookPageStyle
import com.example.data.model.UserRole
import com.example.print.PageOrientationOption
import com.example.print.PaperSizeOption
import com.example.print.PrintSpec
import com.example.print.PrintTemplateType
import com.example.print.RegisterPrintManager
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.MutedGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@Composable
fun NotebookDesignCenterScreen(
    language: AppLanguage,
    workspaceName: String,
    userRole: UserRole,
    savedDesigns: List<NotebookDesignConfig>,
    notes: List<NoteRecord>,
    onSaveDesign: (NotebookDesignConfig) -> Unit,
    onDeleteDesign: (String) -> Unit,
    onBannerMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val bn = language == AppLanguage.BENGALI
    val canEdit = userRole.canEdit()

    var editingId by remember { mutableStateOf("") }
    var selectedPreset by remember { mutableStateOf(NotebookDesignPreset.CLASSIC_GREEN) }
    var coverTitle by remember { mutableStateOf(workspaceName) }
    var coverSubtitle by remember { mutableStateOf(if (bn) "প্রশাসনিক ও সাধারণ নোটবুক" else "Administrative & General Notebook") }
    var paperSize by remember { mutableStateOf("A4") }
    var orientation by remember { mutableStateOf("PORTRAIT") }
    var pageStyle by remember { mutableStateOf(NotebookPageStyle.RULED) }
    var primaryColorHex by remember { mutableStateOf(NotebookDesignPreset.CLASSIC_GREEN.primaryHex) }
    var accentColorHex by remember { mutableStateOf(NotebookDesignPreset.CLASSIC_GREEN.accentHex) }
    var fontSizeSlider by remember { mutableFloatStateOf(11f) }
    var marginSlider by remember { mutableFloatStateOf(36f) }
    var pageHeading by remember { mutableStateOf(if (bn) "সাধারণ নোট ও কার্যবিবরণী" else "General Register Notes") }
    var footerText by remember { mutableStateOf("E-Register • Free Edition") }
    var showDateField by remember { mutableStateOf(true) }
    var showPageNumbers by remember { mutableStateOf(true) }
    var includeCoverPage by remember { mutableStateOf(true) }

    val currentConfig = remember(
        editingId, selectedPreset, coverTitle, coverSubtitle, paperSize, orientation,
        pageStyle, primaryColorHex, accentColorHex, fontSizeSlider, marginSlider,
        pageHeading, footerText, showDateField, showPageNumbers, includeCoverPage
    ) {
        NotebookDesignConfig(
            id = editingId,
            presetKey = selectedPreset.name,
            coverTitle = coverTitle.ifBlank { "E-Register" },
            coverSubtitle = coverSubtitle,
            paperSize = paperSize,
            orientation = orientation,
            pageStyle = pageStyle.name,
            primaryColorHex = primaryColorHex,
            accentColorHex = accentColorHex,
            fontSizePt = fontSizeSlider.roundToInt().toLong(),
            marginPt = marginSlider.roundToInt().toLong(),
            pageHeading = pageHeading,
            footerText = footerText,
            showDateField = showDateField,
            showPageNumbers = showPageNumbers,
            includeCoverPage = includeCoverPage
        )
    }

    var previewBitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var previewFile by remember { mutableStateOf<File?>(null) }
    var isRendering by remember { mutableStateOf(false) }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val file = RegisterPrintManager.buildDesignedNotebookPdf(context, currentConfig, notes, language)
            val res = RegisterPrintManager.copyPdfToUri(context, file, uri)
            onBannerMessage(
                res.fold(
                    onSuccess = { if (bn) "নোটবুক PDF সংরক্ষিত হয়েছে" else "Notebook PDF exported" },
                    onFailure = { it.localizedMessage ?: "Export failed" }
                )
            )
        }
    }

    LaunchedEffect(currentConfig, notes, language) {
        isRendering = true
        val (file, bitmaps) = withContext(Dispatchers.IO) {
            val pdf = RegisterPrintManager.buildDesignedNotebookPdf(context, currentConfig, notes, language)
            val pages = RegisterPrintManager.renderPreviewPages(pdf).take(4)
            pdf to pages
        }
        previewFile = file
        previewBitmaps = bitmaps
        isRendering = false
    }

    val colorSwatches = listOf(
        "#1B4332", "#1E3A5F", "#0F172A", "#334155", "#4A3520", "#1F2937", "#7C2D12", "#C9A227"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("design_center_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Free Premium Policy Banner
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = DeepForestGreen)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Palette, contentDescription = null, tint = MutedGold)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (bn) "নোটবুক ডিজাইন সেন্টার (৮টি ফ্রি থিম)" else "Notebook Design Center (8 Free Themes)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Text(
                        text = if (bn) {
                            "সব ডিজাইন, রুল/গ্রিড/ব্ল্যাঙ্ক পাতা, A4/A5, PDF এক্সপোর্ট এবং প্রিন্ট সম্পূর্ণ বিনামূল্যে।"
                        } else {
                            "All 8 cover themes, ruled/grid/blank pages, A4/A5 export, and printing are 100% free with zero paywalls."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }
            }
        }

        // 8 Free Presets Selector
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (bn) "১. প্রিসেট ডিজাইন বেছে নিন (সকল ফ্রি)" else "1. Choose Free Preset Theme (8)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NotebookDesignPreset.entries.forEach { preset ->
                            val isSelected = selectedPreset == preset
                            val primaryC = Color(AndroidColor.parseColor(preset.primaryHex))
                            val accentC = Color(AndroidColor.parseColor(preset.accentHex))
                            Card(
                                modifier = Modifier
                                    .width(128.dp)
                                    .clickable {
                                        selectedPreset = preset
                                        primaryColorHex = preset.primaryHex
                                        accentColorHex = preset.accentHex
                                    }
                                    .testTag("preset_${preset.name.lowercase()}"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) DeepForestGreen else MaterialTheme.colorScheme.outline
                                ),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                    else MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(42.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(primaryC),
                                        contentAlignment = Alignment.BottomStart
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .background(accentC)
                                        )
                                        if (isSelected) {
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = preset.label(language),
                                                tint = Color.White,
                                                modifier = Modifier.padding(6.dp).size(18.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = preset.label(language),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (bn) "ফ্রি" else "FREE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DeepForestGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Layout, Paper, Page Style, Colors & Typography Controls
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (bn) "২. পাতা, রঙ ও টাইপোগ্রাফি কাস্টমাইজ করুন" else "2. Customize Layout, Colors & Typography",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = coverTitle,
                        onValueChange = { coverTitle = it },
                        label = { Text(if (bn) "কভার শিরোনাম" else "Cover Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("design_cover_title")
                    )
                    OutlinedTextField(
                        value = coverSubtitle,
                        onValueChange = { coverSubtitle = it },
                        label = { Text(if (bn) "কভার উপ-শিরোনাম" else "Cover Subtitle") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pageHeading,
                        onValueChange = { pageHeading = it },
                        label = { Text(if (bn) "পাতার শিরোনাম (Header)" else "Page Heading") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = footerText,
                        onValueChange = { footerText = it },
                        label = { Text(if (bn) "ঐচ্ছিক ফুটার টেক্সট" else "Optional Footer Text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Paper & Orientation
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("A4", "A5").forEach { p ->
                            FilterChip(
                                selected = paperSize == p,
                                onClick = { paperSize = p },
                                label = { Text(p) }
                            )
                        }
                        listOf(
                            "PORTRAIT" to (if (bn) "পোর্ট্রেট" else "Portrait"),
                            "LANDSCAPE" to (if (bn) "ল্যান্ডস্কেপ" else "Landscape")
                        ).forEach { (key, lbl) ->
                            FilterChip(
                                selected = orientation == key,
                                onClick = { orientation = key },
                                label = { Text(lbl) }
                            )
                        }
                    }

                    // Page Style: Ruled / Blank / Grid
                    Text(
                        text = if (bn) "পাতার ধরন" else "Page Style",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NotebookPageStyle.entries.forEach { st ->
                            FilterChip(
                                selected = pageStyle == st,
                                onClick = { pageStyle = st },
                                label = { Text(st.label(language)) },
                                modifier = Modifier.testTag("page_style_${st.name.lowercase()}")
                            )
                        }
                    }

                    // Primary Color Chips
                    Text(
                        text = if (bn) "প্রাইমারি রঙ" else "Primary Cover Color",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        colorSwatches.forEach { hex ->
                            val c = Color(AndroidColor.parseColor(hex))
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(
                                        width = if (primaryColorHex == hex) 3.dp else 1.dp,
                                        color = if (primaryColorHex == hex) MutedGold else Color.LightGray,
                                        shape = CircleShape
                                    )
                                    .clickable { primaryColorHex = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (primaryColorHex == hex) {
                                    Icon(Icons.Filled.Check, contentDescription = hex, tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    // Font Size & Margins Sliders
                    Text(
                        text = "${if (bn) "ফন্ট সাইজ" else "Font Size"}: ${fontSizeSlider.roundToInt()} pt",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = fontSizeSlider,
                        onValueChange = { fontSizeSlider = it },
                        valueRange = 8f..18f,
                        steps = 9
                    )

                    Text(
                        text = "${if (bn) "পাতার মার্জিন" else "Page Margins"}: ${marginSlider.roundToInt()} pt",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = marginSlider,
                        onValueChange = { marginSlider = it },
                        valueRange = 16f..72f,
                        steps = 6
                    )

                    // Toggles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (bn) "কভার পেজ যুক্ত করুন" else "Include Cover Page")
                        Switch(checked = includeCoverPage, onCheckedChange = { includeCoverPage = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (bn) "তারিখের ঘর দেখান" else "Show Date Field")
                        Switch(checked = showDateField, onCheckedChange = { showDateField = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (bn) "পৃষ্ঠা নম্বর দেখান" else "Show Page Numbers")
                        Switch(checked = showPageNumbers, onCheckedChange = { showPageNumbers = it })
                    }

                    // Actions
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (canEdit) {
                            OutlinedButton(
                                onClick = { onSaveDesign(currentConfig) },
                                modifier = Modifier.weight(1f).testTag("save_design_button")
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (bn) "ডিজাইন সেভ" else "Save")
                            }
                        }
                        OutlinedButton(
                            onClick = { exportPdfLauncher.launch("ICS_Notebook_${selectedPreset.name}.pdf") },
                            modifier = Modifier.weight(1f).testTag("export_designed_pdf_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF")
                        }
                        Button(
                            onClick = {
                                val file = RegisterPrintManager.buildDesignedNotebookPdf(context, currentConfig, notes, language)
                                RegisterPrintManager.printPdfFile(
                                    context = context,
                                    pdfFile = file,
                                    jobName = "ICS_Notebook_${selectedPreset.name}",
                                    spec = PrintSpec(
                                        template = PrintTemplateType.GENERAL_NOTEBOOK,
                                        paperSize = if (paperSize == "A5") PaperSizeOption.A5 else PaperSizeOption.A4,
                                        orientation = if (orientation == "LANDSCAPE") PageOrientationOption.LANDSCAPE else PageOrientationOption.PORTRAIT,
                                        language = language
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                            modifier = Modifier.weight(1f).testTag("print_designed_notebook_button")
                        ) {
                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (bn) "প্রিন্ট" else "Print")
                        }
                    }
                }
            }
        }

        // Live Preview
        item {
            Text(
                text = if (bn) "লাইভ নোটবুক প্রিন্ট প্রিভিউ (${previewBitmaps.size} পৃষ্ঠা)" else "Live Notebook Preview (${previewBitmaps.size} pages)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (isRendering) {
            item {
                Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else {
            previewBitmaps.forEachIndexed { idx, bmp ->
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.5.dp, DeepForestGreen)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = "${if (bn) "পৃষ্ঠা" else "Page"} ${idx + 1} (${paperSize} $orientation • ${pageStyle.label(language)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = DeepForestGreen
                            )
                            Spacer(Modifier.height(4.dp))
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Notebook design preview page ${idx + 1}",
                                modifier = Modifier.fillMaxWidth().background(Color.White),
                                contentScale = ContentScale.FillWidth
                            )
                        }
                    }
                }
            }
        }

        // Saved Custom Designs
        if (savedDesigns.isNotEmpty()) {
            item {
                Text(
                    text = if (bn) "সংরক্ষিত ডিজাইন (${savedDesigns.size})" else "Saved Designs (${savedDesigns.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(savedDesigns, key = { it.id }) { d ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingId = d.id
                                selectedPreset = d.presetEnum()
                                coverTitle = d.coverTitle
                                coverSubtitle = d.coverSubtitle
                                paperSize = d.paperSize
                                orientation = d.orientation
                                pageStyle = d.pageStyleEnum()
                                primaryColorHex = d.primaryColorHex
                                accentColorHex = d.accentColorHex
                                fontSizeSlider = d.fontSizePt.toFloat()
                                marginSlider = d.marginPt.toFloat()
                                pageHeading = d.pageHeading
                                footerText = d.footerText
                                showDateField = d.showDateField
                                showPageNumbers = d.showPageNumbers
                                includeCoverPage = d.includeCoverPage
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(d.coverTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${d.presetEnum().label(language)} • ${d.paperSize} • ${d.pageStyleEnum().label(language)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (canEdit) {
                            IconButton(onClick = { onDeleteDesign(d.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete design", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}
