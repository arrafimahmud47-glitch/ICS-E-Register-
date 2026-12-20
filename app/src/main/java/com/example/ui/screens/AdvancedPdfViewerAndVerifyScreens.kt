package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.print.PrintManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.model.AppLanguage
import com.example.data.model.ArchiveDocument
import com.example.data.model.CertificateVerificationRecord
import com.example.data.model.CertificateVerificationStatus
import com.example.data.model.Phase6VerificationUtils
import com.example.data.model.UserRole
import com.example.data.model.VerificationCheckOutcome
import com.example.print.PdfRenderInfo
import com.example.print.PdfViewerEngine
import com.example.security.QrCodeGenerator
import com.example.ui.i18n.BilingualStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.MutedGold
import com.example.ui.theme.StatusExpense
import com.example.ui.theme.StatusIncome
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun AdvancedPdfViewerScreen(
    language: AppLanguage,
    document: ArchiveDocument?,
    allDocuments: List<ArchiveDocument>,
    onSelectDocument: (ArchiveDocument) -> Unit,
    onOpenQrVerify: (ArchiveDocument) -> Unit,
    onBannerMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bn = language == AppLanguage.BENGALI

    val activeDoc = document ?: allDocuments.firstOrNull { it.fileType == "PDF" && it.uriString.isNotBlank() }

    var renderInfo by remember { mutableStateOf<PdfRenderInfo?>(null) }
    var currentPage by remember { mutableIntStateOf(0) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var showMetadata by remember { mutableStateOf(false) }

    val downloadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { targetUri ->
        val srcStr = activeDoc?.uriString.orEmpty()
        if (targetUri != null && srcStr.isNotBlank()) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(Uri.parse(srcStr))?.use { input ->
                            context.contentResolver.openOutputStream(targetUri)?.use { output ->
                                input.copyTo(output)
                            }
                        } != null
                    }.getOrDefault(false)
                }
                onBannerMessage(
                    if (ok) (if (bn) "PDF ডাউনলোড সম্পন্ন" else "PDF downloaded")
                    else (if (bn) "ফাইলটি পাওয়া যায়নি" else "PDF unavailable on device")
                )
            }
        }
    }

    LaunchedEffect(activeDoc?.id, activeDoc?.uriString) {
        currentPage = 0
        zoomScale = 1f
        panOffset = Offset.Zero
        renderInfo = if (activeDoc != null && activeDoc.uriString.isNotBlank()) {
            withContext(Dispatchers.IO) { PdfViewerEngine.inspectPdf(context, activeDoc.uriString) }
        } else null
    }

    LaunchedEffect(activeDoc?.uriString, currentPage) {
        val uriStr = activeDoc?.uriString.orEmpty()
        pageBitmap = if (uriStr.isNotBlank() && (renderInfo?.isReadable == true)) {
            withContext(Dispatchers.IO) {
                PdfViewerEngine.renderPageBitmap(context, uriStr, currentPage, 1280).getOrNull()
            }
        } else null
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        zoomScale = (zoomScale * zoomChange).coerceIn(1f, 3.5f)
        panOffset = if (zoomScale <= 1.05f) Offset.Zero else panOffset + panChange
    }

    if (activeDoc == null) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            EmptyRegisterState(
                title = if (bn) "প্রদর্শনের জন্য কোনো PDF নির্বাচিত নেই" else "No PDF Document Selected",
                hint = if (bn) "নথি আর্কাইভ বা স্ক্যানার থেকে যেকোনো PDF নির্বাচন করুন।" else "Open a PDF from the Document Center or Scanner to view it here.",
                icon = Icons.Filled.Info
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("advanced_pdf_viewer_screen"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header Controls
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(activeDoc.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${activeDoc.refNumber} • v${activeDoc.versionNumber} • ${activeDoc.approvalStatus}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showMetadata = !showMetadata }) {
                        Icon(Icons.Filled.Info, contentDescription = "Document Info")
                    }
                    IconButton(onClick = { onOpenQrVerify(activeDoc) }) {
                        Icon(Icons.Filled.QrCode2, contentDescription = "QR Verification")
                    }
                    if (activeDoc.uriString.isNotBlank()) {
                        IconButton(onClick = {
                            downloadLauncher.launch("${activeDoc.refNumber.ifBlank { "document" }}.pdf")
                        }) {
                            Icon(Icons.Filled.Download, contentDescription = "Download PDF")
                        }
                        IconButton(onClick = {
                            shareDocumentFile(context, activeDoc, onBannerMessage)
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = "Share")
                        }
                        IconButton(onClick = {
                            val uri = Uri.parse(activeDoc.uriString)
                            if (uri.scheme == "file" && uri.path != null) {
                                val f = File(uri.path!!)
                                if (f.exists()) {
                                    com.example.print.RegisterPrintManager.printPdfFile(
                                        context = context,
                                        pdfFile = f,
                                        jobName = activeDoc.title,
                                        spec = com.example.print.PrintSpec(
                                            template = com.example.print.PrintTemplateType.DOCUMENT_INDEX,
                                            language = language
                                        )
                                    )
                                } else {
                                    onBannerMessage(if (bn) "ফাইলটি প্রিন্টের জন্য পাওয়া যায়নি" else "File unavailable for print")
                                }
                            }
                        }) {
                            Icon(Icons.Filled.Print, contentDescription = "Print")
                        }
                    }
                }

                if (showMetadata) {
                    HorizontalDivider()
                    Text(
                        text = if (bn) {
                            "বিভাগ: ${activeDoc.category} | SHA-256: ${activeDoc.contentHash.take(16)}...\nপূর্ব সংস্করণ: ${activeDoc.previousVersionRef.ifBlank { "-" }}"
                        } else {
                            "Category: ${activeDoc.category} | SHA-256: ${activeDoc.contentHash.take(16)}...\nPrev ref: ${activeDoc.previousVersionRef.ifBlank { "-" }}"
                        },
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        // PDF Canvas with Pinch-Zoom & Page Controls
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF232725)),
            contentAlignment = Alignment.Center
        ) {
            val bmp = pageBitmap
            val info = renderInfo
            when {
                bmp != null -> {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "PDF Page ${currentPage + 1}",
                        modifier = Modifier
                            .fillMaxSize()
                            .transformable(state = transformState)
                            .graphicsLayer {
                                scaleX = zoomScale
                                scaleY = zoomScale
                                translationX = panOffset.x
                                translationY = panOffset.y
                            },
                        contentScale = ContentScale.Fit
                    )
                }
                info != null && !info.isReadable -> {
                    Text(
                        text = info.errorMessage ?: "PDF preview unavailable",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                else -> {
                    CircularProgressIndicator(color = Color.White)
                }
            }
        }

        // Bottom Pager & Zoom Controls
        val pageCount = (renderInfo?.pageCount ?: 1).coerceAtLeast(1)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (currentPage > 0) currentPage -= 1 }, enabled = currentPage > 0) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous page")
                }
                Text(
                    text = if (bn) "পাতা ${currentPage + 1} / $pageCount" else "Page ${currentPage + 1} / $pageCount",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = { if (currentPage < pageCount - 1) currentPage += 1 }, enabled = currentPage < pageCount - 1) {
                    Icon(Icons.Filled.ChevronRight, contentDescription = "Next page")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    zoomScale = (zoomScale - 0.35f).coerceAtLeast(1f)
                    if (zoomScale <= 1.05f) panOffset = Offset.Zero
                }) {
                    Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out")
                }
                Text("${(zoomScale * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                IconButton(onClick = { zoomScale = (zoomScale + 0.35f).coerceAtMost(3.5f) }) {
                    Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in")
                }
            }
        }
    }
}

@Composable
fun DocumentVerificationScreen(
    language: AppLanguage,
    userRole: UserRole,
    selectedDocument: ArchiveDocument?,
    initialVerifyCode: String,
    lookupState: UiState<VerificationCheckOutcome?>?,
    certificateLookupState: UiState<CertificateVerificationRecord?>? = null,
    defaultApproverName: String,
    onApproveDocument: (ArchiveDocument, String) -> Unit,
    onRevokeVerification: (ArchiveDocument, String) -> Unit,
    onVerifyCode: (String, String) -> Unit,
    onBannerMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val bn = language == AppLanguage.BENGALI

    var codeInput by remember(selectedDocument?.verificationCode, initialVerifyCode) {
        mutableStateOf(
            initialVerifyCode.ifBlank { selectedDocument?.verificationCode.orEmpty() }
        )
    }
    var optionalShaInput by remember { mutableStateOf("") }
    var revokeReason by remember { mutableStateOf("") }

    val qrBitmap = remember(selectedDocument?.verificationCode) {
        val c = selectedDocument?.verificationCode.orEmpty()
        if (c.length >= 8) {
            QrCodeGenerator.renderBitmap(
                content = Phase6VerificationUtils.buildPublicVerificationUrl(c),
                sizePx = 440
            )
        } else null
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("document_verification_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Explicit Non-Legal Integrity Notice
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MutedGold)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (bn) "নথির সত্যতা ও হ্যাশ যাচাইকরণ বিজ্ঞপ্তি" else "Document Integrity & QR Verification Notice",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (bn) {
                            "এই QR কোড এবং যাচাইকরণ পৃষ্ঠা শুধুমাত্র অভ্যন্তরীণ নথির হ্যাশ (SHA-256) ও অনুমোদনের অবস্থা যাচাইয়ের জন্য; এটি কোনো আইনগত বা সরকারি ডিজিটাল স্বাক্ষর নয়।"
                        } else {
                            "This QR verification code and public receipt perform document SHA-256 integrity lookup and approval status verification only — it is NOT a legal or statutory digital signature."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // Document Approval + QR Code Generator Card
        if (selectedDocument != null) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(selectedDocument.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${selectedDocument.refNumber} • v${selectedDocument.versionNumber} • ${selectedDocument.approvalStatus}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (qrBitmap != null && selectedDocument.verificationCode.isNotBlank()) {
                            val verifyUrl = Phase6VerificationUtils.buildPublicVerificationUrl(selectedDocument.verificationCode)
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "QR Verification Code",
                                    modifier = Modifier.size(190.dp)
                                )
                            }
                            Text(
                                text = "ID: ${selectedDocument.verificationCode}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = DeepForestGreen
                            )
                            Text(verifyUrl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(verifyUrl))
                                        onBannerMessage(if (bn) "যাচাইকরণ লিংক কপি হয়েছে" else "Verification URL copied")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (bn) "লিংক কপি" else "Copy Link")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "Verify E-Register Document (${selectedDocument.title}): $verifyUrl")
                                        }
                                        context.startActivity(Intent.createChooser(send, "Share Verification Link"))
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (bn) "শেয়ার" else "Share")
                                }
                            }
                            if (userRole == UserRole.ADMIN) {
                                OutlinedTextField(
                                    value = revokeReason,
                                    onValueChange = { revokeReason = it },
                                    label = { Text(if (bn) "বাতিলের কারণ (প্রয়োজনে)" else "Revocation Reason (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedButton(
                                    onClick = {
                                        if (revokeReason.isBlank()) {
                                            onBannerMessage(if (bn) "বাতিলের কারণ লিখুন" else "Enter revocation reason")
                                        } else {
                                            onRevokeVerification(selectedDocument, revokeReason)
                                        }
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Text(if (bn) "যাচাইকরণ কোড বাতিল করুন" else "Revoke Verification Receipt")
                                }
                            }
                        } else if (userRole.canEdit()) {
                            Button(
                                onClick = { onApproveDocument(selectedDocument, defaultApproverName) },
                                colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                                modifier = Modifier.fillMaxWidth().testTag("approve_generate_qr_button")
                            ) {
                                Icon(Icons.Filled.QrCode2, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (bn) "নথি অনুমোদন ও QR কোড তৈরি করুন" else "Approve & Generate QR Verification")
                            }
                        }
                    }
                }
            }
        }

        // Public Verification Lookup Form (Privacy-Safe)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (bn) "যাচাইকরণ কোড অনুসন্ধান ও SHA-256 মিল পরীক্ষা" else "Lookup Verification Receipt & Check SHA-256",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it.trim() },
                        label = { Text(if (bn) "ভেরিফিকেশন কোড (যেমন VER_202612_...)" else "Verification Code (e.g. VER_202612_...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("verify_code_input")
                    )
                    OutlinedTextField(
                        value = optionalShaInput,
                        onValueChange = { optionalShaInput = it.trim() },
                        label = { Text(if (bn) "ঐচ্ছিক SHA-256 হ্যাশ তুলনা" else "Optional SHA-256 Hash to Compare") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onVerifyCode(codeInput, optionalShaInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                        modifier = Modifier.fillMaxWidth().testTag("run_verify_lookup_button")
                    ) {
                        Text(if (bn) "সত্যতা যাচাই করুন" else "Verify Document Integrity")
                    }

                    when (lookupState) {
                        is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                        is UiState.Error -> Text(lookupState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        is UiState.Success -> {
                            val out = lookupState.data
                            if (out != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (out.isValid) StatusIncome.copy(alpha = 0.12f) else StatusExpense.copy(alpha = 0.12f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = if (out.isValid) Icons.Filled.Verified else Icons.Filled.GppBad,
                                                contentDescription = out.statusLabel,
                                                tint = if (out.isValid) StatusIncome else StatusExpense
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = out.statusLabel,
                                                fontWeight = FontWeight.Bold,
                                                color = if (out.isValid) StatusIncome else StatusExpense
                                            )
                                        }
                                        Text(out.detailMessage, style = MaterialTheme.typography.bodySmall)
                                        out.receipt?.let { rec ->
                                            Text("Title: ${rec.publicTitle}", style = MaterialTheme.typography.labelMedium)
                                            Text("Version: ${rec.docVersion} • Issued: ${rec.issueDateLabel}", style = MaterialTheme.typography.labelSmall)
                                            Text("SHA-256: ${rec.sha256Hash.take(24)}...", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                        null -> Unit
                    }

                    when (certificateLookupState) {
                        is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                        is UiState.Error -> Text(certificateLookupState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        is UiState.Success -> {
                            val cert = certificateLookupState.data
                            if (cert == null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = StatusExpense.copy(alpha = 0.12f),
                                    modifier = Modifier.fillMaxWidth().testTag("cert_verify_not_found")
                                ) {
                                    Text(
                                        text = if (bn) "কোনো সার্টিফিকেট রেকর্ড পাওয়া যায়নি।" else "Certificate verification code not found.",
                                        color = StatusExpense,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                val st = cert.statusEnum()
                                val isValid = st == CertificateVerificationStatus.VALID
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isValid) StatusIncome.copy(alpha = 0.12f) else StatusExpense.copy(alpha = 0.12f),
                                    modifier = Modifier.fillMaxWidth().testTag("cert_verify_result_card")
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = if (isValid) Icons.Filled.Verified else Icons.Filled.GppBad,
                                                contentDescription = st.label(language),
                                                tint = if (isValid) StatusIncome else StatusExpense
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = st.label(language),
                                                fontWeight = FontWeight.Bold,
                                                color = if (isValid) StatusIncome else StatusExpense
                                            )
                                        }
                                        Text("${cert.certificateNumber} • ${cert.title}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text("${if (bn) "প্রাপক" else "Recipient"}: ${cert.recipientLabel}", style = MaterialTheme.typography.bodySmall)
                                        Text("${cert.categoryEnum().label(language)} • ${cert.issuingDate}", style = MaterialTheme.typography.labelSmall)
                                        Text("SHA-256: ${cert.sha256Digest.take(24)}...", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                        null -> Unit
                    }
                }
            }
        }
    }
}

fun shareDocumentFile(
    context: android.content.Context,
    doc: ArchiveDocument,
    onBannerMessage: (String) -> Unit
) {
    if (doc.uriString.isBlank()) {
        onBannerMessage("Local file unavailable for sharing")
        return
    }
    try {
        val rawUri = Uri.parse(doc.uriString)
        val shareUri = if (rawUri.scheme == "file" && rawUri.path != null) {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(rawUri.path!!))
        } else {
            rawUri
        }
        val mime = when (doc.fileType.uppercase()) {
            "PDF" -> "application/pdf"
            "PNG" -> "image/png"
            "JPG", "JPEG" -> "image/jpeg"
            "TXT" -> "text/plain"
            else -> "*/*"
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, "${doc.title} (${doc.refNumber})")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${doc.title}"))
    } catch (e: Exception) {
        onBannerMessage(e.localizedMessage ?: "Unable to share document")
    }
}
