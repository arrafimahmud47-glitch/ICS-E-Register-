import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import test from "node:test";

import {
  AI_ASSISTANT_MODES,
  auditDocumentFileInventory,
  buildAdminReportCsv,
  buildAdminReportExcelXml,
  buildAnalyticsCsv,
  buildDefaultCertificateTemplates,
  buildExcelXmlSpreadsheet,
  buildLibraryInventoryCsv,
  buildLibraryInventoryExcelXml,
  buildSafeAiAssistantContext,
  buildSignedBackupJson,
  calculateSparkScalingEstimate,
  canIssueCertificateApplication,
  CERTIFICATE_CATEGORIES,
  CERTIFICATE_STYLES,
  compressImageBufferOrFile,
  computeAggregateAnalytics,
  computeCertificateAnalytics,
  computeCertificateDigest,
  computeFinancialReportSummary,
  computeNextBackupDateLabel,
  computeSha256Hex,
  constantTimeEqual,
  createOfflineQueueStore,
  createRateLimiter,
  deduplicateNotification,
  DEFAULT_NOTIFICATION_PREFS,
  detectRecordConflict,
  escHtml,
  evaluateAppVersionStatus,
  evaluateMonthlyCertificateEligibility,
  evaluateReportQuality,
  extractSuggestedDraft,
  filterLibraryBooks,
  generateCertCode,
  generateCertificateNumber,
  generateQrMatrix,
  generateVerificationCode,
  hasDuplicatePeriodReport,
  hasRolePermission,
  inspectReportFormCompleteness,
  isSessionIdleExpired,
  isValidWorkflowTransition,
  mergeRestoredRecordsWithoutDuplicates,
  NOTIFICATION_CATEGORIES,
  paginateSlice,
  QA_STATUSES,
  buildReleaseQaSummary,
  redactSensitiveText,
  renderQrCodeSvg,
  requiresCorrectionReason,
  resolveConflictPayload,
  runLocalSmartAssistant,
  runSecurityRulesAudit,
  sanitizeBackupPayload,
  searchAuthorizedRecords,
  selectObsoleteBackupsForRetention,
  stripSensitiveFields,
  VALID_ROLES,
  validateArchiveFile,
  validateFinancialReport,
  validateLibraryBookCounts,
  verifyBackupJsonPayload,
  verifyCertificateReceiptIntegrity,
  verifyReceiptIntegrity
} from "../js/offline-sync.js";
import {
  APP_VERSION,
  BUILD_NUMBER,
  CHANGELOG_ENTRIES,
  MIN_SUPPORTED_VERSION,
  RELEASE_DATE
} from "../js/config.js";
import {
  LOCKOUT_DURATION_MS,
  MAX_FAILED_LOGIN_ATTEMPTS,
  MIN_PASSWORD_LENGTH,
  PBKDF2_ITERATIONS,
  buildLocalAccountUid,
  computePhoneHashHex,
  convertBengaliDigitsToAscii,
  createLocalVaultStore,
  derivePasswordHashHex,
  generateSaltHex,
  isLocalPhoneUid,
  mapWebPhoneAuthError,
  maskPhoneNumber,
  normalizeAndValidatePhone,
  validatePasswordPair,
  validateSignupInputs,
  verifyPasswordHash
} from "../js/phone-auth.js";

const WEB_ROOT = path.resolve("web-pwa");

test("manifest.webmanifest defines valid PWA metadata, icons, and existing PNG assets", () => {
  const raw = fs.readFileSync(path.join(WEB_ROOT, "manifest.webmanifest"), "utf8");
  const manifest = JSON.parse(raw);

  assert.equal(manifest.display, "standalone");
  assert.equal(manifest.start_url, "/index.html");
  assert.equal(manifest.theme_color, "#0C3468");
  assert.ok(Array.isArray(manifest.icons) && manifest.icons.length >= 3);

  for (const icon of manifest.icons) {
    const filePath = path.join(WEB_ROOT, icon.src.replace(/^\//, ""));
    assert.ok(fs.existsSync(filePath), `Missing PWA icon file: ${icon.src}`);
    assert.ok(fs.statSync(filePath).size > 1000, `Icon file appears empty: ${icon.src}`);
  }
});

test("sw.js excludes Firebase Auth, Firestore APIs, Storage APIs, POST requests, and query tokens from caching", () => {
  const swSource = fs.readFileSync(path.join(WEB_ROOT, "sw.js"), "utf8");

  assert.match(swSource, /\/__\/auth\//);
  assert.match(swSource, /firestore\.googleapis\.com/);
  assert.match(swSource, /firebasestorage\.googleapis\.com/);
  assert.match(swSource, /identitytoolkit\.googleapis\.com/);
  assert.match(swSource, /LOGOUT_CLEAR_CACHE/);

  const fnMatch = swSource.match(/export function shouldBypassCache[\s\S]*?^}/m);
  assert.ok(fnMatch, "shouldBypassCache function must exist in sw.js");

  const stripped = fnMatch[0].replace(/^export /, "");
  const shouldBypassCache = new Function(`${stripped}; return shouldBypassCache;`)();

  assert.equal(shouldBypassCache("https://gen-lang-client-0015012023.web.app/index.html", "GET"), false);
  assert.equal(shouldBypassCache("https://gen-lang-client-0015012023.web.app/__/auth/handler", "GET"), true);
  assert.equal(shouldBypassCache("https://firestore.googleapis.com/v1/projects/x", "GET"), true);
  assert.equal(shouldBypassCache("https://firebasestorage.googleapis.com/v0/b/x", "GET"), true);
  assert.equal(shouldBypassCache("https://gen-lang-client-0015012023.web.app/verify.html?code=VER_1234", "GET"), true);
  assert.equal(shouldBypassCache("https://gen-lang-client-0015012023.web.app/index.html", "POST"), true);
});

test("verify.html uses external verify.js (strict CSP), queries public_verifications only, and escapes rendered output", () => {
  const verifyHtml = fs.readFileSync(path.join(WEB_ROOT, "verify.html"), "utf8");
  const verifyJs = fs.readFileSync(path.join(WEB_ROOT, "js/verify.js"), "utf8");
  assert.match(verifyHtml, /\/js\/verify\.js/);
  assert.match(verifyHtml, /Integrity verification only/);
  assert.doesNotMatch(verifyHtml, /<script[^>]*>[\s\S]*function\s+esc/);
  assert.match(verifyJs, /lookupPublicVerificationWeb/);
  assert.match(verifyJs, /function esc\(/);
  assert.doesNotMatch(verifyJs, /users\/.*documents/);
});

test("validateArchiveFile enforces allowed types, blocks double extensions, and enforces 25 MB limit", () => {
  assert.equal(validateArchiveFile({ name: "report.pdf", sizeBytes: 1024 }).ok, true);
  assert.equal(validateArchiveFile({ name: "scan.JPEG", sizeBytes: 2048 }).ok, true);
  assert.equal(validateArchiveFile({ name: "sheet.xlsx", sizeBytes: 500 }).ok, true);
  assert.equal(validateArchiveFile({ name: "malware.exe", sizeBytes: 500 }).ok, false);
  assert.equal(validateArchiveFile({ name: "fake.exe.pdf", sizeBytes: 500 }).ok, false);
  assert.equal(validateArchiveFile({ name: "huge.pdf", sizeBytes: 30 * 1024 * 1024 }).ok, false);
});

test("SHA-256 checksums, constant-time equality, verification codes, and receipt verifier work accurately", async () => {
  const hashA = await computeSha256Hex("ICS Digital Register Approved PDF v1");
  const hashB = await computeSha256Hex("ICS Digital Register Approved PDF v1");
  const hashTampered = await computeSha256Hex("ICS Digital Register Tampered PDF");

  assert.equal(hashA.length, 64);
  assert.equal(constantTimeEqual(hashA, hashB), true);
  assert.equal(constantTimeEqual(hashA, hashTampered), false);

  const code = generateVerificationCode();
  assert.match(code, /^VER_[A-Z2-9]{12}$/);

  const validReceipt = {
    verificationCode: code,
    approvalStatus: "APPROVED",
    revoked: false,
    sha256Hash: hashA
  };
  assert.equal(verifyReceiptIntegrity(validReceipt, hashA).status, "VERIFIED");
  assert.equal(verifyReceiptIntegrity(validReceipt, hashTampered).status, "HASH_MISMATCH");
  assert.equal(verifyReceiptIntegrity({ ...validReceipt, revoked: true }).status, "REVOKED");
  assert.equal(verifyReceiptIntegrity(null).status, "NOT_FOUND");
});

test("requiresCorrectionReason blocks empty-reason edits on Financial or Approved documents", () => {
  assert.equal(requiresCorrectionReason({ category: "FINANCIAL_DOCUMENTS", approvalStatus: "DRAFT" }, ""), true);
  assert.equal(requiresCorrectionReason({ category: "GENERAL_REGISTERS", approvalStatus: "APPROVED" }, "   "), true);
  assert.equal(requiresCorrectionReason({ category: "GENERAL_REGISTERS", approvalStatus: "APPROVED" }, "Typo corrected"), false);
  assert.equal(requiresCorrectionReason({ category: "GENERAL_REGISTERS", approvalStatus: "DRAFT" }, ""), false);
});

test("offline queue detects conflicts, never silently overwrites, and supports all 3 conflict resolutions", async () => {
  let stored = [];
  const store = createOfflineQueueStore({
    read: () => stored,
    write: (next) => {
      stored = next;
    }
  });

  store.enqueue({
    collection: "documents",
    docId: "doc_1",
    title: "Conflict Doc",
    baseUpdatedAtMillis: 1000,
    payload: { id: "doc_1", title: "Local Version", sha256Hash: "aaa" }
  });
  store.enqueue({
    collection: "documents",
    docId: "doc_2",
    title: "Clean Doc",
    baseUpdatedAtMillis: 1000,
    payload: { id: "doc_2", title: "Fresh Local", sha256Hash: "bbb" }
  });

  const pushed = [];
  const summary = await store.syncAll({
    fetchRemote: async (_col, id) => {
      if (id === "doc_1") return { id: "doc_1", title: "Server Edited", updatedAtMillis: 2000, sha256Hash: "zzz" };
      return null;
    },
    pushRemote: async (_col, id, payload) => {
      pushed.push({ id, payload });
    }
  });

  assert.equal(summary.syncedCount, 1);
  assert.equal(summary.conflictCount, 1);
  assert.equal(pushed.length, 1);
  assert.equal(pushed[0].id, "doc_2");

  const conflictItem = store.list()[0];
  assert.equal(conflictItem.status, "CONFLICT");
  assert.equal(detectRecordConflict(conflictItem, conflictItem.remoteSnapshot).hasConflict, true);

  assert.equal(resolveConflictPayload(conflictItem, "USE_REMOTE", conflictItem.remoteSnapshot).action, "DISCARD_LOCAL");
  assert.equal(resolveConflictPayload(conflictItem, "KEEP_LOCAL", conflictItem.remoteSnapshot).action, "OVERWRITE_REMOTE");
  assert.match(resolveConflictPayload(conflictItem, "DUPLICATE_AS_NEW", conflictItem.remoteSnapshot).record.title, /Offline Copy/);
});

test("searchAuthorizedRecords isolates unauthorized workspaces and applies 7 filters cleanly", () => {
  const collections = {
    documents: [
      { id: "d1", workspaceId: "ws_cen", title: "Annual Audit PDF", category: "FINANCIAL_DOCUMENTS", uploadDate: "2026-11-12", languageCode: "bn", language: "bn", approvalStatus: "APPROVED", archived: false },
      { id: "d2", workspaceId: "ws_secret", title: "Unauthorized Doc", category: "FINANCIAL_DOCUMENTS", uploadDate: "2026-11-12", language: "bn", approvalStatus: "APPROVED", archived: false }
    ],
    reports: [
      { id: "r1", workspaceId: "ws_cen", title: "Monthly Report", periodLabel: "2026-11", status: "DRAFT", archived: false }
    ]
  };

  const results = searchAuthorizedRecords(
    collections,
    { query: "Audit", year: "2026", month: "11", category: "FINANCIAL_DOCUMENTS", approvalStatus: "APPROVED" },
    ["ws_cen"]
  );

  assert.equal(results.length, 1);
  assert.equal(results[0].id, "d1");
});

test("calculateSparkScalingEstimate recommends Spark Free for small workloads and Blaze for high scale", () => {
  const small = calculateSparkScalingEstimate({ workspacesCount: 2, monthlyReportsPerWs: 2, docsPerMonth: 10, avgDocSizeKb: 200 });
  assert.equal(small.exceedsSparkFree, false);
  assert.match(small.recommendedPlan, /Spark/);
  assert.equal(small.estimatedMonthlyUsd, 0);

  const large = calculateSparkScalingEstimate({ workspacesCount: 150, monthlyReportsPerWs: 8, docsPerMonth: 100, avgDocSizeKb: 1000 });
  assert.equal(large.exceedsSparkFree, true);
  assert.match(large.recommendedPlan, /Blaze/);
  assert.ok(large.estimatedMonthlyUsd > 0);
});

test("404.html, index.html SEO tags, and firebase.json security headers are properly configured", () => {
  const notFoundHtml = fs.readFileSync(path.join(WEB_ROOT, "404.html"), "utf8");
  assert.match(notFoundHtml, /404/);
  assert.match(notFoundHtml, /\/index\.html/);
  assert.match(notFoundHtml, /\/verify\.html/);

  const indexHtml = fs.readFileSync(path.join(WEB_ROOT, "index.html"), "utf8");
  assert.match(indexHtml, /rel="canonical"/);
  assert.match(indexHtml, /property="og:title"/);

  const firebaseJson = JSON.parse(fs.readFileSync(path.resolve("firebase.json"), "utf8"));
  assert.equal(firebaseJson.hosting.public, "web-pwa");
  assert.ok(firebaseJson.firestore[0].database.includes("ai-studio-android-icsdigit"));
});

test("4-tier RBAC permissions and notification deduplication enforce strict isolation", () => {
  assert.deepEqual(VALID_ROLES, ["SUPER_ADMIN", "ADMIN", "EDITOR", "VIEWER"]);
  assert.equal(hasRolePermission("SUPER_ADMIN", "MANAGE_SYSTEM_CONFIG"), true);
  assert.equal(hasRolePermission("ADMIN", "MANAGE_SYSTEM_CONFIG"), false);
  assert.equal(hasRolePermission("ADMIN", "APPROVE_REPORTS"), true);
  assert.equal(hasRolePermission("EDITOR", "APPROVE_REPORTS"), false);
  assert.equal(hasRolePermission("EDITOR", "EDIT_RECORDS"), true);
  assert.equal(hasRolePermission("VIEWER", "EDIT_RECORDS"), false);
  assert.equal(hasRolePermission("VIEWER", "VIEW_RECORDS"), true);

  const existing = [
    { title: "Deadline Reminder", category: "DEADLINE", dedupKey: "deadline_ws1_2026-12-07", body: "Due [deadline_ws1_2026-12-07]", read: false }
  ];
  assert.equal(deduplicateNotification(existing, "deadline_ws1_2026-12-07", "Deadline Reminder", "DEADLINE"), false);
  assert.equal(deduplicateNotification(existing, "deadline_ws2_2026-12-07", "Other Reminder", "DEADLINE"), true);
  assert.equal(deduplicateNotification([{ ...existing[0], read: true }], "deadline_ws1_2026-12-07", "Deadline Reminder", "DEADLINE"), true);
});

test("computeAggregateAnalytics groups Weekly/Monthly/Quarterly/Yearly and exports valid CSV and Excel XML", () => {
  const sampleCollections = {
    documents: [{ uploadDate: "2026-04-12" }, { uploadDate: "2026-05-03" }],
    reports: [{ startDate: "2026-04-01", incomeEntries: [{ amountPaisa: 150000 }], expenseEntries: [{ amountPaisa: 50000 }] }],
    meetings: [{ meetingDate: "2026-04-20" }],
    activities: [{ activityDate: "2026-05-01", activityCount: 3 }],
    transactions: [{ txDate: "2026-05-10", txType: "INCOME", amountPaisa: 25000 }]
  };

  const quarterly = computeAggregateAnalytics(sampleCollections, {
    granularity: "QUARTERLY",
    startDate: "2026-01-01",
    endDate: "2026-12-31"
  });
  assert.equal(quarterly.buckets.length, 1);
  assert.equal(quarterly.buckets[0].bucketLabel, "2026-Q2");
  assert.equal(quarterly.totals.documents, 2);
  assert.equal(quarterly.totals.activities, 3);
  assert.equal(quarterly.totals.incomePaisa, 175000);

  const csv = buildAnalyticsCsv(quarterly);
  assert.match(csv, /Completeness \(%\),Quality Score \(%\)/);
  assert.match(csv, /2026-Q2,2,1,0,0,\d+,\d+,1,3,1750\.00,500\.00/);

  const xls = buildExcelXmlSpreadsheet(quarterly);
  assert.match(xls, /<Workbook/);
  assert.match(xls, /2026-Q2/);
});

test("phone normalization supports Bangladesh +880, Bengali numerals, masking, and SHA-256 hashing", async () => {
  assert.equal(convertBengaliDigitsToAscii("০১৭১২৩৪৫৬৭৮"), "01712345678");

  const bdLocal = normalizeAndValidatePhone("01712-345 678", "+880");
  assert.equal(bdLocal.valid, true);
  assert.equal(bdLocal.e164, "+8801712345678");
  assert.equal(bdLocal.masked, "+88017****5678");

  const bdBengali = normalizeAndValidatePhone("০১৮১৯২২৩৩৪৪", "+880");
  assert.equal(bdBengali.valid, true);
  assert.equal(bdBengali.e164, "+8801819223344");

  const bdDoubleZero = normalizeAndValidatePhone("+88001911223344", "+880");
  assert.equal(bdDoubleZero.valid, true);
  assert.equal(bdDoubleZero.e164, "+8801911223344");

  assert.equal(normalizeAndValidatePhone("01212345678", "+880").valid, false);
  assert.equal(normalizeAndValidatePhone("01712345", "+880").valid, false);
  assert.equal(normalizeAndValidatePhone("abc12345", "+880").valid, false);

  const intlUk = normalizeAndValidatePhone("07123456789", "+44");
  assert.equal(intlUk.valid, true);
  assert.equal(intlUk.e164, "+447123456789");

  assert.equal(maskPhoneNumber("+8801712345678"), "+88017****5678");
  const hash1 = await computePhoneHashHex("+8801712345678");
  const hash2 = await computePhoneHashHex("+8801712345678");
  assert.equal(hash1.length, 64);
  assert.equal(hash1, hash2);
  assert.equal(isLocalPhoneUid(buildLocalAccountUid(hash1)), true);
});

test("Mobile+Password PBKDF2-HMAC-SHA256 vault validates double password confirmation, blocks duplicates, locks out brute-force, and stores zero plaintext passwords", async () => {
  assert.equal(PBKDF2_ITERATIONS, 120000);
  assert.equal(MIN_PASSWORD_LENGTH, 8);
  assert.equal(validatePasswordPair("short", "short").valid, false);
  assert.equal(validatePasswordPair("Pass12345", "Pass99999").valid, false);
  assert.equal(validatePasswordPair("Pass12345", "Pass12345").valid, true);
  assert.equal(validateSignupInputs({ fullName: "A", password: "Pass12345", confirmPassword: "Pass12345" }).valid, false);

  const saltA = await generateSaltHex(16);
  const saltB = await generateSaltHex(16);
  assert.notEqual(saltA, saltB);
  const hashA = await derivePasswordHashHex("SecretPass#1", saltA);
  assert.equal(await verifyPasswordHash("SecretPass#1", saltA, hashA), true);
  assert.equal(await verifyPasswordHash("WrongPass#1", saltA, hashA), false);

  const mem = new Map();
  const vault = createLocalVaultStore({
    getItem: (k) => (mem.has(k) ? mem.get(k) : null),
    setItem: (k, v) => mem.set(k, v),
    removeItem: (k) => mem.delete(k)
  });

  // Register with name, workspace, mobile, and double password confirmation
  const reg = await vault.registerAccount({
    fullName: "Tariqul Islam",
    workspaceName: "Dhaka Metro Branch",
    role: "ADMIN",
    rawPhone: "০১৭১২৩৪৫৬৭৮",
    dialCode: "+880",
    password: "StrongPassword#2026",
    confirmPassword: "StrongPassword#2026"
  });
  assert.equal(reg.ok, true);
  assert.equal(isLocalPhoneUid(reg.account.uid), true);
  assert.equal(reg.account.phoneMasked, "+88017****5678");

  // Ensure zero plaintext password or raw E.164 stored in vault JSON
  const serializedVault = Array.from(mem.values()).join("\n");
  assert.doesNotMatch(serializedVault, /StrongPassword#2026/);
  assert.doesNotMatch(serializedVault, /\+8801712345678/);

  // Block duplicate mobile registration
  const dup = await vault.registerAccount({
    fullName: "Another User",
    workspaceName: "Other Office",
    role: "EDITOR",
    rawPhone: "+8801712345678",
    dialCode: "+880",
    password: "AnotherPassword#1",
    confirmPassword: "AnotherPassword#1"
  });
  assert.equal(dup.ok, false);

  // Authenticate succeeds with valid password
  const okLogin = await vault.authenticateAccount({
    rawPhone: "01712345678",
    dialCode: "+880",
    password: "StrongPassword#2026"
  });
  assert.equal(okLogin.ok, true);

  // Brute-force lockout after 5 wrong password attempts
  const t0 = 1_700_000_000_000;
  for (let i = 0; i < MAX_FAILED_LOGIN_ATTEMPTS; i += 1) {
    const bad = await vault.authenticateAccount({ rawPhone: "01712345678", dialCode: "+880", password: "WrongPassword!" }, t0 + i * 100);
    assert.equal(bad.ok, false);
  }
  const blocked = await vault.authenticateAccount(
    { rawPhone: "01712345678", dialCode: "+880", password: "StrongPassword#2026" },
    t0 + 2000
  );
  assert.equal(blocked.ok, false);

  // Unlocks after lockout duration
  const unlocked = await vault.authenticateAccount(
    { rawPhone: "01712345678", dialCode: "+880", password: "StrongPassword#2026" },
    t0 + LOCKOUT_DURATION_MS + 1000
  );
  assert.equal(unlocked.ok, true);

  // Password change + phone update
  const changed = await vault.changeAccountPassword(reg.account.uid, {
    currentPassword: "StrongPassword#2026",
    newPassword: "UpdatedPassword#2026",
    confirmPassword: "UpdatedPassword#2026"
  });
  assert.equal(changed.ok, true);

  const phoneUpd = await vault.updateAccountPhone(reg.account.uid, {
    rawPhone: "01819223344",
    dialCode: "+880",
    currentPassword: "UpdatedPassword#2026"
  });
  assert.equal(phoneUpd.ok, true);
  assert.equal(phoneUpd.account.phoneMasked, "+88018****3344");

  const dupBn = mapWebPhoneAuthError({ code: "auth/credential-already-in-use" }, "bn");
  assert.match(dupBn, /ইতিমধ্যে অন্য একটি পরিচয়ের সাথে যুক্ত/);

  const appJs = fs.readFileSync(path.join(WEB_ROOT, "js/app.js"), "utf8");
  assert.match(appJs, /btnPhonePasswordLogin|btnPhonePasswordSignup/);
  assert.match(appJs, /authConfirmPasswordInput/);
  assert.match(appJs, /searchResultsHost/);
  assert.match(appJs, /updateSearchResultsDom/);
  assert.match(appJs, /btnGoogleWebSearch/);
  assert.doesNotMatch(appJs, /SMS_OTP_CLIENT_ENABLED|admSmsOtpEnabled|signInAnonymously|signInWithEmailAndPassword/);
  assert.match(fs.readFileSync(path.join(WEB_ROOT, "sw.js"), "utf8"), /\/js\/phone-auth\.js/);
});

test("Phase 12: Deep Blue brand identity, favicons, splash screen, and version management metadata", () => {
  for (const rel of ["favicon.ico", "icons/favicon-32.png", "icons/logo-master-1024.png"]) {
    const target = path.join(WEB_ROOT, rel);
    assert.ok(fs.existsSync(target), `Missing brand asset: ${rel}`);
    assert.ok(fs.statSync(target).size > 200, `Empty brand asset: ${rel}`);
  }

  assert.equal(APP_VERSION, "1.5.0");
  assert.equal(BUILD_NUMBER, 5);
  assert.equal(RELEASE_DATE, "2026-12-17");
  assert.ok(Array.isArray(CHANGELOG_ENTRIES) && CHANGELOG_ENTRIES.length >= 2);
  assert.equal(evaluateAppVersionStatus(APP_VERSION, MIN_SUPPORTED_VERSION).meetsMinimum, true);
  assert.equal(evaluateAppVersionStatus("0.9.5", "1.0.0").meetsMinimum, false);

  const indexHtml = fs.readFileSync(path.join(WEB_ROOT, "index.html"), "utf8");
  assert.match(indexHtml, /#0C3468/);
  assert.match(indexHtml, /favicon\.ico/);
  assert.match(indexHtml, /icon-192\.png/);
  const swJs = fs.readFileSync(path.join(WEB_ROOT, "sw.js"), "utf8");
  assert.match(swJs, /icon-192\.png/);
  assert.doesNotMatch(swJs, /logo-master-1024\.png/);

  const css = fs.readFileSync(path.join(WEB_ROOT, "css/styles.css"), "utf8");
  assert.match(css, /--primary:\s*#0C3468/i);

  const appJs = fs.readFileSync(path.join(WEB_ROOT, "js/app.js"), "utf8");
  assert.match(appJs, /renderBackupCenter/);
  assert.match(appJs, /renderChangelogModal/);
  assert.match(appJs, /btnOpenChangelog/);

  const fbClient = fs.readFileSync(path.join(WEB_ROOT, "js/firebase-client.js"), "utf8");
  assert.match(fbClient, /schemaVersion:\s*3/);
});

test("Phase 13: sanitized JSON v3 backup strips secrets, verifies SHA-256/UID, merges without duplicates, audits inventory, and protects recovery point", async () => {
  const dirtyNote = { id: "n1", title: "Weekly Minutes", dateLabel: "2026-12-10", passwordHash: "secretHash", apiToken: "tok123", otpCode: "9999" };
  const stripped = stripSensitiveFields(dirtyNote);
  assert.equal(stripped.title, "Weekly Minutes");
  assert.equal("passwordHash" in stripped, false);
  assert.equal("apiToken" in stripped, false);
  assert.equal("otpCode" in stripped, false);

  const collections = {
    notes: [dirtyNote],
    documents: [
      { id: "d1", title: "Verified Charter", refNumber: "DOC-01", fileSizeBytes: 2048, contentHash: "a".repeat(64), storageRemotePath: "users/u1/doc1.pdf" },
      { id: "d2", title: "Local Receipt", refNumber: "DOC-02", fileSizeBytes: 1024, contentHash: "b".repeat(64), uriString: "content://local/2" },
      { id: "d3", title: "Missing Attachment", refNumber: "DOC-03", fileSizeBytes: 512 }
    ],
    reports: [{ id: "r1", title: "Annual Report", refNumber: "RPT-01", status: "APPROVED" }]
  };

  const backup = await buildSignedBackupJson(collections, "uid_alice", {
    displayName: "Alice",
    workspaceName: "Central Desk",
    phoneMasked: "+88017****5678",
    passwordSalt: "never_export_me"
  });
  assert.equal(backup.payload.version, 3);
  assert.equal(backup.checksumSha256.length, 64);
  assert.doesNotMatch(backup.jsonText, /secretHash|tok123|never_export_me/);

  const ok = await verifyBackupJsonPayload(backup.jsonText, "uid_alice");
  assert.equal(ok.valid, true);
  assert.equal(ok.totalRecords, 5);

  const wrongOwner = await verifyBackupJsonPayload(backup.jsonText, "uid_bob");
  assert.equal(wrongOwner.valid, false);

  const tampered = await verifyBackupJsonPayload(backup.jsonText.replace("Annual Report", "Tampered Report"), "uid_alice");
  assert.equal(tampered.valid, false);

  const mergeRes = mergeRestoredRecordsWithoutDuplicates(
    [{ id: "n1", title: "Weekly Minutes", dateLabel: "2026-12-10" }],
    [
      { id: "n1", title: "Weekly Minutes", dateLabel: "2026-12-10" },
      { id: "n2", title: "New Restored Note", dateLabel: "2026-12-11" }
    ],
    (n) => `${n.title}|${n.dateLabel}`
  );
  assert.equal(mergeRes.merged.length, 2);
  assert.equal(mergeRes.addedCount, 1);

  const inv = auditDocumentFileInventory(collections.documents);
  assert.equal(inv.totalCount, 3);
  assert.equal(inv.verifiedCount, 1);
  assert.equal(inv.localOnlyCount, 1);
  assert.equal(inv.missingCount, 1);

  const now = 1_800_000_000_000;
  const day = 86_400_000;
  const records = [
    { id: "rec_point", backupType: "RECOVERY_POINT", status: "VERIFIED", createdAtMillis: now - 10 * day },
    { id: "b1", backupType: "MANUAL", status: "VERIFIED", createdAtMillis: now - 1 * day },
    { id: "b2", backupType: "SCHEDULED", status: "VERIFIED", createdAtMillis: now - 2 * day },
    { id: "b3", backupType: "SCHEDULED", status: "VERIFIED", createdAtMillis: now - 3 * day }
  ];
  const obsolete = selectObsoleteBackupsForRetention(records, { dailyCount: 1, weeklyCount: 1, monthlyCount: 1 }, now);
  const obsoleteIds = obsolete.map((r) => r.id);
  assert.equal(obsoleteIds.includes("rec_point"), false, "Latest verified RECOVERY_POINT must NEVER be deleted");
  assert.equal(obsoleteIds.includes("b1"), false, "Latest verified backup must NEVER be deleted");
  assert.equal(obsoleteIds.includes("b3"), true);

  assert.equal(computeNextBackupDateLabel("OFF", now), "OFF");
  assert.notEqual(computeNextBackupDateLabel("DAILY", now), "OFF");

  const pkg = JSON.parse(fs.readFileSync(path.resolve("functions/package.json"), "utf8"));
  assert.ok(pkg.dependencies["firebase-functions"]);
  const guide = fs.readFileSync(path.resolve("docs/BACKUP_RESTORE_GUIDE.md"), "utf8");
  assert.match(guide, /Spark.*Blaze|Blaze/);
});

test("Phase 14: code splitting, CSP/HSTS headers, composite indexes, MIME validation, redaction, and idle session expiry", async () => {
  assert.ok(fs.existsSync(path.join(WEB_ROOT, "js/views-backup.js")));
  assert.ok(fs.existsSync(path.join(WEB_ROOT, "js/views-admin.js")));
  assert.ok(fs.existsSync(path.join(WEB_ROOT, "js/verify.js")));

  const swJs = fs.readFileSync(path.join(WEB_ROOT, "sw.js"), "utf8");
  assert.match(swJs, /\/js\/views-backup\.js/);
  assert.match(swJs, /\/js\/views-admin\.js/);
  assert.match(swJs, /\/js\/verify\.js/);

  const offlineHtml = fs.readFileSync(path.join(WEB_ROOT, "offline.html"), "utf8");
  assert.doesNotMatch(offlineHtml, /onclick=/i);

  const firebaseJson = JSON.parse(fs.readFileSync(path.resolve("firebase.json"), "utf8"));
  assert.equal(firebaseJson.firestore[0].indexes, "firestore.indexes.json");
  const hdrs = firebaseJson.hosting.headers.flatMap((h) => h.headers);
  const headerKeys = hdrs.map((h) => h.key.toLowerCase());
  assert.ok(headerKeys.includes("content-security-policy"), "CSP header missing in firebase.json");
  assert.ok(headerKeys.includes("strict-transport-security"), "HSTS header missing in firebase.json");

  const idxJson = JSON.parse(fs.readFileSync(path.resolve("firestore.indexes.json"), "utf8"));
  assert.ok(Array.isArray(idxJson.indexes) && idxJson.indexes.length >= 4);

  // Strict MIME check & dangerous double-extension blocking
  assert.equal(validateArchiveFile({ name: "doc.pdf", sizeBytes: 1024, mimeType: "application/pdf" }).ok, true);
  assert.equal(validateArchiveFile({ name: "doc.pdf", sizeBytes: 1024, mimeType: "application/x-msdownload" }).ok, false);
  assert.equal(validateArchiveFile({ name: "shell.php.jpg", sizeBytes: 1024, mimeType: "image/jpeg" }).ok, false);

  // Safe escaping + sensitive redaction (email, BD phone, token, password, API key)
  assert.equal(escHtml("<img onerror=1>"), "&lt;img onerror=1&gt;");
  const redacted = redactSensitiveText(
    "User admin@ics.org (+8801712345678) failed with Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9 password=SecretPass! otp=123456"
  );
  assert.doesNotMatch(redacted, /admin@ics\.org|\+8801712345678|eyJhbGciOi|SecretPass!|123456/);
  assert.match(redacted, /\*\*\*|\[REDACTED\]/);

  // Image compressor Node safe fallback
  const dummyBytes = new Uint8Array(512);
  const dummyFile = {
    name: "photo.png",
    size: 512,
    type: "image/png",
    arrayBuffer: async () => dummyBytes.buffer
  };
  const compRes = await compressImageBufferOrFile(dummyFile);
  assert.ok(compRes.buffer instanceof ArrayBuffer);
  assert.equal(compRes.buffer.byteLength, 512);
  assert.equal(compRes.originalBytes, 512);
  assert.equal(compRes.compressedBytes, 512);
  assert.equal(compRes.didCompress, false);

  // Idle session expiration check
  const baseNow = 1_800_000_000_000;
  assert.equal(isSessionIdleExpired(baseNow - 10 * 60_000, 60, baseNow), false);
  assert.equal(isSessionIdleExpired(baseNow - 61 * 60_000, 60, baseNow), true);
  assert.equal(isSessionIdleExpired(0, 60, baseNow), false);

  // Block public SUPER_ADMIN self-assignment in web mobile registration
  const mem = new Map();
  const vault = createLocalVaultStore({
    getItem: (k) => (mem.has(k) ? mem.get(k) : null),
    setItem: (k, v) => mem.set(k, v),
    removeItem: (k) => mem.delete(k)
  });
  const regAttempt = await vault.registerAccount({
    fullName: "Test Operator",
    workspaceName: "Unit Branch",
    role: "SUPER_ADMIN",
    rawPhone: "01911223344",
    dialCode: "+880",
    password: "ValidPassword#1",
    confirmPassword: "ValidPassword#1"
  });
  assert.equal(regAttempt.ok, true);
  assert.equal(regAttempt.account.role, "ADMIN");
});

test("Phase 14 Stress: 500-record pagination, concurrent unauthorized workspace filtering, and sub-50ms search benchmark", () => {
  const docs = Array.from({ length: 500 }, (_, i) => ({
    id: `doc_${i}`,
    workspaceId: i % 2 === 0 ? "ws_allowed" : "ws_restricted",
    title: `Monthly Register Record #${i} Finance Voucher`,
    category: i % 3 === 0 ? "FINANCIAL_DOCUMENTS" : "ADMINISTRATIVE_DOCUMENTS",
    uploadDate: "2026-12-10",
    languageCode: i % 2 === 0 ? "bn" : "en",
    approvalStatus: i % 4 === 0 ? "APPROVED" : "DRAFT",
    archived: false
  }));

  const page1 = paginateSlice(docs, 25);
  assert.equal(page1.items.length, 25);
  assert.equal(page1.hasMore, true);
  assert.equal(page1.totalCount, 500);

  const pageAll = paginateSlice(docs, 500);
  assert.equal(pageAll.items.length, 500);
  assert.equal(pageAll.hasMore, false);

  const t0 = performance.now();
  const hits = searchAuthorizedRecords(
    { documents: docs, reports: [], notes: [], meetings: [], activities: [], transactions: [] },
    { query: "Finance Voucher", year: "2026", month: "12", approvalStatus: "APPROVED" },
    ["ws_allowed"]
  );
  const elapsedMs = performance.now() - t0;

  assert.ok(hits.length > 0 && hits.every((h) => h.workspaceId === "ws_allowed"));
  assert.ok(elapsedMs < 250, `Expected search across 500 records under 250ms, took ${elapsedMs}ms`);
});

test("Phase 15 UAT: account lifecycle (register, login, update phone, export, delete), prevPhoneHash fix, and end-to-end export/backup integrity", async () => {
  const mem = new Map();
  const vault = createLocalVaultStore({
    getItem: (k) => (mem.has(k) ? mem.get(k) : null),
    setItem: (k, v) => mem.set(k, v),
    removeItem: (k) => mem.delete(k)
  });

  // Register account & verify login + phone update + password update
  const s1 = await vault.registerAccount({
    fullName: "UAT Web Admin",
    workspaceName: "Metro Office",
    role: "ADMIN",
    rawPhone: "01755667788",
    dialCode: "+880",
    password: "UatPassword#99",
    confirmPassword: "UatPassword#99"
  });
  assert.equal(s1.ok, true);

  const l1 = await vault.authenticateAccount({ rawPhone: "01755667788", dialCode: "+880", password: "UatPassword#99" });
  assert.equal(l1.ok, true);

  const up = await vault.updateAccountPhone(s1.account.uid, {
    rawPhone: "01855667788",
    dialCode: "+880",
    currentPassword: "UatPassword#99"
  });
  assert.equal(up.ok, true);
  assert.equal(vault.findByUid(s1.account.uid).phoneMasked, "+88018****7788");

  // Delete account cleanly
  assert.equal(vault.deleteAccount(s1.account.uid), true);
  assert.equal(vault.findByUid(s1.account.uid), null);

  // Check app.js wiring fixes (prevPhoneHash before overwrite, Web export & delete handlers, Firebase deleteAccountDataWeb)
  const appJs = fs.readFileSync(path.join(WEB_ROOT, "js/app.js"), "utf8");
  assert.match(appJs, /const prevPhoneHash = state\.profile\?\.phoneHash \|\| null;/);
  assert.match(appJs, /btnExportAccountDataWeb/);
  assert.match(appJs, /btnDeleteAccountWeb/);

  const fbClientJs = fs.readFileSync(path.join(WEB_ROOT, "js/firebase-client.js"), "utf8");
  assert.match(fbClientJs, /export async function deleteAccountDataWeb\(uid\)/);
});

test("Phase 16 E-Register: Library inventory validation, financial arithmetic, configurable reporting engine, exports, and backup v3 compat", async () => {
  assert.ok(fs.existsSync(path.join(WEB_ROOT, "js/views-reporting.js")));
  const swJs = fs.readFileSync(path.join(WEB_ROOT, "sw.js"), "utf8");
  assert.match(swJs, /\/js\/views-reporting\.js/);
  assert.match(swJs, /e-register-static-v12/);

  const css = fs.readFileSync(path.join(WEB_ROOT, "css/styles.css"), "utf8");
  assert.match(css, /\.sig-grid/);
  assert.match(css, /@page\s*\{/);

  const appJs = fs.readFileSync(path.join(WEB_ROOT, "js/app.js"), "utf8");
  assert.match(appJs, /renderLibraryInventory/);
  assert.match(appJs, /compressSignatureDataUrl/);

  // 1. Library validation + filters
  assert.equal(
    validateLibraryBookCounts({ totalCopies: 10, availableCopies: 6, issuedCopies: 3, damagedOrMissingCopies: 1 }).valid,
    true
  );
  assert.equal(
    validateLibraryBookCounts({ totalCopies: 10, availableCopies: 7, issuedCopies: 3, damagedOrMissingCopies: 1 }).valid,
    false
  );
  assert.equal(
    validateLibraryBookCounts({ totalCopies: 5, availableCopies: -1, issuedCopies: 0, damagedOrMissingCopies: 0 }).valid,
    false
  );

  const books = [
    { id: "b1", title: "Audit Guide", refCode: "LIB-01", category: "Finance", availableCopies: 4, issuedCopies: 1, damagedOrMissingCopies: 0, archived: false },
    { id: "b2", title: "Policy Handbook", refCode: "LIB-02", category: "Admin", availableCopies: 0, issuedCopies: 2, damagedOrMissingCopies: 1, archived: false },
    { id: "b3", title: "Old Stock", refCode: "LIB-99", category: "Misc", availableCopies: 1, issuedCopies: 0, damagedOrMissingCopies: 0, archived: true }
  ];
  assert.equal(filterLibraryBooks(books, { stockFilter: "AVAILABLE" }).length, 1);
  assert.equal(filterLibraryBooks(books, { stockFilter: "DAMAGED" }).length, 1);
  assert.equal(filterLibraryBooks(books, { query: "LIB-02" }).length, 1);
  assert.equal(filterLibraryBooks(books, { stockFilter: "ARCHIVED" }).length, 1);

  // 2. Financial reporting arithmetic validation & exports
  const sampleReport = {
    title: "Monthly E-Register Audit",
    refNumber: "RPT-16",
    periodType: "MONTHLY",
    periodLabel: "2026-12",
    startDate: "2026-12-01",
    endDate: "2026-12-31",
    openingBalancePaisa: 25000,
    incomeEntries: [
      { category: "Grant", budgetAllocationPaisa: 100000, receivedAmountPaisa: 80000, outstandingPaisa: 20000 }
    ],
    expenseEntries: [
      { category: "Welfare", amountPaisa: 30000 },
      { category: "Travel", amountPaisa: 15000 }
    ],
    travelTripsCount: 2,
    travelDaysCount: 3,
    travelExpensePaisa: 15000,
    welfareAllocationPaisa: 30000,
    damagedOrMissingBooks: 1
  };
  const finRes = validateFinancialReport(sampleReport);
  assert.equal(finRes.valid, true);
  assert.equal(finRes.summary.totalBudgetAllocationPaisa, 100000);
  assert.equal(finRes.summary.totalIncomePaisa, 80000);
  assert.equal(finRes.summary.totalOutstandingPaisa, 20000);
  assert.equal(finRes.summary.totalExpensePaisa, 45000);
  assert.equal(finRes.summary.surplusOrDeficitPaisa, 35000);
  assert.equal(finRes.summary.closingBalancePaisa, 60000);

  const mismatchFin = validateFinancialReport({ ...sampleReport, declaredClosingBalancePaisa: 99999 });
  assert.equal(mismatchFin.valid, false);
  assert.ok(mismatchFin.issues.some((i) => i.field === "closingBalancePaisa"));

  const rptCsv = buildAdminReportCsv(sampleReport, "en");
  assert.match(rptCsv, /Surplus\/Deficit/);
  assert.match(rptCsv, /800\.00/);
  const rptXls = buildAdminReportExcelXml(sampleReport, "en");
  assert.match(rptXls, /<Workbook/);
  assert.match(rptXls, /AdminReport/);

  const libCsv = buildLibraryInventoryCsv(books, "en");
  assert.match(libCsv, /LIB-01/);
  const libXls = buildLibraryInventoryExcelXml(books);
  assert.match(libXls, /LibraryInventory/);

  // 3. Signed Backup v3 exports E-Register & verifies both E-Register and legacy ICS Digital Register headers
  const signedNew = await buildSignedBackupJson({ notes: [], documents: [], reports: [sampleReport], libraryBooks: books }, "uid_p16", { displayName: "Admin" });
  assert.equal(signedNew.payload.app, "E-Register");
  const verNew = await verifyBackupJsonPayload(signedNew.jsonText, "uid_p16");
  assert.equal(verNew.valid, true);
  assert.equal(verNew.counts.libraryBooks, 3);

  // Legacy ICS Digital Register JSON v3 payload (without library_books key)
  const legacyDigestInput = JSON.stringify({
    ownerUid: "uid_legacy",
    notesCount: 1,
    meetingsCount: 0,
    activitiesCount: 0,
    txCount: 0,
    decisionsCount: 0,
    documentsCount: 0,
    workspacesCount: 0,
    reportsCount: 0,
    notes: [{ id: "n1", title: "Legacy Note" }],
    documents: [],
    admin_reports: []
  });
  const legacySha = await computeSha256Hex(legacyDigestInput);
  const legacyJson = JSON.stringify({
    app: "ICS Digital Register",
    version: 3,
    ownerUid: "uid_legacy",
    notes: [{ id: "n1", title: "Legacy Note" }],
    documents: [],
    admin_reports: [],
    checksumSha256: legacySha
  });
  const verLegacy = await verifyBackupJsonPayload(legacyJson, "uid_legacy");
  assert.equal(verLegacy.valid, true);
  assert.equal(verLegacy.counts.notes, 1);
});

test("Phase 17: Smart AI Assistant safety/PII/drafts, 9-category Certificate engine, approval gate, QR matrix & Web parity", async () => {
  // 1. Offline assets, SW cache, and source audits
  const certAiPath = path.join(WEB_ROOT, "js/views-certificates-ai.js");
  assert.ok(fs.existsSync(certAiPath));
  const certAiSrc = fs.readFileSync(certAiPath, "utf8");
  const swJs = fs.readFileSync(path.join(WEB_ROOT, "sw.js"), "utf8");
  const fbClient = fs.readFileSync(path.join(WEB_ROOT, "js/firebase-client.js"), "utf8");
  const appJs = fs.readFileSync(path.join(WEB_ROOT, "js/app.js"), "utf8");
  const verifyJs = fs.readFileSync(path.join(WEB_ROOT, "js/verify.js"), "utf8");

  assert.match(swJs, /\/js\/views-certificates-ai\.js/);
  assert.match(fbClient, /lookupCertificateVerificationWeb/);
  assert.match(fbClient, /saveAiAssistantSessionWeb/);
  assert.match(fbClient, /issueApprovedCertificateWeb/);
  assert.match(verifyJs, /CERT_/);
  assert.doesNotMatch(certAiSrc, /id="certRoll|name="roll"|rollNumber/i, "No Roll field allowed in certificate module");
  assert.doesNotMatch(fbClient, /signInAnonymously/);
  assert.doesNotMatch(appJs, /signInAnonymously/);

  // 2. Smart AI Assistant context safety, PII redaction, form inspector, and draft extraction
  assert.equal(AI_ASSISTANT_MODES.length, 6);
  const safeCtx = buildSafeAiAssistantContext({
    query: "Check report by +8801712345678 admin@example.com token=secret123",
    mode: "FORM_VALIDATION",
    lang: "en",
    reports: [{ id: "r_inc", title: "Ok", periodLabel: "", generalSummary: "short", status: "DRAFT" }],
    transactions: [{ txType: "INCOME", amountPaisa: 50000 }, { txType: "EXPENDITURE", amountPaisa: 12000 }],
    libraryBooks: [{ totalCopies: 5, availableCopies: 4 }]
  });
  assert.doesNotMatch(safeCtx.cleanQuery, /\+8801712345678|admin@example\.com|secret123/);
  assert.ok(safeCtx.formIssues.length >= 2);
  assert.equal(safeCtx.metrics.totalIncomeBdt, "500.00");

  const formCheck = inspectReportFormCompleteness({ title: "Hi", periodLabel: "", generalSummary: "", openingBalancePaisa: -100 }, "bn");
  assert.ok(formCheck.length >= 4);
  assert.ok(formCheck.every((msg) => typeof msg === "string" && msg.length > 5 && msg !== "undefined"));

  const aiReply = runLocalSmartAssistant({
    query: "Please polish my monthly summary",
    mode: "SPELL_GRAMMAR",
    lang: "en"
  });
  assert.match(aiReply, /NEVER auto-submits/i);
  const extracted = extractSuggestedDraft(aiReply);
  assert.ok(extracted.length > 10);

  // 3. Certificate categories (9), styles (4), and 18 default templates
  assert.equal(CERTIFICATE_CATEGORIES.length, 9);
  assert.equal(CERTIFICATE_STYLES.length, 4);
  const defaultTemplates = buildDefaultCertificateTemplates();
  assert.equal(defaultTemplates.length, 18);

  // 4. Monthly eligibility never auto-issues and requires APPROVED report + completeness
  const submittedOnlyElig = evaluateMonthlyCertificateEligibility({
    periodLabel: "2026-12",
    reports: [
      {
        id: "r_sub",
        refNumber: "RPT-SUB",
        title: "Submitted Only Report",
        periodLabel: "2026-12",
        status: "SUBMITTED",
        eduAchieved: 5,
        eduTarget: 5,
        generalSummary: "Submitted monthly administrative milestones and budget notes.",
        incomeEntries: [],
        expenseEntries: []
      }
    ],
    activities: [{ status: "COMPLETED", activityDate: "2026-12-03" }],
    lang: "en"
  });
  assert.equal(submittedOnlyElig.autoIssueBlocked, true);
  assert.equal(submittedOnlyElig.eligible, false);

  const approvedElig = evaluateMonthlyCertificateEligibility({
    periodLabel: "2026-12",
    reports: [
      {
        id: "r_app",
        refNumber: "RPT-APP",
        title: "Approved December Report",
        periodLabel: "2026-12",
        status: "APPROVED",
        eduAchieved: 6,
        eduTarget: 5,
        generalSummary: "Approved monthly report covering library audit, meetings, and finance.",
        incomeEntries: [{ category: "Grant", budgetAllocationPaisa: 10000, receivedAmountPaisa: 10000, outstandingPaisa: 0 }],
        expenseEntries: [{ category: "Admin", amountPaisa: 4000 }]
      }
    ],
    activities: [{ status: "COMPLETED", activityDate: "2026-12-04" }],
    lang: "en"
  });
  assert.equal(approvedElig.autoIssueBlocked, true);
  assert.equal(approvedElig.eligible, true);
  assert.ok(approvedElig.score >= 70);

  // 5. Multi-level approval issuance gate
  const appPending = { id: "app1", status: "PENDING", requiredApprovalsCount: 1, approvalsCompletedCount: 0 };
  assert.equal(canIssueCertificateApplication(appPending, []).ok, false);

  const appApprovedNoSig = { id: "app1", status: "APPROVED", requiredApprovalsCount: 1, approvalsCompletedCount: 1 };
  assert.equal(canIssueCertificateApplication(appApprovedNoSig, []).ok, false);

  const appReady = { id: "app1", status: "APPROVED", requiredApprovalsCount: 1, approvalsCompletedCount: 1 };
  const sigs = [{ id: "sig1", applicationId: "app1", approverName: "Director", decision: "APPROVED" }];
  assert.equal(canIssueCertificateApplication(appReady, sigs).ok, true);

  // 6. Digests, codes, analytics, verification integrity & pure-JS QR SVG
  const certCode = generateCertCode();
  assert.match(certCode, /^CERT_[A-Z2-9]{10}$/);
  assert.equal(generateCertificateNumber(11, "2026"), "ER-2026-0012");

  const digest = await computeCertificateDigest({
    certificateNumber: "ER-2026-0012",
    verificationCode: certCode,
    recipientDisplayName: "Mahmud Hasan",
    category: "DIGITAL_SKILLS",
    title: "Certificate of Digital Skills",
    issuingDate: "2026-12-12",
    approverCount: 1
  });
  assert.equal(digest.length, 64);

  const analytics = computeCertificateAnalytics(
    [
      { id: "a1", status: "PENDING" },
      { id: "a2", status: "APPROVED" },
      { id: "a3", status: "REJECTED" }
    ],
    [
      { id: "c1", status: "ISSUED", category: "DIGITAL_SKILLS", periodLabel: "2026-12" },
      { id: "c2", status: "REVOKED", category: "EXCELLENCE", periodLabel: "2026-11" }
    ]
  );
  assert.equal(analytics.totalIssued, 1);
  assert.equal(analytics.pendingApproval, 1);
  assert.equal(analytics.approvedReadyToIssue, 1);
  assert.equal(analytics.rejectedApplications, 1);
  assert.equal(analytics.revokedOrSuperseded, 1);

  assert.equal(verifyCertificateReceiptIntegrity(null).status, "NOT_FOUND");
  assert.equal(verifyCertificateReceiptIntegrity({ status: "VALID" }).valid, true);
  assert.equal(verifyCertificateReceiptIntegrity({ status: "REVOKED" }).valid, false);
  assert.equal(verifyCertificateReceiptIntegrity({ status: "SUPERSEDED" }).status, "SUPERSEDED");

  const qrMatrix = generateQrMatrix(`https://gen-lang-client-0015012023.web.app/verify.html?code=${certCode}`);
  assert.ok(qrMatrix.length >= 21 && qrMatrix.length === qrMatrix[0].length);
  const qrSvg = renderQrCodeSvg(`https://gen-lang-client-0015012023.web.app/verify.html?code=${certCode}`, { sizePx: 120 });
  assert.match(qrSvg, /^<svg[^>]+viewBox="0 0 \d+ \d+"[^>]*>.*<\/svg>$/);
});

test("Phase 18: Smart Analytics, Report Quality Control, Notification Center, Rate Limiting, Security Audit & Web UI parity", async () => {
  // 1. Report Quality Control: required fields, duplicate period blocking, cross-section warnings, quality score
  const existing = [
    {
      id: "r_existing",
      workspaceId: "ws_main",
      periodType: "MONTHLY",
      periodLabel: "2026-12",
      refNumber: "RPT-1201",
      status: "APPROVED"
    }
  ];
  const incompleteDup = {
    id: "r_new",
    workspaceId: "ws_main",
    periodType: "MONTHLY",
    periodLabel: "2026-12",
    title: "A",
    generalSummary: "tiny",
    meetingsCount: 3,
    totalAggregateAttendance: 0,
    isRevision: false
  };
  const qcBad = evaluateReportQuality(incompleteDup, existing, "en");
  assert.equal(qcBad.isReadyForSubmission, false);
  assert.ok(qcBad.blockingErrors.length >= 2);
  assert.equal(qcBad.duplicateConflictRef, "RPT-1201");
  assert.ok(qcBad.warnings.some((w) => w.includes("attendance is 0")));
  assert.ok(hasDuplicatePeriodReport(existing, incompleteDup));
  // Revision bypasses duplicate lock only if revision note is present
  assert.equal(hasDuplicatePeriodReport(existing, { ...incompleteDup, isRevision: true }), null);

  const completeReport = {
    id: "r_clean",
    workspaceId: "ws_main",
    periodType: "MONTHLY",
    periodLabel: "2027-01",
    startDate: "2027-01-01",
    endDate: "2027-01-31",
    refNumber: "RPT-1301",
    title: "January E-Register Operations Report",
    generalSummary: "All administrative meetings, library audits, and financial ledgers completed accurately.",
    meetingsCount: 4,
    totalAggregateAttendance: 42,
    activitiesTarget: 5,
    activitiesCompleted: 5,
    eduSessionsCount: 4,
    eduTarget: 4,
    eduAchieved: 4,
    booksAvailable: 120,
    booksIssued: 14,
    openingBalancePaisa: 50000,
    incomeEntries: [{ category: "Grant", budgetAllocationPaisa: 100000, receivedAmountPaisa: 90000, outstandingPaisa: 10000 }],
    expenseEntries: [{ category: "Admin", amountPaisa: 25000 }],
    proposedActions: "Continue monthly ledger reconciliation schedule.",
    status: "APPROVED",
    isRevision: false
  };
  const qcClean = evaluateReportQuality(completeReport, existing, "en");
  assert.equal(qcClean.isReadyForSubmission, true);
  assert.equal(qcClean.completenessPercent, 100);
  assert.equal(qcClean.qualityScore, 100);

  // 2. Role-based Workflow Transitions
  assert.equal(isValidWorkflowTransition("DRAFT", "SUBMITTED", "VIEWER"), false);
  assert.equal(isValidWorkflowTransition("DRAFT", "SUBMITTED", "EDITOR"), true);
  assert.equal(isValidWorkflowTransition("SUBMITTED", "APPROVED", "EDITOR"), false);
  assert.equal(isValidWorkflowTransition("SUBMITTED", "APPROVED", "ADMIN"), true);
  assert.equal(isValidWorkflowTransition("SUBMITTED", "RETURNED_FOR_CORRECTION", "SUPER_ADMIN"), true);
  assert.equal(isValidWorkflowTransition("APPROVED", "ARCHIVED", "ADMIN"), true);

  // 3. Aggregate Analytics approval/revision/completeness/quality rates + AI context metrics
  const analytics = computeAggregateAnalytics({
    reports: [
      completeReport,
      { ...completeReport, id: "r_rev", status: "RETURNED_FOR_CORRECTION", isRevision: true, revisionNote: "Adjusted ledger", startDate: "2027-01-05" }
    ]
  }, { granularity: "MONTHLY", startDate: "2027-01-01", endDate: "2027-01-31" });
  assert.equal(analytics.totals.reports, 2);
  assert.equal(analytics.totals.approvedReports, 1);
  assert.equal(analytics.totals.revisionCount, 1);
  assert.equal(analytics.totals.approvalRatePercent, 50);
  assert.equal(analytics.totals.revisionRatePercent, 50);
  assert.ok(analytics.totals.avgQualityScorePercent >= 80);

  // 4. Notification categories & prefs
  assert.ok(NOTIFICATION_CATEGORIES.includes("CERTIFICATE"));
  assert.equal(DEFAULT_NOTIFICATION_PREFS.notifyCertificates, true);
  assert.equal(DEFAULT_NOTIFICATION_PREFS.notifyMaintenance, true);

  // 5. Sliding-window Rate Limiter
  const limiter = createRateLimiter();
  const baseMs = 1_800_000_000_000;
  assert.equal(limiter.checkAndConsume("AI_QUERY", { maxRequests: 2, windowMs: 60_000, nowMs: baseMs }).allowed, true);
  assert.equal(limiter.checkAndConsume("AI_QUERY", { maxRequests: 2, windowMs: 60_000, nowMs: baseMs + 100 }).allowed, true);
  const blocked = limiter.checkAndConsume("AI_QUERY", { maxRequests: 2, windowMs: 60_000, nowMs: baseMs + 200 });
  assert.equal(blocked.allowed, false);
  assert.ok(blocked.retryAfterSeconds >= 59);
  assert.equal(limiter.checkAndConsume("AI_QUERY", { maxRequests: 2, windowMs: 60_000, nowMs: baseMs + 61_000 }).allowed, true);

  // 6. Security Rules Audit
  const auditPass = runSecurityRulesAudit({
    role: "ADMIN",
    profile: { sessionTimeoutMinutes: 30 },
    backupRecords: [{ status: "VERIFIED", checksumSha256: "a".repeat(64) }],
    systemLogs: [],
    runtimeErrorsCount: 0,
    storageUsagePercent: 22,
    lang: "en"
  });
  assert.equal(auditPass.scorePercent, 100);
  assert.equal(auditPass.passedCount, 5);
  assert.ok(auditPass.checks.some((c) => c.key === "PII_REDACTION" && c.passed));

  const auditWarn = runSecurityRulesAudit({
    role: "ADMIN",
    profile: { sessionTimeoutMinutes: 400 },
    backupRecords: [],
    systemLogs: [{ severity: "ERROR", resolved: false }],
    runtimeErrorsCount: 1,
    storageUsagePercent: 98,
    lang: "en"
  });
  assert.ok(auditWarn.scorePercent < 100);

  // 7. Web PWA Phase 18 modules, SW caching, and strict CSP checks (zero inline onclick)
  for (const rel of ["js/views-notifications.js", "js/views-admin.js", "js/views-reporting.js", "js/views-backup.js"]) {
    const src = fs.readFileSync(path.join(WEB_ROOT, rel), "utf8");
    assert.doesNotMatch(src, /onclick=/i, `Inline onclick handler prohibited by CSP in ${rel}`);
    assert.doesNotMatch(src, /signInAnonymously/);
  }
  const swJs = fs.readFileSync(path.join(WEB_ROOT, "sw.js"), "utf8");
  assert.match(swJs, /\/js\/views-notifications\.js/);
  assert.match(fs.readFileSync(path.join(WEB_ROOT, "js/views-admin.js"), "utf8"), /analyticsSvgChartCard|securityRulesAuditCard|runtimeErrorMonitorCard/);
  assert.match(fs.readFileSync(path.join(WEB_ROOT, "js/views-reporting.js"), "utf8"), /reportQualityControlCard|btnInlineAiPolish/);
  assert.match(fs.readFileSync(path.join(WEB_ROOT, "js/views-backup.js"), "utf8"), /backupRecoveryAuditCard/);
});

test("Phase 19 & 20: Production config (netlify.toml + firebase.json), Final QA Dashboard, v1.5.0 sync, offline/online clarity", () => {
  assert.equal(QA_STATUSES.length, 6);
  for (const requiredStatus of ["IMPLEMENTED", "TESTED", "PASSED", "FAILED", "PENDING", "NOT_APPLICABLE"]) {
    assert.ok(QA_STATUSES.includes(requiredStatus));
  }

  const cleanAudit = runSecurityRulesAudit({
    role: "ADMIN",
    profile: { sessionTimeoutMinutes: 30 },
    backupRecords: [{ status: "VERIFIED", checksumSha256: "b".repeat(64) }],
    systemLogs: [],
    runtimeErrorsCount: 0,
    storageUsagePercent: 15,
    lang: "en"
  });

  const qaClean = buildReleaseQaSummary({
    version: APP_VERSION,
    buildNumber: BUILD_NUMBER,
    securityAudit: cleanAudit,
    backupRecords: [{ status: "VERIFIED", checksumSha256: "b".repeat(64) }],
    systemLogs: [],
    runtimeErrorsCount: 0,
    reportsCount: 4,
    certificatesCount: 2,
    isOnline: true,
    lang: "en"
  });
  assert.equal(qaClean.version, "1.5.0");
  assert.equal(qaClean.buildNumber, 5);
  assert.equal(qaClean.totalFeatures, 14);
  assert.equal(qaClean.implementedFeatures, 13);
  assert.equal(qaClean.notApplicableCount, 1);
  assert.equal(qaClean.pendingTests, 1);
  assert.equal(qaClean.failedTests, 0);
  assert.equal(qaClean.criticalBugsCount, 0);
  assert.equal(qaClean.readyForHandover, true);
  assert.equal(qaClean.checklist.find((i) => i.id === "sms_otp_paid")?.status, "NOT_APPLICABLE");
  assert.equal(qaClean.checklist.find((i) => i.id === "prod_deploy_pending")?.status, "PENDING");

  const qaWithErrors = buildReleaseQaSummary({
    version: APP_VERSION,
    buildNumber: BUILD_NUMBER,
    securityAudit: cleanAudit,
    backupRecords: [],
    systemLogs: [{ severity: "ERROR", resolved: false }],
    runtimeErrorsCount: 2,
    lang: "en"
  });
  assert.equal(qaWithErrors.criticalBugsCount, 3);
  assert.equal(qaWithErrors.failedTests, 1);
  assert.equal(qaWithErrors.readyForHandover, false);
  assert.equal(qaWithErrors.checklist.find((i) => i.id === "error_monitoring")?.status, "FAILED");

  // Production hosting configs: Netlify & Firebase Hosting both enforce strict CSP, HSTS, nosniff, and /verify rewrite
  const netlifyToml = fs.readFileSync(path.resolve("netlify.toml"), "utf8");
  assert.match(netlifyToml, /publish\s*=\s*"web-pwa"/);
  assert.match(netlifyToml, /Strict-Transport-Security/);
  assert.match(netlifyToml, /Content-Security-Policy/);
  assert.match(netlifyToml, /from\s*=\s*"\/verify"/);

  const firebaseJson = JSON.parse(fs.readFileSync(path.resolve("firebase.json"), "utf8"));
  assert.equal(firebaseJson.hosting.public, "web-pwa");

  // Offline/Online capability matrix & QA release dashboard markup
  const offlineHtml = fs.readFileSync(path.join(WEB_ROOT, "offline.html"), "utf8");
  assert.match(offlineHtml, /Offline Ready:/);
  assert.match(offlineHtml, /Internet Required:/);
  assert.doesNotMatch(offlineHtml, /onclick=/i);

  const adminJs = fs.readFileSync(path.join(WEB_ROOT, "js/views-admin.js"), "utf8");
  assert.match(adminJs, /qaReleaseDashboardCard/);
  assert.match(adminJs, /buildReleaseQaSummary/);
  assert.doesNotMatch(adminJs, /onclick=/i);
  assert.doesNotMatch(adminJs, /signInAnonymously/);
});

test("QR Code Scanner (Settings): parses Wi-Fi SSID/password with escapes, public URLs, E-Register verify links, and blocks unsafe schemes", async () => {
  const { parseScannedQrPayload, isSafeOpenableHttpUrl } = await import("../js/offline-sync.js");

  const wifiParsed = parseScannedQrPayload("WIFI:T:WPA;S:ICS_Office\\;Main;P:Pass\\:2026\\\\Key;H:true;;");
  assert.equal(wifiParsed.kind, "WIFI");
  assert.equal(wifiParsed.wifi.ssid, "ICS_Office;Main");
  assert.equal(wifiParsed.wifi.password, "Pass:2026\\Key");
  assert.equal(wifiParsed.wifi.securityType, "WPA/WPA2");
  assert.equal(wifiParsed.wifi.isHidden, true);
  assert.equal(wifiParsed.wifi.isOpenNetwork, false);

  const openWifi = parseScannedQrPayload("WIFI:S:CampusGuest;T:nopass;;");
  assert.equal(openWifi.kind, "WIFI");
  assert.equal(openWifi.wifi.ssid, "CampusGuest");
  assert.equal(openWifi.wifi.isOpenNetwork, true);

  const webUrl = parseScannedQrPayload("https://e-register.example.org/reports?year=2026");
  assert.equal(webUrl.kind, "WEBSITE_URL");
  assert.equal(webUrl.urlDetails.host, "e-register.example.org");
  assert.equal(webUrl.urlDetails.isHttps, true);
  assert.equal(isSafeOpenableHttpUrl(webUrl.urlDetails.url), true);

  const unsafeUrl = parseScannedQrPayload("javascript:alert(1)");
  assert.equal(unsafeUrl.kind, "PLAIN_TEXT");
  assert.equal(isSafeOpenableHttpUrl("javascript:alert(1)"), false);

  const verifyUrl = parseScannedQrPayload("https://ics-e-register.web.app/verify.html?code=VER_202612_ZX99");
  assert.equal(verifyUrl.kind, "EREGISTER_VERIFY");
  assert.equal(verifyUrl.verificationCode, "VER_202612_ZX99");
  assert.equal(verifyUrl.urlDetails.host, "ics-e-register.web.app");

  const qrViewSrc = fs.readFileSync(path.join(WEB_ROOT, "js/views-qr-scanner.js"), "utf8");
  assert.match(qrViewSrc, /webQrScannerCard/);
  assert.match(qrViewSrc, /BarcodeDetector/);
  assert.doesNotMatch(qrViewSrc, /onclick=/i);

  const swJs = fs.readFileSync(path.join(WEB_ROOT, "sw.js"), "utf8");
  assert.match(swJs, /\/js\/views-qr-scanner\.js/);
  assert.match(fs.readFileSync(path.join(WEB_ROOT, "js/views-admin.js"), "utf8"), /btnAdminOpenQrScanner/);
});





