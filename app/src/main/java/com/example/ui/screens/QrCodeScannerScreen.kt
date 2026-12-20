package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.AppLanguage
import com.example.security.ParsedQrResult
import com.example.security.QrBitmapAndFrameDecoder
import com.example.security.QrContentKind
import com.example.security.QrPayloadParser
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.DeepRoyalBlue
import com.example.ui.theme.MutedGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

@Composable
fun QrCodeScannerScreen(
    language: AppLanguage,
    initialRawPayload: String? = null,
    onOpenVerifyCode: (String) -> Unit = {},
    onBackToSettings: () -> Unit = {},
    onBannerMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val bn = language == AppLanguage.BENGALI

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraAvailable by remember { mutableStateOf(true) }
    var isScanningPaused by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var isDecodingImage by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var showManualInput by remember { mutableStateOf(false) }
    var manualInputText by remember { mutableStateOf("") }

    var activeResult by remember(initialRawPayload) {
        mutableStateOf(initialRawPayload?.takeIf { it.isNotBlank() }?.let { QrPayloadParser.parse(it) })
    }
    val scanHistory = remember { mutableStateListOf<ParsedQrResult>() }

    fun acceptDecodedPayload(rawText: String, fromCamera: Boolean) {
        val parsed = QrPayloadParser.parse(rawText)
        activeResult = parsed
        showPassword = false
        if (fromCamera) {
            isScanningPaused = true
        }
        val latest = scanHistory.firstOrNull()
        if (latest == null || latest.rawText != parsed.rawText) {
            scanHistory.removeAll { it.rawText == parsed.rawText }
            scanHistory.add(0, parsed)
            if (scanHistory.size > 12) {
                scanHistory.removeAt(scanHistory.lastIndex)
            }
        }
        val label = when (parsed.kind) {
            QrContentKind.WIFI -> if (bn) "ওয়াইফাই QR শনাক্ত হয়েছে: ${parsed.wifi?.ssid.orEmpty()}" else "Wi-Fi QR decoded: ${parsed.wifi?.ssid.orEmpty()}"
            QrContentKind.WEBSITE_URL -> if (bn) "ওয়েবসাইট / পাবলিক লিংক শনাক্ত হয়েছে" else "Website / Public URL decoded"
            QrContentKind.EREGISTER_VERIFY -> if (bn) "E-Register যাচাইকরণ কোড শনাক্ত হয়েছে" else "E-Register verification QR decoded"
            else -> if (bn) "QR কোড সফলভাবে স্ক্যান হয়েছে" else "QR code decoded"
        }
        onBannerMessage(label)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            onBannerMessage(
                if (bn) "ক্যামেরা অনুমতি দেওয়া হয়নি — গ্যালারি থেকে QR ছবি নির্বাচন করুন"
                else "Camera permission denied — choose a QR photo from gallery instead"
            )
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isDecodingImage = true
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    runCatching {
                        val bmp = loadBitmapFromUri(context, uri) ?: return@runCatching null
                        QrBitmapAndFrameDecoder.decodeBitmap(bmp)
                    }.getOrNull()
                }
                isDecodingImage = false
                if (!decoded.isNullOrBlank()) {
                    acceptDecodedPayload(decoded, fromCamera = false)
                } else {
                    onBannerMessage(
                        if (bn) "ছবিতে কোনো বৈধ QR কোড পাওয়া যায়নি। স্পষ্ট QR ছবি দিন।"
                        else "No readable QR code found in the selected image."
                    )
                }
            }
        }
    }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { analysisExecutor.shutdownNow() }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("qr_scanner_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, DeepRoyalBlue.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = DeepRoyalBlue)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (bn) "স্মার্ট কিউআর কোড স্ক্যানার" else "Smart QR Code Scanner",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = DeepRoyalBlue
                            )
                        }
                        TextButton(
                            onClick = onBackToSettings,
                            modifier = Modifier.testTag("qr_back_to_settings_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (bn) "সেটিংস" else "Settings")
                        }
                    }
                    Text(
                        text = if (bn) {
                            "ক্যামেরা বা গ্যালারি থেকে ওয়াইফাই QR (নেটওয়ার্ক নাম ও পাসওয়ার্ড), ওয়েবসাইট / পাবলিক QR এবং E-Register যাচাইকরণ কোড স্ক্যান করে তাৎক্ষণিক সঠিক তথ্য দেখুন।"
                        } else {
                            "Scan Wi-Fi QR codes (SSID & password), website/public URLs, or E-Register verification codes live via camera or gallery image."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // Camera Live Viewfinder or Camera Permission Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (hasCameraPermission && cameraAvailable) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(270.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF0E1726))
                                .testTag("qr_camera_preview_box"),
                            contentAlignment = Alignment.Center
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    PreviewView(ctx).apply {
                                        scaleType = PreviewView.ScaleType.FILL_CENTER
                                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                    }
                                },
                                update = { previewView ->
                                    runCatching {
                                        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                                        cameraProviderFuture.addListener(
                                            {
                                                runCatching {
                                                    val cameraProvider = cameraProviderFuture.get()
                                                    val preview = Preview.Builder().build().also {
                                                        it.surfaceProvider = previewView.surfaceProvider
                                                    }
                                                    val imageAnalysis = ImageAnalysis.Builder()
                                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                                        .build()

                                                    imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                                        try {
                                                            if (!isScanningPaused) {
                                                                val decoded = QrBitmapAndFrameDecoder.decodeImageProxy(imageProxy)
                                                                if (!decoded.isNullOrBlank()) {
                                                                    ContextCompat.getMainExecutor(context).execute {
                                                                        if (!isScanningPaused) {
                                                                            acceptDecodedPayload(decoded, fromCamera = true)
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        } finally {
                                                            imageProxy.close()
                                                        }
                                                    }

                                                    cameraProvider.unbindAll()
                                                    val cam = cameraProvider.bindToLifecycle(
                                                        lifecycleOwner,
                                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                                        preview,
                                                        imageAnalysis
                                                    )
                                                    boundCamera = cam
                                                    cam.cameraControl.enableTorch(torchEnabled)
                                                }.onFailure {
                                                    cameraAvailable = false
                                                }
                                            },
                                            ContextCompat.getMainExecutor(context)
                                        )
                                    }.onFailure {
                                        cameraAvailable = false
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )

                            // Viewfinder corner guides
                            Canvas(modifier = Modifier.size(185.dp)) {
                                val corner = 26.dp.toPx()
                                val stroke = 3.5.dp.toPx()
                                val guideColor = if (isScanningPaused) Color(0xFF4ADE80) else Color(0xFFE2E8F0)
                                val w = size.width
                                val h = size.height
                                // Top-Left
                                drawLine(guideColor, Offset(0f, 0f), Offset(corner, 0f), stroke)
                                drawLine(guideColor, Offset(0f, 0f), Offset(0f, corner), stroke)
                                // Top-Right
                                drawLine(guideColor, Offset(w - corner, 0f), Offset(w, 0f), stroke)
                                drawLine(guideColor, Offset(w, 0f), Offset(w, corner), stroke)
                                // Bottom-Left
                                drawLine(guideColor, Offset(0f, h - corner), Offset(0f, h), stroke)
                                drawLine(guideColor, Offset(0f, h), Offset(corner, h), stroke)
                                // Bottom-Right
                                drawLine(guideColor, Offset(w - corner, h), Offset(w, h), stroke)
                                drawLine(guideColor, Offset(w, h - corner), Offset(w, h), stroke)
                            }

                            // Torch & Resume overlay controls
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = Color.Black.copy(alpha = 0.55f)
                                ) {
                                    IconButton(
                                        onClick = {
                                            val next = !torchEnabled
                                            torchEnabled = next
                                            boundCamera?.cameraControl?.enableTorch(next)
                                        },
                                        modifier = Modifier.testTag("qr_torch_toggle_button")
                                    ) {
                                        Icon(
                                            imageVector = if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                                            contentDescription = if (bn) "ফ্ল্যাশলাইট" else "Toggle Flash",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.Black.copy(alpha = 0.62f),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = if (isScanningPaused) {
                                        if (bn) "স্ক্যান সম্পন্ন — নিচে তথ্য দেখুন" else "Decoded — see details below"
                                    } else {
                                        if (bn) "QR কোডটি ফ্রেমের ভেতরে ধরুন" else "Point camera at a Wi-Fi or Website QR code"
                                    },
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (isScanningPaused) {
                            Button(
                                onClick = { isScanningPaused = false },
                                colors = ButtonDefaults.buttonColors(containerColor = DeepRoyalBlue),
                                modifier = Modifier.fillMaxWidth().testTag("qr_scan_again_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (bn) "আবার লাইভ স্ক্যান করুন" else "Scan Another QR Code")
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.CameraAlt,
                                contentDescription = null,
                                tint = DeepRoyalBlue,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = if (!cameraAvailable) {
                                    if (bn) "এই ডিভাইসে লাইভ ক্যামেরা প্রিভিউ অনুপলব্ধ — গ্যালারি থেকে QR ছবি স্ক্যান করুন।"
                                    else "Live camera preview unavailable on this device — pick a QR image from gallery below."
                                } else {
                                    if (bn) "লাইভ QR স্ক্যানের জন্য ক্যামেরা অনুমতি দিন অথবা গ্যালারির ছবি ব্যবহার করুন।"
                                    else "Grant camera access to scan live, or scan any QR image from your gallery."
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (cameraAvailable) {
                                Button(
                                    onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                    colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                                    modifier = Modifier.fillMaxWidth().testTag("qr_request_camera_button")
                                ) {
                                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (bn) "ক্যামেরা চালু ও স্ক্যান করুন" else "Enable Camera Scanner")
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                galleryPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isDecodingImage,
                            modifier = Modifier.weight(1f).testTag("qr_scan_pick_image_button")
                        ) {
                            if (isDecodingImage) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (bn) "গ্যালারি ছবি স্ক্যান" else "Scan Image")
                        }
                        OutlinedButton(
                            onClick = { showManualInput = !showManualInput },
                            modifier = Modifier.weight(1f).testTag("qr_manual_decode_toggle")
                        ) {
                            Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (bn) "কোড টেক্সট ডিকোড" else "Decode Text")
                        }
                    }

                    if (showManualInput) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = manualInputText,
                                onValueChange = { manualInputText = it },
                                label = {
                                    Text(
                                        if (bn) "QR টেক্সট পেস্ট করুন (যেমন WIFI:S:... বা https://...)"
                                        else "Paste QR payload (e.g. WIFI:S:... or https://...)"
                                    )
                                },
                                singleLine = false,
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth().testTag("qr_manual_input_field")
                            )
                            Button(
                                onClick = {
                                    if (manualInputText.isBlank()) {
                                        onBannerMessage(if (bn) "ডিকোড করার জন্য টেক্সট লিখুন" else "Enter QR payload text")
                                    } else {
                                        acceptDecodedPayload(manualInputText, fromCamera = false)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DeepRoyalBlue),
                                modifier = Modifier.fillMaxWidth().testTag("qr_manual_decode_button")
                            ) {
                                Text(if (bn) "বিস্তারিত বিশ্লেষণ করুন" else "Parse & Extract Details")
                            }
                        }
                    }
                }
            }
        }

        // Decoded Result Card
        activeResult?.let { result ->
            item {
                ScannedQrResultCard(
                    result = result,
                    bn = bn,
                    showPassword = showPassword,
                    onTogglePasswordVisibility = { showPassword = !showPassword },
                    onCopyText = { label, value ->
                        clipboard.setText(AnnotatedString(value))
                        onBannerMessage(if (bn) "$label কপি হয়েছে" else "$label copied")
                    },
                    onOpenWifiSettings = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                        }.onFailure {
                            onBannerMessage(if (bn) "ওয়াইফাই সেটিংস খোলা যায়নি" else "Unable to open Wi-Fi settings")
                        }
                    },
                    onOpenUrl = { url ->
                        if (QrPayloadParser.isSafeOpenableUrl(url)) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }.onFailure {
                                onBannerMessage(if (bn) "ব্রাউজারে লিংক খোলা যায়নি" else "Unable to open browser")
                            }
                        } else {
                            onBannerMessage(if (bn) "নিরাপত্তার কারণে অননুমোদিত লিংক ব্লক করা হয়েছে" else "Blocked unsafe URL scheme")
                        }
                    },
                    onShareText = { text ->
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(send, if (bn) "QR তথ্য শেয়ার" else "Share QR Details"))
                    },
                    onOpenVerifyCode = onOpenVerifyCode,
                    onClearResult = {
                        activeResult = null
                        isScanningPaused = false
                    }
                )
            }
        }

        // Recent Session Scans
        if (scanHistory.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (bn) "সাম্প্রতিক স্ক্যান (${scanHistory.size})" else "Recent Scans (${scanHistory.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = { scanHistory.clear() }) {
                        Text(if (bn) "মুছুন" else "Clear")
                    }
                }
            }
            items(scanHistory, key = { "${it.rawText}_${it.scannedAtMillis}" }) { item ->
                val timeStr = remember(item.scannedAtMillis) {
                    SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(item.scannedAtMillis))
                }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            activeResult = item
                            showPassword = false
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = when (item.kind) {
                                QrContentKind.WIFI -> Icons.Filled.Wifi
                                QrContentKind.WEBSITE_URL -> Icons.Filled.Public
                                QrContentKind.EREGISTER_VERIFY -> Icons.Filled.Verified
                                QrContentKind.EMAIL -> Icons.Filled.Email
                                QrContentKind.PHONE -> Icons.Filled.Phone
                                QrContentKind.CONTACT_VCARD -> Icons.Filled.Person
                                QrContentKind.PLAIN_TEXT -> Icons.Filled.QrCodeScanner
                            },
                            contentDescription = null,
                            tint = DeepRoyalBlue
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (item.kind) {
                                    QrContentKind.WIFI -> item.wifi?.ssid?.ifBlank { "Wi-Fi Network" } ?: "Wi-Fi"
                                    QrContentKind.WEBSITE_URL -> item.urlDetails?.host ?: item.rawText
                                    QrContentKind.EREGISTER_VERIFY -> item.verificationCode ?: item.rawText
                                    QrContentKind.EMAIL -> item.email ?: item.rawText
                                    QrContentKind.PHONE -> item.phone ?: item.rawText
                                    QrContentKind.CONTACT_VCARD -> item.contactName ?: item.rawText
                                    QrContentKind.PLAIN_TEXT -> item.rawText
                                },
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.kind.name} • $timeStr",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannedQrResultCard(
    result: ParsedQrResult,
    bn: Boolean,
    showPassword: Boolean,
    onTogglePasswordVisibility: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onOpenWifiSettings: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onShareText: (String) -> Unit,
    onOpenVerifyCode: (String) -> Unit,
    onClearResult: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, DeepForestGreen.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth().testTag("qr_scan_result_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = DeepForestGreen.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when (result.kind) {
                                QrContentKind.WIFI -> Icons.Filled.Wifi
                                QrContentKind.WEBSITE_URL -> Icons.Filled.Public
                                QrContentKind.EREGISTER_VERIFY -> Icons.Filled.Verified
                                QrContentKind.EMAIL -> Icons.Filled.Email
                                QrContentKind.PHONE -> Icons.Filled.Phone
                                QrContentKind.CONTACT_VCARD -> Icons.Filled.Person
                                QrContentKind.PLAIN_TEXT -> Icons.Filled.QrCodeScanner
                            },
                            contentDescription = null,
                            tint = DeepForestGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when (result.kind) {
                                QrContentKind.WIFI -> if (bn) "ওয়াইফাই নেটওয়ার্ক তথ্য" else "Wi-Fi Network Details"
                                QrContentKind.WEBSITE_URL -> if (bn) "ওয়েবসাইট / পাবলিক QR তথ্য" else "Website / Public QR Details"
                                QrContentKind.EREGISTER_VERIFY -> if (bn) "E-Register যাচাইকরণ QR" else "E-Register Verification QR"
                                QrContentKind.EMAIL -> if (bn) "ইমেইল QR তথ্য" else "Email QR Details"
                                QrContentKind.PHONE -> if (bn) "ফোন নম্বর QR তথ্য" else "Phone QR Details"
                                QrContentKind.CONTACT_VCARD -> if (bn) "যোগাযোগ (vCard) QR তথ্য" else "Contact QR Details"
                                QrContentKind.PLAIN_TEXT -> if (bn) "সাধারণ টেক্সট / পাবলিক QR" else "Text / Public QR Content"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = DeepForestGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                IconButton(onClick = onClearResult) {
                    Icon(Icons.Filled.Close, contentDescription = if (bn) "বন্ধ করুন" else "Close result")
                }
            }

            // 1. Wi-Fi Details
            result.wifi?.let { wifi ->
                QrDetailFieldRow(
                    label = if (bn) "ওয়াইফাই নাম (SSID)" else "Network Name (SSID)",
                    value = wifi.ssid.ifBlank { if (bn) "(নাম দেওয়া নেই)" else "(Unnamed SSID)" },
                    valueTag = "qr_result_wifi_ssid",
                    onCopy = if (wifi.ssid.isNotBlank()) {
                        { onCopyText(if (bn) "SSID" else "SSID", wifi.ssid) }
                    } else null
                )

                QrDetailFieldRow(
                    label = if (bn) "নিরাপত্তা ধরন (Security)" else "Security Type",
                    value = if (wifi.isOpenNetwork) (if (bn) "উন্মুক্ত (পাসওয়ার্ডবিহীন)" else "Open (No Password)") else wifi.securityType,
                    valueTag = "qr_result_wifi_security"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (bn) "ওয়াইফাই পাসওয়ার্ড" else "Wi-Fi Password",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val pwDisplay = when {
                            wifi.isOpenNetwork || wifi.password.isEmpty() ->
                                if (bn) "পাসওয়ার্ড প্রয়োজন নেই" else "No password required"
                            showPassword -> wifi.password
                            else -> "•".repeat(wifi.password.length.coerceIn(6, 16))
                        }
                        Text(
                            text = pwDisplay,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            fontFamily = if (!wifi.isOpenNetwork && wifi.password.isNotEmpty()) FontFamily.Monospace else FontFamily.Default,
                            modifier = Modifier.testTag("qr_result_wifi_password")
                        )
                    }
                    if (!wifi.isOpenNetwork && wifi.password.isNotEmpty()) {
                        Row {
                            IconButton(
                                onClick = onTogglePasswordVisibility,
                                modifier = Modifier.testTag("qr_wifi_toggle_password_visibility")
                            ) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (bn) "পাসওয়ার্ড দেখান/লুকান" else "Show or hide password"
                                )
                            }
                            IconButton(
                                onClick = { onCopyText(if (bn) "পাসওয়ার্ড" else "Password", wifi.password) },
                                modifier = Modifier.testTag("qr_wifi_copy_password_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = if (bn) "পাসওয়ার্ড কপি করুন" else "Copy password"
                                )
                            }
                        }
                    }
                }

                QrDetailFieldRow(
                    label = if (bn) "লুকানো নেটওয়ার্ক (Hidden)" else "Hidden Network",
                    value = if (wifi.isHidden) (if (bn) "হ্যাঁ (Hidden)" else "Yes (Hidden)") else (if (bn) "না (Visible)" else "No (Visible)"),
                    valueTag = "qr_result_wifi_hidden"
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onOpenWifiSettings,
                        colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                        modifier = Modifier.weight(1f).testTag("qr_wifi_open_settings_button")
                    ) {
                        Icon(Icons.Filled.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (bn) "ওয়াইফাই সেটিংস খুলুন" else "Wi-Fi Settings")
                    }
                    OutlinedButton(
                        onClick = {
                            val summary = buildString {
                                append("SSID: ").append(wifi.ssid)
                                if (wifi.password.isNotEmpty()) append("\nPassword: ").append(wifi.password)
                                append("\nSecurity: ").append(wifi.securityType)
                            }
                            onCopyText(if (bn) "ওয়াইফাই তথ্য" else "Wi-Fi details", summary)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (bn) "সব কপি করুন" else "Copy All")
                    }
                }
            }

            // 2. Website / Public URL Details
            result.urlDetails?.let { urlInfo ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (urlInfo.isHttps) DeepForestGreen.copy(alpha = 0.14f) else MutedGold.copy(alpha = 0.2f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = null,
                                tint = if (urlInfo.isHttps) DeepForestGreen else Color(0xFFB45309),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (urlInfo.isHttps) {
                                    if (bn) "HTTPS নিরাপদ সংযোগ" else "HTTPS Secure"
                                } else {
                                    if (bn) "HTTP সাধারণ লিংক" else "HTTP (Unencrypted)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                QrDetailFieldRow(
                    label = if (bn) "ডোমেইন / ওয়েবসাইট" else "Website Host",
                    value = urlInfo.host,
                    valueTag = "qr_result_url_host"
                )
                QrDetailFieldRow(
                    label = if (bn) "সম্পূর্ণ URL লিংক" else "Full URL",
                    value = urlInfo.url,
                    valueTag = "qr_result_url_text",
                    onCopy = { onCopyText(if (bn) "লিংক" else "URL", urlInfo.url) }
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onOpenUrl(urlInfo.url) },
                        colors = ButtonDefaults.buttonColors(containerColor = DeepRoyalBlue),
                        modifier = Modifier.weight(1f).testTag("qr_url_open_browser_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (bn) "ব্রাউজারে খুলুন" else "Open Website")
                    }
                    OutlinedButton(
                        onClick = { onCopyText(if (bn) "URL" else "URL", urlInfo.url) },
                        modifier = Modifier.weight(1f).testTag("qr_url_copy_button")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (bn) "লিংক কপি" else "Copy URL")
                    }
                }
            }

            // 3. E-Register Verification Shortcut (if verification code found in URL, deep link, or text)
            result.verificationCode?.let { code ->
                QrDetailFieldRow(
                    label = if (bn) "যাচাইকরণ কোড (E-Register)" else "E-Register Verification Code",
                    value = code,
                    valueTag = "qr_result_verify_code",
                    onCopy = { onCopyText(if (bn) "কোড" else "Verification Code", code) }
                )
                Button(
                    onClick = { onOpenVerifyCode(code) },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                    modifier = Modifier.fillMaxWidth().testTag("qr_verify_in_app_button")
                ) {
                    Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (bn) "E-Register এ ডকুমেন্ট/সনদ যাচাই করুন" else "Verify in E-Register")
                }
            }

            // 4. Email / Phone / vCard Contact Details
            result.contactName?.let { name ->
                QrDetailFieldRow(
                    label = if (bn) "নাম" else "Name",
                    value = name,
                    valueTag = "qr_result_contact_name",
                    onCopy = { onCopyText(if (bn) "নাম" else "Name", name) }
                )
            }
            result.phone?.let { tel ->
                QrDetailFieldRow(
                    label = if (bn) "ফোন নম্বর" else "Phone",
                    value = tel,
                    valueTag = "qr_result_phone",
                    onCopy = { onCopyText(if (bn) "ফোন নম্বর" else "Phone", tel) }
                )
            }
            result.email?.let { mail ->
                QrDetailFieldRow(
                    label = if (bn) "ইমেইল" else "Email",
                    value = mail,
                    valueTag = "qr_result_email",
                    onCopy = { onCopyText(if (bn) "ইমেইল" else "Email", mail) }
                )
            }

            // 5. Fallback Plain Text or Share + Raw Payload View
            HorizontalDivider()
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (bn) "মূল QR তথ্য (Raw Payload)" else "Raw QR Payload",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = result.rawText,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(10.dp).testTag("qr_result_raw_payload")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onCopyText(if (bn) "তথ্য" else "QR payload", result.rawText) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (bn) "মূল তথ্য কপি" else "Copy Raw")
                    }
                    OutlinedButton(
                        onClick = { onShareText(result.rawText) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (bn) "শেয়ার করুন" else "Share")
                    }
                }
            }
        }
    }
}

@Composable
private fun QrDetailFieldRow(
    label: String,
    value: String,
    valueTag: String,
    onCopy: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag(valueTag)
            )
        }
        if (onCopy != null) {
            IconButton(onClick = onCopy) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy $label"
                )
            }
        }
    }
}

private fun loadBitmapFromUri(context: android.content.Context, uri: Uri): Bitmap? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
            decoder.isMutableRequired = true
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        @Suppress("DEPRECATION")
        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
    }
}
