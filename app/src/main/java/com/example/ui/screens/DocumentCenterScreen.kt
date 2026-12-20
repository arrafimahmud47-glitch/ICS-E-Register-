package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AppLanguage
import com.example.data.model.ArchiveDocument
import com.example.data.model.ArchiveFileType
import com.example.data.model.DocumentCategory
import com.example.data.model.DocumentVersionRecord
import com.example.data.model.PendingUploadItem
import com.example.data.model.PendingUploadStatus
import com.example.data.model.Phase6VerificationUtils
import com.example.data.model.SharedScope
import com.example.data.model.StorageQuotaMetrics
import com.example.data.model.UserRole
import com.example.ui.i18n.BilingualStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.MutedGold
import com.example.ui.theme.StatusExpense
import com.example.ui.theme.StatusIncome
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.OptimizedUploadResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DocumentArchiveScreen(
    language: AppLanguage,
    userRole: UserRole,
    documents: List<ArchiveDocument>,
    quotaMetrics: StorageQuotaMetrics,
    pendingUploads: List<PendingUploadItem>,
    uploadProgress: Float?,
    onOptimizePickedFile: suspend (Uri, Boolean, String) -> Result<OptimizedUploadResult>,
    onSaveDocument: (ArchiveDocument, String, Boolean) -> Unit,
    onDeleteDocument: (String) -> Unit,
    onRestoreVersion: (ArchiveDocument, DocumentVersionRecord, String) -> Unit,
    onSyncPendingUploads: () -> Unit,
    onResolveUploadKeepLocal: (PendingUploadItem) -> Unit,
    onResolveUploadDiscard: (String) -> Unit,
    onOpenScanner: () -> Unit,
    onOpenPdfViewer: (ArchiveDocument) -> Unit,
    onOpenQrVerify: (ArchiveDocument) -> Unit,
    onOpenGlobalSearch: () -> Unit,
    onPrintIndex: () -> Unit,
    onBannerMessage: (String) -> Unit,
    canLoadMore: Boolean = false,
    onLoadMore: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = BilingualStrings.get(language)
    val bn = language == AppLanguage.BENGALI
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryKey by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }

    var editingDoc by remember { mutableStateOf<ArchiveDocument?>(null) }
    var previewDoc by remember { mutableStateOf<ArchiveDocument?>(null) }
    var versionDoc by remember { mutableStateOf<ArchiveDocument?>(null) }
    var deleteCandidate by remember { mutableStateOf<ArchiveDocument?>(null) }
    var exportSourceDoc by remember { mutableStateOf<ArchiveDocument?>(null) }
    var uploadError by remember { mutableStateOf<String?>(null) }
    var duplicateWarning by remember { mutableStateOf<String?>(null) }

    val exportDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { targetUri ->
        val src = exportSourceDoc
        exportSourceDoc = null
        if (targetUri != null && src != null && src.uriString.isNotBlank()) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val srcUri = Uri.parse(src.uriString)
                        context.contentResolver.openInputStream(srcUri)?.use { input ->
                            context.contentResolver.openOutputStream(targetUri)?.use { output ->
                                input.copyTo(output)
                            }
                        } != null
                    }.getOrDefault(false)
                }
                onBannerMessage(
                    if (ok) (if (bn) "ফাইল ডাউনলোড সম্পন্ন" else "File downloaded successfully")
                    else (if (bn) "মূল ফাইলটি ডিভাইসে পাওয়া যায়নি" else "Original file not accessible on device")
                )
            }
        }
    }

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            var displayName = "document"
            var sizeBytes = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: "document"
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                }
            }
            val ext = displayName.substringAfterLast('.', "PDF").uppercase(Locale.US)
            val fileType = ArchiveFileType.entries.firstOrNull { it.name == ext }
            if (fileType == null) {
                uploadError = if (bn) {
                    "অসমর্থিত ফাইল ধরন ($ext)। অনুমোদিত: PDF, JPG, JPEG, PNG, DOCX, XLSX, TXT"
                } else {
                    "Unsupported file type ($ext). Allowed: PDF, JPG, JPEG, PNG, DOCX, XLSX, TXT"
                }
            } else if (sizeBytes > 26_214_400L) {
                uploadError = if (bn) "ফাইল ২৫ মেগাবাইটের বেশি হতে পারবে না।" else "File exceeds 25 MB limit."
            } else {
                val isImage = fileType in setOf(ArchiveFileType.JPG, ArchiveFileType.JPEG, ArchiveFileType.PNG)
                uploadError = null
                duplicateWarning = null
                scope.launch {
                    val optRes = onOptimizePickedFile(uri, isImage, fileType.name)
                    optRes.fold(
                        onSuccess = { opt ->
                            if (opt.duplicateDocTitle != null) {
                                duplicateWarning = if (bn) {
                                    "সতর্কতা: একই ফাইল ইতিমধ্যে '${opt.duplicateDocTitle}' নামে আর্কাইভে রয়েছে!"
                                } else {
                                    "Duplicate detected: Matches '${opt.duplicateDocTitle}' (SHA-256)."
                                }
                            }
                            editingDoc = ArchiveDocument(
                                title = displayName.substringBeforeLast('.'),
                                refNumber = "DOC-${today.take(4)}-${(documents.size + 1).toString().padStart(3, '0')}",
                                category = if (isImage) DocumentCategory.IMAGES.key else DocumentCategory.ADMINISTRATIVE_DOCUMENTS.key,
                                fileType = fileType.name,
                                fileSizeBytes = opt.originalBytes.coerceAtLeast(1L),
                                compressedSizeBytes = opt.compressedBytes,
                                contentHash = opt.contentHash,
                                uploadDate = today,
                                uriString = opt.storedUriString,
                                languageCode = language.code
                            )
                        },
                        onFailure = { err -> uploadError = err.localizedMessage ?: "File validation failed" }
                    )
                }
            }
        }
    }

    val filtered = remember(documents, searchQuery, selectedCategoryKey, showArchived) {
        documents.filter { d ->
            val archiveMatch = if (selectedCategoryKey == DocumentCategory.ARCHIVED_DOCUMENTS.key) {
                d.archived
            } else {
                d.archived == showArchived
            }
            val catMatch = selectedCategoryKey.isBlank() ||
                selectedCategoryKey == DocumentCategory.ARCHIVED_DOCUMENTS.key ||
                d.category.equals(selectedCategoryKey, ignoreCase = true)
            val queryMatch = searchQuery.isBlank() ||
                d.title.contains(searchQuery, ignoreCase = true) ||
                d.refNumber.contains(searchQuery, ignoreCase = true) ||
                d.category.contains(searchQuery, ignoreCase = true) ||
                d.description.contains(searchQuery, ignoreCase = true)
            archiveMatch && catMatch && queryMatch
        }
    }

    Scaffold(
        floatingActionButton = {
            if (userRole.canEdit()) {
                FloatingActionButton(
                    onClick = {
                        docPickerLauncher.launch(
                            arrayOf(
                                "application/pdf",
                                "image/jpeg",
                                "image/png",
                                "text/plain",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                            )
                        )
                    },
                    containerColor = DeepForestGreen,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("upload_document_fab")
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = strings.newEntry)
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .testTag("document_center_list"),
            contentPadding = PaddingValues(top = 10.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Storage Management Quota Dashboard Card
            item {
                val indexedMb = quotaMetrics.indexedBytes / (1024f * 1024f)
                val localKb = quotaMetrics.localCacheBytes / 1024L
                val savedKb = quotaMetrics.savedByCompressionBytes / 1024L
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Storage, contentDescription = null, tint = DeepForestGreen, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (bn) "স্টোরেজ ও কোটা ড্যাশবোর্ড" else "Storage Quota Dashboard",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "${quotaMetrics.totalDocumentsCount} docs • ${"%.2f".format(indexedMb)} / 500 MB",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = DeepForestGreen
                            )
                        }
                        LinearProgressIndicator(
                            progress = { quotaMetrics.usageFraction.coerceAtLeast(0.02f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = if (bn) {
                                "লোকাল ক্যাশ: ${localKb} KB | কম্প্রেশন সাশ্রয়: ${savedKb} KB | যাচাইকৃত: ${quotaMetrics.approvedVerifiedCount} | বাকেট: ${quotaMetrics.storageBucketName} (সর্বোচ্চ ২৫ MB/ফাইল)"
                            } else {
                                "Local cache: ${localKb} KB | Saved: ${savedKb} KB | Verified: ${quotaMetrics.approvedVerifiedCount} | Target: ${quotaMetrics.storageBucketName} (max 25 MB/file)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (uploadProgress != null) {
                            LinearProgressIndicator(progress = { uploadProgress }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            // 2. Pending Offline Upload Queue & Conflict Card
            if (pendingUploads.isNotEmpty()) {
                item {
                    val conflicts = pendingUploads.count { it.statusEnum() == PendingUploadStatus.CONFLICT }
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (conflicts > 0) StatusWarning.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                        ),
                        border = BorderStroke(1.dp, if (conflicts > 0) StatusWarning else MutedGold)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (conflicts > 0) Icons.Filled.Warning else Icons.Filled.CloudSync,
                                        contentDescription = null,
                                        tint = if (conflicts > 0) StatusWarning else DeepForestGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (bn) "অফলাইন কিউ (${pendingUploads.size}) • দ্বন্দ্ব: $conflicts"
                                        else "Offline Queue (${pendingUploads.size}) • Conflicts: $conflicts",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Button(
                                    onClick = onSyncPendingUploads,
                                    colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text(strings.syncNow, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            pendingUploads.forEach { item ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("${item.title} (${item.refNumber})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                        if (item.statusEnum() == PendingUploadStatus.CONFLICT) {
                                            Text(item.conflictReason, style = MaterialTheme.typography.labelSmall, color = StatusExpense)
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(onClick = { onResolveUploadKeepLocal(item) }) {
                                                    Text(strings.keepLocal, style = MaterialTheme.typography.labelSmall)
                                                }
                                                TextButton(onClick = { onResolveUploadDiscard(item.localId) }) {
                                                    Text(if (bn) "বাতিল করুন" else "Discard Local", style = MaterialTheme.typography.labelSmall)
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

            // 3. Action Strip (Scanner + Global Search + Search Bar + Print Index)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onOpenScanner,
                            colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                            modifier = Modifier.weight(1f).testTag("open_doc_scanner_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.docScanner, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenGlobalSearch,
                            modifier = Modifier.weight(1f).testTag("open_global_search_button")
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.globalSearch, maxLines = 1)
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(strings.searchHint) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onPrintIndex) {
                            Icon(Icons.Filled.Print, contentDescription = strings.printNow)
                        }
                    }

                    if (uploadError != null) Text(uploadError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                    if (duplicateWarning != null) Text(duplicateWarning!!, color = StatusWarning, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)

                    // 9 Document Categories Strip
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategoryKey.isBlank() && !showArchived,
                            onClick = {
                                selectedCategoryKey = ""
                                showArchived = false
                            },
                            label = { Text(strings.allFilter) }
                        )
                        DocumentCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategoryKey == cat.key,
                                onClick = {
                                    selectedCategoryKey = cat.key
                                    showArchived = (cat == DocumentCategory.ARCHIVED_DOCUMENTS)
                                },
                                label = { Text(cat.label(language)) }
                            )
                        }
                    }

                    if (userRole.canEdit()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                editingDoc = ArchiveDocument(
                                    refNumber = "DOC-${today.take(4)}-${(documents.size + 1).toString().padStart(3, '0')}",
                                    category = selectedCategoryKey.ifBlank { DocumentCategory.ADMINISTRATIVE_DOCUMENTS.key },
                                    uploadDate = today,
                                    languageCode = language.code
                                )
                            }) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (bn) "ম্যানুয়াল এন্ট্রি" else "Add Metadata Entry")
                            }
                            FilterChip(
                                selected = showArchived,
                                onClick = { showArchived = !showArchived },
                                label = { Text(strings.archivedFilter) }
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyRegisterState(strings.emptyStateTitle, strings.emptyStateHint, Icons.Filled.FolderOpen)
                }
            } else {
                items(filtered, key = { it.id }) { doc ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = MutedGold.copy(alpha = 0.25f)) {
                                        Text(
                                            "${doc.fileType} • ${doc.refNumber} • v${doc.versionNumber}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (doc.approvalStatus == "APPROVED") StatusIncome.copy(alpha = 0.16f)
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            doc.approvalStatus,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (doc.approvalStatus == "APPROVED") StatusIncome else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (doc.isFinancialLocked) {
                                        Icon(Icons.Filled.Lock, contentDescription = "Financial protected", modifier = Modifier.size(14.dp), tint = StatusWarning)
                                    }
                                }
                                Text("${(doc.fileSizeBytes / 1024L).coerceAtLeast(1L)} KB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(doc.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (doc.description.isNotBlank()) {
                                Text(doc.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                            }
                            Text(
                                "${doc.category} • ${BilingualStrings.formatDateDisplay(doc.uploadDate, language)} • ${doc.languageCode.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                if (doc.fileType.equals("PDF", ignoreCase = true) && doc.uriString.isNotBlank()) {
                                    IconButton(onClick = { onOpenPdfViewer(doc) }) {
                                        Icon(Icons.Filled.PictureAsPdf, contentDescription = strings.pdfViewer, tint = DeepForestGreen)
                                    }
                                } else {
                                    IconButton(onClick = { previewDoc = doc }) {
                                        Icon(Icons.Filled.Visibility, contentDescription = "Preview")
                                    }
                                }
                                IconButton(onClick = { onOpenQrVerify(doc) }) {
                                    Icon(Icons.Filled.QrCode2, contentDescription = strings.qrVerify, tint = DeepForestGreen)
                                }
                                IconButton(onClick = { versionDoc = doc }) {
                                    Icon(Icons.Filled.History, contentDescription = "Version History")
                                }
                                if (doc.uriString.isNotBlank()) {
                                    IconButton(onClick = {
                                        exportSourceDoc = doc
                                        exportDocLauncher.launch("${doc.title.take(24).ifBlank { "document" }}.${doc.fileType.lowercase()}")
                                    }) {
                                        Icon(Icons.Filled.Download, contentDescription = "Download")
                                    }
                                    IconButton(onClick = { shareDocumentFile(context, doc, onBannerMessage) }) {
                                        Icon(Icons.Filled.Share, contentDescription = "Share")
                                    }
                                }
                                if (userRole.canEdit()) {
                                    IconButton(onClick = {
                                        val note = if (doc.archived) "Restored from archive" else "Moved to archive"
                                        onSaveDocument(doc.copy(archived = !doc.archived), note, false)
                                    }) {
                                        Icon(
                                            imageVector = if (doc.archived) Icons.Filled.RestoreFromTrash else Icons.Filled.Archive,
                                            contentDescription = if (doc.archived) "Restore" else strings.archivedFilter
                                        )
                                    }
                                    IconButton(onClick = { editingDoc = doc }) {
                                        Icon(Icons.Filled.Edit, contentDescription = strings.edit)
                                    }
                                    IconButton(onClick = { deleteCandidate = doc }) {
                                        Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
                if (canLoadMore) {
                    item {
                        OutlinedButton(
                            onClick = onLoadMore,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .testTag("load_more_documents_button")
                        ) {
                            Text(if (bn) "আরও নথি লোড করুন" else "Load More Documents")
                        }
                    }
                }
            }
        }
    }

    // Create / Edit Dialog (with Financial/Approved Mandatory Correction Reason + Offline Queue toggle)
    editingDoc?.let { initial ->
        var title by remember { mutableStateOf(initial.title) }
        var refNumber by remember { mutableStateOf(initial.refNumber) }
        var description by remember { mutableStateOf(initial.description) }
        var category by remember { mutableStateOf(initial.category) }
        var fileType by remember { mutableStateOf(initial.fileTypeEnum()) }
        var sharedScope by remember { mutableStateOf(initial.sharedScopeEnum()) }
        var revisionNote by remember { mutableStateOf("") }
        var saveOfflineQueue by remember { mutableStateOf(false) }
        var err by remember { mutableStateOf<String?>(null) }
        val requiresReason = initial.id.isNotBlank() && Phase6VerificationUtils.isCorrectionReasonRequired(initial)

        AlertDialog(
            onDismissRequest = { editingDoc = null },
            title = { Text(if (initial.id.isBlank()) strings.newEntry else strings.edit) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (err != null) Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                    if (duplicateWarning != null) Text(duplicateWarning!!, color = StatusWarning, style = MaterialTheme.typography.labelSmall)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(if (bn) "নথির শিরোনাম *" else "Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = refNumber, onValueChange = { refNumber = it }, label = { Text(if (bn) "রেফারেন্স নং *" else "Reference No *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text(if (bn) "বিবরণ" else "Description") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = revisionNote,
                        onValueChange = { revisionNote = it },
                        label = {
                            Text(
                                if (requiresReason) (if (bn) "সংশোধনের কারণ (আবশ্যিক) *" else "Correction Reason (Required) *")
                                else (if (bn) "সংস্করণ নোট" else "Version Note")
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(if (bn) "বিভাগ" else "Category", style = MaterialTheme.typography.labelSmall)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DocumentCategory.entries.filter { it != DocumentCategory.ARCHIVED_DOCUMENTS }.forEach { cat ->
                            FilterChip(selected = category == cat.key, onClick = { category = cat.key }, label = { Text(cat.label(language)) })
                        }
                    }
                    Text(if (bn) "ফরম্যাট ও অনুমতি" else "Format & Scope", style = MaterialTheme.typography.labelSmall)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ArchiveFileType.entries.forEach { ft ->
                            FilterChip(selected = fileType == ft, onClick = { fileType = ft }, label = { Text(ft.name) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SharedScope.entries.forEach { sc ->
                            FilterChip(selected = sharedScope == sc, onClick = { sharedScope = sc }, label = { Text(sc.name) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = saveOfflineQueue,
                            onClick = { saveOfflineQueue = !saveOfflineQueue },
                            label = { Text(if (bn) "অফলাইন কিউতে রাখুন" else "Queue Offline") }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.trim().isEmpty()) { err = strings.titleRequiredError; return@Button }
                    if (refNumber.trim().isEmpty()) { err = strings.refRequiredError; return@Button }
                    if (requiresReason && revisionNote.trim().isEmpty()) {
                        err = if (bn) "অনুমোদিত বা আর্থিক নথি সংশোধনে কারণ উল্লেখ করা বাধ্যতামূলক।" else "Reason is required for financial/approved documents."
                        return@Button
                    }
                    onSaveDocument(
                        initial.copy(
                            title = title,
                            refNumber = refNumber,
                            description = description,
                            category = category,
                            fileType = fileType.name,
                            sharedScope = sharedScope.name
                        ),
                        revisionNote,
                        saveOfflineQueue
                    )
                    editingDoc = null
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { editingDoc = null }) { Text(strings.cancel) } }
        )
    }

    // Version History, Compare & Restore Dialog
    versionDoc?.let { doc ->
        val versions = remember(doc.id, doc.documentVersions) {
            doc.parsedVersionRecords().sortedByDescending { it.versionNumber }
        }
        var restoreReason by remember { mutableStateOf("") }
        var compareResult by remember { mutableStateOf<List<String>>(emptyList()) }

        AlertDialog(
            onDismissRequest = { versionDoc = null },
            title = { Text(if (bn) "সংস্করণ ইতিহাস: ${doc.title}" else "Version History: ${doc.title}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (bn) "বর্তমান সংস্করণ: v${doc.versionNumber} (${doc.approvalStatus})"
                        else "Current: v${doc.versionNumber} (${doc.approvalStatus})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (versions.size >= 2) {
                        OutlinedButton(onClick = {
                            compareResult = Phase6VerificationUtils.compareVersions(versions[1], versions[0])
                        }) {
                            Text(if (bn) "সর্বশেষ ২টি সংস্করণ তুলনা করুন" else "Compare Latest 2 Versions")
                        }
                        compareResult.forEach { diff ->
                            Text("• $diff", style = MaterialTheme.typography.labelSmall, color = DeepForestGreen)
                        }
                    }
                    HorizontalDivider()
                    OutlinedTextField(
                        value = restoreReason,
                        onValueChange = { restoreReason = it },
                        label = { Text(if (bn) "পুনরুদ্ধারের কারণ (Restore-এর আগে)" else "Reason for version restore") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (versions.isEmpty()) {
                        Text(if (bn) "এখনো কোনো পূর্ব সংস্করণ নেই।" else "No prior versions recorded yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        versions.forEach { ver ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("v${ver.versionNumber} • ${ver.approvalStatus}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                        Text(ver.updatedLabel, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text(ver.title, style = MaterialTheme.typography.bodySmall)
                                    Text(ver.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (userRole.canEdit() && ver.versionNumber < doc.versionNumber) {
                                        TextButton(onClick = {
                                            if (restoreReason.isBlank()) {
                                                onBannerMessage(if (bn) "পুনরুদ্ধারের কারণ লিখুন" else "Enter restore reason first")
                                            } else {
                                                onRestoreVersion(doc, ver, restoreReason)
                                                versionDoc = null
                                            }
                                        }) {
                                            Text(if (bn) "এই সংস্করণে ফিরুন" else "Restore This Version")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { versionDoc = null }) { Text("OK") } }
        )
    }

    previewDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { previewDoc = null },
            title = { Text(doc.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${doc.refNumber} • ${doc.fileType} • ${doc.category} • v${doc.versionNumber}")
                    if ((doc.fileTypeEnum() in setOf(ArchiveFileType.JPG, ArchiveFileType.JPEG, ArchiveFileType.PNG)) && doc.uriString.isNotBlank()) {
                        AsyncImage(
                            model = doc.uriString,
                            contentDescription = doc.title,
                            modifier = Modifier.fillMaxWidth().height(220.dp),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("${doc.fileType} Document", fontWeight = FontWeight.Bold)
                                    Text("Size: ${(doc.fileSizeBytes / 1024L).coerceAtLeast(1L)} KB • Scope: ${doc.sharedScope}", style = MaterialTheme.typography.bodySmall)
                                    if (doc.contentHash.isNotBlank()) {
                                        Text("SHA-256: ${doc.contentHash.take(20)}...", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { previewDoc = null }) { Text("OK") } }
        )
    }

    deleteCandidate?.let { candidate ->
        ConfirmActionDialog(
            title = strings.delete,
            message = "${strings.confirmDelete}\n(${candidate.title})",
            confirmText = strings.delete,
            cancelText = strings.cancel,
            onConfirm = {
                onDeleteDocument(candidate.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}
