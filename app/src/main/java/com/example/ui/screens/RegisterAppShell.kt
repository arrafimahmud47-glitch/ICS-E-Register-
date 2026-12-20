package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DesignServices
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.AdminReport
import com.example.data.model.AppLanguage
import com.example.data.model.BackupType
import com.example.data.model.CustomReportDesign
import com.example.data.model.DecisionItemType
import com.example.data.model.MeetingRecord
import com.example.data.model.NoteRecord
import com.example.data.model.ReportCalculations
import com.example.data.model.ReportPrintLayoutStyle
import com.example.data.model.ReportingPeriodType
import com.example.data.model.UserRole
import com.example.export.RegisterExportManager
import com.example.print.PageOrientationOption
import com.example.print.PaperSizeOption
import com.example.print.PrintSpec
import com.example.print.PrintTemplateType
import com.example.print.RegisterPrintManager
import com.example.print.RegisterPrintPayload
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.BilingualStrings
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.DeepRoyalBlue
import com.example.ui.theme.DeepRoyalBlueDark
import com.example.ui.theme.DeepRoyalBlueLight
import com.example.ui.theme.EmeraldAccentLight
import com.example.ui.theme.MutedGold
import com.example.ui.viewmodel.RegisterViewModel
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterAppShell(
    currentUserId: String,
    initialDeepLinkVerifyCode: String = "",
    onSignOut: () -> Unit
) {
    val vm: RegisterViewModel = viewModel(
        key = currentUserId,
        factory = RegisterViewModel.provideFactory(currentUserId)
    )
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val language by vm.language.collectAsStateWithLifecycle()
    val themePreference by vm.themePreference.collectAsStateWithLifecycle()
    val isOnline by vm.isOnline.collectAsStateWithLifecycle()
    val offlineDrafts by vm.offlineDrafts.collectAsStateWithLifecycle()
    val loginHistory by vm.loginHistory.collectAsStateWithLifecycle()
    val syncConflicts by vm.syncConflicts.collectAsStateWithLifecycle()
    val financialSummary by vm.financialSummary.collectAsStateWithLifecycle()

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val notesState by vm.notesState.collectAsStateWithLifecycle()
    val meetingsState by vm.meetingsState.collectAsStateWithLifecycle()
    val activitiesState by vm.activitiesState.collectAsStateWithLifecycle()
    val transactionsState by vm.transactionsState.collectAsStateWithLifecycle()
    val decisionsState by vm.decisionsState.collectAsStateWithLifecycle()
    val documentsState by vm.documentsState.collectAsStateWithLifecycle()
    val libraryBooksState by vm.libraryBooksState.collectAsStateWithLifecycle()
    val membersState by vm.membersState.collectAsStateWithLifecycle()
    val auditLogsState by vm.auditLogsState.collectAsStateWithLifecycle()
    val notificationsState by vm.notificationsState.collectAsStateWithLifecycle()
    val notebookDesignsState by vm.notebookDesignsState.collectAsStateWithLifecycle()
    val registerTemplatesState by vm.registerTemplatesState.collectAsStateWithLifecycle()
    val adminWorkspacesState by vm.adminWorkspacesState.collectAsStateWithLifecycle()
    val columnTemplatesState by vm.columnTemplatesState.collectAsStateWithLifecycle()
    val adminReportsState by vm.adminReportsState.collectAsStateWithLifecycle()
    val customRegistersState by vm.customRegistersState.collectAsStateWithLifecycle()
    val reportDesignsState by vm.reportDesignsState.collectAsStateWithLifecycle()
    val backupRecordsState by vm.backupRecordsState.collectAsStateWithLifecycle()
    val systemLogsState by vm.systemLogsState.collectAsStateWithLifecycle()
    val adminSystemOverview by vm.adminSystemOverview.collectAsStateWithLifecycle()
    val pendingAnalyticsXlsx by vm.pendingAnalyticsXlsx.collectAsStateWithLifecycle()
    val reportDashboardMetrics by vm.reportDashboardMetrics.collectAsStateWithLifecycle()
    val editingAdminReport by vm.editingAdminReport.collectAsStateWithLifecycle()
    val editingCustomRegister by vm.editingCustomRegister.collectAsStateWithLifecycle()
    val editingReportDesign by vm.editingReportDesign.collectAsStateWithLifecycle()
    val selectedAdminReportForPrint by vm.selectedReportForPrint.collectAsStateWithLifecycle()
    val selectedConsolidationForPrint by vm.selectedConsolidationForPrint.collectAsStateWithLifecycle()
    val notesPageLimit by vm.notesPageLimit.collectAsStateWithLifecycle()
    val documentsPageLimit by vm.documentsPageLimit.collectAsStateWithLifecycle()
    val transactionsPageLimit by vm.transactionsPageLimit.collectAsStateWithLifecycle()

    val activeWorkspaceId by vm.activeWorkspaceId.collectAsStateWithLifecycle()
    val backupScheduleFrequency by vm.backupScheduleFrequency.collectAsStateWithLifecycle()
    val lastBackupAtMillis by vm.lastBackupAtMillis.collectAsStateWithLifecycle()
    val lastBackupSummary by vm.lastBackupSummary.collectAsStateWithLifecycle()
    val retentionPolicy by vm.retentionPolicy.collectAsStateWithLifecycle()
    val lastBackupFailure by vm.lastBackupFailure.collectAsStateWithLifecycle()
    val localSnapshots by vm.localSnapshots.collectAsStateWithLifecycle()
    val fileInventorySummary by vm.fileInventorySummary.collectAsStateWithLifecycle()
    val deviceMigrationStatus by vm.deviceMigrationStatus.collectAsStateWithLifecycle()
    val phoneProviderConfig by vm.phoneProviderConfig.collectAsStateWithLifecycle()
    val backupVerificationState by vm.backupVerificationState.collectAsStateWithLifecycle()
    val pendingRestoreJson by vm.pendingRestoreJson.collectAsStateWithLifecycle()
    val pendingFullCsvBackup by vm.pendingFullCsvBackup.collectAsStateWithLifecycle()
    val pendingCalendarCsv by vm.pendingCalendarCsv.collectAsStateWithLifecycle()
    val pendingComparisonCsv by vm.pendingComparisonCsv.collectAsStateWithLifecycle()

    val statusBanner by vm.statusBanner.collectAsStateWithLifecycle()
    val searchState by vm.searchState.collectAsStateWithLifecycle()
    val groundedSearchQuery by vm.groundedSearchQuery.collectAsStateWithLifecycle()
    val dashboardSearchQuery by vm.dashboardSearchQuery.collectAsStateWithLifecycle()
    val dashboardSearchState by vm.dashboardSearchState.collectAsStateWithLifecycle()
    val imageGenState by vm.imageGenState.collectAsStateWithLifecycle()
    val pendingBackupJson by vm.pendingBackupJson.collectAsStateWithLifecycle()
    val localStorageBytes by vm.localStorageBytes.collectAsStateWithLifecycle()
    val uploadProgress by vm.uploadProgress.collectAsStateWithLifecycle()
    val sessionExpired by vm.sessionExpired.collectAsStateWithLifecycle()
    val pendingUploads by vm.pendingUploads.collectAsStateWithLifecycle()
    val storageQuotaMetrics by vm.storageQuotaMetrics.collectAsStateWithLifecycle()
    val advancedSearchFilter by vm.advancedSearchFilter.collectAsStateWithLifecycle()
    val advancedSearchResults by vm.advancedSearchResults.collectAsStateWithLifecycle()
    val selectedPdfDocument by vm.selectedPdfDocument.collectAsStateWithLifecycle()
    val selectedVerifyDocument by vm.selectedVerifyDocument.collectAsStateWithLifecycle()
    val deepLinkVerifyCode by vm.deepLinkVerifyCode.collectAsStateWithLifecycle()
    val verificationLookupState by vm.verificationLookupState.collectAsStateWithLifecycle()

    val strings = BilingualStrings.get(language)
    val bn = language == AppLanguage.BENGALI

    val profile = (profileState as? UiState.Success)?.data
    val userRole = profile?.roleEnum() ?: UserRole.ADMIN
    val workspaceName = profile?.workspaceName?.ifBlank { strings.appName } ?: strings.appName

    val notes = (notesState as? UiState.Success)?.data ?: emptyList()
    val meetings = (meetingsState as? UiState.Success)?.data ?: emptyList()
    val activities = (activitiesState as? UiState.Success)?.data ?: emptyList()
    val transactions = (transactionsState as? UiState.Success)?.data ?: emptyList()
    val decisions = (decisionsState as? UiState.Success)?.data ?: emptyList()
    val documents = (documentsState as? UiState.Success)?.data ?: emptyList()
    val libraryBooks = (libraryBooksState as? UiState.Success)?.data ?: emptyList()
    val members = (membersState as? UiState.Success)?.data ?: emptyList()
    val auditLogs = (auditLogsState as? UiState.Success)?.data ?: emptyList()
    val notifications = (notificationsState as? UiState.Success)?.data ?: emptyList()
    val notebookDesigns = (notebookDesignsState as? UiState.Success)?.data ?: emptyList()
    val registerTemplates = (registerTemplatesState as? UiState.Success)?.data ?: emptyList()
    val adminWorkspaces = (adminWorkspacesState as? UiState.Success)?.data ?: emptyList()
    val columnTemplates = (columnTemplatesState as? UiState.Success)?.data ?: emptyList()
    val adminReports = (adminReportsState as? UiState.Success)?.data ?: emptyList()
    val customRegisters = (customRegistersState as? UiState.Success)?.data ?: emptyList()
    val reportDesigns = (reportDesignsState as? UiState.Success)?.data ?: emptyList()
    val backupRecords = (backupRecordsState as? UiState.Success)?.data ?: emptyList()
    val systemLogs = (systemLogsState as? UiState.Success)?.data ?: emptyList()
    val unreadNotifications = notifications.count { !it.read }

    // Phase 17 State
    val aiPrivacyConsent by vm.aiPrivacyConsent.collectAsStateWithLifecycle()
    val aiChatTurns by vm.aiChatTurns.collectAsStateWithLifecycle()
    val aiStreamingText by vm.aiStreamingText.collectAsStateWithLifecycle()
    val aiChatLoading by vm.aiChatLoading.collectAsStateWithLifecycle()
    val aiFormIssues by vm.aiFormIssues.collectAsStateWithLifecycle()
    val aiSessionsState by vm.aiAssistantSessionsState.collectAsStateWithLifecycle()
    val aiSessions = (aiSessionsState as? UiState.Success)?.data ?: emptyList()

    val certTemplatesState by vm.certificateTemplatesState.collectAsStateWithLifecycle()
    val certAppsState by vm.certificateApplicationsState.collectAsStateWithLifecycle()
    val certApprovalsState by vm.certificateApprovalsState.collectAsStateWithLifecycle()
    val certsState by vm.certificatesState.collectAsStateWithLifecycle()
    val certVersionsState by vm.certificateVersionsState.collectAsStateWithLifecycle()
    val certAuditState by vm.certificateAuditLogsState.collectAsStateWithLifecycle()
    val certAnalytics by vm.certificateAnalytics.collectAsStateWithLifecycle()
    val certEligibility by vm.certificateEligibility.collectAsStateWithLifecycle()
    val selectedCertForStudio by vm.selectedCertificateForStudio.collectAsStateWithLifecycle()
    val certVerifyLookupState by vm.certificateVerificationLookup.collectAsStateWithLifecycle()

    val customCertTemplates = (certTemplatesState as? UiState.Success)?.data ?: emptyList()
    val certApplications = (certAppsState as? UiState.Success)?.data ?: emptyList()
    val certApprovals = (certApprovalsState as? UiState.Success)?.data ?: emptyList()
    val issuedCertificates = (certsState as? UiState.Success)?.data ?: emptyList()
    val certVersions = (certVersionsState as? UiState.Success)?.data ?: emptyList()
    val certAuditLogs = (certAuditState as? UiState.Success)?.data ?: emptyList()

    var pendingAnalyticsPdfFile by remember { mutableStateOf<java.io.File?>(null) }
    var securityAuditReport by remember { mutableStateOf<com.example.security.SecurityRulesAuditReport?>(null) }
    val analyticsPdfSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val file = pendingAnalyticsPdfFile
        if (uri != null && file != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    RegisterPrintManager.copyPdfToUri(context, file, uri)
                }
                snackbarHostState.showSnackbar(
                    res.fold(
                        onSuccess = { if (bn) "অ্যানালিটিক্স PDF সংরক্ষিত হয়েছে" else "Analytics PDF saved" },
                        onFailure = { it.localizedMessage ?: "Analytics PDF export failed" }
                    )
                )
                pendingAnalyticsPdfFile = null
            }
        } else if (uri == null) {
            pendingAnalyticsPdfFile = null
        }
    }

    var pendingCertificatePdfFile by remember { mutableStateOf<java.io.File?>(null) }
    val certificatePdfSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val file = pendingCertificatePdfFile
        if (uri != null && file != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    RegisterPrintManager.copyPdfToUri(context, file, uri)
                }
                snackbarHostState.showSnackbar(
                    res.fold(
                        onSuccess = { if (bn) "সার্টিফিকেট PDF সংরক্ষিত হয়েছে" else "Certificate PDF saved" },
                        onFailure = { it.localizedMessage ?: "PDF export failed" }
                    )
                )
                pendingCertificatePdfFile = null
            }
        } else if (uri == null) {
            pendingCertificatePdfFile = null
        }
    }

    var currentRoute by rememberSaveable { mutableStateOf(AppRoute.DASHBOARD) }
    LaunchedEffect(initialDeepLinkVerifyCode) {
        if (initialDeepLinkVerifyCode.isNotBlank()) {
            vm.openDocumentForQrVerify(null, initialDeepLinkVerifyCode)
            currentRoute = AppRoute.QR_VERIFY
        }
    }
    LaunchedEffect(backupScheduleFrequency) {
        com.example.security.ScheduledBackupJobService.schedule(context, backupScheduleFrequency)
    }
    LaunchedEffect(currentRoute, documents.size) {
        if (currentRoute == AppRoute.BACKUP_CENTER) {
            vm.refreshLocalSnapshots()
            vm.runFileInventoryAudit(context)
        }
    }
    var selectedPrintTemplate by remember { mutableStateOf(PrintTemplateType.GENERAL_NOTEBOOK) }
    var selectedPrintPaper by remember { mutableStateOf(PaperSizeOption.A4) }
    var selectedPrintOrient by remember { mutableStateOf(PageOrientationOption.PORTRAIT) }
    var selectedPrintSigs by remember { mutableStateOf(true) }
    var selectedPrintCustomTitle by remember { mutableStateOf<String?>(null) }
    var selectedPrintCustomFooter by remember { mutableStateOf<String?>(null) }
    var selectedAdminPrintLayout by remember { mutableStateOf(ReportPrintLayoutStyle.ORIGINAL_FORM) }
    var selectedPrintDateRange by remember {
        mutableStateOf(SimpleDateFormat("yyyy-MM", Locale.US).format(Date()))
    }
    var singleNoteForPrint by remember { mutableStateOf<NoteRecord?>(null) }
    var singleMeetingForPrint by remember { mutableStateOf<MeetingRecord?>(null) }
    var pendingSinglePdf by remember { mutableStateOf<Pair<PrintSpec, RegisterPrintPayload>?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.checkSessionTimeout()
        vm.refreshLocalStorageUsage()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        vm.touchSessionActivity()
    }

    LaunchedEffect(currentUserId, profile?.sessionTimeoutMinutes) {
        while (true) {
            kotlinx.coroutines.delay(30_000L)
            vm.checkSessionTimeout()
        }
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val singlePdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val pending = pendingSinglePdf
        if (uri != null && pending != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    val file = RegisterPrintManager.buildPdfFile(context, pending.first, pending.second)
                    RegisterPrintManager.copyPdfToUri(context, file, uri)
                }
                snackbarHostState.showSnackbar(
                    res.fold(
                        onSuccess = { if (bn) "PDF সংরক্ষিত হয়েছে" else "PDF downloaded" },
                        onFailure = { it.localizedMessage ?: "PDF export failed" }
                    )
                )
                pendingSinglePdf = null
            }
        }
    }

    val backupJsonSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingBackupJson
        if (uri != null && json != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    RegisterExportManager.writeBytesToUri(context, uri, json.toByteArray(StandardCharsets.UTF_8))
                }
                snackbarHostState.showSnackbar(
                    res.fold(
                        onSuccess = { if (bn) "JSON ব্যাকআপ সংরক্ষিত হয়েছে" else "Backup JSON saved" },
                        onFailure = { it.localizedMessage ?: "JSON backup save failed" }
                    )
                )
                vm.clearBackupJson()
            }
        } else if (uri == null) {
            vm.clearBackupJson()
        }
    }

    val fullCsvBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val csv = pendingFullCsvBackup
        if (uri != null && csv != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    RegisterExportManager.writeBytesToUri(context, uri, csv.toByteArray(StandardCharsets.UTF_8))
                }
                snackbarHostState.showSnackbar(
                    res.fold(
                        onSuccess = { if (bn) "CSV আর্কাইভ ব্যাকআপ সংরক্ষিত হয়েছে" else "CSV backup saved" },
                        onFailure = { it.localizedMessage ?: "CSV backup save failed" }
                    )
                )
                vm.clearPendingFullCsvBackup()
            }
        } else if (uri == null) {
            vm.clearPendingFullCsvBackup()
        }
    }

    val calendarCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val csv = pendingCalendarCsv
        if (uri != null && csv != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    RegisterExportManager.writeBytesToUri(context, uri, csv.toByteArray(StandardCharsets.UTF_8))
                }
                snackbarHostState.showSnackbar(
                    res.fold(
                        onSuccess = { if (bn) "ক্যালেন্ডার CSV সংরক্ষিত হয়েছে" else "Calendar CSV exported" },
                        onFailure = { it.localizedMessage ?: "Calendar CSV export failed" }
                    )
                )
                vm.clearPendingCalendarCsv()
            }
        } else if (uri == null) {
            vm.clearPendingCalendarCsv()
        }
    }

    val comparisonCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val csv = pendingComparisonCsv
        if (uri != null && csv != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    RegisterExportManager.writeBytesToUri(context, uri, csv.toByteArray(StandardCharsets.UTF_8))
                }
                snackbarHostState.showSnackbar(
                    res.fold(
                        onSuccess = { if (bn) "তুলনামূলক প্রতিবেদন CSV সংরক্ষিত হয়েছে" else "Comparison CSV exported" },
                        onFailure = { it.localizedMessage ?: "Comparison CSV export failed" }
                    )
                )
                vm.clearPendingComparisonCsv()
            }
        } else if (uri == null) {
            vm.clearPendingComparisonCsv()
        }
    }

    val analyticsXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        val bytes = pendingAnalyticsXlsx
        if (uri != null && bytes != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    RegisterExportManager.writeBytesToUri(context, uri, bytes)
                }
                snackbarHostState.showSnackbar(
                    res.fold(
                        onSuccess = { if (bn) "অ্যানালিটিক্স Excel (.xlsx) সংরক্ষিত হয়েছে" else "Analytics Excel (.xlsx) saved" },
                        onFailure = { it.localizedMessage ?: "Excel export failed" }
                    )
                )
                vm.clearPendingAnalyticsXlsx()
            }
        } else if (uri == null) {
            vm.clearPendingAnalyticsXlsx()
        }
    }

    LaunchedEffect(currentUserId, adminReportsState is UiState.Success) {
        if (adminReportsState is UiState.Success) {
            vm.runDueScheduledBackupIfNeeded()
        }
    }

    LaunchedEffect(pendingBackupJson, currentRoute) {
        if (pendingBackupJson != null && currentRoute != AppRoute.SETTINGS) {
            val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            backupJsonSafLauncher.launch("e_register_backup_$ts.json")
        }
    }

    LaunchedEffect(pendingFullCsvBackup) {
        if (pendingFullCsvBackup != null) {
            val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            fullCsvBackupLauncher.launch("e_register_archive_$ts.csv")
        }
    }

    LaunchedEffect(pendingCalendarCsv) {
        if (pendingCalendarCsv != null) {
            calendarCsvLauncher.launch("e_register_report_calendar.csv")
        }
    }

    LaunchedEffect(pendingComparisonCsv) {
        if (pendingComparisonCsv != null) {
            comparisonCsvLauncher.launch("e_register_report_comparison.csv")
        }
    }

    LaunchedEffect(pendingAnalyticsXlsx) {
        if (pendingAnalyticsXlsx != null) {
            val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            analyticsXlsxLauncher.launch("e_register_aggregate_analytics_$ts.xlsx")
        }
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearBanner()
        }
    }

    BackHandler(enabled = currentRoute != AppRoute.DASHBOARD) {
        currentRoute = AppRoute.DASHBOARD
    }

    val printPayload = remember(notes, meetings, activities, transactions, decisions, documents, libraryBooks, singleNoteForPrint, singleMeetingForPrint) {
        RegisterPrintPayload(
            notes = notes,
            meetings = meetings,
            activities = activities,
            transactions = transactions,
            decisions = decisions,
            documents = documents,
            libraryBooks = libraryBooks,
            singleNote = singleNoteForPrint,
            singleMeeting = singleMeetingForPrint
        )
    }

    val pdfArchiveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val spec = PrintSpec(
                    template = PrintTemplateType.MONTHLY_REPORT,
                    paperSize = PaperSizeOption.A4,
                    orientation = PageOrientationOption.PORTRAIT,
                    language = language,
                    workspaceName = workspaceName,
                    dateRangeLabel = selectedPrintDateRange,
                    openingBalancePaisa = financialSummary.openingBalancePaisa
                )
                val res = withContext(Dispatchers.IO) {
                    val file = RegisterPrintManager.buildPdfFile(context, spec, printPayload)
                    val copyRes = RegisterPrintManager.copyPdfToUri(context, file, uri)
                    copyRes.map { file.length() }
                }
                res.fold(
                    onSuccess = { byteLen ->
                        val count = (notes.size + meetings.size + activities.size + transactions.size + decisions.size + documents.size).toLong()
                        vm.recordPdfArchiveBackup(count, byteLen, "Monthly Register PDF Archive ($count records)")
                        snackbarHostState.showSnackbar(if (bn) "PDF আর্কাইভ ব্যাকআপ সংরক্ষিত হয়েছে" else "PDF archive backup saved")
                    },
                    onFailure = { err ->
                        snackbarHostState.showSnackbar(err.localizedMessage ?: "PDF archive backup failed")
                    }
                )
            }
        }
    }

    val bottomRoutes = remember {
        listOf(
            AppRoute.DASHBOARD,
            AppRoute.NOTEBOOK,
            AppRoute.FINANCE,
            AppRoute.PRINT_CENTER,
            AppRoute.AI_STUDIO
        )
    }

    fun navigateTo(route: AppRoute) {
        vm.touchSessionActivity()
        if (route != AppRoute.PRINT_CENTER) {
            singleNoteForPrint = null
            singleMeetingForPrint = null
            vm.setAdminReportForPrint(null)
            vm.setConsolidationForPrint(null)
        }
        currentRoute = route
    }

    val drawerContent: @Composable () -> Unit = {
        ModalDrawerSheet(modifier = Modifier.widthIn(max = 310.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                            colors = listOf(DeepRoyalBlueDark, DeepRoyalBlue, DeepRoyalBlueLight)
                        )
                    )
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrandLogoBadge(
                        size = 42.dp,
                        cornerRadius = 11.dp,
                        modifier = Modifier.testTag("drawer_brand_logo")
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = workspaceName,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${strings.tagline} • v${com.example.data.model.AppVersionManager.currentVersionName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldAccentLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RoleBadge(role = userRole, strings = strings)
                    SyncStatusChip(
                        isOnline = isOnline,
                        draftCount = offlineDrafts.size,
                        conflictCount = syncConflicts.size,
                        strings = strings,
                        onClick = { vm.syncOfflineDrafts() }
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp)
            ) {
                AppRoute.entries.forEach { route ->
                    NavigationDrawerItem(
                        label = { Text(routeLabel(route, strings), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        selected = currentRoute == route,
                        onClick = {
                            navigateTo(route)
                            scope.launch { drawerState.close() }
                        },
                        icon = { Icon(routeIcon(route), contentDescription = null) },
                        badge = if (route == AppRoute.NOTIFICATIONS && unreadNotifications > 0) {
                            { Badge { Text("$unreadNotifications") } }
                        } else null,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                            .testTag("drawer_nav_${route.name.lowercase()}")
                    )
                    if (route == AppRoute.ARCHIVE || route == AppRoute.AI_STUDIO) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp, horizontal = 16.dp))
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        val mainScaffold: @Composable () -> Unit = {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        navigationIcon = {
                            if (!isExpanded) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_drawer_button")
                                ) {
                                    Icon(Icons.Filled.Menu, contentDescription = "Navigation Menu")
                                }
                            }
                        },
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BrandLogoBadge(
                                    size = 30.dp,
                                    cornerRadius = 8.dp,
                                    modifier = Modifier.testTag("topbar_brand_logo")
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = routeLabel(currentRoute, strings),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { vm.toggleLanguage() },
                                modifier = Modifier.testTag("topbar_language_toggle")
                            ) {
                                Icon(Icons.Filled.Language, contentDescription = strings.languageLabel)
                            }
                            IconButton(
                                onClick = { navigateTo(AppRoute.NOTIFICATIONS) },
                                modifier = Modifier.testTag("topbar_notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (unreadNotifications > 0) {
                                            Badge { Text("$unreadNotifications") }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.Notifications, contentDescription = strings.notifications)
                                }
                            }
                            IconButton(
                                onClick = {
                                    singleNoteForPrint = null
                                    singleMeetingForPrint = null
                                    navigateTo(AppRoute.PRINT_CENTER)
                                },
                                modifier = Modifier.testTag("topbar_print_button")
                            ) {
                                Icon(Icons.Filled.Print, contentDescription = strings.printCenter)
                            }
                            IconButton(
                                onClick = { navigateTo(AppRoute.SETTINGS) },
                                modifier = Modifier.testTag("topbar_settings_button")
                            ) {
                                Icon(Icons.Filled.Settings, contentDescription = strings.settings)
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!isExpanded) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            bottomRoutes.forEach { route ->
                                val shortLabel = routeShortLabel(route, language)
                                NavigationBarItem(
                                    selected = currentRoute == route,
                                    onClick = { navigateTo(route) },
                                    icon = { Icon(routeIcon(route), contentDescription = shortLabel) },
                                    label = {
                                        Text(
                                            text = shortLabel,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("bottom_nav_${route.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isExpanded) {
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            containerColor = MaterialTheme.colorScheme.surface,
                            header = {
                                BrandLogoBadge(
                                    size = 38.dp,
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.padding(vertical = 8.dp).testTag("rail_brand_logo")
                                )
                            }
                        ) {
                            AppRoute.entries.forEach { route ->
                                NavigationRailItem(
                                    selected = currentRoute == route,
                                    onClick = { navigateTo(route) },
                                    icon = { Icon(routeIcon(route), contentDescription = routeLabel(route, strings)) },
                                    label = {
                                        Text(
                                            text = routeShortLabel(route, language),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("rail_nav_${route.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 1040.dp)
                                .fillMaxSize()
                        ) {
                            when (val pState = profileState) {
                                is UiState.Loading -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator()
                                    }
                                }
                                is UiState.Error -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = pState.message,
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        OutlinedButton(onClick = onSignOut) {
                                            Text(strings.signOut)
                                        }
                                    }
                                }
                                is UiState.Success -> {
                                    when (currentRoute) {
                                        AppRoute.DASHBOARD -> DashboardScreen(
                                            language = language,
                                            workspaceName = workspaceName,
                                            userRole = userRole,
                                            isOnline = isOnline,
                                            draftCount = offlineDrafts.size,
                                            conflicts = syncConflicts,
                                            notes = notes,
                                            meetings = meetings,
                                            activities = activities,
                                            transactions = transactions,
                                            decisions = decisions,
                                            documents = documents,
                                            financialSummary = financialSummary,
                                            searchQuery = dashboardSearchQuery,
                                            searchState = dashboardSearchState,
                                            onSearchQueryChange = { vm.onDashboardSearchQueryChanged(it) },
                                            onSearchSubmit = { vm.submitDashboardSearch() },
                                            onClearSearch = { vm.clearDashboardSearch() },
                                            onNavigate = { navigateTo(it) },
                                            onSyncDrafts = { vm.syncOfflineDrafts() },
                                            onResolveConflictLocal = { vm.resolveConflictKeepLocal(it) },
                                            onResolveConflictCloud = { vm.resolveConflictKeepCloud(it) }
                                        )

                                        AppRoute.NOTEBOOK -> NotebookScreen(
                                            language = language,
                                            userRole = userRole,
                                            notes = notes,
                                            offlineDrafts = offlineDrafts,
                                            onSaveNote = { note, forceOffline -> vm.saveNote(note, forceOffline) },
                                            onDeleteNote = { vm.deleteNote(it) },
                                            onExportNotePdf = { note ->
                                                val spec = PrintSpec(
                                                    template = PrintTemplateType.GENERAL_NOTEBOOK,
                                                    paperSize = PaperSizeOption.A4,
                                                    orientation = PageOrientationOption.PORTRAIT,
                                                    language = language,
                                                    workspaceName = workspaceName,
                                                    dateRangeLabel = note.dateLabel.ifBlank { selectedPrintDateRange }
                                                )
                                                pendingSinglePdf = spec to RegisterPrintPayload(singleNote = note)
                                                singlePdfExportLauncher.launch("${note.title.take(24).ifBlank { "note" }}.pdf")
                                            },
                                            onPrintNote = { note ->
                                                singleNoteForPrint = note
                                                singleMeetingForPrint = null
                                                selectedPrintTemplate = PrintTemplateType.GENERAL_NOTEBOOK
                                                navigateTo(AppRoute.PRINT_CENTER)
                                            },
                                            canLoadMore = notes.size >= notesPageLimit.toInt() && notesPageLimit < 500L,
                                            onLoadMore = { vm.loadMoreNotes() }
                                        )

                                        AppRoute.MEETINGS -> MeetingRegisterScreen(
                                            language = language,
                                            userRole = userRole,
                                            meetings = meetings,
                                            onSaveMeeting = { vm.saveMeeting(it) },
                                            onDeleteMeeting = { vm.deleteMeeting(it) },
                                            onExportMeetingPdf = { mtg ->
                                                val spec = PrintSpec(
                                                    template = PrintTemplateType.MEETING_REGISTER,
                                                    paperSize = PaperSizeOption.A4,
                                                    orientation = PageOrientationOption.PORTRAIT,
                                                    language = language,
                                                    workspaceName = workspaceName,
                                                    dateRangeLabel = mtg.meetingDate.ifBlank { selectedPrintDateRange }
                                                )
                                                pendingSinglePdf = spec to RegisterPrintPayload(singleMeeting = mtg)
                                                singlePdfExportLauncher.launch("${mtg.refNumber.ifBlank { "meeting" }}.pdf")
                                            },
                                            onPrintMeeting = { mtg ->
                                                singleMeetingForPrint = mtg
                                                singleNoteForPrint = null
                                                selectedPrintTemplate = PrintTemplateType.MEETING_REGISTER
                                                navigateTo(AppRoute.PRINT_CENTER)
                                            }
                                        )

                                        AppRoute.ACTIVITIES -> ActivityRegisterScreen(
                                            language = language,
                                            userRole = userRole,
                                            activities = activities,
                                            onSaveActivity = { vm.saveActivity(it) },
                                            onDeleteActivity = { vm.deleteActivity(it) },
                                            onOpenPrintActivities = {
                                                singleNoteForPrint = null
                                                singleMeetingForPrint = null
                                                selectedPrintTemplate = PrintTemplateType.ACTIVITY_REGISTER
                                                navigateTo(AppRoute.PRINT_CENTER)
                                            }
                                        )

                                        AppRoute.FINANCE -> FinancialRegisterScreen(
                                            language = language,
                                            userRole = userRole,
                                            transactions = transactions,
                                            summary = financialSummary,
                                            parseTakaToPaisa = { vm.parseTakaToPaisa(it) },
                                            onAddTransaction = { vm.addTransaction(it) },
                                            onUpdateAudited = { txId, newDesc, reason, rev ->
                                                vm.updateTransactionAudited(txId, newDesc, reason, rev)
                                            },
                                            onPrintLedger = { tpl ->
                                                singleNoteForPrint = null
                                                singleMeetingForPrint = null
                                                selectedPrintTemplate = tpl
                                                navigateTo(AppRoute.PRINT_CENTER)
                                            },
                                            canLoadMore = transactions.size >= transactionsPageLimit.toInt() && transactionsPageLimit < 500L,
                                            onLoadMore = { vm.loadMoreTransactions() }
                                        )

                                        AppRoute.LIBRARY_INVENTORY -> LibraryInventoryScreen(
                                            language = language,
                                            workspaceName = workspaceName,
                                            workspaceId = activeWorkspaceId,
                                            userRole = userRole,
                                            books = libraryBooks,
                                            onSaveBook = { vm.saveLibraryBook(it) },
                                            onDeleteBook = { vm.deleteLibraryBook(it) },
                                            onPrintLibraryLedger = {
                                                singleNoteForPrint = null
                                                singleMeetingForPrint = null
                                                selectedPrintTemplate = PrintTemplateType.LIBRARY_REGISTER
                                                navigateTo(AppRoute.PRINT_CENTER)
                                            },
                                            onBannerMessage = { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
                                        )

                                        AppRoute.DECISIONS -> DecisionTaskScreen(
                                            language = language,
                                            userRole = userRole,
                                            defaultItemType = DecisionItemType.DECISION,
                                            items = decisions,
                                            onSaveDecision = { vm.saveDecision(it) },
                                            onDeleteDecision = { vm.deleteDecision(it) },
                                            onPrintDecisions = {
                                                singleNoteForPrint = null
                                                singleMeetingForPrint = null
                                                selectedPrintTemplate = PrintTemplateType.DECISION_REGISTER
                                                navigateTo(AppRoute.PRINT_CENTER)
                                            }
                                        )

                                        AppRoute.TASKS -> DecisionTaskScreen(
                                            language = language,
                                            userRole = userRole,
                                            defaultItemType = DecisionItemType.TASK,
                                            items = decisions,
                                            onSaveDecision = { vm.saveDecision(it) },
                                            onDeleteDecision = { vm.deleteDecision(it) },
                                            onPrintDecisions = {
                                                singleNoteForPrint = null
                                                singleMeetingForPrint = null
                                                selectedPrintTemplate = PrintTemplateType.DECISION_REGISTER
                                                navigateTo(AppRoute.PRINT_CENTER)
                                            }
                                        )

                                        AppRoute.ARCHIVE -> DocumentArchiveScreen(
                                            language = language,
                                            userRole = userRole,
                                            documents = documents,
                                            quotaMetrics = storageQuotaMetrics,
                                            pendingUploads = pendingUploads,
                                            uploadProgress = uploadProgress,
                                            onOptimizePickedFile = { uri, isImage, ext ->
                                                vm.optimizePickedFile(context, uri, isImage, documents, ext)
                                            },
                                            onSaveDocument = { doc, note, offlineQueue ->
                                                vm.saveDocument(doc, note, offlineQueue)
                                            },
                                            onDeleteDocument = { vm.deleteDocument(it) },
                                            onRestoreVersion = { doc, ver, reason ->
                                                vm.restoreDocumentVersion(doc, ver, reason)
                                            },
                                            onSyncPendingUploads = { vm.syncPendingUploads() },
                                            onResolveUploadKeepLocal = { vm.resolveUploadConflictKeepLocal(it) },
                                            onResolveUploadDiscard = { vm.resolveUploadConflictDiscardLocal(it) },
                                            onOpenScanner = { navigateTo(AppRoute.DOC_SCANNER) },
                                            onOpenPdfViewer = { doc ->
                                                vm.openDocumentInViewer(doc)
                                                navigateTo(AppRoute.PDF_VIEWER)
                                            },
                                            onOpenQrVerify = { doc ->
                                                vm.openDocumentForQrVerify(doc)
                                                navigateTo(AppRoute.QR_VERIFY)
                                            },
                                            onOpenGlobalSearch = { navigateTo(AppRoute.GLOBAL_SEARCH) },
                                            onPrintIndex = {
                                                singleNoteForPrint = null
                                                singleMeetingForPrint = null
                                                selectedPrintTemplate = PrintTemplateType.DOCUMENT_INDEX
                                                navigateTo(AppRoute.PRINT_CENTER)
                                            },
                                            onBannerMessage = { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            },
                                            canLoadMore = documents.size >= documentsPageLimit.toInt() && documentsPageLimit < 500L,
                                            onLoadMore = { vm.loadMoreDocuments() }
                                        )

                                        AppRoute.REPORTS -> ReportCenterScreen(
                                            language = language,
                                            userRole = userRole,
                                            metrics = reportDashboardMetrics,
                                            adminReports = adminReports,
                                            payload = printPayload,
                                            financialSummary = financialSummary,
                                            onNewAdminReportWizard = {
                                                vm.startOrEditAdminReport(null)
                                                navigateTo(AppRoute.REPORT_WIZARD)
                                            },
                                            onEditAdminReport = { rpt ->
                                                vm.startOrEditAdminReport(rpt)
                                                navigateTo(AppRoute.REPORT_WIZARD)
                                            },
                                            onOpenColumnEngine = { navigateTo(AppRoute.COLUMN_ENGINE) },
                                            onOpenConsolidation = { navigateTo(AppRoute.CONSOLIDATION) },
                                            onReviewAdminReport = { rpt, status, note ->
                                                vm.reviewAdminReport(rpt, status, note, userRole)
                                            },
                                            onDeleteAdminReport = { vm.deleteAdminReport(it) },
                                            onPreviewAdminReportPdf = { rpt ->
                                                singleNoteForPrint = null
                                                singleMeetingForPrint = null
                                                selectedAdminPrintLayout = ReportPrintLayoutStyle.ORIGINAL_FORM
                                                vm.setAdminReportForPrint(rpt)
                                                navigateTo(AppRoute.PRINT_CENTER)
                                            },
                                            onOpenInPrintCenter = { tpl, dateRange ->
                                                singleNoteForPrint = null
                                                singleMeetingForPrint = null
                                                vm.setAdminReportForPrint(null)
                                                vm.setConsolidationForPrint(null)
                                                selectedPrintTemplate = tpl
                                                selectedPrintDateRange = dateRange
                                                selectedPrintCustomTitle = null
                                                selectedPrintCustomFooter = null
                                                navigateTo(AppRoute.PRINT_CENTER)
                                            },
                                            onLoadMoreReports = { vm.loadMoreReports() },
                                            onOpenRegisterBuilder = { navigateTo(AppRoute.REGISTER_BUILDER) },
                                            onOpenReportDesigner = { navigateTo(AppRoute.REPORT_DESIGNER) },
                                            onOpenCalendar = { navigateTo(AppRoute.REPORT_CALENDAR) },
                                            onOpenComparison = { navigateTo(AppRoute.REPORT_COMPARISON) },
                                            onOpenWorkspaces = { navigateTo(AppRoute.WORKSPACE_MANAGER) },
                                            onAddReviewComment = { rpt, comment -> vm.addReportReviewComment(rpt, comment, userRole) },
                                            onResubmitReport = { rpt, note -> vm.resubmitAdminReport(rpt, note, userRole) }
                                        )

                                        AppRoute.REPORT_WIZARD -> AdminReportWizardScreen(
                                            language = language,
                                            userRole = userRole,
                                            initialReport = editingAdminReport,
                                            workspaces = adminWorkspaces,
                                            columnTemplates = columnTemplates,
                                            documents = documents,
                                            parseTakaToPaisa = { vm.parseTakaToPaisa(it) },
                                            onSaveWorkspace = { vm.saveAdminWorkspace(it) },
                                            onSaveDraft = { vm.saveAdminReport(it) },
                                            onSubmitReport = { rpt -> vm.submitAdminReport(rpt, userRole) },
                                            onReviewReport = { rpt, st, note -> vm.reviewAdminReport(rpt, st, note, userRole) },
                                            onGeneratePdf = { rpt, layout ->
                                                singleNoteForPrint = null
                                                singleMeetingForPrint = null
                                                selectedAdminPrintLayout = layout
                                                vm.setAdminReportForPrint(rpt)
                                                navigateTo(AppRoute.PRINT_CENTER)
                                            },
                                            onBackToReports = { navigateTo(AppRoute.REPORTS) },
                                            existingReports = adminReports,
                                            onResubmitReport = { rpt, note -> vm.resubmitAdminReport(rpt, note, userRole) },
                                            onAddReviewComment = { rpt, comment -> vm.addReportReviewComment(rpt, comment, userRole) },
                                            onAiPolishSummary = { rpt, onSuggested ->
                                                vm.polishReportSummaryWithAi(rpt, onSuggested)
                                            }
                                        )

                                        AppRoute.REGISTER_BUILDER -> RegisterBuilderScreen(
                                            language = language,
                                            userRole = userRole,
                                            savedRegisters = customRegisters,
                                            workspaces = adminWorkspaces,
                                            initialRegister = editingCustomRegister,
                                            onSaveRegister = { vm.saveCustomRegister(it) },
                                            onDeleteRegister = { vm.deleteCustomRegister(it) },
                                            onBannerMessage = { msg -> vm.showStatusMessage(msg) }
                                        )

                                        AppRoute.REPORT_DESIGNER -> ReportDesignerScreen(
                                            language = language,
                                            userRole = userRole,
                                            savedDesigns = reportDesigns,
                                            workspaces = adminWorkspaces,
                                            adminReports = adminReports,
                                            initialDesign = editingReportDesign,
                                            onSaveDesign = { vm.saveReportDesign(it) },
                                            onDeleteDesign = { vm.deleteReportDesign(it) },
                                            onBannerMessage = { msg -> vm.showStatusMessage(msg) }
                                        )

                                        AppRoute.COLUMN_ENGINE -> ColumnEngineScreen(
                                            language = language,
                                            userRole = userRole,
                                            templates = columnTemplates,
                                            onSaveTemplate = { vm.saveColumnTemplate(it) },
                                            onDeleteTemplate = { vm.deleteColumnTemplate(it) }
                                        )

                                        AppRoute.CONSOLIDATION -> ConsolidationScreen(
                                            language = language,
                                            reports = adminReports,
                                            workspaces = adminWorkspaces,
                                            onExportConsolidatedPdf = { summary ->
                                                singleNoteForPrint = null
                                                singleMeetingForPrint = null
                                                selectedAdminPrintLayout = ReportPrintLayoutStyle.MODERN_PREMIUM
                                                vm.setConsolidationForPrint(summary)
                                                navigateTo(AppRoute.PRINT_CENTER)
                                            },
                                            onOpenReportInWizard = { rpt ->
                                                vm.startOrEditAdminReport(rpt)
                                                navigateTo(AppRoute.REPORT_WIZARD)
                                            }
                                        )

                                        AppRoute.PRINT_CENTER -> {
                                            val matchingColTpl = selectedAdminReportForPrint?.columnTemplateId
                                                ?.takeIf { it.isNotBlank() }
                                                ?.let { id -> columnTemplates.firstOrNull { it.id == id } }
                                                ?: columnTemplates.firstOrNull()
                                            PrintCenterScreen(
                                                language = language,
                                                workspaceName = workspaceName,
                                                initialTemplate = selectedPrintTemplate,
                                                initialDateRange = selectedPrintDateRange,
                                                openingBalancePaisa = financialSummary.openingBalancePaisa,
                                                payload = printPayload,
                                                initialPaperSize = selectedPrintPaper,
                                                initialOrientation = selectedPrintOrient,
                                                initialIncludeSignatures = selectedPrintSigs,
                                                initialCustomTitle = selectedPrintCustomTitle,
                                                initialCustomFooterText = selectedPrintCustomFooter,
                                                selectedAdminReport = selectedAdminReportForPrint,
                                                selectedConsolidation = selectedConsolidationForPrint,
                                                adminReportsForConsolidation = adminReports,
                                                activeColumnTemplate = matchingColTpl,
                                                initialAdminLayoutStyle = selectedAdminPrintLayout,
                                                onClearAdminPrintSelection = {
                                                    vm.setAdminReportForPrint(null)
                                                    vm.setConsolidationForPrint(null)
                                                },
                                                onBannerMessage = { msg ->
                                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                                }
                                            )
                                        }

                                        AppRoute.DESIGN_CENTER -> NotebookDesignCenterScreen(
                                            language = language,
                                            workspaceName = workspaceName,
                                            userRole = userRole,
                                            savedDesigns = notebookDesigns,
                                            notes = notes,
                                            onSaveDesign = { vm.saveNotebookDesign(it) },
                                            onDeleteDesign = { vm.deleteNotebookDesign(it) },
                                            onBannerMessage = { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
                                        )

                                        AppRoute.TEMPLATE_LIBRARY -> TemplateLibraryScreen(
                                            language = language,
                                            workspaceName = workspaceName,
                                            userRole = userRole,
                                            customTemplates = registerTemplates,
                                            payload = printPayload,
                                            openingBalancePaisa = financialSummary.openingBalancePaisa,
                                            onSaveCustomTemplate = { vm.saveRegisterTemplate(it) },
                                            onDeleteCustomTemplate = { vm.deleteRegisterTemplate(it) },
                                            onUseTemplateInPrintCenter = { tpl, paper, orient, sigs, customTitle, customFooter ->
                                                singleNoteForPrint = null
                                                singleMeetingForPrint = null
                                                selectedPrintTemplate = tpl
                                                selectedPrintPaper = paper
                                                selectedPrintOrient = orient
                                                selectedPrintSigs = sigs
                                                selectedPrintCustomTitle = customTitle
                                                selectedPrintCustomFooter = customFooter
                                                navigateTo(AppRoute.PRINT_CENTER)
                                            },
                                            onOpenInReportDesigner = { tpl, tplLang ->
                                                val pType = when (tpl) {
                                                    PrintTemplateType.WEEKLY_REPORT -> ReportingPeriodType.WEEKLY
                                                    PrintTemplateType.ANNUAL_REPORT -> ReportingPeriodType.ANNUAL
                                                    else -> ReportingPeriodType.MONTHLY
                                                }
                                                vm.selectReportDesignForEdit(
                                                    CustomReportDesign(
                                                        title = tpl.label(tplLang),
                                                        subtitle = workspaceName,
                                                        periodType = pType.name,
                                                        workspaceCategory = adminWorkspaces.firstOrNull()?.level ?: "CENTRAL"
                                                    )
                                                )
                                                navigateTo(AppRoute.REPORT_DESIGNER)
                                            },
                                            onBannerMessage = { msg -> vm.showStatusMessage(msg) }
                                        )

                                        AppRoute.AI_ASSISTANT -> SmartAiAssistantScreen(
                                            language = language,
                                            privacyConsentAccepted = aiPrivacyConsent,
                                            chatTurns = aiChatTurns,
                                            streamingText = aiStreamingText,
                                            isLoading = aiChatLoading,
                                            formIssues = aiFormIssues,
                                            savedSessions = aiSessions,
                                            activeDraftReport = editingAdminReport,
                                            onSetPrivacyConsent = { vm.setAiPrivacyConsent(it) },
                                            onAskAssistant = { q, mode, dTitle, dBody ->
                                                vm.askAiAssistant(q, mode, dTitle, dBody)
                                            },
                                            onRunFormCheck = { t, p, s ->
                                                vm.runAiFormCompletenessCheck(t, p, s)
                                            },
                                            onApplySuggestionToDraft = { idx, suggested ->
                                                vm.applyAiSuggestionToDraftReport(idx, suggested)
                                            },
                                            onLoadSession = { vm.loadAiAssistantSession(it) },
                                            onNewSession = { vm.startNewAiAssistantSession() },
                                            onDeleteSession = { vm.deleteAiAssistantSession(it) },
                                            onOpenReportWizard = { navigateTo(AppRoute.REPORT_WIZARD) }
                                        )

                                        AppRoute.CERTIFICATES -> CertificateCenterScreen(
                                            language = language,
                                            userRole = userRole,
                                            workspaceName = workspaceName,
                                            defaultApproverName = profile?.displayName?.ifBlank { profile.email } ?: "Administrator",
                                            customTemplates = customCertTemplates,
                                            applications = certApplications,
                                            approvals = certApprovals,
                                            certificates = issuedCertificates,
                                            versions = certVersions,
                                            auditLogs = certAuditLogs,
                                            analytics = certAnalytics,
                                            eligibilityResult = certEligibility,
                                            selectedCertificateForStudio = selectedCertForStudio,
                                            onEvaluateEligibility = { period -> vm.evaluateMonthlyCertificateEligibility(period) },
                                            onSaveTemplate = { vm.saveCertificateTemplate(it) },
                                            onDeleteTemplate = { vm.deleteCertificateTemplate(it) },
                                            onSubmitApplication = { vm.submitCertificateApplication(it) },
                                            onRecordApprovalDecision = { app, name, desig, dec, note, uri ->
                                                vm.recordCertificateApprovalDecision(context, app, name, desig, dec, note, uri)
                                            },
                                            onIssueCertificate = { app, langCode -> vm.issueApprovedCertificate(app, langCode) },
                                            onSelectCertificateForStudio = { vm.selectCertificateForStudio(it) },
                                            onSaveCustomizationVersion = { cert, ver -> vm.saveCertificateCustomizationVersion(cert, ver) },
                                            onUpdateCertificateStatus = { cert, st, reason, supId ->
                                                vm.updateCertificateLifecycleStatus(cert, st, reason, supId)
                                            },
                                            onExportCertificatePdf = { cert, ver, printNow ->
                                                vm.exportOrPrintCertificatePdf(context, cert, ver, printNow) { file ->
                                                    pendingCertificatePdfFile = file
                                                    certificatePdfSafLauncher.launch(file.name)
                                                }
                                            },
                                            onExportHistoryPdf = {
                                                vm.exportCertificateHistoryPdf(context) { file ->
                                                    pendingCertificatePdfFile = file
                                                    certificatePdfSafLauncher.launch(file.name)
                                                }
                                            },
                                            onOpenQrVerifyCode = { code ->
                                                vm.openDocumentForQrVerify(null, code)
                                                navigateTo(AppRoute.QR_VERIFY)
                                            },
                                            onBannerMessage = { msg -> vm.showStatusMessage(msg) }
                                        )

                                        AppRoute.AI_STUDIO -> AiResearchAndStudioScreen(
                                            language = language,
                                            searchState = searchState,
                                            imageGenState = imageGenState,
                                            initialSearchQuery = groundedSearchQuery,
                                            onRunGroundedSearch = { vm.runGroundedSearch(it) },
                                            onSaveSearchAsNote = { vm.saveNote(it, false) },
                                            onGenerateImage = { prompt, ratio, tier ->
                                                vm.generateVisualAsset(prompt, ratio, tier)
                                            },
                                            onSaveGeneratedImageToArchive = { vm.saveDocument(it) },
                                            onBannerMessage = { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
                                        )

                                        AppRoute.DOC_SCANNER -> DocumentScannerScreen(
                                            language = language,
                                            userRole = userRole,
                                            workspaces = adminWorkspaces,
                                            activeWorkspaceId = activeWorkspaceId,
                                            uploadProgress = uploadProgress,
                                            onSaveMultiPagePdf = { drafts, title, ref, cat, wsId, desc ->
                                                vm.saveScannedMultiPagePdf(
                                                    context = context,
                                                    drafts = drafts,
                                                    title = title,
                                                    refNumber = ref,
                                                    category = cat,
                                                    workspaceId = wsId,
                                                    description = desc,
                                                    existingDocs = documents,
                                                    onSuccess = { saved ->
                                                        vm.openDocumentInViewer(saved)
                                                    }
                                                )
                                            },
                                            onOpenArchive = { navigateTo(AppRoute.ARCHIVE) },
                                            onBannerMessage = { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
                                        )

                                        AppRoute.PDF_VIEWER -> AdvancedPdfViewerScreen(
                                            language = language,
                                            document = selectedPdfDocument,
                                            allDocuments = documents,
                                            onSelectDocument = { vm.openDocumentInViewer(it) },
                                            onOpenQrVerify = { doc ->
                                                vm.openDocumentForQrVerify(doc)
                                                navigateTo(AppRoute.QR_VERIFY)
                                            },
                                            onBannerMessage = { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
                                        )

                                        AppRoute.QR_VERIFY -> DocumentVerificationScreen(
                                            language = language,
                                            userRole = userRole,
                                            selectedDocument = selectedVerifyDocument,
                                            initialVerifyCode = deepLinkVerifyCode,
                                            lookupState = verificationLookupState,
                                            certificateLookupState = certVerifyLookupState,
                                            defaultApproverName = profile?.displayName?.ifBlank { profile.email } ?: "Administrator",
                                            onApproveDocument = { doc, approver ->
                                                vm.approveDocumentForQr(doc, approver)
                                            },
                                            onRevokeVerification = { doc, reason ->
                                                vm.revokeDocumentQr(doc, reason)
                                            },
                                            onVerifyCode = { code, sha ->
                                                vm.verifyCodeOnline(code, sha)
                                            },
                                            onBannerMessage = { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
                                        )

                                        AppRoute.QR_SCANNER -> {
                                            BackHandler {
                                                navigateTo(AppRoute.SETTINGS)
                                            }
                                            QrCodeScannerScreen(
                                                language = language,
                                                onOpenVerifyCode = { code ->
                                                    vm.openDocumentForQrVerify(null, code)
                                                    vm.verifyCodeOnline(code, "")
                                                    navigateTo(AppRoute.QR_VERIFY)
                                                },
                                                onBackToSettings = {
                                                    navigateTo(AppRoute.SETTINGS)
                                                },
                                                onBannerMessage = { msg ->
                                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                                }
                                            )
                                        }

                                        AppRoute.GLOBAL_SEARCH -> GlobalSearchScreen(
                                            language = language,
                                            filter = advancedSearchFilter,
                                            results = advancedSearchResults,
                                            workspaces = adminWorkspaces,
                                            documents = documents,
                                            reports = adminReports,
                                            onUpdateFilter = { vm.updateAdvancedSearchFilter(it) },
                                            onNavigateHit = { hit -> navigateTo(hit.module.toAppRoute()) },
                                            onOpenGoogleSearch = { q ->
                                                if (q.isNotBlank()) vm.runGroundedSearch(q)
                                                navigateTo(AppRoute.AI_STUDIO)
                                            }
                                        )

                                        AppRoute.REPORT_CALENDAR -> ReportCalendarScreen(
                                            workspaces = adminWorkspaces,
                                            reports = adminReports,
                                            language = language,
                                            strings = strings,
                                            canEdit = userRole.canEdit(),
                                            onUpdateWorkspaceDeadline = { ws, monthlyDay, weeklyDay ->
                                                vm.updateWorkspaceDeadlines(ws, monthlyDay, weeklyDay)
                                            },
                                            onSendReminder = { wsName, periodLabel, dueDate ->
                                                vm.sendDeadlineReminderNotification(wsName, periodLabel, dueDate)
                                            },
                                            onExportCalendarCsv = { csv -> vm.requestCalendarCsvExport(csv) },
                                            onOpenOrStartReport = { linkedReport, ws, pType, dueDate ->
                                                if (linkedReport != null) {
                                                    vm.startOrEditAdminReport(linkedReport)
                                                } else {
                                                    val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                                    val bounds = ReportCalculations.calculatePeriodBounds(
                                                        periodType = pType,
                                                        anchorIsoDate = todayStr,
                                                        deadlineDayOfMonth = ws.deadlineDayOfMonth.toInt().coerceIn(1, 28)
                                                    )
                                                    vm.startOrEditAdminReport(
                                                        AdminReport(
                                                            workspaceId = ws.id,
                                                            workspaceName = ws.name,
                                                            reportLevel = ws.level,
                                                            periodType = pType.name,
                                                            periodLabel = bounds.periodLabel,
                                                            startDate = bounds.startDate,
                                                            endDate = bounds.endDate,
                                                            submissionDeadline = dueDate.ifBlank { bounds.defaultDeadlineDate },
                                                            title = "${ws.name} (${bounds.periodLabel})",
                                                            refNumber = "RPT-${bounds.periodLabel}-${(100..999).random()}"
                                                        )
                                                    )
                                                }
                                                navigateTo(AppRoute.REPORT_WIZARD)
                                            }
                                        )

                                        AppRoute.REPORT_COMPARISON -> ReportComparisonScreen(
                                            workspaces = adminWorkspaces,
                                            reports = adminReports,
                                            transactions = transactions,
                                            meetings = meetings,
                                            activities = activities,
                                            documents = documents,
                                            language = language,
                                            strings = strings,
                                            onExportComparisonCsv = { csv -> vm.requestComparisonCsvExport(csv) }
                                        )

                                        AppRoute.WORKSPACE_MANAGER -> WorkspaceManagerScreen(
                                            workspaces = adminWorkspaces,
                                            activeWorkspaceId = activeWorkspaceId,
                                            currentUserEmail = profile?.email.orEmpty(),
                                            reports = adminReports,
                                            documents = documents,
                                            templates = registerTemplates,
                                            language = language,
                                            strings = strings,
                                            canAdmin = userRole.isAdminOrSuper(),
                                            onSelectWorkspace = { vm.selectActiveWorkspace(it) },
                                            onSaveWorkspace = { vm.saveAdminWorkspace(it) },
                                            onArchiveWorkspace = { ws, archived -> vm.archiveAdminWorkspace(ws, archived) }
                                        )

                                        AppRoute.BACKUP_CENTER -> BackupManagementScreen(
                                            backupRecords = backupRecords,
                                            scheduleFrequency = backupScheduleFrequency,
                                            lastBackupAtMillis = lastBackupAtMillis,
                                            lastBackupSummary = lastBackupSummary,
                                            localStorageBytes = localStorageBytes,
                                            verificationResult = backupVerificationState,
                                            pendingRestoreAvailable = pendingRestoreJson != null,
                                            language = language,
                                            strings = strings,
                                            canEdit = userRole.canEdit(),
                                            onExportJsonBackup = { vm.exportBackupJson(BackupType.MANUAL) },
                                            onExportCsvBackup = { vm.exportFullCsvBackup() },
                                            onExportPdfArchiveBackup = {
                                                val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                                pdfArchiveBackupLauncher.launch("ics_register_archive_$ts.pdf")
                                            },
                                            onChangeScheduleFrequency = { vm.setBackupScheduleFrequency(it, context) },
                                            onVerifyBackupTextForRestore = { vm.verifyBackupForRestore(it) },
                                            onConfirmVerifiedRestore = { vm.confirmVerifiedRestore() },
                                            onCancelRestorePreview = { vm.cancelRestorePreview() },
                                            onRunScheduledCheckNow = { vm.exportBackupJson(BackupType.SCHEDULED) },
                                            retentionPolicy = retentionPolicy,
                                            lastBackupFailure = lastBackupFailure,
                                            localSnapshots = localSnapshots,
                                            fileInventorySummary = fileInventorySummary,
                                            migrationStatus = deviceMigrationStatus,
                                            onUpdateRetentionPolicy = { vm.updateRetentionPolicy(it) },
                                            onRunRetentionCleanup = { vm.runRetentionCleanup() },
                                            onDeleteBackupRecord = { vm.deleteSingleBackupRecord(it) },
                                            onRetryFailedBackup = { vm.retryLastFailedBackup() },
                                            onDismissFailureBanner = { vm.dismissLastBackupFailure() },
                                            onRunFileInventoryAudit = { vm.runFileInventoryAudit(context) },
                                            onRelinkDocumentUri = { docId, uri -> vm.relinkMissingDocumentUri(context, docId, uri) },
                                            onDownloadLocalSnapshot = { fileName -> vm.exportLocalSnapshotByFileName(fileName) },
                                            onRestoreLocalSnapshot = { fileName -> vm.restoreFromLocalSnapshot(fileName) },
                                            auditLogs = auditLogs
                                        )

                                        AppRoute.NOTIFICATIONS -> NotificationsScreen(
                                            language = language,
                                            notifications = notifications,
                                            onMarkRead = { vm.markNotificationRead(it) },
                                            onMarkAllRead = { vm.markAllNotificationsRead(it) }
                                        )

                                        AppRoute.SETTINGS -> SettingsScreen(
                                            language = language,
                                            themePreference = themePreference,
                                            profile = profile,
                                            members = members,
                                            auditLogs = auditLogs,
                                            loginHistory = loginHistory,
                                            pendingBackupJson = pendingBackupJson,
                                            onClearBackupJson = { vm.clearBackupJson() },
                                            onToggleLanguage = { vm.toggleLanguage() },
                                            onSelectTheme = { vm.setTheme(it) },
                                            onSaveSettings = { dName, wName, wLabel, role, ob, mfa, nt, nd, nb, ns, ndoc, nwf, ret, timeout ->
                                                vm.saveSettings(dName, wName, wLabel, role, ob, mfa, nt, nd, nb, ns, ndoc, nwf, ret, timeout)
                                            },
                                            onSaveMember = { vm.saveWorkspaceMember(it) },
                                            onDeleteMember = { vm.deleteWorkspaceMember(it) },
                                            onRequestBackupExport = { vm.exportBackupJson(BackupType.MANUAL) },
                                            onRestoreBackupJson = { json ->
                                                vm.verifyBackupForRestore(json)
                                                navigateTo(AppRoute.BACKUP_CENTER)
                                            },
                                            onPurgeData = { vm.purgeNonFinancialData() },
                                            onDeleteAccount = { vm.deleteAccount(onDeleted = onSignOut) },
                                            onSignOut = onSignOut,
                                            onOpenBackupCenter = { navigateTo(AppRoute.BACKUP_CENTER) },
                                            onOpenSystemAdmin = { navigateTo(AppRoute.SYSTEM_ADMIN) },
                                            phoneProviderConfig = phoneProviderConfig,
                                            onCheckPhoneAvailable = { hash -> vm.checkPhoneAvailabilityForLink(hash) },
                                            onLinkOrUpdateMobile = { cred, e164, dial, isUpd, prevHash, onDone ->
                                                vm.linkOrUpdateMobileIdentity(cred, e164, dial, isUpd, prevHash, onDone)
                                            },
                                            onUnlinkMobile = { vm.unlinkMobileIdentity() },
                                            onLinkGoogleAccount = { vm.linkGoogleAccount(context) },
                                            onSavePhoneProviderConfig = { prov, enabled ->
                                                vm.savePhoneAuthProviderConfig(prov, enabled)
                                            },
                                            isLocalPhoneSession = com.example.data.model.PhonePasswordAccountEngine.isLocalPhoneUid(currentUserId),
                                            onChangePassword = { curPw, newPw, confPw, onDone ->
                                                vm.changeMobileAccountPassword(curPw, newPw, confPw, onDone)
                                            },
                                            onUpdatePhoneWithPassword = { curPw, phone, dial, onDone ->
                                                vm.updateMobileAccountPhone(curPw, phone, dial, onDone)
                                            },
                                            onLinkMobilePassword = { phone, dial, pw, confPw, onDone ->
                                                vm.linkMobilePasswordForGoogleUser(phone, dial, pw, confPw, onDone)
                                            },
                                            onLinkGoogleCloudSync = {
                                                vm.linkGoogleAndMigrateLocalWorkspace(context)
                                            },
                                            onOpenQrScanner = {
                                                navigateTo(AppRoute.QR_SCANNER)
                                            },
                                            onSaveFullSettings = { dName, wName, wLabel, role, ob, mfa, nt, nd, nb, ns, ndoc, nwf, nmaint, ncert, ret, timeout ->
                                                vm.saveSettings(dName, wName, wLabel, role, ob, mfa, nt, nd, nb, ns, ndoc, nwf, ret, timeout, nmaint, ncert)
                                            }
                                        )

                                        AppRoute.SYSTEM_ADMIN -> AdminSystemDashboardScreen(
                                            language = language,
                                            userRole = userRole,
                                            profile = profile,
                                            overview = adminSystemOverview,
                                            documents = documents,
                                            reports = adminReports,
                                            meetings = meetings,
                                            activities = activities,
                                            transactions = transactions,
                                            members = members,
                                            auditLogs = auditLogs,
                                            systemLogs = systemLogs,
                                            onSaveAutomationPrefs = { maint, autoBk, autoRem, softMb ->
                                                vm.saveAutomationAndStoragePrefs(maint, autoBk, autoRem, softMb)
                                            },
                                            onRunAutomatedBackupCheck = { vm.runAutomatedBackupAndHealthCheck() },
                                            onRunDeadlineReminders = { vm.runAutomatedDeadlineReminders() },
                                            onRetrySystemLog = { vm.retrySystemLog(it) },
                                            onExportAnalyticsXlsx = { gran, sDate, eDate ->
                                                vm.exportAggregateAnalyticsXlsx(gran, sDate, eDate)
                                            },
                                            onOpenSettings = { navigateTo(AppRoute.SETTINGS) },
                                            securityAuditReport = securityAuditReport,
                                            onRunSecurityAudit = {
                                                securityAuditReport = vm.runSecurityRulesAudit(adminSystemOverview)
                                            },
                                            onLockSessionNow = {
                                                vm.lockSessionNow()
                                            },
                                            onExportAnalyticsPdf = { gran, sDate, eDate, printNow ->
                                                vm.exportAggregateAnalyticsPdf(context, gran, sDate, eDate) { pdfFile ->
                                                    if (printNow) {
                                                        RegisterPrintManager.printPdfFile(
                                                            context = context,
                                                            pdfFile = pdfFile,
                                                            jobName = "E-Register Analytics",
                                                            spec = PrintSpec(
                                                                template = PrintTemplateType.MONTHLY_REPORT,
                                                                paperSize = PaperSizeOption.A4,
                                                                orientation = PageOrientationOption.LANDSCAPE,
                                                                language = language,
                                                                workspaceName = workspaceName
                                                            )
                                                        )
                                                    } else {
                                                        pendingAnalyticsPdfFile = pdfFile
                                                        analyticsPdfSafLauncher.launch(pdfFile.name)
                                                    }
                                                }
                                            }
                                        )

                                        AppRoute.HELP -> HelpGuideScreen(language = language)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isExpanded) {
            mainScaffold()
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = drawerContent,
                content = mainScaffold
            )
        }

        if (sessionExpired) {
            AlertDialog(
                onDismissRequest = {},
                title = { Text(if (bn) "সেশনের মেয়াদ শেষ" else "Session Expired") },
                text = {
                    Text(
                        if (bn) "দীর্ঘ সময় নিষ্ক্রিয় থাকার কারণে নিরাপত্তার স্বার্থে আপনার সেশন শেষ হয়েছে। অনুগ্রহ করে আবার সাইন ইন করুন।"
                        else "Your workspace session timed out due to inactivity. Please sign in again to continue."
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        vm.acknowledgeSessionExpiredAndSignOut()
                        onSignOut()
                    }) {
                        Text(if (bn) "পুনরায় সাইন ইন করুন" else "Sign In Again")
                    }
                }
            )
        }
    }
}

private fun routeLabel(route: AppRoute, strings: AppStrings): String = when (route) {
    AppRoute.DASHBOARD -> strings.dashboard
    AppRoute.NOTEBOOK -> strings.notebook
    AppRoute.MEETINGS -> strings.meetings
    AppRoute.ACTIVITIES -> strings.activities
    AppRoute.FINANCE -> strings.finance
    AppRoute.LIBRARY_INVENTORY -> strings.libraryInventory
    AppRoute.DECISIONS -> strings.decisions
    AppRoute.TASKS -> strings.tasks
    AppRoute.ARCHIVE -> strings.archive
    AppRoute.REPORTS -> strings.reports
    AppRoute.REPORT_WIZARD -> strings.reportWizard
    AppRoute.REGISTER_BUILDER -> strings.registerBuilder
    AppRoute.REPORT_DESIGNER -> strings.reportDesigner
    AppRoute.REPORT_CALENDAR -> strings.reportCalendar
    AppRoute.REPORT_COMPARISON -> strings.reportComparison
    AppRoute.WORKSPACE_MANAGER -> strings.workspaceManager
    AppRoute.BACKUP_CENTER -> strings.backupCenter
    AppRoute.COLUMN_ENGINE -> strings.columnEngine
    AppRoute.CONSOLIDATION -> strings.consolidation
    AppRoute.PRINT_CENTER -> strings.printCenter
    AppRoute.DESIGN_CENTER -> strings.designCenter
    AppRoute.TEMPLATE_LIBRARY -> strings.templateLibrary
    AppRoute.AI_ASSISTANT -> strings.smartAiAssistant
    AppRoute.CERTIFICATES -> strings.certificateCenter
    AppRoute.AI_STUDIO -> strings.aiStudio
    AppRoute.DOC_SCANNER -> strings.docScanner
    AppRoute.PDF_VIEWER -> strings.pdfViewer
    AppRoute.QR_VERIFY -> strings.qrVerify
    AppRoute.QR_SCANNER -> strings.qrScanner
    AppRoute.GLOBAL_SEARCH -> strings.globalSearch
    AppRoute.NOTIFICATIONS -> strings.notifications
    AppRoute.SYSTEM_ADMIN -> strings.systemAdmin
    AppRoute.SETTINGS -> strings.settings
    AppRoute.HELP -> strings.helpGuide
}

private fun routeShortLabel(route: AppRoute, lang: AppLanguage): String {
    val bn = lang == AppLanguage.BENGALI
    return when (route) {
        AppRoute.DASHBOARD -> if (bn) "হোম" else "Home"
        AppRoute.NOTEBOOK -> if (bn) "নোট" else "Notes"
        AppRoute.MEETINGS -> if (bn) "সভা" else "Meetings"
        AppRoute.ACTIVITIES -> if (bn) "কার্যক্রম" else "Activity"
        AppRoute.FINANCE -> if (bn) "আর্থিক" else "Finance"
        AppRoute.LIBRARY_INVENTORY -> if (bn) "পাঠাগার" else "Library"
        AppRoute.DECISIONS -> if (bn) "সিদ্ধান্ত" else "Decisions"
        AppRoute.TASKS -> if (bn) "কাজ" else "Tasks"
        AppRoute.ARCHIVE -> if (bn) "আর্কাইভ" else "Archive"
        AppRoute.REPORTS -> if (bn) "রিপোর্ট" else "Reports"
        AppRoute.REPORT_WIZARD -> if (bn) "উইজার্ড" else "Wizard"
        AppRoute.REGISTER_BUILDER -> if (bn) "বিল্ডার" else "Builder"
        AppRoute.REPORT_DESIGNER -> if (bn) "ডিজাইনার" else "Designer"
        AppRoute.REPORT_CALENDAR -> if (bn) "ক্যালেন্ডার" else "Calendar"
        AppRoute.REPORT_COMPARISON -> if (bn) "তুলনা" else "Compare"
        AppRoute.WORKSPACE_MANAGER -> if (bn) "ওয়ার্কস্পেস" else "Spaces"
        AppRoute.BACKUP_CENTER -> if (bn) "ব্যাকআপ" else "Backup"
        AppRoute.COLUMN_ENGINE -> if (bn) "কলাম" else "Columns"
        AppRoute.CONSOLIDATION -> if (bn) "সমন্বয়" else "Summary"
        AppRoute.PRINT_CENTER -> if (bn) "প্রিন্ট" else "Print"
        AppRoute.DESIGN_CENTER -> if (bn) "ডিজাইন" else "Design"
        AppRoute.TEMPLATE_LIBRARY -> if (bn) "টেমপ্লেট" else "Templates"
        AppRoute.AI_ASSISTANT -> if (bn) "AI সহায়ক" else "AI Help"
        AppRoute.CERTIFICATES -> if (bn) "সনদ" else "Certs"
        AppRoute.AI_STUDIO -> if (bn) "স্টুডিও" else "Studio"
        AppRoute.DOC_SCANNER -> if (bn) "স্ক্যানার" else "Scanner"
        AppRoute.PDF_VIEWER -> if (bn) "PDF" else "PDF"
        AppRoute.QR_VERIFY -> if (bn) "যাচাই" else "Verify"
        AppRoute.QR_SCANNER -> if (bn) "QR স্ক্যান" else "QR Scan"
        AppRoute.GLOBAL_SEARCH -> if (bn) "সার্চ" else "Search"
        AppRoute.NOTIFICATIONS -> if (bn) "বিজ্ঞপ্তি" else "Alerts"
        AppRoute.SYSTEM_ADMIN -> if (bn) "অ্যাডমিন" else "Admin"
        AppRoute.SETTINGS -> if (bn) "সেটিংস" else "Settings"
        AppRoute.HELP -> if (bn) "সহায়িকা" else "Help"
    }
}

private fun routeIcon(route: AppRoute): ImageVector = when (route) {
    AppRoute.DASHBOARD -> Icons.Filled.Dashboard
    AppRoute.NOTEBOOK -> Icons.Filled.MenuBook
    AppRoute.MEETINGS -> Icons.Filled.Groups
    AppRoute.ACTIVITIES -> Icons.Filled.CalendarMonth
    AppRoute.FINANCE -> Icons.Filled.AccountBalanceWallet
    AppRoute.LIBRARY_INVENTORY -> Icons.Filled.LibraryBooks
    AppRoute.DECISIONS -> Icons.Filled.Gavel
    AppRoute.TASKS -> Icons.AutoMirrored.Filled.Assignment
    AppRoute.ARCHIVE -> Icons.Filled.FolderOpen
    AppRoute.REPORTS -> Icons.Filled.Assessment
    AppRoute.REPORT_WIZARD -> Icons.Filled.EditNote
    AppRoute.REGISTER_BUILDER -> Icons.Filled.Build
    AppRoute.REPORT_DESIGNER -> Icons.Filled.DesignServices
    AppRoute.REPORT_CALENDAR -> Icons.Filled.EventNote
    AppRoute.REPORT_COMPARISON -> Icons.Filled.CompareArrows
    AppRoute.WORKSPACE_MANAGER -> Icons.Filled.Business
    AppRoute.BACKUP_CENTER -> Icons.Filled.Backup
    AppRoute.COLUMN_ENGINE -> Icons.Filled.TableChart
    AppRoute.CONSOLIDATION -> Icons.Filled.Hub
    AppRoute.PRINT_CENTER -> Icons.Filled.Print
    AppRoute.DESIGN_CENTER -> Icons.Filled.Palette
    AppRoute.TEMPLATE_LIBRARY -> Icons.Filled.LibraryBooks
    AppRoute.AI_ASSISTANT -> Icons.Filled.Psychology
    AppRoute.CERTIFICATES -> Icons.Filled.WorkspacePremium
    AppRoute.AI_STUDIO -> Icons.Filled.AutoAwesome
    AppRoute.DOC_SCANNER -> Icons.Filled.CameraAlt
    AppRoute.PDF_VIEWER -> Icons.Filled.PictureAsPdf
    AppRoute.QR_VERIFY -> Icons.Filled.QrCode2
    AppRoute.QR_SCANNER -> Icons.Filled.QrCodeScanner
    AppRoute.GLOBAL_SEARCH -> Icons.Filled.Search
    AppRoute.NOTIFICATIONS -> Icons.Filled.Notifications
    AppRoute.SYSTEM_ADMIN -> Icons.Filled.AdminPanelSettings
    AppRoute.SETTINGS -> Icons.Filled.Settings
    AppRoute.HELP -> Icons.AutoMirrored.Filled.HelpOutline
}
