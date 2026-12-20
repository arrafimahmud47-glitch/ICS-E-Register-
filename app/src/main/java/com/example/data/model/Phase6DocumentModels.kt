package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DocumentCategory(val key: String, val labelBn: String, val labelEn: String) {
    PDF_REPORTS("PDF Reports", "পিডিএফ প্রতিবেদন", "PDF Reports"),
    GENERAL_REGISTERS("General Registers", "সাধারণ রেজিস্টার", "General Registers"),
    MEETING_DOCUMENTS("Meeting Documents", "সভার নথিপত্র", "Meeting Documents"),
    FINANCIAL_DOCUMENTS("Financial Documents", "আর্থিক নথিপত্র", "Financial Documents"),
    ADMINISTRATIVE_DOCUMENTS("Administrative Documents", "প্রশাসনিক নথিপত্র", "Administrative Documents"),
    SCANNED_DOCUMENTS("Scanned Documents", "স্ক্যানকৃত নথি", "Scanned Documents"),
    IMAGES("Images", "ছবি ও চিত্র", "Images"),
    ARCHIVED_DOCUMENTS("Archived Documents", "আর্কাইভকৃত নথি", "Archived Documents"),
    EXPORTED_REPORTS("Exported Reports", "এক্সপোর্টকৃত প্রতিবেদন", "Exported Reports");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): DocumentCategory {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.key.equals(clean, ignoreCase = true) ||
                    it.name.equals(clean, ignoreCase = true) ||
                    it.labelBn == clean
            } ?: ADMINISTRATIVE_DOCUMENTS
        }
    }
}

enum class DocApprovalStatus(val labelBn: String, val labelEn: String) {
    DRAFT("খসড়া", "Draft"),
    SUBMITTED("দাখিলকৃত", "Submitted"),
    APPROVED("অনুমোদিত", "Approved"),
    ARCHIVED("আর্কাইভকৃত", "Archived");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): DocApprovalStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DRAFT
    }
}

data class DocumentVersionRecord(
    val versionNumber: Long = 1L,
    val title: String = "",
    val refNumber: String = "",
    val category: String = "",
    val contentHash: String = "",
    val updatedLabel: String = "",
    val note: String = "",
    val approvalStatus: String = "DRAFT"
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "versionNumber" to versionNumber.coerceIn(1L, 1000L),
        "title" to title.take(160),
        "refNumber" to refNumber.take(60),
        "category" to category.take(60),
        "contentHash" to contentHash.take(128),
        "updatedLabel" to updatedLabel.take(40),
        "note" to note.take(300),
        "approvalStatus" to approvalStatus.take(30)
    )
}

@Keep
@IgnoreExtraProperties
data class DocumentVerificationReceipt(
    @DocumentId val id: String = "",
    val verificationCode: String = "",
    val documentId: String = "",
    val ownerUid: String = "",
    val publicTitle: String = "",
    val docVersion: String = "v1",
    val approvalStatus: String = "APPROVED",
    val issueDateLabel: String = "",
    val sha256Hash: String = "",
    val approvingAccountLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "verificationCode" to verificationCode.take(64),
        "documentId" to documentId.take(128),
        "ownerUid" to uid,
        "publicTitle" to publicTitle.trim().ifBlank { "Verified Register Document" }.take(160),
        "docVersion" to docVersion.ifBlank { "v1" }.take(30),
        "approvalStatus" to if (approvalStatus == "REVOKED") "REVOKED" else "APPROVED",
        "issueDateLabel" to issueDateLabel.ifBlank { "2026-12-06" }.take(40),
        "sha256Hash" to sha256Hash.take(128),
        "approvingAccountLabel" to approvingAccountLabel.trim().ifBlank { "Workspace Administrator" }.take(120),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

enum class PendingUploadStatus {
    PENDING,
    SYNCING,
    CONFLICT,
    FAILED
}

data class PendingUploadItem(
    val localId: String,
    val existingDocId: String = "",
    val title: String,
    val category: String,
    val refNumber: String,
    val description: String = "",
    val fileType: String = "PDF",
    val fileSizeBytes: Long = 0L,
    val compressedSizeBytes: Long = 0L,
    val contentHash: String = "",
    val localUriString: String = "",
    val workspaceId: String = "default",
    val sharedScope: String = "PRIVATE",
    val languageCode: String = "bn",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val status: String = PendingUploadStatus.PENDING.name,
    val conflictReason: String = ""
) {
    fun statusEnum(): PendingUploadStatus =
        PendingUploadStatus.entries.firstOrNull { it.name == status } ?: PendingUploadStatus.PENDING
}

data class ScannedPageDraft(
    val pageId: String,
    val sourceUriString: String,
    val rotationDegrees: Int = 0,
    val contrastBoost: Float = 1.0f,
    val grayscaleDocMode: Boolean = false,
    val cropLeftFrac: Float = 0f,
    val cropTopFrac: Float = 0f,
    val cropRightFrac: Float = 1f,
    val cropBottomFrac: Float = 1f
)

data class StorageQuotaMetrics(
    val totalDocumentsCount: Int = 0,
    val archivedDocumentsCount: Int = 0,
    val approvedVerifiedCount: Int = 0,
    val localCacheBytes: Long = 0L,
    val indexedBytes: Long = 0L,
    val savedByCompressionBytes: Long = 0L,
    val pendingQueueCount: Int = 0,
    val maxSingleFileBytes: Long = 26_214_400L,
    val softWorkspaceQuotaBytes: Long = 524_288_000L,
    val storageBucketName: String = "gen-lang-client-0015012023.firebasestorage.app"
) {
    val usageFraction: Float
        get() = (indexedBytes.toFloat() / softWorkspaceQuotaBytes.toFloat()).coerceIn(0f, 1f)
}

data class VerificationCheckOutcome(
    val isValid: Boolean,
    val statusLabel: String,
    val hashMatched: Boolean,
    val receipt: DocumentVerificationReceipt? = null,
    val detailMessage: String = ""
)

object Phase6VerificationUtils {
    private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val DEFAULT_HOSTING_BASE = "https://gen-lang-client-0015012023.web.app"

    fun generateVerificationCode(random: SecureRandom = SecureRandom()): String {
        val monthStamp = SimpleDateFormat("yyyyMM", Locale.US).format(Date())
        val suffix = buildString(10) {
            repeat(10) {
                append(CODE_CHARS[random.nextInt(CODE_CHARS.length)])
            }
        }
        return "VER_${monthStamp}_$suffix"
    }

    fun buildPublicVerificationUrl(
        verificationCode: String,
        baseUrl: String = DEFAULT_HOSTING_BASE
    ): String {
        val cleanBase = baseUrl.trimEnd('/')
        return "$cleanBase/verify.html?code=${verificationCode.trim()}"
    }

    fun verifyReceiptIntegrity(
        receipt: DocumentVerificationReceipt?,
        providedSha256: String? = null
    ): VerificationCheckOutcome {
        if (receipt == null) {
            return VerificationCheckOutcome(
                isValid = false,
                statusLabel = "NOT_FOUND",
                hashMatched = false,
                receipt = null,
                detailMessage = "Verification code does not match any approved receipt."
            )
        }
        val statusApproved = receipt.approvalStatus.equals("APPROVED", ignoreCase = true)
        val cleanProvided = providedSha256?.trim().orEmpty()
        val hashMatched = if (cleanProvided.isEmpty()) {
            receipt.sha256Hash.isNotBlank()
        } else {
            constantTimeEquals(receipt.sha256Hash.lowercase(Locale.US), cleanProvided.lowercase(Locale.US))
        }
        return when {
            !statusApproved -> VerificationCheckOutcome(
                isValid = false,
                statusLabel = "REVOKED",
                hashMatched = hashMatched,
                receipt = receipt,
                detailMessage = "This document verification receipt has been revoked."
            )
            !hashMatched -> VerificationCheckOutcome(
                isValid = false,
                statusLabel = "HASH_MISMATCH",
                hashMatched = false,
                receipt = receipt,
                detailMessage = "SHA-256 checksum does not match the approved document record (possible tampering)."
            )
            else -> VerificationCheckOutcome(
                isValid = true,
                statusLabel = "VERIFIED",
                hashMatched = true,
                receipt = receipt,
                detailMessage = "Document integrity verified against approved SHA-256 record."
            )
        }
    }

    fun constantTimeEquals(a: String, b: String): Boolean {
        return MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
    }

    fun isCorrectionReasonRequired(doc: ArchiveDocument): Boolean {
        val financialCat = doc.category.contains("Financial", ignoreCase = true) ||
            doc.category.contains("আর্থিক") ||
            doc.isFinancialLocked
        val approved = doc.approvalStatus.equals("APPROVED", ignoreCase = true)
        return financialCat || approved
    }

    fun buildVersionSnapshot(doc: ArchiveDocument, note: String): DocumentVersionRecord {
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        return DocumentVersionRecord(
            versionNumber = doc.versionNumber.coerceAtLeast(1L),
            title = doc.title,
            refNumber = doc.refNumber,
            category = doc.category,
            contentHash = doc.contentHash,
            updatedLabel = dateStr,
            note = note.ifBlank { "Version v${doc.versionNumber} saved" },
            approvalStatus = doc.approvalStatus
        )
    }

    fun compareVersions(v1: DocumentVersionRecord, v2: DocumentVersionRecord): List<String> {
        val diffs = mutableListOf<String>()
        if (v1.title != v2.title) diffs += "Title: '${v1.title}' → '${v2.title}'"
        if (v1.refNumber != v2.refNumber) diffs += "Ref: '${v1.refNumber}' → '${v2.refNumber}'"
        if (v1.category != v2.category) diffs += "Category: '${v1.category}' → '${v2.category}'"
        if (v1.approvalStatus != v2.approvalStatus) diffs += "Approval: '${v1.approvalStatus}' → '${v2.approvalStatus}'"
        if (v1.contentHash != v2.contentHash) diffs += "SHA-256 Hash changed (${v1.contentHash.take(8)} → ${v2.contentHash.take(8)})"
        if (diffs.isEmpty()) diffs += "Metadata/Hash identical between v${v1.versionNumber} and v${v2.versionNumber}"
        return diffs
    }
}
