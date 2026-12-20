package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class FileInventoryStatus(val labelBn: String, val labelEn: String) {
    VERIFIED("যাচাইকৃত", "Verified"),
    MISSING_FILE("ফাইল অনুপস্থিত", "Missing File"),
    HASH_MISMATCH("চেকসাম অমিল", "Checksum Mismatch"),
    LOCAL_ONLY("শুধু লোকাল", "Local Only"),
    CLOUD_SYNCED("ক্লাউড সিঙ্কড", "Cloud Synced");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn
}

data class FileInventoryItem(
    val documentId: String,
    val title: String,
    val refNumber: String,
    val fileType: String,
    val sizeBytes: Long,
    val compressedBytes: Long,
    val sha256: String,
    val uriString: String,
    val storageRemotePath: String,
    val status: FileInventoryStatus,
    val detailBn: String,
    val detailEn: String
) {
    fun detail(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) detailBn else detailEn
}

data class FileInventoryAuditSummary(
    val items: List<FileInventoryItem> = emptyList(),
    val totalCount: Int = 0,
    val verifiedCount: Int = 0,
    val missingCount: Int = 0,
    val hashMismatchCount: Int = 0,
    val localOnlyCount: Int = 0,
    val cloudSyncedCount: Int = 0,
    val totalSizeBytes: Long = 0L,
    val compressedSizeBytes: Long = 0L
) {
    val hasIssues: Boolean get() = missingCount > 0 || hashMismatchCount > 0
}

object BackupFileInventoryEngine {
    fun audit(
        documents: List<ArchiveDocument>,
        uriReadableCheck: (String) -> Boolean,
        shaComputeCheck: ((String) -> String?)? = null
    ): FileInventoryAuditSummary {
        val items = documents.map { doc ->
            val hasUri = doc.uriString.isNotBlank()
            val hasRemote = doc.storageRemotePath.isNotBlank()
            val readable = if (hasUri) uriReadableCheck(doc.uriString) else false

            val (status, detailBn, detailEn) = when {
                !hasUri && !hasRemote -> Triple(
                    FileInventoryStatus.MISSING_FILE,
                    "কোনো লোকাল URI বা ক্লাউড পাথ যুক্ত নেই",
                    "No local URI or cloud path attached"
                )
                hasUri && !readable && hasRemote -> Triple(
                    FileInventoryStatus.CLOUD_SYNCED,
                    "ডিভাইসে লোকাল কপি নেই, তবে ক্লাউড রেফারেন্স সক্রিয়",
                    "Local file moved, cloud reference intact"
                )
                hasUri && !readable -> Triple(
                    FileInventoryStatus.MISSING_FILE,
                    "লোকাল ফাইলটি পাওয়া যায়নি — পুনরায় সংযুক্ত করুন",
                    "Local file missing or permission revoked — relink required"
                )
                hasUri && readable && shaComputeCheck != null && doc.contentHash.isNotBlank() -> {
                    val actualHash = shaComputeCheck(doc.uriString)
                    when {
                        actualHash == null -> Triple(
                            FileInventoryStatus.MISSING_FILE,
                            "ফাইলের বাইট পড়া যায়নি",
                            "Unable to read file bytes for SHA-256 verification"
                        )
                        !actualHash.equals(doc.contentHash, ignoreCase = true) -> Triple(
                            FileInventoryStatus.HASH_MISMATCH,
                            "ফাইলের SHA-256 হ্যাশ মূল রেকর্ডের সাথে মিলছে না",
                            "File SHA-256 digest differs from recorded metadata"
                        )
                        hasRemote -> Triple(
                            FileInventoryStatus.VERIFIED,
                            "SHA-256 ও লোকাল/ক্লাউড রেফারেন্স সম্পূর্ণ সঠিক",
                            "SHA-256 digest and local/cloud references verified"
                        )
                        else -> Triple(
                            FileInventoryStatus.LOCAL_ONLY,
                            "লোকাল ফাইল ও SHA-256 সঠিক (ক্লাউড স্টোরেজ পাথ নেই)",
                            "Local file verified with SHA-256 (local-only reference)"
                        )
                    }
                }
                hasUri && readable && hasRemote -> Triple(
                    FileInventoryStatus.VERIFIED,
                    "লোকাল ফাইল এবং ক্লাউড পাথ উভয়ই বিদ্যমান",
                    "Local file accessible with cloud reference"
                )
                hasUri && readable -> Triple(
                    FileInventoryStatus.LOCAL_ONLY,
                    "লোকাল ফাইল সংরক্ষিত আছে (JSON ব্যাকআপে মেটাডেটা নিরাপদ)",
                    "Local file readable (metadata backed up in JSON)"
                )
                else -> Triple(
                    FileInventoryStatus.CLOUD_SYNCED,
                    "ক্লাউড পাথ যুক্ত আছে",
                    "Cloud path recorded"
                )
            }

            FileInventoryItem(
                documentId = doc.id,
                title = doc.title,
                refNumber = doc.refNumber,
                fileType = doc.fileType,
                sizeBytes = doc.fileSizeBytes,
                compressedBytes = doc.compressedSizeBytes.takeIf { it > 0L } ?: doc.fileSizeBytes,
                sha256 = doc.contentHash,
                uriString = doc.uriString,
                storageRemotePath = doc.storageRemotePath,
                status = status,
                detailBn = detailBn,
                detailEn = detailEn
            )
        }

        return FileInventoryAuditSummary(
            items = items,
            totalCount = items.size,
            verifiedCount = items.count { it.status == FileInventoryStatus.VERIFIED },
            missingCount = items.count { it.status == FileInventoryStatus.MISSING_FILE },
            hashMismatchCount = items.count { it.status == FileInventoryStatus.HASH_MISMATCH },
            localOnlyCount = items.count { it.status == FileInventoryStatus.LOCAL_ONLY },
            cloudSyncedCount = items.count { it.status == FileInventoryStatus.CLOUD_SYNCED },
            totalSizeBytes = items.sumOf { it.sizeBytes },
            compressedSizeBytes = items.sumOf { it.compressedBytes }
        )
    }
}

data class BackupRetentionPolicy(
    val dailyCount: Int = 7,
    val weeklyCount: Int = 4,
    val monthlyCount: Int = 12,
    val autoPruneEnabled: Boolean = false
)

object RetentionPolicyEngine {
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    /**
     * Selects obsolete backups eligible for pruning according to Daily / Weekly / Monthly retention.
     * INVARIANT:
     * 1. NEVER deletes the latest verified RECOVERY_POINT.
     * 2. NEVER deletes the sole/latest verified backup record.
     */
    fun selectObsoleteBackups(
        records: List<BackupRecord>,
        policy: BackupRetentionPolicy,
        nowMillis: Long = System.currentTimeMillis()
    ): List<BackupRecord> {
        if (records.size <= 1) return emptyList()

        val sortedNewestFirst = records.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        val protectedIds = mutableSetOf<String>()

        // Protect latest verified recovery point ALWAYS
        sortedNewestFirst.firstOrNull {
            it.typeEnum() == BackupType.RECOVERY_POINT && it.status.equals("VERIFIED", ignoreCase = true) && it.id.isNotBlank()
        }?.let { protectedIds.add(it.id) }

        // Protect latest verified backup snapshot ALWAYS
        sortedNewestFirst.firstOrNull {
            it.status.equals("VERIFIED", ignoreCase = true) && it.id.isNotBlank()
        }?.let { protectedIds.add(it.id) }

        val dailyBucket = mutableListOf<BackupRecord>()
        val weeklyBucket = mutableListOf<BackupRecord>()
        val monthlyBucket = mutableListOf<BackupRecord>()

        sortedNewestFirst.forEach { rec ->
            if (rec.id in protectedIds || rec.id.isBlank()) return@forEach
            val ts = rec.createdAt?.toDate()?.time ?: nowMillis
            val ageDays = ((nowMillis - ts).coerceAtLeast(0L)) / DAY_MS
            when {
                ageDays <= 7L -> dailyBucket.add(rec)
                ageDays <= 35L -> weeklyBucket.add(rec)
                else -> monthlyBucket.add(rec)
            }
        }

        val dailyCap = policy.dailyCount.coerceAtLeast(1)
        val weeklyCap = policy.weeklyCount.coerceAtLeast(1)
        val monthlyCap = policy.monthlyCount.coerceAtLeast(1)

        val obsolete = buildList {
            if (dailyBucket.size > dailyCap) addAll(dailyBucket.drop(dailyCap))
            if (weeklyBucket.size > weeklyCap) addAll(weeklyBucket.drop(weeklyCap))
            if (monthlyBucket.size > monthlyCap) addAll(monthlyBucket.drop(monthlyCap))
        }.filterNot { it.id in protectedIds }

        return obsolete
    }
}

object NextScheduledBackupCalculator {
    fun computeNextRunMillis(
        frequency: BackupScheduleFrequency,
        lastBackupAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        if (frequency == BackupScheduleFrequency.OFF || frequency.intervalMillis <= 0L) return null
        val anchor = if (lastBackupAtMillis > 0L) lastBackupAtMillis else nowMillis
        val candidate = anchor + frequency.intervalMillis
        return if (candidate <= nowMillis) nowMillis + 60_000L else candidate
    }

    fun formatNextRun(
        frequency: BackupScheduleFrequency,
        lastBackupAtMillis: Long,
        language: AppLanguage,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val nextMs = computeNextRunMillis(frequency, lastBackupAtMillis, nowMillis)
            ?: return if (language == AppLanguage.BENGALI) "নির্ধারিত নয় (বন্ধ)" else "Not scheduled (Off)"
        return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(nextMs))
    }
}

enum class BackupFailureKind(
    val titleBn: String,
    val titleEn: String,
    val guidanceBn: String,
    val guidanceEn: String
) {
    NETWORK(
        "নেটওয়ার্ক সংযোগ বিচ্ছিন্ন",
        "Network Interrupted",
        "ইন্টারনেট সংযোগ পরীক্ষা করুন। অফলাইন লোকাল স্ন্যাপশট নিরাপদে সংরক্ষিত হয়েছে — সংযোগ ফিরে এলে আবার চেষ্টা করুন।",
        "Check connectivity. A local safety snapshot was kept — retry cloud sync when online."
    ),
    QUOTA(
        "স্টোরেজ বা কোটা সীমা",
        "Storage or Quota Exceeded",
        "পুরোনো অপ্রয়োজনীয় ব্যাকআপগুলো রিটেনশন ক্লিনআপ দিয়ে মুছুন বা বড় ফাইল সংযুক্তি অপসারণ করুন।",
        "Prune obsolete backups using Retention Policy or inspect attachment sizes."
    ),
    CORRUPT_ARCHIVE(
        "ব্যাকআপ ফাইল ক্ষতিগ্রস্ত বা SHA-256 অমিল",
        "Corrupt Archive / SHA-256 Mismatch",
        "ফাইলটির চেকসাম মেলেনি। কোনো রেকর্ড পরিবর্তন করা হয়নি — পূর্ববর্তী যাচাইকৃত স্ন্যাপশট বেছে নিন।",
        "Checksum verification failed. No data was altered — pick an earlier verified snapshot."
    ),
    INTERRUPTED(
        "প্রক্রিয়া মাঝপথে থেমে গেছে",
        "Operation Interrupted",
        "অ্যাপ বা ডিভাইসের প্রক্রিয়া বাধাগ্রস্ত হয়েছে। সেফটি রিকভারি পয়েন্ট অক্ষত আছে — নিরাপদে পুনরায় চেষ্টা করুন।",
        "Task was interrupted safely before completion. Your safety recovery point is intact."
    ),
    DUPLICATE_CONFLICT(
        "ডুপ্লিকেট রেকর্ড শনাক্ত",
        "Duplicate Record Protection",
        "একই আইডি বা রেফারেন্সের বিদ্যমান রেকর্ড অক্ষুণ্ণ রেখে কেবল নতুন/অনুপস্থিত রেকর্ড যোগ করা হয়েছে।",
        "Existing matching records were preserved without duplication during non-destructive merge."
    ),
    MISSING_ATTACHMENT(
        "অনুপস্থিত সংযুক্তি ফাইল",
        "Missing Document Attachment",
        "কিছু ডকুমেন্টের লোকাল ফাইল ডিভাইসে অনুপস্থিত। ইনভেন্টরি থেকে ফাইলটি পুনরায় লিংক করুন।",
        "Some document attachments are missing locally. Re-link files from the File Inventory panel."
    );

    fun title(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) titleBn else titleEn
    fun guidance(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) guidanceBn else guidanceEn

    companion object {
        fun classify(errorMessage: String?): BackupFailureKind {
            val msg = errorMessage.orEmpty().lowercase(Locale.US)
            return when {
                "checksum" in msg || "corrupt" in msg || "sha-256" in msg || "invalid json" in msg -> CORRUPT_ARCHIVE
                "quota" in msg || "limit" in msg || "space" in msg || "25 mb" in msg -> QUOTA
                "missing" in msg || "attachment" in msg || "not found" in msg -> MISSING_ATTACHMENT
                "duplicate" in msg || "conflict" in msg -> DUPLICATE_CONFLICT
                "network" in msg || "unavailable" in msg || "offline" in msg || "timeout" in msg -> NETWORK
                else -> INTERRUPTED
            }
        }
    }
}

data class LocalBackupSnapshotMeta(
    val fileName: String,
    val createdAtMillis: Long,
    val sizeBytes: Long,
    val sha256: String,
    val recordCount: Int,
    val backupType: BackupType
)

data class DeviceMigrationStatus(
    val accountLinked: Boolean,
    val accountLabel: String,
    val cloudVerifiedBackupCount: Int,
    val latestBackupDateLabel: String,
    val offlineDraftsPending: Int,
    val missingFilesCount: Int,
    val isReadyForDeviceMigration: Boolean
)
