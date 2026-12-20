package com.example.data.local

import com.example.data.firestore.RegisterRepository
import com.example.data.model.ActivityRecord
import com.example.data.model.AdminReport
import com.example.data.model.AdminWorkspace
import com.example.data.model.AppLanguage
import com.example.data.model.AppNotification
import com.example.data.model.ArchiveDocument
import com.example.data.model.ArchiveFileType
import com.example.data.model.AuditLogEntry
import com.example.data.model.BackupFormat
import com.example.data.model.BackupRecord
import com.example.data.model.BackupType
import com.example.data.model.BuilderColumnSpec
import com.example.data.model.BuilderFieldType
import com.example.data.model.ColumnTemplate
import com.example.data.model.CustomRegisterSchema
import com.example.data.model.CustomRegisterTemplate
import com.example.data.model.CustomReportDesign
import com.example.data.model.DashboardSearchKind
import com.example.data.model.DashboardSearchResult
import com.example.data.model.DashboardSearchUtils
import com.example.data.model.DecisionItemType
import com.example.data.model.DecisionTask
import com.example.data.model.DocumentVerificationReceipt
import com.example.data.model.DocumentVersionRecord
import com.example.data.model.FinancialTransaction
import com.example.data.model.LibraryBookRecord
import com.example.data.model.LibraryInventoryEngine
import com.example.data.model.MeetingRecord
import com.example.data.model.NoteRecord
import com.example.data.model.NotebookDesignConfig
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationDeduplicator
import com.example.data.model.Phase5Calculations
import com.example.data.model.Phase6VerificationUtils
import com.example.data.model.RecordStatus
import com.example.data.model.ReportCalculations
import com.example.data.model.ReportWorkflowStatus
import com.example.data.model.SharedScope
import com.example.data.model.SystemMaintenanceLog
import com.example.data.model.ThemePreference
import com.example.data.model.TransactionType
import com.example.data.model.UserProfileSettings
import com.example.data.model.UserRole
import com.example.data.model.AiAssistantSession
import com.example.data.model.CertificateApplication
import com.example.data.model.CertificateApplicationStatus
import com.example.data.model.CertificateApproval
import com.example.data.model.CertificateAuditLog
import com.example.data.model.CertificateEligibilityEngine
import com.example.data.model.CertificateLifecycleStatus
import com.example.data.model.CertificateRecord
import com.example.data.model.CertificateTemplate
import com.example.data.model.CertificateVerificationRecord
import com.example.data.model.CertificateVerificationStatus
import com.example.data.model.CertificateVersion
import com.example.data.model.WorkspaceMember
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LocalRepositoryDelegate(
    private val store: LocalAccountWorkspaceStore,
    private val vaultStore: LocalAccountVaultStore? = null
) {
    fun observeProfile(uid: String): Flow<UserProfileSettings?> =
        store.observe(uid).map { it.profile }

    fun observeNotes(uid: String, limit: Long = 50L): Flow<List<NoteRecord>> =
        store.observe(uid).map { b -> b.notes.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeMeetings(uid: String, limit: Long = 40L): Flow<List<MeetingRecord>> =
        store.observe(uid).map { b -> b.meetings.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeActivities(uid: String, limit: Long = 40L): Flow<List<ActivityRecord>> =
        store.observe(uid).map { b -> b.activities.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeTransactions(uid: String, limit: Long = 50L): Flow<List<FinancialTransaction>> =
        store.observe(uid).map { b -> b.transactions.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeDecisions(uid: String, limit: Long = 40L): Flow<List<DecisionTask>> =
        store.observe(uid).map { b -> b.decisions.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeDocuments(uid: String, limit: Long = 50L): Flow<List<ArchiveDocument>> =
        store.observe(uid).map { b -> b.documents.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeMembers(uid: String): Flow<List<WorkspaceMember>> =
        store.observe(uid).map { b -> b.members.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }

    fun observeAuditLogs(uid: String, limit: Long = 40L): Flow<List<AuditLogEntry>> =
        store.observe(uid).map { b -> b.auditLogs.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeNotifications(uid: String, limit: Long = 40L): Flow<List<AppNotification>> =
        store.observe(uid).map { b -> b.notifications.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeNotebookDesigns(uid: String): Flow<List<NotebookDesignConfig>> =
        store.observe(uid).map { b -> b.notebookDesigns.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L } }

    fun observeRegisterTemplates(uid: String): Flow<List<CustomRegisterTemplate>> =
        store.observe(uid).map { b -> b.registerTemplates.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L } }

    fun observeAdminWorkspaces(uid: String): Flow<List<AdminWorkspace>> =
        store.observe(uid).map { b -> b.adminWorkspaces.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L } }

    fun observeColumnTemplates(uid: String): Flow<List<ColumnTemplate>> =
        store.observe(uid).map { b -> b.columnTemplates.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L } }

    fun observeAdminReports(uid: String, limit: Long): Flow<List<AdminReport>> =
        store.observe(uid).map { b -> b.adminReports.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeCustomRegisters(uid: String, limit: Long): Flow<List<CustomRegisterSchema>> =
        store.observe(uid).map { b -> b.customRegisters.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeReportDesigns(uid: String, limit: Long): Flow<List<CustomReportDesign>> =
        store.observe(uid).map { b -> b.reportDesigns.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeBackupRecords(uid: String, limit: Long): Flow<List<BackupRecord>> =
        store.observe(uid).map { b -> b.backupRecords.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeSystemLogs(uid: String, limit: Long): Flow<List<SystemMaintenanceLog>> =
        store.observe(uid).map { b -> b.systemLogs.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeLibraryBooks(uid: String, limit: Long = 100L): Flow<List<LibraryBookRecord>> =
        store.observe(uid).map { b -> b.libraryBooks.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeAiAssistantSessions(uid: String, limit: Long = 30L): Flow<List<AiAssistantSession>> =
        store.observe(uid).map { b -> b.aiAssistantSessions.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeCertificateTemplates(uid: String, limit: Long = 50L): Flow<List<CertificateTemplate>> =
        store.observe(uid).map { b -> b.certificateTemplates.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeCertificateApplications(uid: String, limit: Long = 60L): Flow<List<CertificateApplication>> =
        store.observe(uid).map { b -> b.certificateApplications.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeCertificateApprovals(uid: String, limit: Long = 100L): Flow<List<CertificateApproval>> =
        store.observe(uid).map { b -> b.certificateApprovals.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeCertificates(uid: String, limit: Long = 60L): Flow<List<CertificateRecord>> =
        store.observe(uid).map { b -> b.certificates.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeCertificateVersions(uid: String, limit: Long = 60L): Flow<List<CertificateVersion>> =
        store.observe(uid).map { b -> b.certificateVersions.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    fun observeCertificateAuditLogs(uid: String, limit: Long = 60L): Flow<List<CertificateAuditLog>> =
        store.observe(uid).map { b -> b.certificateAuditLogs.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.take(limit.toInt().coerceAtLeast(10)) }

    suspend fun ensureUserProfile(uid: String, fallbackName: String, fallbackEmail: String, fallbackPhone: String): Result<Unit> {
        val vaultAcc = vaultStore?.findByUid(uid)
        val now = store.nowTs()
        store.mutate(uid) { bundle ->
            val existing = bundle.profile
            if (existing != null) {
                if (vaultAcc != null && existing.phoneHash != vaultAcc.phoneHash) {
                    bundle.copy(
                        profile = existing.copy(
                            phoneMasked = vaultAcc.phoneMasked,
                            phoneHash = vaultAcc.phoneHash,
                            phoneVerified = true,
                            authProviders = (existing.authProviders + "phone_password").distinct(),
                            updatedAt = now
                        )
                    )
                } else {
                    bundle
                }
            } else {
                val createdProfile = UserProfileSettings(
                    id = uid,
                    userId = uid,
                    displayName = vaultAcc?.displayName?.takeIf { it.isNotBlank() }
                        ?: fallbackName.ifBlank { "Administrator" },
                    email = fallbackEmail,
                    role = vaultAcc?.role ?: UserRole.ADMIN.name,
                    workspaceName = vaultAcc?.workspaceName?.takeIf { it.isNotBlank() } ?: "Central Register",
                    language = AppLanguage.BENGALI.code,
                    themeMode = ThemePreference.LIGHT.name,
                    phoneMasked = vaultAcc?.phoneMasked ?: fallbackPhone,
                    phoneHash = vaultAcc?.phoneHash.orEmpty(),
                    phoneVerified = vaultAcc != null,
                    authProviders = listOf("phone_password"),
                    createdAt = now,
                    updatedAt = now
                )
                val initLog = AuditLogEntry(
                    id = store.newId("aud"),
                    userId = uid,
                    action = "INITIALIZE",
                    module = "AUTH",
                    targetRef = vaultAcc?.phoneMasked ?: uid,
                    summary = "Initialized workspace via Mobile + Password (${vaultAcc?.phoneMasked ?: uid})",
                    createdAt = now
                )
                val welcomeNotif = AppNotification(
                    id = store.newId("ntf"),
                    userId = uid,
                    title = "Welcome to E-Register",
                    body = "Mobile + Password account workspace is ready.",
                    category = NotificationCategory.SECURITY.name,
                    createdAt = now,
                    updatedAt = now
                )
                bundle.copy(
                    profile = createdProfile,
                    auditLogs = listOf(initLog) + bundle.auditLogs,
                    notifications = listOf(welcomeNotif) + bundle.notifications
                )
            }
        }
        return Result.success(Unit)
    }

    fun updateProfileSettings(
        uid: String,
        displayName: String,
        workspaceName: String,
        workspaceLabel: String,
        role: UserRole,
        language: AppLanguage,
        themeMode: ThemePreference,
        openingBalancePaisa: Long,
        mfaEnabled: Boolean,
        notifyTasks: Boolean,
        notifyDeadlines: Boolean,
        notifyBackup: Boolean,
        notifySync: Boolean,
        notifyDocs: Boolean,
        notifyWorkflow: Boolean,
        retentionDays: Long,
        sessionTimeoutMinutes: Long,
        notifyMaintenance: Boolean,
        autoBackupEnabled: Boolean,
        autoReportReminderEnabled: Boolean,
        storageSoftLimitMb: Long,
        notifyCertificates: Boolean = true
    ): Result<Unit> {
        require(displayName.trim().isNotEmpty()) { "Display name is required" }
        require(workspaceName.trim().isNotEmpty()) { "Workspace name is required" }
        val now = store.nowTs()
        store.mutate(uid) { bundle ->
            val current = bundle.profile ?: UserProfileSettings(id = uid, userId = uid, createdAt = now)
            val updated = current.copy(
                displayName = displayName.trim().take(80),
                workspaceName = workspaceName.trim().take(100),
                workspaceLabel = workspaceLabel.trim().ifBlank { "Primary Workspace" }.take(80),
                role = role.name,
                language = language.code,
                themeMode = themeMode.name,
                openingBalancePaisa = openingBalancePaisa.coerceAtLeast(0L),
                mfaEnabled = mfaEnabled,
                notifyTasks = notifyTasks,
                notifyDeadlines = notifyDeadlines,
                notifyBackup = notifyBackup,
                notifySync = notifySync,
                notifyDocs = notifyDocs,
                notifyWorkflow = notifyWorkflow,
                notifyMaintenance = notifyMaintenance,
                notifyCertificates = notifyCertificates,
                autoBackupEnabled = autoBackupEnabled,
                autoReportReminderEnabled = autoReportReminderEnabled,
                storageSoftLimitMb = storageSoftLimitMb.coerceIn(50L, 1024L),
                retentionDays = retentionDays.coerceIn(30L, 3650L),
                sessionTimeoutMinutes = sessionTimeoutMinutes.coerceIn(5L, 1440L),
                updatedAt = now
            )
            val log = AuditLogEntry(
                id = store.newId("aud"),
                userId = uid,
                action = if (current.role != role.name) "ROLE_CHANGE" else "UPDATE",
                module = "SETTINGS",
                targetRef = uid,
                summary = "Updated workspace settings (role=${role.name}, lang=${language.code})",
                previousVersionRef = current.role,
                newVersionRef = role.name,
                createdAt = now
            )
            bundle.copy(profile = updated, auditLogs = listOf(log) + bundle.auditLogs)
        }
        return Result.success(Unit)
    }

    fun saveNote(uid: String, note: NoteRecord): Result<String> {
        require(note.title.trim().isNotEmpty()) { "Note title cannot be empty" }
        val id = note.id.ifBlank { store.newId("note") }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val created = b.notes.firstOrNull { it.id == id }?.createdAt ?: now
            val saved = note.copy(id = id, userId = uid, createdAt = created, updatedAt = now)
            val log = AuditLogEntry(id = store.newId("aud"), userId = uid, action = if (note.id.isBlank()) "CREATE" else "UPDATE", module = "NOTEBOOK", targetRef = id, summary = "${if (note.id.isBlank()) "Created" else "Updated"} note: ${note.title.take(80)}", createdAt = now)
            b.copy(notes = listOf(saved) + b.notes.filterNot { it.id == id }, auditLogs = listOf(log) + b.auditLogs)
        }
        return Result.success(id)
    }

    fun saveMeeting(uid: String, meeting: MeetingRecord): Result<String> {
        require(meeting.title.trim().isNotEmpty()) { "Meeting title is required" }
        require(meeting.refNumber.trim().isNotEmpty()) { "Reference number is required" }
        require(meeting.meetingDate.trim().isNotEmpty()) { "Meeting date is required" }
        val id = meeting.id.ifBlank { store.newId("mtg") }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val created = b.meetings.firstOrNull { it.id == id }?.createdAt ?: now
            val saved = meeting.copy(id = id, userId = uid, createdAt = created, updatedAt = now)
            val log = AuditLogEntry(id = store.newId("aud"), userId = uid, action = if (meeting.id.isBlank()) "CREATE" else "UPDATE", module = "MEETING", targetRef = meeting.refNumber, summary = "${if (meeting.id.isBlank()) "Recorded" else "Updated"} meeting: ${meeting.title.take(80)}", createdAt = now)
            b.copy(meetings = listOf(saved) + b.meetings.filterNot { it.id == id }, auditLogs = listOf(log) + b.auditLogs)
        }
        return Result.success(id)
    }

    fun saveActivity(uid: String, activity: ActivityRecord): Result<String> {
        require(activity.title.trim().isNotEmpty()) { "Activity title is required" }
        require(activity.activityDate.trim().isNotEmpty()) { "Activity date is required" }
        val id = activity.id.ifBlank { store.newId("act") }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val created = b.activities.firstOrNull { it.id == id }?.createdAt ?: now
            val saved = activity.copy(id = id, userId = uid, createdAt = created, updatedAt = now)
            val log = AuditLogEntry(id = store.newId("aud"), userId = uid, action = if (activity.id.isBlank()) "CREATE" else "UPDATE", module = "ACTIVITY", targetRef = id, summary = "${if (activity.id.isBlank()) "Created" else "Updated"} activity: ${activity.title.take(80)}", createdAt = now)
            b.copy(activities = listOf(saved) + b.activities.filterNot { it.id == id }, auditLogs = listOf(log) + b.auditLogs)
        }
        return Result.success(id)
    }

    fun addTransaction(uid: String, tx: FinancialTransaction): Result<String> {
        require(tx.reference.trim().isNotEmpty()) { "Transaction reference is required" }
        require(tx.amountPaisa > 0L) { "Amount must be greater than zero" }
        require(tx.txDate.trim().isNotEmpty()) { "Transaction date is required" }
        val id = store.newId("tx")
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val saved = tx.copy(id = id, userId = uid, createdAt = now, updatedAt = now)
            val log = AuditLogEntry(id = store.newId("aud"), userId = uid, action = "CREATE", module = "FINANCE", targetRef = tx.reference, summary = "Recorded ${tx.txType} BDT ${tx.amountPaisa / 100.0} (${tx.category})", createdAt = now)
            b.copy(transactions = listOf(saved) + b.transactions, auditLogs = listOf(log) + b.auditLogs)
        }
        return Result.success(id)
    }

    fun updateTransactionAudited(uid: String, txId: String, newDescription: String, correctionNote: String, currentRevisionCount: Long): Result<Unit> {
        require(txId.isNotBlank()) { "Transaction ID is required" }
        require(correctionNote.trim().isNotEmpty()) { "Correction reason is required for audit trail" }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val updatedList = b.transactions.map { t ->
                if (t.id == txId) t.copy(description = newDescription.take(1000), correctionNote = correctionNote.trim().take(500), revisionCount = t.revisionCount + 1L, updatedAt = now)
                else t
            }
            val nextRev = (updatedList.firstOrNull { it.id == txId }?.revisionCount ?: (currentRevisionCount + 1L))
            val log = AuditLogEntry(id = store.newId("aud"), userId = uid, action = "CORRECTION", module = "FINANCE", targetRef = txId, summary = "Atomic financial correction: ${correctionNote.take(120)}", previousVersionRef = "$txId@rev_${(nextRev - 1L).coerceAtLeast(0L)}", newVersionRef = "$txId@rev_$nextRev", createdAt = now)
            b.copy(transactions = updatedList, auditLogs = listOf(log) + b.auditLogs)
        }
        return Result.success(Unit)
    }

    fun saveDecision(uid: String, decision: DecisionTask): Result<String> {
        require(decision.title.trim().isNotEmpty()) { "Title is required" }
        require(decision.refNumber.trim().isNotEmpty()) { "Reference number is required" }
        val id = decision.id.ifBlank { store.newId("dec") }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val created = b.decisions.firstOrNull { it.id == id }?.createdAt ?: now
            val saved = decision.copy(id = id, userId = uid, createdAt = created, updatedAt = now)
            val log = AuditLogEntry(id = store.newId("aud"), userId = uid, action = if (decision.id.isBlank()) "CREATE" else "UPDATE", module = "DECISION", targetRef = decision.refNumber, summary = "Saved ${decision.itemType}: ${decision.title.take(80)}", createdAt = now)
            b.copy(decisions = listOf(saved) + b.decisions.filterNot { it.id == id }, auditLogs = listOf(log) + b.auditLogs)
        }
        return Result.success(id)
    }

    fun saveDocument(uid: String, doc: ArchiveDocument, revisionNote: String): Result<String> {
        require(doc.title.trim().isNotEmpty()) { "Document title is required" }
        require(doc.refNumber.trim().isNotEmpty()) { "Document reference is required" }
        require(doc.fileSizeBytes <= 26_214_400L) { "File exceeds 25 MB limit" }
        val id = doc.id.ifBlank { store.newId("doc") }
        val now = store.nowTs()
        val nowTime = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val noteClean = revisionNote.trim()
        store.mutate(uid) { b ->
            val existing = b.documents.firstOrNull { it.id == id }
            if (existing != null && Phase6VerificationUtils.isCorrectionReasonRequired(existing)) {
                require(noteClean.isNotEmpty()) { "Correction reason is required when modifying an approved or financial document." }
            }
            val financialCat = existing?.isFinancialLocked == true || doc.isFinancialLocked ||
                doc.category.contains("Financial", ignoreCase = true) || doc.category.contains("আর্থিক")
            val stamped = if (existing == null) {
                val snap = Phase6VerificationUtils.buildVersionSnapshot(doc.copy(id = id, versionNumber = 1L), noteClean.ifBlank { "Initial upload v1" })
                doc.copy(id = id, userId = uid, versionNumber = 1L, isFinancialLocked = financialCat, documentVersions = listOf(snap.toFirestoreMap()), revisionHistory = (doc.revisionHistory + "$nowTime • Uploaded v1 (${doc.fileType})").takeLast(50), createdAt = now, updatedAt = now)
            } else {
                val nextVer = (existing.versionNumber + 1L).coerceAtMost(1000L)
                val updatedDoc = doc.copy(id = id, userId = uid, versionNumber = nextVer, previousVersionRef = "$id@v${existing.versionNumber}", isFinancialLocked = financialCat)
                val snap = Phase6VerificationUtils.buildVersionSnapshot(updatedDoc, noteClean.ifBlank { "Metadata update v$nextVer" })
                updatedDoc.copy(documentVersions = (existing.documentVersions + snap.toFirestoreMap()).takeLast(25), revisionHistory = (existing.revisionHistory + "$nowTime • v$nextVer: ${noteClean.ifBlank { "Updated" }}").takeLast(50), createdAt = existing.createdAt ?: now, updatedAt = now)
            }
            val log = AuditLogEntry(id = store.newId("aud"), userId = uid, action = if (existing == null) "UPLOAD" else "UPDATE", module = "DOCUMENT_CENTER", targetRef = stamped.refNumber, summary = noteClean.ifBlank { "${stamped.fileType}: ${stamped.title.take(70)}" }, newVersionRef = "$id@v${stamped.versionNumber}", createdAt = now)
            b.copy(documents = listOf(stamped) + b.documents.filterNot { it.id == id }, auditLogs = listOf(log) + b.auditLogs)
        }
        return Result.success(id)
    }

    fun approveAndVerifyDocument(uid: String, doc: ArchiveDocument, approverLabel: String): Result<DocumentVerificationReceipt> {
        require(doc.id.isNotBlank()) { "Save document before approving" }
        val code = doc.verificationCode.trim().takeIf { it.length >= 8 } ?: Phase6VerificationUtils.generateVerificationCode()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val nowTime = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val now = store.nowTs()
        val cleanApprover = approverLabel.trim().ifBlank { "Administrator" }.take(120)
        val nextVer = (doc.versionNumber.coerceAtLeast(1L) + 1L).coerceAtMost(1000L)
        val receipt = DocumentVerificationReceipt(
            id = code, verificationCode = code, documentId = doc.id, ownerUid = uid,
            publicTitle = doc.title.trim().take(160), docVersion = "v$nextVer",
            approvalStatus = "APPROVED", issueDateLabel = today,
            sha256Hash = doc.contentHash, approvingAccountLabel = cleanApprover,
            createdAt = now, updatedAt = now
        )
        store.mutate(uid) { b ->
            val updatedDoc = doc.copy(
                approvalStatus = "APPROVED", verificationCode = code, approvedByLabel = cleanApprover,
                approvedAtLabel = today, versionNumber = nextVer, previousVersionRef = "${doc.id}@v${doc.versionNumber}",
                archived = false, updatedAt = now,
                revisionHistory = (doc.revisionHistory + "$nowTime • Approved v$nextVer [$code]").takeLast(50)
            )
            val log = AuditLogEntry(id = store.newId("aud"), userId = uid, action = "APPROVE_VERIFY", module = "DOCUMENT_VERIFICATION", targetRef = code, summary = "Approved ${doc.refNumber} [$code]", createdAt = now)
            b.copy(
                documents = listOf(updatedDoc) + b.documents.filterNot { it.id == doc.id },
                verifications = b.verifications + (code to receipt),
                auditLogs = listOf(log) + b.auditLogs
            )
        }
        return Result.success(receipt)
    }

    fun revokeDocumentVerification(uid: String, doc: ArchiveDocument, reason: String): Result<Unit> {
        val clean = reason.trim()
        require(clean.isNotEmpty()) { "Revocation reason is required" }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val updatedDoc = doc.copy(approvalStatus = "DRAFT", updatedAt = now, revisionHistory = (doc.revisionHistory + "Revoked: $clean").takeLast(50))
            val nextVerMap = if (doc.verificationCode.isNotBlank() && b.verifications.containsKey(doc.verificationCode)) {
                val cur = b.verifications.getValue(doc.verificationCode)
                b.verifications + (doc.verificationCode to cur.copy(approvalStatus = "REVOKED", updatedAt = now))
            } else b.verifications
            b.copy(documents = listOf(updatedDoc) + b.documents.filterNot { it.id == doc.id }, verifications = nextVerMap)
        }
        return Result.success(Unit)
    }

    fun lookupPublicVerification(uid: String, code: String): Result<DocumentVerificationReceipt?> {
        val clean = code.trim()
        if (clean.length < 8) return Result.success(null)
        return Result.success(store.snapshot(uid).verifications[clean])
    }

    fun saveWorkspaceMember(uid: String, member: WorkspaceMember): Result<Unit> {
        require(member.memberName.trim().isNotEmpty()) { "Member name required" }
        val id = member.id.ifBlank { store.newId("mem") }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val saved = member.copy(id = id, userId = uid, createdAt = now, updatedAt = now)
            b.copy(members = listOf(saved) + b.members.filterNot { it.id == id })
        }
        return Result.success(Unit)
    }

    fun saveNotebookDesign(uid: String, design: NotebookDesignConfig): Result<String> {
        require(design.coverTitle.trim().isNotEmpty()) { "Cover title is required" }
        val id = design.id.ifBlank { store.newId("nbd") }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val saved = design.copy(id = id, userId = uid, createdAt = now, updatedAt = now)
            b.copy(notebookDesigns = listOf(saved) + b.notebookDesigns.filterNot { it.id == id })
        }
        return Result.success(id)
    }

    fun saveRegisterTemplate(uid: String, template: CustomRegisterTemplate): Result<String> {
        require(template.name.trim().isNotEmpty()) { "Template name is required" }
        val id = template.id.ifBlank { store.newId("rtpl") }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val saved = template.copy(id = id, userId = uid, createdAt = now, updatedAt = now)
            b.copy(registerTemplates = listOf(saved) + b.registerTemplates.filterNot { it.id == id })
        }
        return Result.success(id)
    }

    fun saveAdminWorkspace(uid: String, workspace: AdminWorkspace): Result<String> {
        require(workspace.name.trim().isNotEmpty()) { "Workspace name is required" }
        val id = workspace.id.ifBlank { store.newId("ws") }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val saved = workspace.copy(id = id, userId = uid, createdAt = now, updatedAt = now)
            b.copy(adminWorkspaces = listOf(saved) + b.adminWorkspaces.filterNot { it.id == id })
        }
        return Result.success(id)
    }

    fun saveColumnTemplate(uid: String, template: ColumnTemplate): Result<String> {
        require(template.name.trim().isNotEmpty()) { "Column template name is required" }
        val id = template.id.ifBlank { store.newId("col") }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val saved = template.copy(id = id, userId = uid, createdAt = now, updatedAt = now)
            b.copy(columnTemplates = listOf(saved) + b.columnTemplates.filterNot { it.id == id })
        }
        return Result.success(id)
    }

    fun saveAdminReport(uid: String, report: AdminReport): Result<String> {
        require(report.title.trim().isNotEmpty()) { "Report title is required" }
        require(report.refNumber.trim().isNotEmpty()) { "Report reference is required" }
        val id = report.id.ifBlank { store.newId("rpt") }
        val now = store.nowTs()
        val today = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        store.mutate(uid) { b ->
            val stamped = report.copy(
                id = id, userId = uid,
                revisionHistory = if (report.id.isBlank() && report.revisionHistory.isEmpty()) listOf("$today • Created (${report.statusEnum().labelEn})") else (report.revisionHistory + "$today • Draft/Record saved").takeLast(50),
                createdAt = b.adminReports.firstOrNull { it.id == id }?.createdAt ?: now, updatedAt = now
            )
            b.copy(adminReports = listOf(stamped) + b.adminReports.filterNot { it.id == id })
        }
        return Result.success(id)
    }

    fun transitionAdminReportStatus(uid: String, report: AdminReport, targetStatus: ReportWorkflowStatus, reviewerComments: String, actorRole: UserRole): Result<String> {
        val fromStatus = report.statusEnum()
        if (!Phase5Calculations.isValidWorkflowTransition(fromStatus, targetStatus, actorRole)) {
            return Result.failure(IllegalStateException("Workflow transition ${fromStatus.name} -> ${targetStatus.name} is not permitted for role ${actorRole.name}"))
        }
        val commentNote = reviewerComments.trim()
        if (targetStatus == ReportWorkflowStatus.RETURNED_FOR_CORRECTION && commentNote.isEmpty()) {
            return Result.failure(IllegalArgumentException("Correction reason/comment is required when returning a report for correction."))
        }
        val id = report.id.ifBlank { store.newId("rpt") }
        val now = store.nowTs()
        val nowDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val nowTime = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        if (targetStatus == ReportWorkflowStatus.SUBMITTED && !report.isRevision && report.periodLabel.isNotBlank()) {
            val same = store.snapshot(uid).adminReports.filter { it.periodLabel == report.periodLabel.trim() }
            val conflict = ReportCalculations.hasDuplicatePeriodSubmission(same, report)
            if (conflict != null) {
                return Result.failure(IllegalStateException("Duplicate submission blocked for period ${report.periodLabel} (${conflict.refNumber})."))
            }
        }
        store.mutate(uid) { b ->
            val updated = report.copy(
                id = id, userId = uid, status = targetStatus.name,
                reviewerComments = if (commentNote.isNotEmpty()) commentNote else report.reviewerComments,
                submittedDateLabel = if (targetStatus == ReportWorkflowStatus.SUBMITTED) nowDate else report.submittedDateLabel,
                reviewedDateLabel = if (targetStatus in setOf(ReportWorkflowStatus.UNDER_REVIEW, ReportWorkflowStatus.APPROVED, ReportWorkflowStatus.RETURNED_FOR_CORRECTION)) nowDate else report.reviewedDateLabel,
                revisionHistory = (report.revisionHistory + "$nowTime • ${fromStatus.name} -> ${targetStatus.name}").takeLast(50),
                createdAt = b.adminReports.firstOrNull { it.id == id }?.createdAt ?: now, updatedAt = now
            )
            b.copy(adminReports = listOf(updated) + b.adminReports.filterNot { it.id == id })
        }
        addNotification(
            uid = uid,
            title = "Report ${targetStatus.labelEn}: ${report.refNumber}",
            body = if (commentNote.isNotEmpty()) commentNote else "${report.title} (${report.periodLabel})",
            category = NotificationCategory.WORKFLOW,
            dedupKey = "rpt_${id}_${targetStatus.name}"
        )
        return Result.success(id)
    }

    fun addAdminReportReviewComment(uid: String, report: AdminReport, comment: String, actorRole: UserRole): Result<Unit> {
        require(actorRole.canEdit()) { "Viewers cannot add workflow comments" }
        val clean = comment.trim()
        require(clean.isNotEmpty()) { "Comment cannot be empty" }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val updated = report.copy(reviewerComments = clean, revisionHistory = (report.revisionHistory + "Comment: $clean").takeLast(50), updatedAt = now)
            b.copy(adminReports = listOf(updated) + b.adminReports.filterNot { it.id == report.id })
        }
        return Result.success(Unit)
    }

    fun saveCustomRegister(uid: String, schema: CustomRegisterSchema): Result<String> {
        require(schema.name.trim().isNotEmpty()) { "Register name is required" }
        val id = schema.id.ifBlank { store.newId("creg") }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val saved = schema.copy(id = id, userId = uid, createdAt = now, updatedAt = now)
            b.copy(customRegisters = listOf(saved) + b.customRegisters.filterNot { it.id == id })
        }
        return Result.success(id)
    }

    fun saveReportDesign(uid: String, design: CustomReportDesign): Result<String> {
        require(design.title.trim().isNotEmpty()) { "Report design title is required" }
        val id = design.id.ifBlank { store.newId("rdes") }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val saved = design.copy(id = id, userId = uid, createdAt = now, updatedAt = now)
            b.copy(reportDesigns = listOf(saved) + b.reportDesigns.filterNot { it.id == id })
        }
        return Result.success(id)
    }

    fun saveLibraryBook(uid: String, book: LibraryBookRecord): Result<String> {
        val (valid, errMsg) = LibraryInventoryEngine.validateBookCounts(book)
        require(valid) { errMsg }
        val id = book.id.ifBlank { store.newId("lib") }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val created = b.libraryBooks.firstOrNull { it.id == id }?.createdAt ?: now
            val saved = book.copy(id = id, userId = uid, createdAt = created, updatedAt = now)
            val log = AuditLogEntry(id = store.newId("aud"), userId = uid, action = if (book.id.isBlank()) "CREATE" else "UPDATE", module = "LIBRARY", targetRef = book.refCode, summary = "${if (book.id.isBlank()) "Added" else "Updated"} book: ${book.title.take(70)}", createdAt = now)
            b.copy(libraryBooks = listOf(saved) + b.libraryBooks.filterNot { it.id == id }, auditLogs = listOf(log) + b.auditLogs)
        }
        return Result.success(id)
    }

    fun deleteDoc(uid: String, collection: String, id: String): Result<Unit> {
        store.mutate(uid) { b ->
            when (collection) {
                "notes" -> b.copy(notes = b.notes.filterNot { it.id == id })
                "meetings" -> b.copy(meetings = b.meetings.filterNot { it.id == id })
                "activities" -> b.copy(activities = b.activities.filterNot { it.id == id })
                "decisions" -> b.copy(decisions = b.decisions.filterNot { it.id == id })
                "documents" -> b.copy(documents = b.documents.filterNot { it.id == id })
                "workspace_members" -> b.copy(members = b.members.filterNot { it.id == id })
                "notebook_designs" -> b.copy(notebookDesigns = b.notebookDesigns.filterNot { it.id == id })
                "register_templates" -> b.copy(registerTemplates = b.registerTemplates.filterNot { it.id == id })
                "admin_workspaces" -> b.copy(adminWorkspaces = b.adminWorkspaces.filterNot { it.id == id })
                "column_templates" -> b.copy(columnTemplates = b.columnTemplates.filterNot { it.id == id })
                "admin_reports" -> b.copy(adminReports = b.adminReports.filterNot { it.id == id })
                "custom_registers" -> b.copy(customRegisters = b.customRegisters.filterNot { it.id == id })
                "report_designs" -> b.copy(reportDesigns = b.reportDesigns.filterNot { it.id == id })
                "library_books" -> b.copy(libraryBooks = b.libraryBooks.filterNot { it.id == id })
                "ai_assistant_sessions" -> b.copy(aiAssistantSessions = b.aiAssistantSessions.filterNot { it.id == id })
                "certificate_templates" -> b.copy(certificateTemplates = b.certificateTemplates.filterNot { it.id == id })
                "certificate_applications" -> b.copy(certificateApplications = b.certificateApplications.filterNot { it.id == id })
                "certificate_versions" -> b.copy(certificateVersions = b.certificateVersions.filterNot { it.id == id })
                else -> b
            }
        }
        return Result.success(Unit)
    }

    fun saveAiAssistantSession(uid: String, session: AiAssistantSession): Result<String> {
        require(session.privacyConsentAccepted) { "Explicit privacy consent is required before saving or using AI Assistant." }
        val id = session.id.ifBlank { store.newId("ais") }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val created = b.aiAssistantSessions.firstOrNull { it.id == id }?.createdAt ?: now
            val saved = session.copy(id = id, userId = uid, createdAt = created, updatedAt = now)
            b.copy(aiAssistantSessions = listOf(saved) + b.aiAssistantSessions.filterNot { it.id == id })
        }
        return Result.success(id)
    }

    fun saveCertificateTemplate(uid: String, template: CertificateTemplate, actorLabel: String): Result<String> {
        require(template.name.trim().isNotEmpty()) { "Template name is required" }
        val id = template.id.ifBlank { store.newId("ctpl") }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val created = b.certificateTemplates.firstOrNull { it.id == id }?.createdAt ?: now
            val saved = template.copy(id = id, userId = uid, createdAt = created, updatedAt = now)
            val cLog = CertificateAuditLog(
                id = store.newId("cal"), userId = uid,
                action = if (template.id.isBlank()) "TEMPLATE_CREATED" else "TEMPLATE_UPDATED",
                targetType = "TEMPLATE", targetId = id,
                summary = "Saved certificate template: ${saved.name}", actorLabel = actorLabel, createdAt = now
            )
            b.copy(
                certificateTemplates = listOf(saved) + b.certificateTemplates.filterNot { it.id == id },
                certificateAuditLogs = listOf(cLog) + b.certificateAuditLogs
            )
        }
        return Result.success(id)
    }

    fun submitCertificateApplication(uid: String, application: CertificateApplication, actorLabel: String): Result<String> {
        require(application.recipientDisplayName.trim().isNotEmpty()) { "Recipient display name is required" }
        require(application.title.trim().isNotEmpty()) { "Certificate title is required" }
        val id = application.id.ifBlank { store.newId("capp") }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val created = b.certificateApplications.firstOrNull { it.id == id }?.createdAt ?: now
            val forcedPending = application.copy(
                id = id, userId = uid,
                status = CertificateApplicationStatus.PENDING.name,
                approvalsCompletedCount = 0L,
                issuedCertificateId = "",
                createdAt = created, updatedAt = now
            )
            val cLog = CertificateAuditLog(
                id = store.newId("cal"), userId = uid, action = "APPLICATION_SUBMITTED",
                targetType = "APPLICATION", targetId = id,
                summary = "Certificate application submitted for ${forcedPending.recipientDisplayName} (${forcedPending.category}) — pending approval",
                actorLabel = actorLabel, createdAt = now
            )
            b.copy(
                certificateApplications = listOf(forcedPending) + b.certificateApplications.filterNot { it.id == id },
                certificateAuditLogs = listOf(cLog) + b.certificateAuditLogs
            )
        }
        addNotification(
            uid = uid,
            title = "Certificate Pending Approval",
            body = "${application.recipientDisplayName} — ${application.title}",
            category = NotificationCategory.CERTIFICATE,
            dedupKey = "cert_submit_$id"
        )
        return Result.success(id)
    }

    fun recordCertificateApprovalDecision(
        uid: String,
        application: CertificateApplication,
        approverName: String,
        approverDesignation: String,
        decision: String,
        decisionNote: String,
        signatureImageData: String
    ): Result<CertificateApplication> {
        require(application.id.isNotBlank()) { "Application ID is required" }
        require(approverName.trim().isNotEmpty()) { "Approver name is required" }
        require(approverDesignation.trim().isNotEmpty()) { "Approver designation is required" }
        val cleanDecision = if (decision.equals("REJECTED", ignoreCase = true)) "REJECTED" else "APPROVED"
        if (cleanDecision == "REJECTED") {
            require(decisionNote.trim().isNotEmpty()) { "Rejection reason is required" }
        }
        val now = store.nowTs()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        lateinit var updatedApp: CertificateApplication
        store.mutate(uid) { b ->
            val existingApprovals = b.certificateApprovals.filter { it.applicationId == application.id }
            val nextLevel = (existingApprovals.size + 1).toLong().coerceIn(1L, 4L)
            val approval = CertificateApproval(
                id = store.newId("capr"),
                userId = uid,
                applicationId = application.id,
                levelIndex = nextLevel,
                approverName = approverName.trim(),
                approverDesignation = approverDesignation.trim(),
                decision = cleanDecision,
                decisionNote = decisionNote.trim(),
                signedDate = today,
                signatureImageData = signatureImageData.trim().take(15_500),
                createdAt = now,
                updatedAt = now
            )
            val allForApp = listOf(approval) + existingApprovals
            val approvedCount = allForApp.count { it.decision == "APPROVED" }.toLong()
            val newStatus = when {
                cleanDecision == "REJECTED" -> CertificateApplicationStatus.REJECTED.name
                approvedCount >= application.requiredApprovalsCount -> CertificateApplicationStatus.APPROVED.name
                else -> CertificateApplicationStatus.PENDING.name
            }
            updatedApp = application.copy(
                approvalsCompletedCount = approvedCount,
                status = newStatus,
                rejectionReason = if (cleanDecision == "REJECTED") decisionNote.trim() else application.rejectionReason,
                updatedAt = now
            )
            val cLog = CertificateAuditLog(
                id = store.newId("cal"), userId = uid,
                action = if (cleanDecision == "REJECTED") "APPLICATION_REJECTED" else "APPLICATION_APPROVED_STEP",
                targetType = "APPROVAL", targetId = application.id,
                summary = "$cleanDecision at level $nextLevel by $approverName ($approverDesignation). Status=$newStatus",
                actorLabel = approverName, createdAt = now
            )
            b.copy(
                certificateApprovals = listOf(approval) + b.certificateApprovals,
                certificateApplications = listOf(updatedApp) + b.certificateApplications.filterNot { it.id == application.id },
                certificateAuditLogs = listOf(cLog) + b.certificateAuditLogs
            )
        }
        addNotification(
            uid = uid,
            title = if (cleanDecision == "REJECTED") "Certificate Rejected" else "Certificate Approval Recorded",
            body = "${application.recipientDisplayName} • Status: ${updatedApp.status} (${updatedApp.approvalsCompletedCount}/${application.requiredApprovalsCount})",
            category = NotificationCategory.CERTIFICATE,
            dedupKey = "cert_review_${application.id}_${updatedApp.status}_${updatedApp.approvalsCompletedCount}"
        )
        return Result.success(updatedApp)
    }

    fun issueApprovedCertificate(
        uid: String,
        application: CertificateApplication,
        template: CertificateTemplate,
        approvalsForApp: List<CertificateApproval>,
        language: String,
        actorLabel: String
    ): Result<CertificateRecord> {
        require(application.statusEnum() == CertificateApplicationStatus.APPROVED) {
            "Certificate cannot be issued until required approvals are completed."
        }
        val approvedSignatures = approvalsForApp.filter { it.applicationId == application.id && it.decision == "APPROVED" }
        require(approvedSignatures.size >= application.requiredApprovalsCount.toInt().coerceAtLeast(1)) {
            "Insufficient verified approvals (${approvedSignatures.size}/${application.requiredApprovalsCount})."
        }
        val now = store.nowTs()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val existingCerts = store.snapshot(uid).certificates
        val certId = store.newId("cert")
        val certNum = CertificateEligibilityEngine.generateCertificateNumber(existingCerts.size, today.take(4))
        val certCode = CertificateEligibilityEngine.generateCertCode()
        val digest = CertificateEligibilityEngine.computeCertificateDigest(
            certificateNumber = certNum,
            verificationCode = certCode,
            recipientDisplayName = application.recipientDisplayName,
            category = application.category,
            title = application.title,
            issuingDate = today,
            approverCount = approvedSignatures.size.toLong()
        )
        val certRecord = CertificateRecord(
            id = certId,
            userId = uid,
            workspaceId = application.workspaceId,
            applicationId = application.id,
            templateId = template.id,
            certificateNumber = certNum,
            verificationCode = certCode,
            category = application.category,
            recipientDisplayName = application.recipientDisplayName,
            recipientOrgUnit = application.recipientOrgUnit,
            title = application.title,
            description = application.achievementSummary.ifBlank { template.bodyTemplateEn },
            periodLabel = application.periodLabel,
            issuingDate = today,
            language = language,
            issuedFromApprovalCount = approvedSignatures.size.toLong(),
            approverSignatures = approvedSignatures.map { it.toSnapshotMap() },
            sha256Digest = digest,
            status = CertificateLifecycleStatus.ISSUED.name,
            createdAt = now,
            updatedAt = now
        )
        val initialVersion = CertificateVersion(
            id = store.newId("cver"),
            userId = uid,
            certificateId = certId,
            versionNumber = 1L,
            style = template.style,
            language = language,
            paperSize = template.defaultPaperSize,
            orientation = template.defaultOrientation,
            primaryColorHex = template.primaryColorHex,
            accentColorHex = template.accentColorHex,
            createdAt = now,
            updatedAt = now
        )
        val verification = CertificateVerificationRecord(
            id = certCode,
            certCode = certCode,
            certificateNumber = certNum,
            certificateId = certId,
            ownerUid = uid,
            recipientLabel = application.recipientDisplayName,
            category = application.category,
            title = application.title,
            issuingDate = today,
            status = CertificateVerificationStatus.VALID.name,
            sha256Digest = digest,
            createdAt = now,
            updatedAt = now
        )
        store.mutate(uid) { b ->
            val updatedApp = application.copy(
                status = CertificateApplicationStatus.ISSUED.name,
                issuedCertificateId = certId,
                updatedAt = now
            )
            val cLog = CertificateAuditLog(
                id = store.newId("cal"), userId = uid, action = "CERTIFICATE_ISSUED",
                targetType = "CERTIFICATE", targetId = certId,
                summary = "Issued $certNum ($certCode) for ${certRecord.recipientDisplayName}",
                actorLabel = actorLabel, createdAt = now
            )
            b.copy(
                certificates = listOf(certRecord) + b.certificates,
                certificateVersions = listOf(initialVersion) + b.certificateVersions,
                certificateApplications = listOf(updatedApp) + b.certificateApplications.filterNot { it.id == application.id },
                certificateVerifications = b.certificateVerifications + (certCode to verification),
                certificateAuditLogs = listOf(cLog) + b.certificateAuditLogs
            )
        }
        addNotification(
            uid = uid,
            title = "Certificate Issued: $certNum",
            body = "${certRecord.recipientDisplayName} • Verification Code: $certCode",
            category = NotificationCategory.CERTIFICATE,
            dedupKey = "cert_issued_$certId"
        )
        return Result.success(certRecord)
    }

    fun saveCertificateCustomVersion(uid: String, certificate: CertificateRecord, customization: CertificateVersion, actorLabel: String): Result<String> {
        require(certificate.id.isNotBlank()) { "Certificate is required" }
        val now = store.nowTs()
        val id = store.newId("cver")
        store.mutate(uid) { b ->
            val existingMax = b.certificateVersions.filter { it.certificateId == certificate.id }.maxOfOrNull { it.versionNumber } ?: 0L
            val saved = customization.copy(
                id = id,
                userId = uid,
                certificateId = certificate.id,
                versionNumber = existingMax + 1L,
                createdAt = now,
                updatedAt = now
            )
            val cLog = CertificateAuditLog(
                id = store.newId("cal"), userId = uid, action = "CERTIFICATE_CUSTOMIZED",
                targetType = "VERSION", targetId = id,
                summary = "Saved layout v${saved.versionNumber} (${saved.style}, ${saved.orientation}) for ${certificate.certificateNumber}; core issued data unchanged.",
                actorLabel = actorLabel, createdAt = now
            )
            b.copy(
                certificateVersions = listOf(saved) + b.certificateVersions,
                certificateAuditLogs = listOf(cLog) + b.certificateAuditLogs
            )
        }
        return Result.success(id)
    }

    fun updateCertificateStatus(
        uid: String,
        certificate: CertificateRecord,
        targetStatus: CertificateLifecycleStatus,
        reason: String,
        supersededByCertId: String,
        actorLabel: String
    ): Result<Unit> {
        val cleanReason = reason.trim()
        require(cleanReason.isNotEmpty()) { "Reason is required to revoke or supersede a certificate." }
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val updatedCert = certificate.copy(
                status = targetStatus.name,
                revokedReason = cleanReason,
                supersededByCertId = supersededByCertId.trim(),
                updatedAt = now
            )
            val verStatus = when (targetStatus) {
                CertificateLifecycleStatus.ISSUED -> CertificateVerificationStatus.VALID.name
                CertificateLifecycleStatus.REVOKED -> CertificateVerificationStatus.REVOKED.name
                CertificateLifecycleStatus.SUPERSEDED -> CertificateVerificationStatus.SUPERSEDED.name
            }
            val nextVerMap = if (b.certificateVerifications.containsKey(certificate.verificationCode)) {
                val cur = b.certificateVerifications.getValue(certificate.verificationCode)
                b.certificateVerifications + (certificate.verificationCode to cur.copy(status = verStatus, updatedAt = now))
            } else b.certificateVerifications
            val cLog = CertificateAuditLog(
                id = store.newId("cal"), userId = uid, action = "CERTIFICATE_${targetStatus.name}",
                targetType = "CERTIFICATE", targetId = certificate.id,
                summary = "${certificate.certificateNumber} marked ${targetStatus.name}: $cleanReason",
                actorLabel = actorLabel, createdAt = now
            )
            b.copy(
                certificates = listOf(updatedCert) + b.certificates.filterNot { it.id == certificate.id },
                certificateVerifications = nextVerMap,
                certificateAuditLogs = listOf(cLog) + b.certificateAuditLogs
            )
        }
        addNotification(
            uid = uid,
            title = "Certificate ${targetStatus.labelEn}: ${certificate.certificateNumber}",
            body = "${certificate.recipientDisplayName} • $cleanReason",
            category = NotificationCategory.CERTIFICATE,
            dedupKey = "cert_status_${certificate.id}_${targetStatus.name}"
        )
        return Result.success(Unit)
    }

    fun lookupCertificateVerification(uid: String, certCode: String): Result<CertificateVerificationRecord?> {
        val clean = certCode.trim()
        if (clean.length < 8) return Result.success(null)
        return Result.success(store.snapshot(uid).certificateVerifications[clean])
    }

    fun markNotificationRead(uid: String, notifId: String): Result<Unit> {
        store.mutate(uid) { b -> b.copy(notifications = b.notifications.map { if (it.id == notifId) it.copy(read = true) else it }) }
        return Result.success(Unit)
    }

    fun markAllNotificationsRead(uid: String, unreadIds: List<String>): Result<Unit> {
        val set = unreadIds.toSet()
        store.mutate(uid) { b -> b.copy(notifications = b.notifications.map { if (it.id in set) it.copy(read = true) else it }) }
        return Result.success(Unit)
    }

    fun addNotification(
        uid: String,
        title: String,
        body: String,
        category: NotificationCategory,
        dedupKey: String = ""
    ): Result<Unit> {
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val profile = b.profile
            val enabled = when (category) {
                NotificationCategory.TASK -> profile?.notifyTasks ?: true
                NotificationCategory.DEADLINE -> profile?.notifyDeadlines ?: true
                NotificationCategory.WORKFLOW -> profile?.notifyWorkflow ?: true
                NotificationCategory.BACKUP -> profile?.notifyBackup ?: true
                NotificationCategory.SYNC -> profile?.notifySync ?: true
                NotificationCategory.DOCUMENT -> profile?.notifyDocs ?: true
                NotificationCategory.SECURITY -> true
                NotificationCategory.MAINTENANCE, NotificationCategory.AUTOMATION -> profile?.notifyMaintenance ?: true
                NotificationCategory.CERTIFICATE -> profile?.notifyCertificates ?: true
            }
            if (!enabled) return@mutate b
            if (!NotificationDeduplicator.shouldEmit(b.notifications, dedupKey, title, category)) return@mutate b
            val n = AppNotification(
                id = store.newId("ntf"),
                userId = uid,
                title = title.take(160),
                body = body.take(500),
                category = category.name,
                dedupKey = dedupKey.take(120),
                createdAt = now,
                updatedAt = now
            )
            b.copy(notifications = listOf(n) + b.notifications)
        }
        return Result.success(Unit)
    }

    fun logSystemEvent(uid: String, module: String, severity: String, message: String, resolved: Boolean): Result<String> {
        val id = store.newId("sys")
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val s = SystemMaintenanceLog(id = id, userId = uid, module = module.take(60), severity = severity, message = message.take(500), resolved = resolved, createdAt = now, updatedAt = now)
            b.copy(systemLogs = listOf(s) + b.systemLogs)
        }
        return Result.success(id)
    }

    fun retryOrResolveSystemLog(uid: String, logId: String, nextRetryCount: Long, resolved: Boolean): Result<Unit> {
        val now = store.nowTs()
        store.mutate(uid) { b ->
            b.copy(systemLogs = b.systemLogs.map { if (it.id == logId) it.copy(retryCount = nextRetryCount, resolved = resolved, updatedAt = now) else it })
        }
        return Result.success(Unit)
    }

    fun recordBackupArtifact(uid: String, backupType: BackupType, format: BackupFormat, checksumSha256: String, recordCount: Long, sizeBytes: Long, summaryNote: String, status: String): Result<String> {
        val id = store.newId("bkp")
        val now = store.nowTs()
        store.mutate(uid) { b ->
            val rec = BackupRecord(id = id, userId = uid, backupType = backupType.name, format = format.name, status = status, checksumSha256 = checksumSha256, schemaVersion = 2L, recordCount = recordCount, sizeBytes = sizeBytes, summaryNote = summaryNote, createdAt = now)
            b.copy(backupRecords = listOf(rec) + b.backupRecords)
        }
        return Result.success(id)
    }

    fun deleteBackupRecord(uid: String, backupId: String): Result<Unit> {
        store.mutate(uid) { b ->
            b.copy(backupRecords = b.backupRecords.filterNot { it.id == backupId })
        }
        return Result.success(Unit)
    }

    fun exportWorkspaceBackupJson(
        uid: String,
        notes: List<NoteRecord>,
        meetings: List<MeetingRecord>,
        activities: List<ActivityRecord>,
        transactions: List<FinancialTransaction>,
        decisions: List<DecisionTask>,
        documents: List<ArchiveDocument>,
        customRegisters: List<CustomRegisterSchema>,
        reportDesigns: List<CustomReportDesign>,
        adminWorkspaces: List<AdminWorkspace>,
        adminReports: List<AdminReport>,
        columnTemplates: List<ColumnTemplate> = emptyList(),
        registerTemplates: List<CustomRegisterTemplate> = emptyList(),
        members: List<WorkspaceMember> = emptyList(),
        libraryBooks: List<LibraryBookRecord> = emptyList(),
        profile: UserProfileSettings? = null,
        backupType: BackupType
    ): Result<String> {
        val (jsonText, checksum) = RegisterRepository.buildBackupJsonPayload(
            ownerUid = uid, notes = notes, meetings = meetings, activities = activities,
            transactions = transactions, decisions = decisions, documents = documents,
            customRegisters = customRegisters, reportDesigns = reportDesigns,
            adminWorkspaces = adminWorkspaces, adminReports = adminReports,
            columnTemplates = columnTemplates, registerTemplates = registerTemplates,
            members = members, libraryBooks = libraryBooks, profile = profile
        )
        val total = (notes.size + meetings.size + activities.size + transactions.size +
            decisions.size + documents.size + customRegisters.size + reportDesigns.size +
            adminWorkspaces.size + adminReports.size + columnTemplates.size +
            registerTemplates.size + members.size + libraryBooks.size).toLong()
        recordBackupArtifact(uid, backupType, BackupFormat.JSON, checksum, total, jsonText.toByteArray(Charsets.UTF_8).size.toLong(), "Verified local JSON backup ($total records)", "VERIFIED")
        return Result.success(jsonText)
    }

    fun restoreWorkspaceBackupWithRecoveryPoint(
        uid: String,
        jsonText: String,
        currentRecoverySnapshotJson: String,
        currentRecoveryChecksum: String,
        currentRecoveryCount: Long,
        onSaveLocalRecoveryPoint: (String) -> Boolean
    ): Result<Int> {
        val verification = RegisterRepository.verifyWorkspaceBackupJson(jsonText, uid)
        if (!verification.isValid) return Result.failure(SecurityException(verification.errorMessage))
        if (!onSaveLocalRecoveryPoint(currentRecoverySnapshotJson)) {
            return Result.failure(IllegalStateException("Unable to persist pre-restore local recovery point."))
        }
        recordBackupArtifact(uid, BackupType.RECOVERY_POINT, BackupFormat.JSON, currentRecoveryChecksum, currentRecoveryCount, currentRecoverySnapshotJson.toByteArray(Charsets.UTF_8).size.toLong(), "Pre-restore safety recovery point", "VERIFIED")
        val snap = store.snapshot(uid)
        val existingNotes = snap.notes.map { "${it.title.trim().lowercase()}|${it.dateLabel}" }.toMutableSet()
        val existingMeetings = snap.meetings.map { "${it.refNumber.trim().lowercase()}|${it.title.trim().lowercase()}" }.toMutableSet()
        val existingActivities = snap.activities.map { "${it.title.trim().lowercase()}|${it.activityDate}" }.toMutableSet()
        val existingTx = snap.transactions.map { "${it.reference.trim().lowercase()}|${it.txDate}|${it.amountPaisa}" }.toMutableSet()
        val existingDecisions = snap.decisions.map { "${it.refNumber.trim().lowercase()}|${it.title.trim().lowercase()}" }.toMutableSet()
        val existingDocs = snap.documents.map { "${it.refNumber.trim().lowercase()}|${it.title.trim().lowercase()}" }.toMutableSet()
        val existingWorkspaces = snap.adminWorkspaces.map { it.code.trim().lowercase() }.toMutableSet()
        val existingReports = snap.adminReports.map { "${it.refNumber.trim().lowercase()}|${it.periodLabel}" }.toMutableSet()

        val root = JSONObject(jsonText)
        var count = 0
        root.optJSONArray("notes")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val title = o.optString("title")
                val dateLabel = o.optString("dateLabel", "2026-12-06")
                val key = "${title.trim().lowercase()}|$dateLabel"
                if (title.isNotBlank() && key !in existingNotes) {
                    saveNote(uid, NoteRecord(title = title, content = o.optString("content"), category = o.optString("category", "General"), templateName = o.optString("templateName", "Standard Register"), dateLabel = dateLabel))
                    existingNotes.add(key)
                    count++
                }
            }
        }
        root.optJSONArray("meetings")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val title = o.optString("title")
                val ref = o.optString("refNumber", "MTG-$i")
                val key = "${ref.trim().lowercase()}|${title.trim().lowercase()}"
                if (title.isNotBlank() && key !in existingMeetings) {
                    saveMeeting(uid, MeetingRecord(refNumber = ref, title = title, meetingDate = o.optString("meetingDate", "2026-12-06"), location = o.optString("location"), category = o.optString("category", "Regular"), agenda = o.optString("agenda"), summary = o.optString("summary"), decisions = o.optString("decisions"), followUpTasks = o.optString("followUpTasks"), aggregateAttendance = o.optLong("aggregateAttendance"), workspaceId = o.optString("workspaceId", "default")))
                    existingMeetings.add(key)
                    count++
                }
            }
        }
        root.optJSONArray("activities")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val title = o.optString("title")
                val actDate = o.optString("activityDate", "2026-12-06")
                val key = "${title.trim().lowercase()}|$actDate"
                if (title.isNotBlank() && key !in existingActivities) {
                    saveActivity(uid, ActivityRecord(title = title, activityDate = actDate, category = o.optString("category", "General"), description = o.optString("description"), status = o.optString("status", RecordStatus.COMPLETED.name)))
                    existingActivities.add(key)
                    count++
                }
            }
        }
        root.optJSONArray("financial_transactions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val ref = o.optString("reference", "TX-$i")
                val txDate = o.optString("txDate", "2026-12-06")
                val amt = o.optLong("amountPaisa", 0L)
                val key = "${ref.trim().lowercase()}|$txDate|$amt"
                if (amt > 0L && ref.isNotBlank() && key !in existingTx) {
                    addTransaction(uid, FinancialTransaction(txType = o.optString("txType", TransactionType.INCOME.name), txDate = txDate, reference = ref, category = o.optString("category", "General"), amountPaisa = amt, description = o.optString("description"), receiptName = o.optString("receiptName")))
                    existingTx.add(key)
                    count++
                }
            }
        }
        root.optJSONArray("decisions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val title = o.optString("title")
                val ref = o.optString("refNumber", "DEC-$i")
                val key = "${ref.trim().lowercase()}|${title.trim().lowercase()}"
                if (title.isNotBlank() && key !in existingDecisions) {
                    saveDecision(uid, DecisionTask(itemType = o.optString("itemType", "DECISION"), refNumber = ref, title = title, decisionDate = o.optString("decisionDate", "2026-12-06"), description = o.optString("description"), responsibleRole = o.optString("responsibleRole", "Coordinator"), status = o.optString("status", RecordStatus.PENDING.name)))
                    existingDecisions.add(key)
                    count++
                }
            }
        }
        root.optJSONArray("documents")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val title = o.optString("title")
                val ref = o.optString("refNumber", "DOC-$i")
                val key = "${ref.trim().lowercase()}|${title.trim().lowercase()}"
                if (title.isNotBlank() && key !in existingDocs) {
                    saveDocument(uid, ArchiveDocument(title = title, category = o.optString("category", "Administrative Documents"), refNumber = ref, description = o.optString("description"), fileType = o.optString("fileType", ArchiveFileType.PDF.name), fileSizeBytes = o.optLong("fileSizeBytes"), compressedSizeBytes = o.optLong("compressedSizeBytes"), contentHash = o.optString("contentHash"), uploadDate = o.optString("uploadDate", "2026-12-06"), uriString = o.optString("uriString"), storageRemotePath = o.optString("storageRemotePath"), workspaceId = o.optString("workspaceId", "default")), "Restored metadata")
                    existingDocs.add(key)
                    count++
                }
            }
        }
        root.optJSONArray("admin_workspaces")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val name = o.optString("name")
                val code = o.optString("code", "WS-$i")
                val key = code.trim().lowercase()
                if (name.isNotBlank() && key !in existingWorkspaces) {
                    saveAdminWorkspace(uid, AdminWorkspace(name = name, code = code, level = o.optString("level", "CENTRAL"), description = o.optString("description")))
                    existingWorkspaces.add(key)
                    count++
                }
            }
        }
        root.optJSONArray("admin_reports")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val title = o.optString("title")
                val ref = o.optString("refNumber", "RPT-$i")
                val period = o.optString("periodLabel")
                val key = "${ref.trim().lowercase()}|$period"
                if (title.isNotBlank() && key !in existingReports) {
                    saveAdminReport(uid, AdminReport(workspaceId = o.optString("workspaceId", "default"), workspaceName = o.optString("workspaceName", "Central Register"), reportLevel = o.optString("reportLevel", "CENTRAL"), periodType = o.optString("periodType", "MONTHLY"), periodLabel = period, title = title, refNumber = ref, status = o.optString("status", "DRAFT")))
                    existingReports.add(key)
                    count++
                }
            }
        }
        val existingBooks = snap.libraryBooks.map { "${it.refCode.trim().lowercase()}|${it.title.trim().lowercase()}" }.toMutableSet()
        root.optJSONArray("library_books")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val title = o.optString("title")
                val refCode = o.optString("refCode", "LIB-$i")
                val key = "${refCode.trim().lowercase()}|${title.trim().lowercase()}"
                if (title.isNotBlank() && key !in existingBooks) {
                    val book = LibraryBookRecord(
                        title = title,
                        refCode = refCode,
                        category = o.optString("category", "General Reference"),
                        totalCopies = o.optLong("totalCopies", 1L),
                        availableCopies = o.optLong("availableCopies", 1L),
                        issuedCopies = o.optLong("issuedCopies", 0L),
                        returnedCopies = o.optLong("returnedCopies", 0L),
                        damagedOrMissingCopies = o.optLong("damagedOrMissingCopies", 0L),
                        notes = o.optString("notes"),
                        workspaceId = o.optString("workspaceId", "default"),
                        archived = o.optBoolean("archived", false)
                    )
                    if (LibraryInventoryEngine.validateBookCounts(book).first) {
                        saveLibraryBook(uid, book)
                        existingBooks.add(key)
                        count++
                    }
                }
            }
        }
        return Result.success(count)
    }

    fun searchNotebooksAndRegisters(uid: String, rawQuery: String): Result<List<DashboardSearchResult>> {
        val q = rawQuery.trim().lowercase(Locale.getDefault())
        if (q.isEmpty()) return Result.success(emptyList())
        val b = store.snapshot(uid)
        val results = buildList {
            b.notes.filter { it.title.lowercase().contains(q) || it.category.lowercase().contains(q) }.forEach {
                add(DashboardSearchResult(it.id, it.title, it.category, it.dateLabel, DashboardSearchKind.NOTEBOOK, "notes"))
            }
            b.meetings.filter { it.title.lowercase().contains(q) || it.category.lowercase().contains(q) }.forEach {
                add(DashboardSearchResult(it.id, it.title, it.category, "${it.refNumber} • ${it.meetingDate}", DashboardSearchKind.MEETING, "meetings"))
            }
            b.activities.filter { it.title.lowercase().contains(q) || it.category.lowercase().contains(q) }.forEach {
                add(DashboardSearchResult(it.id, it.title, it.category, it.activityDate, DashboardSearchKind.ACTIVITY, "activities"))
            }
            b.customRegisters.filter { it.name.lowercase().contains(q) || it.category.lowercase().contains(q) }.forEach {
                add(DashboardSearchResult(it.id, it.name, it.category, it.description, DashboardSearchKind.CUSTOM_REGISTER, "custom_registers"))
            }
            b.adminReports.filter { it.title.lowercase().contains(q) || it.periodLabel.lowercase().contains(q) }.forEach {
                add(DashboardSearchResult(it.id, it.title, it.periodType, it.refNumber, DashboardSearchKind.ADMIN_REPORT, "admin_reports"))
            }
            b.documents.filter { it.title.lowercase().contains(q) || it.category.lowercase().contains(q) }.forEach {
                add(DashboardSearchResult(it.id, it.title, it.category, it.refNumber, DashboardSearchKind.DOCUMENT, "documents"))
            }
            b.libraryBooks.filter { it.title.lowercase().contains(q) || it.refCode.lowercase().contains(q) || it.category.lowercase().contains(q) }.forEach {
                add(DashboardSearchResult(it.id, it.title, it.category, "${it.refCode} • ${it.availableCopies}/${it.totalCopies}", DashboardSearchKind.LIBRARY, "library_books"))
            }
        }
        return Result.success(DashboardSearchUtils.sortAndDeduplicate(rawQuery, results))
    }

    fun deleteAllUserRecords(uid: String): Result<Unit> {
        store.mutate(uid) { b ->
            b.copy(
                notes = emptyList(), meetings = emptyList(), activities = emptyList(),
                decisions = emptyList(), documents = emptyList(), members = emptyList(),
                notifications = emptyList(), notebookDesigns = emptyList(), registerTemplates = emptyList(),
                adminWorkspaces = emptyList(), columnTemplates = emptyList(), adminReports = emptyList(),
                customRegisters = emptyList(), reportDesigns = emptyList(), backupRecords = emptyList(),
                libraryBooks = emptyList(), aiAssistantSessions = emptyList(),
                certificateTemplates = emptyList(), certificateApplications = emptyList(),
                certificateVersions = emptyList()
            )
        }
        return Result.success(Unit)
    }

    suspend fun deleteFullAccountAndData(uid: String): Result<Unit> {
        store.deleteWorkspace(uid)
        vaultStore?.removeAccount(uid)
        return Result.success(Unit)
    }
}
