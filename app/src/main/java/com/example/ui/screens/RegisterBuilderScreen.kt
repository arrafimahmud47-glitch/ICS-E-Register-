package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminWorkspace
import com.example.data.model.AppLanguage
import com.example.data.model.BuilderColumnSpec
import com.example.data.model.BuilderFieldType
import com.example.data.model.CustomRegisterSchema
import com.example.data.model.ReportCalculations
import com.example.data.model.SharedScope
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
import java.util.Locale

@Composable
fun RegisterBuilderScreen(
    language: AppLanguage,
    userRole: UserRole,
    savedRegisters: List<CustomRegisterSchema>,
    workspaces: List<AdminWorkspace>,
    initialRegister: CustomRegisterSchema? = null,
    onSaveRegister: (CustomRegisterSchema) -> Unit,
    onDeleteRegister: (String) -> Unit,
    onBannerMessage: (String) -> Unit
) {
    val bn = language == AppLanguage.BENGALI
    val canEdit = userRole.canEdit()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentSchema by remember(initialRegister) {
        mutableStateOf(
            initialRegister ?: CustomRegisterSchema(
                name = if (bn) "কাস্টম প্রশাসনিক রেজিস্টার" else "Custom Administrative Register",
                description = if (bn) "কাস্টম কলাম ও স্বয়ংক্রিয় হিসাবসহ রেজিস্টার" else "Configurable custom register with auto-calculated columns",
                category = "Administrative",
                workspaceId = workspaces.firstOrNull()?.id ?: "default"
            )
        )
    }

    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ACTIVE") } // ACTIVE, ARCHIVED, ALL
    var blankPrintMode by remember { mutableStateOf(false) }
    var monochromeMode by remember { mutableStateOf(false) }

    // New column composer state
    var newColBn by remember { mutableStateOf("") }
    var newColEn by remember { mutableStateOf("") }
    var newColType by remember { mutableStateOf(BuilderFieldType.TEXT) }
    var newColWidth by remember { mutableFloatStateOf(100f) }
    var newColRequired by remember { mutableStateOf(false) }
    var newColFormula by remember { mutableStateOf("CURRENT - PREVIOUS") }
    var newColOptionsRaw by remember { mutableStateOf("Option A, Option B, Option C") }

    // Row editor state
    var activeRowDraft by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    val file = RegisterPrintManager.buildCustomRegisterPdf(
                        context = context,
                        schema = currentSchema,
                        language = language,
                        paperSize = PaperSizeOption.A4,
                        orientation = PageOrientationOption.LANDSCAPE,
                        blankOnly = blankPrintMode,
                        printOnlyMonochrome = monochromeMode
                    )
                    RegisterPrintManager.copyPdfToUri(context, file, uri)
                }
                onBannerMessage(
                    res.fold(
                        onSuccess = { if (bn) "কাস্টম রেজিস্টার PDF সংরক্ষিত" else "Custom register PDF saved" },
                        onFailure = { it.localizedMessage ?: "PDF export failed" }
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
                    val (headers, rows) = RegisterExportManager.buildCustomRegisterTable(
                        schema = currentSchema,
                        language = language,
                        blankOnly = blankPrintMode
                    )
                    val csv = RegisterExportManager.exportCsvString(headers, rows, includeUtf8Bom = true)
                    RegisterExportManager.writeBytesToUri(context, uri, csv.toByteArray(StandardCharsets.UTF_8))
                }
                onBannerMessage(
                    res.fold(
                        onSuccess = { if (bn) "CSV এক্সপোর্ট সম্পন্ন (বাংলা ইউনিকোডসহ)" else "CSV exported with UTF-8 BOM" },
                        onFailure = { it.localizedMessage ?: "CSV export failed" }
                    )
                )
            }
        }
    }

    val xlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    val (headers, rows) = RegisterExportManager.buildCustomRegisterTable(
                        schema = currentSchema,
                        language = language,
                        blankOnly = blankPrintMode
                    )
                    val bytes = RegisterExportManager.buildXlsxBytes(currentSchema.name, headers, rows)
                    RegisterExportManager.writeBytesToUri(context, uri, bytes)
                }
                onBannerMessage(
                    res.fold(
                        onSuccess = { if (bn) "Excel (.xlsx) এক্সপোর্ট সম্পন্ন" else "Excel (.xlsx) exported" },
                        onFailure = { it.localizedMessage ?: "XLSX export failed" }
                    )
                )
            }
        }
    }

    val filteredSaved = remember(savedRegisters, searchQuery, filterMode) {
        savedRegisters.filter { reg ->
            val matchesFilter = when (filterMode) {
                "ARCHIVED" -> reg.archived
                "ALL" -> true
                else -> !reg.archived
            }
            val matchesSearch = searchQuery.isBlank() ||
                reg.name.contains(searchQuery, ignoreCase = true) ||
                reg.category.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("register_builder_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Metadata & Workspace Header Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (bn) "ভিজ্যুয়াল রেজিস্টার বিল্ডার" else "Visual Register Builder",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = currentSchema.name,
                        onValueChange = { currentSchema = currentSchema.copy(name = it) },
                        label = { Text(if (bn) "রেজিস্টারের নাম *" else "Register Name *") },
                        enabled = canEdit,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("builder_name_input")
                    )
                    OutlinedTextField(
                        value = currentSchema.description,
                        onValueChange = { currentSchema = currentSchema.copy(description = it) },
                        label = { Text(if (bn) "বিবরণ" else "Description") },
                        enabled = canEdit,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = currentSchema.category,
                            onValueChange = { currentSchema = currentSchema.copy(category = it) },
                            label = { Text(if (bn) "বিভাগ" else "Category") },
                            enabled = canEdit,
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Workspace & Shared Scope Chips
                    Text(
                        text = if (bn) "ওয়ার্কস্পেস ও শেয়ারিং অনুমতি" else "Workspace & Sharing Scope",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        workspaces.forEach { ws ->
                            FilterChip(
                                selected = currentSchema.workspaceId == ws.id,
                                onClick = { if (canEdit) currentSchema = currentSchema.copy(workspaceId = ws.id) },
                                label = { Text(ws.name) }
                            )
                        }
                        SharedScope.entries.forEach { sc ->
                            FilterChip(
                                selected = currentSchema.sharedScopeEnum() == sc,
                                onClick = { if (canEdit) currentSchema = currentSchema.copy(sharedScope = sc.name) },
                                label = { Text(sc.name) }
                            )
                        }
                    }

                    // Save / Duplicate / Archive actions
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (currentSchema.name.isBlank()) {
                                    onBannerMessage(if (bn) "রেজিস্টারের নাম লিখুন" else "Register name is required")
                                } else {
                                    onSaveRegister(currentSchema)
                                }
                            },
                            enabled = canEdit,
                            modifier = Modifier.testTag("builder_save_button")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (bn) "টেমপ্লেট সংরক্ষণ" else "Save Template")
                        }
                        FilledTonalButton(
                            onClick = {
                                val dup = currentSchema.copy(
                                    id = "",
                                    name = "${currentSchema.name} (Copy)",
                                    archived = false
                                )
                                currentSchema = dup
                                onSaveRegister(dup)
                            },
                            enabled = canEdit,
                            modifier = Modifier.testTag("builder_duplicate_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (bn) "ডুপ্লিকেট" else "Duplicate")
                        }
                        OutlinedButton(
                            onClick = {
                                val updated = currentSchema.copy(archived = !currentSchema.archived)
                                currentSchema = updated
                                if (updated.id.isNotBlank()) onSaveRegister(updated)
                            },
                            enabled = canEdit,
                            modifier = Modifier.testTag("builder_archive_button")
                        ) {
                            Icon(
                                if (currentSchema.archived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (currentSchema.archived) {
                                    if (bn) "আর্কাইভ মুক্ত" else "Unarchive"
                                } else {
                                    if (bn) "আর্কাইভ" else "Archive"
                                }
                            )
                        }
                    }
                }
            }
        }

        // 2. Column Builder & Drag-and-Drop Reordering (All 14 Field Types)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (bn) {
                            "কলাম ডিজাইন ও ড্র্যাগ-ড্রপ রিঅর্ডার (${currentSchema.columns.size}টি কলাম)"
                        } else {
                            "Columns & Drag-Drop Reorder (${currentSchema.columns.size} columns)"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (bn) "কলামের ওপর দীর্ঘক্ষণ চেপে ধরে টেনে অবস্থান বদলান অথবা তীর বাটন ব্যবহার করুন"
                        else "Long-press a handle to drag & reorder columns or use the accessible arrow buttons.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    currentSchema.columns.forEachIndexed { idx, col ->
                        var dragDeltaY by remember(col.key) { mutableFloatStateOf(0f) }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(idx, currentSchema.columns.size) {
                                    if (!canEdit) return@pointerInput
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { dragDeltaY = 0f },
                                        onDragEnd = { dragDeltaY = 0f },
                                        onDragCancel = { dragDeltaY = 0f },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragDeltaY += dragAmount.y
                                            if (dragDeltaY > 48f && idx < currentSchema.columns.lastIndex) {
                                                currentSchema = currentSchema.withReorderedColumns(idx, idx + 1)
                                                dragDeltaY = 0f
                                            } else if (dragDeltaY < -48f && idx > 0) {
                                                currentSchema = currentSchema.withReorderedColumns(idx, idx - 1)
                                                dragDeltaY = 0f
                                            }
                                        }
                                    )
                                }
                                .testTag("builder_column_card_$idx")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.DragHandle,
                                        contentDescription = "Drag to reorder",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    OutlinedTextField(
                                        value = if (bn) col.labelBn else col.labelEn,
                                        onValueChange = { updatedText ->
                                            val updatedCols = currentSchema.columns.toMutableList()
                                            updatedCols[idx] = if (bn) {
                                                col.copy(labelBn = updatedText)
                                            } else {
                                                col.copy(labelEn = updatedText)
                                            }
                                            currentSchema = currentSchema.copy(columns = updatedCols)
                                        },
                                        label = { Text("#${idx + 1} ${col.typeEnum().label(language)}") },
                                        enabled = canEdit,
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { currentSchema = currentSchema.withReorderedColumns(idx, idx - 1) },
                                        enabled = canEdit && idx > 0,
                                        modifier = Modifier
                                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("builder_col_move_up_$idx")
                                    ) {
                                        Icon(Icons.Filled.ArrowUpward, contentDescription = "Move Up")
                                    }
                                    IconButton(
                                        onClick = { currentSchema = currentSchema.withReorderedColumns(idx, idx + 1) },
                                        enabled = canEdit && idx < currentSchema.columns.lastIndex,
                                        modifier = Modifier
                                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("builder_col_move_down_$idx")
                                    ) {
                                        Icon(Icons.Filled.ArrowDownward, contentDescription = "Move Down")
                                    }
                                    IconButton(
                                        onClick = {
                                            if (currentSchema.columns.size > 1) {
                                                val updatedCols = currentSchema.columns.toMutableList().also { it.removeAt(idx) }
                                                    .mapIndexed { i, c -> c.copy(sortOrder = i.toLong()) }
                                                currentSchema = currentSchema.copy(columns = updatedCols)
                                            }
                                        },
                                        enabled = canEdit && currentSchema.columns.size > 1,
                                        modifier = Modifier
                                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("builder_col_delete_$idx")
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove Column", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "${if (bn) "প্রস্থ" else "Width"}: ${col.widthWeight}pt",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Slider(
                                        value = col.widthWeight.toFloat(),
                                        onValueChange = { w ->
                                            val updatedCols = currentSchema.columns.toMutableList()
                                            updatedCols[idx] = col.copy(widthWeight = w.toLong().coerceIn(40L, 300L))
                                            currentSchema = currentSchema.copy(columns = updatedCols)
                                        },
                                        valueRange = 40f..250f,
                                        enabled = canEdit,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = col.required,
                                            onCheckedChange = { req ->
                                                val updatedCols = currentSchema.columns.toMutableList()
                                                updatedCols[idx] = col.copy(required = req)
                                                currentSchema = currentSchema.copy(columns = updatedCols)
                                            },
                                            enabled = canEdit
                                        )
                                        Text(if (bn) "বাধ্যতামূলক" else "Req", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    // Add New Column section supporting all 14 field types
                    Text(
                        text = if (bn) "নতুন কলাম যোগ করুন (১৪ ধরনের ইনপুট)" else "Add New Column (14 Supported Field Types)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newColBn,
                            onValueChange = { newColBn = it },
                            label = { Text(if (bn) "বাংলা নাম" else "Bengali Label") },
                            enabled = canEdit,
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("builder_new_col_bn")
                        )
                        OutlinedTextField(
                            value = newColEn,
                            onValueChange = { newColEn = it },
                            label = { Text(if (bn) "ইংরেজি নাম" else "English Label") },
                            enabled = canEdit,
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("builder_new_col_en")
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BuilderFieldType.entries.forEach { ft ->
                            FilterChip(
                                selected = newColType == ft,
                                onClick = { newColType = ft },
                                label = { Text(ft.label(language)) },
                                modifier = Modifier.testTag("builder_field_type_${ft.name.lowercase()}")
                            )
                        }
                    }
                    if (newColType == BuilderFieldType.CALCULATED_FIELD) {
                        OutlinedTextField(
                            value = newColFormula,
                            onValueChange = { newColFormula = it },
                            label = { Text("Formula (CURRENT - PREVIOUS, (ACHIEVEMENT / TARGET) * 100)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (newColType == BuilderFieldType.DROPDOWN || newColType == BuilderFieldType.STATUS) {
                        OutlinedTextField(
                            value = newColOptionsRaw,
                            onValueChange = { newColOptionsRaw = it },
                            label = { Text(if (bn) "অপশনসমূহ (কমা দিয়ে)" else "Options (comma-separated)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Button(
                        onClick = {
                            val key = "col_${currentSchema.columns.size + 1}_${newColType.name.lowercase().take(5)}"
                            val spec = BuilderColumnSpec(
                                key = key,
                                labelBn = newColBn.ifBlank { newColType.labelBn },
                                labelEn = newColEn.ifBlank { newColType.labelEn },
                                fieldType = newColType.name,
                                widthWeight = newColWidth.toLong().coerceIn(40L, 300L),
                                required = newColRequired,
                                formula = if (newColType == BuilderFieldType.CALCULATED_FIELD) newColFormula else "",
                                dropdownOptions = if (newColType == BuilderFieldType.DROPDOWN || newColType == BuilderFieldType.STATUS) {
                                    newColOptionsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                } else emptyList(),
                                sortOrder = currentSchema.columns.size.toLong()
                            )
                            currentSchema = currentSchema.copy(columns = currentSchema.columns + spec)
                            newColBn = ""
                            newColEn = ""
                        },
                        enabled = canEdit,
                        modifier = Modifier.testTag("builder_add_col_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (bn) "কলাম যোগ করুন" else "Add Column")
                    }
                }
            }
        }

        // 3. Data Entry & Export Engine
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (bn) "সারি এন্ট্রি ও প্রিন্ট / এক্সপোর্ট" else "Row Data Entry & Multi-Format Export",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    // Row input per column (type-aware)
                    currentSchema.columns.forEach { col ->
                        val valText = activeRowDraft[col.key].orEmpty()
                        when (col.typeEnum()) {
                            BuilderFieldType.CHECKBOX -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = valText == "true",
                                        onCheckedChange = { chk ->
                                            activeRowDraft = activeRowDraft + (col.key to chk.toString())
                                        }
                                    )
                                    Text(col.label(language))
                                }
                            }
                            BuilderFieldType.YES_NO -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("${col.label(language)}:", style = MaterialTheme.typography.bodySmall)
                                    listOf(if (bn) "হ্যাঁ" else "Yes", if (bn) "না" else "No").forEach { opt ->
                                        FilterChip(
                                            selected = valText == opt,
                                            onClick = { activeRowDraft = activeRowDraft + (col.key to opt) },
                                            label = { Text(opt) }
                                        )
                                    }
                                }
                            }
                            BuilderFieldType.DROPDOWN, BuilderFieldType.STATUS -> {
                                val opts = col.dropdownOptions.ifEmpty { listOf("PENDING", "IN_PROGRESS", "COMPLETED") }
                                Column {
                                    Text(col.label(language), style = MaterialTheme.typography.labelSmall)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        opts.forEach { opt ->
                                            FilterChip(
                                                selected = valText == opt,
                                                onClick = { activeRowDraft = activeRowDraft + (col.key to opt) },
                                                label = { Text(opt) }
                                            )
                                        }
                                    }
                                }
                            }
                            BuilderFieldType.CALCULATED_FIELD -> {
                                val numMap = mapOf(
                                    "PREVIOUS" to (activeRowDraft["prev_qty"]?.toDoubleOrNull() ?: activeRowDraft["previous"]?.toDoubleOrNull() ?: 0.0),
                                    "CURRENT" to (activeRowDraft["curr_qty"]?.toDoubleOrNull() ?: activeRowDraft["current"]?.toDoubleOrNull() ?: 0.0),
                                    "TARGET" to (activeRowDraft["target"]?.toDoubleOrNull() ?: 0.0),
                                    "ACHIEVEMENT" to (activeRowDraft["achievement"]?.toDoubleOrNull() ?: 0.0)
                                )
                                val computed = ReportCalculations.evaluateColumnFormula(col.formula, numMap)
                                    ?.let { String.format(Locale.US, "%.2f", it) } ?: "N/A"
                                Text(
                                    text = "${col.label(language)} (${col.formula}): $computed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            else -> {
                                OutlinedTextField(
                                    value = valText,
                                    onValueChange = { v -> activeRowDraft = activeRowDraft + (col.key to v) },
                                    label = { Text(col.label(language) + if (col.required) " *" else "") },
                                    singleLine = col.typeEnum() != BuilderFieldType.LONG_TEXT,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val missingRequired = currentSchema.columns.firstOrNull {
                                it.required && it.typeEnum() != BuilderFieldType.SERIAL_NUMBER && activeRowDraft[it.key].isNullOrBlank()
                            }
                            if (missingRequired != null) {
                                onBannerMessage(
                                    if (bn) "বাধ্যতামূলক ঘর পূরণ করুন: ${missingRequired.label(language)}"
                                    else "Required field empty: ${missingRequired.label(language)}"
                                )
                            } else {
                                val rowIdx = currentSchema.rows.size + 1
                                val stamped = activeRowDraft.toMutableMap()
                                currentSchema.columns.filter { it.typeEnum() == BuilderFieldType.SERIAL_NUMBER }.forEach {
                                    if (stamped[it.key].isNullOrBlank()) stamped[it.key] = rowIdx.toString()
                                }
                                val updated = currentSchema.copy(rows = currentSchema.rows + stamped)
                                currentSchema = updated
                                activeRowDraft = emptyMap()
                                if (updated.id.isNotBlank()) onSaveRegister(updated)
                            }
                        },
                        enabled = canEdit
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (bn) "নতুন সারি যোগ করুন (${currentSchema.rows.size})" else "Add Register Row (${currentSchema.rows.size})")
                    }

                    // Print & Export Switches
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = blankPrintMode, onCheckedChange = { blankPrintMode = it })
                            Spacer(Modifier.width(4.dp))
                            Text(if (bn) "খালি ফর্ম প্রিন্ট" else "Blank Mode", style = MaterialTheme.typography.labelMedium)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = monochromeMode, onCheckedChange = { monochromeMode = it })
                            Spacer(Modifier.width(4.dp))
                            Text(if (bn) "সাদা-কালো প্রিন্ট" else "B&W Print", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { pdfLauncher.launch("${currentSchema.name.take(24).ifBlank { "register" }}.pdf") },
                            modifier = Modifier.testTag("builder_export_pdf_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val file = withContext(Dispatchers.IO) {
                                        RegisterPrintManager.buildCustomRegisterPdf(
                                            context = context,
                                            schema = currentSchema,
                                            language = language,
                                            paperSize = PaperSizeOption.A4,
                                            orientation = PageOrientationOption.LANDSCAPE,
                                            blankOnly = blankPrintMode,
                                            printOnlyMonochrome = monochromeMode
                                        )
                                    }
                                    RegisterPrintManager.printPdfFile(
                                        context,
                                        file,
                                        currentSchema.name.ifBlank { "Custom Register" },
                                        PrintSpec(PrintTemplateType.GENERAL_NOTEBOOK, PaperSizeOption.A4, PageOrientationOption.LANDSCAPE, printOnlyMonochrome = monochromeMode)
                                    )
                                }
                            },
                            modifier = Modifier.testTag("builder_print_pdf_button")
                        ) {
                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (bn) "প্রিন্ট" else "Print")
                        }
                        OutlinedButton(
                            onClick = { csvLauncher.launch("${currentSchema.name.take(24).ifBlank { "register" }}.csv") },
                            modifier = Modifier.testTag("builder_export_csv_button")
                        ) {
                            Icon(Icons.Filled.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("CSV (UTF-8)")
                        }
                        OutlinedButton(
                            onClick = { xlsxLauncher.launch("${currentSchema.name.take(24).ifBlank { "register" }}.xlsx") },
                            modifier = Modifier.testTag("builder_export_xlsx_button")
                        ) {
                            Icon(Icons.Filled.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Excel (.xlsx)")
                        }
                    }
                }
            }
        }

        // 4. Saved & Archived Custom Registers Search & Picker
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(if (bn) "সংরক্ষিত কাস্টম রেজিস্টার খুঁজুন..." else "Search saved custom registers...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            FilterChipStrip(
                options = listOf(
                    "ACTIVE" to if (bn) "সক্রিয়" else "Active",
                    "ARCHIVED" to if (bn) "আর্কাইভ" else "Archived",
                    "ALL" to if (bn) "সবগুলো" else "All"
                ),
                selectedKey = filterMode,
                onSelect = { filterMode = it }
            )
        }

        itemsIndexed(filteredSaved, key = { _, item -> item.id }) { _, reg ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { currentSchema = reg }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(reg.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${reg.category} • ${reg.columns.size} cols • ${reg.rows.size} rows • ${reg.sharedScope}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (canEdit && reg.id.isNotBlank()) {
                        IconButton(
                            onClick = { onDeleteRegister(reg.id) },
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete Register", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
