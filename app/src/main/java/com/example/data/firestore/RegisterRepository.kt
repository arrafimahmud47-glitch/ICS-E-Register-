package com.example.data.firestore

import android.content.Context
import com.example.R
import com.example.data.local.LocalAccountVaultStore
import com.example.data.local.LocalAccountWorkspaceStore
import com.example.data.local.LocalRepositoryDelegate
import com.example.data.local.LocalWorkspaceBundle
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
import com.example.data.model.BackupRestorePreview
import com.example.data.model.BackupType
import com.example.data.model.BackupVerificationResult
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
import com.example.data.model.Phase5Calculations
import com.example.data.model.Phase6VerificationUtils
import com.example.data.model.PhoneAuthProviderType
import com.example.data.model.PhoneIdentityEngine
import com.example.data.model.PhoneNormalizationResult
import com.example.data.model.PhonePasswordAccountEngine
import com.example.data.model.RecordStatus
import com.example.data.model.ReportCalculations
import com.example.data.model.ReportExpenseRow
import com.example.data.model.ReportIncomeRow
import com.example.data.model.ReportSignatureEntry
import com.example.data.model.ReportWorkflowStatus
import com.example.data.model.SharedScope
import com.example.data.model.ThemePreference
import com.example.data.model.TransactionType
import com.example.data.model.UserProfileSettings
import com.example.data.model.UserRole
import com.example.data.model.WorkspaceMember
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
import com.example.security.SecurityRedactor
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class RegisterRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val localWorkspaceStore: LocalAccountWorkspaceStore? = null,
    private val localAccountVaultStore: LocalAccountVaultStore? = null,
    private val activeLocalUid: String? = null
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localWorkspaceStore = LocalAccountWorkspaceStore(context.applicationContext),
        localAccountVaultStore = LocalAccountVaultStore(context.applicationContext)
    )

    private val localDelegate: LocalRepositoryDelegate? =
        localWorkspaceStore?.let { LocalRepositoryDelegate(it, localAccountVaultStore) }

    private fun currentEffectiveUid(): String? = auth.currentUser?.uid ?: activeLocalUid

    private fun isLocalMode(uid: String? = currentEffectiveUid()): Boolean =
        PhonePasswordAccountEngine.isLocalPhoneUid(uid) && localDelegate != null

    private fun requireUserId(): String =
        currentEffectiveUid()
            ?: throw IllegalStateException("User must be signed in before accessing workspace.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private inline fun <reified T> observeCollection(
        uid: String,
        collectionName: String,
        limit: Long = 50L,
        orderByField: String? = "createdAt",
        crossinline sortSelector: (T) -> Long
    ): Flow<List<T>> = flow {
        val path = "users/$uid/$collectionName"
        val baseQuery = userDoc(uid).collection(collectionName).let { col ->
            if (!orderByField.isNullOrBlank()) {
                col.orderBy(orderByField, Query.Direction.DESCENDING)
            } else {
                col
            }
        }
        emitAll(
            baseQuery
                .limit(limit.coerceIn(10L, 500L))
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        T::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending(sortSelector)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(uid: String): Flow<UserProfileSettings?> =
        if (isLocalMode(uid)) localDelegate!!.observeProfile(uid) else flow {
            val path = "users/$uid"
            emitAll(
                userDoc(uid).snapshots()
                    .map { snap ->
                        if (snap.exists()) {
                            snap.toObject(
                                UserProfileSettings::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        } else null
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val toLog = firestoreError ?: (error as? Exception)
                        if (toLog != null && auth.currentUser?.uid == uid) {
                            handleFirestoreError(toLog, OperationType.GET, path)
                        }
                        throw error
                    }
            )
        }

    fun observeNotes(uid: String, limit: Long = 50L): Flow<List<NoteRecord>> =
        if (isLocalMode(uid)) localDelegate!!.observeNotes(uid, limit)
        else observeCollection(uid, "notes", limit = limit) { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

    fun observeMeetings(uid: String, limit: Long = 40L): Flow<List<MeetingRecord>> =
        if (isLocalMode(uid)) localDelegate!!.observeMeetings(uid, limit)
        else observeCollection(uid, "meetings", limit = limit) { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

    fun observeActivities(uid: String, limit: Long = 40L): Flow<List<ActivityRecord>> =
        if (isLocalMode(uid)) localDelegate!!.observeActivities(uid, limit)
        else observeCollection(uid, "activities", limit = limit) { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

    fun observeTransactions(uid: String, limit: Long = 50L): Flow<List<FinancialTransaction>> =
        if (isLocalMode(uid)) localDelegate!!.observeTransactions(uid, limit)
        else observeCollection(uid, "financial_transactions", limit = limit) { it.createdAt?.toDate()?.time ?: 0L }

    fun observeDecisions(uid: String, limit: Long = 40L): Flow<List<DecisionTask>> =
        if (isLocalMode(uid)) localDelegate!!.observeDecisions(uid, limit)
        else observeCollection(uid, "decisions", limit = limit) { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

    fun observeDocuments(uid: String, limit: Long = 50L): Flow<List<ArchiveDocument>> =
        if (isLocalMode(uid)) localDelegate!!.observeDocuments(uid, limit)
        else observeCollection(uid, "documents", limit = limit) { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

    fun observeMembers(uid: String): Flow<List<WorkspaceMember>> =
        if (isLocalMode(uid)) localDelegate!!.observeMembers(uid)
        else observeCollection(uid, "workspace_members") { it.createdAt?.toDate()?.time ?: 0L }

    fun observeAuditLogs(uid: String, limit: Long = 40L): Flow<List<AuditLogEntry>> =
        if (isLocalMode(uid)) localDelegate!!.observeAuditLogs(uid, limit)
        else observeCollection(uid, "audit_logs", limit = limit) { it.createdAt?.toDate()?.time ?: 0L }

    fun observeNotifications(uid: String, limit: Long = 40L): Flow<List<AppNotification>> =
        if (isLocalMode(uid)) localDelegate!!.observeNotifications(uid, limit)
        else observeCollection(uid, "notifications", limit = limit) { it.createdAt?.toDate()?.time ?: 0L }

    fun observeNotebookDesigns(uid: String): Flow<List<NotebookDesignConfig>> =
        if (isLocalMode(uid)) localDelegate!!.observeNotebookDesigns(uid)
        else observeCollection(uid, "notebook_designs", limit = 25L) { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

    fun observeRegisterTemplates(uid: String): Flow<List<CustomRegisterTemplate>> =
        if (isLocalMode(uid)) localDelegate!!.observeRegisterTemplates(uid)
        else observeCollection(uid, "register_templates", limit = 30L) { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

    fun observeAdminWorkspaces(uid: String): Flow<List<AdminWorkspace>> =
        if (isLocalMode(uid)) localDelegate!!.observeAdminWorkspaces(uid)
        else observeCollection(uid, "admin_workspaces", limit = 30L) { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

    fun observeColumnTemplates(uid: String): Flow<List<ColumnTemplate>> =
        if (isLocalMode(uid)) localDelegate!!.observeColumnTemplates(uid)
        else observeCollection(uid, "column_templates", limit = 25L) { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

    fun observeAdminReports(uid: String, limit: Long = 50L): Flow<List<AdminReport>> =
        if (isLocalMode(uid)) localDelegate!!.observeAdminReports(uid, limit)
        else observeCollection(uid, "admin_reports", limit = limit) { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

    fun observeCustomRegisters(uid: String, limit: Long = 50L): Flow<List<CustomRegisterSchema>> =
        if (isLocalMode(uid)) localDelegate!!.observeCustomRegisters(uid, limit)
        else observeCollection(uid, "custom_registers", limit = limit) { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

    fun observeReportDesigns(uid: String, limit: Long = 50L): Flow<List<CustomReportDesign>> =
        if (isLocalMode(uid)) localDelegate!!.observeReportDesigns(uid, limit)
        else observeCollection(uid, "report_designs", limit = limit) { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

    fun observeBackupRecords(uid: String, limit: Long = 30L): Flow<List<BackupRecord>> =
        if (isLocalMode(uid)) localDelegate!!.observeBackupRecords(uid, limit)
        else observeCollection(uid, "backup_records", limit = limit) { it.createdAt?.toDate()?.time ?: 0L }

    fun observeSystemLogs(uid: String, limit: Long = 50L): Flow<List<com.example.data.model.SystemMaintenanceLog>> =
        if (isLocalMode(uid)) localDelegate!!.observeSystemLogs(uid, limit)
        else observeCollection(uid, "system_logs", limit = limit) { it.createdAt?.toDate()?.time ?: 0L }

    fun observeLibraryBooks(uid: String, limit: Long = 100L): Flow<List<LibraryBookRecord>> =
        if (isLocalMode(uid)) localDelegate!!.observeLibraryBooks(uid, limit)
        else observeCollection(uid, "library_books", limit = limit) { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

    fun observeAiAssistantSessions(uid: String, limit: Long = 30L): Flow<List<AiAssistantSession>> =
        if (isLocalMode(uid)) localDelegate!!.observeAiAssistantSessions(uid, limit)
        else observeCollection(uid, "ai_assistant_sessions", limit = limit) { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

    fun observeCertificateTemplates(uid: String, limit: Long = 50L): Flow<List<CertificateTemplate>> =
        if (isLocalMode(uid)) localDelegate!!.observeCertificateTemplates(uid, limit)
        else observeCollection(uid, "certificate_templates", limit = limit) { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

    fun observeCertificateApplications(uid: String, limit: Long = 60L): Flow<List<CertificateApplication>> =
        if (isLocalMode(uid)) localDelegate!!.observeCertificateApplications(uid, limit)
        else observeCollection(uid, "certificate_applications", limit = limit) { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

    fun observeCertificateApprovals(uid: String, limit: Long = 100L): Flow<List<CertificateApproval>> =
        if (isLocalMode(uid)) localDelegate!!.observeCertificateApprovals(uid, limit)
        else observeCollection(uid, "certificate_approvals", limit = limit) { it.createdAt?.toDate()?.time ?: 0L }

    fun observeCertificates(uid: String, limit: Long = 60L): Flow<List<CertificateRecord>> =
        if (isLocalMode(uid)) localDelegate!!.observeCertificates(uid, limit)
        else observeCollection(uid, "certificates", limit = limit) { it.createdAt?.toDate()?.time ?: 0L }

    fun observeCertificateVersions(uid: String, limit: Long = 60L): Flow<List<CertificateVersion>> =
        if (isLocalMode(uid)) localDelegate!!.observeCertificateVersions(uid, limit)
        else observeCollection(uid, "certificate_versions", limit = limit) { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }

    fun observeCertificateAuditLogs(uid: String, limit: Long = 60L): Flow<List<CertificateAuditLog>> =
        if (isLocalMode(uid)) localDelegate!!.observeCertificateAuditLogs(uid, limit)
        else observeCollection(uid, "certificate_audit_logs", limit = limit) { it.createdAt?.toDate()?.time ?: 0L }

    suspend fun searchNotebooksAndRegisters(rawQuery: String): Result<List<DashboardSearchResult>> {
        val variants = DashboardSearchUtils.buildQueryVariants(rawQuery).distinct().take(2)
        if (variants.isEmpty()) return Result.success(emptyList())
        if (isLocalMode()) {
            return localDelegate!!.searchNotebooksAndRegisters(requireUserId(), rawQuery)
        }

        var activePath = "users/unknown/dashboard_search"
        return try {
            val uid = requireUserId()
            activePath = "users/$uid/dashboard_search"
            val combined = coroutineScope {
                val tasks = buildList {
                    for (term in variants) {
                        add(async {
                            queryPrefix(uid, "notes", "title", term, NoteRecord::class.java) { note ->
                                DashboardSearchResult(
                                    id = note.id,
                                    title = note.title,
                                    category = note.category,
                                    subtitle = note.dateLabel,
                                    kind = DashboardSearchKind.NOTEBOOK,
                                    collection = "notes"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "notes", "category", term, NoteRecord::class.java) { note ->
                                DashboardSearchResult(
                                    id = note.id,
                                    title = note.title,
                                    category = note.category,
                                    subtitle = note.dateLabel,
                                    kind = DashboardSearchKind.NOTEBOOK,
                                    collection = "notes"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "meetings", "title", term, MeetingRecord::class.java) { mtg ->
                                DashboardSearchResult(
                                    id = mtg.id,
                                    title = mtg.title,
                                    category = mtg.category,
                                    subtitle = "${mtg.refNumber} • ${mtg.meetingDate}",
                                    kind = DashboardSearchKind.MEETING,
                                    collection = "meetings"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "meetings", "category", term, MeetingRecord::class.java) { mtg ->
                                DashboardSearchResult(
                                    id = mtg.id,
                                    title = mtg.title,
                                    category = mtg.category,
                                    subtitle = "${mtg.refNumber} • ${mtg.meetingDate}",
                                    kind = DashboardSearchKind.MEETING,
                                    collection = "meetings"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "activities", "title", term, ActivityRecord::class.java) { act ->
                                DashboardSearchResult(
                                    id = act.id,
                                    title = act.title,
                                    category = act.category,
                                    subtitle = act.activityDate,
                                    kind = DashboardSearchKind.ACTIVITY,
                                    collection = "activities"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "activities", "category", term, ActivityRecord::class.java) { act ->
                                DashboardSearchResult(
                                    id = act.id,
                                    title = act.title,
                                    category = act.category,
                                    subtitle = act.activityDate,
                                    kind = DashboardSearchKind.ACTIVITY,
                                    collection = "activities"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "financial_transactions", "category", term, FinancialTransaction::class.java) { tx ->
                                DashboardSearchResult(
                                    id = tx.id,
                                    title = "${tx.category} (${tx.reference})",
                                    category = tx.txType,
                                    subtitle = tx.txDate,
                                    kind = DashboardSearchKind.FINANCE,
                                    collection = "financial_transactions"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "financial_transactions", "reference", term, FinancialTransaction::class.java) { tx ->
                                DashboardSearchResult(
                                    id = tx.id,
                                    title = "${tx.category} (${tx.reference})",
                                    category = tx.txType,
                                    subtitle = tx.txDate,
                                    kind = DashboardSearchKind.FINANCE,
                                    collection = "financial_transactions"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "decisions", "title", term, DecisionTask::class.java) { dec ->
                                val isTask = dec.itemTypeEnum() == DecisionItemType.TASK
                                DashboardSearchResult(
                                    id = dec.id,
                                    title = dec.title,
                                    category = dec.responsibleRole,
                                    subtitle = "${dec.refNumber} • ${dec.deadline.ifBlank { dec.decisionDate }}",
                                    kind = if (isTask) DashboardSearchKind.TASK else DashboardSearchKind.DECISION,
                                    collection = "decisions"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "decisions", "responsibleRole", term, DecisionTask::class.java) { dec ->
                                val isTask = dec.itemTypeEnum() == DecisionItemType.TASK
                                DashboardSearchResult(
                                    id = dec.id,
                                    title = dec.title,
                                    category = dec.responsibleRole,
                                    subtitle = "${dec.refNumber} • ${dec.deadline.ifBlank { dec.decisionDate }}",
                                    kind = if (isTask) DashboardSearchKind.TASK else DashboardSearchKind.DECISION,
                                    collection = "decisions"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "documents", "title", term, ArchiveDocument::class.java) { doc ->
                                DashboardSearchResult(
                                    id = doc.id,
                                    title = doc.title,
                                    category = doc.category,
                                    subtitle = "${doc.refNumber} • ${doc.fileType}",
                                    kind = DashboardSearchKind.DOCUMENT,
                                    collection = "documents"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "documents", "category", term, ArchiveDocument::class.java) { doc ->
                                DashboardSearchResult(
                                    id = doc.id,
                                    title = doc.title,
                                    category = doc.category,
                                    subtitle = "${doc.refNumber} • ${doc.fileType}",
                                    kind = DashboardSearchKind.DOCUMENT,
                                    collection = "documents"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "notebook_designs", "coverTitle", term, NotebookDesignConfig::class.java) { design ->
                                DashboardSearchResult(
                                    id = design.id,
                                    title = design.coverTitle,
                                    category = design.presetEnum().name,
                                    subtitle = "${design.paperSize} • ${design.pageStyle}",
                                    kind = DashboardSearchKind.DESIGN,
                                    collection = "notebook_designs"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "notebook_designs", "pageHeading", term, NotebookDesignConfig::class.java) { design ->
                                DashboardSearchResult(
                                    id = design.id,
                                    title = design.coverTitle,
                                    category = design.presetEnum().name,
                                    subtitle = "${design.paperSize} • ${design.pageStyle}",
                                    kind = DashboardSearchKind.DESIGN,
                                    collection = "notebook_designs"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "register_templates", "name", term, CustomRegisterTemplate::class.java) { tpl ->
                                DashboardSearchResult(
                                    id = tpl.id,
                                    title = tpl.name,
                                    category = tpl.baseTemplateType,
                                    subtitle = "${tpl.paperSize} • ${tpl.orientation}",
                                    kind = DashboardSearchKind.TEMPLATE,
                                    collection = "register_templates"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "register_templates", "baseTemplateType", term, CustomRegisterTemplate::class.java) { tpl ->
                                DashboardSearchResult(
                                    id = tpl.id,
                                    title = tpl.name,
                                    category = tpl.baseTemplateType,
                                    subtitle = "${tpl.paperSize} • ${tpl.orientation}",
                                    kind = DashboardSearchKind.TEMPLATE,
                                    collection = "register_templates"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "admin_reports", "title", term, AdminReport::class.java) { rpt ->
                                DashboardSearchResult(
                                    id = rpt.id,
                                    title = rpt.title,
                                    category = "${rpt.reportLevel} • ${rpt.periodType}",
                                    subtitle = "${rpt.refNumber} • ${rpt.periodLabel}",
                                    kind = DashboardSearchKind.ADMIN_REPORT,
                                    collection = "admin_reports"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "admin_reports", "reportingDesk", term, AdminReport::class.java) { rpt ->
                                DashboardSearchResult(
                                    id = rpt.id,
                                    title = rpt.title,
                                    category = rpt.reportingDesk.ifBlank { rpt.reportLevel },
                                    subtitle = "${rpt.refNumber} • ${rpt.periodLabel}",
                                    kind = DashboardSearchKind.ADMIN_REPORT,
                                    collection = "admin_reports"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "admin_reports", "periodLabel", term, AdminReport::class.java) { rpt ->
                                DashboardSearchResult(
                                    id = rpt.id,
                                    title = rpt.title,
                                    category = "${rpt.reportLevel} • ${rpt.periodType}",
                                    subtitle = "${rpt.refNumber} • ${rpt.periodLabel}",
                                    kind = DashboardSearchKind.ADMIN_REPORT,
                                    collection = "admin_reports"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "admin_workspaces", "name", term, AdminWorkspace::class.java) { ws ->
                                DashboardSearchResult(
                                    id = ws.id,
                                    title = ws.name,
                                    category = ws.level,
                                    subtitle = ws.code,
                                    kind = DashboardSearchKind.ADMIN_WORKSPACE,
                                    collection = "admin_workspaces"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "custom_registers", "name", term, CustomRegisterSchema::class.java) { reg ->
                                DashboardSearchResult(
                                    id = reg.id,
                                    title = reg.name,
                                    category = reg.category,
                                    subtitle = "${reg.columns.size} cols • ${reg.rows.size} rows",
                                    kind = DashboardSearchKind.CUSTOM_REGISTER,
                                    collection = "custom_registers"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "custom_registers", "category", term, CustomRegisterSchema::class.java) { reg ->
                                DashboardSearchResult(
                                    id = reg.id,
                                    title = reg.name,
                                    category = reg.category,
                                    subtitle = "${reg.columns.size} cols • ${reg.rows.size} rows",
                                    kind = DashboardSearchKind.CUSTOM_REGISTER,
                                    collection = "custom_registers"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "report_designs", "title", term, CustomReportDesign::class.java) { des ->
                                DashboardSearchResult(
                                    id = des.id,
                                    title = des.title,
                                    category = des.templateStyle,
                                    subtitle = "${des.paperSize} • ${des.orientation}",
                                    kind = DashboardSearchKind.REPORT_DESIGN,
                                    collection = "report_designs"
                                )
                            }
                        })
                        add(async {
                            queryPrefix(uid, "library_books", "title", term, LibraryBookRecord::class.java) { bk ->
                                DashboardSearchResult(
                                    id = bk.id,
                                    title = bk.title,
                                    category = bk.category,
                                    subtitle = "${bk.refCode} • ${bk.availableCopies}/${bk.totalCopies}",
                                    kind = DashboardSearchKind.LIBRARY,
                                    collection = "library_books"
                                )
                            }
                        })
                    }
                }
                tasks.awaitAll().flatten()
            }
            Result.success(DashboardSearchUtils.sortAndDeduplicate(rawQuery, combined))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, activePath)
            Result.failure(e)
        }
    }

    private suspend fun <T : Any> queryPrefix(
        uid: String,
        collectionName: String,
        field: String,
        term: String,
        clazz: Class<T>,
        mapper: (T) -> DashboardSearchResult
    ): List<DashboardSearchResult> {
        val path = "users/$uid/$collectionName"
        return try {
            val snap = userDoc(uid).collection(collectionName)
                .whereGreaterThanOrEqualTo(field, term)
                .whereLessThanOrEqualTo(field, "$term\uf8ff")
                .limit(15)
                .get()
                .await()
            snap.documents.mapNotNull { doc ->
                doc.toObject(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.let(mapper)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            throw e
        }
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String,
        phoneNumber: String = ""
    ): Result<Unit> {
        if (isLocalMode()) {
            return localDelegate!!.ensureUserProfile(requireUserId(), displayName, email, phoneNumber)
        }
        val currentUser = auth.currentUser ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val uid = currentUser.uid
        val docRef = userDoc(uid)
        val rawPhone = phoneNumber.ifBlank { currentUser.phoneNumber.orEmpty() }
        val normalizedPhone = if (rawPhone.isNotBlank()) {
            PhoneIdentityEngine.normalizeAndValidate(rawPhone, "+880")
        } else null
        val providerIds = currentUser.providerData
            .map { it.providerId }
            .filter { it != "firebase" }
            .distinct()
            .take(10)

        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val initial = UserProfileSettings(
                    userId = uid,
                    displayName = displayName.ifBlank {
                        normalizedPhone?.masked?.takeIf { it.isNotBlank() } ?: "Administrator"
                    },
                    email = email,
                    role = UserRole.ADMIN.name,
                    workspaceName = "E-Register",
                    language = AppLanguage.BENGALI.code,
                    themeMode = ThemePreference.LIGHT.name,
                    phoneMasked = normalizedPhone?.takeIf { it.valid }?.masked.orEmpty(),
                    phoneHash = normalizedPhone?.takeIf { it.valid }?.phoneHash.orEmpty(),
                    phoneVerified = normalizedPhone?.valid == true,
                    authProviders = providerIds
                )
                docRef.set(initial.toCreateMap(uid)).await()
                if (normalizedPhone != null && normalizedPhone.valid) {
                    claimPhoneLinkDocInternal(uid, normalizedPhone, "PHONE_LOGIN", null)
                }
                logAuditInternal(
                    uid,
                    "INITIALIZE",
                    "AUTH",
                    uid,
                    if (normalizedPhone?.valid == true) {
                        "Initialized workspace profile via verified phone (${normalizedPhone.masked})"
                    } else {
                        "Initialized workspace profile"
                    }
                )
                addNotificationInternal(
                    uid,
                    "Welcome to E-Register",
                    "Workspace initialized securely.",
                    NotificationCategory.SECURITY
                )
            } else {
                // Keep authProviders synced cleanly without leaking PII
                val existingHash = snap.getString("phoneHash").orEmpty()
                val updateFields = mutableMapOf<String, Any>(
                    "authProviders" to providerIds,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (email.isNotBlank() && snap.getString("email").isNullOrBlank()) {
                    updateFields["email"] = email.take(120)
                }
                if (normalizedPhone != null && normalizedPhone.valid && existingHash != normalizedPhone.phoneHash) {
                    updateFields["phoneMasked"] = normalizedPhone.masked
                    updateFields["phoneHash"] = normalizedPhone.phoneHash
                    updateFields["phoneVerified"] = true
                    claimPhoneLinkDocInternal(uid, normalizedPhone, "PHONE_LOGIN", existingHash.takeIf { it.isNotBlank() })
                }
                docRef.update(updateFields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun checkPhoneHashAvailable(phoneHash: String): Result<Boolean> {
        if (isLocalMode()) {
            val uid = requireUserId()
            val found = localAccountVaultStore?.findByPhoneHash(phoneHash)
            return Result.success(found == null || found.uid == uid)
        }
        return try {
            val uid = requireUserId()
            require(phoneHash.length == 64) { "Invalid phone hash" }
            val ref = db.collection("phone_links").document(phoneHash)
            val snap = ref.get().await()
            if (!snap.exists()) {
                Result.success(true)
            } else {
                Result.success(snap.getString("ownerUid") == uid)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                // Security rules deny cross-owner get -> already owned by another account
                Result.success(false)
            } else {
                handleFirestoreError(e, OperationType.GET, "phone_links/$phoneHash")
                Result.failure(e)
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "phone_links/$phoneHash")
            Result.failure(e)
        }
    }

    suspend fun finalizePhoneLink(
        e164: String,
        dialCode: String,
        linkedVia: String,
        previousPhoneHash: String? = null
    ): Result<String> {
        var activePath = "users/unknown"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Unauthenticated")
            val uid = user.uid
            val norm = PhoneIdentityEngine.normalizeAndValidate(e164, dialCode)
            require(norm.valid) { norm.errorEn.ifBlank { "Invalid phone number" } }

            activePath = "phone_links/${norm.phoneHash}"
            claimPhoneLinkDocInternal(uid, norm, linkedVia, previousPhoneHash)

            val providers = user.providerData
                .map { it.providerId }
                .filter { it != "firebase" }
                .plus("phone")
                .distinct()
                .take(10)

            val profRef = userDoc(uid)
            activePath = profRef.path
            profRef.update(
                mapOf(
                    "phoneMasked" to norm.masked,
                    "phoneHash" to norm.phoneHash,
                    "phoneVerified" to true,
                    "authProviders" to providers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Strictly store ONLY masked phone number in audit logs
            logAuditInternal(
                uid = uid,
                action = if (linkedVia == "PHONE_UPDATE") "PHONE_UPDATE" else "PHONE_LINK",
                module = "IDENTITY",
                targetRef = norm.masked,
                summary = "Verified mobile identity updated (${norm.masked})"
            )
            addNotificationInternal(
                uid = uid,
                title = "Mobile Identity Linked",
                body = "Verified mobile number ${norm.masked} linked to your account.",
                category = NotificationCategory.SECURITY,
                dedupKey = "phone_link_${norm.phoneHash.take(12)}"
            )
            Result.success(norm.masked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, activePath)
            Result.failure(e)
        }
    }

    suspend fun finalizePhoneUnlink(previousPhoneHash: String): Result<Unit> {
        var activePath = "users/unknown"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Unauthenticated")
            val uid = user.uid
            if (previousPhoneHash.length == 64) {
                activePath = "phone_links/$previousPhoneHash"
                runCatching { db.collection("phone_links").document(previousPhoneHash).delete().await() }
            }
            val providers = user.providerData
                .map { it.providerId }
                .filter { it != "firebase" && it != "phone" }
                .distinct()
                .take(10)

            val profRef = userDoc(uid)
            activePath = profRef.path
            profRef.update(
                mapOf(
                    "phoneMasked" to "",
                    "phoneHash" to "",
                    "phoneVerified" to false,
                    "authProviders" to providers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            logAuditInternal(
                uid = uid,
                action = "PHONE_UNLINK",
                module = "IDENTITY",
                targetRef = "phone",
                summary = "Unlinked verified mobile number from account"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, activePath)
            Result.failure(e)
        }
    }

    suspend fun updatePhoneAuthProviderConfig(
        providerType: PhoneAuthProviderType,
        smsOtpEnabled: Boolean
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "phoneAuthProvider" to providerType.name,
                    "smsOtpEnabled" to smsOtpEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAuditInternal(
                uid = uid,
                action = "AUTH_PROVIDER_CONFIG",
                module = "IDENTITY",
                targetRef = providerType.name,
                summary = "Configured phone auth provider=${providerType.name}, smsEnabled=$smsOtpEnabled"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun claimPhoneLinkDocInternal(
        uid: String,
        norm: PhoneNormalizationResult,
        linkedVia: String,
        previousHash: String?
    ) {
        if (!previousHash.isNullOrBlank() && previousHash != norm.phoneHash && previousHash.length == 64) {
            runCatching { db.collection("phone_links").document(previousHash).delete().await() }
        }
        val ref = db.collection("phone_links").document(norm.phoneHash)
        val snap = ref.get().await()
        if (!snap.exists()) {
            ref.set(
                mapOf(
                    "phoneHash" to norm.phoneHash,
                    "ownerUid" to uid,
                    "phoneMasked" to norm.masked,
                    "countryCode" to norm.countryDialCode,
                    "linkedVia" to linkedVia,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else if (snap.getString("ownerUid") == uid) {
            ref.update(
                mapOf(
                    "phoneMasked" to norm.masked,
                    "countryCode" to norm.countryDialCode,
                    "linkedVia" to linkedVia,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            throw IllegalStateException("This phone number is already linked to another account.")
        }
    }

    suspend fun updateProfileSettings(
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
        notifyWorkflow: Boolean = true,
        retentionDays: Long,
        sessionTimeoutMinutes: Long,
        notifyMaintenance: Boolean = true,
        autoBackupEnabled: Boolean = false,
        autoReportReminderEnabled: Boolean = true,
        storageSoftLimitMb: Long = 250L,
        notifyCertificates: Boolean = true
    ): Result<Unit> {
        if (isLocalMode()) {
            return runCatching {
                localDelegate!!.updateProfileSettings(
                    uid = requireUserId(),
                    displayName = displayName,
                    workspaceName = workspaceName,
                    workspaceLabel = workspaceLabel,
                    role = role,
                    language = language,
                    themeMode = themeMode,
                    openingBalancePaisa = openingBalancePaisa,
                    mfaEnabled = mfaEnabled,
                    notifyTasks = notifyTasks,
                    notifyDeadlines = notifyDeadlines,
                    notifyBackup = notifyBackup,
                    notifySync = notifySync,
                    notifyDocs = notifyDocs,
                    notifyWorkflow = notifyWorkflow,
                    retentionDays = retentionDays,
                    sessionTimeoutMinutes = sessionTimeoutMinutes,
                    notifyMaintenance = notifyMaintenance,
                    autoBackupEnabled = autoBackupEnabled,
                    autoReportReminderEnabled = autoReportReminderEnabled,
                    storageSoftLimitMb = storageSoftLimitMb,
                    notifyCertificates = notifyCertificates
                ).getOrThrow()
            }
        }
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            require(displayName.trim().isNotEmpty()) { "Display name is required" }
            require(workspaceName.trim().isNotEmpty()) { "Workspace name is required" }
            val ref = userDoc(uid)
            docPath = ref.path
            val previousRole = runCatching {
                ref.get().await().getString("role")
            }.getOrNull()
            ref.update(
                mapOf(
                    "displayName" to displayName.trim().take(80),
                    "workspaceName" to workspaceName.trim().take(100),
                    "workspaceLabel" to workspaceLabel.trim().ifBlank { "Primary Workspace" }.take(80),
                    "role" to role.name,
                    "language" to language.code,
                    "themeMode" to themeMode.name,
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
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAuditInternal(
                uid = uid,
                action = if (previousRole != null && previousRole != role.name) "ROLE_CHANGE" else "UPDATE",
                module = "SETTINGS",
                targetRef = uid,
                summary = "Updated workspace settings (role=${role.name}, lang=${language.code})",
                previousVersionRef = previousRole ?: "",
                newVersionRef = role.name
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveNote(note: NoteRecord): Result<String> {
        if (isLocalMode()) return runCatching { localDelegate!!.saveNote(requireUserId(), note).getOrThrow() }
        var docPath = "users/unknown/notes"
        return try {
            val uid = requireUserId()
            require(note.title.trim().isNotEmpty()) { "Note title cannot be empty" }
            val collection = userDoc(uid).collection("notes")
            val docRef = if (note.id.isBlank()) collection.document() else collection.document(note.id)
            docPath = docRef.path
            if (note.id.isBlank()) {
                docRef.set(note.toCreateMap(uid)).await()
                logAuditInternal(uid, "CREATE", "NOTEBOOK", docRef.id, "Created note: ${note.title.take(80)}")
            } else {
                docRef.update(note.toUpdateMap()).await()
                logAuditInternal(uid, "UPDATE", "NOTEBOOK", docRef.id, "Updated note: ${note.title.take(80)}")
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> =
        deleteDoc("notes", noteId, "NOTEBOOK")

    suspend fun saveMeeting(meeting: MeetingRecord): Result<String> {
        if (isLocalMode()) return runCatching { localDelegate!!.saveMeeting(requireUserId(), meeting).getOrThrow() }
        var docPath = "users/unknown/meetings"
        return try {
            val uid = requireUserId()
            require(meeting.title.trim().isNotEmpty()) { "Meeting title is required" }
            require(meeting.refNumber.trim().isNotEmpty()) { "Reference number is required" }
            require(meeting.meetingDate.trim().isNotEmpty()) { "Meeting date is required" }
            val collection = userDoc(uid).collection("meetings")
            val docRef = if (meeting.id.isBlank()) collection.document() else collection.document(meeting.id)
            docPath = docRef.path
            if (meeting.id.isBlank()) {
                docRef.set(meeting.toCreateMap(uid)).await()
                logAuditInternal(uid, "CREATE", "MEETING", meeting.refNumber, "Recorded meeting: ${meeting.title.take(80)}")
            } else {
                docRef.update(meeting.toUpdateMap()).await()
                logAuditInternal(uid, "UPDATE", "MEETING", meeting.refNumber, "Updated meeting: ${meeting.title.take(80)}")
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMeeting(meetingId: String): Result<Unit> =
        deleteDoc("meetings", meetingId, "MEETING")

    suspend fun saveActivity(activity: ActivityRecord): Result<String> {
        if (isLocalMode()) return runCatching { localDelegate!!.saveActivity(requireUserId(), activity).getOrThrow() }
        var docPath = "users/unknown/activities"
        return try {
            val uid = requireUserId()
            require(activity.title.trim().isNotEmpty()) { "Activity title is required" }
            require(activity.activityDate.trim().isNotEmpty()) { "Activity date is required" }
            val collection = userDoc(uid).collection("activities")
            val docRef = if (activity.id.isBlank()) collection.document() else collection.document(activity.id)
            docPath = docRef.path
            if (activity.id.isBlank()) {
                docRef.set(activity.toCreateMap(uid)).await()
                logAuditInternal(uid, "CREATE", "ACTIVITY", docRef.id, "Created activity: ${activity.title.take(80)}")
            } else {
                docRef.update(activity.toUpdateMap()).await()
                logAuditInternal(uid, "UPDATE", "ACTIVITY", docRef.id, "Updated activity: ${activity.title.take(80)}")
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteActivity(activityId: String): Result<Unit> =
        deleteDoc("activities", activityId, "ACTIVITY")

    suspend fun addTransaction(tx: FinancialTransaction): Result<String> {
        if (isLocalMode()) return runCatching { localDelegate!!.addTransaction(requireUserId(), tx).getOrThrow() }
        var docPath = "users/unknown/financial_transactions"
        return try {
            val uid = requireUserId()
            require(tx.reference.trim().isNotEmpty()) { "Transaction reference is required" }
            require(tx.amountPaisa > 0L) { "Amount must be greater than zero" }
            require(tx.txDate.trim().isNotEmpty()) { "Transaction date is required" }
            val docRef = userDoc(uid).collection("financial_transactions").document()
            docPath = docRef.path
            docRef.set(tx.toCreateMap(uid)).await()
            logAuditInternal(
                uid,
                "CREATE",
                "FINANCE",
                tx.reference,
                "Recorded ${tx.txType} BDT ${tx.amountPaisa / 100.0} (${tx.category})"
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTransactionAudited(
        txId: String,
        newDescription: String,
        correctionNote: String,
        currentRevisionCount: Long
    ): Result<Unit> {
        if (isLocalMode()) {
            return runCatching {
                localDelegate!!.updateTransactionAudited(
                    requireUserId(), txId, newDescription, correctionNote, currentRevisionCount
                ).getOrThrow()
            }
        }
        var docPath = "users/unknown/financial_transactions/$txId"
        return try {
            val uid = requireUserId()
            require(txId.isNotBlank()) { "Transaction ID is required" }
            require(correctionNote.trim().isNotEmpty()) { "Correction reason is required for audit trail" }
            val docRef = userDoc(uid).collection("financial_transactions").document(txId)
            docPath = docRef.path
            val nextRevision = db.runTransaction { txn ->
                val snap = txn.get(docRef)
                val serverRev = snap.getLong("revisionCount") ?: currentRevisionCount
                val updatedRev = serverRev + 1L
                txn.update(
                    docRef,
                    mapOf(
                        "description" to newDescription.take(1000),
                        "correctionNote" to correctionNote.trim().take(500),
                        "revisionCount" to updatedRev,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                updatedRev
            }.await()
            logAuditInternal(
                uid = uid,
                action = "CORRECTION",
                module = "FINANCE",
                targetRef = txId,
                summary = "Atomic financial correction: ${correctionNote.take(120)}",
                previousVersionRef = "$txId@rev_${(nextRevision - 1L).coerceAtLeast(0L)}",
                newVersionRef = "$txId@rev_$nextRevision"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveDecision(decision: DecisionTask): Result<String> {
        if (isLocalMode()) return runCatching { localDelegate!!.saveDecision(requireUserId(), decision).getOrThrow() }
        var docPath = "users/unknown/decisions"
        return try {
            val uid = requireUserId()
            require(decision.title.trim().isNotEmpty()) { "Title is required" }
            require(decision.refNumber.trim().isNotEmpty()) { "Reference number is required" }
            val collection = userDoc(uid).collection("decisions")
            val docRef = if (decision.id.isBlank()) collection.document() else collection.document(decision.id)
            docPath = docRef.path
            if (decision.id.isBlank()) {
                docRef.set(decision.toCreateMap(uid)).await()
                logAuditInternal(uid, "CREATE", "DECISION", decision.refNumber, "Created ${decision.itemType}: ${decision.title.take(80)}")
            } else {
                docRef.update(decision.toUpdateMap()).await()
                logAuditInternal(uid, "UPDATE", "DECISION", decision.refNumber, "Updated ${decision.itemType}: ${decision.status}")
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDecision(decisionId: String): Result<Unit> =
        deleteDoc("decisions", decisionId, "DECISION")

    suspend fun saveDocument(
        doc: ArchiveDocument,
        revisionNote: String = ""
    ): Result<String> {
        if (isLocalMode()) return runCatching { localDelegate!!.saveDocument(requireUserId(), doc, revisionNote).getOrThrow() }
        var docPath = "users/unknown/documents"
        return try {
            val uid = requireUserId()
            require(doc.title.trim().isNotEmpty()) { "Document title is required" }
            require(doc.refNumber.trim().isNotEmpty()) { "Document reference is required" }
            require(doc.fileSizeBytes <= 26_214_400L) { "File exceeds 25 MB limit" }
            val collection = userDoc(uid).collection("documents")
            val docRef = if (doc.id.isBlank()) collection.document() else collection.document(doc.id)
            docPath = docRef.path
            val nowTime = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date())
            val noteClean = revisionNote.trim()

            if (doc.id.isBlank()) {
                val financialCat = doc.isFinancialLocked ||
                    doc.category.contains("Financial", ignoreCase = true) ||
                    doc.category.contains("আর্থিক")
                val v1Snapshot = Phase6VerificationUtils.buildVersionSnapshot(
                    doc.copy(versionNumber = 1L),
                    noteClean.ifBlank { "Initial upload v1" }
                )
                val stamped = doc.copy(
                    versionNumber = 1L,
                    isFinancialLocked = financialCat,
                    documentVersions = if (doc.documentVersions.isNotEmpty()) doc.documentVersions else listOf(v1Snapshot.toFirestoreMap()),
                    revisionHistory = (doc.revisionHistory + "$nowTime • Uploaded v1 (${doc.fileType})").takeLast(50)
                )
                docRef.set(stamped.toCreateMap(uid)).await()
                logAuditInternal(
                    uid = uid,
                    action = "UPLOAD",
                    module = "DOCUMENT_CENTER",
                    targetRef = doc.refNumber,
                    summary = "Uploaded ${doc.fileType}: ${doc.title.take(80)}",
                    newVersionRef = "${docRef.id}@v1"
                )
                addNotificationRespectingPrefs(
                    uid = uid,
                    title = "Document Added: ${doc.refNumber}",
                    body = "${doc.title.take(120)} (${doc.category})",
                    category = NotificationCategory.DOCUMENT
                )
            } else {
                val existingSnap = docRef.get().await()
                val existing = existingSnap.toObject(ArchiveDocument::class.java)
                if (existing != null && Phase6VerificationUtils.isCorrectionReasonRequired(existing)) {
                    require(noteClean.isNotEmpty()) {
                        "Correction reason is required when modifying an approved or financial document."
                    }
                }
                val prevVer = (existing?.versionNumber ?: doc.versionNumber).coerceAtLeast(1L)
                val nextVer = (prevVer + 1L).coerceAtMost(1000L)
                val prevVersions = existing?.documentVersions ?: doc.documentVersions
                val existingHistory = existing?.revisionHistory ?: doc.revisionHistory
                val updatedDoc = doc.copy(
                    versionNumber = nextVer,
                    previousVersionRef = "${docRef.id}@v$prevVer",
                    isFinancialLocked = existing?.isFinancialLocked == true ||
                        doc.isFinancialLocked ||
                        doc.category.contains("Financial", ignoreCase = true) ||
                        doc.category.contains("আর্থিক")
                )
                val snapshot = Phase6VerificationUtils.buildVersionSnapshot(
                    updatedDoc,
                    noteClean.ifBlank { "Metadata/version update v$nextVer" }
                )
                val stamped = updatedDoc.copy(
                    documentVersions = (prevVersions + snapshot.toFirestoreMap()).takeLast(25),
                    revisionHistory = (existingHistory + "$nowTime • v$nextVer: ${noteClean.ifBlank { "Updated" }}").takeLast(50)
                )
                docRef.update(stamped.toUpdateMap()).await()
                if (stamped.verificationCode.isNotBlank() && stamped.approvalStatus == "APPROVED") {
                    syncExistingVerificationReceipt(uid, docRef.id, stamped)
                }
                logAuditInternal(
                    uid = uid,
                    action = "UPDATE",
                    module = "DOCUMENT_CENTER",
                    targetRef = stamped.refNumber,
                    summary = noteClean.ifBlank { "Updated document v$nextVer: ${stamped.title.take(60)}" },
                    previousVersionRef = "${docRef.id}@v$prevVer",
                    newVersionRef = "${docRef.id}@v$nextVer"
                )
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun syncExistingVerificationReceipt(
        uid: String,
        docId: String,
        doc: ArchiveDocument
    ) {
        val code = doc.verificationCode.trim()
        if (code.length < 8) return
        val verRef = db.collection("public_verifications").document(code)
        val snap = runCatching { verRef.get().await() }.getOrNull()
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        val approver = doc.approvedByLabel.ifBlank { auth.currentUser?.email ?: "Workspace Administrator" }
        if (snap != null && snap.exists()) {
            runCatching {
                verRef.update(
                    mapOf(
                        "publicTitle" to doc.title.trim().take(160),
                        "docVersion" to "v${doc.versionNumber}",
                        "approvalStatus" to if (doc.approvalStatus == "APPROVED") "APPROVED" else "REVOKED",
                        "issueDateLabel" to doc.approvedAtLabel.ifBlank { today }.take(40),
                        "sha256Hash" to doc.contentHash.take(128),
                        "approvingAccountLabel" to approver.take(120),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } else {
            val receipt = DocumentVerificationReceipt(
                verificationCode = code,
                documentId = docId,
                ownerUid = uid,
                publicTitle = doc.title.trim().take(160),
                docVersion = "v${doc.versionNumber}",
                approvalStatus = "APPROVED",
                issueDateLabel = doc.approvedAtLabel.ifBlank { today },
                sha256Hash = doc.contentHash,
                approvingAccountLabel = approver
            )
            runCatching { verRef.set(receipt.toCreateMap(uid)).await() }
        }
    }

    suspend fun restoreDocumentVersion(
        doc: ArchiveDocument,
        targetVersion: DocumentVersionRecord,
        reason: String
    ): Result<String> {
        val cleanReason = reason.trim()
        if (cleanReason.isEmpty()) {
            return Result.failure(IllegalArgumentException("Revision reason is required to restore an earlier version."))
        }
        val restored = doc.copy(
            title = targetVersion.title.ifBlank { doc.title },
            refNumber = targetVersion.refNumber.ifBlank { doc.refNumber },
            category = targetVersion.category.ifBlank { doc.category },
            contentHash = targetVersion.contentHash.ifBlank { doc.contentHash }
        )
        return saveDocument(
            doc = restored,
            revisionNote = "Restored from v${targetVersion.versionNumber}: $cleanReason"
        )
    }

    suspend fun approveAndVerifyDocument(
        doc: ArchiveDocument,
        approverLabel: String
    ): Result<DocumentVerificationReceipt> {
        if (isLocalMode()) return runCatching { localDelegate!!.approveAndVerifyDocument(requireUserId(), doc, approverLabel).getOrThrow() }
        var docPath = "users/unknown/documents/${doc.id}"
        return try {
            val uid = requireUserId()
            require(doc.id.isNotBlank()) { "Save document before approving" }
            val code = doc.verificationCode.trim().takeIf { it.length >= 8 }
                ?: Phase6VerificationUtils.generateVerificationCode()
            val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
            val nowTime = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date())
            val cleanApprover = approverLabel.trim().ifBlank { auth.currentUser?.email ?: "Administrator" }.take(120)
            val nextVer = (doc.versionNumber.coerceAtLeast(1L) + 1L).coerceAtMost(1000L)
            val updatedDoc = doc.copy(
                approvalStatus = "APPROVED",
                verificationCode = code,
                approvedByLabel = cleanApprover,
                approvedAtLabel = today,
                versionNumber = nextVer,
                previousVersionRef = "${doc.id}@v${doc.versionNumber}",
                archived = false
            )
            val snapshot = Phase6VerificationUtils.buildVersionSnapshot(updatedDoc, "Approved & issued verification code $code")
            val stamped = updatedDoc.copy(
                documentVersions = (doc.documentVersions + snapshot.toFirestoreMap()).takeLast(25),
                revisionHistory = (doc.revisionHistory + "$nowTime • Approved v$nextVer [$code]").takeLast(50)
            )
            val docRef = userDoc(uid).collection("documents").document(doc.id)
            docPath = docRef.path
            docRef.update(stamped.toUpdateMap()).await()

            val receipt = DocumentVerificationReceipt(
                id = code,
                verificationCode = code,
                documentId = doc.id,
                ownerUid = uid,
                publicTitle = stamped.title.trim().take(160),
                docVersion = "v$nextVer",
                approvalStatus = "APPROVED",
                issueDateLabel = today,
                sha256Hash = stamped.contentHash,
                approvingAccountLabel = cleanApprover
            )
            val verRef = db.collection("public_verifications").document(code)
            val verSnap = verRef.get().await()
            if (verSnap.exists()) {
                verRef.update(
                    mapOf(
                        "publicTitle" to receipt.publicTitle,
                        "docVersion" to receipt.docVersion,
                        "approvalStatus" to "APPROVED",
                        "issueDateLabel" to receipt.issueDateLabel,
                        "sha256Hash" to receipt.sha256Hash,
                        "approvingAccountLabel" to receipt.approvingAccountLabel,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                verRef.set(receipt.toCreateMap(uid)).await()
            }

            logAuditInternal(
                uid = uid,
                action = "APPROVE_VERIFY",
                module = "DOCUMENT_VERIFICATION",
                targetRef = code,
                summary = "Approved document ${stamped.refNumber} and published QR receipt $code",
                previousVersionRef = "${doc.id}@v${doc.versionNumber}",
                newVersionRef = "${doc.id}@v$nextVer"
            )
            addNotificationRespectingPrefs(
                uid = uid,
                title = "Document Approved: ${stamped.refNumber}",
                body = "Verification code $code issued (v$nextVer).",
                category = NotificationCategory.DOCUMENT
            )
            Result.success(receipt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun revokeDocumentVerification(
        doc: ArchiveDocument,
        reason: String
    ): Result<Unit> {
        if (isLocalMode()) return runCatching { localDelegate!!.revokeDocumentVerification(requireUserId(), doc, reason).getOrThrow() }
        var docPath = "users/unknown/documents/${doc.id}"
        return try {
            val uid = requireUserId()
            val cleanReason = reason.trim()
            require(cleanReason.isNotEmpty()) { "Revocation reason is required" }
            require(doc.id.isNotBlank()) { "Document ID required" }
            val nowTime = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date())
            val updatedDoc = doc.copy(
                approvalStatus = "DRAFT",
                revisionHistory = (doc.revisionHistory + "$nowTime • Verification revoked: $cleanReason").takeLast(50)
            )
            val docRef = userDoc(uid).collection("documents").document(doc.id)
            docPath = docRef.path
            docRef.update(updatedDoc.toUpdateMap()).await()
            if (doc.verificationCode.trim().length >= 8) {
                val verRef = db.collection("public_verifications").document(doc.verificationCode.trim())
                val snap = verRef.get().await()
                if (snap.exists()) {
                    verRef.update(
                        mapOf(
                            "approvalStatus" to "REVOKED",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            logAuditInternal(
                uid = uid,
                action = "REVOKE_VERIFICATION",
                module = "DOCUMENT_VERIFICATION",
                targetRef = doc.verificationCode.ifBlank { doc.refNumber },
                summary = "Revoked verification receipt: $cleanReason"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun lookupPublicVerification(code: String): Result<DocumentVerificationReceipt?> {
        val clean = code.trim()
        if (clean.length < 8) return Result.success(null)
        if (isLocalMode()) {
            val localHit = localDelegate!!.lookupPublicVerification(requireUserId(), clean).getOrNull()
            if (localHit != null) return Result.success(localHit)
            if (auth.currentUser == null) return Result.success(null)
        }
        val path = "public_verifications/$clean"
        return try {
            val snap = db.collection("public_verifications").document(clean).get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                Result.success(snap.toObject(DocumentVerificationReceipt::class.java))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun deleteArchiveDocument(docId: String): Result<Unit> =
        deleteDoc("documents", docId, "ARCHIVE")

    suspend fun saveWorkspaceMember(member: WorkspaceMember): Result<Unit> {
        if (isLocalMode()) return runCatching { localDelegate!!.saveWorkspaceMember(requireUserId(), member).getOrThrow() }
        var docPath = "users/unknown/workspace_members"
        return try {
            val uid = requireUserId()
            require(member.memberName.trim().isNotEmpty()) { "Member name required" }
            require(member.memberEmail.contains("@")) { "Valid email required" }
            val collection = userDoc(uid).collection("workspace_members")
            val docRef = if (member.id.isBlank()) collection.document() else collection.document(member.id)
            docPath = docRef.path
            if (member.id.isBlank()) {
                docRef.set(member.toCreateMap(uid)).await()
            } else {
                docRef.update(
                    mapOf(
                        "memberName" to member.memberName.trim().take(80),
                        "role" to UserRole.fromRaw(member.role).name,
                        "active" to member.active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            logAuditInternal(uid, "PERMISSION", "ACCESS", member.memberEmail, "Set role ${member.role}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkspaceMember(memberId: String): Result<Unit> =
        deleteDoc("workspace_members", memberId, "ACCESS")

    suspend fun saveNotebookDesign(design: NotebookDesignConfig): Result<String> {
        if (isLocalMode()) return runCatching { localDelegate!!.saveNotebookDesign(requireUserId(), design).getOrThrow() }
        var docPath = "users/unknown/notebook_designs"
        return try {
            val uid = requireUserId()
            require(design.coverTitle.trim().isNotEmpty()) { "Cover title is required" }
            val collection = userDoc(uid).collection("notebook_designs")
            val docRef = if (design.id.isBlank()) collection.document() else collection.document(design.id)
            docPath = docRef.path
            if (design.id.isBlank()) {
                docRef.set(design.toCreateMap(uid)).await()
                logAuditInternal(uid, "CREATE", "DESIGN_CENTER", docRef.id, "Saved notebook design: ${design.coverTitle.take(60)}")
            } else {
                docRef.update(design.toUpdateMap()).await()
                logAuditInternal(uid, "UPDATE", "DESIGN_CENTER", docRef.id, "Updated notebook design: ${design.coverTitle.take(60)}")
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNotebookDesign(designId: String): Result<Unit> =
        deleteDoc("notebook_designs", designId, "DESIGN_CENTER")

    suspend fun saveRegisterTemplate(template: CustomRegisterTemplate): Result<String> {
        if (isLocalMode()) return runCatching { localDelegate!!.saveRegisterTemplate(requireUserId(), template).getOrThrow() }
        var docPath = "users/unknown/register_templates"
        return try {
            val uid = requireUserId()
            require(template.name.trim().isNotEmpty()) { "Template name is required" }
            val collection = userDoc(uid).collection("register_templates")
            val docRef = if (template.id.isBlank()) collection.document() else collection.document(template.id)
            docPath = docRef.path
            if (template.id.isBlank()) {
                docRef.set(template.toCreateMap(uid)).await()
                logAuditInternal(uid, "CREATE", "TEMPLATE_LIBRARY", docRef.id, "Saved custom template: ${template.name.take(60)}")
            } else {
                docRef.update(template.toUpdateMap()).await()
                logAuditInternal(uid, "UPDATE", "TEMPLATE_LIBRARY", docRef.id, "Updated custom template: ${template.name.take(60)}")
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRegisterTemplate(templateId: String): Result<Unit> =
        deleteDoc("register_templates", templateId, "TEMPLATE_LIBRARY")

    suspend fun saveAdminWorkspace(workspace: AdminWorkspace): Result<String> {
        if (isLocalMode()) return runCatching { localDelegate!!.saveAdminWorkspace(requireUserId(), workspace).getOrThrow() }
        var docPath = "users/unknown/admin_workspaces"
        return try {
            val uid = requireUserId()
            require(workspace.name.trim().isNotEmpty()) { "Workspace name is required" }
            val collection = userDoc(uid).collection("admin_workspaces")
            val docRef = if (workspace.id.isBlank()) collection.document() else collection.document(workspace.id)
            docPath = docRef.path
            if (workspace.id.isBlank()) {
                docRef.set(workspace.toCreateMap(uid)).await()
                logAuditInternal(uid, "CREATE", "ADMIN_WORKSPACE", docRef.id, "Created workspace: ${workspace.name.take(80)} (${workspace.level})")
            } else {
                docRef.update(workspace.toUpdateMap()).await()
                logAuditInternal(uid, "UPDATE", "ADMIN_WORKSPACE", docRef.id, "Updated workspace: ${workspace.name.take(80)} (${workspace.level})")
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAdminWorkspace(workspaceId: String): Result<Unit> =
        deleteDoc("admin_workspaces", workspaceId, "ADMIN_WORKSPACE")

    suspend fun saveColumnTemplate(template: ColumnTemplate): Result<String> {
        if (isLocalMode()) return runCatching { localDelegate!!.saveColumnTemplate(requireUserId(), template).getOrThrow() }
        var docPath = "users/unknown/column_templates"
        return try {
            val uid = requireUserId()
            require(template.name.trim().isNotEmpty()) { "Column template name is required" }
            val collection = userDoc(uid).collection("column_templates")
            val docRef = if (template.id.isBlank()) collection.document() else collection.document(template.id)
            docPath = docRef.path
            if (template.id.isBlank()) {
                docRef.set(template.toCreateMap(uid)).await()
                logAuditInternal(uid, "CREATE", "COLUMN_ENGINE", docRef.id, "Created column template: ${template.name.take(80)}")
            } else {
                docRef.update(template.toUpdateMap()).await()
                logAuditInternal(uid, "UPDATE", "COLUMN_ENGINE", docRef.id, "Updated column template: ${template.name.take(80)}")
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteColumnTemplate(templateId: String): Result<Unit> =
        deleteDoc("column_templates", templateId, "COLUMN_ENGINE")

    suspend fun saveAdminReport(report: AdminReport): Result<String> {
        if (isLocalMode()) return runCatching { localDelegate!!.saveAdminReport(requireUserId(), report).getOrThrow() }
        var docPath = "users/unknown/admin_reports"
        return try {
            val uid = requireUserId()
            require(report.title.trim().isNotEmpty()) { "Report title is required" }
            require(report.refNumber.trim().isNotEmpty()) { "Report reference is required" }
            val collection = userDoc(uid).collection("admin_reports")
            val docRef = if (report.id.isBlank()) collection.document() else collection.document(report.id)
            docPath = docRef.path
            val today = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date())
            val stamped = if (report.id.isBlank() && report.revisionHistory.isEmpty()) {
                report.copy(revisionHistory = listOf("$today • Created (${report.statusEnum().labelEn})"))
            } else {
                report.copy(revisionHistory = (report.revisionHistory + "$today • Draft/Record saved").takeLast(50))
            }
            if (report.id.isBlank()) {
                docRef.set(stamped.toCreateMap(uid)).await()
                logAuditInternal(uid, "CREATE", "ADMIN_REPORT", report.refNumber, "Created ${report.periodType} report: ${report.title.take(80)}")
            } else {
                docRef.update(stamped.toUpdateMap()).await()
                logAuditInternal(uid, "UPDATE", "ADMIN_REPORT", report.refNumber, "Saved ${report.status} changes for: ${report.title.take(80)}")
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun transitionAdminReportStatus(
        report: AdminReport,
        targetStatus: ReportWorkflowStatus,
        reviewerComments: String,
        actorRole: UserRole
    ): Result<String> {
        if (isLocalMode()) {
            return localDelegate!!.transitionAdminReportStatus(
                requireUserId(), report, targetStatus, reviewerComments, actorRole
            )
        }
        var docPath = "users/unknown/admin_reports"
        return try {
            val uid = requireUserId()
            val fromStatus = report.statusEnum()
            if (!Phase5Calculations.isValidWorkflowTransition(fromStatus, targetStatus, actorRole)) {
                return Result.failure(
                    IllegalStateException(
                        "Workflow transition ${fromStatus.name} -> ${targetStatus.name} is not permitted for role ${actorRole.name}"
                    )
                )
            }
            val commentNote = reviewerComments.trim()
            if (targetStatus == ReportWorkflowStatus.RETURNED_FOR_CORRECTION && commentNote.isEmpty()) {
                return Result.failure(
                    IllegalArgumentException("Correction reason/comment is required when returning a report for correction.")
                )
            }
            if (targetStatus == ReportWorkflowStatus.SUBMITTED && !report.isRevision && report.periodLabel.isNotBlank()) {
                val existingSamePeriod = userDoc(uid).collection("admin_reports")
                    .whereEqualTo("periodLabel", report.periodLabel.trim())
                    .limit(30)
                    .get()
                    .await()
                    .toObjects(AdminReport::class.java)
                val conflict = ReportCalculations.hasDuplicatePeriodSubmission(existingSamePeriod, report)
                if (conflict != null) {
                    return Result.failure(
                        IllegalStateException(
                            "Duplicate submission blocked for period ${report.periodLabel} (${conflict.refNumber}). Enable 'Authorized Revision' to submit a revision."
                        )
                    )
                }
            }
            val nowDate = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
            val nowTime = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date())
            val actorEmail = (auth.currentUser?.email ?: "").take(80)
            val entry = buildString {
                append("$nowTime • ${fromStatus.name} -> ${targetStatus.name}")
                if (actorEmail.isNotBlank()) append(" [$actorEmail]")
                if (report.isRevision && targetStatus == ReportWorkflowStatus.SUBMITTED) {
                    append(" [Authorized Revision]")
                }
                if (commentNote.isNotEmpty()) append(" ($commentNote)")
            }
            val updated = report.copy(
                status = targetStatus.name,
                reviewerComments = if (commentNote.isNotEmpty()) commentNote else report.reviewerComments,
                submittedDateLabel = if (targetStatus == ReportWorkflowStatus.SUBMITTED) nowDate else report.submittedDateLabel,
                reviewedDateLabel = if (targetStatus in setOf(
                        ReportWorkflowStatus.UNDER_REVIEW,
                        ReportWorkflowStatus.APPROVED,
                        ReportWorkflowStatus.RETURNED_FOR_CORRECTION
                    )
                ) nowDate else report.reviewedDateLabel,
                revisionHistory = (report.revisionHistory + entry).takeLast(50)
            )
            val collection = userDoc(uid).collection("admin_reports")
            val docRef = if (updated.id.isBlank()) collection.document() else collection.document(updated.id)
            docPath = docRef.path
            if (updated.id.isBlank()) {
                docRef.set(updated.toCreateMap(uid)).await()
            } else {
                docRef.update(updated.toUpdateMap()).await()
            }
            logAuditInternal(
                uid = uid,
                action = targetStatus.name,
                module = "REPORT_WORKFLOW",
                targetRef = updated.refNumber,
                summary = "Report ${updated.title.take(60)} transitioned ${fromStatus.name} -> ${targetStatus.name}",
                previousVersionRef = "${updated.refNumber}@${fromStatus.name}",
                newVersionRef = "${updated.refNumber}@${targetStatus.name}"
            )
            addNotificationRespectingPrefs(
                uid = uid,
                title = "Report ${targetStatus.labelEn}: ${updated.refNumber}",
                body = if (commentNote.isNotEmpty()) commentNote else "${updated.title} (${updated.periodLabel})",
                category = NotificationCategory.WORKFLOW
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addAdminReportReviewComment(
        report: AdminReport,
        comment: String,
        actorRole: UserRole
    ): Result<Unit> {
        if (isLocalMode()) {
            return runCatching {
                localDelegate!!.addAdminReportReviewComment(requireUserId(), report, comment, actorRole).getOrThrow()
            }
        }
        var docPath = "users/unknown/admin_reports"
        return try {
            val uid = requireUserId()
            require(actorRole.canEdit()) {
                "Viewers cannot add workflow comments"
            }
            val cleanComment = comment.trim()
            require(cleanComment.isNotEmpty()) { "Comment cannot be empty" }
            require(report.id.isNotBlank()) { "Save report draft before commenting" }
            val nowTime = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date())
            val actor = (auth.currentUser?.email ?: actorRole.name).take(60)
            val entry = "$nowTime • Comment [$actor]: $cleanComment"
            val updated = report.copy(
                reviewerComments = cleanComment,
                revisionHistory = (report.revisionHistory + entry).takeLast(50)
            )
            val docRef = userDoc(uid).collection("admin_reports").document(report.id)
            docPath = docRef.path
            docRef.update(updated.toUpdateMap()).await()
            logAuditInternal(
                uid = uid,
                action = "REVIEW_COMMENT",
                module = "REPORT_WORKFLOW",
                targetRef = report.refNumber,
                summary = "Workflow comment added on ${report.refNumber}: ${cleanComment.take(120)}",
                previousVersionRef = "${report.refNumber}@${report.status}",
                newVersionRef = "${report.refNumber}@comment"
            )
            addNotificationRespectingPrefs(
                uid = uid,
                title = "Workflow Comment: ${report.refNumber}",
                body = cleanComment.take(220),
                category = NotificationCategory.WORKFLOW
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAdminReport(reportId: String): Result<Unit> =
        deleteDoc("admin_reports", reportId, "ADMIN_REPORT")

    suspend fun saveCustomRegister(schema: CustomRegisterSchema): Result<String> {
        if (isLocalMode()) return runCatching { localDelegate!!.saveCustomRegister(requireUserId(), schema).getOrThrow() }
        var docPath = "users/unknown/custom_registers"
        return try {
            val uid = requireUserId()
            require(schema.name.trim().isNotEmpty()) { "Register name is required" }
            val collection = userDoc(uid).collection("custom_registers")
            val docRef = if (schema.id.isBlank()) collection.document() else collection.document(schema.id)
            docPath = docRef.path
            if (schema.id.isBlank()) {
                docRef.set(schema.toCreateMap(uid)).await()
                logAuditInternal(uid, "CREATE", "REGISTER_BUILDER", docRef.id, "Created register: ${schema.name.take(80)}")
            } else {
                docRef.update(schema.toUpdateMap()).await()
                logAuditInternal(uid, "UPDATE", "REGISTER_BUILDER", docRef.id, "Updated register: ${schema.name.take(80)}")
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomRegister(registerId: String): Result<Unit> =
        deleteDoc("custom_registers", registerId, "REGISTER_BUILDER")

    suspend fun saveReportDesign(design: CustomReportDesign): Result<String> {
        if (isLocalMode()) return runCatching { localDelegate!!.saveReportDesign(requireUserId(), design).getOrThrow() }
        var docPath = "users/unknown/report_designs"
        return try {
            val uid = requireUserId()
            require(design.title.trim().isNotEmpty()) { "Report design title is required" }
            val collection = userDoc(uid).collection("report_designs")
            val docRef = if (design.id.isBlank()) collection.document() else collection.document(design.id)
            docPath = docRef.path
            if (design.id.isBlank()) {
                docRef.set(design.toCreateMap(uid)).await()
                logAuditInternal(uid, "CREATE", "REPORT_DESIGNER", docRef.id, "Created design: ${design.title.take(80)}")
            } else {
                docRef.update(design.toUpdateMap()).await()
                logAuditInternal(uid, "UPDATE", "REPORT_DESIGNER", docRef.id, "Updated design: ${design.title.take(80)}")
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteReportDesign(designId: String): Result<Unit> =
        deleteDoc("report_designs", designId, "REPORT_DESIGNER")

    suspend fun saveLibraryBook(book: LibraryBookRecord): Result<String> {
        if (isLocalMode()) return runCatching { localDelegate!!.saveLibraryBook(requireUserId(), book).getOrThrow() }
        var docPath = "users/unknown/library_books"
        return try {
            val uid = requireUserId()
            val (valid, errMsg) = LibraryInventoryEngine.validateBookCounts(book)
            require(valid) { errMsg }
            val collection = userDoc(uid).collection("library_books")
            val docRef = if (book.id.isBlank()) collection.document() else collection.document(book.id)
            docPath = docRef.path
            if (book.id.isBlank()) {
                docRef.set(book.toCreateMap(uid)).await()
                logAuditInternal(uid, "CREATE", "LIBRARY", book.refCode, "Added library book: ${book.title.take(70)}")
            } else {
                docRef.update(book.toUpdateMap()).await()
                logAuditInternal(uid, "UPDATE", "LIBRARY", book.refCode, "Updated library book: ${book.title.take(70)}")
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLibraryBook(bookId: String): Result<Unit> =
        deleteDoc("library_books", bookId, "LIBRARY")

    // =========================================================================
    // PHASE 17 — AI ASSISTANT & SMART CERTIFICATE MANAGEMENT
    // =========================================================================

    suspend fun saveAiAssistantSession(session: AiAssistantSession): Result<String> {
        if (isLocalMode()) return runCatching { localDelegate!!.saveAiAssistantSession(requireUserId(), session).getOrThrow() }
        var docPath = "users/unknown/ai_assistant_sessions"
        return try {
            val uid = requireUserId()
            require(session.privacyConsentAccepted) { "Explicit privacy consent is required before saving or using AI Assistant." }
            val collection = userDoc(uid).collection("ai_assistant_sessions")
            val docRef = if (session.id.isBlank()) collection.document() else collection.document(session.id)
            docPath = docRef.path
            if (session.id.isBlank()) {
                docRef.set(session.toCreateMap(uid)).await()
            } else {
                docRef.update(session.toUpdateMap()).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAiAssistantSession(sessionId: String): Result<Unit> =
        deleteDoc("ai_assistant_sessions", sessionId, "AI_ASSISTANT")

    private suspend fun logCertificateAuditInternal(
        uid: String,
        action: String,
        targetType: String,
        targetId: String,
        summary: String,
        actorLabel: String
    ) {
        runCatching {
            val log = CertificateAuditLog(
                userId = uid,
                action = action,
                targetType = targetType,
                targetId = targetId,
                summary = summary,
                actorLabel = actorLabel
            )
            userDoc(uid).collection("certificate_audit_logs").document().set(log.toCreateMap(uid)).await()
        }
    }

    suspend fun saveCertificateTemplate(template: CertificateTemplate, actorLabel: String): Result<String> {
        if (isLocalMode()) return runCatching { localDelegate!!.saveCertificateTemplate(requireUserId(), template, actorLabel).getOrThrow() }
        var docPath = "users/unknown/certificate_templates"
        return try {
            val uid = requireUserId()
            require(template.name.trim().isNotEmpty()) { "Template name is required" }
            val collection = userDoc(uid).collection("certificate_templates")
            val docRef = if (template.id.isBlank()) collection.document() else collection.document(template.id)
            docPath = docRef.path
            if (template.id.isBlank()) {
                docRef.set(template.toCreateMap(uid)).await()
                logCertificateAuditInternal(uid, "TEMPLATE_CREATED", "TEMPLATE", docRef.id, "Created certificate template: ${template.name}", actorLabel)
            } else {
                docRef.update(template.toUpdateMap()).await()
                logCertificateAuditInternal(uid, "TEMPLATE_UPDATED", "TEMPLATE", docRef.id, "Updated certificate template: ${template.name}", actorLabel)
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCertificateTemplate(templateId: String): Result<Unit> =
        deleteDoc("certificate_templates", templateId, "CERTIFICATE_CENTER")

    suspend fun submitCertificateApplication(application: CertificateApplication, actorLabel: String): Result<String> {
        if (isLocalMode()) return runCatching { localDelegate!!.submitCertificateApplication(requireUserId(), application, actorLabel).getOrThrow() }
        var docPath = "users/unknown/certificate_applications"
        return try {
            val uid = requireUserId()
            require(application.recipientDisplayName.trim().isNotEmpty()) { "Recipient display name is required" }
            require(application.title.trim().isNotEmpty()) { "Certificate title is required" }
            val forcedPending = application.copy(
                status = CertificateApplicationStatus.PENDING.name,
                approvalsCompletedCount = 0L,
                issuedCertificateId = ""
            )
            val collection = userDoc(uid).collection("certificate_applications")
            val docRef = if (application.id.isBlank()) collection.document() else collection.document(application.id)
            docPath = docRef.path
            if (application.id.isBlank()) {
                docRef.set(forcedPending.toCreateMap(uid)).await()
            } else {
                val updateMap = forcedPending.toUpdateMap().toMutableMap().apply { remove("workspaceId") }
                docRef.update(updateMap).await()
            }
            logCertificateAuditInternal(
                uid = uid,
                action = "APPLICATION_SUBMITTED",
                targetType = "APPLICATION",
                targetId = docRef.id,
                summary = "Certificate application submitted for ${forcedPending.recipientDisplayName} (${forcedPending.category}) — pending approval",
                actorLabel = actorLabel
            )
            addNotificationRespectingPrefs(
                uid = uid,
                title = "Certificate Pending Approval",
                body = "${forcedPending.recipientDisplayName} — ${forcedPending.title}",
                category = NotificationCategory.CERTIFICATE,
                dedupKey = "cert_submit_${docRef.id}"
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCertificateApplication(applicationId: String): Result<Unit> =
        deleteDoc("certificate_applications", applicationId, "CERTIFICATE_CENTER")

    suspend fun recordCertificateApprovalDecision(
        application: CertificateApplication,
        approverName: String,
        approverDesignation: String,
        decision: String,
        decisionNote: String,
        signatureImageData: String
    ): Result<CertificateApplication> {
        if (isLocalMode()) {
            return localDelegate!!.recordCertificateApprovalDecision(
                requireUserId(), application, approverName, approverDesignation, decision, decisionNote, signatureImageData
            )
        }
        var docPath = "users/unknown/certificate_approvals"
        return try {
            val uid = requireUserId()
            require(application.id.isNotBlank()) { "Application ID is required" }
            require(approverName.trim().isNotEmpty()) { "Approver name is required" }
            require(approverDesignation.trim().isNotEmpty()) { "Approver designation is required" }
            val cleanDecision = if (decision.equals("REJECTED", ignoreCase = true)) "REJECTED" else "APPROVED"
            if (cleanDecision == "REJECTED") {
                require(decisionNote.trim().isNotEmpty()) { "Rejection reason is required" }
            }
            val existingSnaps = userDoc(uid).collection("certificate_approvals")
                .whereEqualTo("applicationId", application.id)
                .limit(20)
                .get()
                .await()
            val existingApprovals = existingSnaps.toObjects(CertificateApproval::class.java)
            val nextLevel = (existingApprovals.size + 1).toLong().coerceIn(1L, 4L)
            val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
            val approval = CertificateApproval(
                userId = uid,
                applicationId = application.id,
                levelIndex = nextLevel,
                approverName = approverName.trim(),
                approverDesignation = approverDesignation.trim(),
                decision = cleanDecision,
                decisionNote = decisionNote.trim(),
                signedDate = today,
                signatureImageData = signatureImageData.trim().take(15_500)
            )
            val approvalRef = userDoc(uid).collection("certificate_approvals").document()
            docPath = approvalRef.path
            approvalRef.set(approval.toCreateMap(uid)).await()

            val approvedCount = (existingApprovals.count { it.decision == "APPROVED" } + if (cleanDecision == "APPROVED") 1 else 0).toLong()
            val newStatus = when {
                cleanDecision == "REJECTED" -> CertificateApplicationStatus.REJECTED.name
                approvedCount >= application.requiredApprovalsCount -> CertificateApplicationStatus.APPROVED.name
                else -> CertificateApplicationStatus.PENDING.name
            }
            val appRef = userDoc(uid).collection("certificate_applications").document(application.id)
            docPath = appRef.path
            appRef.update(
                mapOf(
                    "approvalsCompletedCount" to approvedCount.coerceIn(0L, 4L),
                    "status" to newStatus,
                    "rejectionReason" to (if (cleanDecision == "REJECTED") decisionNote.trim().take(500) else application.rejectionReason.take(500)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            logCertificateAuditInternal(
                uid = uid,
                action = if (cleanDecision == "REJECTED") "APPLICATION_REJECTED" else "APPLICATION_APPROVED_STEP",
                targetType = "APPROVAL",
                targetId = application.id,
                summary = "$cleanDecision at level $nextLevel by $approverName ($approverDesignation). Status=$newStatus",
                actorLabel = approverName
            )
            addNotificationRespectingPrefs(
                uid = uid,
                title = if (cleanDecision == "REJECTED") "Certificate Rejected" else "Certificate Approval Recorded",
                body = "${application.recipientDisplayName} • Status: $newStatus ($approvedCount/${application.requiredApprovalsCount})",
                category = NotificationCategory.CERTIFICATE,
                dedupKey = "cert_review_${application.id}_${newStatus}_$approvedCount"
            )
            Result.success(
                application.copy(
                    approvalsCompletedCount = approvedCount.coerceIn(0L, 4L),
                    status = newStatus,
                    rejectionReason = if (cleanDecision == "REJECTED") decisionNote.trim() else application.rejectionReason
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun issueApprovedCertificate(
        application: CertificateApplication,
        template: CertificateTemplate,
        approvalsForApp: List<CertificateApproval>,
        language: String,
        actorLabel: String
    ): Result<CertificateRecord> {
        if (isLocalMode()) {
            return localDelegate!!.issueApprovedCertificate(
                requireUserId(), application, template, approvalsForApp, language, actorLabel
            )
        }
        var docPath = "users/unknown/certificates"
        return try {
            val uid = requireUserId()
            require(application.statusEnum() == CertificateApplicationStatus.APPROVED) {
                "Certificate cannot be issued until required approvals are completed."
            }
            val approvedSignatures = approvalsForApp
                .filter { it.applicationId == application.id && it.decision == "APPROVED" }
                .take(4)
            require(approvedSignatures.size >= application.requiredApprovalsCount.toInt().coerceAtLeast(1)) {
                "Insufficient verified approvals (${approvedSignatures.size}/${application.requiredApprovalsCount})."
            }
            val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
            val existingCount = runCatching {
                userDoc(uid).collection("certificates").limit(200).get().await().size()
            }.getOrDefault(0)
            val certRef = userDoc(uid).collection("certificates").document()
            docPath = certRef.path
            val certNum = CertificateEligibilityEngine.generateCertificateNumber(existingCount, today.take(4))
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
                id = certRef.id,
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
                status = CertificateLifecycleStatus.ISSUED.name
            )
            certRef.set(certRecord.toCreateMap(uid)).await()

            val initialVersion = CertificateVersion(
                userId = uid,
                certificateId = certRef.id,
                versionNumber = 1L,
                style = template.style,
                language = language,
                paperSize = template.defaultPaperSize,
                orientation = template.defaultOrientation,
                primaryColorHex = template.primaryColorHex,
                accentColorHex = template.accentColorHex
            )
            val verRef = userDoc(uid).collection("certificate_versions").document()
            verRef.set(initialVersion.toCreateMap(uid)).await()

            val verification = CertificateVerificationRecord(
                id = certCode,
                certCode = certCode,
                certificateNumber = certNum,
                certificateId = certRef.id,
                ownerUid = uid,
                recipientLabel = application.recipientDisplayName,
                category = application.category,
                title = application.title,
                issuingDate = today,
                status = CertificateVerificationStatus.VALID.name,
                sha256Digest = digest
            )
            db.collection("certificate_verification").document(certCode).set(verification.toCreateMap(uid)).await()

            userDoc(uid).collection("certificate_applications").document(application.id).update(
                mapOf(
                    "approvalsCompletedCount" to approvedSignatures.size.toLong().coerceIn(1L, 4L),
                    "status" to CertificateApplicationStatus.ISSUED.name,
                    "issuedCertificateId" to certRef.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            logCertificateAuditInternal(
                uid = uid,
                action = "CERTIFICATE_ISSUED",
                targetType = "CERTIFICATE",
                targetId = certRef.id,
                summary = "Issued $certNum ($certCode) for ${certRecord.recipientDisplayName}",
                actorLabel = actorLabel
            )
            logAuditInternal(
                uid = uid,
                action = "CERTIFICATE_ISSUED",
                module = "CERTIFICATE_CENTER",
                targetRef = certCode,
                summary = "Issued certificate $certNum [$certCode]"
            )
            addNotificationRespectingPrefs(
                uid = uid,
                title = "Certificate Issued: $certNum",
                body = "${certRecord.recipientDisplayName} • Verification Code: $certCode",
                category = NotificationCategory.CERTIFICATE,
                dedupKey = "cert_issued_${certRef.id}"
            )
            Result.success(certRecord)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveCertificateCustomVersion(
        certificate: CertificateRecord,
        customization: CertificateVersion,
        actorLabel: String
    ): Result<String> {
        if (isLocalMode()) {
            return runCatching {
                localDelegate!!.saveCertificateCustomVersion(requireUserId(), certificate, customization, actorLabel).getOrThrow()
            }
        }
        var docPath = "users/unknown/certificate_versions"
        return try {
            val uid = requireUserId()
            require(certificate.id.isNotBlank()) { "Certificate is required" }
            val existing = userDoc(uid).collection("certificate_versions")
                .whereEqualTo("certificateId", certificate.id)
                .limit(50)
                .get()
                .await()
                .toObjects(CertificateVersion::class.java)
            val nextNum = ((existing.maxOfOrNull { it.versionNumber } ?: 0L) + 1L).coerceIn(1L, 500L)
            val verRef = userDoc(uid).collection("certificate_versions").document()
            docPath = verRef.path
            val toSave = customization.copy(
                id = "",
                userId = uid,
                certificateId = certificate.id,
                versionNumber = nextNum
            )
            verRef.set(toSave.toCreateMap(uid)).await()
            logCertificateAuditInternal(
                uid = uid,
                action = "CERTIFICATE_CUSTOMIZED",
                targetType = "VERSION",
                targetId = verRef.id,
                summary = "Saved layout v$nextNum (${toSave.style}, ${toSave.orientation}) for ${certificate.certificateNumber}; core issued data unchanged.",
                actorLabel = actorLabel
            )
            Result.success(verRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCertificateStatus(
        certificate: CertificateRecord,
        targetStatus: CertificateLifecycleStatus,
        reason: String,
        supersededByCertId: String,
        actorLabel: String
    ): Result<Unit> {
        if (isLocalMode()) {
            return localDelegate!!.updateCertificateStatus(
                requireUserId(), certificate, targetStatus, reason, supersededByCertId, actorLabel
            )
        }
        var docPath = "users/unknown/certificates/${certificate.id}"
        return try {
            val uid = requireUserId()
            val cleanReason = reason.trim()
            require(cleanReason.isNotEmpty()) { "Reason is required to revoke or supersede a certificate." }
            require(certificate.id.isNotBlank()) { "Certificate ID is required" }
            val certRef = userDoc(uid).collection("certificates").document(certificate.id)
            docPath = certRef.path
            certRef.update(
                mapOf(
                    "status" to targetStatus.name,
                    "revokedReason" to cleanReason.take(500),
                    "supersededByCertId" to supersededByCertId.trim().take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (certificate.verificationCode.length >= 8) {
                val verStatus = when (targetStatus) {
                    CertificateLifecycleStatus.ISSUED -> CertificateVerificationStatus.VALID.name
                    CertificateLifecycleStatus.REVOKED -> CertificateVerificationStatus.REVOKED.name
                    CertificateLifecycleStatus.SUPERSEDED -> CertificateVerificationStatus.SUPERSEDED.name
                }
                val verRef = db.collection("certificate_verification").document(certificate.verificationCode)
                if (verRef.get().await().exists()) {
                    verRef.update(
                        mapOf(
                            "status" to verStatus,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            logCertificateAuditInternal(
                uid = uid,
                action = "CERTIFICATE_${targetStatus.name}",
                targetType = "CERTIFICATE",
                targetId = certificate.id,
                summary = "${certificate.certificateNumber} marked ${targetStatus.name}: $cleanReason",
                actorLabel = actorLabel
            )
            addNotificationRespectingPrefs(
                uid = uid,
                title = "Certificate ${targetStatus.labelEn}: ${certificate.certificateNumber}",
                body = "${certificate.recipientDisplayName} • $cleanReason",
                category = NotificationCategory.CERTIFICATE,
                dedupKey = "cert_status_${certificate.id}_${targetStatus.name}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun lookupCertificateVerification(certCode: String): Result<CertificateVerificationRecord?> {
        val clean = certCode.trim()
        if (clean.length < 8) return Result.success(null)
        if (isLocalMode()) {
            val localHit = localDelegate!!.lookupCertificateVerification(requireUserId(), clean).getOrNull()
            if (localHit != null) return Result.success(localHit)
            if (auth.currentUser == null) return Result.success(null)
        }
        val path = "certificate_verification/$clean"
        return try {
            val snap = db.collection("certificate_verification").document(clean).get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                Result.success(snap.toObject(CertificateVerificationRecord::class.java))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        if (isLocalMode()) return localDelegate!!.markNotificationRead(requireUserId(), notifId)
        var docPath = "users/unknown/notifications/$notifId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("notifications").document(notifId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "read" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(unreadIds: List<String>): Result<Unit> {
        if (isLocalMode()) return localDelegate!!.markAllNotificationsRead(requireUserId(), unreadIds)
        return try {
            val uid = requireUserId()
            unreadIds.forEach { id ->
                userDoc(uid).collection("notifications").document(id)
                    .update(
                        mapOf(
                            "read" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/notifications")
            Result.failure(e)
        }
    }

    suspend fun addNotification(
        title: String,
        body: String,
        category: NotificationCategory,
        dedupKey: String = ""
    ): Result<Unit> {
        if (isLocalMode()) return localDelegate!!.addNotification(requireUserId(), title, body, category, dedupKey)
        return try {
            val uid = requireUserId()
            addNotificationRespectingPrefs(uid, title, body, category, dedupKey)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/notifications")
            Result.failure(e)
        }
    }

    private suspend fun addNotificationRespectingPrefs(
        uid: String,
        title: String,
        body: String,
        category: NotificationCategory,
        dedupKey: String = ""
    ) {
        val profile = runCatching {
            userDoc(uid).get().await().toObject(UserProfileSettings::class.java)
        }.getOrNull()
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
        if (enabled) {
            if (dedupKey.isNotBlank()) {
                val existing = runCatching {
                    userDoc(uid).collection("notifications")
                        .whereEqualTo("dedupKey", dedupKey.take(120))
                        .limit(5)
                        .get()
                        .await()
                }.getOrNull()
                if (existing != null && existing.documents.any { it.getBoolean("read") == false }) {
                    return
                }
            }
            addNotificationInternal(uid, title, body, category, dedupKey)
        }
    }

    private suspend fun addNotificationInternal(
        uid: String,
        title: String,
        body: String,
        category: NotificationCategory,
        dedupKey: String = ""
    ) {
        val docRef = userDoc(uid).collection("notifications").document()
        val payload = buildMap<String, Any> {
            put("userId", uid)
            put("title", title.take(160))
            put("body", body.take(500))
            put("category", category.name)
            if (dedupKey.isNotBlank()) put("dedupKey", dedupKey.take(120))
            put("read", false)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
        docRef.set(payload).await()
    }

    suspend fun logSystemEvent(
        module: String,
        severity: String,
        message: String,
        resolved: Boolean = severity != "ERROR"
    ): Result<String> {
        if (isLocalMode()) return localDelegate!!.logSystemEvent(requireUserId(), module, severity, message, resolved)
        var docPath = "users/unknown/system_logs"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("system_logs").document()
            docPath = ref.path
            val safeSeverity = severity.uppercase().let { if (it in listOf("INFO", "WARN", "ERROR")) it else "INFO" }
            val cleanMessage = SecurityRedactor.redact(
                Phase5Calculations.sanitizeAuditText(message),
                500
            ).ifBlank { "System check recorded" }
            ref.set(
                mapOf(
                    "userId" to uid,
                    "module" to module.trim().ifBlank { "SYSTEM" }.take(60),
                    "severity" to safeSeverity,
                    "message" to cleanMessage,
                    "retryCount" to 0L,
                    "resolved" to resolved,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun retryOrResolveSystemLog(logId: String, nextRetryCount: Long, resolved: Boolean): Result<Unit> {
        if (isLocalMode()) return localDelegate!!.retryOrResolveSystemLog(requireUserId(), logId, nextRetryCount, resolved)
        var docPath = "users/unknown/system_logs"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("system_logs").document(logId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "retryCount" to nextRetryCount.coerceIn(0L, 100L),
                    "resolved" to resolved,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun logAuditInternal(
        uid: String,
        action: String,
        module: String,
        targetRef: String,
        summary: String,
        previousVersionRef: String = "",
        newVersionRef: String = ""
    ) {
        try {
            val cleanTarget = SecurityRedactor.redact(Phase5Calculations.sanitizeAuditText(targetRef), 100)
            val cleanSummary = SecurityRedactor.redact(Phase5Calculations.sanitizeAuditText(summary), 500)
            val maskedActor = SecurityRedactor.maskEmail(auth.currentUser?.email).take(120)
            val docRef = userDoc(uid).collection("audit_logs").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "action" to action.take(60),
                    "module" to module.take(60),
                    "targetRef" to cleanTarget,
                    "summary" to cleanSummary.ifBlank { "Action recorded" },
                    "actorEmail" to maskedActor,
                    "previousVersionRef" to previousVersionRef.take(120),
                    "newVersionRef" to newVersionRef.take(120),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/audit_logs")
        }
    }

    private suspend fun deleteDoc(collection: String, id: String, module: String): Result<Unit> {
        if (isLocalMode()) return localDelegate!!.deleteDoc(requireUserId(), collection, id)
        var docPath = "users/unknown/$collection/$id"
        return try {
            val uid = requireUserId()
            require(id.isNotBlank()) { "Document ID is required" }
            val docRef = userDoc(uid).collection(collection).document(id)
            docPath = docRef.path
            docRef.delete().await()
            logAuditInternal(uid, "DELETE", module, id, "Deleted record $id from $module")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordBackupArtifact(
        backupType: BackupType,
        format: BackupFormat,
        checksumSha256: String,
        recordCount: Long,
        sizeBytes: Long,
        summaryNote: String,
        status: String = "VERIFIED"
    ): Result<String> {
        if (isLocalMode()) {
            return localDelegate!!.recordBackupArtifact(
                requireUserId(), backupType, format, checksumSha256, recordCount, sizeBytes, summaryNote, status
            )
        }
        var docPath = "users/unknown/backup_records"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("backup_records").document()
            docPath = ref.path
            val record = BackupRecord(
                userId = uid,
                backupType = backupType.name,
                format = format.name,
                status = status,
                checksumSha256 = checksumSha256,
                schemaVersion = 2L,
                recordCount = recordCount,
                sizeBytes = sizeBytes,
                summaryNote = summaryNote
            )
            ref.set(record.toCreateMap(uid)).await()
            addNotificationRespectingPrefs(
                uid = uid,
                title = "${format.name} ${backupType.labelEn}",
                body = summaryNote.take(200),
                category = NotificationCategory.BACKUP
            )
            logAuditInternal(
                uid = uid,
                action = "BACKUP_${format.name}",
                module = "BACKUP_MANAGER",
                targetRef = ref.id,
                summary = summaryNote.take(200),
                newVersionRef = checksumSha256.take(16)
            )
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteObsoleteBackupRecord(
        backupId: String,
        allRecords: List<BackupRecord>
    ): Result<Unit> {
        val protectedIds = buildSet {
            allRecords
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                .firstOrNull { it.typeEnum() == BackupType.RECOVERY_POINT && it.status.equals("VERIFIED", true) && it.id.isNotBlank() }
                ?.let { add(it.id) }
            allRecords
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                .firstOrNull { it.status.equals("VERIFIED", true) && it.id.isNotBlank() }
                ?.let { add(it.id) }
        }
        if (allRecords.size <= 1 || backupId in protectedIds) {
            return Result.failure(IllegalStateException("Protected invariant: cannot delete the last verified backup or recovery point."))
        }
        if (isLocalMode()) {
            return localDelegate!!.deleteBackupRecord(requireUserId(), backupId)
        }
        return deleteDoc("backup_records", backupId, "BACKUP_MANAGER")
    }

    fun buildBackupJsonPayload(
        ownerUid: String,
        notes: List<NoteRecord>,
        meetings: List<MeetingRecord>,
        activities: List<ActivityRecord>,
        transactions: List<FinancialTransaction>,
        decisions: List<DecisionTask>,
        documents: List<ArchiveDocument>,
        customRegisters: List<CustomRegisterSchema> = emptyList(),
        reportDesigns: List<CustomReportDesign> = emptyList(),
        adminWorkspaces: List<AdminWorkspace> = emptyList(),
        adminReports: List<AdminReport> = emptyList(),
        columnTemplates: List<ColumnTemplate> = emptyList(),
        registerTemplates: List<CustomRegisterTemplate> = emptyList(),
        members: List<WorkspaceMember> = emptyList(),
        libraryBooks: List<LibraryBookRecord> = emptyList(),
        profile: UserProfileSettings? = null
    ): Pair<String, String> = Companion.buildBackupJsonPayload(
        ownerUid = ownerUid,
        notes = notes,
        meetings = meetings,
        activities = activities,
        transactions = transactions,
        decisions = decisions,
        documents = documents,
        customRegisters = customRegisters,
        reportDesigns = reportDesigns,
        adminWorkspaces = adminWorkspaces,
        adminReports = adminReports,
        columnTemplates = columnTemplates,
        registerTemplates = registerTemplates,
        members = members,
        libraryBooks = libraryBooks,
        profile = profile
    )

    fun verifyWorkspaceBackupJson(
        jsonText: String,
        expectedUid: String
    ): BackupVerificationResult = Companion.verifyWorkspaceBackupJson(jsonText, expectedUid)

    suspend fun exportWorkspaceBackupJson(
        notes: List<NoteRecord>,
        meetings: List<MeetingRecord>,
        activities: List<ActivityRecord>,
        transactions: List<FinancialTransaction>,
        decisions: List<DecisionTask>,
        documents: List<ArchiveDocument>,
        customRegisters: List<CustomRegisterSchema> = emptyList(),
        reportDesigns: List<CustomReportDesign> = emptyList(),
        adminWorkspaces: List<AdminWorkspace> = emptyList(),
        adminReports: List<AdminReport> = emptyList(),
        columnTemplates: List<ColumnTemplate> = emptyList(),
        registerTemplates: List<CustomRegisterTemplate> = emptyList(),
        members: List<WorkspaceMember> = emptyList(),
        libraryBooks: List<LibraryBookRecord> = emptyList(),
        profile: UserProfileSettings? = null,
        backupType: BackupType = BackupType.MANUAL
    ): Result<String> {
        if (isLocalMode()) {
            return localDelegate!!.exportWorkspaceBackupJson(
                requireUserId(), notes, meetings, activities, transactions, decisions, documents,
                customRegisters, reportDesigns, adminWorkspaces, adminReports,
                columnTemplates, registerTemplates, members, libraryBooks, profile, backupType
            )
        }
        return try {
            val uid = requireUserId()
            val (jsonText, checksum) = buildBackupJsonPayload(
                ownerUid = uid,
                notes = notes,
                meetings = meetings,
                activities = activities,
                transactions = transactions,
                decisions = decisions,
                documents = documents,
                customRegisters = customRegisters,
                reportDesigns = reportDesigns,
                adminWorkspaces = adminWorkspaces,
                adminReports = adminReports,
                columnTemplates = columnTemplates,
                registerTemplates = registerTemplates,
                members = members,
                libraryBooks = libraryBooks,
                profile = profile
            )
            val totalCount = (notes.size + meetings.size + activities.size + transactions.size +
                decisions.size + documents.size + customRegisters.size + reportDesigns.size +
                adminWorkspaces.size + adminReports.size + columnTemplates.size +
                registerTemplates.size + members.size + libraryBooks.size).toLong()
            val sizeBytes = jsonText.toByteArray(Charsets.UTF_8).size.toLong()
            val recordRef = userDoc(uid).collection("backup_records").document()
            val bkpRecord = BackupRecord(
                userId = uid,
                backupType = backupType.name,
                format = BackupFormat.JSON.name,
                status = "VERIFIED",
                checksumSha256 = checksum,
                schemaVersion = 3L,
                recordCount = totalCount,
                sizeBytes = sizeBytes,
                summaryNote = "Verified JSON backup ($totalCount records, sanitized)"
            )
            recordRef.set(bkpRecord.toCreateMap(uid)).await()
            addNotificationRespectingPrefs(
                uid = uid,
                title = "${backupType.labelEn} Complete",
                body = "Verified JSON backup saved ($totalCount records, SHA-256 ${checksum.take(10)}...).",
                category = NotificationCategory.BACKUP
            )
            logAuditInternal(
                uid = uid,
                action = "BACKUP_EXPORT",
                module = "BACKUP_MANAGER",
                targetRef = recordRef.id,
                summary = "Exported verified JSON backup ($totalCount records)",
                newVersionRef = checksum.take(16)
            )
            Result.success(jsonText)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            auth.currentUser?.uid?.let { uid ->
                runCatching {
                    addNotificationRespectingPrefs(
                        uid = uid,
                        title = "Backup Failed",
                        body = e.localizedMessage ?: "Error creating JSON backup",
                        category = NotificationCategory.BACKUP
                    )
                }
            }
            Result.failure(e)
        }
    }

    suspend fun restoreWorkspaceBackupWithRecoveryPoint(
        jsonText: String,
        currentRecoverySnapshotJson: String,
        currentRecoveryChecksum: String,
        currentRecoveryCount: Long,
        onSaveLocalRecoveryPoint: (String) -> Boolean
    ): Result<Int> {
        if (isLocalMode()) {
            return localDelegate!!.restoreWorkspaceBackupWithRecoveryPoint(
                requireUserId(), jsonText, currentRecoverySnapshotJson, currentRecoveryChecksum,
                currentRecoveryCount, onSaveLocalRecoveryPoint
            )
        }
        return try {
            val uid = requireUserId()
            // Step 1: Verify integrity & account ownership BEFORE any state change
            val verification = verifyWorkspaceBackupJson(jsonText, uid)
            if (!verification.isValid) {
                return Result.failure(SecurityException(verification.errorMessage))
            }

            // Step 2: Create local + cloud RECOVERY_POINT BEFORE restoring any record
            val localSaved = onSaveLocalRecoveryPoint(currentRecoverySnapshotJson)
            if (!localSaved) {
                return Result.failure(IllegalStateException("Unable to persist pre-restore local recovery point. Restore aborted safely."))
            }
            val recRef = userDoc(uid).collection("backup_records").document()
            val recoveryRecord = BackupRecord(
                userId = uid,
                backupType = BackupType.RECOVERY_POINT.name,
                format = BackupFormat.JSON.name,
                status = "VERIFIED",
                checksumSha256 = currentRecoveryChecksum,
                schemaVersion = 2L,
                recordCount = currentRecoveryCount,
                sizeBytes = currentRecoverySnapshotJson.toByteArray(Charsets.UTF_8).size.toLong(),
                summaryNote = "Automatic pre-restore safety recovery point ($currentRecoveryCount records)"
            )
            recRef.set(recoveryRecord.toCreateMap(uid)).await()

            // Step 3: Execute validated, non-destructive duplicate-safe restore
            val root = JSONObject(jsonText)
            var restoredCount = 0

            val existingNotesKeys = userDoc(uid).collection("notes").get().await().documents.map { d ->
                "${d.getString("title").orEmpty().trim().lowercase()}|${d.getString("dateLabel").orEmpty()}"
            }.toMutableSet()
            val notesArr = root.optJSONArray("notes")
            if (notesArr != null) {
                for (i in 0 until notesArr.length()) {
                    val obj = notesArr.getJSONObject(i)
                    val tagsArr = obj.optJSONArray("tags")
                    val tags = if (tagsArr != null) (0 until tagsArr.length()).map { tagsArr.getString(it) } else emptyList()
                    val note = NoteRecord(
                        title = obj.optString("title", "Restored Note"),
                        content = obj.optString("content", ""),
                        category = obj.optString("category", "General"),
                        tags = tags,
                        templateName = obj.optString("templateName", "Standard Register"),
                        highlighted = obj.optBoolean("highlighted", false),
                        favorite = obj.optBoolean("favorite", false),
                        archived = obj.optBoolean("archived", false),
                        dateLabel = obj.optString("dateLabel", "2026-12-06")
                    )
                    val key = "${note.title.trim().lowercase()}|${note.dateLabel}"
                    if (note.title.isNotBlank() && key !in existingNotesKeys) {
                        userDoc(uid).collection("notes").document().set(note.toCreateMap(uid)).await()
                        existingNotesKeys.add(key)
                        restoredCount++
                    }
                }
            }

            val existingMeetingKeys = userDoc(uid).collection("meetings").get().await().documents.map { d ->
                "${d.getString("refNumber").orEmpty().trim().lowercase()}|${d.getString("title").orEmpty().trim().lowercase()}"
            }.toMutableSet()
            val meetingsArr = root.optJSONArray("meetings")
            if (meetingsArr != null) {
                for (i in 0 until meetingsArr.length()) {
                    val obj = meetingsArr.getJSONObject(i)
                    val m = MeetingRecord(
                        refNumber = obj.optString("refNumber", "MTG-RST-${i + 1}"),
                        title = obj.optString("title", "Restored Meeting"),
                        meetingDate = obj.optString("meetingDate", "2026-12-06"),
                        startTime = obj.optString("startTime", ""),
                        endTime = obj.optString("endTime", ""),
                        location = obj.optString("location", ""),
                        category = obj.optString("category", "Regular"),
                        agenda = obj.optString("agenda", ""),
                        summary = obj.optString("summary", ""),
                        decisions = obj.optString("decisions", ""),
                        followUpTasks = obj.optString("followUpTasks", ""),
                        aggregateAttendance = obj.optLong("aggregateAttendance", 0L),
                        workspaceId = obj.optString("workspaceId", "default"),
                        archived = obj.optBoolean("archived", false)
                    )
                    val key = "${m.refNumber.trim().lowercase()}|${m.title.trim().lowercase()}"
                    if (m.title.isNotBlank() && key !in existingMeetingKeys) {
                        userDoc(uid).collection("meetings").document().set(m.toCreateMap(uid)).await()
                        existingMeetingKeys.add(key)
                        restoredCount++
                    }
                }
            }

            val existingActivityKeys = userDoc(uid).collection("activities").get().await().documents.map { d ->
                "${d.getString("title").orEmpty().trim().lowercase()}|${d.getString("activityDate").orEmpty()}"
            }.toMutableSet()
            val activitiesArr = root.optJSONArray("activities")
            if (activitiesArr != null) {
                for (i in 0 until activitiesArr.length()) {
                    val obj = activitiesArr.getJSONObject(i)
                    val act = ActivityRecord(
                        title = obj.optString("title", "Restored Activity"),
                        activityDate = obj.optString("activityDate", "2026-12-06"),
                        category = obj.optString("category", "General"),
                        description = obj.optString("description", ""),
                        location = obj.optString("location", ""),
                        relatedDocs = obj.optString("relatedDocs", ""),
                        budgetRef = obj.optString("budgetRef", ""),
                        activityCount = obj.optLong("activityCount", 1L),
                        workspaceId = obj.optString("workspaceId", "default"),
                        status = obj.optString("status", RecordStatus.COMPLETED.name)
                    )
                    val key = "${act.title.trim().lowercase()}|${act.activityDate}"
                    if (act.title.isNotBlank() && key !in existingActivityKeys) {
                        userDoc(uid).collection("activities").document().set(act.toCreateMap(uid)).await()
                        existingActivityKeys.add(key)
                        restoredCount++
                    }
                }
            }

            val existingTxKeys = userDoc(uid).collection("financial_transactions").get().await().documents.map { d ->
                "${d.getString("reference").orEmpty().trim().lowercase()}|${d.getString("txDate").orEmpty()}|${d.getLong("amountPaisa") ?: 0L}"
            }.toMutableSet()
            val txArr = root.optJSONArray("financial_transactions")
            if (txArr != null) {
                for (i in 0 until txArr.length()) {
                    val obj = txArr.getJSONObject(i)
                    val tx = FinancialTransaction(
                        txType = obj.optString("txType", TransactionType.INCOME.name),
                        txDate = obj.optString("txDate", "2026-12-06"),
                        reference = obj.optString("reference", "TX-RST-${i + 1}"),
                        category = obj.optString("category", "General"),
                        amountPaisa = obj.optLong("amountPaisa", 0L),
                        description = obj.optString("description", ""),
                        receiptName = obj.optString("receiptName", "")
                    )
                    val key = "${tx.reference.trim().lowercase()}|${tx.txDate}|${tx.amountPaisa}"
                    if (tx.amountPaisa > 0L && tx.reference.isNotBlank() && key !in existingTxKeys) {
                        userDoc(uid).collection("financial_transactions").document().set(tx.toCreateMap(uid)).await()
                        existingTxKeys.add(key)
                        restoredCount++
                    }
                }
            }

            val existingDecisionKeys = userDoc(uid).collection("decisions").get().await().documents.map { d ->
                "${d.getString("refNumber").orEmpty().trim().lowercase()}|${d.getString("title").orEmpty().trim().lowercase()}"
            }.toMutableSet()
            val decisionsArr = root.optJSONArray("decisions")
            if (decisionsArr != null) {
                for (i in 0 until decisionsArr.length()) {
                    val obj = decisionsArr.getJSONObject(i)
                    val dec = DecisionTask(
                        itemType = obj.optString("itemType", "DECISION"),
                        refNumber = obj.optString("refNumber", "RESTORED-${i + 1}"),
                        title = obj.optString("title", "Restored Decision"),
                        decisionDate = obj.optString("decisionDate", "2026-12-06"),
                        description = obj.optString("description", ""),
                        responsibleRole = obj.optString("responsibleRole", "Coordinator"),
                        deadline = obj.optString("deadline", ""),
                        status = obj.optString("status", RecordStatus.PENDING.name)
                    )
                    val key = "${dec.refNumber.trim().lowercase()}|${dec.title.trim().lowercase()}"
                    if (dec.title.isNotBlank() && key !in existingDecisionKeys) {
                        userDoc(uid).collection("decisions").document().set(dec.toCreateMap(uid)).await()
                        existingDecisionKeys.add(key)
                        restoredCount++
                    }
                }
            }

            val existingDocKeys = userDoc(uid).collection("documents").get().await().documents.map { d ->
                "${d.getString("refNumber").orEmpty().trim().lowercase()}|${d.getString("title").orEmpty().trim().lowercase()}"
            }.toMutableSet()
            val docsArr = root.optJSONArray("documents")
            if (docsArr != null) {
                for (i in 0 until docsArr.length()) {
                    val obj = docsArr.getJSONObject(i)
                    val doc = ArchiveDocument(
                        title = obj.optString("title", "Restored Document"),
                        category = obj.optString("category", "Administrative Documents"),
                        refNumber = obj.optString("refNumber", "DOC-RST-${i + 1}"),
                        description = obj.optString("description", ""),
                        fileType = obj.optString("fileType", ArchiveFileType.PDF.name),
                        fileSizeBytes = obj.optLong("fileSizeBytes", 0L),
                        compressedSizeBytes = obj.optLong("compressedSizeBytes", obj.optLong("fileSizeBytes", 0L)),
                        contentHash = obj.optString("contentHash", ""),
                        uploadDate = obj.optString("uploadDate", "2026-12-06"),
                        uriString = obj.optString("uriString", ""),
                        storageRemotePath = obj.optString("storageRemotePath", ""),
                        workspaceId = obj.optString("workspaceId", "default"),
                        sharedScope = obj.optString("sharedScope", SharedScope.PRIVATE.name),
                        archived = obj.optBoolean("archived", false)
                    )
                    val key = "${doc.refNumber.trim().lowercase()}|${doc.title.trim().lowercase()}"
                    if (doc.title.isNotBlank() && key !in existingDocKeys) {
                        userDoc(uid).collection("documents").document().set(doc.toCreateMap(uid)).await()
                        existingDocKeys.add(key)
                        restoredCount++
                    }
                }
            }

            val existingCustomRegNames = userDoc(uid).collection("custom_registers").get().await().documents.map { d ->
                d.getString("name").orEmpty().trim().lowercase()
            }.toMutableSet()
            val customRegArr = root.optJSONArray("custom_registers")
            if (customRegArr != null) {
                for (i in 0 until customRegArr.length()) {
                    val obj = customRegArr.getJSONObject(i)
                    val colsArr = obj.optJSONArray("columns")
                    val cols = if (colsArr != null) {
                        (0 until colsArr.length()).map { idx ->
                            val c = colsArr.getJSONObject(idx)
                            val optsArr = c.optJSONArray("dropdownOptions")
                            val opts = if (optsArr != null) (0 until optsArr.length()).map { optsArr.getString(it) } else emptyList()
                            BuilderColumnSpec(
                                key = c.optString("key", "col_$idx"),
                                labelBn = c.optString("labelBn", ""),
                                labelEn = c.optString("labelEn", ""),
                                fieldType = BuilderFieldType.fromRaw(c.optString("fieldType", "TEXT")).name,
                                widthWeight = c.optLong("widthWeight", 100L),
                                required = c.optBoolean("required", false),
                                formula = c.optString("formula", ""),
                                dropdownOptions = opts,
                                sortOrder = idx.toLong()
                            )
                        }
                    } else CustomRegisterSchema.defaultBuilderColumns()
                    val rowsArr = obj.optJSONArray("rows")
                    val rows = if (rowsArr != null) {
                        (0 until rowsArr.length()).map { rIdx ->
                            val rowObj = rowsArr.getJSONObject(rIdx)
                            buildMap<String, String> {
                                val keys = rowObj.keys()
                                while (keys.hasNext()) {
                                    val k = keys.next()
                                    put(k, rowObj.optString(k, ""))
                                }
                            }
                        }
                    } else emptyList()
                    val reg = CustomRegisterSchema(
                        name = obj.optString("name", "Restored Register"),
                        description = obj.optString("description", ""),
                        category = obj.optString("category", "Administrative"),
                        workspaceId = obj.optString("workspaceId", "default"),
                        sharedScope = obj.optString("sharedScope", SharedScope.PRIVATE.name),
                        archived = obj.optBoolean("archived", false),
                        columns = cols,
                        rows = rows
                    )
                    val key = reg.name.trim().lowercase()
                    if (reg.name.isNotBlank() && key !in existingCustomRegNames) {
                        userDoc(uid).collection("custom_registers").document().set(reg.toCreateMap(uid)).await()
                        existingCustomRegNames.add(key)
                        restoredCount++
                    }
                }
            }

            val existingDesignTitles = userDoc(uid).collection("report_designs").get().await().documents.map { d ->
                d.getString("title").orEmpty().trim().lowercase()
            }.toMutableSet()
            val designsArr = root.optJSONArray("report_designs")
            if (designsArr != null) {
                for (i in 0 until designsArr.length()) {
                    val obj = designsArr.getJSONObject(i)
                    val design = CustomReportDesign(
                        title = obj.optString("title", "Restored Design"),
                        subtitle = obj.optString("subtitle", ""),
                        periodType = obj.optString("periodType", "MONTHLY"),
                        periodLabel = obj.optString("periodLabel", ""),
                        workspaceId = obj.optString("workspaceId", "default"),
                        workspaceCategory = obj.optString("workspaceCategory", "CENTRAL"),
                        templateStyle = obj.optString("templateStyle", "ORIGINAL_FORM"),
                        paperSize = obj.optString("paperSize", "A4"),
                        customWidthPt = obj.optLong("customWidthPt", 595L),
                        customHeightPt = obj.optLong("customHeightPt", 842L),
                        orientation = obj.optString("orientation", "LANDSCAPE"),
                        headerText = obj.optString("headerText", "E-Register"),
                        footerText = obj.optString("footerText", "Administrative Register Archive"),
                        showPageNumbers = obj.optBoolean("showPageNumbers", true),
                        showSignatures = obj.optBoolean("showSignatures", true),
                        notesAndRemarks = obj.optString("notesAndRemarks", "")
                    )
                    val key = design.title.trim().lowercase()
                    if (design.title.isNotBlank() && key !in existingDesignTitles) {
                        userDoc(uid).collection("report_designs").document().set(design.toCreateMap(uid)).await()
                        existingDesignTitles.add(key)
                        restoredCount++
                    }
                }
            }

            val existingWsCodes = userDoc(uid).collection("admin_workspaces").get().await().documents.map { d ->
                d.getString("code").orEmpty().trim().lowercase()
            }.toMutableSet()
            val wsArr = root.optJSONArray("admin_workspaces")
            if (wsArr != null) {
                for (i in 0 until wsArr.length()) {
                    val obj = wsArr.getJSONObject(i)
                    val emailsArr = obj.optJSONArray("authorizedEmails")
                    val emails = if (emailsArr != null) (0 until emailsArr.length()).map { emailsArr.getString(it) } else emptyList()
                    val ws = AdminWorkspace(
                        name = obj.optString("name", "Restored Workspace"),
                        code = obj.optString("code", "WS-RST-${i + 1}"),
                        level = obj.optString("level", "CENTRAL"),
                        description = obj.optString("description", ""),
                        deadlineDayOfMonth = obj.optLong("deadlineDayOfMonth", 5L),
                        weeklyDeadlineDay = obj.optString("weeklyDeadlineDay", "SUNDAY"),
                        authorizedEmails = emails,
                        active = obj.optBoolean("active", true),
                        archived = obj.optBoolean("archived", false)
                    )
                    val key = ws.code.trim().lowercase()
                    if (ws.name.isNotBlank() && key !in existingWsCodes) {
                        userDoc(uid).collection("admin_workspaces").document().set(ws.toCreateMap(uid)).await()
                        existingWsCodes.add(key)
                        restoredCount++
                    }
                }
            }

            val existingRptKeys = userDoc(uid).collection("admin_reports").get().await().documents.map { d ->
                "${d.getString("refNumber").orEmpty().trim().lowercase()}|${d.getString("periodLabel").orEmpty()}"
            }.toMutableSet()
            val adminReportsArr = root.optJSONArray("admin_reports")
            if (adminReportsArr != null) {
                for (i in 0 until adminReportsArr.length()) {
                    val obj = adminReportsArr.getJSONObject(i)
                    val incArr = obj.optJSONArray("incomeEntries")
                    val incRows = if (incArr != null) {
                        (0 until incArr.length()).mapNotNull { idx ->
                            val io = incArr.optJSONObject(idx) ?: return@mapNotNull null
                            ReportIncomeRow(
                                category = io.optString("category"),
                                budgetAllocationPaisa = io.optLong("budgetAllocationPaisa"),
                                openingPaisa = io.optLong("openingPaisa"),
                                receivedPaisa = io.optLong("receivedPaisa"),
                                outstandingPaisa = io.optLong("outstandingPaisa"),
                                receiptRef = io.optString("receiptRef")
                            )
                        }
                    } else emptyList()
                    val expArr = obj.optJSONArray("expenseEntries")
                    val expRows = if (expArr != null) {
                        (0 until expArr.length()).mapNotNull { idx ->
                            val eo = expArr.optJSONObject(idx) ?: return@mapNotNull null
                            ReportExpenseRow(
                                category = eo.optString("category"),
                                amountPaisa = eo.optLong("amountPaisa"),
                                paymentDate = eo.optString("paymentDate"),
                                description = eo.optString("description"),
                                receiptRef = eo.optString("receiptRef")
                            )
                        }
                    } else emptyList()
                    val sigArr = obj.optJSONArray("signatureConfigs")
                    val sigRows = if (sigArr != null) {
                        (0 until sigArr.length()).mapNotNull { idx ->
                            val so = sigArr.optJSONObject(idx) ?: return@mapNotNull null
                            ReportSignatureEntry(
                                designationLabel = so.optString("designationLabel"),
                                authorizedSignatory = so.optString("authorizedSignatory"),
                                signatureImageRef = so.optString("signatureImageRef"),
                                signedDate = so.optString("signedDate"),
                                approvalStatus = so.optString("approvalStatus", "PENDING")
                            )
                        }
                    } else emptyList()
                    val rpt = AdminReport(
                        workspaceId = obj.optString("workspaceId", "default"),
                        workspaceName = obj.optString("workspaceName", "E-Register"),
                        reportLevel = obj.optString("reportLevel", "CENTRAL"),
                        periodType = obj.optString("periodType", "MONTHLY"),
                        periodLabel = obj.optString("periodLabel", ""),
                        startDate = obj.optString("startDate", ""),
                        endDate = obj.optString("endDate", ""),
                        title = obj.optString("title", "Restored Report"),
                        refNumber = obj.optString("refNumber", "RPT-RST-${i + 1}"),
                        status = obj.optString("status", "DRAFT"),
                        meetingsCount = obj.optLong("meetingsCount", 0L),
                        activitiesCompleted = obj.optLong("activitiesCompleted", 0L),
                        damagedOrMissingBooks = obj.optLong("damagedOrMissingBooks", 0L),
                        openingBalancePaisa = obj.optLong("openingBalancePaisa", 0L),
                        incomeEntries = incRows,
                        expenseEntries = expRows,
                        travelTripsCount = obj.optLong("travelTripsCount", 0L),
                        travelDaysCount = obj.optLong("travelDaysCount", 0L),
                        travelExpensePaisa = obj.optLong("travelExpensePaisa", 0L),
                        travelNotes = obj.optString("travelNotes", ""),
                        signatureConfigs = sigRows
                    )
                    val key = "${rpt.refNumber.trim().lowercase()}|${rpt.periodLabel}"
                    if (rpt.title.isNotBlank() && key !in existingRptKeys) {
                        userDoc(uid).collection("admin_reports").document().set(rpt.toCreateMap(uid)).await()
                        existingRptKeys.add(key)
                        restoredCount++
                    }
                }
            }

            val existingTplNames = userDoc(uid).collection("register_templates").get().await().documents.map { d ->
                d.getString("name").orEmpty().trim().lowercase()
            }.toMutableSet()
            val regTplArr = root.optJSONArray("register_templates")
            if (regTplArr != null) {
                for (i in 0 until regTplArr.length()) {
                    val obj = regTplArr.getJSONObject(i)
                    val tpl = CustomRegisterTemplate(
                        baseTemplateType = obj.optString("baseTemplateType", "GENERAL_NOTEBOOK"),
                        name = obj.optString("name", "Restored Template"),
                        subtitle = obj.optString("subtitle", ""),
                        paperSize = obj.optString("paperSize", "A4"),
                        orientation = obj.optString("orientation", "PORTRAIT"),
                        includeSignatures = obj.optBoolean("includeSignatures", true),
                        footerNote = obj.optString("footerNote", "E-Register"),
                        workspaceId = obj.optString("workspaceId", "default")
                    )
                    val key = tpl.name.trim().lowercase()
                    if (tpl.name.isNotBlank() && key !in existingTplNames) {
                        userDoc(uid).collection("register_templates").document().set(tpl.toCreateMap(uid)).await()
                        existingTplNames.add(key)
                        restoredCount++
                    }
                }
            }

            val existingMemberEmails = userDoc(uid).collection("workspace_members").get().await().documents.map { d ->
                d.getString("memberEmail").orEmpty().trim().lowercase()
            }.toMutableSet()
            val membersArr = root.optJSONArray("workspace_members")
            if (membersArr != null) {
                for (i in 0 until membersArr.length()) {
                    val obj = membersArr.getJSONObject(i)
                    val m = WorkspaceMember(
                        memberName = obj.optString("memberName", "Member"),
                        memberEmail = obj.optString("memberEmail", ""),
                        role = obj.optString("role", UserRole.VIEWER.name),
                        active = obj.optBoolean("active", true)
                    )
                    val key = m.memberEmail.trim().lowercase()
                    if (m.memberName.isNotBlank() && key.contains("@") && key !in existingMemberEmails) {
                        userDoc(uid).collection("workspace_members").document().set(m.toCreateMap(uid)).await()
                        existingMemberEmails.add(key)
                        restoredCount++
                    }
                }
            }

            val existingBookKeys = userDoc(uid).collection("library_books").get().await().documents.map { d ->
                "${d.getString("refCode").orEmpty().trim().lowercase()}|${d.getString("title").orEmpty().trim().lowercase()}"
            }.toMutableSet()
            val libArr = root.optJSONArray("library_books")
            if (libArr != null) {
                for (i in 0 until libArr.length()) {
                    val obj = libArr.getJSONObject(i)
                    val bk = LibraryBookRecord(
                        title = obj.optString("title", ""),
                        refCode = obj.optString("refCode", "LIB-RST-${i + 1}"),
                        category = obj.optString("category", "General Reference"),
                        totalCopies = obj.optLong("totalCopies", 1L),
                        availableCopies = obj.optLong("availableCopies", 1L),
                        issuedCopies = obj.optLong("issuedCopies", 0L),
                        returnedCopies = obj.optLong("returnedCopies", 0L),
                        damagedOrMissingCopies = obj.optLong("damagedOrMissingCopies", 0L),
                        notes = obj.optString("notes", ""),
                        workspaceId = obj.optString("workspaceId", "default"),
                        archived = obj.optBoolean("archived", false)
                    )
                    val key = "${bk.refCode.trim().lowercase()}|${bk.title.trim().lowercase()}"
                    if (LibraryInventoryEngine.validateBookCounts(bk).first && key !in existingBookKeys) {
                        userDoc(uid).collection("library_books").document().set(bk.toCreateMap(uid)).await()
                        existingBookKeys.add(key)
                        restoredCount++
                    }
                }
            }

            // Step 4: Audit & Notification ONLY AFTER backend persistence succeeds
            logAuditInternal(
                uid = uid,
                action = "BACKUP_RESTORE",
                module = "BACKUP_MANAGER",
                targetRef = recRef.id,
                summary = "Verified restore completed ($restoredCount records; recovery point saved first)",
                previousVersionRef = "recovery@${recRef.id.take(8)}",
                newVersionRef = "restored@$restoredCount"
            )
            addNotificationRespectingPrefs(
                uid = uid,
                title = "Verified Restore Complete",
                body = "Restored $restoredCount records after saving pre-restore recovery point.",
                category = NotificationCategory.BACKUP
            )
            Result.success(restoredCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/restore")
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserRecords(): Result<Unit> {
        if (isLocalMode()) return localDelegate!!.deleteAllUserRecords(requireUserId())
        return try {
            val uid = requireUserId()
            val collections = listOf(
                "notes",
                "meetings",
                "activities",
                "decisions",
                "documents",
                "workspace_members",
                "notifications",
                "notebook_designs",
                "register_templates",
                "admin_workspaces",
                "column_templates",
                "admin_reports",
                "custom_registers",
                "report_designs",
                "library_books",
                "backup_records",
                "ai_assistant_sessions",
                "certificate_templates",
                "certificate_applications",
                "certificate_versions"
            )
            for (col in collections) {
                val docs = userDoc(uid).collection(col).get().await()
                docs.documents.forEach { it.reference.delete().await() }
            }
            logAuditInternal(uid, "DATA_PURGE", "SETTINGS", uid, "Deleted mutable workspace register records (financial, issued certificate, & audit trails preserved)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/purge")
            Result.failure(e)
        }
    }

    suspend fun deleteFullAccountAndData(): Result<Unit> {
        if (isLocalMode()) return localDelegate!!.deleteFullAccountAndData(requireUserId())
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Unauthenticated"))
            val uid = user.uid
            val collections = listOf(
                "notes",
                "meetings",
                "activities",
                "decisions",
                "documents",
                "workspace_members",
                "notifications",
                "notebook_designs",
                "register_templates",
                "admin_workspaces",
                "column_templates",
                "admin_reports",
                "custom_registers",
                "report_designs",
                "library_books",
                "backup_records",
                "system_logs",
                "ai_assistant_sessions",
                "certificate_templates",
                "certificate_applications",
                "certificate_approvals",
                "certificates",
                "certificate_versions"
            )
            val docsSnapshot = userDoc(uid).collection("documents").get().await()
            docsSnapshot.documents.forEach { d ->
                val vCode = d.getString("verificationCode")?.trim().orEmpty()
                if (vCode.length >= 8) {
                    runCatching { db.collection("public_verifications").document(vCode).delete().await() }
                }
            }
            val certsSnapshot = runCatching { userDoc(uid).collection("certificates").get().await() }.getOrNull()
            certsSnapshot?.documents?.forEach { c ->
                val cCode = c.getString("verificationCode")?.trim().orEmpty()
                if (cCode.length >= 8) {
                    runCatching { db.collection("certificate_verification").document(cCode).delete().await() }
                }
            }
            val phoneHash = runCatching { userDoc(uid).get().await().getString("phoneHash").orEmpty() }.getOrNull().orEmpty()
            if (phoneHash.length == 64) {
                runCatching { db.collection("phone_links").document(phoneHash).delete().await() }
            }
            for (col in collections) {
                val docs = userDoc(uid).collection(col).get().await()
                docs.documents.forEach { it.reference.delete().await() }
            }
            userDoc(uid).delete().await()
            user.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importLocalWorkspaceBundleToCloud(bundle: LocalWorkspaceBundle): Result<Int> {
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sign in with Google first"))
            val uid = user.uid
            var migrated = 0
            bundle.notes.filter { it.title.isNotBlank() }.forEach { note ->
                userDoc(uid).collection("notes").document().set(note.copy(id = "").toCreateMap(uid)).await()
                migrated++
            }
            bundle.meetings.filter { it.title.isNotBlank() }.forEach { mtg ->
                userDoc(uid).collection("meetings").document().set(mtg.copy(id = "").toCreateMap(uid)).await()
                migrated++
            }
            bundle.activities.filter { it.title.isNotBlank() }.forEach { act ->
                userDoc(uid).collection("activities").document().set(act.copy(id = "").toCreateMap(uid)).await()
                migrated++
            }
            bundle.transactions.filter { it.amountPaisa > 0L }.forEach { tx ->
                userDoc(uid).collection("financial_transactions").document().set(tx.copy(id = "").toCreateMap(uid)).await()
                migrated++
            }
            bundle.decisions.filter { it.title.isNotBlank() }.forEach { dec ->
                userDoc(uid).collection("decisions").document().set(dec.copy(id = "").toCreateMap(uid)).await()
                migrated++
            }
            bundle.documents.filter { it.title.isNotBlank() }.forEach { doc ->
                userDoc(uid).collection("documents").document().set(doc.copy(id = "").toCreateMap(uid)).await()
                migrated++
            }
            bundle.notebookDesigns.filter { it.coverTitle.isNotBlank() }.forEach { d ->
                userDoc(uid).collection("notebook_designs").document().set(d.copy(id = "").toCreateMap(uid)).await()
                migrated++
            }
            bundle.registerTemplates.filter { it.name.isNotBlank() }.forEach { t ->
                userDoc(uid).collection("register_templates").document().set(t.copy(id = "").toCreateMap(uid)).await()
                migrated++
            }
            bundle.adminWorkspaces.filter { it.name.isNotBlank() }.forEach { ws ->
                userDoc(uid).collection("admin_workspaces").document().set(ws.copy(id = "").toCreateMap(uid)).await()
                migrated++
            }
            bundle.columnTemplates.filter { it.name.isNotBlank() }.forEach { ct ->
                userDoc(uid).collection("column_templates").document().set(ct.copy(id = "").toCreateMap(uid)).await()
                migrated++
            }
            bundle.adminReports.filter { it.title.isNotBlank() }.forEach { rpt ->
                userDoc(uid).collection("admin_reports").document().set(rpt.copy(id = "").toCreateMap(uid)).await()
                migrated++
            }
            bundle.customRegisters.filter { it.name.isNotBlank() }.forEach { reg ->
                userDoc(uid).collection("custom_registers").document().set(reg.copy(id = "").toCreateMap(uid)).await()
                migrated++
            }
            bundle.reportDesigns.filter { it.title.isNotBlank() }.forEach { des ->
                userDoc(uid).collection("report_designs").document().set(des.copy(id = "").toCreateMap(uid)).await()
                migrated++
            }
            bundle.libraryBooks.filter { LibraryInventoryEngine.validateBookCounts(it).first }.forEach { bk ->
                userDoc(uid).collection("library_books").document().set(bk.copy(id = "").toCreateMap(uid)).await()
                migrated++
            }
            bundle.certificateTemplates.filter { it.name.isNotBlank() }.forEach { tpl ->
                userDoc(uid).collection("certificate_templates").document().set(tpl.copy(id = "").toCreateMap(uid)).await()
                migrated++
            }
            bundle.aiAssistantSessions.filter { it.privacyConsentAccepted }.forEach { sess ->
                userDoc(uid).collection("ai_assistant_sessions").document().set(sess.copy(id = "").toCreateMap(uid)).await()
                migrated++
            }
            bundle.profile?.let { localProf ->
                if (localProf.phoneMasked.isNotBlank() && localProf.phoneHash.length == 64) {
                    val norm = PhoneNormalizationResult(
                        valid = true,
                        e164 = "",
                        masked = localProf.phoneMasked,
                        phoneHash = localProf.phoneHash,
                        countryDialCode = "+880"
                    )
                    runCatching { claimPhoneLinkDocInternal(uid, norm, "LOCAL_SYNC", null) }
                    runCatching {
                        userDoc(uid).update(
                            mapOf(
                                "phoneMasked" to localProf.phoneMasked,
                                "phoneHash" to localProf.phoneHash,
                                "phoneVerified" to true,
                                "workspaceName" to localProf.workspaceName.ifBlank { "E-Register" },
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            logAuditInternal(uid, "CLOUD_SYNC_IMPORT", "SYNC", uid, "Migrated $migrated records from Mobile+Password workspace")
            Result.success(migrated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        fun buildBackupJsonPayload(
            ownerUid: String,
            notes: List<NoteRecord>,
            meetings: List<MeetingRecord>,
            activities: List<ActivityRecord>,
            transactions: List<FinancialTransaction>,
            decisions: List<DecisionTask>,
            documents: List<ArchiveDocument>,
            customRegisters: List<CustomRegisterSchema> = emptyList(),
            reportDesigns: List<CustomReportDesign> = emptyList(),
            adminWorkspaces: List<AdminWorkspace> = emptyList(),
            adminReports: List<AdminReport> = emptyList(),
            columnTemplates: List<ColumnTemplate> = emptyList(),
            registerTemplates: List<CustomRegisterTemplate> = emptyList(),
            members: List<WorkspaceMember> = emptyList(),
            libraryBooks: List<LibraryBookRecord> = emptyList(),
            profile: UserProfileSettings? = null
        ): Pair<String, String> {
            val root = JSONObject().apply {
                put("app", "E-Register")
                put("version", 3)
                put("ownerUid", ownerUid)
                put("exportedAtMillis", System.currentTimeMillis())
                put("sanitized", true)
                if (profile != null) {
                    // Strictly exclude any passwords, hashes, salts, auth tokens, or unmasked credentials
                    put("profile_config", JSONObject().apply {
                        put("displayName", profile.displayName)
                        put("workspaceName", profile.workspaceName)
                        put("workspaceLabel", profile.workspaceLabel)
                        put("role", profile.role)
                        put("language", profile.language)
                        put("themeMode", profile.themeMode)
                        put("openingBalancePaisa", profile.openingBalancePaisa)
                        put("retentionDays", profile.retentionDays)
                        put("sessionTimeoutMinutes", profile.sessionTimeoutMinutes)
                        put("phoneMasked", profile.phoneMasked)
                    })
                }
                put("notes", JSONArray().apply {
                    notes.forEach { n ->
                        put(JSONObject().apply {
                            put("sourceId", n.id)
                            put("title", n.title)
                            put("content", n.content)
                            put("category", n.category)
                            put("tags", JSONArray(n.tags))
                            put("templateName", n.templateName)
                            put("highlighted", n.highlighted)
                            put("favorite", n.favorite)
                            put("archived", n.archived)
                            put("dateLabel", n.dateLabel)
                        })
                    }
                })
                put("meetings", JSONArray().apply {
                    meetings.forEach { m ->
                        put(JSONObject().apply {
                            put("sourceId", m.id)
                            put("refNumber", m.refNumber)
                            put("title", m.title)
                            put("meetingDate", m.meetingDate)
                            put("startTime", m.startTime)
                            put("endTime", m.endTime)
                            put("location", m.location)
                            put("category", m.category)
                            put("agenda", m.agenda)
                            put("summary", m.summary)
                            put("decisions", m.decisions)
                            put("followUpTasks", m.followUpTasks)
                            put("aggregateAttendance", m.aggregateAttendance)
                            put("workspaceId", m.workspaceId)
                            put("archived", m.archived)
                        })
                    }
                })
                put("activities", JSONArray().apply {
                    activities.forEach { a ->
                        put(JSONObject().apply {
                            put("sourceId", a.id)
                            put("title", a.title)
                            put("activityDate", a.activityDate)
                            put("category", a.category)
                            put("description", a.description)
                            put("location", a.location)
                            put("relatedDocs", a.relatedDocs)
                            put("budgetRef", a.budgetRef)
                            put("activityCount", a.activityCount)
                            put("workspaceId", a.workspaceId)
                            put("status", a.status)
                        })
                    }
                })
                put("financial_transactions", JSONArray().apply {
                    transactions.forEach { t ->
                        put(JSONObject().apply {
                            put("sourceId", t.id)
                            put("txType", t.txType)
                            put("txDate", t.txDate)
                            put("reference", t.reference)
                            put("category", t.category)
                            put("amountPaisa", t.amountPaisa)
                            put("description", t.description)
                            put("receiptName", t.receiptName)
                        })
                    }
                })
                put("decisions", JSONArray().apply {
                    decisions.forEach { d ->
                        put(JSONObject().apply {
                            put("sourceId", d.id)
                            put("itemType", d.itemType)
                            put("refNumber", d.refNumber)
                            put("title", d.title)
                            put("decisionDate", d.decisionDate)
                            put("description", d.description)
                            put("responsibleRole", d.responsibleRole)
                            put("deadline", d.deadline)
                            put("status", d.status)
                        })
                    }
                })
                put("documents", JSONArray().apply {
                    documents.forEach { d ->
                        put(JSONObject().apply {
                            put("sourceId", d.id)
                            put("title", d.title)
                            put("category", d.category)
                            put("refNumber", d.refNumber)
                            put("description", d.description)
                            put("fileType", d.fileType)
                            put("fileSizeBytes", d.fileSizeBytes)
                            put("compressedSizeBytes", d.compressedSizeBytes)
                            put("contentHash", d.contentHash)
                            put("uploadDate", d.uploadDate)
                            put("uriString", d.uriString)
                            put("storageRemotePath", d.storageRemotePath)
                            put("workspaceId", d.workspaceId)
                            put("sharedScope", d.sharedScope)
                            put("archived", d.archived)
                        })
                    }
                })
                put("custom_registers", JSONArray().apply {
                    customRegisters.forEach { reg ->
                        put(JSONObject().apply {
                            put("sourceId", reg.id)
                            put("name", reg.name)
                            put("description", reg.description)
                            put("category", reg.category)
                            put("workspaceId", reg.workspaceId)
                            put("sharedScope", reg.sharedScope)
                            put("archived", reg.archived)
                            put("columns", JSONArray().apply {
                                reg.columns.forEach { col ->
                                    put(JSONObject().apply {
                                        put("key", col.key)
                                        put("labelBn", col.labelBn)
                                        put("labelEn", col.labelEn)
                                        put("fieldType", col.fieldType)
                                        put("widthWeight", col.widthWeight)
                                        put("required", col.required)
                                        put("formula", col.formula)
                                        put("dropdownOptions", JSONArray(col.dropdownOptions))
                                    })
                                }
                            })
                            put("rows", JSONArray().apply {
                                reg.rows.forEach { rowMap ->
                                    put(JSONObject(rowMap))
                                }
                            })
                        })
                    }
                })
                put("report_designs", JSONArray().apply {
                    reportDesigns.forEach { des ->
                        put(JSONObject().apply {
                            put("sourceId", des.id)
                            put("title", des.title)
                            put("subtitle", des.subtitle)
                            put("periodType", des.periodType)
                            put("periodLabel", des.periodLabel)
                            put("workspaceId", des.workspaceId)
                            put("workspaceCategory", des.workspaceCategory)
                            put("templateStyle", des.templateStyle)
                            put("paperSize", des.paperSize)
                            put("customWidthPt", des.customWidthPt)
                            put("customHeightPt", des.customHeightPt)
                            put("orientation", des.orientation)
                            put("headerText", des.headerText)
                            put("footerText", des.footerText)
                            put("showPageNumbers", des.showPageNumbers)
                            put("showSignatures", des.showSignatures)
                            put("notesAndRemarks", des.notesAndRemarks)
                        })
                    }
                })
                put("admin_workspaces", JSONArray().apply {
                    adminWorkspaces.forEach { ws ->
                        put(JSONObject().apply {
                            put("sourceId", ws.id)
                            put("name", ws.name)
                            put("code", ws.code)
                            put("level", ws.level)
                            put("description", ws.description)
                            put("deadlineDayOfMonth", ws.deadlineDayOfMonth)
                            put("weeklyDeadlineDay", ws.weeklyDeadlineDay)
                            put("authorizedEmails", JSONArray(ws.authorizedEmails))
                            put("active", ws.active)
                            put("archived", ws.archived)
                        })
                    }
                })
                put("admin_reports", JSONArray().apply {
                    adminReports.forEach { rpt ->
                        put(JSONObject().apply {
                            put("sourceId", rpt.id)
                            put("workspaceId", rpt.workspaceId)
                            put("workspaceName", rpt.workspaceName)
                            put("reportLevel", rpt.reportLevel)
                            put("periodType", rpt.periodType)
                            put("periodLabel", rpt.periodLabel)
                            put("startDate", rpt.startDate)
                            put("endDate", rpt.endDate)
                            put("title", rpt.title)
                            put("refNumber", rpt.refNumber)
                            put("status", rpt.status)
                            put("meetingsCount", rpt.meetingsCount)
                            put("activitiesCompleted", rpt.activitiesCompleted)
                            put("damagedOrMissingBooks", rpt.damagedOrMissingBooks)
                            put("openingBalancePaisa", rpt.openingBalancePaisa)
                            put("incomeEntries", JSONArray(rpt.incomeEntries.map { JSONObject(it.toMap()) }))
                            put("expenseEntries", JSONArray(rpt.expenseEntries.map { JSONObject(it.toMap()) }))
                            put("travelTripsCount", rpt.travelTripsCount)
                            put("travelDaysCount", rpt.travelDaysCount)
                            put("travelExpensePaisa", rpt.travelExpensePaisa)
                            put("travelNotes", rpt.travelNotes)
                            put("signatureConfigs", JSONArray(rpt.signatureConfigs.map { JSONObject(it.toMap()) }))
                        })
                    }
                })
                put("column_templates", JSONArray().apply {
                    columnTemplates.forEach { ct ->
                        put(JSONObject().apply {
                            put("sourceId", ct.id)
                            put("name", ct.name)
                            put("moduleScope", ct.moduleScope)
                        })
                    }
                })
                put("register_templates", JSONArray().apply {
                    registerTemplates.forEach { rt ->
                        put(JSONObject().apply {
                            put("sourceId", rt.id)
                            put("baseTemplateType", rt.baseTemplateType)
                            put("name", rt.name)
                            put("subtitle", rt.subtitle)
                            put("paperSize", rt.paperSize)
                            put("orientation", rt.orientation)
                            put("includeSignatures", rt.includeSignatures)
                            put("footerNote", rt.footerNote)
                            put("workspaceId", rt.workspaceId)
                        })
                    }
                })
                put("workspace_members", JSONArray().apply {
                    members.forEach { m ->
                        put(JSONObject().apply {
                            put("sourceId", m.id)
                            put("memberName", m.memberName)
                            put("memberEmail", m.memberEmail)
                            put("role", m.role)
                            put("active", m.active)
                        })
                    }
                })
                if (libraryBooks.isNotEmpty()) {
                    put("library_books", JSONArray().apply {
                        libraryBooks.forEach { bk ->
                            put(JSONObject().apply {
                                put("sourceId", bk.id)
                                put("title", bk.title)
                                put("refCode", bk.refCode)
                                put("category", bk.category)
                                put("totalCopies", bk.totalCopies)
                                put("availableCopies", bk.availableCopies)
                                put("issuedCopies", bk.issuedCopies)
                                put("returnedCopies", bk.returnedCopies)
                                put("damagedOrMissingCopies", bk.damagedOrMissingCopies)
                                put("notes", bk.notes)
                                put("workspaceId", bk.workspaceId)
                                put("archived", bk.archived)
                            })
                        }
                    })
                }
            }
            val checksum = Phase5Calculations.sha256Hex(canonicalBackupDigestInput(root))
            root.put("checksumSha256", checksum)
            return root.toString(2) to checksum
        }

        private fun canonicalBackupDigestInput(root: JSONObject): String = buildString {
            append(root.optString("app")).append('|')
            append(root.optInt("version")).append('|')
            append(root.optString("ownerUid")).append('|')
            fun appendArray(key: String, fields: List<String>) {
                val arr = root.optJSONArray(key) ?: JSONArray()
                append(key).append(':').append(arr.length()).append('[')
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    for (f in fields) {
                        append(f).append('=').append(obj.optString(f)).append(';')
                    }
                    append('|')
                }
                append(']')
            }
            appendArray("notes", listOf("title", "content", "category", "dateLabel"))
            appendArray("meetings", listOf("refNumber", "title", "meetingDate", "decisions", "workspaceId"))
            appendArray("activities", listOf("title", "activityDate", "category", "status", "workspaceId"))
            appendArray("financial_transactions", listOf("txType", "txDate", "reference", "amountPaisa"))
            appendArray("decisions", listOf("itemType", "refNumber", "title", "status"))
            appendArray("documents", listOf("title", "refNumber", "fileType", "workspaceId", "contentHash"))
            appendArray("custom_registers", listOf("name", "category", "workspaceId"))
            appendArray("report_designs", listOf("title", "periodType", "workspaceCategory", "paperSize"))
            appendArray("admin_workspaces", listOf("name", "code", "level", "deadlineDayOfMonth", "weeklyDeadlineDay"))
            appendArray("admin_reports", listOf("refNumber", "periodLabel", "workspaceId", "title", "status"))
            if (root.optInt("version", 2) >= 3) {
                appendArray("column_templates", listOf("name", "moduleScope"))
                appendArray("register_templates", listOf("name", "baseTemplateType", "workspaceId"))
                appendArray("workspace_members", listOf("memberName", "memberEmail", "role"))
                if (root.has("library_books")) {
                    appendArray("library_books", listOf("refCode", "title", "category", "totalCopies"))
                }
            }
        }

        fun verifyWorkspaceBackupJson(
            jsonText: String,
            expectedUid: String
        ): BackupVerificationResult {
            return try {
                val root = JSONObject(jsonText)
                val version = root.optInt("version", 1)
                val declaredOwner = root.optString("ownerUid", "")
                val accountCompatible = declaredOwner.isBlank() || declaredOwner == expectedUid
                val declaredSha = root.optString("checksumSha256", "")
                val computedSha = Phase5Calculations.sha256Hex(canonicalBackupDigestInput(root))
                val checksumMatched = if (declaredSha.isBlank()) {
                    version < 2
                } else {
                    declaredSha.equals(computedSha, ignoreCase = true)
                }
                val preview = BackupRestorePreview(
                    notesCount = root.optJSONArray("notes")?.length() ?: 0,
                    meetingsCount = root.optJSONArray("meetings")?.length() ?: 0,
                    activitiesCount = root.optJSONArray("activities")?.length() ?: 0,
                    transactionsCount = root.optJSONArray("financial_transactions")?.length() ?: 0,
                    decisionsCount = root.optJSONArray("decisions")?.length() ?: 0,
                    documentsCount = root.optJSONArray("documents")?.length() ?: 0,
                    customRegistersCount = root.optJSONArray("custom_registers")?.length() ?: 0,
                    reportDesignsCount = root.optJSONArray("report_designs")?.length() ?: 0,
                    adminWorkspacesCount = root.optJSONArray("admin_workspaces")?.length() ?: 0,
                    adminReportsCount = root.optJSONArray("admin_reports")?.length() ?: 0,
                    columnTemplatesCount = root.optJSONArray("column_templates")?.length() ?: 0,
                    registerTemplatesCount = root.optJSONArray("register_templates")?.length() ?: 0,
                    membersCount = root.optJSONArray("workspace_members")?.length() ?: 0,
                    libraryBooksCount = root.optJSONArray("library_books")?.length() ?: 0,
                    profileIncluded = root.has("profile_config")
                )
                val error = when {
                    !accountCompatible -> "Backup belongs to a different account."
                    !checksumMatched -> "SHA-256 integrity verification failed (backup may be corrupted or tampered)."
                    else -> ""
                }
                BackupVerificationResult(
                    isValid = accountCompatible && checksumMatched,
                    checksumMatched = checksumMatched,
                    accountCompatible = accountCompatible,
                    computedSha256 = computedSha,
                    declaredSha256 = declaredSha,
                    schemaVersion = version,
                    errorMessage = error,
                    preview = preview
                )
            } catch (e: Exception) {
                BackupVerificationResult(
                    isValid = false,
                    checksumMatched = false,
                    accountCompatible = false,
                    computedSha256 = "",
                    declaredSha256 = "",
                    schemaVersion = 0,
                    errorMessage = "Invalid JSON backup format: ${e.localizedMessage ?: "parse error"}"
                )
            }
        }
    }
}
