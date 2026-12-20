export const COUNTRY_DIAL_OPTIONS = Object.freeze([
  { iso: "BD", dialCode: "+880", nameBn: "বাংলাদেশ", nameEn: "Bangladesh", placeholder: "01712345678" },
  { iso: "SA", dialCode: "+966", nameBn: "সৌদি আরব", nameEn: "Saudi Arabia", placeholder: "501234567" },
  { iso: "AE", dialCode: "+971", nameBn: "সংযুক্ত আরব আমিরাত", nameEn: "UAE", placeholder: "501234567" },
  { iso: "MY", dialCode: "+60", nameBn: "মালয়েশিয়া", nameEn: "Malaysia", placeholder: "123456789" },
  { iso: "SG", dialCode: "+65", nameBn: "সিঙ্গাপুর", nameEn: "Singapore", placeholder: "81234567" },
  { iso: "GB", dialCode: "+44", nameBn: "যুক্তরাজ্য", nameEn: "United Kingdom", placeholder: "7123456789" },
  { iso: "US", dialCode: "+1", nameBn: "যুক্তরাষ্ট্র / কানাডা", nameEn: "USA / Canada", placeholder: "2025550143" },
  { iso: "IN", dialCode: "+91", nameBn: "ভারত", nameEn: "India", placeholder: "9876543210" }
]);

export const MIN_PASSWORD_LENGTH = 8;
export const PBKDF2_ITERATIONS = 120000;
export const MAX_FAILED_LOGIN_ATTEMPTS = 5;
export const LOCKOUT_DURATION_MS = 5 * 60 * 1000;
export const PHONE_PASSWORD_VAULT_KEY = "ics_phone_pw_vault_v1";
export const LOCAL_SESSION_UID_KEY = "ics_local_session_uid";
export const LOCAL_WORKSPACE_PREFIX = "ics_local_ws_";

const BD_E164_RE = /^\+8801[3-9]\d{8}$/;
const GENERIC_E164_RE = /^\+[1-9]\d{6,14}$/;

export function convertBengaliDigitsToAscii(raw = "") {
  return String(raw || "").replace(/[০-৯]/g, (ch) =>
    String(ch.charCodeAt(0) - "০".charCodeAt(0))
  );
}

export function maskPhoneNumber(e164 = "") {
  const clean = String(e164 || "").trim();
  if (clean.length <= 6) return "***";
  const prefixLen = clean.startsWith("+880") ? 6 : Math.min(4, clean.length - 4);
  const suffixLen = Math.min(4, Math.max(1, clean.length - prefixLen));
  const stars = Math.max(2, clean.length - prefixLen - suffixLen);
  return clean.slice(0, prefixLen) + "*".repeat(stars) + clean.slice(clean.length - suffixLen);
}

export async function computePhoneHashHex(e164) {
  const payload = new TextEncoder().encode(`ics_phone_v1:${String(e164 || "").trim()}`);
  if (globalThis.crypto?.subtle) {
    const digest = await globalThis.crypto.subtle.digest("SHA-256", payload);
    return Array.from(new Uint8Array(digest))
      .map((b) => b.toString(16).padStart(2, "0"))
      .join("");
  }
  const nodeCrypto = await import("node:crypto");
  return nodeCrypto.createHash("sha256").update(payload).digest("hex");
}

export function normalizeAndValidatePhone(rawInput = "", countryDialCode = "+880") {
  const ascii = convertBengaliDigitsToAscii(rawInput).trim();
  const dialDigits = convertBengaliDigitsToAscii(countryDialCode).replace(/\D/g, "");
  const dialClean = `+${dialDigits}`;

  if (dialClean.length < 2) {
    return {
      valid: false,
      e164: "",
      masked: "",
      countryDialCode: "+880",
      errorBn: "সঠিক কান্ট্রি কোড নির্বাচন করুন।",
      errorEn: "Please select a valid country code."
    };
  }

  const stripped = ascii.replace(/[\s\-().]/g, "");
  if (!stripped) {
    return {
      valid: false,
      e164: "",
      masked: "",
      countryDialCode: dialClean,
      errorBn: "মোবাইল নম্বর লিখুন।",
      errorEn: "Please enter a mobile number."
    };
  }

  if (
    /[^0-9+]/.test(stripped) ||
    (stripped.match(/\+/g) || []).length > 1 ||
    (stripped.includes("+") && !stripped.startsWith("+"))
  ) {
    return {
      valid: false,
      e164: "",
      masked: "",
      countryDialCode: dialClean,
      errorBn: "মোবাইল নম্বরে কেবল সংখ্যা এবং '+' ব্যবহার করুন।",
      errorEn: "Phone number may only contain digits and a leading '+'."
    };
  }

  let e164 = "";
  let resolvedDial = dialClean;
  if (stripped.startsWith("+")) {
    if (stripped.startsWith("+8800") && stripped.length === 15) {
      e164 = `+880${stripped.slice(5)}`;
      resolvedDial = "+880";
    } else {
      e164 = stripped;
      resolvedDial = e164.startsWith("+880") ? "+880" : dialClean;
    }
  } else if (dialClean === "+880") {
    const digits = stripped.replace(/\D/g, "");
    if (digits.startsWith("8800") && digits.length === 14) e164 = `+880${digits.slice(4)}`;
    else if (digits.startsWith("880") && digits.length === 13) e164 = `+${digits}`;
    else if (digits.startsWith("0") && digits.length === 11) e164 = `+880${digits.slice(1)}`;
    else if (digits.startsWith("1") && digits.length === 10) e164 = `+880${digits}`;
    else e164 = `+880${digits}`;
    resolvedDial = "+880";
  } else {
    const digits = stripped.replace(/\D/g, "");
    const ccDigits = dialClean.slice(1);
    let local = digits;
    if (digits.startsWith(ccDigits) && digits.length > ccDigits.length + 5) {
      local = digits.slice(ccDigits.length);
    } else if (digits.startsWith("0")) {
      local = digits.replace(/^0+/, "");
    }
    e164 = `${dialClean}${local}`;
  }

  if (resolvedDial === "+880" || e164.startsWith("+880")) {
    if (!BD_E164_RE.test(e164)) {
      return {
        valid: false,
        e164,
        masked: "",
        countryDialCode: "+880",
        errorBn: "সঠিক বাংলাদেশি মোবাইল নম্বর দিন (যেমন: 017XXXXXXXX বা +88017XXXXXXXX)।",
        errorEn: "Enter a valid Bangladesh mobile number (e.g., 017XXXXXXXX or +88017XXXXXXXX)."
      };
    }
  } else if (!GENERIC_E164_RE.test(e164)) {
    return {
      valid: false,
      e164,
      masked: "",
      countryDialCode: resolvedDial,
      errorBn: "সঠিক আন্তর্জাতিক E.164 ফরম্যাটে মোবাইল নম্বর দিন।",
      errorEn: "Enter a valid international E.164 phone number."
    };
  }

  return {
    valid: true,
    e164,
    masked: maskPhoneNumber(e164),
    countryDialCode: resolvedDial,
    errorBn: "",
    errorEn: ""
  };
}

export function buildLocalAccountUid(phoneHash = "") {
  const clean = String(phoneHash || "").replace(/[^a-f0-9]/gi, "").toLowerCase();
  if (clean.length < 16) throw new Error("Invalid phone hash");
  return `local_ph_${clean.slice(0, 20)}`;
}

export function isLocalPhoneUid(uid = "") {
  return String(uid || "").startsWith("local_ph_");
}

export function validatePasswordPair(password = "", confirmPassword = "") {
  const pw = String(password || "");
  const cpw = String(confirmPassword || "");
  if (pw.length < MIN_PASSWORD_LENGTH) {
    return {
      valid: false,
      errorBn: `পাসওয়ার্ড কমপক্ষে ${MIN_PASSWORD_LENGTH} অক্ষরের হতে হবে।`,
      errorEn: `Password must be at least ${MIN_PASSWORD_LENGTH} characters.`
    };
  }
  if (!cpw) {
    return {
      valid: false,
      errorBn: "অনুগ্রহ করে পাসওয়ার্ডটি দ্বিতীয়বার কনফার্ম করুন।",
      errorEn: "Please re-enter your password to confirm."
    };
  }
  if (pw !== cpw) {
    return {
      valid: false,
      errorBn: "দুইবার দেওয়া পাসওয়ার্ড মেলেনি।",
      errorEn: "Passwords do not match."
    };
  }
  return { valid: true, errorBn: "", errorEn: "" };
}

export function validateSignupInputs({ fullName = "", password = "", confirmPassword = "" }) {
  const cleanName = String(fullName || "").trim();
  if (cleanName.length < 2) {
    return {
      valid: false,
      errorBn: "আপনার পূর্ণ নাম লিখুন (কমপক্ষে ২ অক্ষর)।",
      errorEn: "Please enter your full name (at least 2 characters)."
    };
  }
  return validatePasswordPair(password, confirmPassword);
}

function bytesToHex(bytes) {
  return Array.from(bytes)
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

function hexToBytes(hex = "") {
  const clean = String(hex || "").trim();
  if (clean.length % 2 !== 0) return new Uint8Array(0);
  const out = new Uint8Array(clean.length / 2);
  for (let i = 0; i < out.length; i += 1) {
    out[i] = parseInt(clean.slice(i * 2, i * 2 + 2), 16) || 0;
  }
  return out;
}

export function constantTimeHexEqual(a = "", b = "") {
  const s1 = String(a || "");
  const s2 = String(b || "");
  if (!s1 || s1.length !== s2.length) return false;
  let diff = 0;
  for (let i = 0; i < s1.length; i += 1) {
    diff |= s1.charCodeAt(i) ^ s2.charCodeAt(i);
  }
  return diff === 0;
}

export async function generateSaltHex(byteLength = 16) {
  if (globalThis.crypto?.getRandomValues) {
    const arr = new Uint8Array(byteLength);
    globalThis.crypto.getRandomValues(arr);
    return bytesToHex(arr);
  }
  const nodeCrypto = await import("node:crypto");
  return nodeCrypto.randomBytes(byteLength).toString("hex");
}

export async function derivePasswordHashHex(password = "", saltHex = "") {
  const saltBytes = hexToBytes(saltHex);
  if (globalThis.crypto?.subtle) {
    const keyMaterial = await globalThis.crypto.subtle.importKey(
      "raw",
      new TextEncoder().encode(String(password || "")),
      { name: "PBKDF2" },
      false,
      ["deriveBits"]
    );
    const derivedBits = await globalThis.crypto.subtle.deriveBits(
      {
        name: "PBKDF2",
        salt: saltBytes,
        iterations: PBKDF2_ITERATIONS,
        hash: "SHA-256"
      },
      keyMaterial,
      256
    );
    return bytesToHex(new Uint8Array(derivedBits));
  }
  const nodeCrypto = await import("node:crypto");
  return nodeCrypto
    .pbkdf2Sync(String(password || ""), Buffer.from(saltBytes), PBKDF2_ITERATIONS, 32, "sha256")
    .toString("hex");
}

export async function verifyPasswordHash(password = "", saltHex = "", expectedHashHex = "") {
  if (!password || !saltHex || !expectedHashHex) return false;
  const computed = await derivePasswordHashHex(password, saltHex);
  return constantTimeHexEqual(computed, expectedHashHex);
}

function defaultStorageAdapter() {
  if (typeof globalThis !== "undefined" && globalThis.localStorage) {
    return {
      getItem: (k) => globalThis.localStorage.getItem(k),
      setItem: (k, v) => globalThis.localStorage.setItem(k, v),
      removeItem: (k) => globalThis.localStorage.removeItem(k)
    };
  }
  const mem = new Map();
  return {
    getItem: (k) => (mem.has(k) ? mem.get(k) : null),
    setItem: (k, v) => mem.set(k, String(v)),
    removeItem: (k) => mem.delete(k)
  };
}

export function createLocalVaultStore(storage = defaultStorageAdapter()) {
  const readVault = () => {
    try {
      const raw = storage.getItem(PHONE_PASSWORD_VAULT_KEY);
      if (!raw) return [];
      const parsed = JSON.parse(raw);
      return Array.isArray(parsed) ? parsed : [];
    } catch {
      return [];
    }
  };

  const writeVault = (accounts) => {
    storage.setItem(PHONE_PASSWORD_VAULT_KEY, JSON.stringify(accounts));
  };

  const findByUid = (uid) => readVault().find((a) => a.uid === uid) || null;
  const findByPhoneHash = (phoneHash) => readVault().find((a) => a.phoneHash === phoneHash) || null;

  const registerAccount = async ({
    fullName = "",
    workspaceName = "",
    role = "ADMIN",
    rawPhone = "",
    dialCode = "+880",
    password = "",
    confirmPassword = ""
  }) => {
    const signupCheck = validateSignupInputs({ fullName, password, confirmPassword });
    if (!signupCheck.valid) {
      return { ok: false, errorBn: signupCheck.errorBn, errorEn: signupCheck.errorEn };
    }
    const phone = normalizeAndValidatePhone(rawPhone, dialCode);
    if (!phone.valid) {
      return { ok: false, errorBn: phone.errorBn, errorEn: phone.errorEn };
    }
    const phoneHash = await computePhoneHashHex(phone.e164);
    const existing = readVault();
    if (existing.some((a) => a.phoneHash === phoneHash)) {
      return {
        ok: false,
        errorBn: "এই মোবাইল নম্বর দিয়ে ইতিমধ্যে একটি অ্যাকাউন্ট তৈরি করা আছে। অনুগ্রহ করে লগইন করুন।",
        errorEn: "An account already exists with this mobile number. Please sign in instead."
      };
    }
    const saltHex = await generateSaltHex(16);
    const passwordHashHex = await derivePasswordHashHex(password, saltHex);
    const now = Date.now();
    const safeRole = ["ADMIN", "EDITOR", "VIEWER"].includes(String(role || "").toUpperCase())
      ? String(role).toUpperCase()
      : "ADMIN";
    const account = {
      uid: buildLocalAccountUid(phoneHash),
      displayName: String(fullName).trim().slice(0, 80),
      workspaceName: String(workspaceName || "").trim().slice(0, 120) || "Central Register",
      role: safeRole,
      phoneHash,
      phoneMasked: phone.masked,
      countryDialCode: phone.countryDialCode,
      passwordSaltHex: saltHex,
      passwordHashHex,
      failedAttempts: 0,
      lockedUntilMs: 0,
      linkedGoogleUid: "",
      createdAtMs: now,
      lastLoginAtMs: now
    };
    writeVault(existing.concat(account));
    return { ok: true, account };
  };

  const authenticateAccount = async ({ rawPhone = "", dialCode = "+880", password = "" }, nowMs = Date.now()) => {
    const phone = normalizeAndValidatePhone(rawPhone, dialCode);
    if (!phone.valid) {
      return { ok: false, errorBn: phone.errorBn, errorEn: phone.errorEn };
    }
    if (!password) {
      return {
        ok: false,
        errorBn: "আপনার পাসওয়ার্ড লিখুন।",
        errorEn: "Please enter your password."
      };
    }
    const phoneHash = await computePhoneHashHex(phone.e164);
    const accounts = readVault();
    const idx = accounts.findIndex((a) => a.phoneHash === phoneHash);
    if (idx === -1) {
      return {
        ok: false,
        errorBn: "এই মোবাইল নম্বরে কোনো অ্যাকাউন্ট পাওয়া যায়নি। 'নতুন অ্যাকাউন্ট' ট্যাব থেকে তৈরি করুন।",
        errorEn: "No account found for this mobile number. Create one from the Sign Up tab."
      };
    }
    const acc = accounts[idx];
    if (Number(acc.lockedUntilMs || 0) > nowMs) {
      const remMin = Math.max(1, Math.ceil((acc.lockedUntilMs - nowMs) / 60000));
      return {
        ok: false,
        errorBn: `একাধিক ভুল পাসওয়ার্ডের কারণে লগইন সাময়িকভাবে বন্ধ আছে। ${remMin} মিনিট পর চেষ্টা করুন।`,
        errorEn: `Too many wrong passwords. Try again in ${remMin} minute(s).`
      };
    }
    const matched = await verifyPasswordHash(password, acc.passwordSaltHex, acc.passwordHashHex);
    if (!matched) {
      const nextFails = Number(acc.failedAttempts || 0) + 1;
      const shouldLock = nextFails >= MAX_FAILED_LOGIN_ATTEMPTS;
      const updated = {
        ...acc,
        failedAttempts: shouldLock ? 0 : nextFails,
        lockedUntilMs: shouldLock ? nowMs + LOCKOUT_DURATION_MS : 0
      };
      accounts[idx] = updated;
      writeVault(accounts);
      const remaining = MAX_FAILED_LOGIN_ATTEMPTS - nextFails;
      return {
        ok: false,
        errorBn: shouldLock
          ? "৫ বার ভুল পাসওয়ার্ড দেওয়ায় ৫ মিনিটের জন্য লগইন বন্ধ করা হয়েছে।"
          : `মোবাইল নম্বর বা পাসওয়ার্ড সঠিক নয় (আরও ${Math.max(1, remaining)} বার চেষ্টা করা যাবে)।`,
        errorEn: shouldLock
          ? "Account locked for 5 minutes after 5 failed attempts."
          : `Incorrect mobile number or password (${Math.max(1, remaining)} attempt(s) remaining).`
      };
    }
    const loggedIn = {
      ...acc,
      failedAttempts: 0,
      lockedUntilMs: 0,
      lastLoginAtMs: nowMs
    };
    accounts[idx] = loggedIn;
    writeVault(accounts);
    return { ok: true, account: loggedIn };
  };

  const changeAccountPassword = async (uid, { currentPassword = "", newPassword = "", confirmPassword = "" }) => {
    const accounts = readVault();
    const idx = accounts.findIndex((a) => a.uid === uid);
    if (idx === -1) {
      return { ok: false, errorBn: "অ্যাকাউন্ট খুঁজে পাওয়া যায়নি।", errorEn: "Account not found." };
    }
    const acc = accounts[idx];
    const okCur = await verifyPasswordHash(currentPassword, acc.passwordSaltHex, acc.passwordHashHex);
    if (!okCur) {
      return { ok: false, errorBn: "বর্তমান পাসওয়ার্ড সঠিক নয়।", errorEn: "Current password is incorrect." };
    }
    const pair = validatePasswordPair(newPassword, confirmPassword);
    if (!pair.valid) {
      return { ok: false, errorBn: pair.errorBn, errorEn: pair.errorEn };
    }
    const nextSalt = await generateSaltHex(16);
    const nextHash = await derivePasswordHashHex(newPassword, nextSalt);
    const updated = { ...acc, passwordSaltHex: nextSalt, passwordHashHex: nextHash };
    accounts[idx] = updated;
    writeVault(accounts);
    return { ok: true, account: updated };
  };

  const updateAccountPhone = async (uid, { rawPhone = "", dialCode = "+880", currentPassword = "" }) => {
    const accounts = readVault();
    const idx = accounts.findIndex((a) => a.uid === uid);
    if (idx === -1) {
      return { ok: false, errorBn: "অ্যাকাউন্ট খুঁজে পাওয়া যায়নি।", errorEn: "Account not found." };
    }
    const acc = accounts[idx];
    const okCur = await verifyPasswordHash(currentPassword, acc.passwordSaltHex, acc.passwordHashHex);
    if (!okCur) {
      return { ok: false, errorBn: "পাসওয়ার্ড সঠিক নয়।", errorEn: "Current password is incorrect." };
    }
    const phone = normalizeAndValidatePhone(rawPhone, dialCode);
    if (!phone.valid) {
      return { ok: false, errorBn: phone.errorBn, errorEn: phone.errorEn };
    }
    const newHash = await computePhoneHashHex(phone.e164);
    if (accounts.some((a) => a.uid !== uid && a.phoneHash === newHash)) {
      return {
        ok: false,
        errorBn: "এই মোবাইল নম্বরটি ইতিমধ্যে অন্য একটি অ্যাকাউন্টের সাথে যুক্ত।",
        errorEn: "This mobile number is already assigned to another account."
      };
    }
    const updated = {
      ...acc,
      phoneHash: newHash,
      phoneMasked: phone.masked,
      countryDialCode: phone.countryDialCode
    };
    accounts[idx] = updated;
    writeVault(accounts);
    return { ok: true, account: updated };
  };

  const linkMobilePasswordForGoogleUser = async ({
    googleUid,
    fullName = "",
    workspaceName = "Central Register",
    role = "ADMIN",
    rawPhone = "",
    dialCode = "+880",
    password = "",
    confirmPassword = ""
  }) => {
    const pair = validatePasswordPair(password, confirmPassword);
    if (!pair.valid) {
      return { ok: false, errorBn: pair.errorBn, errorEn: pair.errorEn };
    }
    const phone = normalizeAndValidatePhone(rawPhone, dialCode);
    if (!phone.valid) {
      return { ok: false, errorBn: phone.errorBn, errorEn: phone.errorEn };
    }
    const phoneHash = await computePhoneHashHex(phone.e164);
    const accounts = readVault();
    const dup = accounts.find((a) => a.phoneHash === phoneHash && a.linkedGoogleUid !== googleUid && a.uid !== googleUid);
    if (dup) {
      return {
        ok: false,
        errorBn: "এই মোবাইল নম্বরটি ইতিমধ্যে অন্য একটি অ্যাকাউন্টের সাথে যুক্ত।",
        errorEn: "This mobile number is already linked to another account."
      };
    }
    const saltHex = await generateSaltHex(16);
    const hashHex = await derivePasswordHashHex(password, saltHex);
    const idx = accounts.findIndex((a) => a.uid === googleUid || a.linkedGoogleUid === googleUid);
    const now = Date.now();
    const safeRole = ["SUPER_ADMIN", "ADMIN", "EDITOR", "VIEWER"].includes(String(role || "").toUpperCase())
      ? String(role).toUpperCase()
      : "ADMIN";
    const record = {
      uid: googleUid,
      displayName: String(fullName || "Admin User").trim().slice(0, 80),
      workspaceName: String(workspaceName || "Central Register").trim().slice(0, 120),
      role: safeRole,
      phoneHash,
      phoneMasked: phone.masked,
      countryDialCode: phone.countryDialCode,
      passwordSaltHex: saltHex,
      passwordHashHex: hashHex,
      failedAttempts: 0,
      lockedUntilMs: 0,
      linkedGoogleUid: googleUid,
      createdAtMs: idx >= 0 ? accounts[idx].createdAtMs : now,
      lastLoginAtMs: now
    };
    if (idx >= 0) {
      accounts[idx] = record;
    } else {
      accounts.push(record);
    }
    writeVault(accounts);
    return { ok: true, account: record };
  };

  const markLinkedGoogleUid = (localUid, googleUid) => {
    const accounts = readVault();
    const idx = accounts.findIndex((a) => a.uid === localUid);
    if (idx === -1) return null;
    const updated = { ...accounts[idx], linkedGoogleUid: googleUid };
    accounts[idx] = updated;
    writeVault(accounts);
    return updated;
  };

  const deleteAccount = (uid) => {
    const next = readVault().filter((a) => a.uid !== uid && a.linkedGoogleUid !== uid);
    writeVault(next);
    return true;
  };

  return {
    listAccounts: readVault,
    findByUid,
    findByPhoneHash,
    registerAccount,
    authenticateAccount,
    changeAccountPassword,
    updateAccountPhone,
    linkMobilePasswordForGoogleUser,
    markLinkedGoogleUid,
    deleteAccount
  };
}

export function mapWebPhoneAuthError(err, lang = "bn") {
  const code = String(err?.code || "").toLowerCase();
  const bn = lang === "bn";
  if (code === "auth/credential-already-in-use") {
    return bn
      ? "এই অ্যাকাউন্টটি ইতিমধ্যে অন্য একটি পরিচয়ের সাথে যুক্ত।"
      : "This credential is already linked to another existing account.";
  }
  if (code === "auth/requires-recent-login") {
    return bn
      ? "নিরাপত্তার স্বার্থে পরিবর্তন করতে পুনরায় সাইন-ইন করুন।"
      : "Please re-authenticate before completing this security action.";
  }
  return err?.message || (bn ? "লগইন বা অ্যাকাউন্ট প্রক্রিয়া সম্পন্ন করা যায়নি।" : "Authentication failed.");
}
