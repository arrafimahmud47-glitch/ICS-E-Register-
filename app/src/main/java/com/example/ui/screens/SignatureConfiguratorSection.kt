package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.ReportSignatureEntry
import com.example.data.model.ReportSignatureStatus
import com.example.ui.theme.DeepForestGreen
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun SignatureConfiguratorSection(
    language: AppLanguage,
    signatures: List<ReportSignatureEntry>,
    enabled: Boolean,
    onSignaturesChange: (List<ReportSignatureEntry>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bn = language == AppLanguage.BENGALI
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var targetIndex by remember { mutableIntStateOf(-1) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val idx = targetIndex
        targetIndex = -1
        if (uri != null && idx in signatures.indices) {
            val savedPath = persistSignatureThumbnail(context, uri)
            if (!savedPath.isNullOrBlank()) {
                val updated = signatures.mapIndexed { i, entry ->
                    if (i == idx) entry.copy(signatureImageRef = savedPath, signedDate = entry.signedDate.ifBlank { today })
                    else entry
                }
                onSignaturesChange(updated)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("signature_configurator_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Draw, contentDescription = null, tint = DeepForestGreen, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (bn) "স্বাক্ষর ও অনুমোদনকারী ব্যবস্থাপনা" else "Configurable Signature Sections",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            if (signatures.isEmpty() && enabled) {
                TextButton(
                    onClick = { onSignaturesChange(ReportSignatureEntry.defaultEntries(language)) },
                    modifier = Modifier.testTag("load_default_signatures_button")
                ) {
                    Text(if (bn) "ডিফল্ট যোগ" else "Load Defaults")
                }
            }
        }

        if (signatures.isEmpty()) {
            Text(
                text = if (bn) {
                    "পদবি, অনুমোদনকারীর নাম, স্বাক্ষরের ছবি বা ডিজিটাল অবস্থা যোগ করতে 'নতুন স্বাক্ষর ঘর' বা 'ডিফল্ট যোগ' চাপুন।"
                } else {
                    "Add configurable designation labels, authorized signatories, signature images (optional), dates, and approval statuses."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        signatures.forEachIndexed { index, entry ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signature_row_$index")
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (bn) "স্বাক্ষর #${index + 1}" else "Signatory #${index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (enabled) {
                            IconButton(
                                onClick = {
                                    onSignaturesChange(signatures.filterIndexed { i, _ -> i != index })
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove Signatory", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = entry.designationLabel,
                            onValueChange = { v ->
                                onSignaturesChange(signatures.mapIndexed { i, item -> if (i == index) item.copy(designationLabel = v) else item })
                            },
                            enabled = enabled,
                            label = { Text(if (bn) "পদবি / লেবেল" else "Designation Label") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = entry.authorizedSignatory,
                            onValueChange = { v ->
                                onSignaturesChange(signatures.mapIndexed { i, item -> if (i == index) item.copy(authorizedSignatory = v) else item })
                            },
                            enabled = enabled,
                            label = { Text(if (bn) "স্বাক্ষরকারীর নাম" else "Authorized Signatory") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = entry.signedDate,
                        onValueChange = { v ->
                            onSignaturesChange(signatures.mapIndexed { i, item -> if (i == index) item.copy(signedDate = v) else item })
                        },
                        enabled = enabled,
                        label = { Text(if (bn) "স্বাক্ষরের তারিখ (YYYY-MM-DD)" else "Signed Date (YYYY-MM-DD)") },
                        placeholder = { Text(today) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ReportSignatureStatus.entries.forEach { st ->
                            FilterChip(
                                selected = entry.statusEnum() == st,
                                onClick = {
                                    if (enabled) {
                                        onSignaturesChange(signatures.mapIndexed { i, item ->
                                            if (i == index) item.copy(
                                                approvalStatus = st.name,
                                                signedDate = if (st == ReportSignatureStatus.APPROVED && item.signedDate.isBlank()) today else item.signedDate
                                            ) else item
                                        })
                                    }
                                },
                                label = { Text(st.label(language), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    val previewBitmap = remember(entry.signatureImageRef) {
                        decodeSignaturePreviewBitmap(entry.signatureImageRef)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap.asImageBitmap(),
                                contentDescription = "Signature Image",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .width(96.dp)
                                    .height(38.dp)
                                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(6.dp))
                            )
                        }
                        if (enabled) {
                            OutlinedButton(
                                onClick = {
                                    targetIndex = index
                                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (entry.signatureImageRef.isNotBlank()) {
                                        if (bn) "ছবি পরিবর্তন" else "Replace Signature"
                                    } else {
                                        if (bn) "স্বাক্ষরের ছবি বাছাই" else "Pick Signature Image"
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            if (entry.signatureImageRef.isNotBlank()) {
                                TextButton(onClick = {
                                    onSignaturesChange(signatures.mapIndexed { i, item ->
                                        if (i == index) item.copy(signatureImageRef = "") else item
                                    })
                                }) {
                                    Text(if (bn) "মুছুন" else "Clear", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (enabled && signatures.size < 6) {
            OutlinedButton(
                onClick = {
                    val next = ReportSignatureEntry(
                        designationLabel = if (bn) "অনুমোদনকারী কর্মকর্তা" else "Authorized Official",
                        signedDate = today,
                        approvalStatus = ReportSignatureStatus.PENDING.name
                    )
                    onSignaturesChange(signatures + next)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_signature_entry_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (bn) "নতুন স্বাক্ষর ঘর যোগ করুন" else "Add Signature Section")
            }
        }
        HorizontalDivider()
    }
}

private fun persistSignatureThumbnail(context: Context, uri: Uri): String? {
    return runCatching {
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return null
        val maxW = 320
        val maxH = 120
        val scale = minOf(maxW.toFloat() / raw.width.coerceAtLeast(1), maxH.toFloat() / raw.height.coerceAtLeast(1), 1f)
        val targetW = (raw.width * scale).toInt().coerceAtLeast(1)
        val targetH = (raw.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
        val dir = File(context.filesDir, "signatures").apply { mkdirs() }
        val out = File(dir, "sig_${UUID.randomUUID()}.png")
        FileOutputStream(out).use { fos ->
            scaled.compress(Bitmap.CompressFormat.PNG, 90, fos)
        }
        if (scaled != raw) scaled.recycle()
        raw.recycle()
        out.absolutePath
    }.getOrNull()
}

private fun decodeSignaturePreviewBitmap(path: String): Bitmap? {
    if (path.isBlank()) return null
    val file = File(path)
    if (!file.exists()) return null
    return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
}
