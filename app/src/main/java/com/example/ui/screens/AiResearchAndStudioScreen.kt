package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.LaunchedEffect
import com.example.data.ai.ImageQualityTier
import com.example.data.ai.RegisterAspectRatio
import com.example.data.model.AppLanguage
import com.example.data.model.ArchiveDocument
import com.example.data.model.ArchiveFileType
import com.example.data.model.NoteRecord
import com.example.ui.i18n.BilingualStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.MutedGold
import com.example.ui.viewmodel.AiSearchUiState
import com.example.ui.viewmodel.ImageGenUiState
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiResearchAndStudioScreen(
    language: AppLanguage,
    searchState: AiSearchUiState,
    imageGenState: ImageGenUiState,
    initialSearchQuery: String = "",
    onRunGroundedSearch: (String) -> Unit,
    onSaveSearchAsNote: (NoteRecord) -> Unit,
    onGenerateImage: (String, RegisterAspectRatio, ImageQualityTier) -> Unit,
    onSaveGeneratedImageToArchive: (ArchiveDocument) -> Unit,
    onBannerMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = BilingualStrings.get(language)
    val bn = language == AppLanguage.BENGALI
    var activeTab by remember { mutableStateOf("SEARCH") } // SEARCH | IMAGE_STUDIO

    var searchQuery by remember { mutableStateOf(initialSearchQuery) }
    LaunchedEffect(initialSearchQuery) {
        if (initialSearchQuery.isNotBlank()) {
            searchQuery = initialSearchQuery
            activeTab = "SEARCH"
        }
    }
    var imagePrompt by remember { mutableStateOf("") }
    var selectedAspectRatio by remember { mutableStateOf(RegisterAspectRatio.RATIO_16_9) }
    var selectedQuality by remember { mutableStateOf(ImageQualityTier.STANDARD) }

    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ai_studio_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = activeTab == "SEARCH",
                    onClick = { activeTab = "SEARCH" },
                    label = { Text(strings.searchGroundingTitle) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = activeTab == "IMAGE_STUDIO",
                    onClick = { activeTab = "IMAGE_STUDIO" },
                    label = { Text(strings.imageStudioTitle) },
                    leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }

        if (activeTab == "SEARCH") {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MutedGold)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.searchGroundingTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        val suggestedQueries = if (bn) {
                            listOf(
                                "বাংলাদেশ অর্থবছরের সরকারি হিসাব ও ভ্যাট নিয়ম ২০২৬",
                                "আজকের USD থেকে BDT বিনিময় হার",
                                "বাংলাদেশে ২০২৬ সালের সরকারি ছুটির তালিকা"
                            )
                        } else {
                            listOf(
                                "Bangladesh fiscal year financial reporting deadlines 2026",
                                "Current USD to BDT exchange rate today",
                                "Official public holidays Bangladesh 2026"
                            )
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            suggestedQueries.forEach { preset ->
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.clickable {
                                        searchQuery = preset
                                        onRunGroundedSearch(preset)
                                    }
                                ) {
                                    Text(
                                        text = preset,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text(strings.searchGroundingHint) },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("grounded_search_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onRunGroundedSearch(searchQuery) },
                                enabled = searchQuery.isNotBlank() && searchState !is AiSearchUiState.Loading,
                                colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("run_grounded_search_button")
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(strings.runSearch)
                            }
                            OutlinedButton(
                                onClick = { openGoogleWebSearch(context, searchQuery) },
                                modifier = Modifier.testTag("open_google_web_search_button")
                            ) {
                                Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Google")
                            }
                        }
                    }
                }
            }

            item {
                when (searchState) {
                    is AiSearchUiState.Idle -> {
                        EmptyRegisterState(
                            title = if (bn) "তথ্য যাচাইয়ের জন্য প্রশ্ন লিখুন" else "Ask a question for live web grounding",
                            hint = if (bn) "Google Search থেকে সর্বশেষ তথ্য ও সূত্র সহ উত্তর পাবেন।" else "Powered by Google Search Grounding for up-to-date facts and citations.",
                            icon = Icons.Filled.Search
                        )
                    }
                    is AiSearchUiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    is AiSearchUiState.Streaming -> {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = searchState.text,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                    is AiSearchUiState.Success -> {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, DeepForestGreen.copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = searchState.result.answerText,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                if (searchState.result.searchQueries.isNotEmpty()) {
                                    Text(
                                        text = "Google Search: ${searchState.result.searchQueries.joinToString(" • ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (searchState.result.sources.isNotEmpty()) {
                                    Text(
                                        text = if (bn) "যাচাইকৃত সূত্রসমূহ:" else "Verified Sources:",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    searchState.result.sources.forEach { src ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    try {
                                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(src.url))
                                                        context.startActivity(intent)
                                                    } catch (_: Exception) {
                                                    }
                                                }
                                                .padding(vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Filled.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = src.title,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                textDecoration = TextDecoration.Underline
                                            )
                                        }
                                    }
                                }
                                if (!searchState.result.searchEntryPointHtml.isNullOrBlank()) {
                                    val renderedHtml = searchState.result.searchEntryPointHtml
                                    Text(
                                        text = if (bn) "Google Search পরামর্শ:" else "Google Search Suggestions:",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    AndroidView(
                                        factory = { ctx ->
                                            WebView(ctx).apply {
                                                settings.javaScriptEnabled = false
                                                settings.loadsImagesAutomatically = true
                                                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                            }
                                        },
                                        update = { webView ->
                                            webView.loadDataWithBaseURL(
                                                "https://www.google.com",
                                                renderedHtml,
                                                "text/html",
                                                "utf-8",
                                                null
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(110.dp)
                                            .testTag("google_search_suggestions_webview")
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val sourceNotes = searchState.result.sources.joinToString("\n") { "- ${it.title}: ${it.url}" }
                                        onSaveSearchAsNote(
                                            NoteRecord(
                                                title = searchQuery.take(120).ifBlank { "Research Memo" },
                                                content = "${searchState.result.answerText}\n\nSources:\n$sourceNotes",
                                                category = "Research",
                                                tags = listOf("search-grounded", "reference"),
                                                templateName = "Formal Memo",
                                                dateLabel = today
                                            )
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.insertIntoNote)
                                }
                            }
                        }
                    }
                    is AiSearchUiState.Error -> {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.08f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = searchState.message,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { if (searchQuery.isNotBlank()) onRunGroundedSearch(searchQuery) },
                                        enabled = searchQuery.isNotBlank(),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (bn) "আবার চেষ্টা করুন" else "Retry")
                                    }
                                    Button(
                                        onClick = { openGoogleWebSearch(context, searchQuery) },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (bn) "Google.com-এ খুঁজুন" else "Open Google.com")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // IMAGE STUDIO with 8 Aspect Ratio Controls
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AspectRatio, contentDescription = null, tint = DeepForestGreen)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.imageStudioTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        OutlinedTextField(
                            value = imagePrompt,
                            onValueChange = { imagePrompt = it },
                            label = { Text(strings.imagePromptHint) },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("image_prompt_input")
                        )

                        Text(strings.aspectRatioLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RegisterAspectRatio.entries.forEach { ratio ->
                                FilterChip(
                                    selected = selectedAspectRatio == ratio,
                                    onClick = { selectedAspectRatio = ratio },
                                    label = { Text(ratio.label) },
                                    modifier = Modifier.testTag("aspect_ratio_${ratio.label}")
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = selectedQuality == ImageQualityTier.STANDARD,
                                onClick = { selectedQuality = ImageQualityTier.STANDARD },
                                label = { Text(strings.qualityStandard) }
                            )
                            FilterChip(
                                selected = selectedQuality == ImageQualityTier.STUDIO,
                                onClick = { selectedQuality = ImageQualityTier.STUDIO },
                                label = { Text(strings.qualityStudio) }
                            )
                        }

                        Button(
                            onClick = { onGenerateImage(imagePrompt, selectedAspectRatio, selectedQuality) },
                            enabled = imagePrompt.isNotBlank() && imageGenState !is ImageGenUiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = DeepForestGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("generate_image_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.generateImage)
                        }
                    }
                }
            }

            item {
                when (imageGenState) {
                    is ImageGenUiState.Idle -> {
                        EmptyRegisterState(
                            title = if (bn) "অনুপাত নির্বাচন করে ছবি তৈরি করুন" else "Select an aspect ratio and generate visual assets",
                            hint = if (bn) "১:১, ২:৩, ৩:২, ৩:৪, ৪:৩, ৯:১৬, ১৬:৯ এবং ২১:৯ সমর্থিত।" else "Supports 1:1, 2:3, 3:2, 3:4, 4:3, 9:16, 16:9, and 21:9.",
                            icon = Icons.Filled.Image
                        )
                    }
                    is ImageGenUiState.Loading -> {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator()
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    if (bn) "ছবি তৈরি হচ্ছে (৩০-৬০ সেকেন্ড লাগতে পারে)..." else "Synthesizing asset (may take 30-60s)...",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                    is ImageGenUiState.Success -> {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "${imageGenState.aspectRatio.label} • ${imageGenState.qualityTier.modelName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Image(
                                    bitmap = imageGenState.bitmap.asImageBitmap(),
                                    contentDescription = imageGenState.prompt,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(imageGenState.aspectRatio.ratioValue.coerceIn(0.4f, 2.6f))
                                        .clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Fit
                                )
                                OutlinedButton(
                                    onClick = {
                                        val outFile = File(context.filesDir, "asset_${System.currentTimeMillis()}.png")
                                        FileOutputStream(outFile).use { fos ->
                                            imageGenState.bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
                                        }
                                        onSaveGeneratedImageToArchive(
                                            ArchiveDocument(
                                                title = imageGenState.prompt.take(80).ifBlank { "Generated Asset" },
                                                category = "Visual Asset",
                                                refNumber = "IMG-${System.currentTimeMillis() % 10000}",
                                                fileType = ArchiveFileType.PNG.name,
                                                fileSizeBytes = outFile.length(),
                                                uploadDate = today,
                                                uriString = Uri.fromFile(outFile).toString()
                                            )
                                        )
                                        onBannerMessage(if (bn) "ছবি আর্কাইভে সংরক্ষিত হয়েছে" else "Asset saved to Document Archive")
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.saveToArchive)
                                }
                            }
                        }
                    }
                    is ImageGenUiState.Error -> {
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = imageGenState.message,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun openGoogleWebSearch(context: Context, query: String) {
    val clean = query.trim()
    val targetUrl = if (clean.isEmpty()) {
        "https://www.google.com/"
    } else {
        "https://www.google.com/search?q=${Uri.encode(clean)}"
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
    } catch (_: Exception) {
    }
}
