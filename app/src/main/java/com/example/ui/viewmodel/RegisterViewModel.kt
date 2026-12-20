package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.ai.GroundedSearchResult
import com.example.data.ai.ImageQualityTier
import com.example.data.ai.RegisterAiService
import com.example.data.ai.RegisterAspectRatio
import com.example.data.firestore.RegisterRepository
import com.example.data.local.LocalAccountVaultStore
import com.example.data.local.LocalAccountWorkspaceStore
import com.example.data.local.PreferencesAndOfflineStore
import com.example.data.model.ActivityRecord
import com.example.data.model.AdminReport
import com.example.data.model.AdminReportLevel
import com.example.data.model.AdminSystemOverview
import com.example.data.model.AdminWorkspace
import com.example.data.model.AdvancedSearchEngine
import com.example.data.model.AdvancedSearchFilter
import com.example.data.model.AdvancedSearchHit
import com.example.data.model.AnalyticsGranularity
import com.example.data.model.AppLanguage
import com.example.data.model.AppNotification
import com.example.data.model.ArchiveDocument
import com.example.data.model.ArchiveFileType
import com.example.data.model.AuditLogEntry
import com.example.data.model.BackupFileInventoryEngine
import com.example.data.model.BackupFormat
import com.example.data.model.BackupRecord
import com.example.data.model.BackupRetentionPolicy
import com.example.data.model.BackupScheduleFrequency
import com.example.data.model.BackupType
import com.example.data.model.BackupVerificationResult
import com.example.data.model.CalendarScheduleState
import com.example.data.model.ColumnTemplate
import com.example.data.model.ConsolidatedReportSummary
import com.example.data.model.CustomRegisterSchema
import com.example.data.model.CustomRegisterTemplate
import com.example.data.model.CustomReportDesign
import com.example.data.model.DashboardSearchResult
import com.example.data.model.DecisionTask
import com.example.data.model.DeviceMigrationStatus
import com.example.data.model.DocumentVerificationReceipt
import com.example.data.model.DocumentVersionRecord
import com.example.data.model.FileInventoryAuditSummary
import com.example.data.model.FinancialTransaction
import com.example.data.model.LibraryBookRecord
import com.example.data.model.LocalBackupSnapshotMeta
import com.example.data.model.LocalDraftNote
import com.example.data.model.MeetingRecord
import com.example.data.model.NextScheduledBackupCalculator
import com.example.data.model.NoteRecord
import com.example.data.model.NotebookDesignConfig
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationDeduplicator
import com.example.data.model.PendingUploadItem
import com.example.data.model.PendingUploadStatus
import com.example.data.model.Phase5Calculations
import com.example.data.model.Phase6VerificationUtils
import com.example.data.model.Phase9AdminAnalyticsEngine
import com.example.data.model.PhoneAuthProviderType
import com.example.data.model.PhoneIdentityEngine
import com.example.data.model.PhonePasswordAccountEngine
import com.example.data.model.ReportCalculations
import com.example.data.model.ReportQualityControlEngine
import com.example.data.model.ReportQualityReport
import com.example.data.model.ReportWorkflowStatus
import com.example.data.model.ReportingPeriodType
import com.example.data.model.RetentionPolicyEngine
import com.example.data.model.ScannedPageDraft
import com.example.data.model.StorageQuotaMetrics
import com.example.data.model.SyncConflict
import com.example.data.model.SystemMaintenanceLog
import com.example.data.model.ThemePreference
import com.example.data.model.TransactionType
import com.example.data.model.UserProfileSettings
import com.example.data.model.UserRole
import com.example.data.model.VerificationCheckOutcome
import com.example.data.model.WorkspaceMember
import com.example.data.model.AiAssistantMode
import com.example.data.model.AiAssistantSession
import com.example.data.model.AiChatTurn
import com.example.data.model.AiSafetyContextBuilder
import com.example.data.model.CertificateAnalyticsEngine
import com.example.data.model.CertificateApplication
import com.example.data.model.CertificateAuditLog
import com.example.data.model.CertificateApproval
import com.example.data.model.CertificateCategory
import com.example.data.model.CertificateDashboardAnalytics
import com.example.data.model.CertificateEligibilityEngine
import com.example.data.model.CertificateEligibilityResult
import com.example.data.model.CertificateLifecycleStatus
import com.example.data.model.CertificateRecord
import com.example.data.model.CertificateTemplate
import com.example.data.model.CertificateTemplateCatalog
import com.example.data.model.CertificateVerificationRecord
import com.example.data.model.CertificateVersion
import com.example.export.RegisterExportManager
import com.example.print.CertificatePdfGenerator
import com.example.print.MultiPageScannerEngine
import com.example.print.RegisterPrintManager
import com.example.security.ActionRateLimiter
import com.example.security.AppHealthMonitor
import com.example.security.RateLimitedAction
import com.example.security.ScheduledBackupJobService
import com.example.security.SecurityRedactor
import com.example.security.SecurityRulesAuditEngine
import com.example.security.SecurityRulesAuditReport
import com.example.ui.auth.PhoneAuthController
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiSearchUiState {
    data object Idle : AiSearchUiState
    data object Loading : AiSearchUiState
    data class Streaming(val text: String) : AiSearchUiState
    data class Success(val result: GroundedSearchResult) : AiSearchUiState
    data class Error(val message: String) : AiSearchUiState
}

sealed interface DashboardSearchUiState {
    data object Idle : DashboardSearchUiState
    data object Loading : DashboardSearchUiState
    data class Success(val query: String, val results: List<DashboardSearchResult>) : DashboardSearchUiState
    data class Error(val message: String) : DashboardSearchUiState
}

sealed interface ImageGenUiState {
    data object Idle : ImageGenUiState
    data object Loading : ImageGenUiState
    data class Success(
        val bitmap: Bitmap,
        val aspectRatio: RegisterAspectRatio,
        val qualityTier: ImageQualityTier,
        val prompt: String
    ) : ImageGenUiState
    data class Error(val message: String) : ImageGenUiState
}

data class FinancialSummary(
    val openingBalancePaisa: Long = 0L,
    val totalIncomePaisa: Long = 0L,
    val totalExpensePaisa: Long = 0L,
    val currentBalancePaisa: Long = 0L,
    val categoryTotals: Map<String, Long> = emptyMap(),
    val monthlyNetPaisa: Long = 0L
)

data class OptimizedUploadResult(
    val originalBytes: Long,
    val compressedBytes: Long,
    val contentHash: String,
    val storedUriString: String,
    val duplicateDocTitle: String? = null
)

data class ReportDashboardMetrics(
    val totalCount: Int = 0,
    val submittedCount: Int = 0,
    val pendingReviewCount: Int = 0,
    val approvedCount: Int = 0,
    val returnedCount: Int = 0,
    val draftCount: Int = 0,
    val weeklyActivitiesCount: Long = 0L,
    val monthlyIncomePaisa: Long = 0L,
    val monthlyExpensePaisa: Long = 0L,
    val annualReportsCount: Int = 0,
    val annualCompletedActivities: Long = 0L
)

class RegisterViewModel(
    private val repository: RegisterRepository,
    private val localStore: PreferencesAndOfflineStore,
    private val aiService: RegisterAiService,
    val currentUserId: String,
    private val accountVaultStore: LocalAccountVaultStore? = null,
    private val localWorkspaceStore: LocalAccountWorkspaceStore? = null
) : ViewModel() {

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _searchState = MutableStateFlow<AiSearchUiState>(AiSearchUiState.Idle)
    val searchState: StateFlow<AiSearchUiState> = _searchState.asStateFlow()

    private val _groundedSearchQuery = MutableStateFlow("")
    val groundedSearchQuery: StateFlow<String> = _groundedSearchQuery.asStateFlow()

    private val _dashboardSearchQuery = MutableStateFlow("")
    val dashboardSearchQuery: StateFlow<String> = _dashboardSearchQuery.asStateFlow()

    private val _dashboardSearchState = MutableStateFlow<DashboardSearchUiState>(DashboardSearchUiState.Idle)
    val dashboardSearchState: StateFlow<DashboardSearchUiState> = _dashboardSearchState.asStateFlow()

    private var dashboardSearchJob: Job? = null

    private val _imageGenState = MutableStateFlow<ImageGenUiState>(ImageGenUiState.Idle)
    val imageGenState: StateFlow<ImageGenUiState> = _imageGenState.asStateFlow()

    private val _pendingBackupJson = MutableStateFlow<String?>(null)
    val pendingBackupJson: StateFlow<String?> = _pendingBackupJson.asStateFlow()

    private val _localStorageBytes = MutableStateFlow(localStore.computeLocalStorageBytes())
    val localStorageBytes: StateFlow<Long> = _localStorageBytes.asStateFlow()

    private val _uploadProgress = MutableStateFlow<Float?>(null)
    val uploadProgress: StateFlow<Float?> = _uploadProgress.asStateFlow()

    private val _sessionExpired = MutableStateFlow(false)
    val sessionExpired: StateFlow<Boolean> = _sessionExpired.asStateFlow()

    private val _activeWorkspaceId = MutableStateFlow("default")
    val activeWorkspaceId: StateFlow<String> = _activeWorkspaceId.asStateFlow()

    private val _editingAdminReport = MutableStateFlow<AdminReport?>(null)
    val editingAdminReport: StateFlow<AdminReport?> = _editingAdminReport.asStateFlow()

    private val _selectedReportForPrint = MutableStateFlow<AdminReport?>(null)
    val selectedReportForPrint: StateFlow<AdminReport?> = _selectedReportForPrint.asStateFlow()

    private val _selectedConsolidationForPrint = MutableStateFlow<ConsolidatedReportSummary?>(null)
    val selectedConsolidationForPrint: StateFlow<ConsolidatedReportSummary?> = _selectedConsolidationForPrint.asStateFlow()

    private val _reportPageLimit = MutableStateFlow(50L)
    val reportPageLimit: StateFlow<Long> = _reportPageLimit.asStateFlow()

    private val _notesPageLimit = MutableStateFlow(50L)
    val notesPageLimit: StateFlow<Long> = _notesPageLimit.asStateFlow()

    private val _documentsPageLimit = MutableStateFlow(50L)
    val documentsPageLimit: StateFlow<Long> = _documentsPageLimit.asStateFlow()

    private val _transactionsPageLimit = MutableStateFlow(50L)
    val transactionsPageLimit: StateFlow<Long> = _transactionsPageLimit.asStateFlow()

    private val _editingCustomRegister = MutableStateFlow<CustomRegisterSchema?>(null)
    val editingCustomRegister: StateFlow<CustomRegisterSchema?> = _editingCustomRegister.asStateFlow()

    private val _editingReportDesign = MutableStateFlow<CustomReportDesign?>(null)
    val editingReportDesign: StateFlow<CustomReportDesign?> = _editingReportDesign.asStateFlow()

    private val _pendingFullCsvBackup = MutableStateFlow<String?>(null)
    val pendingFullCsvBackup: StateFlow<String?> = _pendingFullCsvBackup.asStateFlow()

    private val _pendingCalendarCsv = MutableStateFlow<String?>(null)
    val pendingCalendarCsv: StateFlow<String?> = _pendingCalendarCsv.asStateFlow()

    private val _pendingComparisonCsv = MutableStateFlow<String?>(null)
    val pendingComparisonCsv: StateFlow<String?> = _pendingComparisonCsv.asStateFlow()

    private val _backupVerificationState = MutableStateFlow<BackupVerificationResult?>(null)
    val backupVerificationState: StateFlow<BackupVerificationResult?> = _backupVerificationState.asStateFlow()

    private val _pendingRestoreJson = MutableStateFlow<String?>(null)
    val pendingRestoreJson: StateFlow<String?> = _pendingRestoreJson.asStateFlow()

    private val _advancedSearchFilter = MutableStateFlow(AdvancedSearchFilter())
    val advancedSearchFilter: StateFlow<AdvancedSearchFilter> = _advancedSearchFilter.asStateFlow()

    private val _verificationLookupState = MutableStateFlow<UiState<VerificationCheckOutcome?>?>(null)
    val verificationLookupState: StateFlow<UiState<VerificationCheckOutcome?>?> = _verificationLookupState.asStateFlow()

    private val _selectedPdfDocument = MutableStateFlow<ArchiveDocument?>(null)
    val selectedPdfDocument: StateFlow<ArchiveDocument?> = _selectedPdfDocument.asStateFlow()

    private val _selectedVerifyDocument = MutableStateFlow<ArchiveDocument?>(null)
    val selectedVerifyDocument: StateFlow<ArchiveDocument?> = _selectedVerifyDocument.asStateFlow()

    private val _deepLinkVerifyCode = MutableStateFlow("")
    val deepLinkVerifyCode: StateFlow<String> = _deepLinkVerifyCode.asStateFlow()

    private val _pendingAnalyticsXlsx = MutableStateFlow<ByteArray?>(null)
    val pendingAnalyticsXlsx: StateFlow<ByteArray?> = _pendingAnalyticsXlsx.asStateFlow()

    // Phase 17: Smart AI Assistant & Certificate Management State
    private val _aiChatTurns = MutableStateFlow<List<AiChatTurn>>(emptyList())
    val aiChatTurns: StateFlow<List<AiChatTurn>> = _aiChatTurns.asStateFlow()

    private val _aiStreamingText = MutableStateFlow("")
    val aiStreamingText: StateFlow<String> = _aiStreamingText.asStateFlow()

    private val _aiChatLoading = MutableStateFlow(false)
    val aiChatLoading: StateFlow<Boolean> = _aiChatLoading.asStateFlow()

    private val _activeAiSessionId = MutableStateFlow("")
    val activeAiSessionId: StateFlow<String> = _activeAiSessionId.asStateFlow()

    private val _aiFormIssues = MutableStateFlow<List<String>>(emptyList())
    val aiFormIssues: StateFlow<List<String>> = _aiFormIssues.asStateFlow()

    private val _certificateEligibility = MutableStateFlow<CertificateEligibilityResult?>(null)
    val certificateEligibility: StateFlow<CertificateEligibilityResult?> = _certificateEligibility.asStateFlow()

    private val _selectedCertificateForStudio = MutableStateFlow<CertificateRecord?>(null)
    val selectedCertificateForStudio: StateFlow<CertificateRecord?> = _selectedCertificateForStudio.asStateFlow()

    private val _certificateVerificationLookup = MutableStateFlow<UiState<CertificateVerificationRecord?>?>(null)
    val certificateVerificationLookup: StateFlow<UiState<CertificateVerificationRecord?>?> = _certificateVerificationLookup.asStateFlow()

    val aiPrivacyConsent: StateFlow<Boolean> = localStore.aiPrivacyConsentFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val isOnline: StateFlow<Boolean> = localStore.observeOnlineStatus()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val language: StateFlow<AppLanguage> = localStore.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppLanguage.BENGALI)

    val themePreference: StateFlow<ThemePreference> = localStore.themeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ThemePreference.LIGHT)

    val offlineDrafts: StateFlow<List<LocalDraftNote>> = localStore.draftsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val pendingUploads: StateFlow<List<PendingUploadItem>> = localStore.pendingUploadsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val lastSyncMillis: StateFlow<Long> = localStore.lastSyncMillisFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0L)

    val loginHistory: StateFlow<List<String>> = localStore.loginHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val lastSyncStatus: StateFlow<String> = localStore.lastSyncFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "Synced")

    val backupScheduleFrequency: StateFlow<BackupScheduleFrequency> = localStore.backupScheduleFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), BackupScheduleFrequency.OFF)

    val lastBackupAtMillis: StateFlow<Long> = localStore.lastBackupAtMillisFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0L)

    val lastBackupSummary: StateFlow<String> = localStore.lastBackupSummaryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "")

    val retentionPolicy: StateFlow<BackupRetentionPolicy> = localStore.retentionPolicyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), BackupRetentionPolicy())

    val lastBackupFailure: StateFlow<String?> = localStore.lastBackupFailureFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _localSnapshots = MutableStateFlow(localStore.listLocalBackupSnapshots())
    val localSnapshots: StateFlow<List<LocalBackupSnapshotMeta>> = _localSnapshots.asStateFlow()

    private val _fileInventorySummary = MutableStateFlow(FileInventoryAuditSummary())
    val fileInventorySummary: StateFlow<FileInventoryAuditSummary> = _fileInventorySummary.asStateFlow()

    val phoneProviderConfig: StateFlow<Pair<PhoneAuthProviderType, Boolean>> = localStore.phoneProviderConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PhoneAuthProviderType.FIREBASE_PHONE_AUTH to true)

    private fun <T> Flow<T>.asSafeUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                val safeErr = SecurityRedactor.safeThrowableSummary(rootError, "Failed to load $label")
                AppHealthMonitor.recordEvent("Observer", "WARN", "Observing $label: $safeErr")
                Log.w(TAG, "Error observing $label: $safeErr")
                emit(UiState.Error(SecurityRedactor.redact(rootError.message, 180).ifBlank { "Failed to load $label" }))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val profileState: StateFlow<UiState<UserProfileSettings?>> =
        repository.observeProfile(currentUserId).asSafeUiState("profile")

    @OptIn(ExperimentalCoroutinesApi::class)
    val notesState: StateFlow<UiState<List<NoteRecord>>> =
        _notesPageLimit.flatMapLatest { limit ->
            repository.observeNotes(currentUserId, limit)
        }.asSafeUiState("notes")

    val meetingsState: StateFlow<UiState<List<MeetingRecord>>> =
        repository.observeMeetings(currentUserId).asSafeUiState("meetings")

    val activitiesState: StateFlow<UiState<List<ActivityRecord>>> =
        repository.observeActivities(currentUserId).asSafeUiState("activities")

    @OptIn(ExperimentalCoroutinesApi::class)
    val transactionsState: StateFlow<UiState<List<FinancialTransaction>>> =
        _transactionsPageLimit.flatMapLatest { limit ->
            repository.observeTransactions(currentUserId, limit)
        }.asSafeUiState("transactions")

    val decisionsState: StateFlow<UiState<List<DecisionTask>>> =
        repository.observeDecisions(currentUserId).asSafeUiState("decisions")

    @OptIn(ExperimentalCoroutinesApi::class)
    val documentsState: StateFlow<UiState<List<ArchiveDocument>>> =
        _documentsPageLimit.flatMapLatest { limit ->
            repository.observeDocuments(currentUserId, limit)
        }.asSafeUiState("documents")

    val membersState: StateFlow<UiState<List<WorkspaceMember>>> =
        repository.observeMembers(currentUserId).asSafeUiState("members")

    val auditLogsState: StateFlow<UiState<List<AuditLogEntry>>> =
        repository.observeAuditLogs(currentUserId).asSafeUiState("audit logs")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId).asSafeUiState("notifications")

    val notebookDesignsState: StateFlow<UiState<List<NotebookDesignConfig>>> =
        repository.observeNotebookDesigns(currentUserId).asSafeUiState("notebook designs")

    val registerTemplatesState: StateFlow<UiState<List<CustomRegisterTemplate>>> =
        repository.observeRegisterTemplates(currentUserId).asSafeUiState("register templates")

    val adminWorkspacesState: StateFlow<UiState<List<AdminWorkspace>>> =
        repository.observeAdminWorkspaces(currentUserId).asSafeUiState("admin workspaces")

    val columnTemplatesState: StateFlow<UiState<List<ColumnTemplate>>> =
        repository.observeColumnTemplates(currentUserId).asSafeUiState("column templates")

    @OptIn(ExperimentalCoroutinesApi::class)
    val adminReportsState: StateFlow<UiState<List<AdminReport>>> =
        _reportPageLimit.flatMapLatest { limit ->
            repository.observeAdminReports(currentUserId, limit)
        }.asSafeUiState("admin reports")

    @OptIn(ExperimentalCoroutinesApi::class)
    val customRegistersState: StateFlow<UiState<List<CustomRegisterSchema>>> =
        _reportPageLimit.flatMapLatest { limit ->
            repository.observeCustomRegisters(currentUserId, limit)
        }.asSafeUiState("custom registers")

    @OptIn(ExperimentalCoroutinesApi::class)
    val reportDesignsState: StateFlow<UiState<List<CustomReportDesign>>> =
        _reportPageLimit.flatMapLatest { limit ->
            repository.observeReportDesigns(currentUserId, limit)
        }.asSafeUiState("report designs")

    val backupRecordsState: StateFlow<UiState<List<BackupRecord>>> =
        repository.observeBackupRecords(currentUserId).asSafeUiState("backup records")

    val systemLogsState: StateFlow<UiState<List<SystemMaintenanceLog>>> =
        repository.observeSystemLogs(currentUserId).asSafeUiState("system logs")

    val libraryBooksState: StateFlow<UiState<List<LibraryBookRecord>>> =
        repository.observeLibraryBooks(currentUserId).asSafeUiState("library books")

    val aiAssistantSessionsState: StateFlow<UiState<List<AiAssistantSession>>> =
        repository.observeAiAssistantSessions(currentUserId).asSafeUiState("ai assistant sessions")

    val certificateTemplatesState: StateFlow<UiState<List<CertificateTemplate>>> =
        repository.observeCertificateTemplates(currentUserId).asSafeUiState("certificate templates")

    val certificateApplicationsState: StateFlow<UiState<List<CertificateApplication>>> =
        repository.observeCertificateApplications(currentUserId).asSafeUiState("certificate applications")

    val certificateApprovalsState: StateFlow<UiState<List<CertificateApproval>>> =
        repository.observeCertificateApprovals(currentUserId).asSafeUiState("certificate approvals")

    val certificatesState: StateFlow<UiState<List<CertificateRecord>>> =
        repository.observeCertificates(currentUserId).asSafeUiState("certificates")

    val certificateVersionsState: StateFlow<UiState<List<CertificateVersion>>> =
        repository.observeCertificateVersions(currentUserId).asSafeUiState("certificate versions")

    val certificateAuditLogsState: StateFlow<UiState<List<CertificateAuditLog>>> =
        repository.observeCertificateAuditLogs(currentUserId).asSafeUiState("certificate audit logs")

    val certificateAnalytics: StateFlow<CertificateDashboardAnalytics> = combine(
        certificateApplicationsState,
        certificatesState
    ) { appsUi, certsUi ->
        val apps = (appsUi as? UiState.Success)?.data ?: emptyList()
        val certs = (certsUi as? UiState.Success)?.data ?: emptyList()
        CertificateAnalyticsEngine.compute(apps, certs)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        CertificateDashboardAnalytics(0, 0, 0, 0, 0, emptyMap(), emptyMap())
    )

    val deviceMigrationStatus: StateFlow<DeviceMigrationStatus> = combine(
        profileState,
        backupRecordsState,
        offlineDrafts,
        _fileInventorySummary,
        lastBackupAtMillis
    ) { profileUi, backupsUi, drafts, inv, lastMs ->
        val p = (profileUi as? UiState.Success)?.data
        val recs = (backupsUi as? UiState.Success)?.data ?: emptyList()
        val verifiedCloudCount = recs.count { it.status.equals("VERIFIED", ignoreCase = true) }
        val isCloudLinked = !PhonePasswordAccountEngine.isLocalPhoneUid(currentUserId) || (p?.authProviders?.contains("google.com") == true)
        val accountLabel = when {
            !p?.email.isNullOrBlank() -> p?.email.orEmpty()
            !p?.phoneMasked.isNullOrBlank() -> p?.phoneMasked.orEmpty()
            else -> currentUserId.take(12)
        }
        val dateLabel = if (lastMs > 0L) {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(lastMs))
        } else "-"
        DeviceMigrationStatus(
            accountLinked = isCloudLinked,
            accountLabel = accountLabel,
            cloudVerifiedBackupCount = verifiedCloudCount,
            latestBackupDateLabel = dateLabel,
            offlineDraftsPending = drafts.size,
            missingFilesCount = inv.missingCount + inv.hashMismatchCount,
            isReadyForDeviceMigration = verifiedCloudCount > 0 && drafts.isEmpty() && inv.missingCount == 0
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        DeviceMigrationStatus(
            accountLinked = false,
            accountLabel = "",
            cloudVerifiedBackupCount = 0,
            latestBackupDateLabel = "-",
            offlineDraftsPending = 0,
            missingFilesCount = 0,
            isReadyForDeviceMigration = false
        )
    )

    val reportDashboardMetrics: StateFlow<ReportDashboardMetrics> = combine(
        adminReportsState,
        activitiesState,
        transactionsState
    ) { reportsUi, actUi, txUi ->
        val reports = (reportsUi as? UiState.Success)?.data ?: emptyList()
        val acts = (actUi as? UiState.Success)?.data ?: emptyList()
        val txs = (txUi as? UiState.Success)?.data ?: emptyList()
        val currentMonth = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
        val currentYear = currentMonth.take(4)
        val weeklyBounds = ReportCalculations.calculatePeriodBounds(
            ReportingPeriodType.WEEKLY,
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        )
        val weeklyActFromLog = acts.filter {
            it.activityDate >= weeklyBounds.startDate && it.activityDate <= weeklyBounds.endDate
        }.sumOf { it.activityCount.coerceAtLeast(1L) }
        val weeklyActFromReports = reports.filter { it.periodEnum() == ReportingPeriodType.WEEKLY }
            .sumOf { it.activitiesCompleted }
        val monthlyInc = txs.filter { it.txDate.startsWith(currentMonth) && it.typeEnum() == TransactionType.INCOME }
            .sumOf { it.amountPaisa } +
            reports.filter { it.periodEnum() == ReportingPeriodType.MONTHLY && it.periodLabel.startsWith(currentMonth) }
                .sumOf { it.totalIncomePaisa() }
        val monthlyExp = txs.filter { it.txDate.startsWith(currentMonth) && it.typeEnum() == TransactionType.EXPENDITURE }
            .sumOf { it.amountPaisa } +
            reports.filter { it.periodEnum() == ReportingPeriodType.MONTHLY && it.periodLabel.startsWith(currentMonth) }
                .sumOf { it.totalExpensePaisa() }

        ReportDashboardMetrics(
            totalCount = reports.size,
            submittedCount = reports.count { it.statusEnum() == ReportWorkflowStatus.SUBMITTED },
            pendingReviewCount = reports.count { it.statusEnum().isPendingReview() },
            approvedCount = reports.count { it.statusEnum() == ReportWorkflowStatus.APPROVED },
            returnedCount = reports.count { it.statusEnum() == ReportWorkflowStatus.RETURNED_FOR_CORRECTION },
            draftCount = reports.count { it.statusEnum() == ReportWorkflowStatus.DRAFT },
            weeklyActivitiesCount = weeklyActFromLog + weeklyActFromReports,
            monthlyIncomePaisa = monthlyInc,
            monthlyExpensePaisa = monthlyExp,
            annualReportsCount = reports.count { it.periodEnum() == ReportingPeriodType.ANNUAL || it.startDate.startsWith(currentYear) },
            annualCompletedActivities = acts.filter { it.activityDate.startsWith(currentYear) }
                .sumOf { it.activityCount.coerceAtLeast(1L) } +
                reports.filter { it.startDate.startsWith(currentYear) }.sumOf { it.activitiesCompleted }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ReportDashboardMetrics())

    val financialSummary: StateFlow<FinancialSummary> = combine(
        profileState,
        transactionsState
    ) { prof, txs ->
        val opening = (prof as? UiState.Success)?.data?.openingBalancePaisa ?: 0L
        val txList = (txs as? UiState.Success)?.data ?: emptyList()
        val totalInc = txList.filter { it.typeEnum() == TransactionType.INCOME }.sumOf { it.amountPaisa }
        val totalExp = txList.filter { it.typeEnum() == TransactionType.EXPENDITURE }.sumOf { it.amountPaisa }
        val currentMonth = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
        val monthlyInc = txList.filter { it.txDate.startsWith(currentMonth) && it.typeEnum() == TransactionType.INCOME }.sumOf { it.amountPaisa }
        val monthlyExp = txList.filter { it.txDate.startsWith(currentMonth) && it.typeEnum() == TransactionType.EXPENDITURE }.sumOf { it.amountPaisa }
        val catMap = txList.groupBy { it.category }.mapValues { (_, list) ->
            list.sumOf { if (it.typeEnum() == TransactionType.INCOME) it.amountPaisa else -it.amountPaisa }
        }
        FinancialSummary(
            openingBalancePaisa = opening,
            totalIncomePaisa = totalInc,
            totalExpensePaisa = totalExp,
            currentBalancePaisa = opening + totalInc - totalExp,
            categoryTotals = catMap,
            monthlyNetPaisa = monthlyInc - monthlyExp
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), FinancialSummary())

    val syncConflicts: StateFlow<List<SyncConflict>> = combine(
        offlineDrafts,
        notesState
    ) { drafts, notesUi ->
        val remoteNotes = (notesUi as? UiState.Success)?.data ?: emptyList()
        drafts.mapNotNull { draft ->
            val remote = remoteNotes.firstOrNull { it.id == draft.remoteNoteId }
            if (remote != null) {
                val remoteMillis = remote.updatedAt?.toDate()?.time ?: 0L
                if (remoteMillis > draft.baseRemoteUpdatedMillis && draft.baseRemoteUpdatedMillis > 0L) {
                    SyncConflict(draft, remote)
                } else null
            } else null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val storageQuotaMetrics: StateFlow<StorageQuotaMetrics> = combine(
        documentsState,
        localStorageBytes,
        pendingUploads
    ) { docsUi, localBytes, queue ->
        val docs = (docsUi as? UiState.Success)?.data ?: emptyList()
        val indexed = docs.sumOf {
            if (it.compressedSizeBytes > 0L) it.compressedSizeBytes else it.fileSizeBytes
        }
        val original = docs.sumOf { it.fileSizeBytes.coerceAtLeast(it.compressedSizeBytes) }
        StorageQuotaMetrics(
            totalDocumentsCount = docs.size,
            archivedDocumentsCount = docs.count { it.archived },
            approvedVerifiedCount = docs.count { it.approvalStatus == "APPROVED" && it.verificationCode.isNotBlank() },
            localCacheBytes = localBytes,
            indexedBytes = indexed,
            savedByCompressionBytes = (original - indexed).coerceAtLeast(0L),
            pendingQueueCount = queue.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StorageQuotaMetrics())

    private val primarySearchInputs = combine(
        _advancedSearchFilter,
        adminWorkspacesState,
        adminReportsState,
        documentsState,
        customRegistersState
    ) { filter, workspacesUi, reportsUi, docsUi, regsUi ->
        arrayOf(filter, workspacesUi, reportsUi, docsUi, regsUi)
    }

    private val secondarySearchInputs = combine(
        meetingsState,
        transactionsState,
        notesState,
        activitiesState,
        decisionsState
    ) { mtgsUi, txsUi, notesUi, actsUi, decsUi ->
        arrayOf(mtgsUi, txsUi, notesUi, actsUi, decsUi)
    }

    @Suppress("UNCHECKED_CAST")
    val advancedSearchResults: StateFlow<List<AdvancedSearchHit>> = combine(
        primarySearchInputs,
        secondarySearchInputs,
        libraryBooksState
    ) { p, s, libUi ->
        val filter = p[0] as AdvancedSearchFilter
        val workspaces = ((p[1] as? UiState.Success<List<AdminWorkspace>>)?.data ?: emptyList())
        val authWsIds = workspaces.filter { !it.archived && it.active }.map { it.id }.toSet() + "default"
        val reports = (p[2] as? UiState.Success<List<AdminReport>>)?.data ?: emptyList()
        val docs = (p[3] as? UiState.Success<List<ArchiveDocument>>)?.data ?: emptyList()
        val regs = (p[4] as? UiState.Success<List<CustomRegisterSchema>>)?.data ?: emptyList()
        val mtgs = (s[0] as? UiState.Success<List<MeetingRecord>>)?.data ?: emptyList()
        val txs = (s[1] as? UiState.Success<List<FinancialTransaction>>)?.data ?: emptyList()
        val notes = (s[2] as? UiState.Success<List<NoteRecord>>)?.data ?: emptyList()
        val acts = (s[3] as? UiState.Success<List<ActivityRecord>>)?.data ?: emptyList()
        val decs = (s[4] as? UiState.Success<List<DecisionTask>>)?.data ?: emptyList()
        val books = (libUi as? UiState.Success<List<LibraryBookRecord>>)?.data ?: emptyList()
        AdvancedSearchEngine.searchAuthorized(
            filter = filter,
            authorizedWorkspaceIds = authWsIds,
            reports = reports,
            documents = docs,
            customRegisters = regs,
            meetings = mtgs,
            transactions = txs,
            notes = notes,
            activities = acts,
            decisions = decs,
            libraryBooks = books
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val adminOverviewMetaInputs = combine(
        profileState,
        membersState,
        backupRecordsState,
        systemLogsState,
        storageQuotaMetrics
    ) { profUi, memUi, bkUi, logUi, quota ->
        arrayOf(profUi, memUi, bkUi, logUi, quota)
    }

    @Suppress("UNCHECKED_CAST")
    val adminSystemOverview: StateFlow<AdminSystemOverview> = combine(
        primarySearchInputs,
        secondarySearchInputs,
        adminOverviewMetaInputs,
        isOnline
    ) { p, s, meta, online ->
        val workspaces = (p[1] as? UiState.Success<List<AdminWorkspace>>)?.data ?: emptyList()
        val reports = (p[2] as? UiState.Success<List<AdminReport>>)?.data ?: emptyList()
        val docs = (p[3] as? UiState.Success<List<ArchiveDocument>>)?.data ?: emptyList()
        val regs = (p[4] as? UiState.Success<List<CustomRegisterSchema>>)?.data ?: emptyList()
        val mtgs = (s[0] as? UiState.Success<List<MeetingRecord>>)?.data ?: emptyList()
        val txs = (s[1] as? UiState.Success<List<FinancialTransaction>>)?.data ?: emptyList()
        val notes = (s[2] as? UiState.Success<List<NoteRecord>>)?.data ?: emptyList()
        val acts = (s[3] as? UiState.Success<List<ActivityRecord>>)?.data ?: emptyList()
        val prof = (meta[0] as? UiState.Success<UserProfileSettings?>)?.data
        val members = (meta[1] as? UiState.Success<List<WorkspaceMember>>)?.data ?: emptyList()
        val backups = (meta[2] as? UiState.Success<List<BackupRecord>>)?.data ?: emptyList()
        val sysLogs = (meta[3] as? UiState.Success<List<SystemMaintenanceLog>>)?.data ?: emptyList()
        val quota = meta[4] as StorageQuotaMetrics
        Phase9AdminAnalyticsEngine.buildAdminSystemOverview(
            activeRole = prof?.roleEnum() ?: UserRole.ADMIN,
            workspaces = workspaces,
            members = members,
            documents = docs,
            reports = reports,
            meetings = mtgs,
            notes = notes,
            activities = acts,
            transactions = txs,
            customRegisters = regs,
            backupRecords = backups,
            systemLogs = sysLogs,
            storageQuota = quota,
            storageSoftLimitMb = prof?.storageSoftLimitMb ?: 250L,
            isOnline = online
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AdminSystemOverview())

    init {
        viewModelScope.launch {
            val isLocalPhone = PhonePasswordAccountEngine.isLocalPhoneUid(currentUserId)
            val user = Firebase.auth.currentUser
            if (user != null || isLocalPhone) {
                val localAcc = if (isLocalPhone) accountVaultStore?.findByUid(currentUserId) else null
                repository.ensureUserProfile(
                    displayName = localAcc?.displayName ?: user?.displayName ?: "Administrator",
                    email = user?.email ?: "",
                    phoneNumber = localAcc?.phoneMasked ?: user?.phoneNumber ?: ""
                )
                if (!isLocalPhone && user != null) {
                    val ts = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                    val maskedPhone = user.phoneNumber?.takeIf { it.isNotBlank() }?.let { PhoneIdentityEngine.maskPhoneNumber(it) }
                    val actorLabel = user.email?.takeIf { it.isNotBlank() } ?: maskedPhone ?: user.uid.take(8)
                    localStore.recordLoginEvent("$ts • $actorLabel")
                }
                val existingWorkspaces = repository.observeAdminWorkspaces(currentUserId).first()
                if (existingWorkspaces.isEmpty()) {
                    repository.saveAdminWorkspace(
                        AdminWorkspace(
                            name = localAcc?.workspaceName?.takeIf { it.isNotBlank() } ?: "E-Register Central",
                            code = "WS-CENTRAL-01",
                            level = AdminReportLevel.CENTRAL.name,
                            deadlineDayOfMonth = 5L,
                            active = true
                        )
                    )
                }
                val existingTemplates = repository.observeColumnTemplates(currentUserId).first()
                if (existingTemplates.isEmpty()) {
                    repository.saveColumnTemplate(
                        ColumnTemplate(
                            name = "Standard 12-Section Monthly Table",
                            moduleScope = "ADMIN_REPORT",
                            columns = ReportCalculations.defaultAdminColumns()
                        )
                    )
                }
            }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showStatusMessage(message: String) {
        _statusBanner.value = message
    }

    fun loadMoreReports() {
        _reportPageLimit.value = (_reportPageLimit.value + 50L).coerceAtMost(500L)
    }

    fun loadMoreNotes() {
        _notesPageLimit.value = (_notesPageLimit.value + 50L).coerceAtMost(500L)
    }

    fun loadMoreDocuments() {
        _documentsPageLimit.value = (_documentsPageLimit.value + 50L).coerceAtMost(500L)
    }

    fun loadMoreTransactions() {
        _transactionsPageLimit.value = (_transactionsPageLimit.value + 50L).coerceAtMost(500L)
    }

    fun clearBackupJson() {
        _pendingBackupJson.value = null
    }

    fun onDashboardSearchQueryChanged(query: String) {
        _dashboardSearchQuery.value = query
        dashboardSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _dashboardSearchState.value = DashboardSearchUiState.Idle
            return
        }
        dashboardSearchJob = viewModelScope.launch {
            delay(280L)
            executeDashboardSearch(trimmed)
        }
    }

    fun submitDashboardSearch() {
        val trimmed = _dashboardSearchQuery.value.trim()
        dashboardSearchJob?.cancel()
        if (trimmed.isEmpty()) {
            _dashboardSearchState.value = DashboardSearchUiState.Idle
            return
        }
        dashboardSearchJob = viewModelScope.launch {
            executeDashboardSearch(trimmed)
        }
    }

    fun clearDashboardSearch() {
        dashboardSearchJob?.cancel()
        _dashboardSearchQuery.value = ""
        _dashboardSearchState.value = DashboardSearchUiState.Idle
    }

    private suspend fun executeDashboardSearch(trimmedQuery: String) {
        _dashboardSearchState.value = DashboardSearchUiState.Loading
        try {
            val res = repository.searchNotebooksAndRegisters(trimmedQuery)
            _dashboardSearchState.value = res.fold(
                onSuccess = { results -> DashboardSearchUiState.Success(trimmedQuery, results) },
                onFailure = { err ->
                    DashboardSearchUiState.Error(
                        err.localizedMessage ?: if (language.value == AppLanguage.BENGALI) {
                            "Firestore অনুসন্ধান ব্যর্থ হয়েছে"
                        } else {
                            "Firestore search failed"
                        }
                    )
                }
            )
        } catch (e: CancellationException) {
            throw e
        }
    }

    fun toggleLanguage() {
        val next = if (language.value == AppLanguage.BENGALI) AppLanguage.ENGLISH else AppLanguage.BENGALI
        viewModelScope.launch {
            localStore.setLanguage(next)
            val profile = (profileState.value as? UiState.Success)?.data
            if (profile != null) {
                repository.updateProfileSettings(
                    displayName = profile.displayName,
                    workspaceName = profile.workspaceName,
                    workspaceLabel = profile.workspaceLabel,
                    role = profile.roleEnum(),
                    language = next,
                    themeMode = profile.themeEnum(),
                    openingBalancePaisa = profile.openingBalancePaisa,
                    mfaEnabled = profile.mfaEnabled,
                    notifyTasks = profile.notifyTasks,
                    notifyDeadlines = profile.notifyDeadlines,
                    notifyBackup = profile.notifyBackup,
                    notifySync = profile.notifySync,
                    notifyDocs = profile.notifyDocs,
                    notifyWorkflow = profile.notifyWorkflow,
                    retentionDays = profile.retentionDays,
                    sessionTimeoutMinutes = profile.sessionTimeoutMinutes,
                    notifyMaintenance = profile.notifyMaintenance,
                    autoBackupEnabled = profile.autoBackupEnabled,
                    autoReportReminderEnabled = profile.autoReportReminderEnabled,
                    storageSoftLimitMb = profile.storageSoftLimitMb,
                    notifyCertificates = profile.notifyCertificates
                )
            }
        }
    }

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch {
            localStore.setTheme(theme)
            val profile = (profileState.value as? UiState.Success)?.data
            if (profile != null) {
                repository.updateProfileSettings(
                    displayName = profile.displayName,
                    workspaceName = profile.workspaceName,
                    workspaceLabel = profile.workspaceLabel,
                    role = profile.roleEnum(),
                    language = profile.languageEnum(),
                    themeMode = theme,
                    openingBalancePaisa = profile.openingBalancePaisa,
                    mfaEnabled = profile.mfaEnabled,
                    notifyTasks = profile.notifyTasks,
                    notifyDeadlines = profile.notifyDeadlines,
                    notifyBackup = profile.notifyBackup,
                    notifySync = profile.notifySync,
                    notifyDocs = profile.notifyDocs,
                    notifyWorkflow = profile.notifyWorkflow,
                    retentionDays = profile.retentionDays,
                    sessionTimeoutMinutes = profile.sessionTimeoutMinutes,
                    notifyMaintenance = profile.notifyMaintenance,
                    autoBackupEnabled = profile.autoBackupEnabled,
                    autoReportReminderEnabled = profile.autoReportReminderEnabled,
                    storageSoftLimitMb = profile.storageSoftLimitMb,
                    notifyCertificates = profile.notifyCertificates
                )
            }
        }
    }

    fun saveSettings(
        displayName: String,
        workspaceName: String,
        workspaceLabel: String,
        role: UserRole,
        openingBalanceTaka: String,
        mfaEnabled: Boolean,
        notifyTasks: Boolean,
        notifyDeadlines: Boolean,
        notifyBackup: Boolean,
        notifySync: Boolean,
        notifyDocs: Boolean,
        notifyWorkflow: Boolean,
        retentionDays: Long,
        sessionTimeoutMinutes: Long,
        notifyMaintenance: Boolean = true,
        notifyCertificates: Boolean = true
    ) {
        val paisa = parseTakaToPaisa(openingBalanceTaka) ?: 0L
        val existingProfile = (profileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            val res = repository.updateProfileSettings(
                displayName = displayName,
                workspaceName = workspaceName,
                workspaceLabel = workspaceLabel,
                role = role,
                language = language.value,
                themeMode = themePreference.value,
                openingBalancePaisa = paisa,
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
                autoBackupEnabled = existingProfile?.autoBackupEnabled ?: false,
                autoReportReminderEnabled = existingProfile?.autoReportReminderEnabled ?: true,
                storageSoftLimitMb = existingProfile?.storageSoftLimitMb ?: 250L,
                notifyCertificates = notifyCertificates
            )
            _statusBanner.value = res.fold(
                onSuccess = { if (language.value == AppLanguage.BENGALI) "সেটিংস সংরক্ষিত হয়েছে" else "Settings saved" },
                onFailure = { it.localizedMessage ?: "Failed to save settings" }
            )
        }
    }

    // --- Session Idle Timeout & Manual Security Lock ---
    fun touchSessionActivity() {
        viewModelScope.launch {
            localStore.updateLastActiveMillis(System.currentTimeMillis())
        }
    }

    fun checkSessionTimeout() {
        viewModelScope.launch {
            val lastActive = localStore.lastActiveMillisFlow.first()
            val timeoutMins = ((profileState.value as? UiState.Success)?.data?.sessionTimeoutMinutes ?: 60L).coerceIn(5L, 1440L)
            if (lastActive > 0L && (System.currentTimeMillis() - lastActive) > timeoutMins * 60_000L) {
                _sessionExpired.value = true
                AppHealthMonitor.recordEvent("Session", "INFO", "Session locked after idle timeout (${timeoutMins}m)")
            } else {
                localStore.updateLastActiveMillis(System.currentTimeMillis())
            }
        }
    }

    fun lockSessionNow() {
        _sessionExpired.value = true
        AppHealthMonitor.recordEvent("Session", "INFO", "Session locked manually from Admin Control")
    }

    fun runSecurityRulesAudit(overview: AdminSystemOverview): SecurityRulesAuditReport {
        val profile = (profileState.value as? UiState.Success)?.data
        val backups = (backupRecordsState.value as? UiState.Success)?.data ?: emptyList()
        val sysLogs = (systemLogsState.value as? UiState.Success)?.data ?: emptyList()
        return SecurityRulesAuditEngine.runAudit(
            profile = profile,
            activeRole = overview.activeRole,
            backupRecords = backups,
            systemLogs = sysLogs,
            storageUsagePercent = overview.usagePercentOfSoftLimit,
            sessionTimeoutMinutes = profile?.sessionTimeoutMinutes ?: 60L
        )
    }

    fun acknowledgeSessionExpiredAndSignOut() {
        _sessionExpired.value = false
        viewModelScope.launch {
            localStore.updateLastActiveMillis(0L)
            localStore.setActiveLocalAccountUid(null)
        }
        Firebase.auth.signOut()
    }

    // --- Notebook & Offline Drafts ---
    fun saveNote(note: NoteRecord, forceOfflineDraft: Boolean = false) {
        viewModelScope.launch {
            if (forceOfflineDraft || !isOnline.value) {
                val draft = LocalDraftNote(
                    localId = note.id.ifBlank { "draft_${UUID.randomUUID().toString().take(8)}" },
                    remoteNoteId = note.id.takeIf { it.isNotBlank() },
                    title = note.title,
                    content = note.content,
                    category = note.category,
                    tags = note.tags,
                    templateName = note.templateName,
                    highlighted = note.highlighted,
                    baseRemoteUpdatedMillis = note.updatedAt?.toDate()?.time ?: 0L,
                    savedAtMillis = System.currentTimeMillis()
                )
                localStore.saveDraft(draft)
                localStore.setLastSyncStatus("Pending offline draft")
                _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                    "অফলাইন খসড়া হিসেবে সংরক্ষিত হয়েছে"
                } else {
                    "Saved as local offline draft"
                }
                return@launch
            }

            val res = repository.saveNote(note)
            _statusBanner.value = res.fold(
                onSuccess = {
                    if (language.value == AppLanguage.BENGALI) "নোট সংরক্ষিত হয়েছে" else "Note saved"
                },
                onFailure = { it.localizedMessage ?: "Failed to save note" }
            )
        }
    }

    fun syncOfflineDrafts() {
        viewModelScope.launch {
            val drafts = offlineDrafts.value
            val conflicts = syncConflicts.value.map { it.draft.localId }.toSet()
            var synced = 0
            for (d in drafts) {
                if (d.localId in conflicts) continue
                val note = NoteRecord(
                    id = d.remoteNoteId ?: "",
                    title = d.title,
                    content = d.content,
                    category = d.category,
                    tags = d.tags,
                    templateName = d.templateName,
                    highlighted = d.highlighted,
                    dateLabel = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                )
                val res = repository.saveNote(note)
                if (res.isSuccess) {
                    localStore.removeDraft(d.localId)
                    synced++
                }
            }
            val msg = if (synced > 0) "Synced $synced drafts" else "No conflict-free drafts to sync"
            localStore.setLastSyncStatus(msg)
            _statusBanner.value = msg
        }
    }

    fun resolveConflictKeepLocal(conflict: SyncConflict) {
        viewModelScope.launch {
            val updated = conflict.remoteNote.copy(
                title = conflict.draft.title,
                content = conflict.draft.content,
                category = conflict.draft.category,
                tags = conflict.draft.tags,
                templateName = conflict.draft.templateName,
                highlighted = conflict.draft.highlighted
            )
            val res = repository.saveNote(updated)
            if (res.isSuccess) {
                localStore.removeDraft(conflict.draft.localId)
                _statusBanner.value = "Conflict resolved (kept local changes)"
            }
        }
    }

    fun resolveConflictKeepCloud(conflict: SyncConflict) {
        viewModelScope.launch {
            localStore.removeDraft(conflict.draft.localId)
            _statusBanner.value = "Conflict resolved (kept cloud version)"
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            val res = repository.deleteNote(noteId)
            res.onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    // --- Meetings ---
    fun saveMeeting(meeting: MeetingRecord) {
        viewModelScope.launch {
            val res = repository.saveMeeting(meeting)
            _statusBanner.value = res.fold(
                onSuccess = { if (language.value == AppLanguage.BENGALI) "সভা সংরক্ষিত হয়েছে" else "Meeting saved" },
                onFailure = { it.localizedMessage ?: "Failed to save meeting" }
            )
        }
    }

    fun deleteMeeting(id: String) {
        viewModelScope.launch {
            repository.deleteMeeting(id).onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    // --- Activities ---
    fun saveActivity(activity: ActivityRecord) {
        viewModelScope.launch {
            val res = repository.saveActivity(activity)
            _statusBanner.value = res.fold(
                onSuccess = { if (language.value == AppLanguage.BENGALI) "কার্যক্রম সংরক্ষিত হয়েছে" else "Activity saved" },
                onFailure = { it.localizedMessage ?: "Failed to save activity" }
            )
        }
    }

    fun deleteActivity(id: String) {
        viewModelScope.launch {
            repository.deleteActivity(id).onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    // --- Financial Register ---
    fun addTransaction(tx: FinancialTransaction) {
        viewModelScope.launch {
            val res = repository.addTransaction(tx)
            _statusBanner.value = res.fold(
                onSuccess = { if (language.value == AppLanguage.BENGALI) "লেনদেন সংরক্ষিত হয়েছে" else "Transaction recorded" },
                onFailure = { it.localizedMessage ?: "Failed to add transaction" }
            )
        }
    }

    fun updateTransactionAudited(
        txId: String,
        newDescription: String,
        correctionNote: String,
        currentRevisionCount: Long
    ) {
        viewModelScope.launch {
            val res = repository.updateTransactionAudited(txId, newDescription, correctionNote, currentRevisionCount)
            _statusBanner.value = res.fold(
                onSuccess = { if (language.value == AppLanguage.BENGALI) "অডিটসহ সংশোধন সংরক্ষিত" else "Correction recorded in audit trail" },
                onFailure = { it.localizedMessage ?: "Correction failed" }
            )
        }
    }

    // --- Decisions & Tasks ---
    fun saveDecision(decision: DecisionTask) {
        viewModelScope.launch {
            val res = repository.saveDecision(decision)
            _statusBanner.value = res.fold(
                onSuccess = { if (language.value == AppLanguage.BENGALI) "সিদ্ধান্ত/কাজ সংরক্ষিত হয়েছে" else "Decision/Task saved" },
                onFailure = { it.localizedMessage ?: "Failed to save decision" }
            )
        }
    }

    fun deleteDecision(id: String) {
        viewModelScope.launch {
            repository.deleteDecision(id).onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    // --- Document Center, Offline Queue, Versioning, Scanner & QR Verification ---
    fun saveDocument(
        doc: ArchiveDocument,
        revisionNote: String = "",
        forceOfflineQueue: Boolean = false
    ) {
        viewModelScope.launch {
            if (forceOfflineQueue || !isOnline.value) {
                val queued = PendingUploadItem(
                    localId = "q_${UUID.randomUUID().toString().take(8)}",
                    existingDocId = doc.id,
                    title = doc.title,
                    category = doc.category,
                    refNumber = doc.refNumber,
                    description = doc.description,
                    fileType = doc.fileType,
                    fileSizeBytes = doc.fileSizeBytes,
                    compressedSizeBytes = doc.compressedSizeBytes,
                    contentHash = doc.contentHash,
                    localUriString = doc.uriString,
                    workspaceId = doc.workspaceId,
                    sharedScope = doc.sharedScope,
                    languageCode = doc.languageCode
                )
                localStore.enqueuePendingUpload(queued)
                localStore.setLastSyncStatus("Pending upload queued")
                _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                    "অফলাইন আপলোড কিউতে সংরক্ষিত হয়েছে"
                } else {
                    "Saved to offline upload queue"
                }
                return@launch
            }
            val res = repository.saveDocument(doc, revisionNote)
            res.fold(
                onSuccess = {
                    localStore.recordSyncCompletedMillis()
                    localStore.setLastSyncStatus("Synced")
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                        "নথি ও সংস্করণ সংরক্ষিত হয়েছে"
                    } else {
                        "Document & version saved"
                    }
                },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Failed to save document" }
            )
        }
    }

    fun syncPendingUploads() {
        viewModelScope.launch {
            val queue = pendingUploads.value
            if (queue.isEmpty()) {
                _statusBanner.value = if (language.value == AppLanguage.BENGALI) "অপেক্ষমান কোনো ফাইল নেই" else "No pending uploads"
                return@launch
            }
            val existingDocs = (documentsState.value as? UiState.Success)?.data ?: emptyList()
            var syncedCount = 0
            var conflictCount = 0
            for (item in queue) {
                if (item.statusEnum() == PendingUploadStatus.CONFLICT) {
                    conflictCount++
                    continue
                }
                val hashDup = item.existingDocId.isBlank() &&
                    item.contentHash.isNotBlank() &&
                    existingDocs.any { it.contentHash == item.contentHash }
                val refConflict = item.existingDocId.isBlank() &&
                    existingDocs.any { it.refNumber.equals(item.refNumber, ignoreCase = true) }
                if (hashDup || refConflict) {
                    val reason = if (hashDup) {
                        "Matching SHA-256 checksum already exists in Document Center"
                    } else {
                        "Reference number '${item.refNumber}' already exists remotely"
                    }
                    localStore.markPendingUploadConflict(item.localId, reason)
                    conflictCount++
                    continue
                }
                val doc = ArchiveDocument(
                    id = item.existingDocId,
                    title = item.title,
                    category = item.category,
                    refNumber = item.refNumber,
                    description = item.description,
                    fileType = item.fileType,
                    fileSizeBytes = item.fileSizeBytes,
                    compressedSizeBytes = item.compressedSizeBytes,
                    contentHash = item.contentHash,
                    uploadDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()),
                    uriString = item.localUriString,
                    workspaceId = item.workspaceId,
                    sharedScope = item.sharedScope,
                    languageCode = item.languageCode
                )
                val res = repository.saveDocument(doc, "Synced from offline upload queue")
                if (res.isSuccess) {
                    localStore.removePendingUpload(item.localId)
                    syncedCount++
                }
            }
            if (syncedCount > 0) {
                localStore.recordSyncCompletedMillis()
            }
            localStore.setLastSyncStatus(
                if (conflictCount > 0) "Conflicts: $conflictCount" else "Synced ($syncedCount)"
            )
            _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                "সিঙ্ক সম্পন্ন: ${syncedCount}টি আপলোড, ${conflictCount}টি দ্বন্দ্ব (Conflict)"
            } else {
                "Sync finished: $syncedCount uploaded, $conflictCount conflicts flagged"
            }
        }
    }

    fun resolveUploadConflictKeepLocal(item: PendingUploadItem) {
        viewModelScope.launch {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val uniqueRef = "${item.refNumber}-R${System.currentTimeMillis().toString().takeLast(4)}"
            val doc = ArchiveDocument(
                id = item.existingDocId,
                title = item.title,
                category = item.category,
                refNumber = if (item.existingDocId.isBlank()) uniqueRef else item.refNumber,
                description = item.description,
                fileType = item.fileType,
                fileSizeBytes = item.fileSizeBytes,
                compressedSizeBytes = item.compressedSizeBytes,
                contentHash = item.contentHash,
                uploadDate = today,
                uriString = item.localUriString,
                workspaceId = item.workspaceId,
                sharedScope = item.sharedScope,
                languageCode = item.languageCode
            )
            val res = repository.saveDocument(doc, "Conflict resolved manually (kept local copy)")
            if (res.isSuccess) {
                localStore.removePendingUpload(item.localId)
                localStore.recordSyncCompletedMillis()
                _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                    "দ্বন্দ্ব সমাধান করে লোকাল কপি সংরক্ষিত হয়েছে"
                } else {
                    "Conflict resolved (local copy saved)"
                }
            } else {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Conflict resolution failed"
            }
        }
    }

    fun resolveUploadConflictDiscardLocal(localId: String) {
        viewModelScope.launch {
            localStore.removePendingUpload(localId)
            _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                "লোকাল কিউ আইটেম বাতিল করা হয়েছে"
            } else {
                "Discarded local queued item"
            }
        }
    }

    fun restoreDocumentVersion(doc: ArchiveDocument, version: DocumentVersionRecord, reason: String) {
        viewModelScope.launch {
            val res = repository.restoreDocumentVersion(doc, version, reason)
            _statusBanner.value = res.fold(
                onSuccess = {
                    if (language.value == AppLanguage.BENGALI) {
                        "সংস্করণ v${version.versionNumber} পুনরুদ্ধার হয়েছে"
                    } else {
                        "Restored to version v${version.versionNumber}"
                    }
                },
                onFailure = { it.localizedMessage ?: "Version restore failed" }
            )
        }
    }

    fun approveDocumentForQr(doc: ArchiveDocument, approverLabel: String, onApproved: ((DocumentVerificationReceipt) -> Unit)? = null) {
        viewModelScope.launch {
            val res = repository.approveAndVerifyDocument(doc, approverLabel)
            res.fold(
                onSuccess = { receipt ->
                    _selectedVerifyDocument.value = doc.copy(
                        approvalStatus = "APPROVED",
                        verificationCode = receipt.verificationCode,
                        approvedByLabel = receipt.approvingAccountLabel,
                        approvedAtLabel = receipt.issueDateLabel
                    )
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                        "নথি অনুমোদিত ও QR কোড (${receipt.verificationCode}) তৈরি হয়েছে"
                    } else {
                        "Approved & issued QR code ${receipt.verificationCode}"
                    }
                    onApproved?.invoke(receipt)
                },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Approval failed" }
            )
        }
    }

    fun revokeDocumentQr(doc: ArchiveDocument, reason: String) {
        viewModelScope.launch {
            val res = repository.revokeDocumentVerification(doc, reason)
            _statusBanner.value = res.fold(
                onSuccess = {
                    if (language.value == AppLanguage.BENGALI) "যাচাইকরণ কোড বাতিল করা হয়েছে" else "Verification revoked"
                },
                onFailure = { it.localizedMessage ?: "Revocation failed" }
            )
        }
    }

    fun verifyCodeOnline(code: String, optionalSha256: String = "") {
        val clean = code.trim()
        if (clean.length < 8) {
            val errMsg = if (language.value == AppLanguage.BENGALI) "কমপক্ষে ৮ অক্ষরের ভেরিফিকেশন কোড লিখুন" else "Enter at least an 8-character verification code"
            _verificationLookupState.value = UiState.Error(errMsg)
            _certificateVerificationLookup.value = null
            return
        }
        val limitDecision = ActionRateLimiter.checkAndConsume(RateLimitedAction.QR_VERIFY_LOOKUP, currentUserId)
        if (!limitDecision.allowed) {
            val waitMsg = if (language.value == AppLanguage.BENGALI) {
                "অতিরিক্ত যাচাইকরণ অনুরোধ হয়েছে; ${limitDecision.retryAfterSeconds} সেকেন্ড পর আবার চেষ্টা করুন।"
            } else {
                "Too many verification lookups. Retry in ${limitDecision.retryAfterSeconds}s."
            }
            _verificationLookupState.value = UiState.Error(waitMsg)
            return
        }
        viewModelScope.launch {
            if (clean.startsWith("CERT_", ignoreCase = true)) {
                _verificationLookupState.value = null
                _certificateVerificationLookup.value = UiState.Loading
                val certRes = repository.lookupCertificateVerification(clean)
                _certificateVerificationLookup.value = certRes.fold(
                    onSuccess = { rec -> UiState.Success(rec) },
                    onFailure = { UiState.Error(it.localizedMessage ?: "Certificate verification lookup failed") }
                )
            } else {
                _certificateVerificationLookup.value = null
                _verificationLookupState.value = UiState.Loading
                val res = repository.lookupPublicVerification(clean)
                val receipt = res.getOrNull()
                if (res.isSuccess && receipt == null) {
                    val certHit = repository.lookupCertificateVerification(clean).getOrNull()
                    if (certHit != null) {
                        _verificationLookupState.value = null
                        _certificateVerificationLookup.value = UiState.Success(certHit)
                        return@launch
                    }
                }
                _verificationLookupState.value = res.fold(
                    onSuccess = { found ->
                        UiState.Success(Phase6VerificationUtils.verifyReceiptIntegrity(found, optionalSha256))
                    },
                    onFailure = { UiState.Error(it.localizedMessage ?: "Verification lookup failed") }
                )
            }
        }
    }

    fun clearVerificationLookup() {
        _verificationLookupState.value = null
        _certificateVerificationLookup.value = null
    }

    fun openDocumentInViewer(doc: ArchiveDocument?) {
        _selectedPdfDocument.value = doc
    }

    fun openDocumentForQrVerify(doc: ArchiveDocument?, initialCode: String = "") {
        _selectedVerifyDocument.value = doc
        if (initialCode.isNotBlank()) {
            _deepLinkVerifyCode.value = initialCode
            verifyCodeOnline(initialCode)
        }
    }

    fun updateAdvancedSearchFilter(filter: AdvancedSearchFilter) {
        _advancedSearchFilter.value = filter
    }

    fun saveScannedMultiPagePdf(
        context: Context,
        drafts: List<ScannedPageDraft>,
        title: String,
        refNumber: String,
        category: String,
        workspaceId: String,
        description: String,
        existingDocs: List<ArchiveDocument>,
        onSuccess: (ArchiveDocument) -> Unit
    ) {
        viewModelScope.launch {
            _uploadProgress.value = 0.25f
            val pdfRes = withContext(Dispatchers.IO) {
                MultiPageScannerEngine.buildMultiPagePdf(context, drafts, refNumber.ifBlank { title })
            }
            _uploadProgress.value = null
            pdfRes.fold(
                onSuccess = { generated ->
                    val dup = existingDocs.firstOrNull { it.contentHash == generated.sha256Hash }
                    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    val doc = ArchiveDocument(
                        title = title.trim().ifBlank { "Scanned Register PDF" },
                        category = category,
                        refNumber = refNumber.trim().ifBlank { "SCAN-${System.currentTimeMillis().toString().takeLast(5)}" },
                        description = description.ifBlank { "Multi-page scan (${generated.pageCount} pages)" },
                        fileType = ArchiveFileType.PDF.name,
                        fileSizeBytes = generated.fileSizeBytes,
                        compressedSizeBytes = generated.fileSizeBytes,
                        contentHash = generated.sha256Hash,
                        uploadDate = today,
                        uriString = generated.storedUriString,
                        workspaceId = workspaceId.ifBlank { "default" },
                        languageCode = language.value.code
                    )
                    if (dup != null) {
                        _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                            "একই ফাইলের ডুপ্লিকেট শনাক্ত (${dup.title}) — তবুও সংরক্ষণ করা হচ্ছে"
                        } else {
                            "Duplicate checksum matched (${dup.title}) — saving copy"
                        }
                    }
                    saveDocument(doc, "Multi-page scanner PDF (${generated.pageCount} pages)")
                    refreshLocalStorageUsage()
                    onSuccess(doc)
                },
                onFailure = { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to generate PDF from scan"
                }
            )
        }
    }

    fun deleteDocument(id: String) {
        viewModelScope.launch {
            repository.deleteArchiveDocument(id).onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun refreshLocalStorageUsage() {
        _localStorageBytes.value = localStore.computeLocalStorageBytes()
    }

    suspend fun optimizePickedFile(
        context: Context,
        uri: Uri,
        isImage: Boolean,
        existingDocs: List<ArchiveDocument>,
        explicitExtension: String = ""
    ): Result<OptimizedUploadResult> = withContext(Dispatchers.IO) {
        try {
            _uploadProgress.value = 0.15f
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("Unable to read selected file"))
            val originalSize = bytes.size.toLong()
            if (originalSize > 26_214_400L) {
                _uploadProgress.value = null
                return@withContext Result.failure(IllegalArgumentException("File exceeds 25 MB limit"))
            }

            _uploadProgress.value = 0.45f
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            val hashHex = digest.joinToString("") { "%02x".format(it) }
            val duplicateTitle = existingDocs.firstOrNull { it.contentHash == hashHex && hashHex.isNotBlank() }?.title

            _uploadProgress.value = 0.70f
            val outDir = File(context.filesDir, "optimized_docs").apply { mkdirs() }
            var finalBytes = bytes
            val cleanExt = explicitExtension.lowercase(Locale.US).replace(".", "")
            val ext = when {
                cleanExt in listOf("pdf", "jpg", "jpeg", "png", "docx", "xlsx", "txt") -> cleanExt
                isImage -> "jpg"
                else -> "pdf"
            }
            val outFile = File(outDir, "doc_${System.currentTimeMillis()}.$ext")

            if (isImage) {
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (decoded != null) {
                    val maxDim = 1600
                    val scale = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height, 1f)
                    val targetBmp = if (scale < 1f) {
                        Bitmap.createScaledBitmap(
                            decoded,
                            (decoded.width * scale).toInt().coerceAtLeast(1),
                            (decoded.height * scale).toInt().coerceAtLeast(1),
                            true
                        )
                    } else decoded
                    FileOutputStream(outFile).use { fos ->
                        val fmt = if (ext == "png") Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                        targetBmp.compress(fmt, 80, fos)
                    }
                    finalBytes = outFile.readBytes()
                } else {
                    outFile.writeBytes(bytes)
                }
            } else {
                outFile.writeBytes(bytes)
            }

            _uploadProgress.value = 1.0f
            refreshLocalStorageUsage()
            _uploadProgress.value = null
            Result.success(
                OptimizedUploadResult(
                    originalBytes = originalSize,
                    compressedBytes = finalBytes.size.toLong(),
                    contentHash = hashHex,
                    storedUriString = Uri.fromFile(outFile).toString(),
                    duplicateDocTitle = duplicateTitle
                )
            )
        } catch (e: CancellationException) {
            _uploadProgress.value = null
            throw e
        } catch (e: Exception) {
            _uploadProgress.value = null
            Result.failure(e)
        }
    }

    // --- Notebook Design Center & Template Library ---
    fun saveNotebookDesign(design: NotebookDesignConfig) {
        viewModelScope.launch {
            val res = repository.saveNotebookDesign(design)
            _statusBanner.value = res.fold(
                onSuccess = { if (language.value == AppLanguage.BENGALI) "নোটবুক ডিজাইন সংরক্ষিত হয়েছে" else "Notebook design saved" },
                onFailure = { it.localizedMessage ?: "Failed to save design" }
            )
        }
    }

    fun deleteNotebookDesign(designId: String) {
        viewModelScope.launch {
            repository.deleteNotebookDesign(designId).onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun saveRegisterTemplate(template: CustomRegisterTemplate) {
        viewModelScope.launch {
            val res = repository.saveRegisterTemplate(template)
            _statusBanner.value = res.fold(
                onSuccess = { if (language.value == AppLanguage.BENGALI) "কাস্টম টেমপ্লেট সংরক্ষিত হয়েছে" else "Custom template saved" },
                onFailure = { it.localizedMessage ?: "Failed to save template" }
            )
        }
    }

    fun deleteRegisterTemplate(templateId: String) {
        viewModelScope.launch {
            repository.deleteRegisterTemplate(templateId).onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    // --- Phase 3: Multi-Level Workspaces, Column Engine, Admin Reports & Consolidation ---
    fun selectActiveWorkspace(workspaceId: String) {
        _activeWorkspaceId.value = workspaceId
    }

    fun startOrEditAdminReport(report: AdminReport?) {
        _editingAdminReport.value = report
    }

    fun setAdminReportForPrint(report: AdminReport?) {
        _selectedReportForPrint.value = report
        if (report != null) _selectedConsolidationForPrint.value = null
    }

    fun setConsolidationForPrint(summary: ConsolidatedReportSummary?) {
        _selectedConsolidationForPrint.value = summary
        if (summary != null) _selectedReportForPrint.value = null
    }

    fun saveAdminWorkspace(workspace: AdminWorkspace) {
        viewModelScope.launch {
            val res = repository.saveAdminWorkspace(workspace)
            _statusBanner.value = res.fold(
                onSuccess = { if (language.value == AppLanguage.BENGALI) "প্রশাসনিক ওয়ার্কস্পেস সংরক্ষিত" else "Workspace saved" },
                onFailure = { it.localizedMessage ?: "Failed to save workspace" }
            )
        }
    }

    fun deleteAdminWorkspace(id: String) {
        viewModelScope.launch {
            repository.deleteAdminWorkspace(id).onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun saveColumnTemplate(template: ColumnTemplate) {
        viewModelScope.launch {
            val res = repository.saveColumnTemplate(template)
            _statusBanner.value = res.fold(
                onSuccess = { if (language.value == AppLanguage.BENGALI) "কলাম টেমপ্লেট সংরক্ষিত হয়েছে" else "Column template saved" },
                onFailure = { it.localizedMessage ?: "Failed to save column template" }
            )
        }
    }

    fun deleteColumnTemplate(id: String) {
        viewModelScope.launch {
            repository.deleteColumnTemplate(id).onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun saveAdminReport(report: AdminReport, onSaved: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            val res = repository.saveAdminReport(report)
            res.fold(
                onSuccess = { id ->
                    _editingAdminReport.value = report.copy(id = id)
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) "প্রতিবেদন সংরক্ষিত হয়েছে" else "Report draft saved"
                    onSaved?.invoke(id)
                },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Failed to save report" }
            )
        }
    }

    fun submitAdminReport(report: AdminReport, actorRole: UserRole, onDone: ((AdminReport) -> Unit)? = null) {
        viewModelScope.launch {
            val res = repository.transitionAdminReportStatus(
                report = report,
                targetStatus = ReportWorkflowStatus.SUBMITTED,
                reviewerComments = report.reviewerComments,
                actorRole = actorRole
            )
            res.fold(
                onSuccess = { id ->
                    val updated = report.copy(id = id, status = ReportWorkflowStatus.SUBMITTED.name)
                    _editingAdminReport.value = updated
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) "প্রতিবেদন পর্যালোচনার জন্য দাখিল হয়েছে" else "Report submitted for review"
                    onDone?.invoke(updated)
                },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Failed to submit report" }
            )
        }
    }

    fun reviewAdminReport(
        report: AdminReport,
        targetStatus: ReportWorkflowStatus,
        reviewerComments: String,
        actorRole: UserRole
    ) {
        viewModelScope.launch {
            val res = repository.transitionAdminReportStatus(
                report = report,
                targetStatus = targetStatus,
                reviewerComments = reviewerComments,
                actorRole = actorRole
            )
            res.fold(
                onSuccess = { id ->
                    val updated = report.copy(
                        id = id,
                        status = targetStatus.name,
                        reviewerComments = reviewerComments.ifBlank { report.reviewerComments }
                    )
                    if (_editingAdminReport.value?.id == id) {
                        _editingAdminReport.value = updated
                    }
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                        "প্রতিবেদনের অবস্থা হালনাগাদ: ${targetStatus.labelBn}"
                    } else {
                        "Report status updated: ${targetStatus.labelEn}"
                    }
                },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Review action failed" }
            )
        }
    }

    fun resubmitAdminReport(report: AdminReport, note: String, actorRole: UserRole) {
        viewModelScope.launch {
            val res = repository.transitionAdminReportStatus(
                report = report,
                targetStatus = ReportWorkflowStatus.SUBMITTED,
                reviewerComments = note.ifBlank { "Corrected and resubmitted" },
                actorRole = actorRole
            )
            res.fold(
                onSuccess = { id ->
                    val updated = report.copy(id = id, status = ReportWorkflowStatus.SUBMITTED.name)
                    if (_editingAdminReport.value?.id == id) _editingAdminReport.value = updated
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                        "সংশোধিত প্রতিবেদন পুনরায় দাখিল করা হয়েছে"
                    } else {
                        "Corrected report resubmitted for review"
                    }
                },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Resubmit failed" }
            )
        }
    }

    fun addReportReviewComment(report: AdminReport, comment: String, actorRole: UserRole) {
        viewModelScope.launch {
            val res = repository.addAdminReportReviewComment(report, comment, actorRole)
            _statusBanner.value = res.fold(
                onSuccess = { if (language.value == AppLanguage.BENGALI) "পর্যালোচনা মন্তব্য যোগ হয়েছে" else "Review comment added" },
                onFailure = { it.localizedMessage ?: "Failed to add comment" }
            )
        }
    }

    fun deleteAdminReport(id: String) {
        viewModelScope.launch {
            repository.deleteAdminReport(id).onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    // --- Phase 4: Visual Register Builder & Smart Report Designer ---
    fun selectCustomRegisterForEdit(schema: CustomRegisterSchema?) {
        _editingCustomRegister.value = schema
    }

    fun saveCustomRegister(schema: CustomRegisterSchema, onSaved: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            val res = repository.saveCustomRegister(schema)
            res.fold(
                onSuccess = { id ->
                    _editingCustomRegister.value = schema.copy(id = id)
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) "কাস্টম রেজিস্টার সংরক্ষিত হয়েছে" else "Custom register saved"
                    onSaved?.invoke(id)
                },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Failed to save custom register" }
            )
        }
    }

    fun deleteCustomRegister(id: String) {
        viewModelScope.launch {
            repository.deleteCustomRegister(id).onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun selectReportDesignForEdit(design: CustomReportDesign?) {
        _editingReportDesign.value = design
    }

    fun saveReportDesign(design: CustomReportDesign, onSaved: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            val res = repository.saveReportDesign(design)
            res.fold(
                onSuccess = { id ->
                    _editingReportDesign.value = design.copy(id = id)
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) "রিপোর্ট ডিজাইন সংরক্ষিত হয়েছে" else "Report design saved"
                    onSaved?.invoke(id)
                },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Failed to save report design" }
            )
        }
    }

    fun deleteReportDesign(id: String) {
        viewModelScope.launch {
            repository.deleteReportDesign(id).onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun saveLibraryBook(book: LibraryBookRecord, onSaved: (() -> Unit)? = null) {
        viewModelScope.launch {
            val res = repository.saveLibraryBook(book)
            res.fold(
                onSuccess = {
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) "বইয়ের তথ্য সংরক্ষিত হয়েছে" else "Library book saved"
                    onSaved?.invoke()
                },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Failed to save library book" }
            )
        }
    }

    fun deleteLibraryBook(id: String) {
        viewModelScope.launch {
            repository.deleteLibraryBook(id).fold(
                onSuccess = {
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) "বইয়ের রেকর্ড মুছে ফেলা হয়েছে" else "Library book deleted"
                },
                onFailure = { _statusBanner.value = it.localizedMessage }
            )
        }
    }

    // --- Workspace Members ---
    fun saveWorkspaceMember(member: WorkspaceMember) {
        viewModelScope.launch {
            repository.saveWorkspaceMember(member).onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun deleteWorkspaceMember(id: String) {
        viewModelScope.launch {
            repository.deleteWorkspaceMember(id).onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    // --- Multi-Workspace Configuration & Deadlines (Phase 5) ---
    fun updateWorkspaceDeadlines(ws: AdminWorkspace, monthlyDay: Long, weeklyDay: String) {
        saveAdminWorkspace(
            ws.copy(
                deadlineDayOfMonth = monthlyDay.coerceIn(1L, 28L),
                weeklyDeadlineDay = weeklyDay
            )
        )
    }

    fun archiveAdminWorkspace(ws: AdminWorkspace, archived: Boolean) {
        saveAdminWorkspace(ws.copy(archived = archived, active = !archived))
    }

    fun updateWorkspaceAuthorizedEmails(ws: AdminWorkspace, emails: List<String>) {
        saveAdminWorkspace(
            ws.copy(authorizedEmails = emails.map { it.trim().lowercase(Locale.US) }.filter { it.contains("@") }.distinct())
        )
    }

    // --- Notifications ---
    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun markAllNotificationsRead(unreadIds: List<String>) {
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            repository.markAllNotificationsRead(unreadIds)
            _statusBanner.value = if (language.value == AppLanguage.BENGALI) "সব বিজ্ঞপ্তি পঠিত চিহ্নিত হয়েছে" else "All notifications marked read"
        }
    }

    fun sendDeadlineReminderNotification(workspaceName: String, periodLabel: String, dueDate: String) {
        viewModelScope.launch {
            val dedupKey = NotificationDeduplicator.buildDedupKey(
                NotificationCategory.DEADLINE,
                "${workspaceName}_$periodLabel",
                dueDate
            )
            emitDeduplicatedNotification(
                title = "Deadline Reminder: $workspaceName ($periodLabel)",
                body = "Administrative report due on $dueDate. [$dedupKey]",
                category = NotificationCategory.DEADLINE,
                dedupKey = dedupKey
            )
            _statusBanner.value = if (language.value == AppLanguage.BENGALI) "সময়সীমা রিমাইন্ডার পাঠানো হয়েছে" else "Deadline reminder logged"
        }
    }

    // --- Phase 9: Advanced Administration, Deduplicated Alerts & Automation ---
    fun saveAutomationAndStoragePrefs(
        notifyMaintenance: Boolean,
        autoBackupEnabled: Boolean,
        autoReportReminderEnabled: Boolean,
        storageSoftLimitMb: Long
    ) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val safeLimit = storageSoftLimitMb.coerceIn(50L, 1024L)
        viewModelScope.launch {
            val res = repository.updateProfileSettings(
                displayName = profile.displayName,
                workspaceName = profile.workspaceName,
                workspaceLabel = profile.workspaceLabel,
                role = profile.roleEnum(),
                language = profile.languageEnum(),
                themeMode = profile.themeEnum(),
                openingBalancePaisa = profile.openingBalancePaisa,
                mfaEnabled = profile.mfaEnabled,
                notifyTasks = profile.notifyTasks,
                notifyDeadlines = profile.notifyDeadlines,
                notifyBackup = profile.notifyBackup,
                notifySync = profile.notifySync,
                notifyDocs = profile.notifyDocs,
                notifyWorkflow = profile.notifyWorkflow,
                retentionDays = profile.retentionDays,
                sessionTimeoutMinutes = profile.sessionTimeoutMinutes,
                notifyMaintenance = notifyMaintenance,
                autoBackupEnabled = autoBackupEnabled,
                autoReportReminderEnabled = autoReportReminderEnabled,
                storageSoftLimitMb = safeLimit
            )
            if (res.isSuccess) {
                repository.logSystemEvent(
                    module = "AUTOMATION",
                    severity = "INFO",
                    message = "Updated automation rules (autoBackup=$autoBackupEnabled, autoReminder=$autoReportReminderEnabled, limit=${safeLimit}MB)",
                    resolved = true
                )
            }
            _statusBanner.value = res.fold(
                onSuccess = {
                    if (language.value == AppLanguage.BENGALI) {
                        "অটোমেশন ও স্টোরেজ সীমা সংরক্ষিত হয়েছে"
                    } else {
                        "Automation & storage preferences saved"
                    }
                },
                onFailure = { it.localizedMessage ?: "Failed to update automation settings" }
            )
        }
    }

    private suspend fun emitDeduplicatedNotification(
        title: String,
        body: String,
        category: NotificationCategory,
        dedupKey: String
    ): Boolean {
        val current = (notificationsState.value as? UiState.Success)?.data ?: emptyList()
        if (!NotificationDeduplicator.shouldEmit(current, dedupKey, title, category)) {
            return false
        }
        val res = repository.addNotification(
            title = title,
            body = body,
            category = category,
            dedupKey = dedupKey
        )
        return res.isSuccess
    }

    fun runAutomatedBackupAndHealthCheck() {
        viewModelScope.launch {
            val backups = (backupRecordsState.value as? UiState.Success)?.data ?: emptyList()
            val latest = backups.firstOrNull()
            val hasValidSha = latest != null && latest.checksumSha256.length == 64 && latest.status.equals("VERIFIED", ignoreCase = true)
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            if (!hasValidSha) {
                exportBackupJson(BackupType.SCHEDULED)
                repository.logSystemEvent(
                    module = "BACKUP_CHECK",
                    severity = "WARN",
                    message = "No prior SHA-256 verified backup found; generated scheduled backup snapshot.",
                    resolved = true
                )
            } else {
                repository.logSystemEvent(
                    module = "BACKUP_CHECK",
                    severity = "INFO",
                    message = "Verified latest backup integrity (${latest!!.checksumSha256.take(12)}..., ${latest.recordCount} records).",
                    resolved = true
                )
            }
            val key = NotificationDeduplicator.buildDedupKey(NotificationCategory.AUTOMATION, "backup_check", today)
            emitDeduplicatedNotification(
                title = if (language.value == AppLanguage.BENGALI) "অটোমেটেড ব্যাকআপ ও স্বাস্থ্য যাচাই সম্পন্ন" else "Automated Backup Health Check Complete",
                body = if (hasValidSha) "Latest snapshot SHA-256 integrity confirmed. [$key]" else "Scheduled recovery backup generated & verified. [$key]",
                category = NotificationCategory.AUTOMATION,
                dedupKey = key
            )
            _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                "স্বয়ংক্রিয় ব্যাকআপ ও স্বাস্থ্য যাচাই সম্পন্ন হয়েছে"
            } else {
                "Automated backup & integrity check finished"
            }
        }
    }

    fun runAutomatedDeadlineReminders() {
        viewModelScope.launch {
            val workspaces = (adminWorkspacesState.value as? UiState.Success)?.data ?: emptyList()
            val reports = (adminReportsState.value as? UiState.Success)?.data ?: emptyList()
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val deadlines = Phase5Calculations.buildCalendarDeadlines(
                workspaces = workspaces,
                reports = reports,
                periodType = ReportingPeriodType.MONTHLY,
                anchorIsoDate = today
            )
            var sent = 0
            deadlines.filter {
                it.scheduleState == CalendarScheduleState.DUE_SOON ||
                    it.scheduleState == CalendarScheduleState.OVERDUE
            }.forEach { item ->
                val key = NotificationDeduplicator.buildDedupKey(
                    NotificationCategory.DEADLINE,
                    "${item.workspaceId}_${item.periodLabel}",
                    today
                )
                val body = "Due ${item.dueDate} (${item.scheduleState.name}) [$key]"
                if (emitDeduplicatedNotification(
                        title = "Deadline Alert: ${item.workspaceName} (${item.periodLabel})",
                        body = body,
                        category = NotificationCategory.DEADLINE,
                        dedupKey = key
                    )
                ) {
                    sent++
                }
            }
            repository.logSystemEvent(
                module = "DEADLINE_DISPATCHER",
                severity = "INFO",
                message = "Checked ${deadlines.size} workspaces; dispatched $sent deduplicated reminder(s).",
                resolved = true
            )
            _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                "${sent}টি ডুপ্লিকেটমুক্ত সময়সীমা রিমাইন্ডার পাঠানো হয়েছে"
            } else {
                "Dispatched $sent deduplicated deadline reminder(s)"
            }
        }
    }

    fun retrySystemLog(log: SystemMaintenanceLog) {
        viewModelScope.launch {
            val res = repository.retryOrResolveSystemLog(
                logId = log.id,
                nextRetryCount = log.retryCount + 1L,
                resolved = true
            )
            _statusBanner.value = res.fold(
                onSuccess = {
                    if (language.value == AppLanguage.BENGALI) "সিস্টেম টাস্ক পুনঃচেষ্টা ও সমাধান সম্পন্ন" else "System task retried & resolved"
                },
                onFailure = { it.localizedMessage ?: "Retry failed" }
            )
        }
    }

    fun exportAggregateAnalyticsXlsx(
        granularity: AnalyticsGranularity,
        startDate: String,
        endDate: String
    ) {
        val rate = ActionRateLimiter.checkAndConsume(RateLimitedAction.ANALYTICS_EXPORT, currentUserId)
        if (!rate.allowed) {
            _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                "রপ্তানি সীমা সাময়িকভাবে পূর্ণ; ${rate.retryAfterSeconds} সেকেন্ড পর চেষ্টা করুন।"
            } else {
                "Export rate limit reached; retry in ${rate.retryAfterSeconds}s."
            }
            return
        }
        val docs = (documentsState.value as? UiState.Success)?.data ?: emptyList()
        val reports = (adminReportsState.value as? UiState.Success)?.data ?: emptyList()
        val mtgs = (meetingsState.value as? UiState.Success)?.data ?: emptyList()
        val acts = (activitiesState.value as? UiState.Success)?.data ?: emptyList()
        val txs = (transactionsState.value as? UiState.Success)?.data ?: emptyList()
        val summary = Phase9AdminAnalyticsEngine.buildAggregateAnalytics(
            granularity = granularity,
            startDate = startDate,
            endDate = endDate,
            documents = docs,
            reports = reports,
            meetings = mtgs,
            activities = acts,
            transactions = txs
        )
        val (headers, rows) = Phase9AdminAnalyticsEngine.buildAnalyticsTable(summary, language.value)
        _pendingAnalyticsXlsx.value = RegisterExportManager.buildXlsxBytes(
            sheetName = "Aggregate_${granularity.name}",
            headers = headers,
            rows = rows
        )
    }

    fun exportAggregateAnalyticsPdf(
        context: Context,
        granularity: AnalyticsGranularity,
        startDate: String,
        endDate: String,
        onFileReady: (File) -> Unit
    ) {
        val rate = ActionRateLimiter.checkAndConsume(RateLimitedAction.ANALYTICS_EXPORT, currentUserId)
        if (!rate.allowed) {
            _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                "PDF রপ্তানি সীমা পূর্ণ; ${rate.retryAfterSeconds} সেকেন্ড পর চেষ্টা করুন।"
            } else {
                "Analytics export limit reached; retry in ${rate.retryAfterSeconds}s."
            }
            return
        }
        viewModelScope.launch {
            val docs = (documentsState.value as? UiState.Success)?.data ?: emptyList()
            val reports = (adminReportsState.value as? UiState.Success)?.data ?: emptyList()
            val mtgs = (meetingsState.value as? UiState.Success)?.data ?: emptyList()
            val acts = (activitiesState.value as? UiState.Success)?.data ?: emptyList()
            val txs = (transactionsState.value as? UiState.Success)?.data ?: emptyList()
            val summary = Phase9AdminAnalyticsEngine.buildAggregateAnalytics(
                granularity = granularity,
                startDate = startDate,
                endDate = endDate,
                documents = docs,
                reports = reports,
                meetings = mtgs,
                activities = acts,
                transactions = txs
            )
            val overview = adminSystemOverview.value
            val lang = language.value
            val fileRes = runCatching {
                withContext(Dispatchers.IO) {
                    RegisterPrintManager.buildAnalyticsSummaryPdf(context, summary, overview, lang)
                }
            }
            fileRes.fold(
                onSuccess = { f ->
                    onFileReady(f)
                    _statusBanner.value = if (lang == AppLanguage.BENGALI) {
                        "স্মার্ট অ্যানালিটিক্স PDF প্রতিবেদন তৈরি হয়েছে।"
                    } else {
                        "Smart Analytics PDF summary ready."
                    }
                },
                onFailure = { err ->
                    AppHealthMonitor.recordEvent("AnalyticsPdf", "ERROR", SecurityRedactor.safeThrowableSummary(err))
                    _statusBanner.value = err.localizedMessage ?: "Analytics PDF generation failed"
                }
            )
        }
    }

    fun clearPendingAnalyticsXlsx() {
        _pendingAnalyticsXlsx.value = null
    }

    // --- Calendar & Comparison Export Buffers ---
    fun requestCalendarCsvExport(csvText: String) {
        _pendingCalendarCsv.value = csvText
    }

    fun clearPendingCalendarCsv() {
        _pendingCalendarCsv.value = null
    }

    fun requestComparisonCsvExport(csvText: String) {
        _pendingComparisonCsv.value = csvText
    }

    fun clearPendingComparisonCsv() {
        _pendingComparisonCsv.value = null
    }

    fun clearPendingFullCsvBackup() {
        _pendingFullCsvBackup.value = null
    }

    // --- Phase 5 & Phase 13 Backup, File Inventory, Retention & 5-Step Verified Restore ---
    fun setBackupScheduleFrequency(freq: BackupScheduleFrequency, context: Context? = null) {
        viewModelScope.launch {
            localStore.setBackupScheduleFrequency(freq)
            context?.let { ScheduledBackupJobService.schedule(it, freq) }
            _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                "নির্ধারিত ব্যাকআপ সময়সূচি: ${freq.labelBn}"
            } else {
                "Scheduled backup set to ${freq.labelEn}"
            }
        }
    }

    fun refreshLocalSnapshots() {
        _localSnapshots.value = localStore.listLocalBackupSnapshots()
        refreshLocalStorageUsage()
    }

    fun exportBackupJson(backupType: BackupType = BackupType.MANUAL) {
        viewModelScope.launch {
            val notes = (notesState.value as? UiState.Success)?.data ?: emptyList()
            val meetings = (meetingsState.value as? UiState.Success)?.data ?: emptyList()
            val activities = (activitiesState.value as? UiState.Success)?.data ?: emptyList()
            val transactions = (transactionsState.value as? UiState.Success)?.data ?: emptyList()
            val decisions = (decisionsState.value as? UiState.Success)?.data ?: emptyList()
            val documents = (documentsState.value as? UiState.Success)?.data ?: emptyList()
            val customRegisters = (customRegistersState.value as? UiState.Success)?.data ?: emptyList()
            val reportDesigns = (reportDesignsState.value as? UiState.Success)?.data ?: emptyList()
            val adminWorkspaces = (adminWorkspacesState.value as? UiState.Success)?.data ?: emptyList()
            val adminReports = (adminReportsState.value as? UiState.Success)?.data ?: emptyList()
            val columnTemplates = (columnTemplatesState.value as? UiState.Success)?.data ?: emptyList()
            val registerTemplates = (registerTemplatesState.value as? UiState.Success)?.data ?: emptyList()
            val members = (membersState.value as? UiState.Success)?.data ?: emptyList()
            val libraryBooks = (libraryBooksState.value as? UiState.Success)?.data ?: emptyList()
            val profile = (profileState.value as? UiState.Success)?.data

            val res = repository.exportWorkspaceBackupJson(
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
                profile = profile,
                backupType = backupType
            )
            res.fold(
                onSuccess = { json ->
                    val verification = repository.verifyWorkspaceBackupJson(json, currentUserId)
                    val total = notes.size + meetings.size + activities.size + transactions.size +
                        decisions.size + documents.size + customRegisters.size + reportDesigns.size +
                        adminWorkspaces.size + adminReports.size + columnTemplates.size +
                        registerTemplates.size + members.size + libraryBooks.size
                    localStore.saveLocalSnapshotArchive(
                        jsonText = json,
                        checksum = verification.computedSha256,
                        recordCount = total,
                        backupType = backupType
                    )
                    localStore.recordBackupTimestamp(System.currentTimeMillis(), "${backupType.name} JSON ($total)")
                    localStore.recordLastBackupFailure(null)
                    refreshLocalSnapshots()
                    if (backupType == BackupType.MANUAL) {
                        _pendingBackupJson.value = json
                    }
                    if (retentionPolicy.value.autoPruneEnabled) {
                        runRetentionCleanup(silent = true)
                    }
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                        "যাচাইকৃত JSON ব্যাকআপ সম্পন্ন ($total রেকর্ড)"
                    } else {
                        "Verified JSON backup complete ($total records)"
                    }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "Backup failed"
                    localStore.recordLastBackupFailure(msg)
                    _statusBanner.value = msg
                }
            )
        }
    }

    fun retryLastFailedBackup() {
        viewModelScope.launch {
            localStore.recordLastBackupFailure(null)
            exportBackupJson(BackupType.MANUAL)
        }
    }

    fun dismissLastBackupFailure() {
        viewModelScope.launch {
            localStore.recordLastBackupFailure(null)
        }
    }

    fun updateRetentionPolicy(policy: BackupRetentionPolicy) {
        viewModelScope.launch {
            localStore.setRetentionPolicy(policy)
            _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                "ব্যাকআপ সংরক্ষণ নীতি হালনাগাদ হয়েছে (দৈনিক: ${policy.dailyCount}, সাপ্তাহিক: ${policy.weeklyCount}, মাসিক: ${policy.monthlyCount})"
            } else {
                "Retention policy updated (Daily: ${policy.dailyCount}, Weekly: ${policy.weeklyCount}, Monthly: ${policy.monthlyCount})"
            }
        }
    }

    fun runRetentionCleanup(silent: Boolean = false) {
        viewModelScope.launch {
            val allRecords = (backupRecordsState.value as? UiState.Success)?.data ?: emptyList()
            val policy = retentionPolicy.value
            val obsolete = RetentionPolicyEngine.selectObsoleteBackups(allRecords, policy)
            var deleted = 0
            obsolete.forEach { rec ->
                if (repository.deleteObsoleteBackupRecord(rec.id, allRecords).isSuccess) {
                    deleted++
                }
            }
            if (!silent || deleted > 0) {
                _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                    if (deleted == 0) "মোছার মতো কোনো পুরোনো ব্যাকআপ নেই (সর্বশেষ রিকভারি পয়েন্ট সুরক্ষিত)।"
                    else "${deleted}টি পুরোনো অপ্রয়োজনীয় ব্যাকআপ মোছা হয়েছে (সর্বশেষ রিকভারি পয়েন্ট সুরক্ষিত)।"
                } else {
                    if (deleted == 0) "No obsolete backups exceeded retention limits (last recovery point protected)."
                    else "Removed $deleted obsolete backup records (last recovery point preserved)."
                }
            }
        }
    }

    fun deleteSingleBackupRecord(rec: BackupRecord) {
        viewModelScope.launch {
            val allRecords = (backupRecordsState.value as? UiState.Success)?.data ?: emptyList()
            val res = repository.deleteObsoleteBackupRecord(rec.id, allRecords)
            _statusBanner.value = res.fold(
                onSuccess = {
                    if (language.value == AppLanguage.BENGALI) "পুরোনো ব্যাকআপ রেকর্ড মোছা হয়েছে।"
                    else "Obsolete backup record removed."
                },
                onFailure = { err ->
                    err.localizedMessage ?: "Protected backup cannot be deleted."
                }
            )
        }
    }

    fun exportLocalSnapshotByFileName(fileName: String) {
        val raw = localStore.readLocalSnapshotArchive(fileName)
        if (!raw.isNullOrBlank()) {
            _pendingBackupJson.value = raw
        } else {
            _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                "লোকাল স্ন্যাপশট ফাইল পাওয়া যায়নি।"
            } else {
                "Local snapshot file could not be read."
            }
        }
    }

    fun restoreFromLocalSnapshot(fileName: String) {
        val raw = localStore.readLocalSnapshotArchive(fileName)
        if (!raw.isNullOrBlank()) {
            verifyBackupForRestore(raw)
        } else {
            _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                "লোকাল স্ন্যাপশট পড়া যায়নি।"
            } else {
                "Unable to open local snapshot file."
            }
        }
    }

    fun runFileInventoryAudit(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val docs = (documentsState.value as? UiState.Success)?.data ?: emptyList()
            val summary = BackupFileInventoryEngine.audit(
                documents = docs,
                uriReadableCheck = { uriStr ->
                    if (uriStr.startsWith("file://")) {
                        val path = Uri.parse(uriStr).path
                        !path.isNullOrBlank() && File(path).exists()
                    } else {
                        runCatching {
                            context.contentResolver.openInputStream(Uri.parse(uriStr))?.use { it.read() >= 0 } ?: false
                        }.getOrDefault(false)
                    }
                },
                shaComputeCheck = { uriStr ->
                    runCatching {
                        val stream = if (uriStr.startsWith("file://")) {
                            val path = Uri.parse(uriStr).path ?: return@runCatching null
                            File(path).inputStream()
                        } else {
                            context.contentResolver.openInputStream(Uri.parse(uriStr)) ?: return@runCatching null
                        }
                        stream.use { input ->
                            val digest = MessageDigest.getInstance("SHA-256")
                            val buf = ByteArray(8192)
                            var r = input.read(buf)
                            while (r > 0) {
                                digest.update(buf, 0, r)
                                r = input.read(buf)
                            }
                            digest.digest().joinToString("") { "%02x".format(it) }
                        }
                    }.getOrNull()
                }
            )
            _fileInventorySummary.value = summary
        }
    }

    fun relinkMissingDocumentUri(context: Context, documentId: String, newUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val docs = (documentsState.value as? UiState.Success)?.data ?: emptyList()
            val existing = docs.firstOrNull { it.id == documentId } ?: return@launch
            val optimized = optimizePickedFile(
                context = context,
                uri = newUri,
                isImage = existing.fileType.uppercase(Locale.US) in setOf("JPG", "JPEG", "PNG"),
                existingDocs = emptyList(),
                explicitExtension = existing.fileType
            ).getOrNull()
            if (optimized == null) {
                _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                    "ফাইল পড়া বা পুনরায় সংযুক্ত করা যায়নি।"
                } else {
                    "Could not read selected file for relinking."
                }
                return@launch
            }
            val updated = existing.copy(
                uriString = optimized.storedUriString,
                contentHash = optimized.contentHash,
                fileSizeBytes = optimized.originalBytes,
                compressedSizeBytes = optimized.compressedBytes
            )
            val res = repository.saveDocument(updated, "Re-linked local attachment from backup inventory")
            res.onSuccess {
                refreshLocalStorageUsage()
                runFileInventoryAudit(context)
            }
            _statusBanner.value = res.fold(
                onSuccess = {
                    if (language.value == AppLanguage.BENGALI) "ডকুমেন্ট ফাইল সফলভাবে পুনরায় সংযুক্ত হয়েছে।"
                    else "Document attachment re-linked and verified."
                },
                onFailure = { it.localizedMessage ?: "Failed to re-link file" }
            )
        }
    }

    fun exportFullCsvBackup() {
        viewModelScope.launch {
            val notes = (notesState.value as? UiState.Success)?.data ?: emptyList()
            val meetings = (meetingsState.value as? UiState.Success)?.data ?: emptyList()
            val activities = (activitiesState.value as? UiState.Success)?.data ?: emptyList()
            val transactions = (transactionsState.value as? UiState.Success)?.data ?: emptyList()
            val decisions = (decisionsState.value as? UiState.Success)?.data ?: emptyList()
            val reports = (adminReportsState.value as? UiState.Success)?.data ?: emptyList()
            val csv = RegisterExportManager.buildWorkspaceCsvBackup(
                notes = notes,
                meetings = meetings,
                activities = activities,
                transactions = transactions,
                decisions = decisions,
                reports = reports
            )
            val total = (notes.size + meetings.size + activities.size + transactions.size + decisions.size + reports.size).toLong()
            val sha = Phase5Calculations.sha256Hex(csv)
            repository.recordBackupArtifact(
                backupType = BackupType.MANUAL,
                format = BackupFormat.CSV,
                checksumSha256 = sha,
                recordCount = total,
                sizeBytes = csv.toByteArray(Charsets.UTF_8).size.toLong(),
                summaryNote = "CSV archive export ($total rows)"
            )
            localStore.recordBackupTimestamp(System.currentTimeMillis(), "CSV ($total)")
            _pendingFullCsvBackup.value = csv
        }
    }

    fun recordPdfArchiveBackup(recordCount: Long, sizeBytes: Long, summaryNote: String) {
        viewModelScope.launch {
            val sha = Phase5Calculations.sha256Hex("$summaryNote|$sizeBytes|${System.currentTimeMillis()}")
            repository.recordBackupArtifact(
                backupType = BackupType.MANUAL,
                format = BackupFormat.PDF,
                checksumSha256 = sha,
                recordCount = recordCount,
                sizeBytes = sizeBytes,
                summaryNote = summaryNote
            )
            localStore.recordBackupTimestamp(System.currentTimeMillis(), "PDF Archive ($recordCount)")
        }
    }

    fun runDueScheduledBackupIfNeeded() {
        viewModelScope.launch {
            val freq = localStore.backupScheduleFlow.first()
            if (freq == BackupScheduleFrequency.OFF) return@launch
            val lastMillis = localStore.lastBackupAtMillisFlow.first()
            val now = System.currentTimeMillis()
            if (lastMillis > 0L && (now - lastMillis) < freq.intervalMillis) return@launch
            val reportsLoaded = adminReportsState.value is UiState.Success
            if (reportsLoaded) {
                exportBackupJson(BackupType.SCHEDULED)
            }
        }
    }

    fun verifyBackupForRestore(jsonText: String) {
        val result = repository.verifyWorkspaceBackupJson(jsonText, currentUserId)
        _backupVerificationState.value = result
        _pendingRestoreJson.value = if (result.isValid) jsonText else null
        if (!result.isValid) {
            viewModelScope.launch { localStore.recordLastBackupFailure(result.errorMessage) }
            _statusBanner.value = result.errorMessage
        }
    }

    fun confirmVerifiedRestore() {
        val jsonText = _pendingRestoreJson.value ?: return
        viewModelScope.launch {
            val notes = (notesState.value as? UiState.Success)?.data ?: emptyList()
            val meetings = (meetingsState.value as? UiState.Success)?.data ?: emptyList()
            val activities = (activitiesState.value as? UiState.Success)?.data ?: emptyList()
            val transactions = (transactionsState.value as? UiState.Success)?.data ?: emptyList()
            val decisions = (decisionsState.value as? UiState.Success)?.data ?: emptyList()
            val documents = (documentsState.value as? UiState.Success)?.data ?: emptyList()
            val customRegisters = (customRegistersState.value as? UiState.Success)?.data ?: emptyList()
            val reportDesigns = (reportDesignsState.value as? UiState.Success)?.data ?: emptyList()
            val adminWorkspaces = (adminWorkspacesState.value as? UiState.Success)?.data ?: emptyList()
            val adminReports = (adminReportsState.value as? UiState.Success)?.data ?: emptyList()
            val columnTemplates = (columnTemplatesState.value as? UiState.Success)?.data ?: emptyList()
            val registerTemplates = (registerTemplatesState.value as? UiState.Success)?.data ?: emptyList()
            val members = (membersState.value as? UiState.Success)?.data ?: emptyList()
            val libraryBooks = (libraryBooksState.value as? UiState.Success)?.data ?: emptyList()
            val profile = (profileState.value as? UiState.Success)?.data

            val (recoveryJson, recoveryChecksum) = repository.buildBackupJsonPayload(
                ownerUid = currentUserId,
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
            val currentCount = (notes.size + meetings.size + activities.size + transactions.size +
                decisions.size + documents.size + customRegisters.size + reportDesigns.size +
                adminWorkspaces.size + adminReports.size + columnTemplates.size +
                registerTemplates.size + members.size + libraryBooks.size).toLong()

            val res = repository.restoreWorkspaceBackupWithRecoveryPoint(
                jsonText = jsonText,
                currentRecoverySnapshotJson = recoveryJson,
                currentRecoveryChecksum = recoveryChecksum,
                currentRecoveryCount = currentCount,
                onSaveLocalRecoveryPoint = { snap ->
                    localStore.saveLocalSnapshotArchive(
                        jsonText = snap,
                        checksum = recoveryChecksum,
                        recordCount = currentCount.toInt(),
                        backupType = BackupType.RECOVERY_POINT
                    )
                }
            )
            _pendingRestoreJson.value = null
            _backupVerificationState.value = null
            refreshLocalSnapshots()
            _statusBanner.value = res.fold(
                onSuccess = { count ->
                    localStore.recordLastBackupFailure(null)
                    if (language.value == AppLanguage.BENGALI) {
                        "সেফটি রিকভারি পয়েন্ট সংরক্ষণ করে ${count}টি নতুন রেকর্ড পুনরুদ্ধার সম্পন্ন (ডুপ্লিকেট এড়ানো হয়েছে)"
                    } else {
                        "Saved safety recovery point & restored $count missing records without duplicates"
                    }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "Restore failed"
                    localStore.recordLastBackupFailure(msg)
                    msg
                }
            )
        }
    }

    fun cancelRestorePreview() {
        _pendingRestoreJson.value = null
        _backupVerificationState.value = null
    }

    fun purgeNonFinancialData() {
        viewModelScope.launch {
            val res = repository.deleteAllUserRecords()
            _statusBanner.value = res.fold(
                onSuccess = { "Non-financial workspace records cleared" },
                onFailure = { it.localizedMessage ?: "Purge failed" }
            )
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            val res = repository.deleteFullAccountAndData()
            res.fold(
                onSuccess = {
                    onDeleted()
                },
                onFailure = { err ->
                    _statusBanner.value = if (err is FirebaseAuthRecentLoginRequiredException) {
                        if (language.value == AppLanguage.BENGALI) {
                            "নিরাপত্তার জন্য পুনরায় লগইন করে অ্যাকাউন্ট মুছুন"
                        } else {
                            "Please sign out and sign back in recently before deleting your account."
                        }
                    } else {
                        err.localizedMessage ?: "Account deletion failed"
                    }
                }
            )
        }
    }

    suspend fun checkPhoneAvailabilityForLink(phoneHash: String): Result<Boolean> {
        return repository.checkPhoneHashAvailable(phoneHash)
    }

    fun linkOrUpdateMobileIdentity(
        credential: PhoneAuthCredential,
        e164: String,
        dialCode: String,
        isUpdate: Boolean,
        previousPhoneHash: String?,
        onCompleted: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            val lang = language.value
            val authOpRes: Result<Unit> = if (isUpdate) {
                PhoneAuthController.updatePhoneOnCurrentUser(credential, lang)
            } else {
                PhoneAuthController.linkPhoneToCurrentUser(credential, lang).map { Unit }
            }
            if (authOpRes.isFailure) {
                val err = authOpRes.exceptionOrNull() ?: IllegalStateException("Phone verification failed")
                _statusBanner.value = err.localizedMessage
                onCompleted(Result.failure(err))
                return@launch
            }
            val finalizeRes = repository.finalizePhoneLink(
                e164 = e164,
                dialCode = dialCode,
                linkedVia = if (isUpdate) "PHONE_UPDATE" else "PHONE_LINK",
                previousPhoneHash = previousPhoneHash
            )
            finalizeRes.fold(
                onSuccess = { masked ->
                    _statusBanner.value = if (lang == AppLanguage.BENGALI) {
                        "মোবাইল নম্বর ($masked) সফলভাবে অ্যাকাউন্টের সাথে যুক্ত হয়েছে।"
                    } else {
                        "Verified mobile ($masked) linked to your account."
                    }
                    onCompleted(Result.success(masked))
                },
                onFailure = { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to finalize phone link"
                    onCompleted(Result.failure(err))
                }
            )
        }
    }

    fun unlinkMobileIdentity() {
        viewModelScope.launch {
            val lang = language.value
            val currentProfile = (profileState.value as? UiState.Success)?.data
            val prevHash = currentProfile?.phoneHash.orEmpty()
            val unlinkAuthRes = PhoneAuthController.unlinkPhoneFromCurrentUser(lang)
            if (unlinkAuthRes.isFailure) {
                _statusBanner.value = unlinkAuthRes.exceptionOrNull()?.localizedMessage ?: "Cannot unlink mobile number"
                return@launch
            }
            val res = repository.finalizePhoneUnlink(prevHash)
            _statusBanner.value = res.fold(
                onSuccess = {
                    if (lang == AppLanguage.BENGALI) "মোবাইল নম্বর অ্যাকাউন্ট থেকে সংযোগ বিচ্ছিন্ন করা হয়েছে।"
                    else "Mobile number unlinked from your account."
                },
                onFailure = { it.localizedMessage ?: "Unlink failed" }
            )
        }
    }

    fun linkGoogleAccount(context: Context) {
        viewModelScope.launch {
            val lang = language.value
            val cm = CredentialManager.create(context)
            val res = PhoneAuthController.linkGoogleToCurrentUser(context, cm, lang)
            res.fold(
                onSuccess = { linkedEmail ->
                    val user = Firebase.auth.currentUser
                    repository.ensureUserProfile(
                        displayName = user?.displayName ?: "Administrator",
                        email = linkedEmail.ifBlank { user?.email.orEmpty() },
                        phoneNumber = user?.phoneNumber.orEmpty()
                    )
                    _statusBanner.value = if (lang == AppLanguage.BENGALI) {
                        "Google অ্যাকাউন্ট ($linkedEmail) সফলভাবে যুক্ত হয়েছে।"
                    } else {
                        "Google account ($linkedEmail) linked successfully."
                    }
                },
                onFailure = { err ->
                    _statusBanner.value = err.localizedMessage ?: "Google linking failed"
                }
            )
        }
    }

    fun changeMobileAccountPassword(
        currentPassword: String,
        newPassword: String,
        confirmNewPassword: String,
        onCompleted: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val lang = language.value
            val vault = accountVaultStore
            if (vault == null) {
                onCompleted(Result.failure(IllegalStateException("Account vault unavailable")))
                return@launch
            }
            val res = vault.changePassword(
                uid = currentUserId,
                currentPassword = currentPassword,
                newPassword = newPassword,
                confirmNewPassword = confirmNewPassword,
                language = lang
            )
            res.fold(
                onSuccess = {
                    _statusBanner.value = if (lang == AppLanguage.BENGALI) {
                        "পাসওয়ার্ড সফলভাবে পরিবর্তন করা হয়েছে।"
                    } else {
                        "Password updated successfully."
                    }
                    onCompleted(Result.success(Unit))
                },
                onFailure = { err ->
                    onCompleted(Result.failure(err))
                }
            )
        }
    }

    fun updateMobileAccountPhone(
        currentPassword: String,
        newRawPhone: String,
        newDialCode: String,
        onCompleted: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            val lang = language.value
            val vault = accountVaultStore
            if (vault == null) {
                onCompleted(Result.failure(IllegalStateException("Account vault unavailable")))
                return@launch
            }
            val res = vault.updateAccountPhone(
                uid = currentUserId,
                currentPassword = currentPassword,
                newRawPhone = newRawPhone,
                newDialCode = newDialCode,
                language = lang
            )
            res.fold(
                onSuccess = { updatedRec ->
                    if (PhonePasswordAccountEngine.isLocalPhoneUid(currentUserId)) {
                        localWorkspaceStore?.mutate(currentUserId) { bundle ->
                            val cur = bundle.profile
                            if (cur != null) {
                                bundle.copy(
                                    profile = cur.copy(
                                        phoneMasked = updatedRec.phoneMasked,
                                        phoneHash = updatedRec.phoneHash,
                                        phoneVerified = true,
                                        updatedAt = localWorkspaceStore.nowTs()
                                    )
                                )
                            } else bundle
                        }
                    } else {
                        val prevHash = (profileState.value as? UiState.Success)?.data?.phoneHash
                        val norm = PhoneIdentityEngine.normalizeAndValidate(newRawPhone, newDialCode)
                        if (norm.valid) {
                            repository.finalizePhoneLink(
                                e164 = norm.e164,
                                dialCode = norm.countryDialCode,
                                linkedVia = "PHONE_UPDATE",
                                previousPhoneHash = prevHash
                            )
                        }
                    }
                    _statusBanner.value = if (lang == AppLanguage.BENGALI) {
                        "মোবাইল নম্বর (${updatedRec.phoneMasked}) সফলভাবে আপডেট হয়েছে।"
                    } else {
                        "Mobile number (${updatedRec.phoneMasked}) updated."
                    }
                    onCompleted(Result.success(updatedRec.phoneMasked))
                },
                onFailure = { err ->
                    onCompleted(Result.failure(err))
                }
            )
        }
    }

    fun linkMobilePasswordForGoogleUser(
        rawPhone: String,
        dialCode: String,
        password: String,
        confirmPassword: String,
        onCompleted: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            val lang = language.value
            val vault = accountVaultStore
            if (vault == null) {
                onCompleted(Result.failure(IllegalStateException("Account vault unavailable")))
                return@launch
            }
            val prof = (profileState.value as? UiState.Success)?.data
            val res = vault.linkOrSetMobileCredentialsForGoogleUser(
                googleUid = currentUserId,
                displayName = prof?.displayName?.ifBlank { "Administrator" } ?: "Administrator",
                workspaceName = prof?.workspaceName?.ifBlank { "Central Register" } ?: "Central Register",
                role = prof?.roleEnum() ?: UserRole.ADMIN,
                rawPhone = rawPhone,
                dialCode = dialCode,
                password = password,
                confirmPassword = confirmPassword,
                language = lang
            )
            res.fold(
                onSuccess = { rec ->
                    val norm = PhoneIdentityEngine.normalizeAndValidate(rawPhone, dialCode)
                    if (norm.valid) {
                        repository.finalizePhoneLink(
                            e164 = norm.e164,
                            dialCode = norm.countryDialCode,
                            linkedVia = "PHONE_PASSWORD_LINK",
                            previousPhoneHash = prof?.phoneHash
                        )
                    }
                    _statusBanner.value = if (lang == AppLanguage.BENGALI) {
                        "মোবাইল নম্বর (${rec.phoneMasked}) এবং পাসওয়ার্ড সফলভাবে যুক্ত হয়েছে।"
                    } else {
                        "Mobile (${rec.phoneMasked}) & Password login linked to your account."
                    }
                    onCompleted(Result.success(rec.phoneMasked))
                },
                onFailure = { err ->
                    onCompleted(Result.failure(err))
                }
            )
        }
    }

    fun linkGoogleAndMigrateLocalWorkspace(context: Context, onSwitchedToGoogle: () -> Unit = {}) {
        viewModelScope.launch {
            val lang = language.value
            val cm = CredentialManager.create(context)
            val signInRes = PhoneAuthController.signInWithGoogleCredential(context, cm, lang)
            signInRes.fold(
                onSuccess = { googleEmail ->
                    val gUser = Firebase.auth.currentUser
                    if (gUser != null) {
                        val dbId = context.applicationContext.getString(R.string.firestore_database_id)
                        val cloudRepo = RegisterRepository(
                            db = FirebaseFirestore.getInstance(dbId),
                            localWorkspaceStore = localWorkspaceStore,
                            localAccountVaultStore = accountVaultStore,
                            activeLocalUid = null
                        )
                        val localBundle = localWorkspaceStore?.snapshot(currentUserId)
                        val localAcc = accountVaultStore?.findByUid(currentUserId)
                        cloudRepo.ensureUserProfile(
                            displayName = localAcc?.displayName ?: gUser.displayName ?: "Administrator",
                            email = googleEmail.ifBlank { gUser.email.orEmpty() },
                            phoneNumber = localAcc?.phoneMasked.orEmpty()
                        )
                        val migratedCount = if (localBundle != null) {
                            cloudRepo.importLocalWorkspaceBundleToCloud(localBundle).getOrDefault(0)
                        } else 0
                        accountVaultStore?.markLinkedGoogleUid(currentUserId, gUser.uid)
                        localStore.setActiveLocalAccountUid(null)
                        _statusBanner.value = if (lang == AppLanguage.BENGALI) {
                            "Google ক্লাউড সিঙ্ক ($googleEmail) যুক্ত হয়েছে এবং $migratedCount টি রেকর্ড সিঙ্ক হয়েছে।"
                        } else {
                            "Google Cloud Sync ($googleEmail) connected ($migratedCount records synced)."
                        }
                        onSwitchedToGoogle()
                    }
                },
                onFailure = { err ->
                    _statusBanner.value = err.localizedMessage ?: "Google Cloud Sync setup failed"
                }
            )
        }
    }

    fun savePhoneAuthProviderConfig(providerType: PhoneAuthProviderType, smsOtpEnabled: Boolean) {
        viewModelScope.launch {
            localStore.setPhoneProviderConfig(providerType, smsOtpEnabled)
            val res = repository.updatePhoneAuthProviderConfig(providerType, smsOtpEnabled)
            val lang = language.value
            _statusBanner.value = res.fold(
                onSuccess = {
                    if (lang == AppLanguage.BENGALI) "প্রমাণীকরণ কনফিগারেশন সংরক্ষিত হয়েছে।"
                    else "Auth provider settings saved."
                },
                onFailure = { it.localizedMessage ?: "Failed to save provider config" }
            )
        }
    }

    // --- Gemini Search Grounding ---
    fun runGroundedSearch(query: String) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return
        _groundedSearchQuery.value = cleanQuery
        viewModelScope.launch {
            _searchState.value = AiSearchUiState.Loading
            val bn = language.value == AppLanguage.BENGALI
            try {
                val result = aiService.searchGroundedStream(cleanQuery) { partial ->
                    _searchState.value = AiSearchUiState.Streaming(partial)
                }
                _searchState.value = AiSearchUiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                val safe = SecurityRedactor.safeThrowableSummary(e)
                AppHealthMonitor.recordEvent("Search", "WARN", safe)
                Log.e(TAG, "Grounded search timed out: $safe")
                _searchState.value = AiSearchUiState.Error(
                    if (bn) "Google Search অনুসন্ধানে সময়সীমা অতিক্রম করেছে। দয়া করে আবার চেষ্টা করুন বা সরাসরি Google.com-এ খুলুন।"
                    else "Google Search timed out. Please retry or open directly in Google Search."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val safe = SecurityRedactor.safeThrowableSummary(e)
                AppHealthMonitor.recordEvent("Search", "ERROR", safe)
                Log.e(TAG, "Grounded search failed: $safe")
                _searchState.value = AiSearchUiState.Error(
                    RegisterAiService.formatSearchErrorMessage(e, bn)
                )
            }
        }
    }

    // --- Gemini Image Generation with Aspect Ratio Control ---
    fun generateVisualAsset(
        prompt: String,
        aspectRatio: RegisterAspectRatio,
        qualityTier: ImageQualityTier
    ) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _imageGenState.value = ImageGenUiState.Loading
            try {
                val bmp = aiService.generateVisualAsset(prompt.trim(), aspectRatio, qualityTier)
                _imageGenState.value = ImageGenUiState.Success(bmp, aspectRatio, qualityTier, prompt.trim())
            } catch (e: TimeoutCancellationException) {
                val safe = SecurityRedactor.safeThrowableSummary(e)
                AppHealthMonitor.recordEvent("Studio", "WARN", safe)
                Log.e(TAG, "Image generation timed out: $safe")
                _imageGenState.value = ImageGenUiState.Error("Image generation timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val safe = SecurityRedactor.safeThrowableSummary(e)
                AppHealthMonitor.recordEvent("Studio", "ERROR", safe)
                Log.e(TAG, "Image generation failed: $safe")
                _imageGenState.value = ImageGenUiState.Error(
                    SecurityRedactor.redact(e.localizedMessage, 180).ifBlank { "Image generation failed." }
                )
            }
        }
    }

    // =========================================================================
    // PHASE 17 — SMART AI ASSISTANT & CERTIFICATE MANAGEMENT CENTER
    // =========================================================================

    fun setAiPrivacyConsent(accepted: Boolean) {
        viewModelScope.launch {
            localStore.setAiPrivacyConsent(accepted)
            _statusBanner.value = if (accepted) {
                if (language.value == AppLanguage.BENGALI) "AI সহায়কের গোপনীয়তা সম্মতি সংরক্ষিত হয়েছে।" else "AI Assistant privacy consent saved."
            } else {
                if (language.value == AppLanguage.BENGALI) "AI সহায়ক সম্মতি প্রত্যাহার করা হয়েছে।" else "AI Assistant consent revoked."
            }
        }
    }

    fun loadAiAssistantSession(session: AiAssistantSession) {
        _activeAiSessionId.value = session.id
        _aiChatTurns.value = session.typedTurns()
    }

    fun startNewAiAssistantSession() {
        _activeAiSessionId.value = ""
        _aiChatTurns.value = emptyList()
        _aiStreamingText.value = ""
    }

    fun deleteAiAssistantSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteAiAssistantSession(sessionId).onSuccess {
                if (_activeAiSessionId.value == sessionId) {
                    startNewAiAssistantSession()
                }
            }.onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun runAiFormCompletenessCheck(title: String, periodLabel: String, summary: String) {
        val editing = _editingAdminReport.value
        val resolvedTitle = title.ifBlank { editing?.title.orEmpty() }
        val resolvedPeriod = periodLabel.ifBlank { editing?.periodLabel.orEmpty() }
        val resolvedSummary = summary.ifBlank { editing?.generalSummary.orEmpty() }
        val issues = AiSafetyContextBuilder.inspectFormCompleteness(
            title = resolvedTitle,
            periodLabel = resolvedPeriod,
            summary = resolvedSummary,
            incomeRows = editing?.incomeEntries ?: emptyList(),
            expenseRows = editing?.expenseEntries ?: emptyList(),
            language = language.value
        )
        _aiFormIssues.value = issues
        _statusBanner.value = if (issues.isEmpty()) {
            if (language.value == AppLanguage.BENGALI) "ফর্ম যাচাই সম্পন্ন: কোনো গুরুত্বপূর্ণ তথ্য বাদ পড়েনি।" else "Form check passed: no missing required items."
        } else {
            if (language.value == AppLanguage.BENGALI) "${issues.size}টি নির্দেশনা/অপূর্ণ তথ্য পাওয়া গেছে।" else "Found ${issues.size} completeness item(s) to review."
        }
    }

    fun askAiAssistant(
        rawQuery: String,
        mode: AiAssistantMode,
        draftTitle: String = "",
        draftSummary: String = ""
    ) {
        val cleanQuery = SecurityRedactor.redact(rawQuery.trim(), 2400)
        if (cleanQuery.isBlank()) return
        val bn = language.value == AppLanguage.BENGALI
        if (!aiPrivacyConsent.value) {
            _statusBanner.value = if (bn) {
                "AI ব্যবহারের আগে গোপনীয়তা সম্মতি অনুমোদন করুন।"
            } else {
                "Please accept the privacy consent notice before using AI Assistant."
            }
            return
        }
        val rate = ActionRateLimiter.checkAndConsume(RateLimitedAction.AI_QUERY, currentUserId)
        if (!rate.allowed) {
            _statusBanner.value = if (bn) {
                "অতিরিক্ত AI অনুরোধ হয়েছে; ${rate.retryAfterSeconds} সেকেন্ড পর আবার চেষ্টা করুন।"
            } else {
                "AI request rate limit reached; retry in ${rate.retryAfterSeconds}s."
            }
            return
        }
        val tsLabel = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        val userTurn = AiChatTurn(
            role = "user",
            text = cleanQuery,
            mode = mode.name,
            timestampLabel = tsLabel
        )
        val previousTurns = _aiChatTurns.value
        _aiChatTurns.value = previousTurns + userTurn
        _aiStreamingText.value = ""
        _aiChatLoading.value = true

        viewModelScope.launch {
            try {
                val reports = (adminReportsState.value as? UiState.Success)?.data ?: emptyList()
                val transactions = (transactionsState.value as? UiState.Success)?.data ?: emptyList()
                val books = (libraryBooksState.value as? UiState.Success)?.data ?: emptyList()
                val activeDraft = _editingAdminReport.value
                val fullPrompt = AiSafetyContextBuilder.buildRedactedPrompt(
                    userQuery = cleanQuery,
                    mode = mode,
                    language = language.value,
                    reports = reports,
                    transactions = transactions,
                    books = books,
                    draftReportTitle = draftTitle.ifBlank { activeDraft?.title.orEmpty() },
                    draftReportSummary = draftSummary.ifBlank { activeDraft?.generalSummary.orEmpty() }
                )
                val response = aiService.assistStream(fullPrompt) { partial ->
                    _aiStreamingText.value = partial
                }
                val suggestedDraft = AiSafetyContextBuilder.extractSuggestedDraft(response)
                val assistantTurn = AiChatTurn(
                    role = "assistant",
                    text = response,
                    mode = mode.name,
                    timestampLabel = SimpleDateFormat("HH:mm", Locale.US).format(Date()),
                    suggestedDraftText = suggestedDraft,
                    appliedToDraft = false
                )
                val updatedTurns = _aiChatTurns.value + assistantTurn
                _aiChatTurns.value = updatedTurns
                _aiStreamingText.value = ""

                val sessionToSave = AiAssistantSession(
                    id = _activeAiSessionId.value,
                    userId = currentUserId,
                    title = cleanQuery.take(64),
                    mode = mode.name,
                    language = language.value.code,
                    privacyConsentAccepted = true,
                    turns = updatedTurns.takeLast(80).map { it.toMap() },
                    lastPromptSummary = cleanQuery.take(200)
                )
                repository.saveAiAssistantSession(sessionToSave).onSuccess { savedId ->
                    _activeAiSessionId.value = savedId
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errText = RegisterAiService.formatSearchErrorMessage(e, bn)
                _aiStreamingText.value = ""
                _aiChatTurns.value = _aiChatTurns.value + AiChatTurn(
                    role = "assistant",
                    text = errText,
                    mode = mode.name,
                    timestampLabel = SimpleDateFormat("HH:mm", Locale.US).format(Date())
                )
            } finally {
                _aiChatLoading.value = false
            }
        }
    }

    fun applyAiSuggestionToDraftReport(turnIndex: Int, suggestedText: String) {
        val clean = SecurityRedactor.redact(suggestedText.trim(), 3000)
        if (clean.isEmpty()) return
        val bn = language.value == AppLanguage.BENGALI
        val currentDraft = _editingAdminReport.value ?: AdminReport(
            workspaceId = _activeWorkspaceId.value,
            title = if (bn) "AI সহায়িত খসড়া প্রতিবেদন" else "AI-Assisted Draft Report",
            refNumber = "RPT-${SimpleDateFormat("yyyyMM", Locale.US).format(Date())}-${(100..999).random()}",
            periodType = ReportingPeriodType.MONTHLY.name,
            periodLabel = SimpleDateFormat("yyyy-MM", Locale.US).format(Date()),
            generalSummary = clean
        )
        // Always stay strictly DRAFT when updating from AI suggestion; user must still manually submit
        _editingAdminReport.value = currentDraft.copy(
            generalSummary = clean,
            status = if (currentDraft.id.isBlank()) ReportWorkflowStatus.DRAFT.name else currentDraft.status
        )
        _aiChatTurns.value = _aiChatTurns.value.mapIndexed { idx, t ->
            if (idx == turnIndex) t.copy(appliedToDraft = true) else t
        }
        _statusBanner.value = if (bn) {
            "আপনার সম্মতিতে পরামর্শটি খসড়া প্রতিবেদনে যুক্ত হয়েছে (দাখিল বা অনুমোদন করা হয়নি)।"
        } else {
            "Suggestion applied to draft summary after confirmation (not auto-submitted or approved)."
        }
    }

    fun polishReportSummaryWithAi(
        report: AdminReport,
        onSuggested: (String) -> Unit
    ) {
        val bn = language.value == AppLanguage.BENGALI
        val rate = ActionRateLimiter.checkAndConsume(RateLimitedAction.AI_QUERY, currentUserId)
        if (!rate.allowed) {
            _statusBanner.value = if (bn) {
                "AI ভাষা যাচাইয়ের সীমা সাময়িকভাবে পূর্ণ; ${rate.retryAfterSeconds} সেকেন্ড পর চেষ্টা করুন।"
            } else {
                "AI polish rate limit reached; retry in ${rate.retryAfterSeconds}s."
            }
            return
        }
        if (!aiPrivacyConsent.value) {
            // Privacy-first deterministic local grammar & format normalization when cloud AI consent isn't enabled yet
            onSuggested(ReportQualityControlEngine.normalizeAdministrativeText(report.generalSummary, language.value))
            return
        }
        viewModelScope.launch {
            try {
                val prompt = ReportQualityControlEngine.buildInlinePolishPrompt(report, language.value)
                val response = aiService.assistStream(prompt) { }
                val extracted = AiSafetyContextBuilder.extractSuggestedDraft(response)
                    .ifBlank { ReportQualityControlEngine.normalizeAdministrativeText(report.generalSummary, language.value) }
                onSuggested(extracted)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onSuggested(ReportQualityControlEngine.normalizeAdministrativeText(report.generalSummary, language.value))
            }
        }
    }

    fun evaluateMonthlyCertificateEligibility(periodLabel: String) {
        val reports = (adminReportsState.value as? UiState.Success)?.data ?: emptyList()
        val acts = (activitiesState.value as? UiState.Success)?.data ?: emptyList()
        val res = CertificateEligibilityEngine.evaluateMonthlyEligibility(
            periodLabel = periodLabel,
            reports = reports,
            activities = acts,
            workspaceId = _activeWorkspaceId.value,
            language = language.value
        )
        _certificateEligibility.value = res
    }

    fun saveCertificateTemplate(template: CertificateTemplate, onSaved: (() -> Unit)? = null) {
        viewModelScope.launch {
            val actor = (profileState.value as? UiState.Success)?.data?.displayName?.ifBlank { "Administrator" } ?: "Administrator"
            val res = repository.saveCertificateTemplate(template, actor)
            res.fold(
                onSuccess = {
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) "সার্টিফিকেট টেমপ্লেট সংরক্ষিত হয়েছে" else "Certificate template saved"
                    onSaved?.invoke()
                },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Failed to save template" }
            )
        }
    }

    fun deleteCertificateTemplate(templateId: String) {
        viewModelScope.launch {
            repository.deleteCertificateTemplate(templateId).onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun submitCertificateApplication(application: CertificateApplication, onSaved: (() -> Unit)? = null) {
        viewModelScope.launch {
            val actor = (profileState.value as? UiState.Success)?.data?.displayName?.ifBlank { "Administrator" } ?: "Administrator"
            val res = repository.submitCertificateApplication(application, actor)
            res.fold(
                onSuccess = {
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                        "সার্টিফিকেট আবেদন দাখিল হয়েছে (অনুমোদন ছাড়া ইস্যু হবে না)।"
                    } else {
                        "Certificate application submitted (pending required approval)."
                    }
                    onSaved?.invoke()
                },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Application submission failed" }
            )
        }
    }

    fun recordCertificateApprovalDecision(
        context: Context,
        application: CertificateApplication,
        approverName: String,
        approverDesignation: String,
        decision: String,
        decisionNote: String,
        signatureUri: Uri?,
        onCompleted: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            val sigData = if (signatureUri != null) {
                val enc = withContext(Dispatchers.IO) {
                    CertificatePdfGenerator.encodeSignatureUriToBase64(context, signatureUri)
                }
                if (enc.isFailure) {
                    _statusBanner.value = enc.exceptionOrNull()?.localizedMessage ?: "Signature compression failed"
                    return@launch
                }
                enc.getOrThrow()
            } else ""

            val res = repository.recordCertificateApprovalDecision(
                application = application,
                approverName = approverName,
                approverDesignation = approverDesignation,
                decision = decision,
                decisionNote = decisionNote,
                signatureImageData = sigData
            )
            res.fold(
                onSuccess = { updated ->
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                        "অনুমোদনের সিদ্ধান্ত সংরক্ষিত হয়েছে (${updated.status})"
                    } else {
                        "Approval decision recorded (${updated.status})"
                    }
                    onCompleted?.invoke()
                },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Failed to record decision" }
            )
        }
    }

    fun issueApprovedCertificate(
        application: CertificateApplication,
        languageCode: String,
        onIssued: ((CertificateRecord) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val customTemplates = (certificateTemplatesState.value as? UiState.Success)?.data ?: emptyList()
            val allTemplates = customTemplates + CertificateTemplateCatalog.defaultTemplates()
            val tpl = allTemplates.firstOrNull { it.id == application.templateId }
                ?: CertificateTemplateCatalog.defaultTemplates().first { it.category == application.category }
            val approvals = (certificateApprovalsState.value as? UiState.Success)?.data ?: emptyList()
            val actor = (profileState.value as? UiState.Success)?.data?.displayName?.ifBlank { "Administrator" } ?: "Administrator"
            val res = repository.issueApprovedCertificate(
                application = application,
                template = tpl,
                approvalsForApp = approvals,
                language = languageCode,
                actorLabel = actor
            )
            res.fold(
                onSuccess = { cert ->
                    _selectedCertificateForStudio.value = cert
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                        "সার্টিফিকেট ইস্যু সম্পন্ন: ${cert.certificateNumber} (${cert.verificationCode})"
                    } else {
                        "Certificate issued: ${cert.certificateNumber} (${cert.verificationCode})"
                    }
                    onIssued?.invoke(cert)
                },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Issuance blocked or failed" }
            )
        }
    }

    fun selectCertificateForStudio(cert: CertificateRecord?) {
        _selectedCertificateForStudio.value = cert
    }

    fun saveCertificateCustomizationVersion(
        certificate: CertificateRecord,
        version: CertificateVersion,
        onSaved: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            val actor = (profileState.value as? UiState.Success)?.data?.displayName?.ifBlank { "Administrator" } ?: "Administrator"
            val res = repository.saveCertificateCustomVersion(certificate, version, actor)
            res.fold(
                onSuccess = {
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                        "নতুন ভিজ্যুয়াল সংস্করণ সংরক্ষিত হয়েছে (মূল ইস্যুকৃত তথ্য অপরিবর্তিত)।"
                    } else {
                        "New visual version saved (core issued data preserved immutably)."
                    }
                    onSaved?.invoke()
                },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Failed to save customization version" }
            )
        }
    }

    fun updateCertificateLifecycleStatus(
        certificate: CertificateRecord,
        targetStatus: CertificateLifecycleStatus,
        reason: String,
        supersededByCertId: String = ""
    ) {
        viewModelScope.launch {
            val actor = (profileState.value as? UiState.Success)?.data?.displayName?.ifBlank { "Administrator" } ?: "Administrator"
            val res = repository.updateCertificateStatus(certificate, targetStatus, reason, supersededByCertId, actor)
            res.fold(
                onSuccess = {
                    if (_selectedCertificateForStudio.value?.id == certificate.id) {
                        _selectedCertificateForStudio.value = certificate.copy(
                            status = targetStatus.name,
                            revokedReason = reason.trim(),
                            supersededByCertId = supersededByCertId.trim()
                        )
                    }
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                        "সার্টিফিকেট অবস্থা হালনাগাদ: ${targetStatus.labelBn}"
                    } else {
                        "Certificate status updated: ${targetStatus.labelEn}"
                    }
                },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Status update failed" }
            )
        }
    }

    fun exportOrPrintCertificatePdf(
        context: Context,
        certificate: CertificateRecord,
        version: CertificateVersion,
        printNow: Boolean,
        onPdfReady: ((File) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val wsName = (profileState.value as? UiState.Success)?.data?.workspaceName?.ifBlank { "E-Register" } ?: "E-Register"
            val res = withContext(Dispatchers.IO) {
                CertificatePdfGenerator.generateCertificatePdf(context, certificate, version, wsName)
            }
            res.fold(
                onSuccess = { file ->
                    if (printNow) {
                        CertificatePdfGenerator.printCertificatePdf(
                            context = context,
                            pdfFile = file,
                            jobName = "${certificate.certificateNumber}_v${version.versionNumber}",
                            orientation = version.orientation
                        )
                    } else {
                        onPdfReady?.invoke(file)
                    }
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) {
                        "সার্টিফিকেট PDF প্রস্তুত (${version.paperSize} ${version.orientation})"
                    } else {
                        "Certificate PDF ready (${version.paperSize} ${version.orientation})"
                    }
                },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "Certificate PDF failed" }
            )
        }
    }

    fun exportCertificateHistoryPdf(context: Context, onPdfReady: (File) -> Unit) {
        viewModelScope.launch {
            val certs = (certificatesState.value as? UiState.Success)?.data ?: emptyList()
            val analytics = certificateAnalytics.value
            val wsName = (profileState.value as? UiState.Success)?.data?.workspaceName?.ifBlank { "E-Register" } ?: "E-Register"
            val res = withContext(Dispatchers.IO) {
                CertificatePdfGenerator.generateCertificateHistoryPdf(context, certs, analytics, wsName, language.value)
            }
            res.fold(
                onSuccess = { file ->
                    onPdfReady(file)
                    _statusBanner.value = if (language.value == AppLanguage.BENGALI) "সার্টিফিকেট ইতিহাস PDF প্রস্তুত" else "Certificate history PDF ready"
                },
                onFailure = { _statusBanner.value = it.localizedMessage ?: "History PDF export failed" }
            )
        }
    }

    fun parseTakaToPaisa(input: String): Long? {
        return try {
            val cleaned = input.trim().replace(",", "")
            if (cleaned.isEmpty()) return null
            val bd = BigDecimal(cleaned)
            if (bd <= BigDecimal.ZERO && cleaned != "0") return null
            bd.movePointRight(2).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val TAG = "RegisterViewModel"

        fun provideFactory(currentUserId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                val workspaceStore = LocalAccountWorkspaceStore(app)
                val vaultStore = LocalAccountVaultStore(app)
                val localUid = currentUserId.takeIf { PhonePasswordAccountEngine.isLocalPhoneUid(it) }
                RegisterViewModel(
                    repository = RegisterRepository(
                        db = db,
                        localWorkspaceStore = workspaceStore,
                        localAccountVaultStore = vaultStore,
                        activeLocalUid = localUid
                    ),
                    localStore = PreferencesAndOfflineStore(app),
                    aiService = RegisterAiService(),
                    currentUserId = currentUserId,
                    accountVaultStore = vaultStore,
                    localWorkspaceStore = workspaceStore
                )
            }
        }
    }
}
