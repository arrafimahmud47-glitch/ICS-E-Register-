package com.example.data.local

import android.content.Context
import com.example.data.model.ActivityRecord
import com.example.data.model.AdminReport
import com.example.data.model.AdminWorkspace
import com.example.data.model.AppNotification
import com.example.data.model.ArchiveDocument
import com.example.data.model.AuditLogEntry
import com.example.data.model.BackupRecord
import com.example.data.model.BuilderColumnSpec
import com.example.data.model.ColumnTemplate
import com.example.data.model.CustomRegisterSchema
import com.example.data.model.CustomRegisterTemplate
import com.example.data.model.CustomReportDesign
import com.example.data.model.DecisionTask
import com.example.data.model.DocumentVerificationReceipt
import com.example.data.model.FinancialTransaction
import com.example.data.model.LibraryBookRecord
import com.example.data.model.MeetingRecord
import com.example.data.model.NoteRecord
import com.example.data.model.NotebookDesignConfig
import com.example.data.model.NotificationCategory
import com.example.data.model.ReportColumnDefinition
import com.example.data.model.ReportExpenseRow
import com.example.data.model.ReportIncomeRow
import com.example.data.model.ReportSignatureEntry
import com.example.data.model.SystemMaintenanceLog
import com.example.data.model.UserProfileSettings
import com.example.data.model.UserRole
import com.example.data.model.AiAssistantSession
import com.example.data.model.AiChatTurn
import com.example.data.model.CertificateApplication
import com.example.data.model.CertificateApproval
import com.example.data.model.CertificateAuditLog
import com.example.data.model.CertificateRecord
import com.example.data.model.CertificateTemplate
import com.example.data.model.CertificateVerificationRecord
import com.example.data.model.CertificateVersion
import com.example.data.model.WorkspaceMember
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class LocalWorkspaceBundle(
    val profile: UserProfileSettings? = null,
    val notes: List<NoteRecord> = emptyList(),
    val meetings: List<MeetingRecord> = emptyList(),
    val activities: List<ActivityRecord> = emptyList(),
    val transactions: List<FinancialTransaction> = emptyList(),
    val decisions: List<DecisionTask> = emptyList(),
    val documents: List<ArchiveDocument> = emptyList(),
    val members: List<WorkspaceMember> = emptyList(),
    val auditLogs: List<AuditLogEntry> = emptyList(),
    val notifications: List<AppNotification> = emptyList(),
    val notebookDesigns: List<NotebookDesignConfig> = emptyList(),
    val registerTemplates: List<CustomRegisterTemplate> = emptyList(),
    val adminWorkspaces: List<AdminWorkspace> = emptyList(),
    val columnTemplates: List<ColumnTemplate> = emptyList(),
    val adminReports: List<AdminReport> = emptyList(),
    val customRegisters: List<CustomRegisterSchema> = emptyList(),
    val reportDesigns: List<CustomReportDesign> = emptyList(),
    val backupRecords: List<BackupRecord> = emptyList(),
    val systemLogs: List<SystemMaintenanceLog> = emptyList(),
    val libraryBooks: List<LibraryBookRecord> = emptyList(),
    val aiAssistantSessions: List<AiAssistantSession> = emptyList(),
    val certificateTemplates: List<CertificateTemplate> = emptyList(),
    val certificateApplications: List<CertificateApplication> = emptyList(),
    val certificateApprovals: List<CertificateApproval> = emptyList(),
    val certificates: List<CertificateRecord> = emptyList(),
    val certificateVersions: List<CertificateVersion> = emptyList(),
    val certificateAuditLogs: List<CertificateAuditLog> = emptyList(),
    val certificateVerifications: Map<String, CertificateVerificationRecord> = emptyMap(),
    val verifications: Map<String, DocumentVerificationReceipt> = emptyMap()
)

class LocalAccountWorkspaceStore(context: Context) {
    private val appContext = context.applicationContext
    private val rootDir: File
        get() = File(appContext.filesDir, "local_accounts").apply { mkdirs() }

    private val lock = Any()
    private val stateMap = ConcurrentHashMap<String, MutableStateFlow<LocalWorkspaceBundle>>()

    private fun workspaceFile(uid: String): File {
        val safe = uid.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val dir = File(rootDir, safe).apply { mkdirs() }
        return File(dir, "workspace.json")
    }

    private fun flowFor(uid: String): MutableStateFlow<LocalWorkspaceBundle> {
        return stateMap.getOrPut(uid) {
            MutableStateFlow(loadFromDisk(uid))
        }
    }

    fun observe(uid: String): Flow<LocalWorkspaceBundle> = flowFor(uid)

    fun snapshot(uid: String): LocalWorkspaceBundle = flowFor(uid).value

    fun mutate(uid: String, transform: (LocalWorkspaceBundle) -> LocalWorkspaceBundle): LocalWorkspaceBundle {
        synchronized(lock) {
            val flow = flowFor(uid)
            val updated = transform(flow.value)
            flow.value = updated
            saveToDisk(uid, updated)
            return updated
        }
    }

    fun newId(prefix: String = "loc"): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    fun nowTs(): Timestamp = Timestamp(Date())

    fun deleteWorkspace(uid: String) {
        synchronized(lock) {
            stateMap.remove(uid)
            val safe = uid.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            File(rootDir, safe).deleteRecursively()
        }
    }

    private fun saveToDisk(uid: String, bundle: LocalWorkspaceBundle) {
        try {
            val root = JSONObject().apply {
                bundle.profile?.let { p ->
                    put("profile", JSONObject().apply {
                        put("id", p.id)
                        put("userId", p.userId)
                        put("displayName", p.displayName)
                        put("email", p.email)
                        put("role", p.role)
                        put("workspaceName", p.workspaceName)
                        put("workspaceLabel", p.workspaceLabel)
                        put("language", p.language)
                        put("themeMode", p.themeMode)
                        put("openingBalancePaisa", p.openingBalancePaisa)
                        put("mfaEnabled", p.mfaEnabled)
                        put("notifyTasks", p.notifyTasks)
                        put("notifyDeadlines", p.notifyDeadlines)
                        put("notifyBackup", p.notifyBackup)
                        put("notifySync", p.notifySync)
                        put("notifyDocs", p.notifyDocs)
                        put("notifyWorkflow", p.notifyWorkflow)
                        put("notifyMaintenance", p.notifyMaintenance)
                        put("autoBackupEnabled", p.autoBackupEnabled)
                        put("autoReportReminderEnabled", p.autoReportReminderEnabled)
                        put("storageSoftLimitMb", p.storageSoftLimitMb)
                        put("retentionDays", p.retentionDays)
                        put("sessionTimeoutMinutes", p.sessionTimeoutMinutes)
                        put("phoneMasked", p.phoneMasked)
                        put("phoneHash", p.phoneHash)
                        put("phoneVerified", p.phoneVerified)
                        put("authProviders", JSONArray(p.authProviders))
                        put("createdAtMs", p.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                        put("updatedAtMs", p.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                    })
                }
                put("notes", JSONArray().apply {
                    bundle.notes.forEach { n ->
                        put(JSONObject().apply {
                            put("id", n.id)
                            put("userId", n.userId)
                            put("title", n.title)
                            put("content", n.content)
                            put("category", n.category)
                            put("tags", JSONArray(n.tags))
                            put("templateName", n.templateName)
                            put("highlighted", n.highlighted)
                            put("favorite", n.favorite)
                            put("archived", n.archived)
                            put("dateLabel", n.dateLabel)
                            put("createdAtMs", n.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", n.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("meetings", JSONArray().apply {
                    bundle.meetings.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id); put("userId", m.userId); put("refNumber", m.refNumber)
                            put("title", m.title); put("meetingDate", m.meetingDate)
                            put("startTime", m.startTime); put("endTime", m.endTime)
                            put("location", m.location); put("category", m.category)
                            put("agenda", m.agenda); put("summary", m.summary)
                            put("decisions", m.decisions); put("followUpTasks", m.followUpTasks)
                            put("aggregateAttendance", m.aggregateAttendance); put("workspaceId", m.workspaceId)
                            put("attachments", JSONArray(m.attachments)); put("archived", m.archived)
                            put("createdAtMs", m.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", m.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("activities", JSONArray().apply {
                    bundle.activities.forEach { a ->
                        put(JSONObject().apply {
                            put("id", a.id); put("userId", a.userId); put("title", a.title)
                            put("activityDate", a.activityDate); put("category", a.category)
                            put("description", a.description); put("location", a.location)
                            put("relatedDocs", a.relatedDocs); put("budgetRef", a.budgetRef)
                            put("activityCount", a.activityCount); put("workspaceId", a.workspaceId)
                            put("status", a.status)
                            put("createdAtMs", a.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", a.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("transactions", JSONArray().apply {
                    bundle.transactions.forEach { t ->
                        put(JSONObject().apply {
                            put("id", t.id); put("userId", t.userId); put("txType", t.txType)
                            put("txDate", t.txDate); put("reference", t.reference); put("category", t.category)
                            put("amountPaisa", t.amountPaisa); put("description", t.description)
                            put("receiptName", t.receiptName); put("correctionNote", t.correctionNote)
                            put("revisionCount", t.revisionCount)
                            put("createdAtMs", t.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", t.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("decisions", JSONArray().apply {
                    bundle.decisions.forEach { d ->
                        put(JSONObject().apply {
                            put("id", d.id); put("userId", d.userId); put("itemType", d.itemType)
                            put("refNumber", d.refNumber); put("title", d.title); put("decisionDate", d.decisionDate)
                            put("description", d.description); put("responsibleRole", d.responsibleRole)
                            put("deadline", d.deadline); put("status", d.status)
                            put("createdAtMs", d.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", d.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("documents", JSONArray().apply {
                    bundle.documents.forEach { d ->
                        put(JSONObject().apply {
                            put("id", d.id); put("userId", d.userId); put("title", d.title)
                            put("category", d.category); put("refNumber", d.refNumber); put("description", d.description)
                            put("fileType", d.fileType); put("fileSizeBytes", d.fileSizeBytes)
                            put("compressedSizeBytes", d.compressedSizeBytes); put("contentHash", d.contentHash)
                            put("uploadDate", d.uploadDate); put("uriString", d.uriString)
                            put("storageRemotePath", d.storageRemotePath); put("workspaceId", d.workspaceId)
                            put("sharedScope", d.sharedScope); put("languageCode", d.languageCode)
                            put("approvalStatus", d.approvalStatus); put("verificationCode", d.verificationCode)
                            put("approvedByLabel", d.approvedByLabel); put("approvedAtLabel", d.approvedAtLabel)
                            put("versionNumber", d.versionNumber); put("previousVersionRef", d.previousVersionRef)
                            put("revisionHistory", JSONArray(d.revisionHistory))
                            put("documentVersions", JSONArray(d.documentVersions.map { JSONObject(it) }))
                            put("isFinancialLocked", d.isFinancialLocked); put("archived", d.archived)
                            put("createdAtMs", d.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", d.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("members", JSONArray().apply {
                    bundle.members.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id); put("userId", m.userId); put("memberName", m.memberName)
                            put("memberEmail", m.memberEmail); put("role", m.role); put("active", m.active)
                            put("createdAtMs", m.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", m.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("auditLogs", JSONArray().apply {
                    bundle.auditLogs.forEach { l ->
                        put(JSONObject().apply {
                            put("id", l.id); put("userId", l.userId); put("action", l.action)
                            put("module", l.module); put("targetRef", l.targetRef); put("summary", l.summary)
                            put("actorEmail", l.actorEmail); put("previousVersionRef", l.previousVersionRef)
                            put("newVersionRef", l.newVersionRef)
                            put("createdAtMs", l.createdAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("notifications", JSONArray().apply {
                    bundle.notifications.forEach { n ->
                        put(JSONObject().apply {
                            put("id", n.id); put("userId", n.userId); put("title", n.title)
                            put("body", n.body); put("category", n.category); put("read", n.read)
                            put("createdAtMs", n.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", n.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("notebookDesigns", JSONArray().apply {
                    bundle.notebookDesigns.forEach { d ->
                        put(JSONObject().apply {
                            put("id", d.id); put("userId", d.userId); put("presetKey", d.presetKey)
                            put("coverTitle", d.coverTitle); put("coverSubtitle", d.coverSubtitle)
                            put("paperSize", d.paperSize); put("orientation", d.orientation)
                            put("pageStyle", d.pageStyle); put("primaryColorHex", d.primaryColorHex)
                            put("accentColorHex", d.accentColorHex); put("fontSizePt", d.fontSizePt)
                            put("marginPt", d.marginPt); put("pageHeading", d.pageHeading)
                            put("footerText", d.footerText); put("showDateField", d.showDateField)
                            put("showPageNumbers", d.showPageNumbers); put("includeCoverPage", d.includeCoverPage)
                            put("createdAtMs", d.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", d.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("registerTemplates", JSONArray().apply {
                    bundle.registerTemplates.forEach { t ->
                        put(JSONObject().apply {
                            put("id", t.id); put("userId", t.userId); put("baseTemplateType", t.baseTemplateType)
                            put("name", t.name); put("subtitle", t.subtitle); put("paperSize", t.paperSize)
                            put("orientation", t.orientation); put("includeSignatures", t.includeSignatures)
                            put("footerNote", t.footerNote); put("workspaceId", t.workspaceId)
                            put("createdAtMs", t.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", t.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("adminWorkspaces", JSONArray().apply {
                    bundle.adminWorkspaces.forEach { w ->
                        put(JSONObject().apply {
                            put("id", w.id); put("userId", w.userId); put("name", w.name)
                            put("code", w.code); put("level", w.level)
                            put("parentWorkspaceName", w.parentWorkspaceName); put("description", w.description)
                            put("deadlineDayOfMonth", w.deadlineDayOfMonth); put("weeklyDeadlineDay", w.weeklyDeadlineDay)
                            put("authorizedEmails", JSONArray(w.authorizedEmails))
                            put("active", w.active); put("archived", w.archived)
                            put("createdAtMs", w.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", w.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("columnTemplates", JSONArray().apply {
                    bundle.columnTemplates.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id); put("userId", c.userId); put("name", c.name); put("moduleScope", c.moduleScope)
                            put("columns", JSONArray(c.columns.map { JSONObject(it.toMap()) }))
                            put("createdAtMs", c.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", c.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("adminReports", JSONArray().apply {
                    bundle.adminReports.forEach { r ->
                        put(JSONObject().apply {
                            put("id", r.id); put("userId", r.userId); put("workspaceId", r.workspaceId)
                            put("workspaceName", r.workspaceName); put("reportLevel", r.reportLevel)
                            put("periodType", r.periodType); put("periodLabel", r.periodLabel)
                            put("startDate", r.startDate); put("endDate", r.endDate)
                            put("submissionDeadline", r.submissionDeadline); put("title", r.title)
                            put("refNumber", r.refNumber); put("reportingDesk", r.reportingDesk)
                            put("preparedByRole", r.preparedByRole); put("includeBismillahHeader", r.includeBismillahHeader)
                            put("status", r.status); put("reviewerComments", r.reviewerComments)
                            put("submittedDateLabel", r.submittedDateLabel); put("reviewedDateLabel", r.reviewedDateLabel)
                            put("revisionHistory", JSONArray(r.revisionHistory))
                            put("generalSummary", r.generalSummary); put("meetingsCount", r.meetingsCount)
                            put("totalAggregateAttendance", r.totalAggregateAttendance); put("resolutionsCount", r.resolutionsCount)
                            put("meetingHighlights", r.meetingHighlights)
                            put("activitiesTarget", r.activitiesTarget); put("activitiesCompleted", r.activitiesCompleted)
                            put("activitiesInProgress", r.activitiesInProgress); put("activityHighlights", r.activityHighlights)
                            put("eduSessionsCount", r.eduSessionsCount); put("eduWorkshopsCount", r.eduWorkshopsCount)
                            put("eduTarget", r.eduTarget); put("eduAchieved", r.eduAchieved); put("eduNotes", r.eduNotes)
                            put("publicationsDistributed", r.publicationsDistributed); put("circularsIssued", r.circularsIssued)
                            put("documentsArchivedCount", r.documentsArchivedCount); put("distributionNotes", r.distributionNotes)
                            put("officeDeskDays", r.officeDeskDays); put("administrativeReviewsCount", r.administrativeReviewsCount)
                            put("administrativeInitiatives", r.administrativeInitiatives)
                            put("booksAvailable", r.booksAvailable); put("booksIssued", r.booksIssued)
                            put("booksReturned", r.booksReturned); put("damagedOrMissingBooks", r.damagedOrMissingBooks)
                            put("readingResourcesCount", r.readingResourcesCount)
                            put("eduDocumentsArchived", r.eduDocumentsArchived)
                            put("openingBalancePaisa", r.openingBalancePaisa)
                            put("incomeEntries", JSONArray(r.incomeEntries.map { JSONObject(it.toMap()) }))
                            put("expenseEntries", JSONArray(r.expenseEntries.map { JSONObject(it.toMap()) }))
                            put("welfareProgramsCount", r.welfareProgramsCount); put("welfareAllocationPaisa", r.welfareAllocationPaisa)
                            put("welfareNotes", r.welfareNotes)
                            put("travelTripsCount", r.travelTripsCount); put("travelDaysCount", r.travelDaysCount)
                            put("travelExpensePaisa", r.travelExpensePaisa); put("travelNotes", r.travelNotes)
                            put("challengesFaced", r.challengesFaced)
                            put("opportunitiesIdentified", r.opportunitiesIdentified); put("proposedActions", r.proposedActions)
                            put("assignedResponsibilitiesSummary", r.assignedResponsibilitiesSummary)
                            put("pendingTasksCount", r.pendingTasksCount); put("completedTasksCount", r.completedTasksCount)
                            put("previousPeriodValue", r.previousPeriodValue); put("currentPeriodValue", r.currentPeriodValue)
                            put("targetValue", r.targetValue); put("achievementValue", r.achievementValue)
                            put("annualHighlights", r.annualHighlights)
                            put("attachmentRefs", JSONArray(r.attachmentRefs))
                            put("columnTemplateId", r.columnTemplateId)
                            put("customColumnRows", JSONArray(r.customColumnRows.map { JSONObject(it) }))
                            put("signatureConfigs", JSONArray(r.signatureConfigs.map { JSONObject(it.toMap()) }))
                            put("isRevision", r.isRevision); put("revisionNote", r.revisionNote)
                            put("createdAtMs", r.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", r.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("customRegisters", JSONArray().apply {
                    bundle.customRegisters.forEach { reg ->
                        put(JSONObject().apply {
                            put("id", reg.id); put("userId", reg.userId); put("name", reg.name)
                            put("description", reg.description); put("category", reg.category)
                            put("workspaceId", reg.workspaceId); put("sharedScope", reg.sharedScope)
                            put("archived", reg.archived)
                            put("columns", JSONArray(reg.columns.map { JSONObject(it.toMap()) }))
                            put("rows", JSONArray(reg.rows.map { JSONObject(it) }))
                            put("createdAtMs", reg.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", reg.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("reportDesigns", JSONArray().apply {
                    bundle.reportDesigns.forEach { d ->
                        put(JSONObject().apply {
                            put("id", d.id); put("userId", d.userId); put("title", d.title); put("subtitle", d.subtitle)
                            put("periodType", d.periodType); put("periodLabel", d.periodLabel)
                            put("startDate", d.startDate); put("endDate", d.endDate)
                            put("workspaceId", d.workspaceId); put("workspaceCategory", d.workspaceCategory)
                            put("templateStyle", d.templateStyle)
                            put("includedSections", JSONArray(d.includedSections))
                            put("columnHeadings", JSONArray(d.columnHeadings))
                            put("tableWidthWeights", JSONArray(d.tableWidthWeights))
                            put("paperSize", d.paperSize); put("customWidthPt", d.customWidthPt)
                            put("customHeightPt", d.customHeightPt); put("orientation", d.orientation)
                            put("headerText", d.headerText); put("footerText", d.footerText)
                            put("showPageNumbers", d.showPageNumbers); put("showSignatures", d.showSignatures)
                            put("signatureLabels", JSONArray(d.signatureLabels))
                            put("signatureConfigs", JSONArray(d.signatureConfigs.map { JSONObject(it.toMap()) }))
                            put("notesAndRemarks", d.notesAndRemarks)
                            put("includeBismillahOptional", d.includeBismillahOptional)
                            put("archived", d.archived)
                            put("createdAtMs", d.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", d.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("backupRecords", JSONArray().apply {
                    bundle.backupRecords.forEach { b ->
                        put(JSONObject().apply {
                            put("id", b.id); put("userId", b.userId); put("backupType", b.backupType)
                            put("format", b.format); put("status", b.status); put("checksumSha256", b.checksumSha256)
                            put("schemaVersion", b.schemaVersion); put("recordCount", b.recordCount)
                            put("sizeBytes", b.sizeBytes); put("summaryNote", b.summaryNote)
                            put("createdAtMs", b.createdAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("systemLogs", JSONArray().apply {
                    bundle.systemLogs.forEach { s ->
                        put(JSONObject().apply {
                            put("id", s.id); put("userId", s.userId); put("module", s.module)
                            put("severity", s.severity); put("message", s.message)
                            put("retryCount", s.retryCount); put("resolved", s.resolved)
                            put("createdAtMs", s.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", s.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("libraryBooks", JSONArray().apply {
                    bundle.libraryBooks.forEach { bk ->
                        put(JSONObject().apply {
                            put("id", bk.id); put("userId", bk.userId); put("title", bk.title)
                            put("refCode", bk.refCode); put("category", bk.category)
                            put("totalCopies", bk.totalCopies); put("availableCopies", bk.availableCopies)
                            put("issuedCopies", bk.issuedCopies); put("returnedCopies", bk.returnedCopies)
                            put("damagedOrMissingCopies", bk.damagedOrMissingCopies); put("notes", bk.notes)
                            put("workspaceId", bk.workspaceId); put("archived", bk.archived)
                            put("createdAtMs", bk.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", bk.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("verifications", JSONObject().apply {
                    bundle.verifications.forEach { (code, v) ->
                        put(code, JSONObject().apply {
                            put("id", v.id); put("verificationCode", v.verificationCode)
                            put("documentId", v.documentId); put("ownerUid", v.ownerUid)
                            put("publicTitle", v.publicTitle); put("docVersion", v.docVersion)
                            put("approvalStatus", v.approvalStatus); put("issueDateLabel", v.issueDateLabel)
                            put("sha256Hash", v.sha256Hash); put("approvingAccountLabel", v.approvingAccountLabel)
                            put("createdAtMs", v.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", v.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("aiAssistantSessions", JSONArray().apply {
                    bundle.aiAssistantSessions.forEach { s ->
                        put(JSONObject().apply {
                            put("id", s.id); put("userId", s.userId); put("title", s.title)
                            put("mode", s.mode); put("language", s.language)
                            put("privacyConsentAccepted", s.privacyConsentAccepted)
                            put("turns", JSONArray(s.turns.map { JSONObject(it) }))
                            put("lastPromptSummary", s.lastPromptSummary); put("archived", s.archived)
                            put("createdAtMs", s.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", s.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("certificateTemplates", JSONArray().apply {
                    bundle.certificateTemplates.forEach { t ->
                        put(JSONObject().apply {
                            put("id", t.id); put("userId", t.userId); put("name", t.name)
                            put("category", t.category); put("style", t.style); put("language", t.language)
                            put("titleBn", t.titleBn); put("titleEn", t.titleEn)
                            put("bodyTemplateBn", t.bodyTemplateBn); put("bodyTemplateEn", t.bodyTemplateEn)
                            put("primaryColorHex", t.primaryColorHex); put("accentColorHex", t.accentColorHex)
                            put("defaultPaperSize", t.defaultPaperSize); put("defaultOrientation", t.defaultOrientation)
                            put("requiredApprovalsCount", t.requiredApprovalsCount); put("archived", t.archived)
                            put("createdAtMs", t.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", t.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("certificateApplications", JSONArray().apply {
                    bundle.certificateApplications.forEach { a ->
                        put(JSONObject().apply {
                            put("id", a.id); put("userId", a.userId); put("workspaceId", a.workspaceId)
                            put("templateId", a.templateId); put("category", a.category)
                            put("recipientDisplayName", a.recipientDisplayName); put("recipientOrgUnit", a.recipientOrgUnit)
                            put("title", a.title); put("achievementSummary", a.achievementSummary)
                            put("periodLabel", a.periodLabel); put("sourceReportId", a.sourceReportId)
                            put("eligibilityScore", a.eligibilityScore); put("eligibilityPassed", a.eligibilityPassed)
                            put("eligibilityNotes", a.eligibilityNotes)
                            put("requiredApprovalsCount", a.requiredApprovalsCount)
                            put("approvalsCompletedCount", a.approvalsCompletedCount)
                            put("status", a.status); put("rejectionReason", a.rejectionReason)
                            put("issuedCertificateId", a.issuedCertificateId)
                            put("createdAtMs", a.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", a.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("certificateApprovals", JSONArray().apply {
                    bundle.certificateApprovals.forEach { ap ->
                        put(JSONObject().apply {
                            put("id", ap.id); put("userId", ap.userId); put("applicationId", ap.applicationId)
                            put("levelIndex", ap.levelIndex); put("approverName", ap.approverName)
                            put("approverDesignation", ap.approverDesignation); put("decision", ap.decision)
                            put("decisionNote", ap.decisionNote); put("signedDate", ap.signedDate)
                            put("signatureImageData", ap.signatureImageData)
                            put("createdAtMs", ap.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", ap.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("certificates", JSONArray().apply {
                    bundle.certificates.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id); put("userId", c.userId); put("workspaceId", c.workspaceId)
                            put("applicationId", c.applicationId); put("templateId", c.templateId)
                            put("certificateNumber", c.certificateNumber); put("verificationCode", c.verificationCode)
                            put("category", c.category); put("recipientDisplayName", c.recipientDisplayName)
                            put("recipientOrgUnit", c.recipientOrgUnit); put("title", c.title)
                            put("description", c.description); put("periodLabel", c.periodLabel)
                            put("issuingDate", c.issuingDate); put("language", c.language)
                            put("issuedFromApprovalCount", c.issuedFromApprovalCount)
                            put("approverSignatures", JSONArray(c.approverSignatures.map { JSONObject(it) }))
                            put("sha256Digest", c.sha256Digest); put("status", c.status)
                            put("revokedReason", c.revokedReason); put("supersededByCertId", c.supersededByCertId)
                            put("createdAtMs", c.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", c.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("certificateVersions", JSONArray().apply {
                    bundle.certificateVersions.forEach { v ->
                        put(JSONObject().apply {
                            put("id", v.id); put("userId", v.userId); put("certificateId", v.certificateId)
                            put("versionNumber", v.versionNumber); put("style", v.style)
                            put("language", v.language); put("paperSize", v.paperSize)
                            put("orientation", v.orientation); put("primaryColorHex", v.primaryColorHex)
                            put("accentColorHex", v.accentColorHex); put("borderStyle", v.borderStyle)
                            put("fontStyle", v.fontStyle); put("sealStyle", v.sealStyle)
                            put("customSubtitle", v.customSubtitle); put("headerNote", v.headerNote)
                            put("footerNote", v.footerNote); put("showQrCode", v.showQrCode)
                            put("showSignatures", v.showSignatures)
                            put("createdAtMs", v.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", v.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("certificateAuditLogs", JSONArray().apply {
                    bundle.certificateAuditLogs.forEach { l ->
                        put(JSONObject().apply {
                            put("id", l.id); put("userId", l.userId); put("action", l.action)
                            put("targetType", l.targetType); put("targetId", l.targetId)
                            put("summary", l.summary); put("actorLabel", l.actorLabel)
                            put("createdAtMs", l.createdAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
                put("certificateVerifications", JSONObject().apply {
                    bundle.certificateVerifications.forEach { (code, v) ->
                        put(code, JSONObject().apply {
                            put("id", v.id); put("certCode", v.certCode)
                            put("certificateNumber", v.certificateNumber); put("certificateId", v.certificateId)
                            put("ownerUid", v.ownerUid); put("recipientLabel", v.recipientLabel)
                            put("category", v.category); put("title", v.title)
                            put("issuingDate", v.issuingDate); put("status", v.status)
                            put("sha256Digest", v.sha256Digest)
                            put("createdAtMs", v.createdAt?.toDate()?.time ?: 0L)
                            put("updatedAtMs", v.updatedAt?.toDate()?.time ?: 0L)
                        })
                    }
                })
            }
            workspaceFile(uid).writeText(root.toString())
        } catch (_: Exception) {
        }
    }

    private fun tsOrNull(ms: Long): Timestamp? = if (ms > 0L) Timestamp(Date(ms)) else null

    private fun jsonStringList(arr: JSONArray?): List<String> =
        if (arr == null) emptyList() else (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }

    private fun jsonLongList(arr: JSONArray?): List<Long> =
        if (arr == null) emptyList() else (0 until arr.length()).map { arr.optLong(it) }

    private fun loadFromDisk(uid: String): LocalWorkspaceBundle {
        val f = workspaceFile(uid)
        if (!f.exists()) return LocalWorkspaceBundle()
        return try {
            val root = JSONObject(f.readText())
            val pObj = root.optJSONObject("profile")
            val profile = pObj?.let { o ->
                UserProfileSettings(
                    id = o.optString("id", uid),
                    userId = o.optString("userId", uid),
                    displayName = o.optString("displayName", "User"),
                    email = o.optString("email", ""),
                    role = o.optString("role", UserRole.ADMIN.name),
                    workspaceName = o.optString("workspaceName", "Central Register"),
                    workspaceLabel = o.optString("workspaceLabel", "Primary Workspace"),
                    language = o.optString("language", "bn"),
                    themeMode = o.optString("themeMode", "LIGHT"),
                    openingBalancePaisa = o.optLong("openingBalancePaisa", 0L),
                    mfaEnabled = o.optBoolean("mfaEnabled", false),
                    notifyTasks = o.optBoolean("notifyTasks", true),
                    notifyDeadlines = o.optBoolean("notifyDeadlines", true),
                    notifyBackup = o.optBoolean("notifyBackup", true),
                    notifySync = o.optBoolean("notifySync", true),
                    notifyDocs = o.optBoolean("notifyDocs", true),
                    notifyWorkflow = o.optBoolean("notifyWorkflow", true),
                    notifyMaintenance = o.optBoolean("notifyMaintenance", true),
                    autoBackupEnabled = o.optBoolean("autoBackupEnabled", false),
                    autoReportReminderEnabled = o.optBoolean("autoReportReminderEnabled", true),
                    storageSoftLimitMb = o.optLong("storageSoftLimitMb", 250L),
                    retentionDays = o.optLong("retentionDays", 365L),
                    sessionTimeoutMinutes = o.optLong("sessionTimeoutMinutes", 60L),
                    phoneMasked = o.optString("phoneMasked", ""),
                    phoneHash = o.optString("phoneHash", ""),
                    phoneVerified = o.optBoolean("phoneVerified", false),
                    authProviders = jsonStringList(o.optJSONArray("authProviders")),
                    createdAt = tsOrNull(o.optLong("createdAtMs", 0L)),
                    updatedAt = tsOrNull(o.optLong("updatedAtMs", 0L))
                )
            }

            fun <T> mapArr(key: String, mapper: (JSONObject) -> T): List<T> {
                val arr = root.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let(mapper) }
            }

            val notes = mapArr("notes") { o ->
                NoteRecord(
                    id = o.optString("id"), userId = o.optString("userId", uid),
                    title = o.optString("title"), content = o.optString("content"),
                    category = o.optString("category", "General"), tags = jsonStringList(o.optJSONArray("tags")),
                    templateName = o.optString("templateName", "Standard Register"),
                    highlighted = o.optBoolean("highlighted"), favorite = o.optBoolean("favorite"),
                    archived = o.optBoolean("archived"), dateLabel = o.optString("dateLabel"),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val meetings = mapArr("meetings") { o ->
                MeetingRecord(
                    id = o.optString("id"), userId = o.optString("userId", uid), refNumber = o.optString("refNumber"),
                    title = o.optString("title"), meetingDate = o.optString("meetingDate"),
                    startTime = o.optString("startTime"), endTime = o.optString("endTime"),
                    location = o.optString("location"), category = o.optString("category", "General"),
                    agenda = o.optString("agenda"), summary = o.optString("summary"),
                    decisions = o.optString("decisions"), followUpTasks = o.optString("followUpTasks"),
                    aggregateAttendance = o.optLong("aggregateAttendance"), workspaceId = o.optString("workspaceId", "default"),
                    attachments = jsonStringList(o.optJSONArray("attachments")), archived = o.optBoolean("archived"),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val activities = mapArr("activities") { o ->
                ActivityRecord(
                    id = o.optString("id"), userId = o.optString("userId", uid), title = o.optString("title"),
                    activityDate = o.optString("activityDate"), category = o.optString("category", "Operations"),
                    description = o.optString("description"), location = o.optString("location"),
                    relatedDocs = o.optString("relatedDocs"), budgetRef = o.optString("budgetRef"),
                    activityCount = o.optLong("activityCount", 1L), workspaceId = o.optString("workspaceId", "default"),
                    status = o.optString("status", "PENDING"),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val transactions = mapArr("transactions") { o ->
                FinancialTransaction(
                    id = o.optString("id"), userId = o.optString("userId", uid), txType = o.optString("txType"),
                    txDate = o.optString("txDate"), reference = o.optString("reference"), category = o.optString("category"),
                    amountPaisa = o.optLong("amountPaisa"), description = o.optString("description"),
                    receiptName = o.optString("receiptName"), correctionNote = o.optString("correctionNote"),
                    revisionCount = o.optLong("revisionCount"),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val decisions = mapArr("decisions") { o ->
                DecisionTask(
                    id = o.optString("id"), userId = o.optString("userId", uid), itemType = o.optString("itemType"),
                    refNumber = o.optString("refNumber"), title = o.optString("title"), decisionDate = o.optString("decisionDate"),
                    description = o.optString("description"), responsibleRole = o.optString("responsibleRole"),
                    deadline = o.optString("deadline"), status = o.optString("status"),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val documents = mapArr("documents") { o ->
                val verArr = o.optJSONArray("documentVersions") ?: JSONArray()
                val docVersions = (0 until verArr.length()).mapNotNull { idx ->
                    val vo = verArr.optJSONObject(idx) ?: return@mapNotNull null
                    buildMap<String, Any> {
                        vo.keys().forEach { k -> put(k, vo.get(k)) }
                    }
                }
                ArchiveDocument(
                    id = o.optString("id"), userId = o.optString("userId", uid), title = o.optString("title"),
                    category = o.optString("category"), refNumber = o.optString("refNumber"),
                    description = o.optString("description"), fileType = o.optString("fileType", "PDF"),
                    fileSizeBytes = o.optLong("fileSizeBytes"), compressedSizeBytes = o.optLong("compressedSizeBytes"),
                    contentHash = o.optString("contentHash"), uploadDate = o.optString("uploadDate"),
                    uriString = o.optString("uriString"), storageRemotePath = o.optString("storageRemotePath"),
                    workspaceId = o.optString("workspaceId", "default"), sharedScope = o.optString("sharedScope", "PRIVATE"),
                    languageCode = o.optString("languageCode", "bn"), approvalStatus = o.optString("approvalStatus", "DRAFT"),
                    verificationCode = o.optString("verificationCode"), approvedByLabel = o.optString("approvedByLabel"),
                    approvedAtLabel = o.optString("approvedAtLabel"), versionNumber = o.optLong("versionNumber", 1L),
                    previousVersionRef = o.optString("previousVersionRef"),
                    revisionHistory = jsonStringList(o.optJSONArray("revisionHistory")),
                    documentVersions = docVersions, isFinancialLocked = o.optBoolean("isFinancialLocked"),
                    archived = o.optBoolean("archived"),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val members = mapArr("members") { o ->
                WorkspaceMember(
                    id = o.optString("id"), userId = o.optString("userId", uid), memberName = o.optString("memberName"),
                    memberEmail = o.optString("memberEmail"), role = o.optString("role", "VIEWER"),
                    active = o.optBoolean("active", true),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val auditLogs = mapArr("auditLogs") { o ->
                AuditLogEntry(
                    id = o.optString("id"), userId = o.optString("userId", uid), action = o.optString("action"),
                    module = o.optString("module"), targetRef = o.optString("targetRef"), summary = o.optString("summary"),
                    actorEmail = o.optString("actorEmail"), previousVersionRef = o.optString("previousVersionRef"),
                    newVersionRef = o.optString("newVersionRef"), createdAt = tsOrNull(o.optLong("createdAtMs"))
                )
            }
            val notifications = mapArr("notifications") { o ->
                AppNotification(
                    id = o.optString("id"), userId = o.optString("userId", uid), title = o.optString("title"),
                    body = o.optString("body"), category = o.optString("category", NotificationCategory.TASK.name),
                    read = o.optBoolean("read"),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val notebookDesigns = mapArr("notebookDesigns") { o ->
                NotebookDesignConfig(
                    id = o.optString("id"), userId = o.optString("userId", uid), presetKey = o.optString("presetKey"),
                    coverTitle = o.optString("coverTitle"), coverSubtitle = o.optString("coverSubtitle"),
                    paperSize = o.optString("paperSize", "A4"), orientation = o.optString("orientation", "PORTRAIT"),
                    pageStyle = o.optString("pageStyle", "RULED"), primaryColorHex = o.optString("primaryColorHex", "#1B4332"),
                    accentColorHex = o.optString("accentColorHex", "#C9A227"), fontSizePt = o.optLong("fontSizePt", 10L),
                    marginPt = o.optLong("marginPt", 36L), pageHeading = o.optString("pageHeading"),
                    footerText = o.optString("footerText"), showDateField = o.optBoolean("showDateField", true),
                    showPageNumbers = o.optBoolean("showPageNumbers", true), includeCoverPage = o.optBoolean("includeCoverPage", true),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val registerTemplates = mapArr("registerTemplates") { o ->
                CustomRegisterTemplate(
                    id = o.optString("id"), userId = o.optString("userId", uid),
                    baseTemplateType = o.optString("baseTemplateType"), name = o.optString("name"),
                    subtitle = o.optString("subtitle"), paperSize = o.optString("paperSize", "A4"),
                    orientation = o.optString("orientation", "PORTRAIT"), includeSignatures = o.optBoolean("includeSignatures", true),
                    footerNote = o.optString("footerNote"), workspaceId = o.optString("workspaceId", "default"),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val adminWorkspaces = mapArr("adminWorkspaces") { o ->
                AdminWorkspace(
                    id = o.optString("id"), userId = o.optString("userId", uid), name = o.optString("name"),
                    code = o.optString("code"), level = o.optString("level", "CENTRAL"),
                    parentWorkspaceName = o.optString("parentWorkspaceName"), description = o.optString("description"),
                    deadlineDayOfMonth = o.optLong("deadlineDayOfMonth", 5L), weeklyDeadlineDay = o.optString("weeklyDeadlineDay", "THURSDAY"),
                    authorizedEmails = jsonStringList(o.optJSONArray("authorizedEmails")),
                    active = o.optBoolean("active", true), archived = o.optBoolean("archived", false),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val columnTemplates = mapArr("columnTemplates") { o ->
                val colsArr = o.optJSONArray("columns") ?: JSONArray()
                val cols = (0 until colsArr.length()).mapNotNull { idx ->
                    val co = colsArr.optJSONObject(idx) ?: return@mapNotNull null
                    ReportColumnDefinition(
                        key = co.optString("key"), labelBn = co.optString("labelBn"), labelEn = co.optString("labelEn"),
                        columnType = co.optString("columnType", "TEXT"), required = co.optBoolean("required"),
                        visible = co.optBoolean("visible", true), formula = co.optString("formula"),
                        dropdownOptions = jsonStringList(co.optJSONArray("dropdownOptions")), sortOrder = co.optLong("sortOrder", idx.toLong())
                    )
                }
                ColumnTemplate(
                    id = o.optString("id"), userId = o.optString("userId", uid), name = o.optString("name"),
                    moduleScope = o.optString("moduleScope", "ADMIN_REPORT"), columns = cols,
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val adminReports = mapArr("adminReports") { o ->
                val incArr = o.optJSONArray("incomeEntries") ?: JSONArray()
                val incRows = (0 until incArr.length()).mapNotNull { idx ->
                    val io = incArr.optJSONObject(idx) ?: return@mapNotNull null
                    ReportIncomeRow(
                        category = io.optString("category"),
                        budgetAllocationPaisa = io.optLong("budgetAllocationPaisa"),
                        openingPaisa = io.optLong("openingPaisa"),
                        receivedPaisa = io.optLong("receivedPaisa"), outstandingPaisa = io.optLong("outstandingPaisa"),
                        receiptRef = io.optString("receiptRef")
                    )
                }
                val expArr = o.optJSONArray("expenseEntries") ?: JSONArray()
                val expRows = (0 until expArr.length()).mapNotNull { idx ->
                    val eo = expArr.optJSONObject(idx) ?: return@mapNotNull null
                    ReportExpenseRow(
                        category = eo.optString("category"), amountPaisa = eo.optLong("amountPaisa"),
                        paymentDate = eo.optString("paymentDate"), description = eo.optString("description"),
                        receiptRef = eo.optString("receiptRef")
                    )
                }
                val cRowsArr = o.optJSONArray("customColumnRows") ?: JSONArray()
                val cRows = (0 until cRowsArr.length()).mapNotNull { idx ->
                    val ro = cRowsArr.optJSONObject(idx) ?: return@mapNotNull null
                    buildMap<String, String> { ro.keys().forEach { k -> put(k, ro.optString(k)) } }
                }
                val sigArr = o.optJSONArray("signatureConfigs") ?: JSONArray()
                val sigRows = (0 until sigArr.length()).mapNotNull { idx ->
                    val so = sigArr.optJSONObject(idx) ?: return@mapNotNull null
                    ReportSignatureEntry(
                        designationLabel = so.optString("designationLabel"),
                        authorizedSignatory = so.optString("authorizedSignatory"),
                        signatureImageRef = so.optString("signatureImageRef"),
                        signedDate = so.optString("signedDate"),
                        approvalStatus = so.optString("approvalStatus", "PENDING")
                    )
                }
                AdminReport(
                    id = o.optString("id"), userId = o.optString("userId", uid), workspaceId = o.optString("workspaceId", "default"),
                    workspaceName = o.optString("workspaceName"), reportLevel = o.optString("reportLevel", "CENTRAL"),
                    periodType = o.optString("periodType", "MONTHLY"), periodLabel = o.optString("periodLabel"),
                    startDate = o.optString("startDate"), endDate = o.optString("endDate"),
                    submissionDeadline = o.optString("submissionDeadline"), title = o.optString("title"),
                    refNumber = o.optString("refNumber"), reportingDesk = o.optString("reportingDesk"),
                    preparedByRole = o.optString("preparedByRole"), includeBismillahHeader = o.optBoolean("includeBismillahHeader"),
                    status = o.optString("status", "DRAFT"), reviewerComments = o.optString("reviewerComments"),
                    submittedDateLabel = o.optString("submittedDateLabel"), reviewedDateLabel = o.optString("reviewedDateLabel"),
                    revisionHistory = jsonStringList(o.optJSONArray("revisionHistory")),
                    generalSummary = o.optString("generalSummary"), meetingsCount = o.optLong("meetingsCount"),
                    totalAggregateAttendance = o.optLong("totalAggregateAttendance"), resolutionsCount = o.optLong("resolutionsCount"),
                    meetingHighlights = o.optString("meetingHighlights"), activitiesTarget = o.optLong("activitiesTarget"),
                    activitiesCompleted = o.optLong("activitiesCompleted"), activitiesInProgress = o.optLong("activitiesInProgress"),
                    activityHighlights = o.optString("activityHighlights"), eduSessionsCount = o.optLong("eduSessionsCount"),
                    eduWorkshopsCount = o.optLong("eduWorkshopsCount"), eduTarget = o.optLong("eduTarget"),
                    eduAchieved = o.optLong("eduAchieved"), eduNotes = o.optString("eduNotes"),
                    publicationsDistributed = o.optLong("publicationsDistributed"), circularsIssued = o.optLong("circularsIssued"),
                    documentsArchivedCount = o.optLong("documentsArchivedCount"), distributionNotes = o.optString("distributionNotes"),
                    officeDeskDays = o.optLong("officeDeskDays"), administrativeReviewsCount = o.optLong("administrativeReviewsCount"),
                    administrativeInitiatives = o.optString("administrativeInitiatives"), booksAvailable = o.optLong("booksAvailable"),
                    booksIssued = o.optLong("booksIssued"), booksReturned = o.optLong("booksReturned"),
                    damagedOrMissingBooks = o.optLong("damagedOrMissingBooks"),
                    readingResourcesCount = o.optLong("readingResourcesCount"), eduDocumentsArchived = o.optLong("eduDocumentsArchived"),
                    openingBalancePaisa = o.optLong("openingBalancePaisa"), incomeEntries = incRows, expenseEntries = expRows,
                    welfareProgramsCount = o.optLong("welfareProgramsCount"), welfareAllocationPaisa = o.optLong("welfareAllocationPaisa"),
                    welfareNotes = o.optString("welfareNotes"),
                    travelTripsCount = o.optLong("travelTripsCount"), travelDaysCount = o.optLong("travelDaysCount"),
                    travelExpensePaisa = o.optLong("travelExpensePaisa"), travelNotes = o.optString("travelNotes"),
                    challengesFaced = o.optString("challengesFaced"),
                    opportunitiesIdentified = o.optString("opportunitiesIdentified"), proposedActions = o.optString("proposedActions"),
                    assignedResponsibilitiesSummary = o.optString("assignedResponsibilitiesSummary"),
                    pendingTasksCount = o.optLong("pendingTasksCount"), completedTasksCount = o.optLong("completedTasksCount"),
                    previousPeriodValue = o.optDouble("previousPeriodValue", 0.0), currentPeriodValue = o.optDouble("currentPeriodValue", 0.0),
                    targetValue = o.optDouble("targetValue", 0.0), achievementValue = o.optDouble("achievementValue", 0.0),
                    annualHighlights = o.optString("annualHighlights"), attachmentRefs = jsonStringList(o.optJSONArray("attachmentRefs")),
                    columnTemplateId = o.optString("columnTemplateId"), customColumnRows = cRows,
                    signatureConfigs = sigRows,
                    isRevision = o.optBoolean("isRevision"), revisionNote = o.optString("revisionNote"),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val customRegisters = mapArr("customRegisters") { o ->
                val colsArr = o.optJSONArray("columns") ?: JSONArray()
                val cols = (0 until colsArr.length()).mapNotNull { idx ->
                    val co = colsArr.optJSONObject(idx) ?: return@mapNotNull null
                    BuilderColumnSpec(
                        key = co.optString("key"), labelBn = co.optString("labelBn"), labelEn = co.optString("labelEn"),
                        fieldType = co.optString("fieldType", "TEXT"), widthWeight = co.optLong("widthWeight", 100L),
                        required = co.optBoolean("required"), formula = co.optString("formula"),
                        dropdownOptions = jsonStringList(co.optJSONArray("dropdownOptions")), sortOrder = co.optLong("sortOrder", idx.toLong())
                    )
                }
                val rowsArr = o.optJSONArray("rows") ?: JSONArray()
                val rows = (0 until rowsArr.length()).mapNotNull { idx ->
                    val ro = rowsArr.optJSONObject(idx) ?: return@mapNotNull null
                    buildMap<String, String> { ro.keys().forEach { k -> put(k, ro.optString(k)) } }
                }
                CustomRegisterSchema(
                    id = o.optString("id"), userId = o.optString("userId", uid), name = o.optString("name"),
                    description = o.optString("description"), category = o.optString("category", "Administrative"),
                    workspaceId = o.optString("workspaceId", "default"), sharedScope = o.optString("sharedScope", "PRIVATE"),
                    archived = o.optBoolean("archived"), columns = cols.ifEmpty { CustomRegisterSchema.defaultBuilderColumns() },
                    rows = rows, createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val reportDesigns = mapArr("reportDesigns") { o ->
                val sigArr = o.optJSONArray("signatureConfigs") ?: JSONArray()
                val sigRows = (0 until sigArr.length()).mapNotNull { idx ->
                    val so = sigArr.optJSONObject(idx) ?: return@mapNotNull null
                    ReportSignatureEntry(
                        designationLabel = so.optString("designationLabel"),
                        authorizedSignatory = so.optString("authorizedSignatory"),
                        signatureImageRef = so.optString("signatureImageRef"),
                        signedDate = so.optString("signedDate"),
                        approvalStatus = so.optString("approvalStatus", "PENDING")
                    )
                }
                CustomReportDesign(
                    id = o.optString("id"), userId = o.optString("userId", uid), title = o.optString("title"),
                    subtitle = o.optString("subtitle"), periodType = o.optString("periodType", "MONTHLY"),
                    periodLabel = o.optString("periodLabel"), startDate = o.optString("startDate"),
                    endDate = o.optString("endDate"), workspaceId = o.optString("workspaceId", "default"),
                    workspaceCategory = o.optString("workspaceCategory", "CENTRAL"),
                    templateStyle = o.optString("templateStyle", "ORIGINAL_FORM"),
                    includedSections = jsonStringList(o.optJSONArray("includedSections")),
                    columnHeadings = jsonStringList(o.optJSONArray("columnHeadings")),
                    tableWidthWeights = jsonLongList(o.optJSONArray("tableWidthWeights")),
                    paperSize = o.optString("paperSize", "A4"), customWidthPt = o.optLong("customWidthPt", 595L),
                    customHeightPt = o.optLong("customHeightPt", 842L), orientation = o.optString("orientation", "LANDSCAPE"),
                    headerText = o.optString("headerText", "E-Register"), footerText = o.optString("footerText"),
                    showPageNumbers = o.optBoolean("showPageNumbers", true), showSignatures = o.optBoolean("showSignatures", true),
                    signatureLabels = jsonStringList(o.optJSONArray("signatureLabels")),
                    signatureConfigs = sigRows,
                    notesAndRemarks = o.optString("notesAndRemarks"), includeBismillahOptional = o.optBoolean("includeBismillahOptional"),
                    archived = o.optBoolean("archived"),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val backupRecords = mapArr("backupRecords") { o ->
                BackupRecord(
                    id = o.optString("id"), userId = o.optString("userId", uid), backupType = o.optString("backupType"),
                    format = o.optString("format", "JSON"), status = o.optString("status", "VERIFIED"),
                    checksumSha256 = o.optString("checksumSha256"), schemaVersion = o.optLong("schemaVersion", 2L),
                    recordCount = o.optLong("recordCount"), sizeBytes = o.optLong("sizeBytes"),
                    summaryNote = o.optString("summaryNote"), createdAt = tsOrNull(o.optLong("createdAtMs"))
                )
            }
            val systemLogs = mapArr("systemLogs") { o ->
                SystemMaintenanceLog(
                    id = o.optString("id"), userId = o.optString("userId", uid), module = o.optString("module"),
                    severity = o.optString("severity", "INFO"), message = o.optString("message"),
                    retryCount = o.optLong("retryCount"), resolved = o.optBoolean("resolved"),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val libraryBooks = mapArr("libraryBooks") { o ->
                LibraryBookRecord(
                    id = o.optString("id"), userId = o.optString("userId", uid),
                    title = o.optString("title"), refCode = o.optString("refCode"),
                    category = o.optString("category", "General Reference"),
                    totalCopies = o.optLong("totalCopies", 1L),
                    availableCopies = o.optLong("availableCopies", 1L),
                    issuedCopies = o.optLong("issuedCopies", 0L),
                    returnedCopies = o.optLong("returnedCopies", 0L),
                    damagedOrMissingCopies = o.optLong("damagedOrMissingCopies", 0L),
                    notes = o.optString("notes"),
                    workspaceId = o.optString("workspaceId", "default"),
                    archived = o.optBoolean("archived", false),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val verObj = root.optJSONObject("verifications")
            val verifications = buildMap {
                verObj?.keys()?.forEach { code ->
                    val vo = verObj.optJSONObject(code) ?: return@forEach
                    put(
                        code,
                        DocumentVerificationReceipt(
                            id = vo.optString("id", code),
                            verificationCode = vo.optString("verificationCode", code),
                            documentId = vo.optString("documentId"),
                            ownerUid = vo.optString("ownerUid", uid),
                            publicTitle = vo.optString("publicTitle"),
                            docVersion = vo.optString("docVersion", "v1"),
                            approvalStatus = vo.optString("approvalStatus", "APPROVED"),
                            issueDateLabel = vo.optString("issueDateLabel"),
                            sha256Hash = vo.optString("sha256Hash"),
                            approvingAccountLabel = vo.optString("approvingAccountLabel"),
                            createdAt = tsOrNull(vo.optLong("createdAtMs")),
                            updatedAt = tsOrNull(vo.optLong("updatedAtMs"))
                        )
                    )
                }
            }

            val aiAssistantSessions = mapArr("aiAssistantSessions") { o ->
                val tArr = o.optJSONArray("turns") ?: JSONArray()
                val turnMaps = (0 until tArr.length()).mapNotNull { idx ->
                    val to = tArr.optJSONObject(idx) ?: return@mapNotNull null
                    buildMap<String, Any> { to.keys().forEach { k -> put(k, to.get(k)) } }
                }
                AiAssistantSession(
                    id = o.optString("id"), userId = o.optString("userId", uid),
                    title = o.optString("title", "E-Register Assistant"),
                    mode = o.optString("mode", "GUIDE"), language = o.optString("language", "bn"),
                    privacyConsentAccepted = o.optBoolean("privacyConsentAccepted", false),
                    turns = turnMaps, lastPromptSummary = o.optString("lastPromptSummary"),
                    archived = o.optBoolean("archived", false),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val certificateTemplates = mapArr("certificateTemplates") { o ->
                CertificateTemplate(
                    id = o.optString("id"), userId = o.optString("userId", uid), name = o.optString("name"),
                    category = o.optString("category"), style = o.optString("style", "CLASSIC"),
                    language = o.optString("language", "bilingual"), titleBn = o.optString("titleBn"),
                    titleEn = o.optString("titleEn"), bodyTemplateBn = o.optString("bodyTemplateBn"),
                    bodyTemplateEn = o.optString("bodyTemplateEn"), primaryColorHex = o.optString("primaryColorHex", "#0D3B66"),
                    accentColorHex = o.optString("accentColorHex", "#B8860B"), defaultPaperSize = o.optString("defaultPaperSize", "A4"),
                    defaultOrientation = o.optString("defaultOrientation", "LANDSCAPE"),
                    requiredApprovalsCount = o.optLong("requiredApprovalsCount", 1L), archived = o.optBoolean("archived"),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val certificateApplications = mapArr("certificateApplications") { o ->
                CertificateApplication(
                    id = o.optString("id"), userId = o.optString("userId", uid), workspaceId = o.optString("workspaceId", "default"),
                    templateId = o.optString("templateId"), category = o.optString("category"),
                    recipientDisplayName = o.optString("recipientDisplayName"), recipientOrgUnit = o.optString("recipientOrgUnit"),
                    title = o.optString("title"), achievementSummary = o.optString("achievementSummary"),
                    periodLabel = o.optString("periodLabel"), sourceReportId = o.optString("sourceReportId"),
                    eligibilityScore = o.optLong("eligibilityScore"), eligibilityPassed = o.optBoolean("eligibilityPassed"),
                    eligibilityNotes = o.optString("eligibilityNotes"),
                    requiredApprovalsCount = o.optLong("requiredApprovalsCount", 1L),
                    approvalsCompletedCount = o.optLong("approvalsCompletedCount", 0L),
                    status = o.optString("status", "PENDING"), rejectionReason = o.optString("rejectionReason"),
                    issuedCertificateId = o.optString("issuedCertificateId"),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val certificateApprovals = mapArr("certificateApprovals") { o ->
                CertificateApproval(
                    id = o.optString("id"), userId = o.optString("userId", uid), applicationId = o.optString("applicationId"),
                    levelIndex = o.optLong("levelIndex", 1L), approverName = o.optString("approverName"),
                    approverDesignation = o.optString("approverDesignation"), decision = o.optString("decision", "APPROVED"),
                    decisionNote = o.optString("decisionNote"), signedDate = o.optString("signedDate"),
                    signatureImageData = o.optString("signatureImageData"),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val certificates = mapArr("certificates") { o ->
                val sigArr = o.optJSONArray("approverSignatures") ?: JSONArray()
                val sigMaps = (0 until sigArr.length()).mapNotNull { idx ->
                    val so = sigArr.optJSONObject(idx) ?: return@mapNotNull null
                    buildMap<String, Any> { so.keys().forEach { k -> put(k, so.get(k)) } }
                }
                CertificateRecord(
                    id = o.optString("id"), userId = o.optString("userId", uid), workspaceId = o.optString("workspaceId", "default"),
                    applicationId = o.optString("applicationId"), templateId = o.optString("templateId"),
                    certificateNumber = o.optString("certificateNumber"), verificationCode = o.optString("verificationCode"),
                    category = o.optString("category"), recipientDisplayName = o.optString("recipientDisplayName"),
                    recipientOrgUnit = o.optString("recipientOrgUnit"), title = o.optString("title"),
                    description = o.optString("description"), periodLabel = o.optString("periodLabel"),
                    issuingDate = o.optString("issuingDate"), language = o.optString("language", "bilingual"),
                    issuedFromApprovalCount = o.optLong("issuedFromApprovalCount", 1L),
                    approverSignatures = sigMaps, sha256Digest = o.optString("sha256Digest"),
                    status = o.optString("status", "ISSUED"), revokedReason = o.optString("revokedReason"),
                    supersededByCertId = o.optString("supersededByCertId"),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val certificateVersions = mapArr("certificateVersions") { o ->
                CertificateVersion(
                    id = o.optString("id"), userId = o.optString("userId", uid), certificateId = o.optString("certificateId"),
                    versionNumber = o.optLong("versionNumber", 1L), style = o.optString("style", "CLASSIC"),
                    language = o.optString("language", "bilingual"), paperSize = o.optString("paperSize", "A4"),
                    orientation = o.optString("orientation", "LANDSCAPE"),
                    primaryColorHex = o.optString("primaryColorHex", "#0D3B66"),
                    accentColorHex = o.optString("accentColorHex", "#B8860B"),
                    borderStyle = o.optString("borderStyle", "DOUBLE_GOLD"),
                    fontStyle = o.optString("fontStyle", "SERIF_CLASSIC"),
                    sealStyle = o.optString("sealStyle", "EMBLEM_GOLD"),
                    customSubtitle = o.optString("customSubtitle"), headerNote = o.optString("headerNote"),
                    footerNote = o.optString("footerNote"), showQrCode = o.optBoolean("showQrCode", true),
                    showSignatures = o.optBoolean("showSignatures", true),
                    createdAt = tsOrNull(o.optLong("createdAtMs")), updatedAt = tsOrNull(o.optLong("updatedAtMs"))
                )
            }
            val certificateAuditLogs = mapArr("certificateAuditLogs") { o ->
                CertificateAuditLog(
                    id = o.optString("id"), userId = o.optString("userId", uid), action = o.optString("action"),
                    targetType = o.optString("targetType", "CERTIFICATE"), targetId = o.optString("targetId"),
                    summary = o.optString("summary"), actorLabel = o.optString("actorLabel"),
                    createdAt = tsOrNull(o.optLong("createdAtMs"))
                )
            }
            val certVerObj = root.optJSONObject("certificateVerifications")
            val certificateVerifications = buildMap {
                certVerObj?.keys()?.forEach { code ->
                    val vo = certVerObj.optJSONObject(code) ?: return@forEach
                    put(
                        code,
                        CertificateVerificationRecord(
                            id = vo.optString("id", code), certCode = vo.optString("certCode", code),
                            certificateNumber = vo.optString("certificateNumber"), certificateId = vo.optString("certificateId"),
                            ownerUid = vo.optString("ownerUid", uid), recipientLabel = vo.optString("recipientLabel"),
                            category = vo.optString("category"), title = vo.optString("title"),
                            issuingDate = vo.optString("issuingDate"), status = vo.optString("status", "VALID"),
                            sha256Digest = vo.optString("sha256Digest"),
                            createdAt = tsOrNull(vo.optLong("createdAtMs")), updatedAt = tsOrNull(vo.optLong("updatedAtMs"))
                        )
                    )
                }
            }

            LocalWorkspaceBundle(
                profile = profile, notes = notes, meetings = meetings, activities = activities,
                transactions = transactions, decisions = decisions, documents = documents,
                members = members, auditLogs = auditLogs, notifications = notifications,
                notebookDesigns = notebookDesigns, registerTemplates = registerTemplates,
                adminWorkspaces = adminWorkspaces, columnTemplates = columnTemplates,
                adminReports = adminReports, customRegisters = customRegisters,
                reportDesigns = reportDesigns, backupRecords = backupRecords,
                systemLogs = systemLogs, libraryBooks = libraryBooks,
                aiAssistantSessions = aiAssistantSessions,
                certificateTemplates = certificateTemplates,
                certificateApplications = certificateApplications,
                certificateApprovals = certificateApprovals,
                certificates = certificates,
                certificateVersions = certificateVersions,
                certificateAuditLogs = certificateAuditLogs,
                certificateVerifications = certificateVerifications,
                verifications = verifications
            )
        } catch (_: Exception) {
            LocalWorkspaceBundle()
        }
    }
}
