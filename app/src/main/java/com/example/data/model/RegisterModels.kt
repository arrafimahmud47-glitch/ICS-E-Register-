package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppLanguage(val code: String) {
    BENGALI("bn"),
    ENGLISH("en");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: BENGALI
    }
}

enum class ThemePreference {
    LIGHT,
    DARK,
    SYSTEM;

    companion object {
        fun fromRaw(raw: String?): ThemePreference =
            entries.firstOrNull { it.name == raw } ?: LIGHT
    }
}

enum class UserRole {
    SUPER_ADMIN,
    ADMIN,
    EDITOR,
    VIEWER;

    fun isAdminOrSuper(): Boolean = this == SUPER_ADMIN || this == ADMIN
    fun canEdit(): Boolean = this != VIEWER
    fun canManageSettings(): Boolean = isAdminOrSuper()
    fun canManageRoles(): Boolean = isAdminOrSuper()
    fun canRunAutomation(): Boolean = isAdminOrSuper()
    fun canManageSystemConfig(): Boolean = this == SUPER_ADMIN

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: ADMIN
    }
}

enum class RecordStatus {
    PENDING,
    IN_PROGRESS,
    COMPLETED,
    ARCHIVED;

    companion object {
        fun fromRaw(raw: String?): RecordStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class TransactionType {
    INCOME,
    EXPENDITURE;

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: INCOME
    }
}

enum class DecisionItemType {
    DECISION,
    TASK;

    companion object {
        fun fromRaw(raw: String?): DecisionItemType =
            entries.firstOrNull { it.name == raw } ?: DECISION
    }
}

enum class ArchiveFileType {
    PDF,
    JPG,
    JPEG,
    PNG,
    DOCX,
    XLSX,
    TXT;

    companion object {
        fun fromRaw(raw: String?): ArchiveFileType =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: PDF
    }
}

enum class SharedScope {
    PRIVATE,
    EDITOR,
    VIEWER;

    companion object {
        fun fromRaw(raw: String?): SharedScope =
            entries.firstOrNull { it.name == raw } ?: PRIVATE
    }
}

enum class NotificationCategory {
    TASK,
    DEADLINE,
    WORKFLOW,
    BACKUP,
    SYNC,
    DOCUMENT,
    SECURITY,
    MAINTENANCE,
    AUTOMATION,
    CERTIFICATE;

    companion object {
        fun fromRaw(raw: String?): NotificationCategory =
            entries.firstOrNull { it.name == raw } ?: TASK
    }
}

inline fun <reified T : Enum<T>> safeEnum(raw: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name == raw } ?: default

@Keep
@IgnoreExtraProperties
data class UserProfileSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Administrator",
    val email: String = "",
    val role: String = UserRole.ADMIN.name,
    val workspaceName: String = "E-Register",
    val workspaceLabel: String = "Primary Workspace",
    val language: String = AppLanguage.BENGALI.code,
    val themeMode: String = ThemePreference.LIGHT.name,
    val openingBalancePaisa: Long = 0L,
    val mfaEnabled: Boolean = false,
    val notifyTasks: Boolean = true,
    val notifyDeadlines: Boolean = true,
    val notifyBackup: Boolean = true,
    val notifySync: Boolean = true,
    val notifyDocs: Boolean = true,
    val notifyWorkflow: Boolean = true,
    val notifyMaintenance: Boolean = true,
    val notifyCertificates: Boolean = true,
    val autoBackupEnabled: Boolean = false,
    val autoReportReminderEnabled: Boolean = true,
    val storageSoftLimitMb: Long = 250L,
    val retentionDays: Long = 365L,
    val sessionTimeoutMinutes: Long = 60L,
    val phoneMasked: String = "",
    val phoneHash: String = "",
    val phoneVerified: Boolean = false,
    val authProviders: List<String> = emptyList(),
    val phoneAuthProvider: String = PhoneAuthProviderType.FIREBASE_PHONE_AUTH.name,
    val smsOtpEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole = UserRole.fromRaw(role)
    fun languageEnum(): AppLanguage = AppLanguage.fromCode(language)
    fun themeEnum(): ThemePreference = ThemePreference.fromRaw(themeMode)
    fun phoneProviderEnum(): PhoneAuthProviderType = PhoneAuthProviderType.fromRaw(phoneAuthProvider)

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "displayName" to displayName.take(80).ifBlank { "Administrator" },
        "email" to email.take(120),
        "role" to UserRole.fromRaw(role).name,
        "workspaceName" to workspaceName.take(100).ifBlank { "E-Register" },
        "workspaceLabel" to workspaceLabel.take(80).ifBlank { "Primary Workspace" },
        "language" to AppLanguage.fromCode(language).code,
        "themeMode" to ThemePreference.fromRaw(themeMode).name,
        "openingBalancePaisa" to openingBalancePaisa.coerceAtLeast(0L),
        "mfaEnabled" to mfaEnabled,
        "notifyTasks" to notifyTasks,
        "notifyDeadlines" to notifyDeadlines,
        "notifyBackup" to notifyBackup,
        "notifySync" to notifySync,
        "notifyDocs" to notifyDocs,
        "notifyWorkflow" to notifyWorkflow,
        "notifyMaintenance" to notifyMaintenance,
        "notifyCertificates" to notifyCertificates,
        "autoBackupEnabled" to autoBackupEnabled,
        "autoReportReminderEnabled" to autoReportReminderEnabled,
        "storageSoftLimitMb" to storageSoftLimitMb.coerceIn(50L, 1024L),
        "retentionDays" to retentionDays.coerceIn(30L, 3650L),
        "sessionTimeoutMinutes" to sessionTimeoutMinutes.coerceIn(5L, 1440L),
        "phoneMasked" to phoneMasked.take(30),
        "phoneHash" to phoneHash.take(128),
        "phoneVerified" to phoneVerified,
        "authProviders" to authProviders.take(10),
        "phoneAuthProvider" to PhoneAuthProviderType.fromRaw(phoneAuthProvider).name,
        "smsOtpEnabled" to smsOtpEnabled,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class NoteRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = "General",
    val tags: List<String> = emptyList(),
    val templateName: String = "Standard Register",
    val highlighted: Boolean = false,
    val favorite: Boolean = false,
    val archived: Boolean = false,
    val dateLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "title" to title.trim().take(160),
        "content" to content.take(20000),
        "category" to category.trim().ifBlank { "General" }.take(60),
        "tags" to tags.map { it.trim() }.filter { it.isNotEmpty() }.take(10),
        "templateName" to templateName.ifBlank { "Standard Register" }.take(60),
        "highlighted" to highlighted,
        "favorite" to favorite,
        "archived" to archived,
        "dateLabel" to dateLabel.ifBlank { "2026-12-04" }.take(40),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "title" to title.trim().take(160),
        "content" to content.take(20000),
        "category" to category.trim().ifBlank { "General" }.take(60),
        "tags" to tags.map { it.trim() }.filter { it.isNotEmpty() }.take(10),
        "templateName" to templateName.ifBlank { "Standard Register" }.take(60),
        "highlighted" to highlighted,
        "favorite" to favorite,
        "archived" to archived,
        "dateLabel" to dateLabel.ifBlank { "2026-12-04" }.take(40),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class MeetingRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val refNumber: String = "",
    val title: String = "",
    val meetingDate: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val location: String = "",
    val category: String = "General",
    val agenda: String = "",
    val summary: String = "",
    val decisions: String = "",
    val followUpTasks: String = "",
    val aggregateAttendance: Long = 0L,
    val workspaceId: String = "default",
    val attachments: List<String> = emptyList(),
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "refNumber" to refNumber.trim().take(50),
        "title" to title.trim().take(160),
        "meetingDate" to meetingDate.trim().take(30),
        "startTime" to startTime.trim().take(20),
        "endTime" to endTime.trim().take(20),
        "location" to location.trim().take(160),
        "category" to category.trim().ifBlank { "General" }.take(60),
        "agenda" to agenda.take(5000),
        "summary" to summary.take(10000),
        "decisions" to decisions.take(5000),
        "followUpTasks" to followUpTasks.take(5000),
        "aggregateAttendance" to aggregateAttendance.coerceAtLeast(0L),
        "workspaceId" to workspaceId.trim().ifBlank { "default" }.take(60),
        "attachments" to attachments.take(10),
        "archived" to archived,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "refNumber" to refNumber.trim().take(50),
        "title" to title.trim().take(160),
        "meetingDate" to meetingDate.trim().take(30),
        "startTime" to startTime.trim().take(20),
        "endTime" to endTime.trim().take(20),
        "location" to location.trim().take(160),
        "category" to category.trim().ifBlank { "General" }.take(60),
        "agenda" to agenda.take(5000),
        "summary" to summary.take(10000),
        "decisions" to decisions.take(5000),
        "followUpTasks" to followUpTasks.take(5000),
        "aggregateAttendance" to aggregateAttendance.coerceAtLeast(0L),
        "workspaceId" to workspaceId.trim().ifBlank { "default" }.take(60),
        "attachments" to attachments.take(10),
        "archived" to archived,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ActivityRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val activityDate: String = "",
    val category: String = "Operations",
    val description: String = "",
    val location: String = "",
    val relatedDocs: String = "",
    val budgetRef: String = "",
    val activityCount: Long = 1L,
    val workspaceId: String = "default",
    val status: String = RecordStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): RecordStatus = RecordStatus.fromRaw(status)

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "title" to title.trim().take(160),
        "activityDate" to activityDate.trim().take(30),
        "category" to category.trim().ifBlank { "Operations" }.take(60),
        "description" to description.take(5000),
        "location" to location.trim().take(160),
        "relatedDocs" to relatedDocs.trim().take(500),
        "budgetRef" to budgetRef.trim().take(80),
        "activityCount" to activityCount.coerceIn(1L, 10000L),
        "workspaceId" to workspaceId.trim().ifBlank { "default" }.take(60),
        "status" to RecordStatus.fromRaw(status).name,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "title" to title.trim().take(160),
        "activityDate" to activityDate.trim().take(30),
        "category" to category.trim().ifBlank { "Operations" }.take(60),
        "description" to description.take(5000),
        "location" to location.trim().take(160),
        "relatedDocs" to relatedDocs.trim().take(500),
        "budgetRef" to budgetRef.trim().take(80),
        "activityCount" to activityCount.coerceIn(1L, 10000L),
        "workspaceId" to workspaceId.trim().ifBlank { "default" }.take(60),
        "status" to RecordStatus.fromRaw(status).name,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FinancialTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val txType: String = TransactionType.INCOME.name,
    val txDate: String = "",
    val reference: String = "",
    val category: String = "General",
    val amountPaisa: Long = 0L,
    val description: String = "",
    val receiptName: String = "",
    val correctionNote: String = "",
    val revisionCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): TransactionType = TransactionType.fromRaw(txType)

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "txType" to TransactionType.fromRaw(txType).name,
        "txDate" to txDate.trim().take(30),
        "reference" to reference.trim().take(60),
        "category" to category.trim().ifBlank { "General" }.take(60),
        "amountPaisa" to amountPaisa.coerceAtLeast(1L),
        "description" to description.take(1000),
        "receiptName" to receiptName.trim().take(200),
        "correctionNote" to correctionNote.take(500),
        "revisionCount" to revisionCount.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class DecisionTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemType: String = DecisionItemType.DECISION.name,
    val refNumber: String = "",
    val title: String = "",
    val decisionDate: String = "",
    val description: String = "",
    val responsibleRole: String = "Coordinator",
    val deadline: String = "",
    val status: String = RecordStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun itemTypeEnum(): DecisionItemType = DecisionItemType.fromRaw(itemType)
    fun statusEnum(): RecordStatus = RecordStatus.fromRaw(status)

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "itemType" to DecisionItemType.fromRaw(itemType).name,
        "refNumber" to refNumber.trim().take(50),
        "title" to title.trim().take(160),
        "decisionDate" to decisionDate.trim().take(30),
        "description" to description.take(5000),
        "responsibleRole" to responsibleRole.trim().ifBlank { "Coordinator" }.take(80),
        "deadline" to deadline.trim().take(30),
        "status" to RecordStatus.fromRaw(status).name,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "itemType" to DecisionItemType.fromRaw(itemType).name,
        "refNumber" to refNumber.trim().take(50),
        "title" to title.trim().take(160),
        "decisionDate" to decisionDate.trim().take(30),
        "description" to description.take(5000),
        "responsibleRole" to responsibleRole.trim().ifBlank { "Coordinator" }.take(80),
        "deadline" to deadline.trim().take(30),
        "status" to RecordStatus.fromRaw(status).name,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ArchiveDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Administrative Documents",
    val refNumber: String = "",
    val description: String = "",
    val fileType: String = ArchiveFileType.PDF.name,
    val fileSizeBytes: Long = 0L,
    val compressedSizeBytes: Long = 0L,
    val contentHash: String = "",
    val uploadDate: String = "",
    val uriString: String = "",
    val storageRemotePath: String = "",
    val workspaceId: String = "default",
    val sharedScope: String = SharedScope.PRIVATE.name,
    val languageCode: String = "bn",
    val approvalStatus: String = "DRAFT",
    val verificationCode: String = "",
    val approvedByLabel: String = "",
    val approvedAtLabel: String = "",
    val versionNumber: Long = 1L,
    val previousVersionRef: String = "",
    val revisionHistory: List<String> = emptyList(),
    val documentVersions: List<Map<String, Any>> = emptyList(),
    val isFinancialLocked: Boolean = false,
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun fileTypeEnum(): ArchiveFileType = ArchiveFileType.fromRaw(fileType)
    fun sharedScopeEnum(): SharedScope = SharedScope.fromRaw(sharedScope)

    fun parsedVersionRecords(): List<DocumentVersionRecord> = documentVersions.mapIndexed { idx, m ->
        DocumentVersionRecord(
            versionNumber = (m["versionNumber"] as? Number)?.toLong() ?: (idx + 1L),
            title = (m["title"] as? String).orEmpty(),
            refNumber = (m["refNumber"] as? String).orEmpty(),
            category = (m["category"] as? String).orEmpty(),
            contentHash = (m["contentHash"] as? String).orEmpty(),
            updatedLabel = (m["updatedLabel"] as? String).orEmpty(),
            note = (m["note"] as? String).orEmpty(),
            approvalStatus = (m["approvalStatus"] as? String).orEmpty().ifBlank { "DRAFT" }
        )
    }

    fun toCreateMap(uid: String): Map<String, Any> = buildMap {
        put("userId", uid)
        put("title", title.trim().take(160))
        put("category", category.trim().ifBlank { "Administrative Documents" }.take(60))
        put("refNumber", refNumber.trim().take(60))
        put("description", description.trim().take(1000))
        put("fileType", ArchiveFileType.fromRaw(fileType).name)
        put("fileSizeBytes", fileSizeBytes.coerceIn(0L, 26_214_400L))
        put("compressedSizeBytes", compressedSizeBytes.coerceIn(0L, 26_214_400L))
        put("contentHash", contentHash.take(128))
        put("uploadDate", uploadDate.trim().ifBlank { "2026-12-06" }.take(30))
        put("uriString", uriString.take(1000))
        if (storageRemotePath.isNotBlank()) put("storageRemotePath", storageRemotePath.take(300))
        put("workspaceId", workspaceId.trim().ifBlank { "default" }.take(60))
        put("sharedScope", SharedScope.fromRaw(sharedScope).name)
        put("languageCode", languageCode.let { if (it in listOf("bn", "en", "bilingual")) it else "bn" })
        put("approvalStatus", approvalStatus.let { if (it in listOf("DRAFT", "SUBMITTED", "APPROVED", "ARCHIVED")) it else "DRAFT" })
        if (verificationCode.isNotBlank()) put("verificationCode", verificationCode.take(64))
        if (approvedByLabel.isNotBlank()) put("approvedByLabel", approvedByLabel.take(120))
        if (approvedAtLabel.isNotBlank()) put("approvedAtLabel", approvedAtLabel.take(40))
        put("versionNumber", versionNumber.coerceIn(1L, 1000L))
        if (previousVersionRef.isNotBlank()) put("previousVersionRef", previousVersionRef.take(120))
        put("revisionHistory", revisionHistory.take(50))
        put("documentVersions", documentVersions.take(25))
        put("isFinancialLocked", isFinancialLocked)
        put("archived", archived)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(): Map<String, Any> = buildMap {
        put("title", title.trim().take(160))
        put("category", category.trim().ifBlank { "Administrative Documents" }.take(60))
        put("refNumber", refNumber.trim().take(60))
        put("description", description.trim().take(1000))
        put("fileType", ArchiveFileType.fromRaw(fileType).name)
        put("fileSizeBytes", fileSizeBytes.coerceIn(0L, 26_214_400L))
        put("compressedSizeBytes", compressedSizeBytes.coerceIn(0L, 26_214_400L))
        put("contentHash", contentHash.take(128))
        put("uriString", uriString.take(1000))
        if (storageRemotePath.isNotBlank()) put("storageRemotePath", storageRemotePath.take(300))
        put("workspaceId", workspaceId.trim().ifBlank { "default" }.take(60))
        put("sharedScope", SharedScope.fromRaw(sharedScope).name)
        put("languageCode", languageCode.let { if (it in listOf("bn", "en", "bilingual")) it else "bn" })
        put("approvalStatus", approvalStatus.let { if (it in listOf("DRAFT", "SUBMITTED", "APPROVED", "ARCHIVED")) it else "DRAFT" })
        if (verificationCode.isNotBlank()) put("verificationCode", verificationCode.take(64))
        if (approvedByLabel.isNotBlank()) put("approvedByLabel", approvedByLabel.take(120))
        if (approvedAtLabel.isNotBlank()) put("approvedAtLabel", approvedAtLabel.take(40))
        put("versionNumber", versionNumber.coerceIn(1L, 1000L))
        if (previousVersionRef.isNotBlank()) put("previousVersionRef", previousVersionRef.take(120))
        put("revisionHistory", revisionHistory.take(50))
        put("documentVersions", documentVersions.take(25))
        put("isFinancialLocked", isFinancialLocked)
        put("archived", archived)
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class WorkspaceMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val memberName: String = "",
    val memberEmail: String = "",
    val role: String = UserRole.VIEWER.name,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole = UserRole.fromRaw(role)

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "memberName" to memberName.trim().take(80),
        "memberEmail" to memberEmail.trim().take(120),
        "role" to UserRole.fromRaw(role).name,
        "active" to active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val action: String = "",
    val module: String = "",
    val targetRef: String = "",
    val summary: String = "",
    val actorEmail: String = "",
    val previousVersionRef: String = "",
    val newVersionRef: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = NotificationCategory.TASK.name,
    val dedupKey: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): NotificationCategory = NotificationCategory.fromRaw(category)
}

enum class NotebookPageStyle(val labelBn: String, val labelEn: String) {
    RULED("রুল করা", "Ruled"),
    BLANK("সাদা পাতা", "Blank"),
    GRID("গ্রিড পাতা", "Grid");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): NotebookPageStyle =
            entries.firstOrNull { it.name == raw } ?: RULED
    }
}

enum class NotebookDesignPreset(
    val titleBn: String,
    val titleEn: String,
    val primaryHex: String,
    val accentHex: String,
    val paperHex: String
) {
    CLASSIC_GREEN("ক্লাসিক সবুজ", "Classic Green", "#1B4332", "#C9A227", "#FFFFFF"),
    ELEGANT_WHITE("এলিগ্যান্ট সাদা", "Elegant White", "#1F2937", "#9CA3AF", "#FFFFFF"),
    ROYAL_DARK("রয়্যাল ডার্ক", "Royal Dark", "#0F172A", "#D4AF37", "#F8FAFC"),
    MINIMAL_CLASSIC("মিনিমাল ক্লাসিক", "Minimal Classic", "#374151", "#CBD5E1", "#FCFBF8"),
    PROFESSIONAL_BLUE("প্রফেশনাল নীল", "Professional Blue", "#1E3A5F", "#60A5FA", "#FFFFFF"),
    ACADEMIC_GRAY("একাডেমিক ধূসর", "Academic Gray", "#334155", "#94A3B8", "#F8FAFC"),
    TRADITIONAL_CREAM("ঐতিহ্যবাহী ক্রিম", "Traditional Cream", "#4A3520", "#C8A97E", "#FDF8EE"),
    MODERN_GOLD("মডার্ন সোনালি", "Modern Gold", "#1B4332", "#C9A227", "#FFFDF7");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) titleBn else titleEn

    companion object {
        fun fromRaw(raw: String?): NotebookDesignPreset =
            entries.firstOrNull { it.name == raw } ?: CLASSIC_GREEN
    }
}

@Keep
@IgnoreExtraProperties
data class NotebookDesignConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val presetKey: String = NotebookDesignPreset.CLASSIC_GREEN.name,
    val coverTitle: String = "E-Register",
    val coverSubtitle: String = "Official Administrative Notebook",
    val paperSize: String = "A4",
    val orientation: String = "PORTRAIT",
    val pageStyle: String = NotebookPageStyle.RULED.name,
    val primaryColorHex: String = "#1B4332",
    val accentColorHex: String = "#C9A227",
    val fontSizePt: Long = 10L,
    val marginPt: Long = 36L,
    val pageHeading: String = "General Register Notes",
    val footerText: String = "E-Register • Free Edition",
    val showDateField: Boolean = true,
    val showPageNumbers: Boolean = true,
    val includeCoverPage: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun presetEnum(): NotebookDesignPreset = NotebookDesignPreset.fromRaw(presetKey)
    fun pageStyleEnum(): NotebookPageStyle = NotebookPageStyle.fromRaw(pageStyle)

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "presetKey" to NotebookDesignPreset.fromRaw(presetKey).name,
        "coverTitle" to coverTitle.trim().ifBlank { "E-Register" }.take(120),
        "coverSubtitle" to coverSubtitle.trim().take(160),
        "paperSize" to if (paperSize == "A5") "A5" else "A4",
        "orientation" to if (orientation == "LANDSCAPE") "LANDSCAPE" else "PORTRAIT",
        "pageStyle" to NotebookPageStyle.fromRaw(pageStyle).name,
        "primaryColorHex" to primaryColorHex.take(12).ifBlank { "#1B4332" },
        "accentColorHex" to accentColorHex.take(12).ifBlank { "#C9A227" },
        "fontSizePt" to fontSizePt.coerceIn(8L, 18L),
        "marginPt" to marginPt.coerceIn(16L, 72L),
        "pageHeading" to pageHeading.trim().take(120),
        "footerText" to footerText.trim().take(120),
        "showDateField" to showDateField,
        "showPageNumbers" to showPageNumbers,
        "includeCoverPage" to includeCoverPage,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "presetKey" to NotebookDesignPreset.fromRaw(presetKey).name,
        "coverTitle" to coverTitle.trim().ifBlank { "E-Register" }.take(120),
        "coverSubtitle" to coverSubtitle.trim().take(160),
        "paperSize" to if (paperSize == "A5") "A5" else "A4",
        "orientation" to if (orientation == "LANDSCAPE") "LANDSCAPE" else "PORTRAIT",
        "pageStyle" to NotebookPageStyle.fromRaw(pageStyle).name,
        "primaryColorHex" to primaryColorHex.take(12).ifBlank { "#1B4332" },
        "accentColorHex" to accentColorHex.take(12).ifBlank { "#C9A227" },
        "fontSizePt" to fontSizePt.coerceIn(8L, 18L),
        "marginPt" to marginPt.coerceIn(16L, 72L),
        "pageHeading" to pageHeading.trim().take(120),
        "footerText" to footerText.trim().take(120),
        "showDateField" to showDateField,
        "showPageNumbers" to showPageNumbers,
        "includeCoverPage" to includeCoverPage,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CustomRegisterTemplate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val baseTemplateType: String = "GENERAL_NOTEBOOK",
    val name: String = "",
    val subtitle: String = "",
    val paperSize: String = "A4",
    val orientation: String = "PORTRAIT",
    val includeSignatures: Boolean = true,
    val footerNote: String = "E-Register",
    val workspaceId: String = "default",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "baseTemplateType" to baseTemplateType.trim().ifBlank { "GENERAL_NOTEBOOK" }.take(60),
        "name" to name.trim().ifBlank { "Custom Template" }.take(120),
        "subtitle" to subtitle.trim().take(160),
        "paperSize" to paperSize.let { if (it in listOf("A4", "A5", "CUSTOM")) it else "A4" },
        "orientation" to if (orientation == "LANDSCAPE") "LANDSCAPE" else "PORTRAIT",
        "includeSignatures" to includeSignatures,
        "footerNote" to footerNote.trim().take(120),
        "workspaceId" to workspaceId.trim().ifBlank { "default" }.take(60),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "baseTemplateType" to baseTemplateType.trim().ifBlank { "GENERAL_NOTEBOOK" }.take(60),
        "name" to name.trim().ifBlank { "Custom Template" }.take(120),
        "subtitle" to subtitle.trim().take(160),
        "paperSize" to paperSize.let { if (it in listOf("A4", "A5", "CUSTOM")) it else "A4" },
        "orientation" to if (orientation == "LANDSCAPE") "LANDSCAPE" else "PORTRAIT",
        "includeSignatures" to includeSignatures,
        "footerNote" to footerNote.trim().take(120),
        "workspaceId" to workspaceId.trim().ifBlank { "default" }.take(60),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

data class LocalDraftNote(
    val localId: String,
    val remoteNoteId: String?,
    val title: String,
    val content: String,
    val category: String,
    val tags: List<String>,
    val templateName: String,
    val highlighted: Boolean,
    val baseRemoteUpdatedMillis: Long,
    val savedAtMillis: Long
)

data class SyncConflict(
    val draft: LocalDraftNote,
    val remoteNote: NoteRecord
)

enum class DashboardSearchKind {
    NOTEBOOK,
    MEETING,
    ACTIVITY,
    FINANCE,
    DECISION,
    TASK,
    DOCUMENT,
    DESIGN,
    TEMPLATE,
    ADMIN_REPORT,
    ADMIN_WORKSPACE,
    CUSTOM_REGISTER,
    REPORT_DESIGN,
    LIBRARY
}

data class DashboardSearchResult(
    val id: String,
    val title: String,
    val category: String,
    val subtitle: String,
    val kind: DashboardSearchKind,
    val collection: String
)

object DashboardSearchUtils {
    fun buildQueryVariants(rawQuery: String): List<String> {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return emptyList()
        val lower = trimmed.lowercase(java.util.Locale.getDefault())
        val titleCase = trimmed.split(Regex("\\s+")).joinToString(" ") { word ->
            word.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(java.util.Locale.getDefault()) else ch.toString()
            }
        }
        return listOf(trimmed, lower, titleCase).distinct()
    }

    fun sortAndDeduplicate(
        rawQuery: String,
        results: List<DashboardSearchResult>
    ): List<DashboardSearchResult> {
        val qLower = rawQuery.trim().lowercase(java.util.Locale.getDefault())
        return results
            .distinctBy { "${it.collection}:${it.id}" }
            .sortedWith(
                compareBy<DashboardSearchResult>(
                    { item ->
                        val t = item.title.lowercase(java.util.Locale.getDefault())
                        val c = item.category.lowercase(java.util.Locale.getDefault())
                        when {
                            t.startsWith(qLower) -> 0
                            c.startsWith(qLower) -> 1
                            t.contains(qLower) -> 2
                            c.contains(qLower) -> 3
                            else -> 4
                        }
                    },
                    { it.title.lowercase(java.util.Locale.getDefault()) }
                )
            )
    }
}
