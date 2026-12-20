import {
  APP_VERSION,
  BUILD_NUMBER,
  CHANGELOG_ENTRIES,
  DOCUMENT_CATEGORIES,
  FREE_TIER_LIMITS,
  MIN_SUPPORTED_VERSION,
  PUBLIC_VERIFY_BASE_URL,
  RELEASE_DATE
} from "./config.js";
import {
  buildAdminReportCsv,
  buildAdminReportExcelXml,
  buildAnalyticsCsv,
  buildExcelXmlSpreadsheet,
  buildLibraryInventoryCsv,
  buildLibraryInventoryExcelXml,
  buildSignedBackupJson,
  canIssueCertificateApplication,
  compressImageBufferOrFile,
  computeAggregateAnalytics,
  computeCertificateDigest,
  computeSha256Hex,
  createOfflineQueueStore,
  createRateLimiter,
  deduplicateNotification,
  DEFAULT_NOTIFICATION_PREFS,
  escHtml as esc,
  evaluateMonthlyCertificateEligibility,
  evaluateReportQuality,
  extractSuggestedDraft,
  generateCertCode,
  generateCertificateNumber,
  generateVerificationCode,
  hasDuplicatePeriodReport,
  hasRolePermission,
  isSessionIdleExpired,
  isValidWorkflowTransition,
  mergeRestoredRecordsWithoutDuplicates,
  paginateSlice,
  parseScannedQrPayload,
  redactSensitiveText,
  requiresCorrectionReason,
  resolveConflictPayload,
  runLocalSmartAssistant,
  sanitizeBackupPayload,
  searchAuthorizedRecords,
  selectObsoleteBackupsForRetention,
  validateArchiveFile,
  validateLibraryBookCounts,
  verifyBackupJsonPayload
} from "./offline-sync.js";
import {
  COUNTRY_DIAL_OPTIONS,
  LOCAL_SESSION_UID_KEY,
  LOCAL_WORKSPACE_PREFIX,
  MIN_PASSWORD_LENGTH,
  createLocalVaultStore,
  isLocalPhoneUid,
  mapWebPhoneAuthError,
  normalizeAndValidatePhone
} from "./phone-auth.js";
import {
  addDeduplicatedNotificationWeb,
  approveAndVerifyDocumentWeb,
  deleteAccountDataWeb,
  deleteAiAssistantSessionWeb,
  deleteBackupRecordWeb,
  deleteCertificateTemplateWeb,
  deleteDocumentWeb,
  deleteLibraryBookWeb,
  ensureUserProfile,
  fetchRemoteDocument,
  issueApprovedCertificateWeb,
  loadMoreCollectionWeb,
  logSystemEventWeb,
  markAllNotificationsReadWeb,
  markNotificationReadWeb,
  recordBackupArtifactWeb,
  recordCertificateApprovalWeb,
  restoreMissingBackupRecordsWeb,
  retrySystemLogWeb,
  revokeVerificationWeb,
  saveAdminReportWeb,
  saveAiAssistantSessionWeb,
  saveBackupRetentionProfileWeb,
  saveCertificateCustomVersionWeb,
  saveCertificateTemplateWeb,
  saveDocumentWeb,
  saveLibraryBookWeb,
  saveNoteWeb,
  saveWorkspaceWeb,
  signInWithGoogleWeb,
  signOutWeb,
  submitCertificateApplicationWeb,
  subscribeAuthState,
  updateCertificateStatusWeb,
  updateMobileMetadataWeb,
  updateProfileSettingsWeb,
  watchWorkspaceCollections
} from "./firebase-client.js";

const LAST_ACTIVE_MS_KEY = "ics_last_active_ms";
const AI_CONSENT_STORAGE_KEY = "e_register_ai_consent";
const lazyModules = { backup: null, admin: null, reporting: null, certAi: null, notifications: null, qrScanner: null, loading: false };
async function ensureLazyModule(kind) {
  if (lazyModules[kind]) return lazyModules[kind];
  lazyModules.loading = true;
  try {
    if (kind === "backup") {
      lazyModules[kind] = await import("./views-backup.js");
    } else if (kind === "reporting") {
      lazyModules[kind] = await import("./views-reporting.js");
    } else if (kind === "certAi") {
      lazyModules[kind] = await import("./views-certificates-ai.js");
    } else if (kind === "notifications") {
      lazyModules[kind] = await import("./views-notifications.js");
    } else if (kind === "qrScanner") {
      lazyModules[kind] = await import("./views-qr-scanner.js");
    } else {
      lazyModules[kind] = await import("./views-admin.js");
    }
  } finally {
    lazyModules.loading = false;
  }
  return lazyModules[kind];
}

const COPY = {
  bn: {
    appTitle: "ই-রেজিস্টার (E-Register)",
    appSub: "ফ্রি-ফার্স্ট • ওয়েব ও পিডব্লিউএ",
    signInGoogle: "Google দিয়ে সাইন ইন করুন",
    signOut: "সাইন আউট",
    installPwa: "অ্যাপ ইনস্টল (PWA)",
    updateReady: "নতুন সংস্করণ প্রস্তুত — আপডেট করুন",
    online: "অনলাইন",
    offline: "অফলাইন",
    syncNow: "এখনই সিঙ্ক করুন",
    navDashboard: "ড্যাশবোর্ড",
    navDocuments: "ডকুমেন্ট",
    navLibrary: "পাঠাগার",
    navSearch: "সার্চ",
    navNotebook: "নোটবুক",
    navReports: "রিপোর্ট",
    navAiAssistant: "স্মার্ট AI সহায়ক",
    navCertificates: "সার্টিফিকেট",
    navNotifications: "বিজ্ঞপ্তি",
    navBackup: "ব্যাকআপ ও রিকভারি",
    navAdmin: "অ্যাডমিন ও বিশ্লেষণ",
    navQrScanner: "QR স্ক্যানার",
    navQuota: "কোটা ও প্ল্যান",
    welcomeTitle: "E-Register — নিরাপদ ও ফ্রি-ফার্স্ট প্রশাসনিক প্ল্যাটফর্ম",
    welcomeDesc: "অ্যান্ড্রয়েড অ্যাপের সাথে রিয়েল-টাইম সিঙ্ক, ৯-ক্যাটাগরি ডকুমেন্ট সেন্টার, পাঠাগার তালিকা, SHA-256 অখণ্ডতা যাচাই, এবং প্রিন্টযোগ্য A4 রিপোর্ট।",
    freeGuarantee: "১০০% ফ্রি মূল ফিচার: কোনো পে-ওয়াল বা সাবস্ক্রিপশন লক নেই। কেবল Firebase Spark ফ্রি-টিয়ার লিমিট স্বচ্ছভাবে দেখানো হয়।",
    conflictWarning: "সিঙ্ক কনফ্লিক্ট শনাক্ত হয়েছে! কোনো তথ্য নীরবে ওভাররাইট করা হবে না। সমাধান নির্বাচন করুন:",
    keepLocal: "লোকাল রাখুন",
    useRemote: "সার্ভার রাখুন",
    duplicateCopy: "নতুন কপি সংরক্ষণ"
  },
  en: {
    appTitle: "E-Register",
    appSub: "Free-First • Web & PWA",
    signInGoogle: "Sign in with Google",
    signOut: "Sign Out",
    installPwa: "Install App (PWA)",
    updateReady: "New update ready — Reload",
    online: "Online",
    offline: "Offline",
    syncNow: "Sync Queue",
    navDashboard: "Dashboard",
    navDocuments: "Documents",
    navLibrary: "Library",
    navSearch: "Search",
    navNotebook: "Notebook",
    navReports: "Reports",
    navAiAssistant: "Smart AI",
    navCertificates: "Certificates",
    navNotifications: "Notifications",
    navBackup: "Backup & Recovery",
    navAdmin: "Admin & Analytics",
    navQrScanner: "QR Scanner",
    navQuota: "Quota & Tier",
    welcomeTitle: "E-Register — Secure, Free-First Admin Register",
    welcomeDesc: "Live Firestore sync with Android app, 9-category Document Center, Library inventory, SHA-256 verification receipts, and printable A4 views.",
    freeGuarantee: "Free-First Policy: No paywalls or locked templates. Firebase Spark free limits & optional Blaze estimates are shown transparently.",
    conflictWarning: "Sync conflict detected! No silent overwrite will occur. Choose resolution:",
    keepLocal: "Keep Local",
    useRemote: "Use Server",
    duplicateCopy: "Save as Copy"
  }
};

const state = {
  lang: localStorage.getItem("ics_lang") || "bn",
  theme: localStorage.getItem("ics_theme") || "LIGHT",
  tab: new URLSearchParams(window.location.search).get("tab") || "dashboard",
  online: typeof navigator !== "undefined" ? navigator.onLine : true,
  user: null,
  profile: null,
  activeWorkspaceId: "",
  docCategoryFilter: "ALL",
  docVisibleLimit: 25,
  noteVisibleLimit: 25,
  reportVisibleLimit: 30,
  selectedDocForModal: null,
  previewDoc: null,
  bannerMessage: "",
  bannerType: "info",
  deferredInstallPrompt: null,
  swWaitingWorker: null,
  data: {
    workspaces: [],
    documents: [],
    reports: [],
    notes: [],
    meetings: [],
    activities: [],
    transactions: [],
    decisions: [],
    libraryBooks: [],
    auditLogs: [],
    notifications: [],
    backupRecords: [],
    systemLogs: [],
    aiSessions: [],
    certificateTemplates: [],
    certificateApplications: [],
    certificateApprovals: [],
    certificates: [],
    certificateVersions: [],
    certificateAuditLogs: []
  },
  aiUi: {
    consentAccepted: localStorage.getItem(AI_CONSENT_STORAGE_KEY) === "1",
    mode: "GUIDE",
    promptText: "",
    activeSessionId: "",
    localTurns: []
  },
  certUi: {
    tab: "OVERVIEW",
    templateCategoryFilter: "ALL",
    eligibilityPeriod: new Date().toISOString().slice(0, 7),
    applyDraft: {
      templateId: "preset_course_completion_1",
      category: "COURSE_COMPLETION",
      recipientDisplayName: "",
      recipientOrgUnit: "",
      title: "",
      achievementSummary: "",
      periodLabel: new Date().toISOString().slice(0, 7),
      requiredApprovalsCount: 1
    },
    reviewAppId: "",
    approvalDraft: {
      approverName: "",
      approverDesignation: "",
      decision: "APPROVED",
      decisionNote: "",
      signatureImageData: ""
    },
    selectedCertId: "",
    studio: null
  },
  reportingUi: {
    previewReportId: "",
    aiPolishSuggestion: "",
    draft: null
  },
  notifUi: {
    categoryFilter: "ALL",
    unreadOnly: false
  },
  adminAuditFilter: {
    query: "",
    module: "ALL"
  },
  runtimeErrors: [],
  libraryUi: {
    search: "",
    categoryFilter: "ALL",
    stockFilter: "ALL",
    draft: {
      id: "",
      title: "",
      refCode: "",
      category: "General Reference",
      totalCopies: 1,
      availableCopies: 1,
      issuedCopies: 0,
      returnedCopies: 0,
      damagedOrMissingCopies: 0,
      notes: "",
      archived: false
    }
  },
  analytics: {
    granularity: "MONTHLY",
    startDate: "2026-01-01",
    endDate: "2026-12-31"
  },
  searchFilters: {
    query: "",
    date: "",
    month: "",
    year: "",
    category: "",
    workspaceId: "",
    language: "",
    approvalStatus: ""
  },
  estimator: {
    workspacesCount: 5,
    monthlyReportsPerWs: 4,
    docsPerMonth: 40,
    avgDocSizeKb: 450
  },
  authUi: {
    tab: "login",
    fullName: "",
    workspaceName: "",
    role: "ADMIN",
    dialCode: "+880",
    phoneInput: "",
    password: "",
    confirmPassword: "",
    showPassword: false,
    showConfirmPassword: false,
    loading: false,
    error: "",
    showRecovery: false
  },
  credentialModal: {
    mode: "",
    dialCode: "+880",
    phoneInput: "",
    currentPassword: "",
    newPassword: "",
    confirmPassword: "",
    loading: false,
    error: ""
  },
  pendingMigrateLocalUid: "",
  showChangelogModal: false,
  qrScannerUi: {
    manualText: "",
    result: null,
    showPassword: false,
    cameraActive: false,
    history: []
  },
  backupUi: {
    scheduleFrequency: localStorage.getItem("ics_bkp_freq") || "OFF",
    lastBackupAtMillis: Number(localStorage.getItem("ics_bkp_last_ms") || 0),
    dailyRetention: Number(localStorage.getItem("ics_bkp_ret_d") || 7),
    weeklyRetention: Number(localStorage.getItem("ics_bkp_ret_w") || 4),
    monthlyRetention: Number(localStorage.getItem("ics_bkp_ret_m") || 12),
    autoPruneEnabled: localStorage.getItem("ics_bkp_autoprune") === "1",
    historyFilter: "ALL",
    historySearch: "",
    failureBanner: "",
    restoreVerification: null,
    restoreRawJson: ""
  }
};

const localVault = createLocalVaultStore();
const offlineQueue = createOfflineQueueStore();
const webRateLimiter = createRateLimiter();
let unsubFirestore = null;
let activeWebQrStream = null;

function stopWebQrCamera() {
  if (activeWebQrStream) {
    try {
      activeWebQrStream.getTracks().forEach((tr) => tr.stop());
    } catch {
      // ignore track stop error
    }
    activeWebQrStream = null;
  }
  if (state?.qrScannerUi) {
    state.qrScannerUi.cameraActive = false;
  }
}

function isLocalMode() {
  return Boolean(state.user && isLocalPhoneUid(state.user.uid));
}

function emptyWorkspaceCollections() {
  return {
    workspaces: [],
    documents: [],
    reports: [],
    notes: [],
    meetings: [],
    activities: [],
    transactions: [],
    decisions: [],
    libraryBooks: [],
    auditLogs: [],
    notifications: [],
    backupRecords: [],
    systemLogs: [],
    aiSessions: [],
    certificateTemplates: [],
    certificateApplications: [],
    certificateApprovals: [],
    certificates: [],
    certificateVersions: [],
    certificateAuditLogs: []
  };
}

function getLocalStorageJson(key, fallback) {
  try {
    const raw = localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw);
  } catch {
    return fallback;
  }
}

function loadLocalWorkspace(uid, account = null) {
  const saved = getLocalStorageJson(`${LOCAL_WORKSPACE_PREFIX}${uid}`, null);
  const nowIso = new Date().toISOString().slice(0, 10);
  const defaultWsName = account?.workspaceName || "Central Register";
  const profile = saved?.profile || {
    userId: uid,
    displayName: account?.displayName || account?.phoneMasked || "Admin User",
    email: "",
    phoneMasked: account?.phoneMasked || "",
    phoneHash: account?.phoneHash || "",
    phoneVerified: true,
    authProviders: ["phone_password"],
    role: account?.role || "ADMIN",
    workspaceName: defaultWsName,
    workspaceLabel: "CENTRAL",
    language: state.lang,
    themeMode: state.theme,
    storageSoftLimitMb: 250,
    autoBackupEnabled: false,
    autoReportReminderEnabled: true,
    notifyMaintenance: true,
    notifyCertificates: true
  };
  const data = {
    ...emptyWorkspaceCollections(),
    ...(saved?.data || {})
  };
  if (!Array.isArray(data.workspaces) || data.workspaces.length === 0) {
    data.workspaces = [
      {
        id: "ws_default",
        name: defaultWsName,
        code: "WS-01",
        level: "CENTRAL",
        active: true,
        archived: false,
        createdAtLabel: nowIso
      }
    ];
  }
  return { profile, data };
}

function persistLocalWorkspace(uid) {
  if (!uid) return;
  try {
    localStorage.setItem(
      `${LOCAL_WORKSPACE_PREFIX}${uid}`,
      JSON.stringify({ profile: state.profile, data: state.data })
    );
  } catch {
    // Ignore quota errors cleanly
  }
}

function appendLocalAuditLog(uid, entry) {
  const item = {
    id: `aud_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
    userId: uid,
    action: String(entry.action || "ACTION").slice(0, 60),
    module: String(entry.module || "WEB_PWA").slice(0, 60),
    targetRef: String(entry.targetRef || "").slice(0, 100),
    summary: String(entry.summary || "Action recorded").slice(0, 500),
    actorEmail: String(entry.actorEmail || state.profile?.phoneMasked || "").slice(0, 120),
    previousVersionRef: String(entry.previousVersionRef || "").slice(0, 120),
    newVersionRef: String(entry.newVersionRef || "").slice(0, 120)
  };
  state.data.auditLogs = [item, ...state.data.auditLogs].slice(0, 120);
}

function activateLocalAccountSession(account) {
  if (unsubFirestore) {
    unsubFirestore();
    unsubFirestore = null;
  }
  const ws = loadLocalWorkspace(account.uid, account);
  localStorage.setItem(LOCAL_SESSION_UID_KEY, account.uid);
  state.user = {
    uid: account.uid,
    displayName: account.displayName,
    email: "",
    phoneMasked: account.phoneMasked,
    isLocalPhoneAccount: true
  };
  state.profile = ws.profile;
  state.data = ws.data;
  persistLocalWorkspace(account.uid);
}

async function migrateLocalWorkspaceToCloud(googleUser, localUid) {
  const localWs = getLocalStorageJson(`${LOCAL_WORKSPACE_PREFIX}${localUid}`, null);
  const localAcc = localVault.findByUid(localUid);
  if (!localWs?.data && !localAcc) return 0;

  let migratedCount = 0;
  const wsList = Array.isArray(localWs?.data?.workspaces) ? localWs.data.workspaces : [];
  for (const w of wsList) {
    try {
      await saveWorkspaceWeb(googleUser.uid, w);
      migratedCount += 1;
    } catch {
      // Continue remaining records
    }
  }
  const docList = Array.isArray(localWs?.data?.documents) ? localWs.data.documents : [];
  for (const d of docList) {
    try {
      await saveDocumentWeb(googleUser.uid, d, "Migrated from Mobile+Password workspace", googleUser.email || "");
      migratedCount += 1;
    } catch {
      // Continue remaining records
    }
  }
  const noteList = Array.isArray(localWs?.data?.notes) ? localWs.data.notes : [];
  for (const n of noteList) {
    try {
      await saveNoteWeb(googleUser.uid, n);
      migratedCount += 1;
    } catch {
      // Continue remaining records
    }
  }
  if (localAcc?.phoneHash && localAcc?.phoneMasked) {
    try {
      await updateProfileSettingsWeb(googleUser.uid, { role: localAcc.role || "ADMIN" }, "ADMIN", googleUser.email || "");
      await updateMobileMetadataWeb(googleUser.uid, localAcc.phoneMasked, localAcc.countryDialCode || "+880", "PHONE_CLOUD_SYNC", null).catch(() => {});
    } catch {
      // Non-fatal if phoneMasked cannot re-normalize
    }
    localVault.markLinkedGoogleUid(localUid, googleUser.uid);
  }
  return migratedCount;
}

function t(key) {
  return (COPY[state.lang] || COPY.bn)[key] || key;
}

function recordSessionActivity() {
  try {
    localStorage.setItem(LAST_ACTIVE_MS_KEY, String(Date.now()));
  } catch {
    // Ignore storage quota errors
  }
}

function currentRole() {
  return String(state.profile?.role || "ADMIN").toUpperCase();
}

function canEditRecords() {
  return hasRolePermission(currentRole(), "EDIT_RECORDS");
}

function canApproveRecords() {
  return hasRolePermission(currentRole(), "APPROVE_REPORTS");
}

function showBanner(msg, type = "info") {
  state.bannerMessage = redactSensitiveText(msg);
  state.bannerType = type;
  render();
}

function applyTheme() {
  document.documentElement.setAttribute("data-theme", state.theme);
}

function formatMb(bytes) {
  return (Number(bytes || 0) / (1024 * 1024)).toFixed(2);
}

async function registerServiceWorker() {
  if (!("serviceWorker" in navigator)) return;
  try {
    const reg = await navigator.serviceWorker.register("/sw.js");
    if (reg.waiting) {
      state.swWaitingWorker = reg.waiting;
      render();
    }
    reg.addEventListener("updatefound", () => {
      const installing = reg.installing;
      if (!installing) return;
      installing.addEventListener("statechange", () => {
        if (installing.state === "installed" && navigator.serviceWorker.controller) {
          state.swWaitingWorker = installing;
          render();
        }
      });
    });
  } catch (err) {
    console.warn("SW registration skipped:", err);
  }
}

window.addEventListener("beforeinstallprompt", (event) => {
  event.preventDefault();
  state.deferredInstallPrompt = event;
  render();
});

window.addEventListener("online", () => {
  state.online = true;
  render();
});

window.addEventListener("offline", () => {
  state.online = false;
  render();
});

function recordRuntimeError(source, message) {
  const cleanMsg = redactSensitiveText(String(message || "Unexpected runtime error")).slice(0, 320);
  const entry = {
    source: String(source || "Error"),
    message: cleanMsg,
    timeLabel: new Date().toISOString().slice(11, 19)
  };
  state.runtimeErrors = [entry, ...(state.runtimeErrors || [])].slice(0, 30);
}

window.addEventListener("error", (event) => {
  recordRuntimeError("WindowError", event?.message || event?.error?.message || "Script error");
});

window.addEventListener("unhandledrejection", (event) => {
  const msg = event?.reason?.message || String(event?.reason || "Unhandled promise rejection");
  recordRuntimeError("PromiseRejection", msg);
});

function enforceRateLimit(actionKey, maxRequests = 8) {
  const verdict = webRateLimiter.checkAndConsume(actionKey, { maxRequests, windowMs: 60_000 });
  if (!verdict.allowed) {
    showBanner(
      state.lang === "bn"
        ? `অনুরোধের সীমা অতিক্রম করেছে (${actionKey})। ${verdict.retryAfterSeconds} সেকেন্ড পর আবার চেষ্টা করুন।`
        : `Rate limit reached for ${actionKey}. Please retry in ${verdict.retryAfterSeconds}s.`,
      "warn"
    );
    return false;
  }
  return true;
}

async function handleSyncQueue() {
  if (!state.user) {
    showBanner(state.lang === "bn" ? "সিঙ্ক করতে প্রথমে লগইন করুন।" : "Please sign in first to sync.", "warn");
    return;
  }
  if (isLocalMode()) {
    const items = offlineQueue.list();
    for (const item of items) {
      if (item.collection === "notes") {
        state.data.notes = [item.payload, ...state.data.notes.filter((n) => n.id !== item.docId)];
      } else {
        state.data.documents = [item.payload, ...state.data.documents.filter((d) => d.id !== item.docId)];
      }
      offlineQueue.remove(item.queueId);
    }
    persistLocalWorkspace(state.user.uid);
    showBanner(state.lang === "bn" ? `${items.length}টি অফলাইন এন্ট্রি লোকাল ওয়ার্কস্পেসে সিঙ্ক হয়েছে।` : `Synced ${items.length} offline item(s) to local workspace.`);
    return;
  }
  if (!state.online) {
    showBanner(state.lang === "bn" ? "আপনি এখন অফলাইনে আছেন। অনলাইনে এসে আবার চেষ্টা করুন।" : "Currently offline. Retry when online.", "warn");
    return;
  }
  const result = await offlineQueue.syncAll({
    fetchRemote: (col, id) => fetchRemoteDocument(state.user.uid, col, id),
    pushRemote: async (col, _id, payload) => {
      if (col === "notes") return saveNoteWeb(state.user.uid, payload);
      return saveDocumentWeb(state.user.uid, payload, "Synced offline draft", state.user.email || "");
    }
  });
  showBanner(
    state.lang === "bn"
      ? `সিঙ্ক সম্পন্ন: ${result.syncedCount}টি আপলোড, ${result.conflictCount}টি কনফ্লিক্ট।`
      : `Sync complete: ${result.syncedCount} synced, ${result.conflictCount} conflicts.`,
    result.conflictCount > 0 ? "warn" : "info"
  );
}

async function resolveConflict(queueId, strategy) {
  const items = offlineQueue.list();
  const item = items.find((i) => i.queueId === queueId);
  if (!item) return;
  const choice = resolveConflictPayload(item, strategy, item.remoteSnapshot);
  if (choice.action === "DISCARD_LOCAL") {
    offlineQueue.remove(queueId);
    showBanner(state.lang === "bn" ? "সার্ভারের সংস্করণ রাখা হয়েছে।" : "Kept server version.");
  } else if (choice.action === "WRITE_NEW" || choice.action === "OVERWRITE_REMOTE") {
    if (!state.user) return;
    if (isLocalMode()) {
      state.data.documents = [choice.record, ...state.data.documents.filter((d) => d.id !== choice.record.id)];
      persistLocalWorkspace(state.user.uid);
    } else {
      await saveDocumentWeb(
        state.user.uid,
        choice.record,
        strategy === "DUPLICATE_AS_NEW" ? "Saved offline conflict as separate copy" : "Conflict resolved keeping local version",
        state.user.email || ""
      );
    }
    offlineQueue.remove(queueId);
    showBanner(state.lang === "bn" ? "কনফ্লিক্ট নিরাপদে সমাধান করা হয়েছে।" : "Conflict resolved cleanly.");
  }
  render();
}

function renderNavButtons(isMobile = false) {
  const items = [
    ["dashboard", t("navDashboard")],
    ["documents", t("navDocuments")],
    ["library", t("navLibrary")],
    ["search", t("navSearch")],
    ["notebook", t("navNotebook")],
    ["reports", t("navReports")],
    ["ai_assistant", t("navAiAssistant")],
    ["certificates", t("navCertificates")],
    ["notifications", t("navNotifications")],
    ["backup", t("navBackup")],
    ["admin", t("navAdmin")],
    ["qr_scanner", t("navQrScanner")],
    ["quota", t("navQuota")]
  ];
  return items
    .map(([key, label]) => {
      const cls = isMobile
        ? state.tab === key ? "active" : ""
        : `sidebar-btn ${state.tab === key ? "active" : ""}`;
      return `<button type="button" class="${cls}" data-nav="${key}">${esc(label)}</button>`;
    })
    .join("");
}

function renderAuthGate() {
  const bn = state.lang === "bn";
  const a = state.authUi;
  const isSignup = a.tab === "signup";
  const preview = a.phoneInput ? normalizeAndValidatePhone(a.phoneInput, a.dialCode) : null;
  const pwMatch = isSignup && a.confirmPassword
    ? (a.password === a.confirmPassword
        ? { ok: a.password.length >= MIN_PASSWORD_LENGTH, msg: bn ? (a.password.length >= MIN_PASSWORD_LENGTH ? "দুইবারের পাসওয়ার্ড মিলেছে" : `পাসওয়ার্ড কমপক্ষে ${MIN_PASSWORD_LENGTH} অক্ষরের হতে হবে`) : (a.password.length >= MIN_PASSWORD_LENGTH ? "Passwords match" : `Password must be at least ${MIN_PASSWORD_LENGTH} characters`) }
        : { ok: false, msg: bn ? "দুইবার দেওয়া পাসওয়ার্ড মেলেনি" : "Passwords do not match" })
    : null;

  return `
    <section class="card card-accent" style="max-width:680px;margin:20px auto;">
      <div class="list-head" style="align-items:center;">
        <div class="brand">
          <img src="/icons/icon-192.png" alt="E-Register" />
          <div>
            <h2 style="margin:0;">${esc(t("welcomeTitle"))}</h2>
            <div class="muted">${esc(t("freeGuarantee"))}</div>
          </div>
        </div>
        <button type="button" class="btn btn-outline btn-sm" id="btnAuthToggleLang">${bn ? "English" : "বাংলা"}</button>
      </div>
      <p style="margin-top:12px;">${esc(t("welcomeDesc"))}</p>

      <div class="chip-row" style="margin-top:14px;">
        <button type="button" class="chip ${!isSignup ? "active" : ""}" data-auth-tab="login">
          ${bn ? "লগইন (মোবাইল + পাসওয়ার্ড)" : "Sign In (Mobile + Password)"}
        </button>
        <button type="button" class="chip ${isSignup ? "active" : ""}" data-auth-tab="signup">
          ${bn ? "নতুন অ্যাকাউন্ট" : "Create Account"}
        </button>
      </div>

      <div class="list-item" style="background:var(--surface-alt);margin:10px 0;">
        <div class="muted">
          ${isSignup
            ? (bn
                ? "নাম, দপ্তরের নাম, মোবাইল নম্বর এবং দুইবার পাসওয়ার্ড দিয়ে সরাসরি অ্যাকাউন্ট তৈরি করুন (কোনো OTP প্রয়োজন নেই)।"
                : "Create an account using your name, office/workspace, mobile number, and confirmed password (no OTP needed).")
            : (bn
                ? "আপনার নিবন্ধিত মোবাইল নম্বর ও পাসওয়ার্ড দিয়ে সরাসরি লগইন করুন।"
                : "Sign in directly using your registered mobile number and password.")}
        </div>
      </div>

      ${a.error ? `<div class="banner warn" style="margin:10px 0;"><span>${esc(a.error)}</span></div>` : ""}

      <form id="phonePasswordForm" class="grid" style="margin-top:8px;">
        ${isSignup ? `
          <div class="form-grid">
            <div>
              <label for="signupFullName">${bn ? "পূর্ণ নাম *" : "Full Name *"}</label>
              <input id="signupFullName" required value="${esc(a.fullName)}" placeholder="${bn ? "আপনার পূর্ণ নাম লিখুন" : "Enter your full name"}" />
            </div>
            <div>
              <label for="signupWorkspace">${bn ? "দপ্তর / কার্যালয়ের নাম" : "Office / Workspace Name"}</label>
              <input id="signupWorkspace" value="${esc(a.workspaceName)}" placeholder="${bn ? "যেমন: কেন্দ্রীয় রেজিস্টার" : "e.g., Central Register"}" />
            </div>
            <div>
              <label for="signupRole">${bn ? "অ্যাকাউন্টের ভূমিকা" : "Account Role"}</label>
              <select id="signupRole">
                ${["ADMIN", "EDITOR", "VIEWER"].map((r) => `<option value="${r}" ${a.role === r ? "selected" : ""}>${r}</option>`).join("")}
              </select>
            </div>
          </div>
        ` : ""}

        <div class="form-grid">
          <div>
            <label for="authCountryCode">${bn ? "কান্ট্রি কোড" : "Country Code"}</label>
            <select id="authCountryCode">
              ${COUNTRY_DIAL_OPTIONS.map((c) => `
                <option value="${c.dialCode}" ${a.dialCode === c.dialCode ? "selected" : ""}>
                  ${esc(c.dialCode)} • ${esc(bn ? c.nameBn : c.nameEn)} (${c.iso})
                </option>`).join("")}
            </select>
          </div>
          <div>
            <label for="authPhoneInput">${isSignup ? (bn ? "লগইন মোবাইল নম্বর *" : "Login Mobile Number *") : (bn ? "মোবাইল নম্বর" : "Mobile Number")}</label>
            <input id="authPhoneInput" type="tel" required value="${esc(a.phoneInput)}" placeholder="01712345678" />
          </div>
        </div>
        <div id="authPhonePreview" class="muted" style="margin-top:-4px;">
          ${preview ? (preview.valid ? `${bn ? "স্বাভাবিকীকৃত:" : "Normalized:"} ${esc(preview.e164)} (${esc(preview.masked)})` : esc(bn ? preview.errorBn : preview.errorEn)) : ""}
        </div>

        <div class="form-grid">
          <div>
            <label for="authPasswordInput">${isSignup ? (bn ? `পাসওয়ার্ড (কমপক্ষে ${MIN_PASSWORD_LENGTH} অক্ষর) *` : `Password (min ${MIN_PASSWORD_LENGTH} chars) *`) : (bn ? "পাসওয়ার্ড" : "Password")}</label>
            <div style="display:flex;gap:6px;align-items:center;">
              <input id="authPasswordInput" type="${a.showPassword ? "text" : "password"}" required value="${esc(a.password)}" placeholder="••••••••" />
              <button type="button" class="btn btn-outline btn-sm" id="btnToggleAuthPw">${a.showPassword ? (bn ? "লুকান" : "Hide") : (bn ? "দেখুন" : "Show")}</button>
            </div>
          </div>
          ${isSignup ? `
            <div>
              <label for="authConfirmPasswordInput">${bn ? "কনফার্ম পাসওয়ার্ড (পুনরায় দিন) *" : "Confirm Password (Re-enter) *"}</label>
              <div style="display:flex;gap:6px;align-items:center;">
                <input id="authConfirmPasswordInput" type="${a.showConfirmPassword ? "text" : "password"}" required value="${esc(a.confirmPassword)}" placeholder="••••••••" />
                <button type="button" class="btn btn-outline btn-sm" id="btnToggleAuthConfirmPw">${a.showConfirmPassword ? (bn ? "লুকান" : "Hide") : (bn ? "দেখুন" : "Show")}</button>
              </div>
              <div id="authPwMatchHint" class="muted" style="margin-top:4px;color:${pwMatch ? (pwMatch.ok ? "var(--primary)" : "var(--danger)") : "var(--muted)"};">
                ${pwMatch ? esc(pwMatch.msg) : ""}
              </div>
            </div>
          ` : ""}
        </div>

        <div style="display:flex;flex-wrap:wrap;gap:10px;margin-top:6px;">
          <button type="submit" id="${isSignup ? "btnPhonePasswordSignup" : "btnPhonePasswordLogin"}" class="btn btn-primary" ${a.loading ? "disabled" : ""}>
            ${a.loading
              ? (bn ? "প্রক্রিয়া চলছে..." : "Processing...")
              : isSignup
                ? (bn ? "অ্যাকাউন্ট তৈরি করুন" : "Create Account")
                : (bn ? "লগইন করুন" : "Sign In")}
          </button>
        </div>
      </form>

      <hr style="border:none;border-top:1px solid var(--border);margin:16px 0;" />

      <div style="display:flex;flex-wrap:wrap;gap:10px;align-items:center;">
        <button type="button" id="btnGoogleSignIn" class="btn btn-outline">${esc(t("signInGoogle"))}</button>
        <a href="/verify.html" class="btn btn-outline">${bn ? "পাবলিক ডকুমেন্ট যাচাই (QR)" : "Public Doc Verification"}</a>
        <button type="button" class="btn btn-outline btn-sm" id="btnOpenRecoveryModal">
          ${bn ? "অ্যাকাউন্ট রিকভারি ও সাহায্য" : "Account Help & Recovery"}
        </button>
      </div>
    </section>
  `;
}

function renderDashboard() {
  const docs = state.data.documents;
  const totalBytes = docs.reduce((sum, d) => sum + Number(d.fileSizeBytes || 0), 0);
  const approvedDocs = docs.filter((d) => d.approvalStatus === "APPROVED").length;
  const queueItems = offlineQueue.list();
  const bn = state.lang === "bn";

  return `
    <div class="grid">
      <section class="card hero-banner">
        <div class="list-head" style="align-items:center;">
          <div class="brand">
            <img src="/icons/icon-192.png" alt="E-Register" style="width:48px;height:48px;border-radius:12px;background:#fff;padding:3px;" />
            <div>
              <h2 style="margin:0;color:#fff;">${bn ? "প্রশাসনিক ওভারভিউ" : "Administrative Overview"}</h2>
              <p class="muted" style="margin:4px 0 0;">${esc(state.profile?.displayName || state.user?.email || "")} • ${esc(state.profile?.workspaceName || "Central Workspace")}</p>
            </div>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <select id="workspaceSelect" aria-label="Workspace filter" style="width:auto;min-width:180px;">
              <option value="">${bn ? "সকল ওয়ার্কস্পেস" : "All Workspaces"}</option>
              ${state.data.workspaces.map((w) => `<option value="${esc(w.id)}" ${state.activeWorkspaceId === w.id ? "selected" : ""}>${esc(w.name)} (${esc(w.level)})</option>`).join("")}
            </select>
            <button type="button" class="btn btn-gold btn-sm" id="btnCreateSampleWs">+ ${bn ? "নতুন ওয়ার্কস্পেস" : "New Workspace"}</button>
          </div>
        </div>
      </section>

      <section class="grid grid-4">
        <div class="card">
          <div class="muted">${bn ? "মোট নথি" : "Documents"}</div>
          <div class="kpi-value">${docs.length}</div>
          <div class="muted">${approvedDocs} ${bn ? "অনুমোদিত / QR" : "Approved / QR"}</div>
        </div>
        <div class="card">
          <div class="muted">${bn ? "নোট ও পাঠাগার" : "Notes & Library"}</div>
          <div class="kpi-value">${state.data.notes.length}</div>
          <div class="muted">${state.data.libraryBooks.length} ${bn ? "বইয়ের শিরোনাম" : "Books"} • ${state.data.meetings.length} ${bn ? "সভা" : "Meetings"}</div>
        </div>
        <div class="card">
          <div class="muted">${bn ? "প্রশাসনিক রিপোর্ট" : "Admin Reports"}</div>
          <div class="kpi-value">${state.data.reports.length}</div>
          <div class="muted">${state.data.workspaces.length} ${bn ? "ওয়ার্কস্পেস" : "Workspaces"}</div>
        </div>
        <div class="card">
          <div class="muted">${bn ? "ব্যাকআপ ও অফলাইন" : "Backups & Queue"}</div>
          <div class="kpi-value">${state.data.backupRecords.length}</div>
          <div class="muted">${formatMb(totalBytes)} MB • ${queueItems.length} ${bn ? "কিউ" : "queued"}</div>
        </div>
      </section>

      ${renderOfflineConflictsCard(queueItems)}

      ${renderIdentityManagementCard()}

      ${canApproveRecords() ? `
      <section class="card">
        <h3 style="margin-top:0;">${bn ? "সাম্প্রতিক অডিট লগ" : "Recent Audit Trail"}</h3>
        ${state.data.auditLogs.length === 0
          ? `<p class="muted">${bn ? "এখনো কোনো অডিট লগ নেই।" : "No audit logs recorded yet."}</p>`
          : `<div class="grid">${state.data.auditLogs.slice(0, 6).map((a) => `
              <div class="list-item">
                <div class="list-head">
                  <strong>${esc(redactSensitiveText(a.summary))}</strong>
                  <span class="badge">${esc(a.module)} • ${esc(a.action)}</span>
                </div>
                <div class="muted">${esc(a.targetRef || "")} ${a.newVersionRef ? `• ${esc(a.newVersionRef)}` : ""}</div>
              </div>`).join("")}</div>`
        }
      </section>` : ""}

      <footer class="card" style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
        <div class="muted">E-Register • Web & Installable PWA • v${APP_VERSION} (Build ${BUILD_NUMBER} • ${RELEASE_DATE})</div>
        <button type="button" class="btn btn-outline btn-sm" id="btnOpenChangelog">${bn ? "সংস্করণ ও পরিবর্তন তালিকা" : "Version & Changelog"}</button>
      </footer>
    </div>
  `;
}

function renderOfflineConflictsCard(queueItems) {
  const conflicts = queueItems.filter((i) => i.status === "CONFLICT");
  if (queueItems.length === 0) return "";
  return `
    <section class="card card-accent">
      <div class="list-head">
        <h3 style="margin:0;">${state.lang === "bn" ? "অফলাইন সিঙ্ক কিউ" : "Offline Sync Queue"} (${queueItems.length})</h3>
        <button type="button" class="btn btn-primary btn-sm" id="btnManualSync">${esc(t("syncNow"))}</button>
      </div>
      ${conflicts.length > 0 ? `<p style="color:var(--warning);font-weight:600;">${esc(t("conflictWarning"))}</p>` : ""}
      <div class="grid" style="margin-top:8px;">
        ${queueItems.map((q) => `
          <div class="list-item">
            <div class="list-head">
              <strong>${esc(q.title)}</strong>
              <span class="badge ${q.status === "CONFLICT" ? "badge-warn" : ""}">${esc(q.status)}</span>
            </div>
            ${q.status === "CONFLICT" ? `
              <div class="muted">${esc(state.lang === "bn" ? q.conflict?.reasonBn : q.conflict?.reasonEn)}</div>
              <div style="display:flex;gap:8px;flex-wrap:wrap;">
                <button type="button" class="btn btn-outline btn-sm" data-resolve-id="${esc(q.queueId)}" data-strategy="KEEP_LOCAL">${esc(t("keepLocal"))}</button>
                <button type="button" class="btn btn-outline btn-sm" data-resolve-id="${esc(q.queueId)}" data-strategy="USE_REMOTE">${esc(t("useRemote"))}</button>
                <button type="button" class="btn btn-gold btn-sm" data-resolve-id="${esc(q.queueId)}" data-strategy="DUPLICATE_AS_NEW">${esc(t("duplicateCopy"))}</button>
              </div>
            ` : `<div class="muted">${esc(q.collection)} • ${esc(q.docId)}</div>`}
          </div>`).join("")}
      </div>
    </section>
  `;
}

function renderDocuments() {
  const filteredDocs = state.data.documents.filter((d) => {
    if (state.activeWorkspaceId && d.workspaceId && d.workspaceId !== state.activeWorkspaceId) return false;
    if (state.docCategoryFilter === "ARCHIVED") return Boolean(d.archived);
    if (d.archived) return false;
    if (state.docCategoryFilter !== "ALL" && d.category !== state.docCategoryFilter) return false;
    return true;
  });
  const docPage = paginateSlice(filteredDocs, state.docVisibleLimit);
  const editable = canEditRecords();

  return `
    <div class="grid">
      ${editable ? `
      <section class="card card-accent">
        <h2 style="margin-top:0;">${state.lang === "bn" ? "সেন্ট্রাল ডকুমেন্ট সেন্টার" : "Central Document Center"}</h2>
        <p class="muted">${state.lang === "bn" ? "PDF, JPG, JPEG, PNG, DOCX, XLSX, TXT সমর্থিত (সর্বোচ্চ ২৫ MB)। ছবি স্বয়ংক্রিয়ভাবে কম্প্রেস ও SHA-256 হ্যাশসহ সংরক্ষিত হয়।" : "Supports PDF, JPG, JPEG, PNG, DOCX, XLSX, TXT up to 25 MB. Images are optimized client-side before SHA-256 verification."}</p>
        <form id="docUploadForm" class="grid" style="margin-top:10px;">
          <div class="form-grid">
            <div>
              <label for="docTitle">${state.lang === "bn" ? "নথির শিরোনাম" : "Document Title"}</label>
              <input id="docTitle" required placeholder="${state.lang === "bn" ? "যেমন: মাসিক সভার কার্যবিবরণী" : "e.g., Monthly Minutes PDF"}" />
            </div>
            <div>
              <label for="docCategory">${state.lang === "bn" ? "ক্যাটাগরি" : "Category"}</label>
              <select id="docCategory">
                ${DOCUMENT_CATEGORIES.map((c) => `<option value="${c.key}">${esc(state.lang === "bn" ? c.labelBn : c.labelEn)}</option>`).join("")}
              </select>
            </div>
            <div>
              <label for="docRef">${state.lang === "bn" ? "রেফারেন্স নম্বর" : "Reference No."}</label>
              <input id="docRef" placeholder="DOC-2026-01" />
            </div>
            <div>
              <label for="docFile">${state.lang === "bn" ? "ফাইল নির্বাচন করুন" : "Select File"}</label>
              <input id="docFile" type="file" accept=".pdf,.jpg,.jpeg,.png,.docx,.xlsx,.txt" />
            </div>
          </div>
          <div>
            <label for="docDesc">${state.lang === "bn" ? "বিবরণ / সংশোধন নোট" : "Description / Revision Note"}</label>
            <input id="docDesc" placeholder="${state.lang === "bn" ? "সংক্ষিপ্ত বিবরণ" : "Brief summary"}" />
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="submit" class="btn btn-primary">${state.lang === "bn" ? "আপলোড / সংরক্ষণ করুন" : "Save Document"}</button>
          </div>
        </form>
      </section>` : `
      <section class="card"><p class="muted">${state.lang === "bn" ? "রিড-অনলি ভূমিকা (Viewer): কেবল অনুমোদিত নথি দেখার অনুমতি রয়েছে।" : "Read-only role (Viewer): document creation and edits are restricted."}</p></section>`}

      <section class="card">
        <div class="chip-row">
          <button type="button" class="chip ${state.docCategoryFilter === "ALL" ? "active" : ""}" data-doc-cat="ALL">${state.lang === "bn" ? "সকল" : "All"}</button>
          ${DOCUMENT_CATEGORIES.map((c) => `
            <button type="button" class="chip ${state.docCategoryFilter === c.key ? "active" : ""}" data-doc-cat="${c.key}">
              ${esc(state.lang === "bn" ? c.labelBn : c.labelEn)}
            </button>`).join("")}
          <button type="button" class="chip ${state.docCategoryFilter === "ARCHIVED" ? "active" : ""}" data-doc-cat="ARCHIVED">${state.lang === "bn" ? "আর্কাইভ" : "Archived"}</button>
        </div>

        ${docPage.totalCount === 0
          ? `<p class="muted">${state.lang === "bn" ? "এই ক্যাটাগরিতে কোনো নথি পাওয়া যায়নি।" : "No documents found in this category."}</p>`
          : `<div class="grid">${docPage.items.map((d) => renderDocRow(d)).join("")}</div>
             ${(docPage.hasMore || state.data.documents.length >= 50) ? `
               <div style="margin-top:12px;text-align:center;">
                 <button type="button" class="btn btn-outline btn-sm" id="btnLoadMoreDocs">${state.lang === "bn" ? `আরও নথি লোড করুন (${docPage.items.length}/${docPage.totalCount})` : `Load More Documents (${docPage.items.length}/${docPage.totalCount})`}</button>
               </div>` : ""}`}
      </section>
    </div>
  `;
}

function renderDocRow(d) {
  const isApproved = d.approvalStatus === "APPROVED" && d.verificationCode;
  const editable = canEditRecords();
  const approvable = canApproveRecords();
  return `
    <div class="list-item">
      <div class="list-head">
        <div>
          <strong>${esc(d.title)}</strong>
          <div class="muted">${esc(d.refNumber)} • ${esc(d.fileType)} • ${formatMb(d.compressedSizeBytes || d.fileSizeBytes)} MB • v${esc(d.versionNumber || 1)}</div>
          ${d.contentHash ? `<div class="muted" style="font-family:monospace;font-size:0.74rem;">SHA-256: ${esc(d.contentHash.slice(0, 24))}…</div>` : ""}
        </div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;">
          <span class="badge">${esc(d.category)}</span>
          <span class="badge ${isApproved ? "badge-success" : ""}">${esc(d.approvalStatus || "DRAFT")}</span>
        </div>
      </div>
      <div style="display:flex;gap:6px;flex-wrap:wrap;">
        <button type="button" class="btn btn-outline btn-sm" data-doc-preview="${esc(d.id)}">${state.lang === "bn" ? "প্রিভিউ ও সংস্করণ" : "Preview & Versions"}</button>
        ${editable ? `<button type="button" class="btn btn-outline btn-sm" data-doc-rename="${esc(d.id)}">${state.lang === "bn" ? "রিনেম/সম্পাদনা" : "Rename / Edit"}</button>` : ""}
        ${isApproved
          ? `<a class="btn btn-gold btn-sm" href="/verify.html?code=${encodeURIComponent(d.verificationCode)}" target="_blank" rel="noopener noreferrer">${state.lang === "bn" ? "QR যাচাই" : "Open Verify"}</a>
             ${approvable ? `<button type="button" class="btn btn-outline btn-sm" data-doc-revoke="${esc(d.id)}">${state.lang === "bn" ? "বাতিল" : "Revoke"}</button>` : ""}`
          : (approvable ? `<button type="button" class="btn btn-primary btn-sm" data-doc-approve="${esc(d.id)}">${state.lang === "bn" ? "অনুমোদন ও QR কোড" : "Approve & Issue QR"}</button>` : "")}
        ${editable ? `<button type="button" class="btn btn-outline btn-sm" data-doc-archive="${esc(d.id)}">${d.archived ? (state.lang === "bn" ? "পুনরুদ্ধার" : "Restore") : (state.lang === "bn" ? "আর্কাইভ" : "Archive")}</button>` : ""}
        ${approvable ? `<button type="button" class="btn btn-danger btn-sm" data-doc-delete="${esc(d.id)}">${state.lang === "bn" ? "মুছুন" : "Delete"}</button>` : ""}
      </div>
    </div>
  `;
}

function renderSearchResultsHtml(hits) {
  return `
    <h3 style="margin-top:0;">${state.lang === "bn" ? `ফলাফল (${hits.length})` : `Results (${hits.length})`}</h3>
    ${hits.length === 0
      ? `<p class="muted">${state.lang === "bn" ? "আপনার অনুমোদিত ওয়ার্কস্পেসে কোনো মিল পাওয়া যায়নি।" : "No matching authorized records found."}</p>`
      : `<div class="grid">${hits.slice(0, 50).map((h) => `
          <div class="list-item">
            <div class="list-head">
              <strong>${esc(h.title)}</strong>
              <span class="badge">${esc(h.module)}</span>
            </div>
            <div class="muted">${esc(h.subtitle)}</div>
          </div>`).join("")}</div>`}
  `;
}

function updateSearchResultsDom() {
  const host = document.getElementById("searchResultsHost");
  if (!host) return;
  const authorizedIds = state.data.workspaces.map((w) => w.id);
  const hits = searchAuthorizedRecords(state.data, state.searchFilters, authorizedIds);
  host.innerHTML = renderSearchResultsHtml(hits);
}

function openGoogleWebSearchUrl(queryText) {
  const q = String(queryText || "").trim();
  const url = q ? `https://www.google.com/search?q=${encodeURIComponent(q)}` : "https://www.google.com/";
  window.open(url, "_blank", "noopener,noreferrer");
}

function renderSearch() {
  const authorizedIds = state.data.workspaces.map((w) => w.id);
  const hits = searchAuthorizedRecords(state.data, state.searchFilters, authorizedIds);
  const googlePresets = state.lang === "bn"
    ? ["বাংলাদেশ অর্থবছরের হিসাব ও ভ্যাট ২০২৬", "আজকের USD থেকে BDT বিনিময় হার", "সরকারি ছুটির তালিকা ২০২৬ বাংলাদেশ"]
    : ["Bangladesh fiscal year VAT rules 2026", "USD to BDT exchange rate today", "Official public holidays Bangladesh 2026"];

  return `
    <div class="grid">
      <section class="card card-accent">
        <h2 style="margin-top:0;">${state.lang === "bn" ? "Google সার্চ ও ওয়েব রিসার্চ" : "Google Search & Web Research"}</h2>
        <p class="muted" style="margin-top:0;">${state.lang === "bn" ? "সরকারি প্রজ্ঞাপন, ভ্যাট/আর্থিক নিয়ম বা মুদ্রা বিনিময় হার সরাসরি Google-এ অনুসন্ধান করুন।" : "Search public circulars, fiscal deadlines, or exchange rates directly on Google."}</p>
        <div class="row" style="gap:8px;flex-wrap:wrap;align-items:center;">
          <input id="googleWebQuery" style="flex:1;min-width:220px;" value="${esc(state.searchFilters.query)}" placeholder="${state.lang === "bn" ? "Google-এ যা খুঁজতে চান লিখুন..." : "Type query for Google Search..."}" />
          <button type="button" class="btn btn-primary" id="btnGoogleWebSearch">${state.lang === "bn" ? "Google-এ খুঁজুন" : "Search on Google"}</button>
        </div>
        <div class="chip-row" style="margin-top:10px;">
          ${googlePresets.map((p) => `<button type="button" class="chip" data-google-preset="${esc(p)}">${esc(p)}</button>`).join("")}
        </div>
      </section>

      <section class="card card-accent">
        <h2 style="margin-top:0;">${state.lang === "bn" ? "উন্নত অ্যাপ্লিকেশন-ব্যাপী সার্চ" : "Advanced Cross-Module Search"}</h2>
        <div class="form-grid">
          <div>
            <label for="srQuery">${state.lang === "bn" ? "কীওয়ার্ড" : "Keyword"}</label>
            <input id="srQuery" value="${esc(state.searchFilters.query)}" placeholder="${state.lang === "bn" ? "শিরোনাম, রেফারেন্স, বিবরণ..." : "Title, ref, description..."}" />
          </div>
          <div>
            <label for="srCategory">${state.lang === "bn" ? "ক্যাটাগরি" : "Category"}</label>
            <select id="srCategory">
              <option value="">All</option>
              ${DOCUMENT_CATEGORIES.map((c) => `<option value="${c.key}" ${state.searchFilters.category === c.key ? "selected" : ""}>${esc(c.labelEn)}</option>`).join("")}
            </select>
          </div>
          <div>
            <label for="srYear">${state.lang === "bn" ? "বছর" : "Year"}</label>
            <input id="srYear" value="${esc(state.searchFilters.year)}" placeholder="2026" />
          </div>
          <div>
            <label for="srMonth">${state.lang === "bn" ? "মাস (০১-১২)" : "Month (01-12)"}</label>
            <input id="srMonth" value="${esc(state.searchFilters.month)}" placeholder="12" />
          </div>
          <div>
            <label for="srDate">${state.lang === "bn" ? "নির্দিষ্ট তারিখ" : "Exact Date"}</label>
            <input id="srDate" type="date" value="${esc(state.searchFilters.date)}" />
          </div>
          <div>
            <label for="srStatus">${state.lang === "bn" ? "অনুমোদন স্ট্যাটাস" : "Approval Status"}</label>
            <select id="srStatus">
              <option value="">All</option>
              <option value="DRAFT" ${state.searchFilters.approvalStatus === "DRAFT" ? "selected" : ""}>DRAFT</option>
              <option value="SUBMITTED" ${state.searchFilters.approvalStatus === "SUBMITTED" ? "selected" : ""}>SUBMITTED</option>
              <option value="APPROVED" ${state.searchFilters.approvalStatus === "APPROVED" ? "selected" : ""}>APPROVED</option>
            </select>
          </div>
        </div>
        <div class="chip-row" style="margin-top:10px;">
          <button type="button" class="chip" data-suggest="Monthly">${state.lang === "bn" ? "মাসিক প্রতিবেদন" : "Monthly"}</button>
          <button type="button" class="chip" data-suggest="APPROVED">${state.lang === "bn" ? "অনুমোদিত নথি" : "Approved"}</button>
          <button type="button" class="chip" data-suggest="2026">2026</button>
          <button type="button" class="btn btn-outline btn-sm" id="btnResetSearch">${state.lang === "bn" ? "ফিল্টার রিসেট" : "Reset Filters"}</button>
        </div>
      </section>

      <section class="card" id="searchResultsHost">
        ${renderSearchResultsHtml(hits)}
      </section>
    </div>
  `;
}

function renderNotebook() {
  const notePage = paginateSlice(state.data.notes, state.noteVisibleLimit);
  const editable = canEditRecords();
  return `
    <div class="grid">
      ${editable ? `
      <section class="card card-accent">
        <h2 style="margin-top:0;">${state.lang === "bn" ? "ডিজিটাল নোটবুক ও দ্রুত এন্ট্রি" : "Digital Notebook & Offline Drafts"}</h2>
        <form id="noteForm" class="grid">
          <div class="form-grid">
            <div>
              <label for="noteTitle">${state.lang === "bn" ? "নোটের শিরোনাম" : "Note Title"}</label>
              <input id="noteTitle" required placeholder="${state.lang === "bn" ? "সভার এজেন্ডা / পর্যবেক্ষণ" : "Agenda / Admin Note"}" />
            </div>
            <div>
              <label for="noteTemplate">${state.lang === "bn" ? "টেমপ্লেট ডিজাইন (ফ্রি)" : "Notebook Design (Free)"}</label>
              <select id="noteTemplate">
                <option>Classic Green</option>
                <option>Elegant White</option>
                <option>Royal Dark</option>
                <option>Minimal Classic</option>
                <option>Professional Blue</option>
                <option>Academic Gray</option>
                <option>Traditional Cream</option>
                <option>Modern Gold</option>
              </select>
            </div>
          </div>
          <div>
            <label for="noteContent">${state.lang === "bn" ? "বিষয়বস্তু" : "Content"}</label>
            <textarea id="noteContent" placeholder="${state.lang === "bn" ? "নোট লিখুন..." : "Write details..."}"></textarea>
          </div>
          <div>
            <button type="submit" class="btn btn-primary">${state.lang === "bn" ? "সংরক্ষণ করুন" : "Save Note"}</button>
          </div>
        </form>
      </section>` : ""}

      <section class="card">
        <h3 style="margin-top:0;">${state.lang === "bn" ? `সংরক্ষিত নোটসমূহ (${notePage.items.length}/${notePage.totalCount})` : `Saved Notes (${notePage.items.length}/${notePage.totalCount})`}</h3>
        <div class="grid">
          ${notePage.totalCount === 0
            ? `<p class="muted">${state.lang === "bn" ? "এখনো কোনো নোট তৈরি করা হয়নি।" : "No notes yet."}</p>`
            : notePage.items.map((n) => `
                <div class="list-item">
                  <div class="list-head">
                    <strong>${esc(n.title)}</strong>
                    <span class="badge">${esc(n.templateName || "Classic Green")}</span>
                  </div>
                  <p style="margin:0;">${esc(n.content)}</p>
                  <div class="muted">${esc(n.dateLabel)}</div>
                </div>`).join("")}
        </div>
        ${(notePage.hasMore || state.data.notes.length >= 50) ? `
          <div style="margin-top:12px;text-align:center;">
            <button type="button" class="btn btn-outline btn-sm" id="btnLoadMoreNotes">${state.lang === "bn" ? "আরও নোট লোড করুন" : "Load More Notes"}</button>
          </div>` : ""}
      </section>
    </div>
  `;
}

function renderReports() {
  if (!lazyModules.reporting) {
    ensureLazyModule("reporting").then(() => render());
    return renderLazyLoadingCard(state.lang === "bn");
  }
  if (!state.reportingUi.draft) {
    state.reportingUi.draft = lazyModules.reporting.createDefaultReportDraft(state);
  }
  return lazyModules.reporting.renderReportingEngineView({
    state,
    editable: canEditRecords(),
    approvable: canApproveRecords()
  });
}

function renderLibraryInventory() {
  if (!lazyModules.reporting) {
    ensureLazyModule("reporting").then(() => render());
    return renderLazyLoadingCard(state.lang === "bn");
  }
  return lazyModules.reporting.renderLibraryInventoryView({
    state,
    editable: canEditRecords()
  });
}

function renderSmartAiAssistant() {
  if (!lazyModules.certAi) {
    ensureLazyModule("certAi").then(() => render());
    return renderLazyLoadingCard(state.lang === "bn");
  }
  return lazyModules.certAi.renderSmartAiAssistantView({ state });
}

function renderCertificateCenter() {
  if (!lazyModules.certAi) {
    ensureLazyModule("certAi").then(() => render());
    return renderLazyLoadingCard(state.lang === "bn");
  }
  return lazyModules.certAi.renderCertificateCenterView({
    state,
    editable: canEditRecords(),
    approvable: canApproveRecords()
  });
}

function renderLazyLoadingCard(bn) {
  return `
    <section class="card" role="status" aria-live="polite" style="text-align:center;padding:32px;">
      <strong>${bn ? "মডিউল লোড হচ্ছে..." : "Loading module..."}</strong>
      <p class="muted">${bn ? "নিরাপদ ডেটা ও বিশ্লেষণ প্রস্তুত করা হচ্ছে।" : "Preparing verified view and workspace metrics."}</p>
    </section>
  `;
}

function renderBackupCenter() {
  if (!lazyModules.backup) {
    ensureLazyModule("backup").then(() => render());
    return renderLazyLoadingCard(state.lang === "bn");
  }
  return lazyModules.backup.renderBackupCenterView({
    state,
    localMode: isLocalMode(),
    offlineQueueCount: offlineQueue.list().length
  });
}

function renderBackupRestoreModal() {
  if (!state.backupUi.restoreVerification || !lazyModules.backup) return "";
  return lazyModules.backup.renderBackupRestoreModalView({ state });
}

function renderChangelogModal() {
  if (!state.showChangelogModal) return "";
  const bn = state.lang === "bn";
  return `
    <div class="modal-backdrop">
      <div class="modal-panel">
        <div class="list-head">
          <h3 style="margin:0;">${bn ? "অ্যাপ সংস্করণ ও পরিবর্তন তালিকা" : "App Version & Changelog"}</h3>
          <button type="button" class="btn btn-outline btn-sm" id="btnCloseChangelogModal">${bn ? "বন্ধ করুন" : "Close"}</button>
        </div>
        <p class="muted">Current: v${APP_VERSION} (Build ${BUILD_NUMBER}) • Released ${RELEASE_DATE} • Min Supported: v${MIN_SUPPORTED_VERSION}</p>
        <div class="grid">
          ${CHANGELOG_ENTRIES.map((c) => `
            <div class="list-item">
              <div class="list-head">
                <strong>v${esc(c.version)} (Build ${c.buildNumber}) — ${esc(bn ? c.titleBn : c.titleEn)}</strong>
                <span class="badge">${esc(c.releaseDate)}</span>
              </div>
              <ul style="margin:4px 0 0;padding-left:18px;">
                ${(bn ? c.highlightsBn : c.highlightsEn).map((h) => `<li class="muted">${esc(h)}</li>`).join("")}
              </ul>
            </div>`).join("")}
        </div>
      </div>
    </div>
  `;
}

function renderIdentityManagementCard() {
  const bn = state.lang === "bn";
  const localMode = isLocalMode();
  const vaultAcc = localMode ? localVault.findByUid(state.user.uid) : localVault.listAccounts().find((a) => a.linkedGoogleUid === state.user?.uid || a.uid === state.user?.uid);
  const maskedPhone = state.profile?.phoneMasked || vaultAcc?.phoneMasked || "";
  const hasGoogle = Boolean(state.profile?.email || (!localMode && state.user?.email));

  return `
    <section class="card card-accent">
      <div class="list-head">
        <div>
          <h3 style="margin:0;">${bn ? "পরিচয়, মোবাইল নম্বর ও পাসওয়ার্ড" : "Identity, Mobile Number & Password"}</h3>
          <p class="muted" style="margin:4px 0 0;">
            ${maskedPhone
              ? (bn ? `লগইন মোবাইল: ${esc(maskedPhone)} • PBKDF2 সুরক্ষিত পাসওয়ার্ড সক্রিয়` : `Login Mobile: ${esc(maskedPhone)} • PBKDF2 Password Active`)
              : (bn ? "এখনও মোবাইল ও পাসওয়ার্ড লগইন সেট করা হয়নি।" : "Mobile + password login not configured yet.")}
            ${hasGoogle ? ` • Google: ${esc(state.user?.email || state.profile?.email)}` : ""}
          </p>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          ${vaultAcc ? `
            <button type="button" class="btn btn-outline btn-sm" id="btnOpenChangePassword">${bn ? "পাসওয়ার্ড পরিবর্তন" : "Change Password"}</button>
            <button type="button" class="btn btn-outline btn-sm" id="btnOpenUpdatePhone">${bn ? "মোবাইল পরিবর্তন" : "Update Mobile"}</button>
          ` : `
            <button type="button" class="btn btn-primary btn-sm" id="btnOpenLinkMobilePw">${bn ? "মোবাইল + পাসওয়ার্ড যুক্ত করুন" : "Set Mobile + Password"}</button>
          `}
          ${localMode ? `<button type="button" class="btn btn-gold btn-sm" id="btnConnectGoogleSyncWeb">${bn ? "Google ক্লাউড সিঙ্ক যুক্ত করুন" : "Connect Google Cloud Sync"}</button>` : ""}
          <button type="button" class="btn btn-outline btn-sm" id="btnExportAccountDataWeb">${bn ? "ডেটা এক্সপোর্ট (JSON)" : "Export Data (JSON)"}</button>
          <button type="button" class="btn btn-danger btn-sm" id="btnDeleteAccountWeb">${bn ? "অ্যাকাউন্ট মুছুন" : "Delete Account"}</button>
        </div>
      </div>
    </section>
  `;
}

function renderCredentialModal() {
  const m = state.credentialModal;
  if (!m.mode) return "";
  const bn = state.lang === "bn";
  const preview = m.phoneInput ? normalizeAndValidatePhone(m.phoneInput, m.dialCode) : null;
  const title = m.mode === "change_password"
    ? (bn ? "পাসওয়ার্ড পরিবর্তন করুন" : "Change Account Password")
    : m.mode === "update_phone"
      ? (bn ? "মোবাইল নম্বর আপডেট করুন" : "Update Mobile Number")
      : (bn ? "মোবাইল + পাসওয়ার্ড সেট করুন" : "Set Mobile + Password Login");

  return `
    <div class="modal-backdrop">
      <div class="modal-panel">
        <div class="list-head">
          <h3 style="margin:0;">${esc(title)}</h3>
          <button type="button" class="btn btn-outline btn-sm" id="btnCloseCredModal">${bn ? "বন্ধ করুন" : "Close"}</button>
        </div>
        ${m.error ? `<div class="banner warn" style="margin:8px 0;"><span>${esc(m.error)}</span></div>` : ""}
        <form id="credentialModalForm" class="grid" style="margin-top:8px;">
          ${m.mode === "update_phone" || m.mode === "link_mobile_pw" ? `
            <div class="form-grid">
              <div>
                <label for="credCountryCode">${bn ? "কান্ট্রি কোড" : "Country Code"}</label>
                <select id="credCountryCode">
                  ${COUNTRY_DIAL_OPTIONS.map((c) => `
                    <option value="${c.dialCode}" ${m.dialCode === c.dialCode ? "selected" : ""}>
                      ${esc(c.dialCode)} • ${esc(bn ? c.nameBn : c.nameEn)}
                    </option>`).join("")}
                </select>
              </div>
              <div>
                <label for="credPhoneInput">${bn ? "নতুন মোবাইল নম্বর *" : "Mobile Number *"}</label>
                <input id="credPhoneInput" type="tel" required value="${esc(m.phoneInput)}" placeholder="01712345678" />
              </div>
            </div>
            <div id="credPhonePreview" class="muted">
              ${preview ? (preview.valid ? `${esc(preview.e164)} (${esc(preview.masked)})` : esc(bn ? preview.errorBn : preview.errorEn)) : ""}
            </div>
          ` : ""}

          ${m.mode === "change_password" || m.mode === "update_phone" ? `
            <div>
              <label for="credCurrentPw">${bn ? "বর্তমান পাসওয়ার্ড *" : "Current Password *"}</label>
              <input id="credCurrentPw" type="password" required value="${esc(m.currentPassword)}" placeholder="••••••••" />
            </div>
          ` : ""}

          ${m.mode === "change_password" || m.mode === "link_mobile_pw" ? `
            <div>
              <label for="credNewPw">${bn ? `নতুন পাসওয়ার্ড (কমপক্ষে ${MIN_PASSWORD_LENGTH} অক্ষর) *` : `New Password (min ${MIN_PASSWORD_LENGTH} chars) *`}</label>
              <input id="credNewPw" type="password" required value="${esc(m.newPassword)}" placeholder="••••••••" />
            </div>
            <div>
              <label for="credConfirmPw">${bn ? "কনফার্ম পাসওয়ার্ড (পুনরায় দিন) *" : "Confirm Password (Re-enter) *"}</label>
              <input id="credConfirmPw" type="password" required value="${esc(m.confirmPassword)}" placeholder="••••••••" />
            </div>
          ` : ""}

          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button type="submit" class="btn btn-primary" ${m.loading ? "disabled" : ""}>
              ${m.loading ? (bn ? "সংরক্ষণ হচ্ছে..." : "Saving...") : (bn ? "সংরক্ষণ করুন" : "Save")}
            </button>
          </div>
        </form>
      </div>
    </div>
  `;
}

function renderRecoveryModal() {
  if (!state.authUi.showRecovery) return "";
  const bn = state.lang === "bn";
  return `
    <div class="modal-backdrop">
      <div class="modal-panel">
        <div class="list-head">
          <h3 style="margin:0;">${bn ? "অ্যাকাউন্ট ও পাসওয়ার্ড নির্দেশিকা" : "Account & Password Help"}</h3>
          <button type="button" class="btn btn-outline btn-sm" id="btnCloseRecoveryModal">${bn ? "বন্ধ করুন" : "Close"}</button>
        </div>
        <p>${bn
          ? "• নতুন অ্যাকাউন্ট তৈরি: 'নতুন অ্যাকাউন্ট' ট্যাবে আপনার নাম, দপ্তরের নাম, মোবাইল নম্বর এবং একই পাসওয়ার্ড দুবার দিয়ে রেজিস্টার করুন।"
          : "• New Account: Open Create Account, enter your Full Name, Office Name, Mobile Number, and enter your Password twice."}</p>
        <p>${bn
          ? "• ডুপ্লিকেট নম্বর নীতি: প্রতিটি মোবাইল নম্বর কেবল একটি অ্যাকাউন্টে যুক্ত থাকে।"
          : "• Unique mobile policy: Each mobile number belongs to a single account."}</p>
        <p class="muted">${bn
          ? "• ক্লাউড সিঙ্ক: লগইনের পর ড্যাশবোর্ড থেকে 'Google ক্লাউড সিঙ্ক যুক্ত করুন' ব্যবহার করে সব ডেটা ক্লাউডে ব্যাকআপ রাখতে পারবেন।"
          : "• Cloud Sync: Sign in and link Google from Dashboard anytime to sync local records across devices."}</p>
      </div>
    </div>
  `;
}

function renderPreviewModal() {
  const doc = state.previewDoc;
  if (!doc) return "";
  const versions = Array.isArray(doc.documentVersions) ? doc.documentVersions : [];
  const revisions = Array.isArray(doc.revisionHistory) ? doc.revisionHistory : [];
  return `
    <div class="modal-backdrop" id="modalBackdrop">
      <div class="modal-panel">
        <div class="list-head">
          <h3 style="margin:0;">${esc(doc.title)} (v${esc(doc.versionNumber || 1)})</h3>
          <button type="button" class="btn btn-outline btn-sm" id="btnCloseModal">${state.lang === "bn" ? "বন্ধ করুন" : "Close"}</button>
        </div>
        <p class="muted">${esc(doc.refNumber)} • ${esc(doc.fileType)} • ${formatMb(doc.fileSizeBytes)} MB • ${esc(doc.approvalStatus || "DRAFT")}</p>
        ${doc.contentHash ? `<p style="font-family:monospace;font-size:0.8rem;word-break:break-all;">SHA-256: ${esc(doc.contentHash)}</p>` : ""}
        ${doc.verificationCode ? `<p><span class="badge badge-success">Verification Code: ${esc(doc.verificationCode)}</span></p>` : ""}
        <h4>${state.lang === "bn" ? "সংস্করণ ইতিহাস (Versions)" : "Version History"}</h4>
        ${versions.length === 0 ? `<p class="muted">Initial version</p>` : versions.map((v) => `
          <div class="list-item" style="margin-bottom:6px;">
            <strong>v${esc(v.versionNumber)} • ${esc(v.title)}</strong>
            <div class="muted">${esc(v.editedAtLabel)} • ${esc(v.revisionReason)}</div>
          </div>`).join("")}
        <h4>${state.lang === "bn" ? "সংশোধন লগ (Revision Log)" : "Revision Trail"}</h4>
        <ul>${revisions.map((r) => `<li class="muted">${esc(r)}</li>`).join("")}</ul>
      </div>
    </div>
  `;
}

function renderQuota() {
  if (!lazyModules.admin) {
    ensureLazyModule("admin").then(() => render());
    return renderLazyLoadingCard(state.lang === "bn");
  }
  return lazyModules.admin.renderQuotaView({ state });
}

function renderNotifications() {
  if (!lazyModules.notifications) {
    ensureLazyModule("notifications").then(() => render());
    return renderLazyLoadingCard(state.lang === "bn");
  }
  return lazyModules.notifications.renderNotificationCenterView({ state });
}

function renderAdminConsole() {
  if (!lazyModules.admin) {
    ensureLazyModule("admin").then(() => render());
    return renderLazyLoadingCard(state.lang === "bn");
  }
  return lazyModules.admin.renderAdminConsoleView({ state });
}

function renderQrScannerPage() {
  if (!lazyModules.qrScanner) {
    ensureLazyModule("qrScanner").then(() => render());
    return `<section class="card"><p class="muted">${state.lang === "bn" ? "QR স্ক্যানার লোড হচ্ছে..." : "Loading QR Scanner..."}</p></section>`;
  }
  return lazyModules.qrScanner.renderQrScannerView({ state });
}

function render() {
  applyTheme();
  const root = document.getElementById("app");
  if (!root) return;

  let mainBody = "";
  if (!state.user) {
    mainBody = renderAuthGate();
  } else if (state.tab === "documents") {
    mainBody = renderDocuments();
  } else if (state.tab === "library") {
    mainBody = renderLibraryInventory();
  } else if (state.tab === "search") {
    mainBody = renderSearch();
  } else if (state.tab === "notebook") {
    mainBody = renderNotebook();
  } else if (state.tab === "reports") {
    mainBody = renderReports();
  } else if (state.tab === "ai_assistant") {
    mainBody = renderSmartAiAssistant();
  } else if (state.tab === "certificates") {
    mainBody = renderCertificateCenter();
  } else if (state.tab === "notifications") {
    mainBody = renderNotifications();
  } else if (state.tab === "backup") {
    mainBody = renderBackupCenter();
  } else if (state.tab === "admin") {
    mainBody = renderAdminConsole();
  } else if (state.tab === "qr_scanner") {
    mainBody = renderQrScannerPage();
  } else if (state.tab === "quota") {
    mainBody = renderQuota();
  } else {
    mainBody = renderDashboard();
  }

  const unreadNotifCount = (state.data.notifications || []).filter((n) => !n.read).length;

  root.innerHTML = `
    <div class="app-shell">
      <aside class="sidebar">
        <div class="brand" style="margin-bottom:14px;">
          <img src="/icons/icon-192.png" alt="E-Register" />
          <div>
            <div class="brand-title">${esc(t("appTitle"))}</div>
            <div class="brand-sub">${esc(t("appSub"))}</div>
          </div>
        </div>
        ${renderNavButtons(false)}
        <div style="margin-top:auto;font-size:0.78rem;" class="muted">
          <button type="button" class="btn btn-outline btn-sm" id="btnSidebarVersion" style="width:100%;">v${APP_VERSION} (Build ${BUILD_NUMBER})</button>
        </div>
      </aside>

      <div class="main-area">
        <header class="topbar">
          <div class="brand">
            <img src="/icons/icon-192.png" alt="Logo" />
            <div>
              <div class="brand-title">${esc(t("appTitle"))}</div>
              <div class="brand-sub">${state.user ? esc(state.user.email || state.profile?.phoneMasked || state.user.uid) : esc(t("appSub"))}</div>
            </div>
          </div>
          <div class="topbar-actions">
            <span class="status-pill ${state.online ? "online" : "offline"}">${state.online ? esc(t("online")) : esc(t("offline"))}</span>
            ${state.user ? `
              <button type="button" class="btn btn-outline btn-sm notif-bell-btn" id="btnOpenNotifications" aria-label="Notifications">
                ${state.lang === "bn" ? "বিজ্ঞপ্তি" : "Alerts"}
                ${unreadNotifCount > 0 ? `<span class="notif-count-badge">${unreadNotifCount}</span>` : ""}
              </button>
            ` : ""}
            ${state.deferredInstallPrompt ? `<button type="button" class="btn btn-gold btn-sm" id="btnInstallPwa">${esc(t("installPwa"))}</button>` : ""}
            <button type="button" class="btn btn-outline btn-sm" id="btnToggleLang">${state.lang === "bn" ? "EN" : "বাংলা"}</button>
            <button type="button" class="btn btn-outline btn-sm" id="btnToggleTheme">${state.theme === "LIGHT" ? "Dark" : "Light"}</button>
            ${state.user ? `<button type="button" class="btn btn-outline btn-sm" id="btnSignOut">${esc(t("signOut"))}</button>` : ""}
          </div>
        </header>

        <main class="content">
          ${state.swWaitingWorker ? `
            <div class="banner">
              <span>${esc(t("updateReady"))}</span>
              <button type="button" class="btn btn-primary btn-sm" id="btnApplySwUpdate">${state.lang === "bn" ? "আপডেট" : "Reload"}</button>
            </div>` : ""}
          ${state.bannerMessage ? `
            <div class="banner ${state.bannerType === "warn" ? "warn" : ""}">
              <span>${esc(state.bannerMessage)}</span>
              <button type="button" class="btn btn-outline btn-sm" id="btnClearBanner">✕</button>
            </div>` : ""}
          ${mainBody}
        </main>
      </div>
    </div>

    <nav class="mobile-nav">${renderNavButtons(true)}</nav>
    ${renderPreviewModal()}
    ${renderCredentialModal()}
    ${renderRecoveryModal()}
    ${renderBackupRestoreModal()}
    ${renderChangelogModal()}
  `;

  bindEvents();
}

function bindEvents() {
  document.querySelectorAll("[data-nav]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const target = btn.getAttribute("data-nav");
      if (state.tab === "qr_scanner" && target !== "qr_scanner") {
        stopWebQrCamera();
      }
      state.tab = target;
      render();
    });
  });

  document.getElementById("btnOpenNotifications")?.addEventListener("click", () => {
    state.tab = "notifications";
    render();
  });

  document.querySelectorAll("[data-notif-cat]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.notifUi.categoryFilter = btn.getAttribute("data-notif-cat") || "ALL";
      render();
    });
  });

  document.getElementById("btnNotifUnreadToggle")?.addEventListener("click", () => {
    state.notifUi.unreadOnly = !state.notifUi.unreadOnly;
    render();
  });

  document.querySelectorAll("[data-notif-read]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      if (!state.user) return;
      const id = btn.getAttribute("data-notif-read");
      if (!id) return;
      if (isLocalMode()) {
        state.data.notifications = (state.data.notifications || []).map((n) => n.id === id ? { ...n, read: true } : n);
        persistLocalWorkspace(state.user.uid);
        render();
        return;
      }
      await markNotificationReadWeb(state.user.uid, id);
    });
  });

  document.getElementById("btnMarkAllNotifRead")?.addEventListener("click", async () => {
    if (!state.user) return;
    const unreadIds = (state.data.notifications || []).filter((n) => !n.read).map((n) => n.id);
    if (unreadIds.length === 0) return;
    if (isLocalMode()) {
      state.data.notifications = (state.data.notifications || []).map((n) => ({ ...n, read: true }));
      persistLocalWorkspace(state.user.uid);
      render();
      return;
    }
    await markAllNotificationsReadWeb(state.user.uid, unreadIds);
    showBanner(state.lang === "bn" ? "সকল বিজ্ঞপ্তি পঠিত হিসেবে চিহ্নিত হয়েছে।" : "All notifications marked read.");
  });

  document.getElementById("notifPrefsForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!state.user) return;
    const prefs = {
      ...DEFAULT_NOTIFICATION_PREFS,
      role: state.profile?.role || "ADMIN",
      notifyTasks: Boolean(document.getElementById("prefNotifyTasks")?.checked),
      notifyDeadlines: Boolean(document.getElementById("prefNotifyDeadlines")?.checked),
      notifyWorkflow: Boolean(document.getElementById("prefNotifyWorkflow")?.checked),
      notifyCertificates: Boolean(document.getElementById("prefNotifyCertificates")?.checked),
      notifyBackup: Boolean(document.getElementById("prefNotifyBackup")?.checked),
      notifySync: Boolean(document.getElementById("prefNotifySync")?.checked),
      notifyDocs: Boolean(document.getElementById("prefNotifyDocs")?.checked),
      notifyMaintenance: Boolean(document.getElementById("prefNotifyMaintenance")?.checked)
    };
    if (isLocalMode()) {
      state.profile = { ...state.profile, ...prefs };
      persistLocalWorkspace(state.user.uid);
    } else {
      const saved = await updateProfileSettingsWeb(state.user.uid, prefs, state.profile?.role || "ADMIN", state.user.email || "");
      state.profile = { ...state.profile, ...saved };
    }
    showBanner(state.lang === "bn" ? "বিজ্ঞপ্তি পছন্দসমূহ সংরক্ষিত হয়েছে।" : "Notification preferences saved.");
  });

  document.getElementById("btnToggleLang")?.addEventListener("click", () => {
    state.lang = state.lang === "bn" ? "en" : "bn";
    localStorage.setItem("ics_lang", state.lang);
    render();
  });

  document.getElementById("btnToggleTheme")?.addEventListener("click", () => {
    state.theme = state.theme === "LIGHT" ? "DARK" : "LIGHT";
    localStorage.setItem("ics_theme", state.theme);
    render();
  });

  document.getElementById("btnClearBanner")?.addEventListener("click", () => {
    state.bannerMessage = "";
    render();
  });

  document.getElementById("btnApplySwUpdate")?.addEventListener("click", () => {
    state.swWaitingWorker?.postMessage({ type: "SKIP_WAITING" });
    window.location.reload();
  });

  document.getElementById("btnInstallPwa")?.addEventListener("click", async () => {
    if (!state.deferredInstallPrompt) return;
    state.deferredInstallPrompt.prompt();
    await state.deferredInstallPrompt.userChoice;
    state.deferredInstallPrompt = null;
    render();
  });

  document.getElementById("btnAuthToggleLang")?.addEventListener("click", () => {
    state.lang = state.lang === "bn" ? "en" : "bn";
    localStorage.setItem("ics_lang", state.lang);
    render();
  });

  document.querySelectorAll("[data-auth-tab]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.authUi.tab = btn.getAttribute("data-auth-tab") || "login";
      state.authUi.error = "";
      render();
    });
  });

  document.getElementById("signupFullName")?.addEventListener("input", (e) => {
    state.authUi.fullName = e.target.value;
  });
  document.getElementById("signupWorkspace")?.addEventListener("input", (e) => {
    state.authUi.workspaceName = e.target.value;
  });
  document.getElementById("signupRole")?.addEventListener("change", (e) => {
    state.authUi.role = e.target.value;
  });
  document.getElementById("authCountryCode")?.addEventListener("change", (e) => {
    state.authUi.dialCode = e.target.value;
    render();
  });

  document.getElementById("authPhoneInput")?.addEventListener("input", (e) => {
    state.authUi.phoneInput = e.target.value;
    const prevEl = document.getElementById("authPhonePreview");
    if (prevEl) {
      const p = normalizeAndValidatePhone(e.target.value, state.authUi.dialCode);
      const bn = state.lang === "bn";
      prevEl.textContent = e.target.value.trim()
        ? (p.valid ? `${bn ? "স্বাভাবিকীকৃত:" : "Normalized:"} ${p.e164} (${p.masked})` : (bn ? p.errorBn : p.errorEn))
        : "";
    }
  });

  const updateMatchHint = () => {
    const el = document.getElementById("authPwMatchHint");
    if (!el) return;
    const bn = state.lang === "bn";
    if (!state.authUi.confirmPassword) {
      el.textContent = "";
      return;
    }
    if (state.authUi.password !== state.authUi.confirmPassword) {
      el.style.color = "var(--danger)";
      el.textContent = bn ? "দুইবার দেওয়া পাসওয়ার্ড মেলেনি" : "Passwords do not match";
    } else if (state.authUi.password.length < MIN_PASSWORD_LENGTH) {
      el.style.color = "var(--danger)";
      el.textContent = bn ? `পাসওয়ার্ড কমপক্ষে ${MIN_PASSWORD_LENGTH} অক্ষরের হতে হবে` : `Password must be at least ${MIN_PASSWORD_LENGTH} characters`;
    } else {
      el.style.color = "var(--primary)";
      el.textContent = bn ? "দুইবারের পাসওয়ার্ড মিলেছে" : "Passwords match";
    }
  };

  document.getElementById("authPasswordInput")?.addEventListener("input", (e) => {
    state.authUi.password = e.target.value;
    updateMatchHint();
  });
  document.getElementById("authConfirmPasswordInput")?.addEventListener("input", (e) => {
    state.authUi.confirmPassword = e.target.value;
    updateMatchHint();
  });
  document.getElementById("btnToggleAuthPw")?.addEventListener("click", () => {
    state.authUi.showPassword = !state.authUi.showPassword;
    render();
  });
  document.getElementById("btnToggleAuthConfirmPw")?.addEventListener("click", () => {
    state.authUi.showConfirmPassword = !state.authUi.showConfirmPassword;
    render();
  });

  document.getElementById("phonePasswordForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const bn = state.lang === "bn";
    const isSignup = state.authUi.tab === "signup";
    state.authUi.loading = true;
    state.authUi.error = "";
    render();
    try {
      const res = isSignup
        ? await localVault.registerAccount({
            fullName: state.authUi.fullName,
            workspaceName: state.authUi.workspaceName,
            role: state.authUi.role,
            rawPhone: state.authUi.phoneInput,
            dialCode: state.authUi.dialCode,
            password: state.authUi.password,
            confirmPassword: state.authUi.confirmPassword
          })
        : await localVault.authenticateAccount({
            rawPhone: state.authUi.phoneInput,
            dialCode: state.authUi.dialCode,
            password: state.authUi.password
          });
      if (!res.ok) {
        state.authUi.error = bn ? res.errorBn : res.errorEn;
      } else {
        activateLocalAccountSession(res.account);
        state.authUi.password = "";
        state.authUi.confirmPassword = "";
        showBanner(
          isSignup
            ? (bn ? `স্বাগতম ${res.account.displayName}! অ্যাকাউন্ট তৈরি ও লগইন সম্পন্ন হয়েছে।` : `Welcome ${res.account.displayName}! Account created.`)
            : (bn ? `স্বাগতম ${res.account.displayName}! লগইন সম্পন্ন হয়েছে।` : `Welcome back, ${res.account.displayName}!`)
        );
      }
    } catch (err) {
      state.authUi.error = err?.message || (bn ? "লগইন প্রক্রিয়ায় ত্রুটি হয়েছে।" : "Authentication error.");
    } finally {
      state.authUi.loading = false;
      render();
    }
  });

  document.getElementById("btnOpenRecoveryModal")?.addEventListener("click", () => {
    state.authUi.showRecovery = true;
    render();
  });
  document.getElementById("btnCloseRecoveryModal")?.addEventListener("click", () => {
    state.authUi.showRecovery = false;
    render();
  });

  const openCredModal = (mode) => {
    state.credentialModal = {
      mode,
      dialCode: "+880",
      phoneInput: "",
      currentPassword: "",
      newPassword: "",
      confirmPassword: "",
      loading: false,
      error: ""
    };
    render();
  };
  document.getElementById("btnOpenChangePassword")?.addEventListener("click", () => openCredModal("change_password"));
  document.getElementById("btnOpenUpdatePhone")?.addEventListener("click", () => openCredModal("update_phone"));
  document.getElementById("btnOpenLinkMobilePw")?.addEventListener("click", () => openCredModal("link_mobile_pw"));
  document.getElementById("btnCloseCredModal")?.addEventListener("click", () => {
    state.credentialModal.mode = "";
    render();
  });

  document.getElementById("credCountryCode")?.addEventListener("change", (e) => {
    state.credentialModal.dialCode = e.target.value;
    render();
  });
  document.getElementById("credPhoneInput")?.addEventListener("input", (e) => {
    state.credentialModal.phoneInput = e.target.value;
    const prevEl = document.getElementById("credPhonePreview");
    if (prevEl) {
      const p = normalizeAndValidatePhone(e.target.value, state.credentialModal.dialCode);
      const bn = state.lang === "bn";
      prevEl.textContent = e.target.value.trim()
        ? (p.valid ? `${p.e164} (${p.masked})` : (bn ? p.errorBn : p.errorEn))
        : "";
    }
  });
  document.getElementById("credCurrentPw")?.addEventListener("input", (e) => {
    state.credentialModal.currentPassword = e.target.value;
  });
  document.getElementById("credNewPw")?.addEventListener("input", (e) => {
    state.credentialModal.newPassword = e.target.value;
  });
  document.getElementById("credConfirmPw")?.addEventListener("input", (e) => {
    state.credentialModal.confirmPassword = e.target.value;
  });

  document.getElementById("credentialModalForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!state.user) return;
    const bn = state.lang === "bn";
    const m = state.credentialModal;
    m.loading = true;
    m.error = "";
    render();
    try {
      if (m.mode === "change_password") {
        const vaultAcc = isLocalMode()
          ? localVault.findByUid(state.user.uid)
          : localVault.listAccounts().find((a) => a.linkedGoogleUid === state.user.uid || a.uid === state.user.uid);
        const res = await localVault.changeAccountPassword(vaultAcc?.uid || state.user.uid, {
          currentPassword: m.currentPassword,
          newPassword: m.newPassword,
          confirmPassword: m.confirmPassword
        });
        if (!res.ok) {
          m.error = bn ? res.errorBn : res.errorEn;
        } else {
          m.mode = "";
          showBanner(bn ? "পাসওয়ার্ড সফলভাবে পরিবর্তন হয়েছে।" : "Password changed successfully.");
        }
      } else if (m.mode === "update_phone") {
        const vaultAcc = isLocalMode()
          ? localVault.findByUid(state.user.uid)
          : localVault.listAccounts().find((a) => a.linkedGoogleUid === state.user.uid || a.uid === state.user.uid);
        const res = await localVault.updateAccountPhone(vaultAcc?.uid || state.user.uid, {
          rawPhone: m.phoneInput,
          dialCode: m.dialCode,
          currentPassword: m.currentPassword
        });
        if (!res.ok) {
          m.error = bn ? res.errorBn : res.errorEn;
        } else {
          const prevPhoneHash = state.profile?.phoneHash || null;
          state.profile = { ...state.profile, phoneMasked: res.account.phoneMasked, phoneHash: res.account.phoneHash, phoneVerified: true };
          if (isLocalMode()) {
            persistLocalWorkspace(state.user.uid);
          } else {
            const norm = normalizeAndValidatePhone(m.phoneInput, m.dialCode);
            if (norm.valid) {
              await updateMobileMetadataWeb(state.user.uid, norm.e164, m.dialCode, "PHONE_UPDATE", prevPhoneHash);
            }
          }
          m.mode = "";
          showBanner(bn ? `মোবাইল নম্বর আপডেট হয়েছে: ${res.account.phoneMasked}` : `Mobile updated: ${res.account.phoneMasked}`);
        }
      } else if (m.mode === "link_mobile_pw") {
        const res = await localVault.linkMobilePasswordForGoogleUser({
          googleUid: state.user.uid,
          fullName: state.profile?.displayName || state.user.displayName || "Admin User",
          workspaceName: state.profile?.workspaceName || "Central Register",
          role: state.profile?.role || "ADMIN",
          rawPhone: m.phoneInput,
          dialCode: m.dialCode,
          password: m.newPassword,
          confirmPassword: m.confirmPassword
        });
        if (!res.ok) {
          m.error = bn ? res.errorBn : res.errorEn;
        } else {
          const norm = normalizeAndValidatePhone(m.phoneInput, m.dialCode);
          if (norm.valid && !isLocalMode()) {
            await updateMobileMetadataWeb(state.user.uid, norm.e164, m.dialCode, "PHONE_LINK", state.profile?.phoneHash || null).catch(() => {});
          }
          state.profile = { ...state.profile, phoneMasked: res.account.phoneMasked, phoneHash: res.account.phoneHash, phoneVerified: true };
          m.mode = "";
          showBanner(bn ? `মোবাইল (${res.account.phoneMasked}) + পাসওয়ার্ড যুক্ত হয়েছে।` : `Mobile (${res.account.phoneMasked}) + password set.`);
        }
      }
    } catch (err) {
      m.error = mapWebPhoneAuthError(err, state.lang);
    } finally {
      m.loading = false;
      render();
    }
  });

  document.getElementById("btnConnectGoogleSyncWeb")?.addEventListener("click", async () => {
    if (!state.user || !isLocalMode()) return;
    try {
      state.pendingMigrateLocalUid = state.user.uid;
      await signInWithGoogleWeb();
    } catch (err) {
      state.pendingMigrateLocalUid = "";
      showBanner(err.message || "Google sign-in failed", "warn");
    }
  });

  document.getElementById("btnExportAccountDataWeb")?.addEventListener("click", async () => {
    if (!state.user) return;
    try {
      const signed = await buildSignedBackupJson(state.data, state.user.uid, state.profile);
      const blob = new Blob([signed.jsonText], { type: "application/json" });
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = `e-register-account-export-${new Date().toISOString().slice(0, 10)}.json`;
      a.click();
      URL.revokeObjectURL(url);
      showBanner(state.lang === "bn" ? "স্যানিটাইজড অ্যাকাউন্ট ডেটা এক্সপোর্ট সম্পন্ন হয়েছে।" : "Sanitized account data exported cleanly.");
    } catch (err) {
      showBanner(redactSensitiveText(err?.message || "Export failed"), "warn");
    }
  });

  document.getElementById("btnDeleteAccountWeb")?.addEventListener("click", async () => {
    if (!state.user) return;
    const bn = state.lang === "bn";
    const confirmed = window.confirm(
      bn
        ? "আপনি কি স্থায়ীভাবে আপনার অ্যাকাউন্ট ও মুছে ফেলাযোগ্য সকল ডেটা মুছে ফেলতে চান? এই কাজটি আর ফিরিয়ে আনা যাবে না।"
        : "Permanently delete your account and deletable workspace data? This action cannot be undone."
    );
    if (!confirmed) return;
    try {
      const uid = state.user.uid;
      if (isLocalMode()) {
        localVault.deleteAccount(uid);
        localStorage.removeItem(`${LOCAL_WORKSPACE_PREFIX}${uid}`);
        localStorage.removeItem(LOCAL_SESSION_UID_KEY);
      } else {
        await deleteAccountDataWeb(uid);
        localVault.deleteAccount(uid);
        localStorage.removeItem(`${LOCAL_WORKSPACE_PREFIX}${uid}`);
        if (unsubFirestore) {
          unsubFirestore();
          unsubFirestore = null;
        }
      }
      state.user = null;
      state.profile = null;
      state.data = emptyWorkspaceCollections();
      showBanner(bn ? "অ্যাকাউন্ট ও ডেটা স্থায়ীভাবে মুছে ফেলা হয়েছে।" : "Account and workspace data permanently deleted.");
    } catch (err) {
      showBanner(mapWebPhoneAuthError(err, state.lang), "warn");
    }
  });

  document.getElementById("btnGoogleSignIn")?.addEventListener("click", async () => {
    try {
      await signInWithGoogleWeb();
    } catch (err) {
      showBanner(err.message || "Sign-in failed", "warn");
    }
  });

  document.getElementById("btnSignOut")?.addEventListener("click", async () => {
    const wasLocal = isLocalMode();
    localStorage.removeItem(LOCAL_SESSION_UID_KEY);
    if (!wasLocal) {
      await signOutWeb();
    }
    if (unsubFirestore) {
      unsubFirestore();
      unsubFirestore = null;
    }
    state.user = null;
    state.profile = null;
    state.data = emptyWorkspaceCollections();
    showBanner(state.lang === "bn" ? "সাইন আউট সম্পন্ন।" : "Signed out.");
  });

  document.getElementById("workspaceSelect")?.addEventListener("change", (e) => {
    state.activeWorkspaceId = e.target.value;
    render();
  });

  document.getElementById("btnCreateSampleWs")?.addEventListener("click", async () => {
    const name = window.prompt(state.lang === "bn" ? "নতুন ওয়ার্কস্পেসের নাম লিখুন:" : "Enter new workspace name:");
    if (!name || !state.user) return;
    const ws = {
      id: `ws_${Date.now()}`,
      name,
      code: `WS-${Date.now().toString().slice(-4)}`,
      level: "THANA",
      active: true,
      archived: false
    };
    if (isLocalMode()) {
      state.data.workspaces = [ws, ...state.data.workspaces];
      appendLocalAuditLog(state.user.uid, { action: "WORKSPACE_ADD", module: "WORKSPACES", targetRef: ws.code, summary: `Created workspace ${ws.name}` });
      persistLocalWorkspace(state.user.uid);
    } else {
      await saveWorkspaceWeb(state.user.uid, ws);
    }
    showBanner(state.lang === "bn" ? "নতুন ওয়ার্কস্পেস সংরক্ষিত হয়েছে।" : "Workspace created.");
  });

  document.getElementById("btnManualSync")?.addEventListener("click", handleSyncQueue);

  document.querySelectorAll("[data-resolve-id]").forEach((btn) => {
    btn.addEventListener("click", () => {
      resolveConflict(btn.getAttribute("data-resolve-id"), btn.getAttribute("data-strategy"));
    });
  });

  document.querySelectorAll("[data-doc-cat]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.docCategoryFilter = btn.getAttribute("data-doc-cat");
      render();
    });
  });

  document.getElementById("btnLoadMoreDocs")?.addEventListener("click", async () => {
    state.docVisibleLimit += 25;
    if (!isLocalMode() && state.user) {
      await loadMoreCollectionWeb(state.user.uid, "documents", state.docVisibleLimit + 25)
        .then((rows) => { state.data.documents = rows; })
        .catch(() => {});
    }
    render();
  });

  document.getElementById("btnLoadMoreNotes")?.addEventListener("click", async () => {
    state.noteVisibleLimit += 25;
    if (!isLocalMode() && state.user) {
      await loadMoreCollectionWeb(state.user.uid, "notes", state.noteVisibleLimit + 25)
        .then((rows) => { state.data.notes = rows; })
        .catch(() => {});
    }
    render();
  });

  document.getElementById("docUploadForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!canEditRecords()) {
      showBanner(state.lang === "bn" ? "আপনার ভূমিকা নথি যোগ করার অনুমতি দেয় না।" : "Your role cannot upload documents.", "warn");
      return;
    }
    const title = document.getElementById("docTitle").value.trim();
    const category = document.getElementById("docCategory").value;
    const refNumber = document.getElementById("docRef").value.trim() || `DOC-${Date.now().toString().slice(-5)}`;
    const description = document.getElementById("docDesc").value.trim();
    const fileInput = document.getElementById("docFile");
    const file = fileInput.files?.[0];

    let fileType = "PDF";
    let fileSizeBytes = 0;
    let compressedSizeBytes = 0;
    let contentHash = "";

    if (file) {
      const check = validateArchiveFile({ name: file.name, sizeBytes: file.size, mimeType: file.type || "" });
      if (!check.ok) {
        showBanner(state.lang === "bn" ? check.reasonBn : check.reasonEn, "warn");
        return;
      }
      fileType = check.extension.toUpperCase();
      const opt = await compressImageBufferOrFile(file);
      fileSizeBytes = opt.originalBytes;
      compressedSizeBytes = opt.compressedBytes;
      contentHash = await computeSha256Hex(opt.buffer);
    } else {
      contentHash = await computeSha256Hex(`${title}:${refNumber}:${description}`);
    }

    const payload = {
      id: `doc_${Date.now()}`,
      title,
      category,
      refNumber,
      description,
      fileType,
      fileSizeBytes,
      compressedSizeBytes,
      contentHash,
      workspaceId: state.activeWorkspaceId || state.data.workspaces[0]?.id || "",
      languageCode: state.lang
    };

    if (isLocalMode()) {
      const localDoc = {
        ...payload,
        uploadDate: new Date().toISOString().slice(0, 10),
        approvalStatus: "DRAFT",
        versionNumber: 1,
        revisionHistory: [`${new Date().toISOString().slice(0, 19).replace("T", " ")} • v1: Created locally`],
        documentVersions: [],
        archived: false
      };
      state.data.documents = [localDoc, ...state.data.documents];
      appendLocalAuditLog(state.user.uid, { action: "DOC_UPLOAD", module: "DOCUMENT_CENTER", targetRef: localDoc.refNumber, summary: `Added ${localDoc.title} (v1)` });
      persistLocalWorkspace(state.user.uid);
      showBanner(state.lang === "bn" ? "ডকুমেন্ট লোকাল ওয়ার্কস্পেসে সংরক্ষিত হয়েছে।" : "Document saved locally.");
      return;
    }

    if (!state.online) {
      offlineQueue.enqueue({ collection: "documents", docId: payload.id, title, payload, baseUpdatedAtMillis: 0 });
      showBanner(state.lang === "bn" ? "অফলাইন কিউতে সংরক্ষিত হয়েছে।" : "Saved to offline queue.");
      return;
    }

    await saveDocumentWeb(state.user.uid, payload, "Web PWA Upload", state.user.email || "");
    showBanner(state.lang === "bn" ? "ডকুমেন্ট ক্লাউডে সংরক্ষিত হয়েছে।" : "Document saved to Firestore.");
  });

  document.querySelectorAll("[data-doc-preview]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const id = btn.getAttribute("data-doc-preview");
      state.previewDoc = state.data.documents.find((d) => d.id === id) || null;
      render();
    });
  });

  document.getElementById("btnCloseModal")?.addEventListener("click", () => {
    state.previewDoc = null;
    render();
  });

  document.querySelectorAll("[data-doc-rename]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const id = btn.getAttribute("data-doc-rename");
      const doc = state.data.documents.find((d) => d.id === id);
      if (!doc) return;
      const newTitle = window.prompt(state.lang === "bn" ? "নতুন শিরোনাম লিখুন:" : "Enter new title:", doc.title);
      if (!newTitle) return;
      const note = window.prompt(
        state.lang === "bn" ? "সংশোধনের কারণ লিখুন (আর্থিক/অনুমোদিত নথিতে বাধ্যতামূলক):" : "Revision reason (required for Financial/Approved):",
        "Renamed from Web PWA"
      ) || "";
      try {
        if (isLocalMode()) {
          if (requiresCorrectionReason(doc, note)) {
            throw new Error("A mandatory revision/correction note is required before modifying Financial or Approved documents.");
          }
          const nextV = Number(doc.versionNumber || 1) + 1;
          state.data.documents = state.data.documents.map((d) => d.id === id ? { ...d, title: newTitle, versionNumber: nextV } : d);
          appendLocalAuditLog(state.user.uid, { action: "DOC_UPDATE", module: "DOCUMENT_CENTER", targetRef: doc.refNumber, summary: `Updated ${newTitle} (v${nextV})` });
          persistLocalWorkspace(state.user.uid);
        } else {
          await saveDocumentWeb(state.user.uid, { ...doc, title: newTitle }, note, state.user.email || "");
        }
        showBanner(state.lang === "bn" ? "নথি হালনাগাদ হয়েছে।" : "Document updated.");
      } catch (err) {
        showBanner(err.message, "warn");
      }
    });
  });

  document.querySelectorAll("[data-doc-approve]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const id = btn.getAttribute("data-doc-approve");
      const doc = state.data.documents.find((d) => d.id === id);
      if (!doc) return;
      if (isLocalMode()) {
        const code = doc.verificationCode && doc.verificationCode.length >= 8 ? doc.verificationCode : generateVerificationCode();
        state.data.documents = state.data.documents.map((d) => d.id === id ? { ...d, approvalStatus: "APPROVED", verificationCode: code, approvedAtLabel: new Date().toISOString().slice(0, 10) } : d);
        appendLocalAuditLog(state.user.uid, { action: "DOC_QR_APPROVE", module: "VERIFICATION", targetRef: code, summary: `Approved ${doc.title}` });
        persistLocalWorkspace(state.user.uid);
        showBanner(state.lang === "bn" ? `অনুমোদিত! ভেরিফিকেশন কোড: ${code}` : `Approved! Code: ${code}`);
        return;
      }
      const code = await approveAndVerifyDocumentWeb(state.user.uid, doc, state.user.email || "");
      showBanner(state.lang === "bn" ? `অনুমোদিত! ভেরিফিকেশন কোড: ${code}` : `Approved! Code: ${code}`);
    });
  });

  document.querySelectorAll("[data-doc-revoke]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const id = btn.getAttribute("data-doc-revoke");
      const doc = state.data.documents.find((d) => d.id === id);
      if (!doc) return;
      if (isLocalMode()) {
        state.data.documents = state.data.documents.map((d) => d.id === id ? { ...d, approvalStatus: "DRAFT" } : d);
        persistLocalWorkspace(state.user.uid);
        showBanner(state.lang === "bn" ? "যাচাইকরণ কোড বাতিল করা হয়েছে।" : "Verification revoked.");
        return;
      }
      await revokeVerificationWeb(state.user.uid, doc, state.user.email || "");
      showBanner(state.lang === "bn" ? "যাচাইকরণ কোড বাতিল করা হয়েছে।" : "Verification revoked.");
    });
  });

  document.querySelectorAll("[data-doc-archive]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const id = btn.getAttribute("data-doc-archive");
      const doc = state.data.documents.find((d) => d.id === id);
      if (!doc) return;
      try {
        if (isLocalMode()) {
          state.data.documents = state.data.documents.map((d) => d.id === id ? { ...d, archived: !d.archived } : d);
          persistLocalWorkspace(state.user.uid);
          render();
          return;
        }
        await saveDocumentWeb(state.user.uid, { ...doc, archived: !doc.archived }, doc.archived ? "Restored from archive" : "Archived via Web", state.user.email || "");
      } catch (err) {
        showBanner(err.message, "warn");
      }
    });
  });

  document.querySelectorAll("[data-doc-delete]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const id = btn.getAttribute("data-doc-delete");
      if (!window.confirm(state.lang === "bn" ? "আপনি কি স্থায়ীভাবে এই নথিটি মুছে ফেলতে চান?" : "Permanently delete this document?")) return;
      if (isLocalMode()) {
        state.data.documents = state.data.documents.filter((d) => d.id !== id);
        persistLocalWorkspace(state.user.uid);
      } else {
        await deleteDocumentWeb(state.user.uid, id);
      }
      showBanner(state.lang === "bn" ? "নথি মুছে ফেলা হয়েছে।" : "Document deleted.");
    });
  });

  // Search bindings (debounced keyword filter to minimize DOM churn on large archives)
  let searchDebounceTimer = null;
  const bindFilter = (id, key, debounceMs = 0) => {
    document.getElementById(id)?.addEventListener("input", (e) => {
      state.searchFilters[key] = e.target.value;
      if (debounceMs > 0) {
        clearTimeout(searchDebounceTimer);
        searchDebounceTimer = setTimeout(updateSearchResultsDom, debounceMs);
      } else {
        updateSearchResultsDom();
      }
    });
  };
  bindFilter("srQuery", "query", 220);
  bindFilter("srCategory", "category");
  bindFilter("srYear", "year", 180);
  bindFilter("srMonth", "month", 180);
  bindFilter("srDate", "date");
  bindFilter("srStatus", "approvalStatus");

  document.getElementById("btnGoogleWebSearch")?.addEventListener("click", () => {
    const q = document.getElementById("googleWebQuery")?.value || state.searchFilters.query;
    openGoogleWebSearchUrl(q);
  });

  document.getElementById("googleWebQuery")?.addEventListener("keydown", (e) => {
    if (e.key === "Enter") {
      e.preventDefault();
      openGoogleWebSearchUrl(e.target.value);
    }
  });

  document.querySelectorAll("[data-google-preset]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const q = btn.getAttribute("data-google-preset") || "";
      const input = document.getElementById("googleWebQuery");
      if (input) input.value = q;
      openGoogleWebSearchUrl(q);
    });
  });

  document.querySelectorAll("[data-suggest]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.searchFilters.query = btn.getAttribute("data-suggest");
      render();
    });
  });

  document.getElementById("btnResetSearch")?.addEventListener("click", () => {
    state.searchFilters = { query: "", date: "", month: "", year: "", category: "", workspaceId: "", language: "", approvalStatus: "" };
    render();
  });

  document.getElementById("noteForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!canEditRecords()) {
      showBanner(state.lang === "bn" ? "নোট সংরক্ষণের অনুমতি নেই।" : "Read-only role cannot create notes.", "warn");
      return;
    }
    const title = document.getElementById("noteTitle").value.trim();
    const templateName = document.getElementById("noteTemplate").value;
    const content = document.getElementById("noteContent").value.trim();
    const note = { id: `note_${Date.now()}`, title, templateName, content, dateLabel: new Date().toISOString().slice(0, 10) };

    if (isLocalMode()) {
      state.data.notes = [note, ...state.data.notes];
      persistLocalWorkspace(state.user.uid);
      showBanner(state.lang === "bn" ? "নোট সংরক্ষিত হয়েছে।" : "Note saved.");
      return;
    }
    if (!state.online) {
      offlineQueue.enqueue({ collection: "notes", docId: note.id, title, payload: note, baseUpdatedAtMillis: 0 });
      showBanner(state.lang === "bn" ? "নোট অফলাইন কিউতে সংরক্ষিত হয়েছে।" : "Note queued offline.");
      return;
    }
    await saveNoteWeb(state.user.uid, note);
    showBanner(state.lang === "bn" ? "নোট সংরক্ষিত হয়েছে।" : "Note saved.");
  });

  document.getElementById("btnPrintSheet")?.addEventListener("click", () => window.print());
  document.getElementById("btnPrintLib")?.addEventListener("click", () => window.print());
  document.getElementById("btnDownloadJson")?.addEventListener("click", () => {
    const cleanPayload = sanitizeBackupPayload(state.data, state.user?.uid || "", state.profile);
    const blob = new Blob([JSON.stringify(cleanPayload, null, 2)], { type: "application/json" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = `e-register-backup-${new Date().toISOString().slice(0, 10)}.json`;
    a.click();
    URL.revokeObjectURL(url);
  });

  bindReportingAndLibraryEvents();
  bindAiAndCertificateEvents();

  // Estimator inputs
  document.getElementById("estWs")?.addEventListener("change", (e) => {
    state.estimator.workspacesCount = Number(e.target.value || 1);
    render();
  });
  document.getElementById("estDocs")?.addEventListener("change", (e) => {
    state.estimator.docsPerMonth = Number(e.target.value || 0);
    render();
  });
  document.getElementById("estSize")?.addEventListener("change", (e) => {
    state.estimator.avgDocSizeKb = Number(e.target.value || 100);
    render();
  });

  // Phase 9 Admin & Analytics bindings
  document.getElementById("anGranularity")?.addEventListener("change", (e) => {
    state.analytics.granularity = e.target.value;
    render();
  });
  document.getElementById("anStart")?.addEventListener("change", (e) => {
    state.analytics.startDate = e.target.value;
    render();
  });
  document.getElementById("anEnd")?.addEventListener("change", (e) => {
    state.analytics.endDate = e.target.value;
    render();
  });
  document.getElementById("btnExportAnalyticsCsv")?.addEventListener("click", () => {
    if (!enforceRateLimit("EXPORT_CSV", 8)) return;
    const summary = computeAggregateAnalytics(state.data, state.analytics);
    const csv = buildAnalyticsCsv(summary);
    const blob = new Blob([csv], { type: "text/csv;charset=utf-8" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = `ics_analytics_${state.analytics.granularity.toLowerCase()}.csv`;
    a.click();
    URL.revokeObjectURL(url);
  });
  document.getElementById("btnExportAnalyticsExcel")?.addEventListener("click", () => {
    if (!enforceRateLimit("EXPORT_EXCEL", 8)) return;
    const summary = computeAggregateAnalytics(state.data, state.analytics);
    const xml = buildExcelXmlSpreadsheet(summary);
    const blob = new Blob([xml], { type: "application/vnd.ms-excel;charset=utf-8" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = `ics_analytics_${state.analytics.granularity.toLowerCase()}.xls`;
    a.click();
    URL.revokeObjectURL(url);
  });
  document.getElementById("btnPrintAdminSummary")?.addEventListener("click", () => window.print());

  document.getElementById("adminAuditSearch")?.addEventListener("input", (e) => {
    state.adminAuditFilter.query = e.target.value;
    render();
  });

  document.getElementById("adminAuditModule")?.addEventListener("change", (e) => {
    state.adminAuditFilter.module = e.target.value || "ALL";
    render();
  });

  document.getElementById("btnClearRuntimeErrors")?.addEventListener("click", () => {
    state.runtimeErrors = [];
    render();
  });

  document.getElementById("btnLockSessionNow")?.addEventListener("click", async () => {
    const wasLocal = isLocalMode();
    localStorage.removeItem(LOCAL_SESSION_UID_KEY);
    localStorage.removeItem(LAST_ACTIVE_MS_KEY);
    if (!wasLocal) {
      await signOutWeb().catch(() => {});
    }
    if (unsubFirestore) {
      unsubFirestore();
      unsubFirestore = null;
    }
    state.user = null;
    state.profile = null;
    state.data = emptyWorkspaceCollections();
    showBanner(state.lang === "bn" ? "সেশন নিরাপদে লক করা হয়েছে।" : "Session locked securely.", "warn");
  });

  document.getElementById("adminConfigForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!state.user || !hasRolePermission(currentRole(), "MANAGE_SETTINGS")) return;
    const prevRole = state.profile?.role || "ADMIN";
    const timeoutInput = Number(document.getElementById("admSessionTimeout")?.value || 60);
    const updates = {
      role: currentRole() === "SUPER_ADMIN" ? document.getElementById("admRole").value : prevRole,
      storageSoftLimitMb: Number(document.getElementById("admSoftCap").value || 250),
      sessionTimeoutMinutes: Math.max(5, Math.min(1440, timeoutInput)),
      autoBackupEnabled: Boolean(document.getElementById("admAutoBackup").checked),
      autoReportReminderEnabled: Boolean(document.getElementById("admAutoReminder").checked),
      notifyMaintenance: Boolean(document.getElementById("admMaintAlerts").checked)
    };
    if (isLocalMode()) {
      state.profile = { ...state.profile, ...updates };
      appendLocalAuditLog(state.user.uid, { action: "SETTINGS_UPDATE", module: "ADMIN_CONSOLE", targetRef: updates.role, summary: `Updated role=${updates.role}, timeout=${updates.sessionTimeoutMinutes}m` });
      persistLocalWorkspace(state.user.uid);
      showBanner(state.lang === "bn" ? "অ্যাডমিন ও অটোমেশন সেটিংস সংরক্ষিত হয়েছে।" : "Admin & automation settings saved.");
      return;
    }
    const saved = await updateProfileSettingsWeb(state.user.uid, updates, prevRole, state.user.email || "");
    state.profile = { ...state.profile, ...saved };
    await logSystemEventWeb(state.user.uid, {
      module: "ADMIN_CONSOLE",
      severity: "INFO",
      message: `Saved RBAC/automation preferences (role=${saved.role}, softLimit=${saved.storageSoftLimitMb}MB, timeout=${saved.sessionTimeoutMinutes}m)`,
      resolved: true
    });
    showBanner(state.lang === "bn" ? "অ্যাডমিন ও অটোমেশন সেটিংস সংরক্ষিত হয়েছে।" : "Admin & automation settings saved.");
  });

  document.getElementById("btnAdminOpenQrScanner")?.addEventListener("click", () => {
    state.tab = "qr_scanner";
    render();
  });

  document.getElementById("btnWebQrBackToAdmin")?.addEventListener("click", () => {
    stopWebQrCamera();
    state.tab = "admin";
    render();
  });

  document.getElementById("webQrManualForm")?.addEventListener("submit", (e) => {
    e.preventDefault();
    const raw = document.getElementById("inputWebQrPayload")?.value || "";
    if (!raw.trim()) {
      showBanner(state.lang === "bn" ? "ডিকোড করার জন্য QR কোড টেক্সট দিন।" : "Enter QR text payload to decode.", "warn");
      return;
    }
    state.qrScannerUi.manualText = raw;
    state.qrScannerUi.result = parseScannedQrPayload(raw);
    state.qrScannerUi.showPassword = false;
    render();
  });

  document.getElementById("inputWebQrImageFile")?.addEventListener("change", async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (typeof window === "undefined" || !("BarcodeDetector" in window)) {
      showBanner(state.lang === "bn" ? "এই ব্রাউজারে ছবি থেকে QR ডিকোড সমর্থিত নয়; Android অ্যাপের ক্যামেরা/গ্যালারি স্ক্যানার ব্যবহার করুন।" : "Browser BarcodeDetector unsupported for image upload; use Android scanner or paste QR text.", "warn");
      return;
    }
    try {
      const detector = new window.BarcodeDetector({ formats: ["qr_code"] });
      const bmp = await createImageBitmap(file);
      const codes = await detector.detect(bmp);
      bmp.close?.();
      if (codes && codes.length > 0 && codes[0].rawValue) {
        state.qrScannerUi.result = parseScannedQrPayload(codes[0].rawValue);
        state.qrScannerUi.showPassword = false;
        showBanner(state.lang === "bn" ? "QR ছবি সফলভাবে ডিকোড হয়েছে!" : "QR image decoded successfully!");
        render();
      } else {
        showBanner(state.lang === "bn" ? "ছবিতে কোনো QR কোড পাওয়া যায়নি।" : "No QR code detected in selected image.", "warn");
      }
    } catch (err) {
      showBanner(err?.message || "Failed to decode QR image", "warn");
    }
  });

  document.getElementById("btnWebQrStartCamera")?.addEventListener("click", async () => {
    if (state.qrScannerUi.cameraActive) {
      stopWebQrCamera();
      render();
      return;
    }
    if (!navigator.mediaDevices?.getUserMedia || !("BarcodeDetector" in window)) {
      showBanner(state.lang === "bn" ? "এই ব্রাউজারে লাইভ QR ক্যামেরা সমর্থিত নয়।" : "Live BarcodeDetector camera unavailable in this browser.", "warn");
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: "environment" } });
      activeWebQrStream = stream;
      state.qrScannerUi.cameraActive = true;
      render();
      const videoEl = document.getElementById("webQrCameraVideo");
      if (videoEl) {
        videoEl.srcObject = stream;
        const detector = new window.BarcodeDetector({ formats: ["qr_code"] });
        const pollFrame = async () => {
          if (!state.qrScannerUi.cameraActive || !activeWebQrStream) return;
          try {
            const codes = await detector.detect(videoEl);
            if (codes && codes.length > 0 && codes[0].rawValue) {
              state.qrScannerUi.result = parseScannedQrPayload(codes[0].rawValue);
              state.qrScannerUi.showPassword = false;
              stopWebQrCamera();
              showBanner(state.lang === "bn" ? "লাইভ QR কোড স্ক্যান সম্পন্ন!" : "Live QR code scanned!");
              render();
              return;
            }
          } catch {
            // frame not ready
          }
          window.requestAnimationFrame(pollFrame);
        };
        window.requestAnimationFrame(pollFrame);
      }
    } catch (err) {
      stopWebQrCamera();
      showBanner(err?.message || "Camera access denied", "warn");
      render();
    }
  });

  document.getElementById("btnWebQrTogglePw")?.addEventListener("click", () => {
    state.qrScannerUi.showPassword = !state.qrScannerUi.showPassword;
    render();
  });

  document.getElementById("btnWebQrCopyPw")?.addEventListener("click", async () => {
    const pw = state.qrScannerUi.result?.wifi?.password;
    if (pw) {
      await navigator.clipboard?.writeText(pw).catch(() => {});
      showBanner(state.lang === "bn" ? "ওয়াইফাই পাসওয়ার্ড কপি হয়েছে।" : "Wi-Fi password copied.");
    }
  });

  document.getElementById("btnWebQrCopySsid")?.addEventListener("click", async () => {
    const ssid = state.qrScannerUi.result?.wifi?.ssid;
    if (ssid) {
      await navigator.clipboard?.writeText(ssid).catch(() => {});
      showBanner(state.lang === "bn" ? "ওয়াইফাই SSID কপি হয়েছে।" : "Wi-Fi SSID copied.");
    }
  });

  document.getElementById("btnWebQrCopyUrl")?.addEventListener("click", async () => {
    const url = state.qrScannerUi.result?.urlDetails?.url;
    if (url) {
      await navigator.clipboard?.writeText(url).catch(() => {});
      showBanner(state.lang === "bn" ? "লিংক কপি হয়েছে।" : "URL copied.");
    }
  });

  document.getElementById("btnWebQrCopyRaw")?.addEventListener("click", async () => {
    const raw = state.qrScannerUi.result?.rawText;
    if (raw) {
      await navigator.clipboard?.writeText(raw).catch(() => {});
      showBanner(state.lang === "bn" ? "তথ্য কপি হয়েছে।" : "QR text copied.");
    }
  });

  document.getElementById("btnWebQrClearResult")?.addEventListener("click", () => {
    state.qrScannerUi.result = null;
    state.qrScannerUi.showPassword = false;
    render();
  });

  document.getElementById("btnRunAutoBackupCheck")?.addEventListener("click", async () => {
    if (!state.user) return;
    const hasVerified = state.data.backupRecords.some((b) => String(b.status || "").toUpperCase() === "VERIFIED" && String(b.checksumSha256 || "").length === 64);
    if (isLocalMode()) {
      const today = new Date().toISOString().slice(0, 10);
      if (deduplicateNotification(state.data.notifications, `automation_backup_check_${today}`, "Automated Backup Check", "AUTOMATION")) {
        state.data.notifications = [
          { id: `notif_${Date.now()}`, title: "Automated Backup Check", body: hasVerified ? "Latest snapshot confirmed." : "Please export a JSON backup snapshot.", category: "AUTOMATION", read: false },
          ...state.data.notifications
        ];
      }
      persistLocalWorkspace(state.user.uid);
      showBanner(state.lang === "bn" ? "স্বয়ংক্রিয় ব্যাকআপ যাচাই সম্পন্ন।" : "Automated backup check logged.");
      return;
    }
    await logSystemEventWeb(state.user.uid, {
      module: "BACKUP_CHECK",
      severity: hasVerified ? "INFO" : "WARN",
      message: hasVerified ? "Verified latest backup SHA-256 checksum." : "No SHA-256 backup record found; export one from Backup Center.",
      resolved: true
    });
    const today = new Date().toISOString().slice(0, 10);
    await addDeduplicatedNotificationWeb(
      state.user.uid,
      {
        title: "Automated Backup Check",
        body: hasVerified ? "Latest snapshot SHA-256 integrity confirmed." : "Please export a verified JSON backup snapshot.",
        category: "AUTOMATION",
        dedupKey: `automation_backup_check_${today}`
      },
      state.data.notifications
    );
    showBanner(state.lang === "bn" ? "স্বয়ংক্রিয় ব্যাকআপ যাচাই সম্পন্ন।" : "Automated backup check logged.");
  });

  document.getElementById("btnRunDeadlineCheck")?.addEventListener("click", async () => {
    if (!state.user) return;
    const today = new Date().toISOString().slice(0, 10);
    if (isLocalMode()) {
      const added = deduplicateNotification(state.data.notifications, `deadline_check_${today}`, "Monthly Reporting Deadline Check", "DEADLINE");
      if (added) {
        state.data.notifications = [
          { id: `notif_${Date.now()}`, title: "Monthly Reporting Deadline Check", body: `Checked ${state.data.workspaces.length} workspace(s) on ${today}.`, category: "DEADLINE", read: false },
          ...state.data.notifications
        ];
        persistLocalWorkspace(state.user.uid);
      }
      showBanner(added ? "Reminder dispatched." : "Duplicate reminder suppressed.");
      return;
    }
    const added = await addDeduplicatedNotificationWeb(
      state.user.uid,
      {
        title: "Monthly Reporting Deadline Check",
        body: `Checked ${state.data.workspaces.length} workspace(s) on ${today}.`,
        category: "DEADLINE",
        dedupKey: `deadline_check_${today}`
      },
      state.data.notifications
    );
    await logSystemEventWeb(state.user.uid, {
      module: "DEADLINE_DISPATCHER",
      severity: "INFO",
      message: added ? "Dispatched deduplicated deadline notification." : "Duplicate unread notification suppressed cleanly.",
      resolved: true
    });
    showBanner(added ? "Reminder dispatched." : "Duplicate reminder suppressed.");
  });

  document.querySelectorAll("[data-retry-log]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      if (!state.user) return;
      const id = btn.getAttribute("data-retry-log");
      const item = state.data.systemLogs.find((l) => l.id === id);
      if (!item) return;
      if (isLocalMode()) {
        state.data.systemLogs = state.data.systemLogs.map((l) => l.id === id ? { ...l, retryCount: Number(l.retryCount || 0) + 1, resolved: true } : l);
        persistLocalWorkspace(state.user.uid);
      } else {
        await retrySystemLogWeb(state.user.uid, item);
      }
      showBanner(state.lang === "bn" ? "সিস্টেম টাস্ক পুনঃচেষ্টা ও সমাধান সম্পন্ন।" : "System log retried and resolved.");
    });
  });

  // Phase 12 & 13 Changelog + Backup & Disaster Recovery Center handlers
  const openChangelog = () => {
    state.showChangelogModal = true;
    render();
  };
  document.getElementById("btnOpenChangelog")?.addEventListener("click", openChangelog);
  document.getElementById("btnSidebarVersion")?.addEventListener("click", openChangelog);
  document.getElementById("btnCloseChangelogModal")?.addEventListener("click", () => {
    state.showChangelogModal = false;
    render();
  });

  const exportSanitizedV3 = async () => {
    if (!state.user) return;
    if (!enforceRateLimit("BACKUP_EXPORT", 5)) return;
    try {
      const signed = await buildSignedBackupJson(state.data, state.user.uid, state.profile);
      const blob = new Blob([signed.jsonText], { type: "application/json" });
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = `e-register-verified-v3-${new Date().toISOString().slice(0, 10)}.json`;
      a.click();
      URL.revokeObjectURL(url);

      state.backupUi.lastBackupAtMillis = Date.now();
      state.backupUi.failureBanner = "";
      localStorage.setItem("ics_bkp_last_ms", String(state.backupUi.lastBackupAtMillis));
      if (isLocalMode()) {
        state.data.backupRecords = [
          {
            id: `bkp_${Date.now()}`,
            backupType: "MANUAL",
            format: "JSON",
            checksumSha256: signed.checksumSha256,
            recordCount: signed.totalRecords,
            sizeBytes: signed.sizeBytes,
            status: "VERIFIED",
            summaryNote: `Sanitized JSON v3 (${signed.totalRecords} records)`,
            createdAtMillis: Date.now()
          },
          ...state.data.backupRecords
        ];
        persistLocalWorkspace(state.user.uid);
      } else {
        await recordBackupArtifactWeb(state.user.uid, {
          backupType: "MANUAL",
          format: "JSON",
          checksumSha256: signed.checksumSha256,
          recordCount: signed.totalRecords,
          sizeBytes: signed.sizeBytes,
          summaryNote: `Sanitized Web JSON v3 (${signed.totalRecords} records)`
        });
      }
      showBanner(state.lang === "bn" ? `স্যানিটাইজড ব্যাকআপ সম্পন্ন (${signed.totalRecords} রেকর্ড)।` : `Verified JSON v3 backup exported (${signed.totalRecords} records).`);
    } catch (err) {
      state.backupUi.failureBanner = err.message || "Backup export failed";
      render();
    }
  };

  document.getElementById("btnExportSanitizedJsonV3")?.addEventListener("click", exportSanitizedV3);
  document.getElementById("btnRetryBackupExport")?.addEventListener("click", exportSanitizedV3);
  document.getElementById("btnDismissBackupFail")?.addEventListener("click", () => {
    state.backupUi.failureBanner = "";
    render();
  });

  document.getElementById("inputVerifyRestoreJson")?.addEventListener("change", async (e) => {
    const file = e.target.files?.[0];
    if (!file || !state.user) return;
    const text = await file.text();
    const verdict = await verifyBackupJsonPayload(text, state.user.uid);
    state.backupUi.restoreVerification = verdict;
    state.backupUi.restoreRawJson = verdict.valid ? text : "";
    if (!verdict.valid) {
      state.backupUi.failureBanner = state.lang === "bn" ? verdict.reasonBn : verdict.reasonEn;
    }
    render();
  });

  document.getElementById("btnCancelRestoreModal")?.addEventListener("click", () => {
    state.backupUi.restoreVerification = null;
    state.backupUi.restoreRawJson = "";
    render();
  });

  document.getElementById("btnConfirmVerifiedRestore")?.addEventListener("click", async () => {
    const v = state.backupUi.restoreVerification;
    if (!v?.valid || !state.user) return;
    try {
      const recovery = await buildSignedBackupJson(state.data, state.user.uid, state.profile);
      let restored = 0;
      if (isLocalMode()) {
        state.data.backupRecords = [
          {
            id: `bkp_rec_${Date.now()}`,
            backupType: "RECOVERY_POINT",
            format: "JSON",
            checksumSha256: recovery.checksumSha256,
            recordCount: recovery.totalRecords,
            sizeBytes: recovery.sizeBytes,
            status: "VERIFIED",
            summaryNote: "Pre-restore automatic safety recovery point",
            createdAtMillis: Date.now()
          },
          ...state.data.backupRecords
        ];
        const mNotes = mergeRestoredRecordsWithoutDuplicates(state.data.notes, v.parsed.notes || [], (x) => `${x.title || ""}|${x.dateLabel || ""}`);
        const mDocs = mergeRestoredRecordsWithoutDuplicates(state.data.documents, v.parsed.documents || [], (x) => `${x.refNumber || ""}|${x.title || ""}`);
        const mWs = mergeRestoredRecordsWithoutDuplicates(state.data.workspaces, v.parsed.admin_workspaces || [], (x) => x.id || x.code);
        const mBooks = mergeRestoredRecordsWithoutDuplicates(state.data.libraryBooks, v.parsed.library_books || [], (x) => `${x.refCode || x.referenceCode || ""}|${x.title || ""}`);
        const mReports = mergeRestoredRecordsWithoutDuplicates(state.data.reports, v.parsed.admin_reports || [], (x) => `${x.refNumber || ""}|${x.title || ""}`);
        state.data.notes = mNotes.merged;
        state.data.documents = mDocs.merged;
        state.data.workspaces = mWs.merged;
        state.data.libraryBooks = mBooks.merged;
        state.data.reports = mReports.merged;
        restored = mNotes.addedCount + mDocs.addedCount + mWs.addedCount + mBooks.addedCount + mReports.addedCount;
        persistLocalWorkspace(state.user.uid);
      } else {
        await recordBackupArtifactWeb(state.user.uid, {
          backupType: "RECOVERY_POINT",
          format: "JSON",
          checksumSha256: recovery.checksumSha256,
          recordCount: recovery.totalRecords,
          sizeBytes: recovery.sizeBytes,
          summaryNote: "Pre-restore automatic safety recovery point"
        });
        restored = await restoreMissingBackupRecordsWeb(state.user.uid, v.parsed, state.data, state.user.email || "");
      }
      state.backupUi.restoreVerification = null;
      state.backupUi.restoreRawJson = "";
      state.backupUi.failureBanner = "";
      showBanner(state.lang === "bn" ? `সেফটি রিকভারি পয়েন্ট সংরক্ষণ করে ${restored}টি রেকর্ড পুনরুদ্ধার সম্পন্ন।` : `Saved safety recovery point & restored ${restored} missing records.`);
    } catch (err) {
      state.backupUi.failureBanner = err.message || "Restore failed";
      state.backupUi.restoreVerification = null;
      render();
    }
  });

  document.querySelectorAll("[data-bkp-freq]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const freq = btn.getAttribute("data-bkp-freq") || "OFF";
      state.backupUi.scheduleFrequency = freq;
      localStorage.setItem("ics_bkp_freq", freq);
      if (state.user && !isLocalMode()) {
        await saveBackupRetentionProfileWeb(state.user.uid, {
          scheduleFrequency: freq,
          dailyCount: state.backupUi.dailyRetention,
          weeklyCount: state.backupUi.weeklyRetention,
          monthlyCount: state.backupUi.monthlyRetention,
          autoPruneEnabled: state.backupUi.autoPruneEnabled
        }).catch(() => {});
      }
      render();
    });
  });

  document.getElementById("btnSaveRetentionPolicy")?.addEventListener("click", async () => {
    const d = Math.max(1, Math.min(30, Number(document.getElementById("retDaily")?.value || 7)));
    const w = Math.max(1, Math.min(24, Number(document.getElementById("retWeekly")?.value || 4)));
    const m = Math.max(1, Math.min(36, Number(document.getElementById("retMonthly")?.value || 12)));
    const autoP = Boolean(document.getElementById("chkAutoPrune")?.checked);
    state.backupUi.dailyRetention = d;
    state.backupUi.weeklyRetention = w;
    state.backupUi.monthlyRetention = m;
    state.backupUi.autoPruneEnabled = autoP;
    localStorage.setItem("ics_bkp_ret_d", String(d));
    localStorage.setItem("ics_bkp_ret_w", String(w));
    localStorage.setItem("ics_bkp_ret_m", String(m));
    localStorage.setItem("ics_bkp_autoprune", autoP ? "1" : "0");
    if (state.user && !isLocalMode()) {
      await saveBackupRetentionProfileWeb(state.user.uid, {
        scheduleFrequency: state.backupUi.scheduleFrequency,
        dailyCount: d,
        weeklyCount: w,
        monthlyCount: m,
        autoPruneEnabled: autoP
      }).catch(() => {});
    }
    showBanner(state.lang === "bn" ? "ব্যাকআপ রিটেনশন নীতি সংরক্ষিত হয়েছে।" : "Retention policy saved.");
  });

  document.getElementById("btnPruneObsoleteBackups")?.addEventListener("click", async () => {
    if (!state.user) return;
    const records = state.data.backupRecords;
    const obsolete = selectObsoleteBackupsForRetention(
      records.map((r) => ({ ...r, createdAtMillis: Number(r.createdAtMillis || r.createdAt?.seconds * 1000 || Date.now()) })),
      {
        dailyCount: state.backupUi.dailyRetention,
        weeklyCount: state.backupUi.weeklyRetention,
        monthlyCount: state.backupUi.monthlyRetention
      }
    );
    if (obsolete.length === 0) {
      showBanner(state.lang === "bn" ? "মোছার মতো পুরোনো ব্যাকআপ নেই (সর্বশেষ রিকভারি পয়েন্ট সুরক্ষিত)।" : "No obsolete backups exceed retention limits (last recovery point protected).");
      return;
    }
    if (!window.confirm(state.lang === "bn" ? `${obsolete.length}টি পুরোনো ব্যাকআপ মুছবেন? সর্বশেষ রিকভারি পয়েন্ট সুরক্ষিত থাকবে।` : `Remove ${obsolete.length} obsolete backup(s)? Your last recovery point stays protected.`)) return;
    const obsoleteIds = new Set(obsolete.map((o) => o.id));
    if (isLocalMode()) {
      state.data.backupRecords = state.data.backupRecords.filter((r) => !obsoleteIds.has(r.id));
      persistLocalWorkspace(state.user.uid);
    } else {
      for (const o of obsolete) {
        await deleteBackupRecordWeb(state.user.uid, o.id, state.data.backupRecords).catch(() => {});
      }
    }
    showBanner(state.lang === "bn" ? `${obsolete.length}টি পুরোনো ব্যাকআপ পরিষ্কার হয়েছে।` : `Pruned ${obsolete.length} obsolete backup records.`);
  });

  document.querySelectorAll("[data-del-bkp]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      if (!state.user) return;
      const id = btn.getAttribute("data-del-bkp");
      if (!window.confirm(state.lang === "bn" ? "এই পুরোনো ব্যাকআপ রেকর্ডটি মুছবেন?" : "Delete this obsolete backup record?")) return;
      try {
        if (isLocalMode()) {
          state.data.backupRecords = state.data.backupRecords.filter((r) => r.id !== id);
          persistLocalWorkspace(state.user.uid);
        } else {
          await deleteBackupRecordWeb(state.user.uid, id, state.data.backupRecords);
        }
        showBanner(state.lang === "bn" ? "ব্যাকআপ রেকর্ড মুছে ফেলা হয়েছে।" : "Backup record removed.");
      } catch (err) {
        showBanner(err.message, "warn");
      }
    });
  });

  document.querySelectorAll("[data-bkp-filter]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.backupUi.historyFilter = btn.getAttribute("data-bkp-filter") || "ALL";
      render();
    });
  });

  document.getElementById("bkpHistorySearch")?.addEventListener("input", (e) => {
    state.backupUi.historySearch = e.target.value;
    render();
  });
}

async function compressSignatureDataUrl(file) {
  if (!file || typeof createImageBitmap !== "function") return "";
  try {
    const bitmap = await createImageBitmap(file);
    const scale = Math.min(1, 140 / Math.max(bitmap.width, 1), 48 / Math.max(bitmap.height, 1));
    const w = Math.max(1, Math.round(bitmap.width * scale));
    const h = Math.max(1, Math.round(bitmap.height * scale));
    const canvas = document.createElement("canvas");
    canvas.width = w;
    canvas.height = h;
    const ctx = canvas.getContext("2d");
    ctx.fillStyle = "#ffffff";
    ctx.fillRect(0, 0, w, h);
    ctx.drawImage(bitmap, 0, 0, w, h);
    bitmap.close?.();
    for (const q of [0.65, 0.45, 0.25]) {
      const url = canvas.toDataURL("image/jpeg", q);
      if (url.length <= 2400) return url;
    }
    return "";
  } catch {
    return "";
  }
}

function downloadBlobFile(content, mime, filename) {
  const blob = new Blob([content], { type: mime });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}

function bindReportingAndLibraryEvents() {
  const bn = state.lang === "bn";
  const draft = state.reportingUi.draft;

  const readReportDraftInputs = () => {
    if (!draft) return;
    const val = (id) => document.getElementById(id)?.value;
    const num = (id) => Math.max(0, Math.round(Number(val(id) || 0)));
    const paisa = (id) => Math.max(0, Math.round(Number(val(id) || 0) * 100));
    if (document.getElementById("rptTitle")) draft.title = String(val("rptTitle") || "").trim();
    if (document.getElementById("rptRef")) draft.refNumber = String(val("rptRef") || "").trim();
    if (document.getElementById("rptPeriodType")) draft.periodType = val("rptPeriodType");
    if (document.getElementById("rptStart")) draft.startDate = val("rptStart");
    if (document.getElementById("rptEnd")) draft.endDate = val("rptEnd");
    if (document.getElementById("rptStatus")) draft.status = val("rptStatus");
    if (document.getElementById("rptMeetingsCount")) draft.meetingsCount = num("rptMeetingsCount");
    if (document.getElementById("rptAttendance")) draft.totalAggregateAttendance = num("rptAttendance");
    if (document.getElementById("rptMeetingNotes")) draft.meetingHighlights = String(val("rptMeetingNotes") || "");
    if (document.getElementById("rptEduSessions")) draft.eduSessionsCount = num("rptEduSessions");
    if (document.getElementById("rptEduTarget")) draft.eduTarget = num("rptEduTarget");
    if (document.getElementById("rptEduAchieved")) draft.eduAchieved = num("rptEduAchieved");
    if (document.getElementById("rptEduNotes")) draft.eduNotes = String(val("rptEduNotes") || "");
    if (document.getElementById("rptBooksAvail")) draft.booksAvailable = num("rptBooksAvail");
    if (document.getElementById("rptBooksIssued")) draft.booksIssued = num("rptBooksIssued");
    if (document.getElementById("rptBooksRet")) draft.booksReturned = num("rptBooksRet");
    if (document.getElementById("rptBooksDamaged")) draft.damagedOrMissingBooks = num("rptBooksDamaged");
    if (document.getElementById("rptOpeningBdt")) draft.openingBalancePaisa = paisa("rptOpeningBdt");
    if (document.getElementById("rptWelfareBdt")) draft.welfareAllocationPaisa = paisa("rptWelfareBdt");
    if (document.getElementById("rptWelfareNotes")) draft.welfareNotes = String(val("rptWelfareNotes") || "");
    if (document.getElementById("rptTravelTrips")) draft.travelTripsCount = num("rptTravelTrips");
    if (document.getElementById("rptTravelDays")) draft.travelDaysCount = num("rptTravelDays");
    if (document.getElementById("rptTravelExpBdt")) draft.travelExpensePaisa = paisa("rptTravelExpBdt");
    if (document.getElementById("rptTravelNotes")) draft.travelNotes = String(val("rptTravelNotes") || "");
    if (document.getElementById("rptChallenges")) draft.challengesFaced = String(val("rptChallenges") || "");
    if (document.getElementById("rptProposals")) draft.proposedActions = String(val("rptProposals") || "");
    if (document.getElementById("rptGeneralSummary")) draft.generalSummary = String(val("rptGeneralSummary") || "");
    if (document.getElementById("rptIsRevision")) draft.isRevision = Boolean(document.getElementById("rptIsRevision")?.checked);
    if (document.getElementById("rptRevisionNote")) draft.revisionNote = String(val("rptRevisionNote") || "");
    if (document.getElementById("rptReviewerComments")) draft.reviewerComments = String(val("rptReviewerComments") || "");
    if (document.getElementById("rptDocRefs")) {
      draft.attachmentRefs = String(val("rptDocRefs") || "").split(",").map((s) => s.trim()).filter(Boolean);
    }
    document.querySelectorAll("[data-inc-field]").forEach((el) => {
      const idx = Number(el.getAttribute("data-idx"));
      const field = el.getAttribute("data-inc-field");
      const row = draft.incomeEntries?.[idx];
      if (!row) return;
      if (field === "category") row.category = el.value;
      if (field === "budgetBdt") row.budgetAllocationPaisa = Math.max(0, Math.round(Number(el.value || 0) * 100));
      if (field === "receivedBdt") row.receivedAmountPaisa = Math.max(0, Math.round(Number(el.value || 0) * 100));
      if (field === "outstandingBdt") row.outstandingPaisa = Math.max(0, Math.round(Number(el.value || 0) * 100));
    });
    document.querySelectorAll("[data-exp-field]").forEach((el) => {
      const idx = Number(el.getAttribute("data-idx"));
      const field = el.getAttribute("data-exp-field");
      const row = draft.expenseEntries?.[idx];
      if (!row) return;
      if (field === "category") row.category = el.value;
      if (field === "amountBdt") row.amountPaisa = Math.max(0, Math.round(Number(el.value || 0) * 100));
      if (field === "description") row.description = el.value;
    });
    document.querySelectorAll("[data-sig-field]").forEach((el) => {
      const idx = Number(el.getAttribute("data-idx"));
      const field = el.getAttribute("data-sig-field");
      const row = draft.signatureConfigs?.[idx];
      if (row) row[field] = el.value;
    });
  };

  document.getElementById("btnNewReportDraft")?.addEventListener("click", () => {
    if (lazyModules.reporting) {
      state.reportingUi.draft = lazyModules.reporting.createDefaultReportDraft(state);
      state.reportingUi.previewReportId = "";
      render();
    }
  });

  document.querySelectorAll("[data-rpt-tpl]").forEach((btn) => {
    btn.addEventListener("click", () => {
      readReportDraftInputs();
      const key = btn.getAttribute("data-rpt-tpl");
      const tpl = lazyModules.reporting?.REPORT_TEMPLATE_PRESETS?.find((t) => t.key === key);
      if (tpl && draft) {
        draft.templateKey = tpl.key;
        draft.periodType = tpl.periodType;
        draft.includedSections = [...tpl.sections];
        render();
      }
    });
  });

  document.querySelectorAll("[data-rpt-sec]").forEach((btn) => {
    btn.addEventListener("click", () => {
      readReportDraftInputs();
      const sec = btn.getAttribute("data-rpt-sec");
      if (!draft) return;
      const cur = new Set(draft.includedSections || []);
      if (cur.has(sec)) cur.delete(sec); else cur.add(sec);
      draft.includedSections = Array.from(cur);
      render();
    });
  });

  document.getElementById("btnSyncLibraryTotals")?.addEventListener("click", () => {
    readReportDraftInputs();
    if (!draft) return;
    const activeBooks = (state.data.libraryBooks || []).filter((b) => !b.archived);
    draft.booksAvailable = activeBooks.reduce((s, b) => s + Number(b.availableCopies || 0), 0);
    draft.booksIssued = activeBooks.reduce((s, b) => s + Number(b.issuedCopies || 0), 0);
    draft.booksReturned = activeBooks.reduce((s, b) => s + Number(b.returnedCopies || 0), 0);
    draft.damagedOrMissingBooks = activeBooks.reduce((s, b) => s + Number(b.damagedOrMissingCopies || 0), 0);
    render();
  });

  document.getElementById("btnAddIncomeRow")?.addEventListener("click", () => {
    readReportDraftInputs();
    draft?.incomeEntries.push({ category: "", budgetAllocationPaisa: 0, openingBalancePaisa: 0, receivedAmountPaisa: 0, outstandingPaisa: 0, receiptRef: "" });
    render();
  });

  document.getElementById("btnAddExpenseRow")?.addEventListener("click", () => {
    readReportDraftInputs();
    draft?.expenseEntries.push({ category: "", amountPaisa: 0, paymentDate: new Date().toISOString().slice(0, 10), description: "", receiptRef: "" });
    render();
  });

  document.getElementById("btnAddSigEntry")?.addEventListener("click", () => {
    readReportDraftInputs();
    draft?.signatureConfigs.push({ designationLabel: bn ? "স্বাক্ষরকারী" : "Signatory", authorizedSignatory: "", signatureImageRef: "", signedDate: "", approvalStatus: "PENDING" });
    render();
  });

  document.querySelectorAll("[data-sig-del]").forEach((btn) => {
    btn.addEventListener("click", () => {
      readReportDraftInputs();
      const idx = Number(btn.getAttribute("data-sig-del"));
      draft?.signatureConfigs.splice(idx, 1);
      render();
    });
  });

  document.querySelectorAll("[data-sig-file]").forEach((inp) => {
    inp.addEventListener("change", async (e) => {
      readReportDraftInputs();
      const idx = Number(inp.getAttribute("data-sig-file"));
      const file = e.target.files?.[0];
      if (!file || !draft?.signatureConfigs?.[idx]) return;
      const dataUrl = await compressSignatureDataUrl(file);
      if (!dataUrl) {
        showBanner(bn ? "ছবিটি ছোট করা যায়নি; অনুগ্রহ করে হালকা স্বাক্ষর ছবি দিন।" : "Could not compress signature image cleanly.", "warn");
        return;
      }
      draft.signatureConfigs[idx].signatureImageRef = dataUrl;
      render();
    });
  });

  document.getElementById("btnInlineAiPolish")?.addEventListener("click", () => {
    if (!draft) return;
    if (!enforceRateLimit("AI_POLISH", 10)) return;
    readReportDraftInputs();
    const rawInput = draft.generalSummary || draft.meetingHighlights || draft.proposedActions || draft.title;
    const reply = runLocalSmartAssistant({
      query: rawInput,
      mode: "SPELL_GRAMMAR",
      lang: state.lang,
      reports: state.data.reports || [],
      transactions: state.data.transactions || [],
      libraryBooks: state.data.libraryBooks || [],
      draftReport: draft
    });
    state.reportingUi.aiPolishSuggestion = extractSuggestedDraft(reply) || redactSensitiveText(rawInput);
    render();
  });

  document.getElementById("btnApplyAiPolish")?.addEventListener("click", () => {
    if (!draft || !state.reportingUi.aiPolishSuggestion) return;
    readReportDraftInputs();
    draft.generalSummary = state.reportingUi.aiPolishSuggestion;
    state.reportingUi.aiPolishSuggestion = "";
    showBanner(bn ? "AI প্রস্তাবিত পাঠ্য খসড়ায় যুক্ত হয়েছে (রিপোর্ট এখনো সংরক্ষিত/অনুমোদিত হয়নি)।" : "Applied suggested polish to draft summary.");
  });

  document.getElementById("btnDismissAiPolish")?.addEventListener("click", () => {
    state.reportingUi.aiPolishSuggestion = "";
    render();
  });

  const persistDraftReportNow = async (statusOverride = null) => {
    if (!state.user || !canEditRecords() || !draft) return false;
    readReportDraftInputs();
    if (statusOverride) draft.status = statusOverride;
    draft.periodLabel = draft.startDate && draft.endDate ? `${draft.startDate} .. ${draft.endDate}` : draft.periodType;
    if (draft.status === "APPROVED" && !canApproveRecords()) {
      showBanner(bn ? "অনুমোদনের জন্য অ্যাডমিন অনুমতি প্রয়োজন।" : "Admin permission required for approval.", "warn");
      return false;
    }
    const ws = state.data.workspaces.find((w) => w.id === (state.activeWorkspaceId || draft.workspaceId)) || state.data.workspaces[0];
    if (ws) {
      draft.workspaceId = ws.id;
      draft.workspaceName = ws.name;
      draft.reportLevel = ws.level || "CENTRAL";
    }
    if (!draft.id) draft.id = `rpt_${Date.now()}`;

    const isSubmitting = ["SUBMITTED", "UNDER_REVIEW", "APPROVED"].includes(String(draft.status || "").toUpperCase());
    if (isSubmitting) {
      const qc = evaluateReportQuality(draft, state.data.reports || [], state.lang);
      if (!qc.passedRequired) {
        showBanner(qc.blockingErrors[0] || (bn ? "মান নিয়ন্ত্রণ যাচাইয়ে ত্রুটি রয়েছে।" : "Quality check blocking issues must be resolved first."), "warn");
        return false;
      }
    }

    if (isLocalMode()) {
      const copy = JSON.parse(JSON.stringify(draft));
      state.data.reports = [copy, ...state.data.reports.filter((r) => r.id !== copy.id)];
      state.reportingUi.previewReportId = copy.id;
      appendLocalAuditLog(state.user.uid, { action: "REPORT_SAVE", module: "REPORTING_ENGINE", targetRef: copy.refNumber, summary: `Saved report ${copy.title} (${copy.status})` });
      if (isSubmitting && deduplicateNotification(state.data.notifications, `wf_${copy.id}_${copy.status}`, `Report ${copy.status}`, "WORKFLOW")) {
        state.data.notifications = [
          { id: `notif_${Date.now()}`, title: `Report ${copy.status}: ${copy.refNumber}`, body: `${copy.title}`, category: "WORKFLOW", read: false },
          ...state.data.notifications
        ];
      }
      persistLocalWorkspace(state.user.uid);
      showBanner(bn ? "প্রতিবেদন লোকাল ওয়ার্কস্পেসে সংরক্ষিত হয়েছে।" : "Report saved locally.");
      return true;
    }
    await saveAdminReportWeb(state.user.uid, draft, state.user.email || "");
    if (isSubmitting) {
      await addDeduplicatedNotificationWeb(
        state.user.uid,
        {
          title: `Report ${draft.status}: ${draft.refNumber}`,
          body: draft.title,
          category: "WORKFLOW",
          dedupKey: `wf_${draft.id}_${draft.status}`
        },
        state.data.notifications
      ).catch(() => {});
    }
    state.reportingUi.previewReportId = draft.id;
    showBanner(bn ? "প্রতিবেদন ক্লাউডে সংরক্ষিত হয়েছে।" : "Report saved to Firestore.");
    return true;
  };

  document.querySelectorAll("[data-rpt-transition]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const target = btn.getAttribute("data-rpt-transition");
      if (!target || !draft) return;
      if (!isValidWorkflowTransition(draft.status, target, currentRole())) {
        showBanner(bn ? "এই ওয়ার্কফ্লো পরিবর্তনের অনুমতি নেই।" : "Workflow transition not permitted for your role.", "warn");
        return;
      }
      await persistDraftReportNow(target);
    });
  });

  document.getElementById("reportBuilderForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    await persistDraftReportNow();
  });

  document.querySelectorAll("[data-rpt-select]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.reportingUi.previewReportId = btn.getAttribute("data-rpt-select") || "";
      render();
    });
  });

  document.querySelectorAll("[data-rpt-edit]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const id = btn.getAttribute("data-rpt-edit");
      const found = state.data.reports.find((r) => r.id === id);
      if (found) {
        state.reportingUi.draft = JSON.parse(JSON.stringify(found));
        state.reportingUi.previewReportId = id;
        render();
      }
    });
  });

  const activePrintReport = () => {
    const id = state.reportingUi.previewReportId;
    return (id && state.data.reports.find((r) => r.id === id)) || state.reportingUi.draft || {};
  };

  document.getElementById("btnExportReportXls")?.addEventListener("click", () => {
    const r = activePrintReport();
    downloadBlobFile(buildAdminReportExcelXml(r, state.lang), "application/vnd.ms-excel;charset=utf-8", `e_register_report_${r.refNumber || "export"}.xls`);
  });

  document.getElementById("btnExportReportCsv")?.addEventListener("click", () => {
    const r = activePrintReport();
    downloadBlobFile(buildAdminReportCsv(r, state.lang), "text/csv;charset=utf-8", `e_register_report_${r.refNumber || "export"}.csv`);
  });

  // Library Inventory handlers
  document.getElementById("btnResetLibDraft")?.addEventListener("click", () => {
    state.libraryUi.draft = { id: "", title: "", refCode: "", category: "General Reference", totalCopies: 1, availableCopies: 1, issuedCopies: 0, returnedCopies: 0, damagedOrMissingCopies: 0, notes: "", archived: false };
    render();
  });

  document.getElementById("libraryBookForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!state.user || !canEditRecords()) return;
    const b = {
      ...state.libraryUi.draft,
      id: state.libraryUi.draft.id || `lib_${Date.now()}`,
      title: document.getElementById("libTitle").value.trim(),
      refCode: document.getElementById("libRefCode").value.trim(),
      category: document.getElementById("libCategory").value,
      totalCopies: Number(document.getElementById("libTotal").value || 0),
      availableCopies: Number(document.getElementById("libAvail").value || 0),
      issuedCopies: Number(document.getElementById("libIssued").value || 0),
      returnedCopies: Number(document.getElementById("libReturned").value || 0),
      damagedOrMissingCopies: Number(document.getElementById("libDamaged").value || 0),
      notes: document.getElementById("libNotes").value.trim(),
      workspaceId: state.activeWorkspaceId || state.data.workspaces[0]?.id || "default"
    };
    const check = validateLibraryBookCounts(b);
    if (!check.valid) {
      showBanner(bn ? check.reasonBn : check.reasonEn, "warn");
      return;
    }
    if (isLocalMode()) {
      state.data.libraryBooks = [b, ...state.data.libraryBooks.filter((x) => x.id !== b.id)];
      appendLocalAuditLog(state.user.uid, { action: "LIBRARY_SAVE", module: "LIBRARY", targetRef: b.refCode, summary: `Saved book ${b.title}` });
      persistLocalWorkspace(state.user.uid);
    } else {
      await saveLibraryBookWeb(state.user.uid, b);
    }
    state.libraryUi.draft = { id: "", title: "", refCode: "", category: "General Reference", totalCopies: 1, availableCopies: 1, issuedCopies: 0, returnedCopies: 0, damagedOrMissingCopies: 0, notes: "", archived: false };
    showBanner(bn ? "বইয়ের তথ্য সংরক্ষিত হয়েছে।" : "Book record saved.");
  });

  document.querySelectorAll("[data-lib-edit]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const found = state.data.libraryBooks.find((x) => x.id === btn.getAttribute("data-lib-edit"));
      if (found) {
        state.libraryUi.draft = { ...found };
        render();
      }
    });
  });

  document.querySelectorAll("[data-lib-del]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      if (!state.user || !canEditRecords()) return;
      const id = btn.getAttribute("data-lib-del");
      if (!window.confirm(bn ? "বইয়ের রেকর্ডটি মুছবেন?" : "Delete this library record?")) return;
      if (isLocalMode()) {
        state.data.libraryBooks = state.data.libraryBooks.filter((x) => x.id !== id);
        persistLocalWorkspace(state.user.uid);
      } else {
        await deleteLibraryBookWeb(state.user.uid, id);
      }
      showBanner(bn ? "বইয়ের রেকর্ড মুছে ফেলা হয়েছে।" : "Book deleted.");
    });
  });

  document.getElementById("libSearchInput")?.addEventListener("input", (e) => {
    state.libraryUi.search = e.target.value;
    render();
  });
  document.getElementById("libCatFilter")?.addEventListener("change", (e) => {
    state.libraryUi.categoryFilter = e.target.value;
    render();
  });
  document.querySelectorAll("[data-lib-stock]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.libraryUi.stockFilter = btn.getAttribute("data-lib-stock") || "ALL";
      render();
    });
  });
  document.getElementById("btnExportLibXls")?.addEventListener("click", () => {
    downloadBlobFile(buildLibraryInventoryExcelXml(state.data.libraryBooks), "application/vnd.ms-excel;charset=utf-8", "e_register_library.xls");
  });
  document.getElementById("btnExportLibCsv")?.addEventListener("click", () => {
    downloadBlobFile(buildLibraryInventoryCsv(state.data.libraryBooks, state.lang), "text/csv;charset=utf-8", "e_register_library.csv");
  });
}

async function compressCertSignatureDataUrl(file) {
  if (!file || typeof createImageBitmap !== "function") return "";
  try {
    const bitmap = await createImageBitmap(file);
    const scale = Math.min(1, 240 / Math.max(bitmap.width, 1), 84 / Math.max(bitmap.height, 1));
    const w = Math.max(1, Math.round(bitmap.width * scale));
    const h = Math.max(1, Math.round(bitmap.height * scale));
    const canvas = document.createElement("canvas");
    canvas.width = w;
    canvas.height = h;
    const ctx = canvas.getContext("2d");
    ctx.fillStyle = "#ffffff";
    ctx.fillRect(0, 0, w, h);
    ctx.drawImage(bitmap, 0, 0, w, h);
    bitmap.close?.();
    for (const q of [0.75, 0.55, 0.35]) {
      const url = canvas.toDataURL("image/jpeg", q);
      if (url.length <= 15500) return url;
    }
    return "";
  } catch {
    return "";
  }
}

function bindAiAndCertificateEvents() {
  const bn = state.lang === "bn";
  const actor = state.profile?.displayName || state.user?.email || state.profile?.phoneMasked || "Administrator";

  // --- Smart AI Assistant Events ---
  document.getElementById("chkAiPrivacyConsent")?.addEventListener("change", (e) => {
    state.aiUi.consentAccepted = Boolean(e.target.checked);
    localStorage.setItem(AI_CONSENT_STORAGE_KEY, state.aiUi.consentAccepted ? "1" : "0");
    render();
  });

  document.querySelectorAll("[data-ai-mode]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.aiUi.mode = btn.getAttribute("data-ai-mode") || "GUIDE";
      render();
    });
  });

  document.querySelectorAll("[data-ai-quick]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.aiUi.promptText = btn.getAttribute("data-ai-quick") || "";
      const ta = document.getElementById("aiPromptInput");
      if (ta) ta.value = state.aiUi.promptText;
    });
  });

  document.getElementById("aiPromptInput")?.addEventListener("input", (e) => {
    state.aiUi.promptText = e.target.value;
  });

  document.getElementById("aiSessionSelect")?.addEventListener("change", (e) => {
    state.aiUi.activeSessionId = e.target.value;
    render();
  });

  document.getElementById("btnAiNewSession")?.addEventListener("click", () => {
    state.aiUi.activeSessionId = "";
    state.aiUi.localTurns = [];
    state.aiUi.promptText = "";
    render();
  });

  document.getElementById("aiAssistantForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!state.user || !state.aiUi.consentAccepted) return;
    if (!enforceRateLimit("AI_QUERY", 12)) return;
    const prompt = String(document.getElementById("aiPromptInput")?.value || state.aiUi.promptText || "").trim();
    if (!prompt) return;
    const cleanUserPrompt = redactSensitiveText(prompt);
    const activeDraft = state.reportingUi?.draft || state.data.reports?.[0] || null;
    const reply = runLocalSmartAssistant({
      query: cleanUserPrompt,
      mode: state.aiUi.mode,
      lang: state.lang,
      reports: state.data.reports || [],
      transactions: state.data.transactions || [],
      libraryBooks: state.data.libraryBooks || [],
      draftReport: activeDraft
    });
    const nowLabel = new Date().toISOString().slice(11, 16);
    const suggestedDraftText = extractSuggestedDraft(reply);
    const userTurn = { role: "user", text: cleanUserPrompt, mode: state.aiUi.mode, timestampLabel: nowLabel, suggestedDraftText: "", appliedToDraft: false };
    const botTurn = { role: "assistant", text: reply, mode: state.aiUi.mode, timestampLabel: nowLabel, suggestedDraftText, appliedToDraft: false };

    const existingSession = (state.data.aiSessions || []).find((s) => s.id === state.aiUi.activeSessionId);
    const prevTurns = existingSession ? (existingSession.turns || []) : state.aiUi.localTurns;
    const nextTurns = [...prevTurns, userTurn, botTurn].slice(-80);
    state.aiUi.promptText = "";

    const sessionId = existingSession?.id || `ais_${Date.now()}`;
    const sessionPayload = {
      id: sessionId,
      title: existingSession?.title || cleanUserPrompt.slice(0, 60) || "E-Register Assistant",
      mode: state.aiUi.mode,
      language: state.lang === "en" ? "en" : "bn",
      privacyConsentAccepted: true,
      turns: nextTurns,
      lastPromptSummary: cleanUserPrompt.slice(0, 200),
      archived: false
    };
    state.aiUi.activeSessionId = sessionId;
    state.aiUi.localTurns = nextTurns;
    if (isLocalMode()) {
      state.data.aiSessions = [sessionPayload, ...(state.data.aiSessions || []).filter((s) => s.id !== sessionId)];
      persistLocalWorkspace(state.user.uid);
    } else {
      await saveAiAssistantSessionWeb(state.user.uid, sessionPayload).catch(() => {});
    }
    render();
  });

  document.querySelectorAll("[data-ai-apply-idx]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const idx = Number(btn.getAttribute("data-ai-apply-idx"));
      const existingSession = (state.data.aiSessions || []).find((s) => s.id === state.aiUi.activeSessionId);
      const turns = existingSession ? [...(existingSession.turns || [])] : [...state.aiUi.localTurns];
      const turn = turns[idx];
      if (!turn) return;
      const draftText = turn.suggestedDraftText || extractSuggestedDraft(turn.text || "");
      if (!draftText) return;
      const confirmed = window.confirm(
        bn
          ? "আপনি কি নিশ্চিত যে এই প্রস্তাবিত লেখাটি রিপোর্টের খসড়ায় (Draft) যুক্ত করবেন? এটি স্বয়ংক্রিয়ভাবে রিপোর্ট জমা বা অনুমোদন করবে না।"
          : "Confirm applying this suggested text to your Report Draft? This will NOT auto-submit or approve the report."
      );
      if (!confirmed) return;
      if (!state.reportingUi.draft && lazyModules.reporting) {
        state.reportingUi.draft = lazyModules.reporting.createDefaultReportDraft(state);
      }
      if (state.reportingUi.draft) {
        state.reportingUi.draft.generalSummary = draftText;
        state.reportingUi.draft.meetingHighlights = state.reportingUi.draft.meetingHighlights || draftText;
      }
      turns[idx] = { ...turn, appliedToDraft: true };
      state.aiUi.localTurns = turns;
      if (existingSession) {
        const updated = { ...existingSession, turns };
        if (isLocalMode()) {
          state.data.aiSessions = [updated, ...state.data.aiSessions.filter((s) => s.id !== updated.id)];
          persistLocalWorkspace(state.user.uid);
        } else if (state.user) {
          await saveAiAssistantSessionWeb(state.user.uid, updated).catch(() => {});
        }
      }
      showBanner(bn ? "প্রস্তাবিত পাঠ্য রিপোর্ট ড্রাফটে যুক্ত হয়েছে (রিপোর্ট এখনো খসড়া অবস্থায় আছে)।" : "Suggested text applied to report draft (still unsubmitted).");
    });
  });

  // --- Certificate Center Events ---
  document.querySelectorAll("[data-cert-tab]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.certUi.tab = btn.getAttribute("data-cert-tab") || "OVERVIEW";
      render();
    });
  });

  document.getElementById("btnExportCertHistoryCsv")?.addEventListener("click", () => {
    const certs = state.data.certificates || [];
    const header = ["CertificateNo", "VerificationCode", "Category", "Recipient", "Title", "IssuingDate", "Status", "SHA256"];
    const escCsv = (v) => {
      const s = String(v ?? "");
      return /[",\n\r]/.test(s) ? `"${s.replace(/"/g, "\"\"")}"` : s;
    };
    const rows = certs.map((c) => [c.certificateNumber, c.verificationCode, c.category, c.recipientDisplayName, c.title, c.issuingDate, c.status, c.sha256Digest].map(escCsv).join(","));
    downloadBlobFile(`\uFEFF${[header.join(","), ...rows].join("\r\n")}`, "text/csv;charset=utf-8", "e_register_certificates.csv");
  });

  document.querySelectorAll("[data-ct-filter]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.certUi.templateCategoryFilter = btn.getAttribute("data-ct-filter") || "ALL";
      render();
    });
  });

  document.getElementById("certTemplateForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!state.user || !canEditRecords()) return;
    const tpl = {
      id: `ctpl_${Date.now()}`,
      name: document.getElementById("ctName").value.trim(),
      category: document.getElementById("ctCategory").value,
      style: document.getElementById("ctStyle").value,
      language: "bilingual",
      titleBn: document.getElementById("ctTitleBn").value.trim(),
      titleEn: document.getElementById("ctTitleEn").value.trim(),
      bodyTemplateBn: document.getElementById("ctBodyBn").value.trim(),
      bodyTemplateEn: document.getElementById("ctBodyEn").value.trim(),
      primaryColorHex: "#0D3B66",
      accentColorHex: "#B8860B",
      defaultPaperSize: "A4",
      defaultOrientation: "LANDSCAPE",
      requiredApprovalsCount: Number(document.getElementById("ctApprovals").value || 1),
      archived: false
    };
    if (isLocalMode()) {
      state.data.certificateTemplates = [tpl, ...(state.data.certificateTemplates || [])];
      persistLocalWorkspace(state.user.uid);
    } else {
      await saveCertificateTemplateWeb(state.user.uid, tpl);
    }
    showBanner(bn ? "কাস্টম সার্টিফিকেট টেমপ্লেট সংরক্ষিত হয়েছে।" : "Custom certificate template saved.");
  });

  document.querySelectorAll("[data-ct-use]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const id = btn.getAttribute("data-ct-use");
      state.certUi.applyDraft.templateId = id;
      state.certUi.tab = "APPLY";
      render();
    });
  });

  document.querySelectorAll("[data-ct-del]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      if (!state.user || !canEditRecords()) return;
      const id = btn.getAttribute("data-ct-del");
      if (isLocalMode()) {
        state.data.certificateTemplates = (state.data.certificateTemplates || []).filter((t) => t.id !== id);
        persistLocalWorkspace(state.user.uid);
      } else {
        await deleteCertificateTemplateWeb(state.user.uid, id);
      }
      showBanner(bn ? "টেমপ্লেট মুছে ফেলা হয়েছে।" : "Template deleted.");
    });
  });

  document.getElementById("certEligPeriod")?.addEventListener("change", (e) => {
    state.certUi.eligibilityPeriod = e.target.value.trim() || "2026-12";
    state.certUi.applyDraft.periodLabel = state.certUi.eligibilityPeriod;
    render();
  });

  document.getElementById("certApplicationForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!state.user || !canEditRecords()) return;
    const elig = evaluateMonthlyCertificateEligibility({
      periodLabel: document.getElementById("caPeriod").value.trim(),
      reports: state.data.reports || [],
      activities: state.data.activities || [],
      workspaceId: state.activeWorkspaceId || "default",
      lang: state.lang
    });
    const appPayload = {
      id: `capp_${Date.now()}`,
      workspaceId: state.activeWorkspaceId || state.data.workspaces[0]?.id || "default",
      templateId: document.getElementById("caTemplate").value,
      category: document.getElementById("caCategory").value,
      recipientDisplayName: document.getElementById("caRecipientName").value.trim(),
      recipientOrgUnit: document.getElementById("caOrgUnit").value.trim(),
      title: document.getElementById("caTitle").value.trim(),
      achievementSummary: document.getElementById("caSummary").value.trim(),
      periodLabel: document.getElementById("caPeriod").value.trim(),
      sourceReportId: elig.matchingReportId || "",
      eligibilityScore: elig.score,
      eligibilityPassed: elig.eligible,
      eligibilityNotes: bn ? elig.summaryBn : elig.summaryEn,
      requiredApprovalsCount: Number(document.getElementById("caReqApprovals").value || 1),
      approvalsCompletedCount: 0,
      status: "PENDING",
      rejectionReason: "",
      issuedCertificateId: ""
    };
    if (isLocalMode()) {
      state.data.certificateApplications = [appPayload, ...(state.data.certificateApplications || [])];
      state.data.certificateAuditLogs = [
        { id: `caud_${Date.now()}`, action: "APPLICATION_SUBMITTED", targetType: "APPLICATION", targetId: appPayload.id, summary: `Submitted pending application for ${appPayload.recipientDisplayName}`, actorLabel: actor },
        ...(state.data.certificateAuditLogs || [])
      ];
      persistLocalWorkspace(state.user.uid);
    } else {
      await submitCertificateApplicationWeb(state.user.uid, appPayload, actor);
    }
    state.certUi.reviewAppId = appPayload.id;
    state.certUi.tab = "APPROVALS";
    showBanner(bn ? "সার্টিফিকেট আবেদন অনুমোদনের জন্য জমা হয়েছে (Pending)।" : "Certificate application submitted as PENDING for approval.");
  });

  document.querySelectorAll("[data-capp-select]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.certUi.reviewAppId = btn.getAttribute("data-capp-select") || "";
      render();
    });
  });

  document.getElementById("capSigFile")?.addEventListener("change", async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const dataUrl = await compressCertSignatureDataUrl(file);
    if (!dataUrl) {
      showBanner(bn ? "স্বাক্ষর ছবিটি ১৫ KB এর নিচে কম্প্রেস করা যায়নি।" : "Could not compress signature image under 15 KB.", "warn");
      return;
    }
    state.certUi.approvalDraft.signatureImageData = dataUrl;
    render();
  });

  document.getElementById("certApprovalForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!state.user || !canApproveRecords()) return;
    const appId = document.getElementById("capAppId").value;
    const app = (state.data.certificateApplications || []).find((a) => a.id === appId);
    if (!app) return;
    const approvalInput = {
      id: `capr_${Date.now()}`,
      levelIndex: Number(document.getElementById("capLevel").value || 1),
      approverName: document.getElementById("capApproverName").value.trim(),
      approverDesignation: document.getElementById("capDesignation").value.trim(),
      decision: document.getElementById("capDecision").value,
      decisionNote: document.getElementById("capNote").value.trim(),
      signedDate: new Date().toISOString().slice(0, 10),
      signatureImageData: state.certUi.approvalDraft.signatureImageData || ""
    };
    if (isLocalMode()) {
      const cleanApp = { ...approvalInput, applicationId: appId };
      const allForApp = [...(state.data.certificateApprovals || []).filter((x) => x.applicationId === appId), cleanApp];
      const approvedCount = allForApp.filter((x) => x.decision === "APPROVED").length;
      const hasRejected = allForApp.some((x) => x.decision === "REJECTED");
      const reqCount = Math.max(1, Number(app.requiredApprovalsCount || 1));
      const nextStatus = hasRejected ? "REJECTED" : (approvedCount >= reqCount ? "APPROVED" : "PENDING");
      state.data.certificateApprovals = [cleanApp, ...(state.data.certificateApprovals || [])];
      state.data.certificateApplications = state.data.certificateApplications.map((a) => a.id === appId ? { ...a, approvalsCompletedCount: approvedCount, status: nextStatus, rejectionReason: hasRejected ? cleanApp.decisionNote : "" } : a);
      state.data.certificateAuditLogs = [
        { id: `caud_${Date.now()}`, action: cleanApp.decision === "REJECTED" ? "APPLICATION_REJECTED" : "APPROVAL_SIGNED", targetType: "APPROVAL", targetId: appId, summary: `${cleanApp.approverName} (${cleanApp.decision})`, actorLabel: actor },
        ...(state.data.certificateAuditLogs || [])
      ];
      persistLocalWorkspace(state.user.uid);
    } else {
      await recordCertificateApprovalWeb(state.user.uid, app, approvalInput, state.data.certificateApprovals || [], actor);
    }
    state.certUi.approvalDraft.signatureImageData = "";
    state.certUi.approvalDraft.decisionNote = "";
    showBanner(bn ? "অনুমোদন ও স্বাক্ষর রেকর্ড করা হয়েছে।" : "Approval and signature recorded.");
  });

  document.querySelectorAll("[data-capp-issue]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      if (!state.user || !canApproveRecords()) return;
      const appId = btn.getAttribute("data-capp-issue");
      const app = (state.data.certificateApplications || []).find((a) => a.id === appId);
      if (!app) return;
      const gate = canIssueCertificateApplication(app, state.data.certificateApprovals || []);
      if (!gate.ok) {
        showBanner(bn ? gate.reasonBn : gate.reasonEn, "warn");
        return;
      }
      if (isLocalMode()) {
        const certId = `cert_${Date.now()}`;
        const today = new Date().toISOString().slice(0, 10);
        const certNo = generateCertificateNumber((state.data.certificates || []).length, today.slice(0, 4) || "2026");
        const certCode = generateCertCode();
        const sigs = (state.data.certificateApprovals || []).filter((x) => x.applicationId === appId && x.decision === "APPROVED");
        const digest = await computeCertificateDigest({
          certificateNumber: certNo,
          verificationCode: certCode,
          recipientDisplayName: app.recipientDisplayName,
          category: app.category,
          title: app.title,
          issuingDate: today,
          approverCount: sigs.length
        });
        const newCert = {
          id: certId,
          workspaceId: app.workspaceId || "default",
          applicationId: app.id,
          templateId: app.templateId,
          certificateNumber: certNo,
          verificationCode: certCode,
          category: app.category,
          recipientDisplayName: app.recipientDisplayName,
          recipientOrgUnit: app.recipientOrgUnit || "",
          title: app.title,
          description: app.achievementSummary || "",
          periodLabel: app.periodLabel || "",
          issuingDate: today,
          language: "bilingual",
          issuedFromApprovalCount: sigs.length,
          approverSignatures: sigs,
          sha256Digest: digest,
          status: "ISSUED",
          revokedReason: ""
        };
        const initVer = {
          id: `${certId}_v1`,
          certificateId: certId,
          versionNumber: 1,
          style: "CLASSIC",
          language: "bilingual",
          paperSize: "A4",
          orientation: "LANDSCAPE",
          primaryColorHex: "#0D3B66",
          accentColorHex: "#B8860B",
          customSubtitle: "E-Register Verified Credential",
          headerNote: "E-Register",
          footerNote: "Verified via E-Register QR Ledger",
          showQrCode: true,
          showSignatures: true
        };
        state.data.certificates = [newCert, ...(state.data.certificates || [])];
        state.data.certificateVersions = [initVer, ...(state.data.certificateVersions || [])];
        state.data.certificateApplications = state.data.certificateApplications.map((a) => a.id === appId ? { ...a, status: "ISSUED", issuedCertificateId: certId } : a);
        state.data.certificateAuditLogs = [
          { id: `caud_${Date.now()}`, action: "CERTIFICATE_ISSUED", targetType: "CERTIFICATE", targetId: certId, summary: `Issued ${certNo} (${certCode})`, actorLabel: actor },
          ...(state.data.certificateAuditLogs || [])
        ];
        persistLocalWorkspace(state.user.uid);
        state.certUi.selectedCertId = certId;
      } else {
        const res = await issueApprovedCertificateWeb(state.user.uid, {
          application: app,
          approvals: state.data.certificateApprovals || [],
          existingCertificatesCount: (state.data.certificates || []).length,
          actorLabel: actor
        });
        state.certUi.selectedCertId = res.certId;
      }
      state.certUi.studio = null;
      state.certUi.tab = "ISSUED";
      showBanner(bn ? "সার্টিফিকেট ইস্যু ও পাবলিক QR তৈরি সম্পন্ন হয়েছে!" : "Certificate issued with public QR verification!");
    });
  });

  document.querySelectorAll("[data-cert-select]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.certUi.selectedCertId = btn.getAttribute("data-cert-select") || "";
      state.certUi.studio = null;
      render();
    });
  });

  document.getElementById("btnPrintCertSheet")?.addEventListener("click", () => window.print());

  document.getElementById("certStudioForm")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!state.user) return;
    const certs = state.data.certificates || [];
    const activeCert = certs.find((c) => c.id === state.certUi.selectedCertId) || certs[0];
    if (!activeCert) return;
    const versionInput = {
      style: document.getElementById("stStyle").value,
      language: document.getElementById("stLang").value,
      paperSize: document.getElementById("stPaper").value,
      orientation: document.getElementById("stOrient").value,
      primaryColorHex: document.getElementById("stPrimaryColor").value,
      accentColorHex: document.getElementById("stAccentColor").value,
      headerNote: document.getElementById("stHeaderNote").value.trim(),
      customSubtitle: document.getElementById("stSubtitle").value.trim(),
      footerNote: document.getElementById("stFooterNote").value.trim(),
      showQrCode: Boolean(document.getElementById("stShowQr").checked),
      showSignatures: Boolean(document.getElementById("stShowSig").checked)
    };
    state.certUi.studio = versionInput;
    if (isLocalMode()) {
      const same = (state.data.certificateVersions || []).filter((v) => v.certificateId === activeCert.id);
      const nextNum = same.reduce((m, v) => Math.max(m, Number(v.versionNumber || 1)), 0) + 1;
      state.data.certificateVersions = [
        { id: `${activeCert.id}_v${nextNum}`, certificateId: activeCert.id, versionNumber: nextNum, ...versionInput },
        ...(state.data.certificateVersions || [])
      ];
      state.data.certificateAuditLogs = [
        { id: `caud_${Date.now()}`, action: "VERSION_CUSTOMIZED", targetType: "VERSION", targetId: activeCert.id, summary: `Saved studio design v${nextNum}`, actorLabel: actor },
        ...(state.data.certificateAuditLogs || [])
      ];
      persistLocalWorkspace(state.user.uid);
    } else {
      await saveCertificateCustomVersionWeb(state.user.uid, activeCert.id, versionInput, state.data.certificateVersions || [], actor);
    }
    showBanner(bn ? "নতুন ডিজাইন সংস্করণ সংরক্ষিত হয়েছে (মূল সনদ অপরিবর্তিত)।" : "Saved visual customization version (core certificate untouched).");
  });

  const handleCertStatusChange = async (newStatus) => {
    if (!state.user || !canApproveRecords()) return;
    const certs = state.data.certificates || [];
    const activeCert = certs.find((c) => c.id === state.certUi.selectedCertId) || certs[0];
    if (!activeCert) return;
    const reason = window.prompt(bn ? `${newStatus} করার কারণ লিখুন:` : `Enter reason for marking ${newStatus}:`, "");
    if (!reason || !reason.trim()) return;
    if (isLocalMode()) {
      state.data.certificates = state.data.certificates.map((c) => c.id === activeCert.id ? { ...c, status: newStatus, revokedReason: reason.trim() } : c);
      state.data.certificateAuditLogs = [
        { id: `caud_${Date.now()}`, action: `CERTIFICATE_${newStatus}`, targetType: "CERTIFICATE", targetId: activeCert.id, summary: `${activeCert.certificateNumber} marked ${newStatus}: ${reason.trim()}`, actorLabel: actor },
        ...(state.data.certificateAuditLogs || [])
      ];
      persistLocalWorkspace(state.user.uid);
    } else {
      await updateCertificateStatusWeb(state.user.uid, activeCert, newStatus, reason.trim(), actor);
    }
    showBanner(bn ? `সার্টিফিকেট ${newStatus} করা হয়েছে।` : `Certificate marked ${newStatus}.`);
  };

  document.getElementById("btnRevokeCert")?.addEventListener("click", () => handleCertStatusChange("REVOKED"));
  document.getElementById("btnSupersedeCert")?.addEventListener("click", () => handleCertStatusChange("SUPERSEDED"));
}

async function enforceIdleSessionTimeout() {
  if (!state.user) return;
  const lastActive = Number(localStorage.getItem(LAST_ACTIVE_MS_KEY) || 0);
  const timeoutMins = Number(state.profile?.sessionTimeoutMinutes || 60);
  if (!isSessionIdleExpired(lastActive, timeoutMins)) return;

  const wasLocal = isLocalMode();
  localStorage.removeItem(LOCAL_SESSION_UID_KEY);
  localStorage.removeItem(LAST_ACTIVE_MS_KEY);
  if (!wasLocal) {
    await signOutWeb().catch(() => {});
  }
  if (unsubFirestore) {
    unsubFirestore();
    unsubFirestore = null;
  }
  state.user = null;
  state.profile = null;
  state.data = emptyWorkspaceCollections();
  showBanner(
    state.lang === "bn"
      ? "দীর্ঘক্ষণ নিষ্ক্রিয় থাকায় নিরাপত্তার স্বার্থে আপনার সেশন স্বয়ংক্রিয়ভাবে লগআউট করা হয়েছে।"
      : "Your session timed out due to inactivity. Please sign in again.",
    "warn"
  );
}

async function boot() {
  let activityTimer = 0;
  ["click", "keydown", "pointerdown"].forEach((evt) => {
    window.addEventListener(evt, () => {
      if (state.user && Date.now() - activityTimer > 15_000) {
        activityTimer = Date.now();
        recordSessionActivity();
      }
    }, { passive: true });
  });
  setInterval(() => {
    enforceIdleSessionTimeout().catch(() => {});
  }, 30_000);

  const savedLocalUid = localStorage.getItem(LOCAL_SESSION_UID_KEY);
  if (savedLocalUid) {
    const lastActive = Number(localStorage.getItem(LAST_ACTIVE_MS_KEY) || 0);
    if (isSessionIdleExpired(lastActive, 60)) {
      localStorage.removeItem(LOCAL_SESSION_UID_KEY);
      localStorage.removeItem(LAST_ACTIVE_MS_KEY);
    } else {
      const acc = localVault.findByUid(savedLocalUid);
      if (acc) {
        activateLocalAccountSession(acc);
        recordSessionActivity();
      } else {
        localStorage.removeItem(LOCAL_SESSION_UID_KEY);
      }
    }
  }
  render();
  registerServiceWorker();
  await subscribeAuthState(async (user) => {
    if (unsubFirestore) {
      unsubFirestore();
      unsubFirestore = null;
    }
    if (user) {
      localStorage.removeItem(LOCAL_SESSION_UID_KEY);
      state.user = user;
      recordSessionActivity();
      try {
        if (state.pendingMigrateLocalUid) {
          const fromLocal = state.pendingMigrateLocalUid;
          state.pendingMigrateLocalUid = "";
          const count = await migrateLocalWorkspaceToCloud(user, fromLocal);
          showBanner(
            state.lang === "bn"
              ? `Google ক্লাউড সিঙ্ক যুক্ত হয়েছে (${count}টি রেকর্ড স্থানান্তরিত)।`
              : `Google Cloud Sync connected (${count} record(s) migrated).`
          );
        }
        state.profile = await ensureUserProfile(user);
        unsubFirestore = await watchWorkspaceCollections(user.uid, {
          onCollectionUpdate: (key, rows) => {
            state.data[key] = rows;
            render();
          },
          onError: (_key, err) => {
            console.warn("Firestore stream notice:", redactSensitiveText(err?.message || "stream error"));
          }
        });
      } catch (err) {
        showBanner(redactSensitiveText(err?.message || "Firestore initialization notice"), "warn");
      }
    } else if (!isLocalMode()) {
      const localUid = localStorage.getItem(LOCAL_SESSION_UID_KEY);
      const localAcc = localUid ? localVault.findByUid(localUid) : null;
      if (localAcc) {
        activateLocalAccountSession(localAcc);
      } else {
        state.user = null;
        state.profile = null;
      }
    }
    render();
  });
}

boot();
