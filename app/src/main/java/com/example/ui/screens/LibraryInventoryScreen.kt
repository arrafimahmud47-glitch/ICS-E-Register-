package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.LibraryBookRecord
import com.example.data.model.LibraryInventoryEngine
import com.example.data.model.UserRole
import com.example.export.RegisterExportManager
import com.example.print.PageOrientationOption
import com.example.print.PaperSizeOption
import com.example.print.PrintSpec
import com.example.print.PrintTemplateType
import com.example.print.RegisterPrintManager
import com.example.print.RegisterPrintPayload
import com.example.ui.i18n.BilingualStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.DeepRoyalBlue
import com.example.ui.theme.MutedGold
import com.example.ui.theme.StatusExpense
import com.example.ui.theme.StatusIncome
import com.example.ui.theme.StatusWarning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LibraryInventoryScreen(
    language: AppLanguage,
    workspaceName: String,
    workspaceId: String,
    userRole: UserRole,
    books: List<LibraryBookRecord>,
    onSaveBook: (LibraryBookRecord) -> Unit,
    onDeleteBook: (String) -> Unit,
    onPrintLibraryLedger: () -> Unit,
    onBannerMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = BilingualStrings.get(language)
    val bn = language == AppLanguage.BENGALI
    val canEdit = userRole.canEdit()

    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("ALL") }
    var stockFilter by remember { mutableStateOf("ALL") }
    var editingBook by remember { mutableStateOf<LibraryBookRecord?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }

    val summary = remember(books) { LibraryInventoryEngine.computeSummary(books) }
    val categories = remember(books, bn) {
        val base = if (bn) LibraryInventoryEngine.defaultCategoriesBn else LibraryInventoryEngine.defaultCategoriesEn
        (base + books.map { it.category }.filter { it.isNotBlank() }).distinct()
    }
    val filteredBooks = remember(books, searchQuery, categoryFilter, stockFilter) {
        LibraryInventoryEngine.filterBooks(
            books = books,
            query = searchQuery,
            categoryFilter = categoryFilter,
            stockFilter = stockFilter
        )
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    val spec = PrintSpec(
                        template = PrintTemplateType.LIBRARY_REGISTER,
                        paperSize = PaperSizeOption.A4,
                        orientation = PageOrientationOption.LANDSCAPE,
                        language = language,
                        workspaceName = workspaceName,
                        dateRangeLabel = "Library Inventory"
                    )
                    val file = RegisterPrintManager.buildPdfFile(
                        context = context,
                        spec = spec,
                        payload = RegisterPrintPayload(libraryBooks = filteredBooks)
                    )
                    RegisterPrintManager.copyPdfToUri(context, file, uri)
                }
                onBannerMessage(
                    res.fold(
                        onSuccess = { if (bn) "পাঠাগার রেজিস্টার PDF সংরক্ষিত হয়েছে" else "Library PDF saved" },
                        onFailure = { it.localizedMessage ?: "PDF export failed" }
                    )
                )
            }
        }
    }

    val xlsxExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    val headers = if (bn) {
                        listOf("রেফারেন্স", "বইয়ের শিরোনাম", "বিভাগ", "মোট কপি", "উপলব্ধ", "ইস্যুকৃত", "ফেরত", "ক্ষতিগ্রস্ত/নিখোঁজ", "নোট")
                    } else {
                        listOf("Ref Code", "Book Title", "Category", "Total", "Available", "Issued", "Returned", "Damaged/Missing", "Notes")
                    }
                    val rows = filteredBooks.map { b ->
                        listOf(
                            b.refCode,
                            b.title,
                            b.category,
                            b.totalCopies.toString(),
                            b.availableCopies.toString(),
                            b.issuedCopies.toString(),
                            b.returnedCopies.toString(),
                            b.damagedOrMissingCopies.toString(),
                            b.notes
                        )
                    }
                    val bytes = RegisterExportManager.buildXlsxBytes("Library Inventory", headers, rows)
                    RegisterExportManager.writeBytesToUri(context, uri, bytes)
                }
                onBannerMessage(
                    res.fold(
                        onSuccess = { if (bn) "পাঠাগার রেজিস্টার Excel (.xlsx) সংরক্ষিত হয়েছে" else "Library Excel (.xlsx) saved" },
                        onFailure = { it.localizedMessage ?: "XLSX export failed" }
                    )
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_inventory_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary KPI Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.libraryInventory,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = DeepRoyalBlue
                            )
                            Text(
                                text = if (bn) "বইয়ের তালিকা, কপি নিয়ন্ত্রণ ও মজুদ ব্যবস্থাপনা" else "Book catalog, copy balances & inventory tracking",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (canEdit) {
                            Button(
                                onClick = {
                                    editingBook = LibraryBookRecord(
                                        refCode = "LIB-${(books.size + 1).toString().padStart(3, '0')}",
                                        category = categories.firstOrNull() ?: "General Reference",
                                        workspaceId = workspaceId
                                    )
                                    showEditorDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                                modifier = Modifier.testTag("library_add_book_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (bn) "বই যোগ করুন" else "Add Book")
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        LibraryStatChip(if (bn) "শিরোনাম" else "Titles", summary.totalTitles.toString(), DeepRoyalBlue, Modifier.weight(1f))
                        LibraryStatChip(if (bn) "মোট কপি" else "Total", summary.totalCopies.toString(), DeepForestGreen, Modifier.weight(1f))
                        LibraryStatChip(if (bn) "উপলব্ধ" else "Avail.", summary.availableCopies.toString(), StatusIncome, Modifier.weight(1f))
                        LibraryStatChip(if (bn) "ইস্যু" else "Issued", summary.issuedCopies.toString(), MutedGold, Modifier.weight(1f))
                        LibraryStatChip(if (bn) "ক্ষতি/নিখোঁজ" else "Damaged", summary.damagedOrMissingCopies.toString(), StatusExpense, Modifier.weight(1f))
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pdfExportLauncher.launch("e_register_library_inventory.pdf") },
                            modifier = Modifier.testTag("library_export_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (bn) "PDF ডাউনলোড" else "Export PDF")
                        }
                        OutlinedButton(
                            onClick = { xlsxExportLauncher.launch("e_register_library_inventory.xlsx") },
                            modifier = Modifier.testTag("library_export_xlsx_button")
                        ) {
                            Icon(Icons.Filled.TableView, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (bn) "Excel (.xlsx)" else "Export XLSX")
                        }
                        OutlinedButton(
                            onClick = onPrintLibraryLedger,
                            modifier = Modifier.testTag("library_open_print_center_button")
                        ) {
                            Text(strings.printCenter)
                        }
                    }
                }
            }
        }

        // Search & Filter Controls
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    label = { Text(if (bn) "বইয়ের নাম, রেফারেন্স বা বিভাগ খুঁজুন" else "Search book title, ref code, or category") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_search_input")
                )

                val stockOptions = listOf(
                    "ALL" to (if (bn) "সকল সক্রিয়" else "Active"),
                    "AVAILABLE" to (if (bn) "উপলব্ধ" else "Available"),
                    "ISSUED" to (if (bn) "ইস্যুকৃত" else "Issued"),
                    "DAMAGED" to (if (bn) "ক্ষতিগ্রস্ত/নিখোঁজ" else "Damaged"),
                    "ARCHIVED" to (if (bn) "আর্কাইভ" else "Archived")
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    stockOptions.forEach { (key, label) ->
                        FilterChip(
                            selected = stockFilter == key,
                            onClick = { stockFilter = key },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("library_stock_filter_${key.lowercase()}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = categoryFilter == "ALL",
                        onClick = { categoryFilter = "ALL" },
                        label = { Text(strings.allFilter, style = MaterialTheme.typography.labelSmall) }
                    )
                    categories.forEach { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        if (filteredBooks.isEmpty()) {
            item {
                EmptyRegisterState(
                    title = if (bn) "কোনো বইয়ের রেকর্ড পাওয়া যায়নি" else "No Library Books Found",
                    hint = if (bn) "'বই যোগ করুন' বাটনে চাপ দিয়ে পাঠাগারের ক্যাটালগ শুরু করুন।" else "Tap 'Add Book' to start indexing your library catalog.",
                    icon = Icons.Filled.MenuBook
                )
            }
        } else {
            items(filteredBooks, key = { it.id.ifBlank { "${it.refCode}_${it.title}" } }) { book ->
                val (countsValid, validationMsg) = LibraryInventoryEngine.validateBookCounts(book)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (countsValid) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_book_card_${book.refCode}")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.Book, contentDescription = null, tint = DeepForestGreen, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(book.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${book.refCode} • ${book.category}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (canEdit) {
                                Row {
                                    IconButton(
                                        onClick = {
                                            editingBook = book
                                            showEditorDialog = true
                                        },
                                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = strings.edit)
                                    }
                                    if (book.id.isNotBlank()) {
                                        IconButton(
                                            onClick = { onDeleteBook(book.id) },
                                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        ) {
                                            Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CopyBadge(if (bn) "মোট: ${book.totalCopies}" else "Total: ${book.totalCopies}")
                            CopyBadge(if (bn) "উপলব্ধ: ${book.availableCopies}" else "Avail: ${book.availableCopies}")
                            CopyBadge(if (bn) "ইস্যু: ${book.issuedCopies}" else "Issued: ${book.issuedCopies}")
                            CopyBadge(if (bn) "ফেরত: ${book.returnedCopies}" else "Returned: ${book.returnedCopies}")
                            if (book.damagedOrMissingCopies > 0) {
                                CopyBadge(if (bn) "ক্ষতি/নিখোঁজ: ${book.damagedOrMissingCopies}" else "Dmg/Lost: ${book.damagedOrMissingCopies}", isWarning = true)
                            }
                        }

                        if (!countsValid) {
                            Text(
                                text = validationMsg,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (book.notes.isNotBlank()) {
                            Text(
                                text = book.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditorDialog && editingBook != null) {
        LibraryBookEditorDialog(
            language = language,
            initialBook = editingBook!!,
            categories = categories,
            onDismiss = { showEditorDialog = false },
            onSave = { saved ->
                onSaveBook(saved)
                showEditorDialog = false
            }
        )
    }
}

@Composable
private fun LibraryStatChip(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.1f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun CopyBadge(text: String, isWarning: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isWarning) StatusExpense.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (isWarning) StatusExpense else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun LibraryBookEditorDialog(
    language: AppLanguage,
    initialBook: LibraryBookRecord,
    categories: List<String>,
    onDismiss: () -> Unit,
    onSave: (LibraryBookRecord) -> Unit
) {
    val bn = language == AppLanguage.BENGALI
    val strings = BilingualStrings.get(language)
    var title by remember { mutableStateOf(initialBook.title) }
    var refCode by remember { mutableStateOf(initialBook.refCode) }
    var category by remember { mutableStateOf(initialBook.category) }
    var totalStr by remember { mutableStateOf(initialBook.totalCopies.toString()) }
    var availStr by remember { mutableStateOf(initialBook.availableCopies.toString()) }
    var issuedStr by remember { mutableStateOf(initialBook.issuedCopies.toString()) }
    var returnedStr by remember { mutableStateOf(initialBook.returnedCopies.toString()) }
    var damagedStr by remember { mutableStateOf(initialBook.damagedOrMissingCopies.toString()) }
    var notes by remember { mutableStateOf(initialBook.notes) }
    var archived by remember { mutableStateOf(initialBook.archived) }

    val candidate = initialBook.copy(
        title = title,
        refCode = refCode,
        category = category,
        totalCopies = totalStr.toLongOrNull() ?: -1L,
        availableCopies = availStr.toLongOrNull() ?: -1L,
        issuedCopies = issuedStr.toLongOrNull() ?: -1L,
        returnedCopies = returnedStr.toLongOrNull() ?: -1L,
        damagedOrMissingCopies = damagedStr.toLongOrNull() ?: -1L,
        notes = notes,
        archived = archived
    )
    val (isValid, validationError) = LibraryInventoryEngine.validateBookCounts(candidate)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialBook.id.isBlank()) (if (bn) "নতুন বই যোগ" else "Add Library Book") else (if (bn) "বইয়ের তথ্য সম্পাদনা" else "Edit Library Book")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(if (bn) "বইয়ের শিরোনাম *" else "Book Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("library_dialog_title"))
                OutlinedTextField(value = refCode, onValueChange = { refCode = it }, label = { Text(if (bn) "রেফারেন্স কোড *" else "Reference Code *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text(if (bn) "বিভাগ" else "Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.take(5).forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = totalStr, onValueChange = { totalStr = it }, label = { Text(if (bn) "মোট" else "Total") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = availStr, onValueChange = { availStr = it }, label = { Text(if (bn) "উপলব্ধ" else "Avail.") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = issuedStr, onValueChange = { issuedStr = it }, label = { Text(if (bn) "ইস্যু" else "Issued") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = returnedStr, onValueChange = { returnedStr = it }, label = { Text(if (bn) "ফেরত" else "Returned") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = damagedStr, onValueChange = { damagedStr = it }, label = { Text(if (bn) "ক্ষতি/নিখোঁজ" else "Dmg/Lost") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(if (bn) "নোট" else "Notes") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.archivedFilter, style = MaterialTheme.typography.bodySmall)
                    Switch(checked = archived, onCheckedChange = { archived = it })
                }
                if (!isValid) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(validationError, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(candidate) },
                enabled = isValid,
                modifier = Modifier.testTag("library_dialog_save_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
