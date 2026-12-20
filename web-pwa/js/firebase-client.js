import { FIREBASE_WEB_CONFIG, FIRESTORE_DATABASE_ID } from "./config.js";
import {
  canIssueCertificateApplication,
  computeCertificateDigest,
  deduplicateNotification,
  generateCertCode,
  generateCertificateNumber,
  generateVerificationCode,
  redactSensitiveText,
  requiresCorrectionReason
} from "./offline-sync.js";
import {
  computePhoneHashHex,
  maskPhoneNumber,
  normalizeAndValidatePhone
} from "./phone-auth.js";

const FB_CDN = "https://www.gstatic.com/firebasejs/10.14.1";

let sdkPromise = null;

async function loadFirebaseClient() {
  if (sdkPromise) return sdkPromise;
  sdkPromise = (async () => {
    const [appMod, authMod, fsMod] = await Promise.all([
      import(`${FB_CDN}/firebase-app.js`),
      import(`${FB_CDN}/firebase-auth.js`),
      import(`${FB_CDN}/firebase-firestore.js`)
    ]);

    const app = appMod.getApps().length
      ? appMod.getApp()
      : appMod.initializeApp(FIREBASE_WEB_CONFIG);

    const auth = authMod.getAuth(app);
    const db = fsMod.initializeFirestore(app, {}, FIRESTORE_DATABASE_ID);

    return { app, auth, db, authMod, fsMod };
  })();
  return sdkPromise;
}

export async function subscribeAuthState(onChange) {
  const { auth, authMod } = await loadFirebaseClient();
  // Check any pending redirect sign-in cleanly
  try {
    await authMod.getRedirectResult(auth);
  } catch {
    // Ignore redirect errors if not returning from redirect
  }
  return authMod.onAuthStateChanged(auth, onChange);
}

export async function signInWithGoogleWeb() {
  const { auth, authMod } = await loadFirebaseClient();
  const provider = new authMod.GoogleAuthProvider();
  provider.setCustomParameters({ prompt: "select_account" });
  try {
    return await authMod.signInWithPopup(auth, provider);
  } catch (err) {
    if (err?.code === "auth/popup-blocked" || err?.code === "auth/operation-not-supported-in-this-environment") {
      await authMod.signInWithRedirect(auth, provider);
      return null;
    }
    throw err;
  }
}

export async function signOutWeb() {
  const { auth, authMod } = await loadFirebaseClient();
  await authMod.signOut(auth);
  if (typeof navigator !== "undefined" && navigator.serviceWorker?.controller) {
    navigator.serviceWorker.controller.postMessage({ type: "LOGOUT_CLEAR_CACHE" });
  }
}

let activeRecaptchaVerifier = null;

export async function createRecaptchaVerifierWeb(containerId = "recaptcha-container") {
  const { auth, authMod } = await loadFirebaseClient();
  if (activeRecaptchaVerifier) {
    try {
      activeRecaptchaVerifier.clear();
    } catch {
      // Ignore cleanup errors
    }
    activeRecaptchaVerifier = null;
  }
  const el = typeof document !== "undefined" ? document.getElementById(containerId) : null;
  if (el) el.innerHTML = "";
  activeRecaptchaVerifier = new authMod.RecaptchaVerifier(auth, containerId, {
    size: "invisible"
  });
  return activeRecaptchaVerifier;
}

export async function sendPhoneOtpWeb(e164, recaptchaVerifier) {
  const { auth, authMod } = await loadFirebaseClient();
  return await authMod.signInWithPhoneNumber(auth, e164, recaptchaVerifier);
}

export async function sendLinkPhoneOtpWeb(e164, recaptchaVerifier) {
  const { auth, authMod } = await loadFirebaseClient();
  if (!auth.currentUser) throw new Error("Unauthenticated");
  return await authMod.linkWithPhoneNumber(auth.currentUser, e164, recaptchaVerifier);
}

export async function sendUpdatePhoneOtpWeb(e164, recaptchaVerifier) {
  const { auth, authMod } = await loadFirebaseClient();
  if (!auth.currentUser) throw new Error("Unauthenticated");
  const provider = new authMod.PhoneAuthProvider(auth);
  return await provider.verifyPhoneNumber(e164, recaptchaVerifier);
}

export async function confirmPhoneOtpWeb(confirmationResult, code) {
  return await confirmationResult.confirm(String(code || "").trim());
}

export async function updatePhoneWithCodeWeb(verificationId, code) {
  const { auth, authMod } = await loadFirebaseClient();
  if (!auth.currentUser) throw new Error("Unauthenticated");
  const cred = authMod.PhoneAuthProvider.credential(verificationId, String(code || "").trim());
  await authMod.updatePhoneNumber(auth.currentUser, cred);
  return auth.currentUser;
}

export async function linkGoogleAccountWeb() {
  const { auth, authMod } = await loadFirebaseClient();
  if (!auth.currentUser) throw new Error("Unauthenticated");
  const provider = new authMod.GoogleAuthProvider();
  provider.setCustomParameters({ prompt: "select_account" });
  return await authMod.linkWithPopup(auth.currentUser, provider);
}

export async function unlinkPhoneProviderWeb() {
  const { auth, authMod } = await loadFirebaseClient();
  const user = auth.currentUser;
  if (!user) throw new Error("Unauthenticated");
  const nonPhone = (user.providerData || []).map((p) => p.providerId).filter((id) => id && id !== "firebase" && id !== "phone");
  if (nonPhone.length === 0) {
    throw new Error("Link a Google account before unlinking your mobile number so you keep sign-in access.");
  }
  await authMod.unlink(user, "phone");
  return user;
}

export async function checkPhoneHashAvailableWeb(uid, phoneHash) {
  if (!phoneHash || phoneHash.length !== 64) throw new Error("Invalid phone hash");
  const { db, fsMod } = await loadFirebaseClient();
  try {
    const snap = await fsMod.getDoc(fsMod.doc(db, "phone_links", phoneHash));
    if (!snap.exists()) return true;
    return snap.data()?.ownerUid === uid;
  } catch (err) {
    if (String(err?.code || "").includes("permission-denied")) {
      return false;
    }
    throw err;
  }
}

async function claimPhoneLinkInternalWeb(uid, phoneHash, phoneMasked, countryDialCode, linkedVia, previousHash = null) {
  const { db, fsMod } = await loadFirebaseClient();
  if (previousHash && previousHash !== phoneHash && previousHash.length === 64) {
    try {
      await fsMod.deleteDoc(fsMod.doc(db, "phone_links", previousHash));
    } catch {
      // Ignore cleanup errors
    }
  }
  const ref = fsMod.doc(db, "phone_links", phoneHash);
  const snap = await fsMod.getDoc(ref);
  const nowTs = fsMod.serverTimestamp();
  if (!snap.exists()) {
    await fsMod.setDoc(ref, {
      phoneHash,
      ownerUid: uid,
      phoneMasked: String(phoneMasked || "").slice(0, 32),
      countryCode: String(countryDialCode || "+880").slice(0, 8),
      linkedVia: String(linkedVia || "PHONE_LINK").slice(0, 40),
      createdAt: nowTs,
      updatedAt: nowTs
    });
  } else if (snap.data()?.ownerUid === uid) {
    await fsMod.updateDoc(ref, {
      phoneMasked: String(phoneMasked || "").slice(0, 32),
      countryCode: String(countryDialCode || "+880").slice(0, 8),
      linkedVia: String(linkedVia || "PHONE_LINK").slice(0, 40),
      updatedAt: nowTs
    });
  } else {
    throw new Error("This mobile number is already linked to another account.");
  }
}

export async function finalizePhoneLinkWeb(uid, e164, dialCode, linkedVia = "PHONE_LINK", previousHash = null) {
  const { auth, db, fsMod } = await loadFirebaseClient();
  const norm = normalizeAndValidatePhone(e164, dialCode);
  if (!norm.valid) throw new Error(norm.errorEn || "Invalid phone number");
  const phoneHash = await computePhoneHashHex(norm.e164);

  await claimPhoneLinkInternalWeb(uid, phoneHash, norm.masked, norm.countryDialCode, linkedVia, previousHash);

  const providers = (auth.currentUser?.providerData || [])
    .map((p) => p.providerId)
    .filter((id) => id && id !== "firebase")
    .concat("phone");
  const uniqueProviders = Array.from(new Set(providers)).slice(0, 10);

  await fsMod.updateDoc(fsMod.doc(db, "users", uid), {
    phoneMasked: norm.masked,
    phoneHash,
    phoneVerified: true,
    authProviders: uniqueProviders,
    updatedAt: fsMod.serverTimestamp()
  });

  await writeAuditLogWeb(uid, {
    action: linkedVia === "PHONE_UPDATE" ? "PHONE_UPDATE" : "PHONE_LINK",
    module: "IDENTITY",
    targetRef: norm.masked,
    summary: `Verified mobile identity updated (${norm.masked})`
  });

  return { phoneMasked: norm.masked, phoneHash, authProviders: uniqueProviders };
}

export async function finalizePhoneUnlinkWeb(uid, previousHash = "") {
  const { auth, db, fsMod } = await loadFirebaseClient();
  if (previousHash && previousHash.length === 64) {
    try {
      await fsMod.deleteDoc(fsMod.doc(db, "phone_links", previousHash));
    } catch {
      // Ignore if absent
    }
  }
  const providers = Array.from(
    new Set(
      (auth.currentUser?.providerData || [])
        .map((p) => p.providerId)
        .filter((id) => id && id !== "firebase" && id !== "phone")
    )
  ).slice(0, 10);

  await fsMod.updateDoc(fsMod.doc(db, "users", uid), {
    phoneMasked: "",
    phoneHash: "",
    phoneVerified: false,
    authProviders: providers,
    updatedAt: fsMod.serverTimestamp()
  });

  await writeAuditLogWeb(uid, {
    action: "PHONE_UNLINK",
    module: "IDENTITY",
    targetRef: "phone",
    summary: "Unlinked verified mobile number from account"
  });
  return { authProviders: providers };
}

export async function updateMobileMetadataWeb(uid, e164, dialCode, linkedVia = "PHONE_UPDATE", previousHash = null) {
  const { db, fsMod } = await loadFirebaseClient();
  const norm = normalizeAndValidatePhone(e164, dialCode);
  if (!norm.valid) throw new Error(norm.errorEn || "Invalid phone number");
  const phoneHash = await computePhoneHashHex(norm.e164);

  await claimPhoneLinkInternalWeb(uid, phoneHash, norm.masked, norm.countryDialCode, linkedVia, previousHash);

  await fsMod.updateDoc(fsMod.doc(db, "users", uid), {
    phoneMasked: norm.masked,
    phoneHash,
    phoneVerified: true,
    updatedAt: fsMod.serverTimestamp()
  });

  await writeAuditLogWeb(uid, {
    action: linkedVia,
    module: "IDENTITY",
    targetRef: norm.masked,
    summary: `Mobile identity updated (${norm.masked})`
  });

  return { phoneMasked: norm.masked, phoneHash };
}

export async function ensureUserProfile(user) {
  const { db, fsMod } = await loadFirebaseClient();
  const ref = fsMod.doc(db, "users", user.uid);
  const snap = await fsMod.getDoc(ref);
  const providers = Array.from(
    new Set((user.providerData || []).map((p) => p.providerId).filter((id) => id && id !== "firebase"))
  ).slice(0, 10);
  const normPhone = user.phoneNumber ? normalizeAndValidatePhone(user.phoneNumber, "+880") : null;
  const phoneHash = normPhone?.valid ? await computePhoneHashHex(normPhone.e164) : "";
  const phoneMasked = normPhone?.valid ? normPhone.masked : "";

  if (snap.exists()) {
    const existing = snap.data();
    const updates = {
      authProviders: providers,
      updatedAt: fsMod.serverTimestamp()
    };
    if (user.email && !existing.email) {
      updates.email = String(user.email).slice(0, 120);
    }
    if (normPhone?.valid && existing.phoneHash !== phoneHash) {
      updates.phoneMasked = phoneMasked;
      updates.phoneHash = phoneHash;
      updates.phoneVerified = true;
      await claimPhoneLinkInternalWeb(user.uid, phoneHash, phoneMasked, normPhone.countryDialCode, "PHONE_LOGIN", existing.phoneHash || null);
    }
    await fsMod.updateDoc(ref, updates);
    return { id: snap.id, ...existing, ...updates };
  }
  const nowTs = fsMod.serverTimestamp();
  const payload = {
    userId: user.uid,
    displayName: (user.displayName || phoneMasked || "Admin User").slice(0, 80),
    email: (user.email || "").slice(0, 120),
    phoneMasked,
    phoneHash,
    phoneVerified: Boolean(normPhone?.valid),
    authProviders: providers,
    role: "ADMIN",
    workspaceName: "Central Register",
    workspaceLabel: "CENTRAL",
    language: "bn",
    themeMode: "LIGHT",
    openingBalancePaisa: 0,
    mfaEnabled: false,
    notifyTasks: true,
    notifyDeadlines: true,
    notifyBackup: true,
    notifySync: true,
    notifyDocs: true,
    notifyWorkflow: true,
    notifyMaintenance: true,
    notifyCertificates: true,
    retentionDays: 365,
    sessionTimeoutMinutes: 60,
    createdAt: nowTs,
    updatedAt: nowTs
  };
  await fsMod.setDoc(ref, payload);
  if (normPhone?.valid) {
    await claimPhoneLinkInternalWeb(user.uid, phoneHash, phoneMasked, normPhone.countryDialCode, "PHONE_LOGIN", null);
  }
  return { id: user.uid, ...payload };
}

export async function watchWorkspaceCollections(uid, handlers) {
  const { db, fsMod } = await loadFirebaseClient();
  const primarySpecs = [
    ["workspaces", "admin_workspaces", 25],
    ["documents", "documents", 50],
    ["reports", "admin_reports", 40],
    ["notes", "notes", 50],
    ["notifications", "notifications", 40]
  ];
  const secondarySpecs = [
    ["meetings", "meetings", 35],
    ["activities", "activities", 35],
    ["transactions", "financial_transactions", 40],
    ["decisions", "decisions", 35],
    ["libraryBooks", "library_books", 60],
    ["auditLogs", "audit_logs", 35],
    ["backupRecords", "backup_records", 35],
    ["systemLogs", "system_logs", 35],
    ["aiSessions", "ai_assistant_sessions", 25],
    ["certificateTemplates", "certificate_templates", 40],
    ["certificateApplications", "certificate_applications", 50],
    ["certificateApprovals", "certificate_approvals", 80],
    ["certificates", "certificates", 60],
    ["certificateVersions", "certificate_versions", 80],
    ["certificateAuditLogs", "certificate_audit_logs", 60]
  ];

  const unsubscribers = [];
  let closed = false;

  const subscribeList = (specs) => {
    for (const [key, colName, cap] of specs) {
      if (closed) break;
      const q = fsMod.query(
        fsMod.collection(db, "users", uid, colName),
        fsMod.orderBy("createdAt", "desc"),
        fsMod.limit(cap)
      );
      const unsub = fsMod.onSnapshot(
        q,
        (snapshot) => {
          const rows = snapshot.docs.map((d) => ({ id: d.id, ...d.data() }));
          handlers.onCollectionUpdate(key, rows);
        },
        (err) => handlers.onError?.(key, err)
      );
      unsubscribers.push(unsub);
    }
  };

  subscribeList(primarySpecs);
  const timer = setTimeout(() => {
    if (!closed) subscribeList(secondarySpecs);
  }, 300);

  return () => {
    closed = true;
    clearTimeout(timer);
    unsubscribers.forEach((unsub) => unsub());
  };
}

export async function loadMoreCollectionWeb(uid, colName, nextLimit = 100) {
  const { db, fsMod } = await loadFirebaseClient();
  const safeLimit = Math.max(10, Math.min(500, Number(nextLimit || 100)));
  const q = fsMod.query(
    fsMod.collection(db, "users", uid, colName),
    fsMod.orderBy("createdAt", "desc"),
    fsMod.limit(safeLimit)
  );
  const snapshot = await fsMod.getDocs(q);
  return snapshot.docs.map((d) => ({ id: d.id, ...d.data() }));
}

function sanitizeId(raw, prefix = "item") {
  const clean = String(raw || "").replace(/[^a-zA-Z0-9_-]/g, "_");
  return clean && clean.length >= 2 ? clean.slice(0, 120) : `${prefix}_${Date.now()}`;
}

export async function saveWorkspaceWeb(uid, wsInput) {
  const { db, fsMod } = await loadFirebaseClient();
  const id = sanitizeId(wsInput.id, "ws");
  const ref = fsMod.doc(db, "users", uid, "admin_workspaces", id);
  const existing = await fsMod.getDoc(ref);
  const nowTs = fsMod.serverTimestamp();
  const base = {
    name: String(wsInput.name || "Main Office").slice(0, 120),
    code: String(wsInput.code || "WS-MAIN").slice(0, 40),
    level: wsInput.level || "CENTRAL",
    parentWorkspaceName: String(wsInput.parentWorkspaceName || "").slice(0, 120),
    description: String(wsInput.description || "").slice(0, 500),
    deadlineDayOfMonth: Math.max(1, Math.min(28, Number(wsInput.deadlineDayOfMonth || 5))),
    weeklyDeadlineDay: wsInput.weeklyDeadlineDay || "THURSDAY",
    authorizedEmails: Array.isArray(wsInput.authorizedEmails) ? wsInput.authorizedEmails.slice(0, 30) : [],
    active: wsInput.active !== false,
    archived: Boolean(wsInput.archived),
    updatedAt: nowTs
  };
  if (existing.exists()) {
    await fsMod.updateDoc(ref, base);
  } else {
    await fsMod.setDoc(ref, { userId: uid, ...base, createdAt: nowTs });
  }
  return id;
}

export async function saveLibraryBookWeb(uid, bookInput) {
  const { db, fsMod } = await loadFirebaseClient();
  const id = sanitizeId(bookInput.id, "lib");
  const ref = fsMod.doc(db, "users", uid, "library_books", id);
  const existing = await fsMod.getDoc(ref);
  const nowTs = fsMod.serverTimestamp();
  const totalCopies = Math.max(0, Math.min(1000000, Math.round(Number(bookInput.totalCopies || 0))));
  const availableCopies = Math.max(0, Math.min(1000000, Math.round(Number(bookInput.availableCopies || 0))));
  const issuedCopies = Math.max(0, Math.min(1000000, Math.round(Number(bookInput.issuedCopies || 0))));
  const returnedCopies = Math.max(0, Math.min(1000000, Math.round(Number(bookInput.returnedCopies || 0))));
  const damagedOrMissingCopies = Math.max(0, Math.min(1000000, Math.round(Number(bookInput.damagedOrMissingCopies || 0))));
  if (availableCopies + issuedCopies + damagedOrMissingCopies > totalCopies) {
    throw new Error("Available + issued + damaged/missing copies cannot exceed total copies.");
  }
  const base = {
    title: String(bookInput.title || "Untitled Book").slice(0, 160),
    refCode: String(bookInput.refCode || bookInput.referenceCode || `BK-${Date.now().toString().slice(-4)}`).slice(0, 60),
    category: String(bookInput.category || "General Reference").slice(0, 60),
    totalCopies,
    availableCopies,
    issuedCopies,
    returnedCopies,
    damagedOrMissingCopies,
    notes: String(bookInput.notes || "").slice(0, 2000),
    workspaceId: String(bookInput.workspaceId || "default").slice(0, 60) || "default",
    archived: Boolean(bookInput.archived),
    updatedAt: nowTs
  };
  if (existing.exists()) {
    await fsMod.updateDoc(ref, base);
  } else {
    await fsMod.setDoc(ref, { userId: uid, ...base, createdAt: nowTs });
  }
  return id;
}

export async function deleteLibraryBookWeb(uid, bookId) {
  const { db, fsMod } = await loadFirebaseClient();
  await fsMod.deleteDoc(fsMod.doc(db, "users", uid, "library_books", bookId));
}

export async function saveAdminReportWeb(uid, reportInput, actorEmail = "") {
  const { db, fsMod } = await loadFirebaseClient();
  const id = sanitizeId(reportInput.id, "rpt");
  const ref = fsMod.doc(db, "users", uid, "admin_reports", id);
  const existing = await fsMod.getDoc(ref);
  const nowTs = fsMod.serverTimestamp();
  const validLevel = ["CENTRAL", "DISTRICT", "METROPOLITAN", "THANA", "WARD", "SUB_BRANCH"].includes(reportInput.reportLevel)
    ? reportInput.reportLevel
    : "CENTRAL";
  const validPeriod = ["WEEKLY", "MONTHLY", "QUARTERLY", "HALF_YEARLY", "ANNUAL", "CUSTOM"].includes(reportInput.periodType)
    ? reportInput.periodType
    : "MONTHLY";
  const validStatus = ["DRAFT", "SUBMITTED", "UNDER_REVIEW", "APPROVED", "RETURNED_FOR_CORRECTION", "ARCHIVED"].includes(reportInput.status)
    ? reportInput.status
    : "DRAFT";

  const cleanIncome = (Array.isArray(reportInput.incomeEntries) ? reportInput.incomeEntries : []).slice(0, 50).map((r) => ({
    category: String(r.category || "General").slice(0, 80),
    openingBalancePaisa: Math.max(0, Math.round(Number(r.openingBalancePaisa || 0))),
    budgetAllocationPaisa: Math.max(0, Math.round(Number(r.budgetAllocationPaisa || 0))),
    receivedAmountPaisa: Math.max(0, Math.round(Number(r.receivedAmountPaisa ?? r.amountPaisa ?? 0))),
    outstandingPaisa: Math.max(0, Math.round(Number(r.outstandingPaisa || 0))),
    receiptRef: String(r.receiptRef || "").slice(0, 60),
    notes: String(r.notes || "").slice(0, 200)
  }));
  const cleanExpense = (Array.isArray(reportInput.expenseEntries) ? reportInput.expenseEntries : []).slice(0, 50).map((r) => ({
    category: String(r.category || "General").slice(0, 80),
    amountPaisa: Math.max(0, Math.round(Number(r.amountPaisa || 0))),
    paymentDate: String(r.paymentDate || "").slice(0, 30),
    description: String(r.description || "").slice(0, 240),
    receiptRef: String(r.receiptRef || "").slice(0, 60)
  }));
  const cleanSignatures = (Array.isArray(reportInput.signatureConfigs) ? reportInput.signatureConfigs : []).slice(0, 8).map((s) => ({
    designationLabel: String(s.designationLabel || "Authorized Signatory").slice(0, 80),
    authorizedSignatory: String(s.authorizedSignatory || "").slice(0, 100),
    signatureImageRef: String(s.signatureImageRef || "").slice(0, 2500),
    signedDate: String(s.signedDate || "").slice(0, 30),
    approvalStatus: ["PENDING", "APPROVED", "REJECTED"].includes(s.approvalStatus) ? s.approvalStatus : "PENDING"
  }));

  const payload = {
    workspaceId: String(reportInput.workspaceId || "default").slice(0, 60) || "default",
    workspaceName: String(reportInput.workspaceName || "Central Register").slice(0, 120) || "Central Register",
    reportLevel: validLevel,
    periodType: validPeriod,
    periodLabel: String(reportInput.periodLabel || "").slice(0, 80),
    startDate: String(reportInput.startDate || "").slice(0, 30),
    endDate: String(reportInput.endDate || "").slice(0, 30),
    submissionDeadline: String(reportInput.submissionDeadline || "").slice(0, 30),
    title: String(reportInput.title || "Administrative Report").slice(0, 160),
    refNumber: String(reportInput.refNumber || `RPT-${Date.now().toString().slice(-5)}`).slice(0, 60),
    reportingDesk: String(reportInput.reportingDesk || "").slice(0, 80),
    preparedByRole: String(reportInput.preparedByRole || "ADMIN").slice(0, 80),
    includeBismillahHeader: Boolean(reportInput.includeBismillahHeader),
    status: validStatus,
    reviewerComments: String(reportInput.reviewerComments || "").slice(0, 1000),
    meetingsCount: Math.max(0, Math.round(Number(reportInput.meetingsCount || 0))),
    totalAggregateAttendance: Math.max(0, Math.round(Number(reportInput.totalAggregateAttendance || 0))),
    meetingHighlights: String(reportInput.meetingHighlights || "").slice(0, 2000),
    activitiesTarget: Math.max(0, Math.round(Number(reportInput.activitiesTarget || 0))),
    activitiesCompleted: Math.max(0, Math.round(Number(reportInput.activitiesCompleted || 0))),
    activityHighlights: String(reportInput.activityHighlights || "").slice(0, 2000),
    eduSessionsCount: Math.max(0, Math.round(Number(reportInput.eduSessionsCount || 0))),
    eduTarget: Math.max(0, Math.round(Number(reportInput.eduTarget || 0))),
    eduAchieved: Math.max(0, Math.round(Number(reportInput.eduAchieved || 0))),
    eduNotes: String(reportInput.eduNotes || "").slice(0, 2000),
    booksAvailable: Math.max(0, Math.round(Number(reportInput.booksAvailable || 0))),
    booksIssued: Math.max(0, Math.round(Number(reportInput.booksIssued || 0))),
    booksReturned: Math.max(0, Math.round(Number(reportInput.booksReturned || 0))),
    damagedOrMissingBooks: Math.max(0, Math.min(1000000, Math.round(Number(reportInput.damagedOrMissingBooks || 0)))),
    openingBalancePaisa: Math.max(0, Math.round(Number(reportInput.openingBalancePaisa || 0))),
    incomeEntries: cleanIncome,
    expenseEntries: cleanExpense,
    welfareAllocationPaisa: Math.max(0, Math.round(Number(reportInput.welfareAllocationPaisa || 0))),
    welfareNotes: String(reportInput.welfareNotes || "").slice(0, 1500),
    travelTripsCount: Math.max(0, Math.min(100000, Math.round(Number(reportInput.travelTripsCount || 0)))),
    travelDaysCount: Math.max(0, Math.min(100000, Math.round(Number(reportInput.travelDaysCount || 0)))),
    travelExpensePaisa: Math.max(0, Math.round(Number(reportInput.travelExpensePaisa || 0))),
    travelNotes: String(reportInput.travelNotes || "").slice(0, 2000),
    challengesFaced: String(reportInput.challengesFaced || "").slice(0, 2000),
    opportunitiesIdentified: String(reportInput.opportunitiesIdentified || "").slice(0, 2000),
    proposedActions: String(reportInput.proposedActions || reportInput.recommendationsNotes || "").slice(0, 2000),
    generalSummary: String(reportInput.generalSummary || "").slice(0, 3000),
    isRevision: Boolean(reportInput.isRevision),
    revisionNote: String(reportInput.revisionNote || "").slice(0, 500),
    attachmentRefs: (Array.isArray(reportInput.attachmentRefs) ? reportInput.attachmentRefs : []).slice(0, 20).map((x) => String(x).slice(0, 120)),
    signatureConfigs: cleanSignatures,
    updatedAt: nowTs
  };

  if (existing.exists()) {
    await fsMod.updateDoc(ref, payload);
  } else {
    await fsMod.setDoc(ref, { userId: uid, ...payload, createdAt: nowTs });
  }
  await writeAuditLogWeb(uid, {
    action: existing.exists() ? "REPORT_UPDATE" : "REPORT_CREATE",
    module: "REPORTING_ENGINE",
    targetRef: payload.refNumber,
    summary: `${existing.exists() ? "Updated" : "Created"} report ${payload.title} (${payload.status})`,
    actorEmail
  });
  return id;
}

export async function saveNoteWeb(uid, note) {
  const { db, fsMod } = await loadFirebaseClient();
  const id = sanitizeId(note.id, "note");
  const ref = fsMod.doc(db, "users", uid, "notes", id);
  const existing = await fsMod.getDoc(ref);
  const nowTs = fsMod.serverTimestamp();
  const body = {
    title: String(note.title || "Untitled Note").slice(0, 160),
    content: String(note.content || "").slice(0, 20000),
    category: String(note.category || "General").slice(0, 60),
    tags: Array.isArray(note.tags) ? note.tags.slice(0, 10) : [],
    templateName: String(note.templateName || "Classic Green").slice(0, 60),
    highlighted: Boolean(note.highlighted),
    favorite: Boolean(note.favorite),
    archived: Boolean(note.archived),
    dateLabel: String(note.dateLabel || new Date().toISOString().slice(0, 10)).slice(0, 40),
    updatedAt: nowTs
  };
  if (existing.exists()) {
    await fsMod.updateDoc(ref, body);
  } else {
    await fsMod.setDoc(ref, { userId: uid, ...body, createdAt: nowTs });
  }
  return id;
}

export async function saveDocumentWeb(uid, docInput, revisionNote = "", actorEmail = "") {
  const { db, fsMod } = await loadFirebaseClient();
  const id = sanitizeId(docInput.id, "doc");
  const ref = fsMod.doc(db, "users", uid, "documents", id);
  const existingSnap = await fsMod.getDoc(ref);
  const existing = existingSnap.exists() ? existingSnap.data() : null;

  if (existing && requiresCorrectionReason(existing, revisionNote)) {
    throw new Error("A mandatory revision/correction note is required before modifying Financial or Approved documents.");
  }

  const nowIso = new Date().toISOString().slice(0, 19).replace("T", " ");
  const nextVersion = existing ? Math.min(1000, Number(existing.versionNumber || 1) + 1) : Number(docInput.versionNumber || 1);
  const versions = Array.isArray(existing?.documentVersions) ? [...existing.documentVersions] : [];
  if (existing) {
    versions.unshift({
      versionNumber: Number(existing.versionNumber || 1),
      title: String(existing.title || ""),
      category: String(existing.category || ""),
      contentHash: String(existing.contentHash || ""),
      fileSizeBytes: Number(existing.fileSizeBytes || 0),
      editedAtLabel: nowIso,
      editedByLabel: actorEmail || "Web Admin",
      revisionReason: revisionNote || "Metadata update"
    });
  }

  const revisions = Array.isArray(existing?.revisionHistory) ? [...existing.revisionHistory] : [];
  revisions.unshift(
    `${nowIso} • v${nextVersion} • ${actorEmail || "Web"}: ${revisionNote || (existing ? "Updated" : "Initial upload")}`
  );

  const nowTs = fsMod.serverTimestamp();
  const safeFileType = ["PDF", "JPG", "JPEG", "PNG", "DOCX", "XLSX", "TXT"].includes(String(docInput.fileType || "PDF").toUpperCase())
    ? String(docInput.fileType || "PDF").toUpperCase()
    : "PDF";

  const payload = {
    title: String(docInput.title || "Document").slice(0, 160),
    category: String(docInput.category || "GENERAL_REGISTERS").slice(0, 60),
    refNumber: String(docInput.refNumber || `DOC-${Date.now().toString().slice(-6)}`).slice(0, 60),
    description: String(docInput.description || "").slice(0, 1000),
    fileType: safeFileType,
    fileSizeBytes: Math.max(0, Math.min(26214400, Number(docInput.fileSizeBytes || 0))),
    compressedSizeBytes: Math.max(0, Math.min(26214400, Number(docInput.compressedSizeBytes || docInput.fileSizeBytes || 0))),
    contentHash: String(docInput.contentHash || "").slice(0, 128),
    uriString: String(docInput.uriString || "").slice(0, 1000),
    storageRemotePath: String(docInput.storageRemotePath || "").slice(0, 300),
    workspaceId: String(docInput.workspaceId || "").slice(0, 60),
    sharedScope: ["PRIVATE", "EDITOR", "VIEWER"].includes(docInput.sharedScope) ? docInput.sharedScope : "PRIVATE",
    languageCode: ["bn", "en", "bilingual"].includes(docInput.languageCode) ? docInput.languageCode : "bn",
    approvalStatus: ["DRAFT", "SUBMITTED", "APPROVED", "ARCHIVED"].includes(docInput.approvalStatus) ? docInput.approvalStatus : "DRAFT",
    verificationCode: String(docInput.verificationCode || existing?.verificationCode || "").slice(0, 64),
    approvedByLabel: String(docInput.approvedByLabel || existing?.approvedByLabel || "").slice(0, 120),
    approvedAtLabel: String(docInput.approvedAtLabel || existing?.approvedAtLabel || "").slice(0, 40),
    versionNumber: nextVersion,
    previousVersionRef: existing ? `v${existing.versionNumber || 1}` : "",
    revisionHistory: revisions.slice(0, 50),
    documentVersions: versions.slice(0, 25),
    isFinancialLocked: Boolean(docInput.isFinancialLocked || String(docInput.category || "").includes("FINANCIAL")),
    archived: Boolean(docInput.archived),
    updatedAt: nowTs
  };

  if (existing) {
    await fsMod.updateDoc(ref, payload);
  } else {
    await fsMod.setDoc(ref, {
      userId: uid,
      uploadDate: String(docInput.uploadDate || new Date().toISOString().slice(0, 10)).slice(0, 30),
      ...payload,
      createdAt: nowTs
    });
  }

  await writeAuditLogWeb(uid, {
    action: existing ? "DOC_UPDATE" : "DOC_UPLOAD",
    module: "DOCUMENT_CENTER",
    targetRef: payload.refNumber,
    summary: `${existing ? "Updated" : "Added"} ${payload.title} (v${nextVersion})`,
    actorEmail,
    previousVersionRef: existing ? `v${existing.versionNumber || 1}` : "",
    newVersionRef: `v${nextVersion}`
  });

  if (payload.approvalStatus === "APPROVED" && payload.verificationCode) {
    await upsertPublicVerification(uid, id, payload, actorEmail);
  }

  return id;
}

export async function deleteDocumentWeb(uid, docId) {
  const { db, fsMod } = await loadFirebaseClient();
  const ref = fsMod.doc(db, "users", uid, "documents", docId);
  const snap = await fsMod.getDoc(ref);
  const data = snap.exists() ? snap.data() : null;
  await fsMod.deleteDoc(ref);
  if (data?.verificationCode) {
    try {
      await fsMod.deleteDoc(fsMod.doc(db, "public_verifications", data.verificationCode));
    } catch {
      // Ignore if not present
    }
  }
}

export async function approveAndVerifyDocumentWeb(uid, docItem, actorEmail = "") {
  const { db, fsMod } = await loadFirebaseClient();
  const code = docItem.verificationCode && docItem.verificationCode.length >= 8
    ? docItem.verificationCode
    : generateVerificationCode();
  const today = new Date().toISOString().slice(0, 10);
  const nowTs = fsMod.serverTimestamp();
  const docRef = fsMod.doc(db, "users", uid, "documents", docItem.id);

  await fsMod.updateDoc(docRef, {
    approvalStatus: "APPROVED",
    verificationCode: code,
    approvedByLabel: (actorEmail || "Authorized Admin").slice(0, 120),
    approvedAtLabel: today,
    updatedAt: nowTs
  });

  await upsertPublicVerification(
    uid,
    docItem.id,
    { ...docItem, approvalStatus: "APPROVED", verificationCode: code, approvedByLabel: actorEmail || "Authorized Admin", approvedAtLabel: today },
    actorEmail
  );

  await writeAuditLogWeb(uid, {
    action: "DOC_QR_APPROVE",
    module: "VERIFICATION",
    targetRef: code,
    summary: `Issued public QR verification ${code} for ${docItem.title}`,
    actorEmail
  });

  return code;
}

export async function revokeVerificationWeb(uid, docItem, actorEmail = "") {
  const { db, fsMod } = await loadFirebaseClient();
  const code = docItem.verificationCode;
  if (!code) return;
  const nowTs = fsMod.serverTimestamp();

  const verRef = fsMod.doc(db, "public_verifications", code);
  const verSnap = await fsMod.getDoc(verRef);
  if (verSnap.exists()) {
    await fsMod.updateDoc(verRef, {
      approvalStatus: "REVOKED",
      updatedAt: nowTs
    });
  }
  await fsMod.updateDoc(fsMod.doc(db, "users", uid, "documents", docItem.id), {
    approvalStatus: "DRAFT",
    updatedAt: nowTs
  });
  await writeAuditLogWeb(uid, {
    action: "DOC_QR_REVOKE",
    module: "VERIFICATION",
    targetRef: code,
    summary: `Revoked public verification ${code} for ${docItem.title}`,
    actorEmail
  });
}

async function upsertPublicVerification(uid, docId, docPayload, actorEmail = "") {
  const { db, fsMod } = await loadFirebaseClient();
  const code = docPayload.verificationCode;
  if (!code || code.length < 8) return;
  const ref = fsMod.doc(db, "public_verifications", code);
  const snap = await fsMod.getDoc(ref);
  const nowTs = fsMod.serverTimestamp();
  const fields = {
    publicTitle: String(docPayload.title || "Verified Document").slice(0, 160),
    docVersion: `v${docPayload.versionNumber || 1}`,
    approvalStatus: docPayload.approvalStatus === "REVOKED" ? "REVOKED" : "APPROVED",
    issueDateLabel: String(docPayload.approvedAtLabel || new Date().toISOString().slice(0, 10)).slice(0, 40),
    sha256Hash: String(docPayload.contentHash || "").slice(0, 128),
    approvingAccountLabel: String(docPayload.approvedByLabel || actorEmail || "Authorized Admin").slice(0, 120),
    updatedAt: nowTs
  };
  if (snap.exists()) {
    await fsMod.updateDoc(ref, fields);
  } else {
    await fsMod.setDoc(ref, {
      verificationCode: code,
      documentId: String(docId).slice(0, 128),
      ownerUid: uid,
      ...fields,
      createdAt: nowTs
    });
  }
}

export async function lookupPublicVerificationWeb(code) {
  const cleanCode = String(code || "").trim();
  if (!cleanCode || cleanCode.length < 8 || !/^[a-zA-Z0-9_-]+$/.test(cleanCode)) {
    return null;
  }
  const { db, fsMod } = await loadFirebaseClient();
  const snap = await fsMod.getDoc(fsMod.doc(db, "public_verifications", cleanCode));
  if (!snap.exists()) return null;
  return snap.data();
}

export async function writeAuditLogWeb(uid, entry) {
  const { db, fsMod } = await loadFirebaseClient();
  const id = sanitizeId(`aud_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`, "aud");
  await fsMod.setDoc(fsMod.doc(db, "users", uid, "audit_logs", id), {
    userId: uid,
    action: String(entry.action || "ACTION").slice(0, 60),
    module: String(entry.module || "WEB_PWA").slice(0, 60),
    targetRef: String(entry.targetRef || "").slice(0, 100),
    summary: redactSensitiveText(String(entry.summary || "Action recorded")).slice(0, 500),
    actorEmail: redactSensitiveText(String(entry.actorEmail || "")).slice(0, 120),
    previousVersionRef: String(entry.previousVersionRef || "").slice(0, 120),
    newVersionRef: String(entry.newVersionRef || "").slice(0, 120),
    createdAt: fsMod.serverTimestamp()
  });
}

export async function fetchRemoteDocument(uid, collectionName, docId) {
  const { db, fsMod } = await loadFirebaseClient();
  const snap = await fsMod.getDoc(fsMod.doc(db, "users", uid, collectionName, docId));
  return snap.exists() ? { id: snap.id, ...snap.data() } : null;
}

export async function updateProfileSettingsWeb(uid, updates, previousRole = "ADMIN", actorEmail = "") {
  const { db, fsMod } = await loadFirebaseClient();
  const ref = fsMod.doc(db, "users", uid);
  const safeRole = ["SUPER_ADMIN", "ADMIN", "EDITOR", "VIEWER"].includes(String(updates.role || "").toUpperCase())
    ? String(updates.role).toUpperCase()
    : "ADMIN";
  const payload = {
    role: safeRole,
    notifyTasks: Boolean(updates.notifyTasks ?? true),
    notifyDeadlines: Boolean(updates.notifyDeadlines ?? true),
    notifyWorkflow: Boolean(updates.notifyWorkflow ?? true),
    notifyBackup: Boolean(updates.notifyBackup ?? true),
    notifySync: Boolean(updates.notifySync ?? true),
    notifyDocs: Boolean(updates.notifyDocs ?? true),
    notifyMaintenance: Boolean(updates.notifyMaintenance ?? true),
    notifyCertificates: Boolean(updates.notifyCertificates ?? true),
    autoBackupEnabled: Boolean(updates.autoBackupEnabled ?? false),
    autoReportReminderEnabled: Boolean(updates.autoReportReminderEnabled ?? true),
    storageSoftLimitMb: Math.max(50, Math.min(1024, Number(updates.storageSoftLimitMb || 250))),
    sessionTimeoutMinutes: Math.max(5, Math.min(1440, Number(updates.sessionTimeoutMinutes || 60))),
    updatedAt: fsMod.serverTimestamp()
  };
  await fsMod.updateDoc(ref, payload);
  if (previousRole && previousRole !== safeRole) {
    await writeAuditLogWeb(uid, {
      action: "ROLE_CHANGE",
      module: "RBAC_ADMIN",
      targetRef: uid,
      summary: `Role updated from ${previousRole} to ${safeRole}`,
      actorEmail,
      previousVersionRef: previousRole,
      newVersionRef: safeRole
    });
  }
  return payload;
}

export async function logSystemEventWeb(uid, { module = "AUTOMATION", severity = "INFO", message = "", resolved = true } = {}) {
  const { db, fsMod } = await loadFirebaseClient();
  const id = sanitizeId(`syslog_${Date.now()}`, "syslog");
  const safeSev = ["INFO", "WARN", "ERROR"].includes(String(severity).toUpperCase()) ? String(severity).toUpperCase() : "INFO";
  await fsMod.setDoc(fsMod.doc(db, "users", uid, "system_logs", id), {
    userId: uid,
    module: String(module || "SYSTEM").slice(0, 60),
    severity: safeSev,
    message: redactSensitiveText(String(message || "System task recorded")).slice(0, 500),
    retryCount: 0,
    resolved: Boolean(resolved),
    createdAt: fsMod.serverTimestamp(),
    updatedAt: fsMod.serverTimestamp()
  });
  return id;
}

export async function retrySystemLogWeb(uid, logItem) {
  const { db, fsMod } = await loadFirebaseClient();
  const ref = fsMod.doc(db, "users", uid, "system_logs", logItem.id);
  await fsMod.updateDoc(ref, {
    retryCount: Math.min(100, Number(logItem.retryCount || 0) + 1),
    resolved: true,
    updatedAt: fsMod.serverTimestamp()
  });
}

export async function addDeduplicatedNotificationWeb(uid, { title, body, category = "AUTOMATION", dedupKey = "" }, existingList = []) {
  if (!deduplicateNotification(existingList, dedupKey, title, category)) {
    return false;
  }
  const { db, fsMod } = await loadFirebaseClient();
  const id = sanitizeId(`notif_${Date.now()}_${Math.random().toString(36).slice(2, 5)}`, "notif");
  const nowTs = fsMod.serverTimestamp();
  await fsMod.setDoc(fsMod.doc(db, "users", uid, "notifications", id), {
    userId: uid,
    title: String(title || "Notification").slice(0, 160),
    body: String(body || "").slice(0, 500),
    category: String(category || "AUTOMATION").toUpperCase(),
    dedupKey: String(dedupKey || "").slice(0, 120),
    read: false,
    createdAt: nowTs,
    updatedAt: nowTs
  });
  return true;
}

export async function markNotificationReadWeb(uid, notifId) {
  const { db, fsMod } = await loadFirebaseClient();
  await fsMod.updateDoc(fsMod.doc(db, "users", uid, "notifications", notifId), {
    read: true,
    updatedAt: fsMod.serverTimestamp()
  });
}

export async function markAllNotificationsReadWeb(uid, unreadIds = []) {
  const { db, fsMod } = await loadFirebaseClient();
  const cleanIds = (unreadIds || []).filter(Boolean).slice(0, 100);
  for (const id of cleanIds) {
    await fsMod.updateDoc(fsMod.doc(db, "users", uid, "notifications", id), {
      read: true,
      updatedAt: fsMod.serverTimestamp()
    });
  }
}

export async function recordBackupArtifactWeb(uid, {
  backupType = "MANUAL",
  format = "JSON",
  checksumSha256 = "",
  recordCount = 0,
  sizeBytes = 0,
  summaryNote = ""
} = {}) {
  const { db, fsMod } = await loadFirebaseClient();
  const id = sanitizeId(`bkp_${Date.now()}_${Math.random().toString(36).slice(2, 5)}`, "bkp");
  const nowTs = fsMod.serverTimestamp();
  await fsMod.setDoc(fsMod.doc(db, "users", uid, "backup_records", id), {
    userId: uid,
    backupType: String(backupType || "MANUAL").toUpperCase(),
    format: String(format || "JSON").toUpperCase(),
    checksumSha256: String(checksumSha256 || "").slice(0, 128),
    schemaVersion: 3,
    recordCount: Math.max(0, Number(recordCount || 0)),
    sizeBytes: Math.max(0, Number(sizeBytes || 0)),
    status: "VERIFIED",
    summaryNote: String(summaryNote || "Verified backup snapshot").slice(0, 300),
    createdAt: nowTs
  });
  return id;
}

export async function deleteBackupRecordWeb(uid, backupId, allRecords = []) {
  const protectedIds = new Set();
  const sorted = [...allRecords].sort((a, b) => Number(b.createdAtMillis || b.createdAt?.seconds * 1000 || 0) - Number(a.createdAtMillis || a.createdAt?.seconds * 1000 || 0));
  const lastRec = sorted.find((r) => String(r.backupType || "").toUpperCase() === "RECOVERY_POINT" && String(r.status || "").toUpperCase() === "VERIFIED");
  if (lastRec?.id) protectedIds.add(lastRec.id);
  const lastVer = sorted.find((r) => String(r.status || "").toUpperCase() === "VERIFIED");
  if (lastVer?.id) protectedIds.add(lastVer.id);
  if (allRecords.length <= 1 || protectedIds.has(backupId)) {
    throw new Error("Protected invariant: cannot delete last verified recovery point or sole verified backup.");
  }
  const { db, fsMod } = await loadFirebaseClient();
  await fsMod.deleteDoc(fsMod.doc(db, "users", uid, "backup_records", backupId));
}

export async function saveBackupRetentionProfileWeb(uid, policy = {}) {
  const { db, fsMod } = await loadFirebaseClient();
  await fsMod.updateDoc(fsMod.doc(db, "users", uid), {
    backupScheduleFrequency: ["OFF", "DAILY", "WEEKLY", "MONTHLY"].includes(String(policy.scheduleFrequency || "OFF").toUpperCase())
      ? String(policy.scheduleFrequency || "OFF").toUpperCase()
      : "OFF",
    dailyRetention: Math.max(1, Math.min(30, Number(policy.dailyCount || 7))),
    weeklyRetention: Math.max(1, Math.min(24, Number(policy.weeklyCount || 4))),
    monthlyRetention: Math.max(1, Math.min(36, Number(policy.monthlyCount || 12))),
    autoPruneBackups: Boolean(policy.autoPruneEnabled),
    updatedAt: fsMod.serverTimestamp()
  });
}

export async function restoreMissingBackupRecordsWeb(uid, parsedPayload, currentCollections = {}, actorEmail = "") {
  let restoredCount = 0;
  const existingWs = new Set((currentCollections.workspaces || []).map((w) => w.id || w.code));
  for (const w of parsedPayload.admin_workspaces || []) {
    const key = w.sourceId || w.id || w.code;
    if (!key || existingWs.has(key)) continue;
    await saveWorkspaceWeb(uid, { ...w, id: key });
    restoredCount += 1;
  }

  const existingDocs = new Set((currentCollections.documents || []).map((d) => `${d.refNumber || ""}|${d.title || ""}`));
  for (const d of parsedPayload.documents || []) {
    const key = `${d.refNumber || ""}|${d.title || ""}`;
    if (!d.title || existingDocs.has(key)) continue;
    await saveDocumentWeb(uid, d, "Restored from verified Web JSON backup", actorEmail);
    restoredCount += 1;
  }

  const existingNotes = new Set((currentCollections.notes || []).map((n) => `${n.title || ""}|${n.dateLabel || ""}`));
  for (const n of parsedPayload.notes || []) {
    const key = `${n.title || ""}|${n.dateLabel || ""}`;
    if (!n.title || existingNotes.has(key)) continue;
    await saveNoteWeb(uid, n);
    restoredCount += 1;
  }

  const existingBooks = new Set((currentCollections.libraryBooks || []).map((b) => `${b.refCode || b.referenceCode || ""}|${b.title || ""}`));
  for (const b of parsedPayload.library_books || []) {
    const key = `${b.refCode || b.referenceCode || ""}|${b.title || ""}`;
    if (!b.title || existingBooks.has(key)) continue;
    await saveLibraryBookWeb(uid, b);
    restoredCount += 1;
  }

  const existingReports = new Set((currentCollections.reports || []).map((r) => `${r.refNumber || ""}|${r.title || ""}`));
  for (const r of parsedPayload.admin_reports || []) {
    const key = `${r.refNumber || ""}|${r.title || ""}`;
    if (!r.title || existingReports.has(key)) continue;
    await saveAdminReportWeb(uid, r, actorEmail);
    restoredCount += 1;
  }

  await writeAuditLogWeb(uid, {
    action: "BACKUP_RESTORE",
    module: "BACKUP_MANAGER",
    targetRef: String(parsedPayload.checksumSha256 || "").slice(0, 16),
    summary: `Non-destructive restore imported ${restoredCount} missing records cleanly`,
    actorEmail
  });
  return restoredCount;
}

export async function deleteAccountDataWeb(uid) {
  const { auth, db, fsMod, authMod } = await loadFirebaseClient();
  const user = auth.currentUser;
  if (!user || user.uid !== uid) {
    throw new Error("Please sign in again before deleting your cloud account.");
  }

  const docsSnap = await fsMod.getDocs(fsMod.collection(db, "users", uid, "documents"));
  for (const d of docsSnap.docs) {
    const vCode = String(d.data()?.verificationCode || "").trim();
    if (vCode.length >= 8) {
      await fsMod.deleteDoc(fsMod.doc(db, "public_verifications", vCode)).catch(() => {});
    }
  }

  const certsSnap = await fsMod.getDocs(fsMod.collection(db, "users", uid, "certificates")).catch(() => null);
  if (certsSnap) {
    for (const c of certsSnap.docs) {
      const certCode = String(c.data()?.verificationCode || "").trim();
      if (certCode.length >= 8) {
        await fsMod.deleteDoc(fsMod.doc(db, "certificate_verification", certCode)).catch(() => {});
      }
    }
  }

  const profileSnap = await fsMod.getDoc(fsMod.doc(db, "users", uid)).catch(() => null);
  const phoneHash = String(profileSnap?.data?.()?.phoneHash || "").trim();
  if (phoneHash.length === 64) {
    await fsMod.deleteDoc(fsMod.doc(db, "phone_links", phoneHash)).catch(() => {});
  }

  const deletableCollections = [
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
  ];

  for (const colName of deletableCollections) {
    const snap = await fsMod.getDocs(fsMod.collection(db, "users", uid, colName));
    for (const docItem of snap.docs) {
      await fsMod.deleteDoc(docItem.ref);
    }
  }

  await fsMod.deleteDoc(fsMod.doc(db, "users", uid));
  await authMod.deleteUser(user);
}

// --- Phase 17: Smart AI Assistant & Certificate Management Firestore Operations ---
export async function saveAiAssistantSessionWeb(uid, sessionInput) {
  const { db, fsMod } = await loadFirebaseClient();
  const id = sanitizeId(sessionInput.id, "ais");
  const ref = fsMod.doc(db, "users", uid, "ai_assistant_sessions", id);
  const existing = await fsMod.getDoc(ref);
  const nowTs = fsMod.serverTimestamp();
  const validModes = ["GUIDE", "SPELL_GRAMMAR", "REPORT_SUMMARY", "PDF_EXCEL_EXPLAIN", "FORM_VALIDATION", "GENERAL_QA"];
  const cleanTurns = (Array.isArray(sessionInput.turns) ? sessionInput.turns : []).slice(-80).map((t) => ({
    role: t.role === "assistant" ? "assistant" : "user",
    text: String(t.text || "").slice(0, 6000),
    mode: validModes.includes(t.mode) ? t.mode : "GUIDE",
    timestampLabel: String(t.timestampLabel || "").slice(0, 40),
    suggestedDraftText: String(t.suggestedDraftText || "").slice(0, 3000),
    appliedToDraft: Boolean(t.appliedToDraft)
  }));
  const base = {
    title: String(sessionInput.title || "E-Register Assistant").slice(0, 160),
    mode: validModes.includes(sessionInput.mode) ? sessionInput.mode : "GUIDE",
    language: sessionInput.language === "en" ? "en" : "bn",
    privacyConsentAccepted: Boolean(sessionInput.privacyConsentAccepted),
    turns: cleanTurns,
    lastPromptSummary: redactSensitiveText(String(sessionInput.lastPromptSummary || "")).slice(0, 500),
    archived: Boolean(sessionInput.archived),
    updatedAt: nowTs
  };
  if (existing.exists()) {
    await fsMod.updateDoc(ref, base);
  } else {
    await fsMod.setDoc(ref, { userId: uid, ...base, createdAt: nowTs });
  }
  return id;
}

export async function deleteAiAssistantSessionWeb(uid, sessionId) {
  const { db, fsMod } = await loadFirebaseClient();
  await fsMod.deleteDoc(fsMod.doc(db, "users", uid, "ai_assistant_sessions", sessionId));
}

export async function saveCertificateTemplateWeb(uid, tpl) {
  const { db, fsMod } = await loadFirebaseClient();
  const id = sanitizeId(tpl.id, "ctpl");
  const ref = fsMod.doc(db, "users", uid, "certificate_templates", id);
  const existing = await fsMod.getDoc(ref);
  const nowTs = fsMod.serverTimestamp();
  const base = {
    name: String(tpl.name || "Certificate Template").slice(0, 120),
    category: String(tpl.category || "COURSE_COMPLETION"),
    style: ["CLASSIC", "PREMIUM", "MODERN", "MINIMAL"].includes(tpl.style) ? tpl.style : "CLASSIC",
    language: ["bn", "en", "bilingual"].includes(tpl.language) ? tpl.language : "bilingual",
    titleBn: String(tpl.titleBn || "সনদপত্র").slice(0, 160),
    titleEn: String(tpl.titleEn || "Certificate").slice(0, 160),
    bodyTemplateBn: String(tpl.bodyTemplateBn || "").slice(0, 2000),
    bodyTemplateEn: String(tpl.bodyTemplateEn || "").slice(0, 2000),
    primaryColorHex: String(tpl.primaryColorHex || "#0D3B66").slice(0, 12),
    accentColorHex: String(tpl.accentColorHex || "#B8860B").slice(0, 12),
    defaultPaperSize: tpl.defaultPaperSize === "A5" ? "A5" : "A4",
    defaultOrientation: tpl.defaultOrientation === "PORTRAIT" ? "PORTRAIT" : "LANDSCAPE",
    requiredApprovalsCount: Math.max(1, Math.min(4, Math.round(Number(tpl.requiredApprovalsCount || 1)))),
    archived: Boolean(tpl.archived),
    updatedAt: nowTs
  };
  if (existing.exists()) {
    await fsMod.updateDoc(ref, base);
  } else {
    await fsMod.setDoc(ref, { userId: uid, ...base, createdAt: nowTs });
  }
  return id;
}

export async function deleteCertificateTemplateWeb(uid, templateId) {
  const { db, fsMod } = await loadFirebaseClient();
  await fsMod.deleteDoc(fsMod.doc(db, "users", uid, "certificate_templates", templateId));
}

async function writeCertificateAuditLogWeb(uid, { action, targetType = "CERTIFICATE", targetId = "", summary = "", actorLabel = "Administrator" }) {
  const { db, fsMod } = await loadFirebaseClient();
  const id = sanitizeId(`caud_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`, "caud");
  const safeType = ["APPLICATION", "APPROVAL", "CERTIFICATE", "VERSION", "TEMPLATE"].includes(targetType) ? targetType : "CERTIFICATE";
  await fsMod.setDoc(fsMod.doc(db, "users", uid, "certificate_audit_logs", id), {
    userId: uid,
    action: String(action || "ACTION").slice(0, 60),
    targetType: safeType,
    targetId: String(targetId || uid).slice(0, 128),
    summary: redactSensitiveText(String(summary || "Certificate action logged")).slice(0, 500),
    actorLabel: redactSensitiveText(String(actorLabel || "Administrator")).slice(0, 120),
    createdAt: fsMod.serverTimestamp()
  });
}

export async function submitCertificateApplicationWeb(uid, appInput, actorLabel = "Administrator") {
  const { db, fsMod } = await loadFirebaseClient();
  const id = sanitizeId(appInput.id, "capp");
  const ref = fsMod.doc(db, "users", uid, "certificate_applications", id);
  const existing = await fsMod.getDoc(ref);
  const nowTs = fsMod.serverTimestamp();
  // Note: workspaceId is allowed on create only, NOT in update affectedKeys per firestore.rules
  const updateBody = {
    templateId: String(appInput.templateId || "preset_course_completion_1").slice(0, 128),
    category: String(appInput.category || "COURSE_COMPLETION"),
    recipientDisplayName: String(appInput.recipientDisplayName || "Recipient").slice(0, 120),
    recipientOrgUnit: String(appInput.recipientOrgUnit || "").slice(0, 120),
    title: String(appInput.title || "Certificate").slice(0, 160),
    achievementSummary: String(appInput.achievementSummary || "").slice(0, 2000),
    periodLabel: String(appInput.periodLabel || "2026-12").slice(0, 60),
    sourceReportId: String(appInput.sourceReportId || "").slice(0, 128),
    eligibilityScore: Math.max(0, Math.min(100, Math.round(Number(appInput.eligibilityScore || 0)))),
    eligibilityPassed: Boolean(appInput.eligibilityPassed),
    eligibilityNotes: String(appInput.eligibilityNotes || "").slice(0, 1000),
    requiredApprovalsCount: Math.max(1, Math.min(4, Math.round(Number(appInput.requiredApprovalsCount || 1)))),
    approvalsCompletedCount: existing.exists() ? Number(existing.data()?.approvalsCompletedCount || 0) : 0,
    status: existing.exists() ? (existing.data()?.status || "PENDING") : "PENDING",
    rejectionReason: String(appInput.rejectionReason || "").slice(0, 500),
    issuedCertificateId: String(existing.exists() ? (existing.data()?.issuedCertificateId || "") : "").slice(0, 128),
    updatedAt: nowTs
  };
  if (existing.exists()) {
    await fsMod.updateDoc(ref, updateBody);
  } else {
    await fsMod.setDoc(ref, {
      userId: uid,
      workspaceId: String(appInput.workspaceId || "default").slice(0, 60) || "default",
      ...updateBody,
      status: "PENDING",
      approvalsCompletedCount: 0,
      issuedCertificateId: "",
      createdAt: nowTs
    });
  }
  await writeCertificateAuditLogWeb(uid, {
    action: existing.exists() ? "APPLICATION_UPDATED" : "APPLICATION_SUBMITTED",
    targetType: "APPLICATION",
    targetId: id,
    summary: `Submitted pending certificate application for ${updateBody.recipientDisplayName} (${updateBody.category})`,
    actorLabel
  });
  await addDeduplicatedNotificationWeb(uid, {
    title: "Certificate Pending Approval",
    body: `${updateBody.recipientDisplayName} — ${updateBody.title}`,
    category: "CERTIFICATE",
    dedupKey: `cert_submit_${id}`
  });
  return id;
}

export async function recordCertificateApprovalWeb(uid, application, approvalInput, existingApprovals = [], actorLabel = "Administrator") {
  const { db, fsMod } = await loadFirebaseClient();
  const appId = application.id;
  const approvalId = sanitizeId(approvalInput.id, "capr");
  const nowTs = fsMod.serverTimestamp();
  const today = new Date().toISOString().slice(0, 10);
  const decision = String(approvalInput.decision || "APPROVED").toUpperCase() === "REJECTED" ? "REJECTED" : "APPROVED";

  const cleanApproval = {
    applicationId: appId,
    levelIndex: Math.max(1, Math.min(4, Math.round(Number(approvalInput.levelIndex || 1)))),
    approverName: String(approvalInput.approverName || actorLabel || "Approver").slice(0, 100),
    approverDesignation: String(approvalInput.approverDesignation || "Authorized Coordinator").slice(0, 100),
    decision,
    decisionNote: String(approvalInput.decisionNote || "").slice(0, 500),
    signedDate: String(approvalInput.signedDate || today).slice(0, 30),
    signatureImageData: String(approvalInput.signatureImageData || "").slice(0, 15500),
    updatedAt: nowTs
  };

  await fsMod.setDoc(fsMod.doc(db, "users", uid, "certificate_approvals", approvalId), {
    userId: uid,
    ...cleanApproval,
    createdAt: nowTs
  });

  const combined = [...(existingApprovals || []).filter((a) => a.applicationId === appId && a.id !== approvalId), { id: approvalId, ...cleanApproval }];
  const approvedCount = Math.min(4, combined.filter((a) => a.decision === "APPROVED").length);
  const hasRejected = combined.some((a) => a.decision === "REJECTED");
  const reqCount = Math.max(1, Math.min(4, Number(application.requiredApprovalsCount || 1)));
  const nextStatus = hasRejected ? "REJECTED" : (approvedCount >= reqCount ? "APPROVED" : "PENDING");

  await fsMod.updateDoc(fsMod.doc(db, "users", uid, "certificate_applications", appId), {
    approvalsCompletedCount: approvedCount,
    status: nextStatus,
    rejectionReason: hasRejected ? String(cleanApproval.decisionNote || "Rejected during review").slice(0, 500) : "",
    updatedAt: nowTs
  });

  await writeCertificateAuditLogWeb(uid, {
    action: decision === "REJECTED" ? "APPLICATION_REJECTED" : "APPROVAL_SIGNED",
    targetType: "APPROVAL",
    targetId: appId,
    summary: `${cleanApproval.approverName} (${cleanApproval.approverDesignation}) recorded ${decision} (Level ${cleanApproval.levelIndex})`,
    actorLabel
  });
  await addDeduplicatedNotificationWeb(uid, {
    title: decision === "REJECTED" ? "Certificate Rejected" : "Certificate Approval Recorded",
    body: `${application.recipientDisplayName || "Recipient"} • Status: ${nextStatus} (${approvedCount}/${reqCount})`,
    category: "CERTIFICATE",
    dedupKey: `cert_review_${appId}_${nextStatus}_${approvedCount}`
  });
  return { approvalId, nextStatus, approvedCount };
}

export async function issueApprovedCertificateWeb(uid, {
  application,
  approvals = [],
  template = null,
  existingCertificatesCount = 0,
  language = "bilingual",
  actorLabel = "Administrator"
}) {
  const gate = canIssueCertificateApplication(application, approvals);
  if (!gate.ok) {
    throw new Error(gate.reasonEn);
  }
  const { db, fsMod } = await loadFirebaseClient();
  const certId = sanitizeId(`cert_${Date.now()}`, "cert");
  const today = new Date().toISOString().slice(0, 10);
  const year = today.slice(0, 4) || "2026";
  const certNo = generateCertificateNumber(existingCertificatesCount, year);
  const certCode = generateCertCode();
  const appApprovals = approvals
    .filter((a) => a.applicationId === application.id && String(a.decision || "").toUpperCase() === "APPROVED")
    .sort((a, b) => Number(a.levelIndex || 1) - Number(b.levelIndex || 1))
    .slice(0, 4);

  const signatures = appApprovals.map((a) => ({
    levelIndex: Math.max(1, Math.min(4, Number(a.levelIndex || 1))),
    approverName: String(a.approverName || "Approver").slice(0, 100),
    approverDesignation: String(a.approverDesignation || "Coordinator").slice(0, 100),
    signedDate: String(a.signedDate || today).slice(0, 30),
    signatureImageData: String(a.signatureImageData || "").slice(0, 15500)
  }));

  const digest = await computeCertificateDigest({
    certificateNumber: certNo,
    verificationCode: certCode,
    recipientDisplayName: application.recipientDisplayName,
    category: application.category,
    title: application.title,
    issuingDate: today,
    approverCount: signatures.length
  });

  const nowTs = fsMod.serverTimestamp();
  const langSafe = ["bn", "en", "bilingual"].includes(language) ? language : "bilingual";
  const certPayload = {
    userId: uid,
    workspaceId: String(application.workspaceId || "default").slice(0, 60) || "default",
    applicationId: application.id,
    templateId: String(application.templateId || template?.id || "preset_course_completion_1").slice(0, 128),
    certificateNumber: certNo,
    verificationCode: certCode,
    category: application.category,
    recipientDisplayName: String(application.recipientDisplayName || "Recipient").slice(0, 120),
    recipientOrgUnit: String(application.recipientOrgUnit || "").slice(0, 120),
    title: String(application.title || "Certificate").slice(0, 160),
    description: String(application.achievementSummary || "").slice(0, 2000),
    periodLabel: String(application.periodLabel || "").slice(0, 60),
    issuingDate: today,
    language: langSafe,
    issuedFromApprovalCount: signatures.length,
    approverSignatures: signatures,
    sha256Digest: digest,
    status: "ISSUED",
    revokedReason: "",
    supersededByCertId: "",
    createdAt: nowTs,
    updatedAt: nowTs
  };
  await fsMod.setDoc(fsMod.doc(db, "users", uid, "certificates", certId), certPayload);

  // Initial immutable-paired customization version v1
  const verId = `${certId}_v1`;
  await fsMod.setDoc(fsMod.doc(db, "users", uid, "certificate_versions", verId), {
    userId: uid,
    certificateId: certId,
    versionNumber: 1,
    style: template?.style || "CLASSIC",
    language: langSafe,
    paperSize: template?.defaultPaperSize === "A5" ? "A5" : "A4",
    orientation: template?.defaultOrientation === "PORTRAIT" ? "PORTRAIT" : "LANDSCAPE",
    primaryColorHex: String(template?.primaryColorHex || "#0D3B66").slice(0, 12),
    accentColorHex: String(template?.accentColorHex || "#B8860B").slice(0, 12),
    borderStyle: "DOUBLE_GOLD",
    fontStyle: "SERIF_CLASSIC",
    sealStyle: "EMBLEM_GOLD",
    customSubtitle: "E-Register Verified Credential",
    headerNote: "E-Register",
    footerNote: "Verified via E-Register QR Ledger",
    showQrCode: true,
    showSignatures: true,
    createdAt: nowTs,
    updatedAt: nowTs
  });

  await fsMod.setDoc(fsMod.doc(db, "certificate_verification", certCode), {
    certCode,
    certificateNumber: certNo,
    certificateId: certId,
    ownerUid: uid,
    recipientLabel: String(application.recipientDisplayName || "Verified Recipient").slice(0, 120),
    category: application.category,
    title: String(application.title || "Certificate").slice(0, 160),
    issuingDate: today,
    status: "VALID",
    sha256Digest: digest,
    createdAt: nowTs,
    updatedAt: nowTs
  });

  await fsMod.updateDoc(fsMod.doc(db, "users", uid, "certificate_applications", application.id), {
    status: "ISSUED",
    issuedCertificateId: certId,
    updatedAt: nowTs
  });

  await writeCertificateAuditLogWeb(uid, {
    action: "CERTIFICATE_ISSUED",
    targetType: "CERTIFICATE",
    targetId: certId,
    summary: `Issued ${certNo} (${certCode}) for ${certPayload.recipientDisplayName}`,
    actorLabel
  });
  await addDeduplicatedNotificationWeb(uid, {
    title: `Certificate Issued: ${certNo}`,
    body: `${certPayload.recipientDisplayName} • Verification Code: ${certCode}`,
    category: "CERTIFICATE",
    dedupKey: `cert_issued_${certId}`
  });

  return { certId, certNo, certCode, digest };
}

export async function saveCertificateCustomVersionWeb(uid, certificateId, versionInput, existingVersions = [], actorLabel = "Administrator") {
  const { db, fsMod } = await loadFirebaseClient();
  const sameCert = (existingVersions || []).filter((v) => v.certificateId === certificateId);
  const nextNum = Math.min(500, sameCert.reduce((m, v) => Math.max(m, Number(v.versionNumber || 1)), 0) + 1);
  const verId = `${certificateId}_v${nextNum}`;
  const nowTs = fsMod.serverTimestamp();
  await fsMod.setDoc(fsMod.doc(db, "users", uid, "certificate_versions", verId), {
    userId: uid,
    certificateId,
    versionNumber: nextNum,
    style: ["CLASSIC", "PREMIUM", "MODERN", "MINIMAL"].includes(versionInput.style) ? versionInput.style : "CLASSIC",
    language: ["bn", "en", "bilingual"].includes(versionInput.language) ? versionInput.language : "bilingual",
    paperSize: versionInput.paperSize === "A5" ? "A5" : "A4",
    orientation: versionInput.orientation === "PORTRAIT" ? "PORTRAIT" : "LANDSCAPE",
    primaryColorHex: String(versionInput.primaryColorHex || "#0D3B66").slice(0, 12),
    accentColorHex: String(versionInput.accentColorHex || "#B8860B").slice(0, 12),
    borderStyle: String(versionInput.borderStyle || "DOUBLE_GOLD").slice(0, 40),
    fontStyle: String(versionInput.fontStyle || "SERIF_CLASSIC").slice(0, 40),
    sealStyle: String(versionInput.sealStyle || "EMBLEM_GOLD").slice(0, 40),
    customSubtitle: String(versionInput.customSubtitle || "E-Register Verified Credential").slice(0, 200),
    headerNote: String(versionInput.headerNote || "E-Register").slice(0, 200),
    footerNote: String(versionInput.footerNote || "Verified via E-Register QR Ledger").slice(0, 200),
    showQrCode: versionInput.showQrCode !== false,
    showSignatures: versionInput.showSignatures !== false,
    createdAt: nowTs,
    updatedAt: nowTs
  });

  await writeCertificateAuditLogWeb(uid, {
    action: "VERSION_CUSTOMIZED",
    targetType: "VERSION",
    targetId: certificateId,
    summary: `Saved visual customization v${nextNum} (${versionInput.style}, ${versionInput.paperSize} ${versionInput.orientation})`,
    actorLabel
  });
  return { verId, versionNumber: nextNum };
}

export async function updateCertificateStatusWeb(uid, cert, newStatus, reason = "", actorLabel = "Administrator") {
  const { db, fsMod } = await loadFirebaseClient();
  const safeStatus = ["ISSUED", "REVOKED", "SUPERSEDED"].includes(newStatus) ? newStatus : "REVOKED";
  const nowTs = fsMod.serverTimestamp();
  await fsMod.updateDoc(fsMod.doc(db, "users", uid, "certificates", cert.id), {
    status: safeStatus,
    revokedReason: String(reason || "").slice(0, 500),
    updatedAt: nowTs
  });
  if (cert.verificationCode && cert.verificationCode.length >= 8) {
    const verStatus = safeStatus === "ISSUED" ? "VALID" : safeStatus;
    const verRef = fsMod.doc(db, "certificate_verification", cert.verificationCode);
    const snap = await fsMod.getDoc(verRef);
    if (snap.exists()) {
      await fsMod.updateDoc(verRef, { status: verStatus, updatedAt: nowTs });
    }
  }
  await writeCertificateAuditLogWeb(uid, {
    action: `CERTIFICATE_${safeStatus}`,
    targetType: "CERTIFICATE",
    targetId: cert.id,
    summary: `Updated certificate ${cert.certificateNumber} status to ${safeStatus}${reason ? `: ${reason}` : ""}`,
    actorLabel
  });
  await addDeduplicatedNotificationWeb(uid, {
    title: `Certificate ${safeStatus}: ${cert.certificateNumber}`,
    body: `${cert.recipientDisplayName || "Recipient"}${reason ? ` • ${reason}` : ""}`,
    category: "CERTIFICATE",
    dedupKey: `cert_status_${cert.id}_${safeStatus}`
  });
}

export async function lookupCertificateVerificationWeb(certCode) {
  const cleanCode = String(certCode || "").trim();
  if (!cleanCode || cleanCode.length < 8 || !/^[a-zA-Z0-9_-]+$/.test(cleanCode)) {
    return null;
  }
  const { db, fsMod } = await loadFirebaseClient();
  const snap = await fsMod.getDoc(fsMod.doc(db, "certificate_verification", cleanCode));
  if (!snap.exists()) return null;
  return snap.data();
}



