package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterBAndW
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.model.AdminWorkspace
import com.example.data.model.AppLanguage
import com.example.data.model.DocumentCategory
import com.example.data.model.ScannedPageDraft
import com.example.data.model.UserRole
import com.example.print.MultiPageScannerEngine
import com.example.ui.i18n.BilingualStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.MutedGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun DocumentScannerScreen(
    language: AppLanguage,
    userRole: UserRole,
    workspaces: List<AdminWorkspace>,
    activeWorkspaceId: String,
    uploadProgress: Float?,
    onSaveMultiPagePdf: (
        drafts: List<ScannedPageDraft>,
        title: String,
        refNumber: String,
        category: String,
        workspaceId: String,
        description: String
    ) -> Unit,
    onOpenArchive: () -> Unit,
    onBannerMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = BilingualStrings.get(language)
    val bn = language == AppLanguage.BENGALI
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    val pages = remember { mutableStateListOf<ScannedPageDraft>() }
    var selectedIdx by remember { mutableIntStateOf(0) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var showConfirmSaveDialog by remember { mutableStateOf(false) }

    var docTitle by remember { mutableStateOf(if (bn) "স্ক্যানকৃত রেজিস্টার নথি" else "Scanned Register Document") }
    var docRef by remember { mutableStateOf("SCAN-${today.replace("-", "")}-${(10..99).random()}") }
    var docCategory by remember { mutableStateOf(DocumentCategory.SCANNED_DOCUMENTS.key) }
    var docDesc by remember { mutableStateOf("") }
    var selectedWsId by remember(activeWorkspaceId) { mutableStateOf(activeWorkspaceId.ifBlank { "default" }) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = pendingCaptureUri
        if (ok && uri != null) {
            pages.add(
                ScannedPageDraft(
                    pageId = UUID.randomUUID().toString().take(8),
                    sourceUriString = uri.toString()
                )
            )
            selectedIdx = (pages.size - 1).coerceAtLeast(0)
        }
    }

    fun launchCameraCapture() {
        val dir = File(context.cacheDir, "scanner_captures").apply { mkdirs() }
        val file = File(dir, "scan_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingCaptureUri = uri
        cameraLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            onBannerMessage(
                if (bn) "ক্যামেরা অনুমতি বাতিল হয়েছে; গ্যালারি থেকে ছবি নির্বাচন করুন"
                else "Camera permission denied — pick pages from gallery instead"
            )
        }
    }

    val galleryMultiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { u ->
                pages.add(
                    ScannedPageDraft(
                        pageId = UUID.randomUUID().toString().take(8),
                        sourceUriString = u.toString()
                    )
                )
            }
            selectedIdx = (pages.size - 1).coerceAtLeast(0)
        }
    }

    val activeDraft = pages.getOrNull(selectedIdx.coerceIn(0, (pages.size - 1).coerceAtLeast(0)))

    LaunchedEffect(activeDraft) {
        if (activeDraft == null) {
            previewBitmap = null
        } else {
            previewBitmap = withContext(Dispatchers.IO) {
                MultiPageScannerEngine.loadScaledSourceBitmap(context, activeDraft.sourceUriString, maxDim = 1100)
                    ?.let { MultiPageScannerEngine.applyPageEdits(it, activeDraft) }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("document_scanner_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (bn) "বহু-পৃষ্ঠা মোবাইল ডকুমেন্ট স্ক্যানার" else "Multi-Page Mobile Document Scanner",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (bn) {
                            "ক্যামেরা দিয়ে পাতা তুলুন অথবা Photo Picker দিয়ে ছবি যোগ করুন, ক্রপ/রোটেট/কনট্রাস্ট ঠিক করে নিশ্চিতকরণের পর বহু-পৃষ্ঠার A4 PDF সংরক্ষণ করুন।"
                        } else {
                            "Capture pages via Camera or Android Photo Picker, crop/rotate/enhance contrast, reorder pages, and save after explicit confirmation as multi-page A4 PDF."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (!userRole.canEdit()) {
                                    onBannerMessage(strings.viewerReadOnlyNotice)
                                    return@Button
                                }
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) launchCameraCapture()
                                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                            modifier = Modifier.weight(1f).testTag("scanner_camera_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (bn) "ক্যামেরা স্ক্যান" else "Camera Capture")
                        }
                        OutlinedButton(
                            onClick = {
                                if (!userRole.canEdit()) {
                                    onBannerMessage(strings.viewerReadOnlyNotice)
                                    return@OutlinedButton
                                }
                                galleryMultiPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("scanner_gallery_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (bn) "গ্যালারি থেকে" else "Pick Photos")
                        }
                    }
                    if (uploadProgress != null) {
                        LinearProgressIndicator(progress = { uploadProgress }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        if (pages.isEmpty()) {
            item {
                EmptyRegisterState(
                    title = if (bn) "কোনো স্ক্যান পৃষ্ঠা যুক্ত হয়নি" else "No scanned pages yet",
                    hint = if (bn) "উপরের ক্যামেরা বা গ্যালারি বাটন দিয়ে পাতা যোগ করুন।" else "Use Camera Capture or Pick Photos above to start building a PDF.",
                    icon = Icons.Filled.CameraAlt
                )
            }
        } else {
            item {
                // Multi-Page Page Strip & Reordering
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (bn) "পৃষ্ঠাসমূহ (${pages.size}টি) — ক্রম পরিবর্তন" else "Scanned Pages (${pages.size}) — Reorder",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pages.forEachIndexed { idx, _ ->
                                val isSelected = idx == selectedIdx
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) DeepForestGreen else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.clickable { selectedIdx = idx }
                                ) {
                                    Text(
                                        text = if (bn) "পাতা ${BilingualStrings.formatNumber(idx + 1, language)}" else "Page ${idx + 1}",
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = {
                                    if (selectedIdx > 0) {
                                        val item = pages.removeAt(selectedIdx)
                                        pages.add(selectedIdx - 1, item)
                                        selectedIdx -= 1
                                    }
                                },
                                enabled = selectedIdx > 0
                            ) {
                                Icon(Icons.Filled.ArrowUpward, contentDescription = "Move Earlier", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (bn) "আগে নিন" else "Move Up")
                            }
                            OutlinedButton(
                                onClick = {
                                    if (selectedIdx < pages.lastIndex) {
                                        val item = pages.removeAt(selectedIdx)
                                        pages.add(selectedIdx + 1, item)
                                        selectedIdx += 1
                                    }
                                },
                                enabled = selectedIdx < pages.lastIndex
                            ) {
                                Icon(Icons.Filled.ArrowDownward, contentDescription = "Move Later", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (bn) "পরে নিন" else "Move Down")
                            }
                            IconButton(
                                onClick = {
                                    if (pages.isNotEmpty() && selectedIdx in pages.indices) {
                                        pages.removeAt(selectedIdx)
                                        selectedIdx = selectedIdx.coerceAtMost((pages.size - 1).coerceAtLeast(0))
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // Live Page Preview + Adjustments (Rotate 90, Crop margin trim, Contrast, B&W Doc filter)
            if (activeDraft != null) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(290.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF1E2220)),
                                contentAlignment = Alignment.Center
                            ) {
                                val bmp = previewBitmap
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Scanned page preview",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit
                                    )
                                } else {
                                    Text(if (bn) "প্রিভিউ লোড হচ্ছে..." else "Rendering preview...", color = Color.White)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        pages[selectedIdx] = activeDraft.copy(
                                            rotationDegrees = (activeDraft.rotationDegrees + 90) % 360
                                        )
                                    }
                                ) {
                                    Icon(Icons.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (bn) "ঘোরান ৯০°" else "Rotate 90°")
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Filled.FilterBAndW, contentDescription = null, modifier = Modifier.size(18.dp), tint = DeepForestGreen)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (bn) "ডকুমেন্ট B&W" else "Doc B&W", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = activeDraft.grayscaleDocMode,
                                        onCheckedChange = { checked ->
                                            pages[selectedIdx] = activeDraft.copy(grayscaleDocMode = checked)
                                        }
                                    )
                                }
                            }

                            Column {
                                Text(
                                    text = if (bn) "কনট্রাস্ট ও স্পষ্টতা: ${"%.1f".format(activeDraft.contrastBoost)}x"
                                    else "Contrast Enhancement: ${"%.1f".format(activeDraft.contrastBoost)}x",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Slider(
                                    value = activeDraft.contrastBoost,
                                    onValueChange = { v -> pages[selectedIdx] = activeDraft.copy(contrastBoost = v) },
                                    valueRange = 0.8f..2.0f
                                )
                            }

                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Crop, contentDescription = null, modifier = Modifier.size(16.dp), tint = MutedGold)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (bn) "প্রান্ত ক্রপ মার্জিন: ${(activeDraft.cropLeftFrac * 100).toInt()}%"
                                        else "Edge Trim Crop: ${(activeDraft.cropLeftFrac * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                Slider(
                                    value = activeDraft.cropLeftFrac,
                                    onValueChange = { trim ->
                                        val safe = trim.coerceIn(0f, 0.25f)
                                        pages[selectedIdx] = activeDraft.copy(
                                            cropLeftFrac = safe,
                                            cropTopFrac = safe,
                                            cropRightFrac = 1f - safe,
                                            cropBottomFrac = 1f - safe
                                        )
                                    },
                                    valueRange = 0f..0.25f
                                )
                            }
                        }
                    }
                }
            }

            // Metadata + Explicit Confirmation Button
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (bn) "PDF সংরক্ষণ তথ্য" else "Scanned PDF Details", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = docTitle, onValueChange = { docTitle = it }, label = { Text(if (bn) "নথির শিরোনাম *" else "Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = docRef, onValueChange = { docRef = it }, label = { Text(if (bn) "রেফারেন্স নং *" else "Reference No *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = docDesc, onValueChange = { docDesc = it }, label = { Text(if (bn) "বিবরণ / নোট" else "Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                        Text(if (bn) "বিভাগ" else "Category", style = MaterialTheme.typography.labelSmall)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                DocumentCategory.SCANNED_DOCUMENTS,
                                DocumentCategory.ADMINISTRATIVE_DOCUMENTS,
                                DocumentCategory.FINANCIAL_DOCUMENTS,
                                DocumentCategory.MEETING_DOCUMENTS
                            ).forEach { cat ->
                                FilterChip(
                                    selected = docCategory == cat.key,
                                    onClick = { docCategory = cat.key },
                                    label = { Text(cat.label(language)) }
                                )
                            }
                        }

                        if (workspaces.isNotEmpty()) {
                            Text(if (bn) "ওয়ার্কস্পেস" else "Workspace", style = MaterialTheme.typography.labelSmall)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                workspaces.filter { !it.archived }.forEach { ws ->
                                    FilterChip(
                                        selected = selectedWsId == ws.id,
                                        onClick = { selectedWsId = ws.id },
                                        label = { Text(ws.name) }
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { showConfirmSaveDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                            modifier = Modifier.fillMaxWidth().testTag("scanner_export_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (bn) "পূর্বরূপ নিশ্চিত করে A4 PDF সংরক্ষণ (${pages.size} পাতা)" else "Review & Save Multi-Page PDF (${pages.size} pages)")
                        }
                    }
                }
            }
        }
    }

    if (showConfirmSaveDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmSaveDialog = false },
            title = { Text(if (bn) "PDF সংরক্ষণ নিশ্চিতকরণ" else "Confirm Scanned PDF Save") },
            text = {
                Text(
                    if (bn) {
                        "${pages.size}টি পৃষ্ঠা নিয়ে '${docTitle}' ($docRef) একটি বহু-পৃষ্ঠার A4 PDF হিসেবে নথি আর্কাইভে সংরক্ষণ করা হবে। আপনি কি নিশ্চিত?"
                    } else {
                        "Save '${docTitle}' ($docRef) with ${pages.size} processed pages as a multi-page A4 PDF in the Document Center?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmSaveDialog = false
                        onSaveMultiPagePdf(pages.toList(), docTitle, docRef, docCategory, selectedWsId, docDesc)
                        onOpenArchive()
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmSaveDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}
