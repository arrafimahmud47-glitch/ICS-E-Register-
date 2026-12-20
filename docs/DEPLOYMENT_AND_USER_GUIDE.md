# ICS Digital Register — Production Deployment & Bilingual User Guide

## 1. Architecture & Free-First Infrastructure Summary
- **Firebase Project ID**: `gen-lang-client-0015012023`
- **Named Firestore Database**: `ai-studio-android-icsdigit-558aa356-c39c-471c-9b1e-6f76686f5ba8`
- **Android Application ID**: `com.aistudio.icsregister.vnqrwt`
- **Web App & PWA Hosting Root**: `/web-pwa/` (`https://gen-lang-client-0015012023.web.app`)
- **Public Document Verification Page**: `https://gen-lang-client-0015012023.web.app/verify.html?code=<VER_CODE>`

All core features — 8 Notebook Designs, 10 Register Templates, Custom Register Builder, Report Designer, Bengali & English UI, PDF Export, Multi-Page Document Scanner, Central Document Center, and QR Integrity Verification — are **100% Free-First** with zero paywalls. External cloud quotas follow Firebase Spark / Blaze infrastructure limits:
- Firestore Free Tier: 1 GiB storage, 50,000 reads/day, 20,000 writes/day
- Firebase Hosting Free Tier: 10 GB storage / 10 GB monthly transfer
- Built-in Scaling Calculator (`Quota & Tier` tab in Web & Android Settings) helps administrators estimate whether Spark Free suffices or when Blaze pay-as-you-go applies.

---

## 2. Firebase Hosting, Rules & Storage Deployment
Ensure Firebase CLI (`firebase-tools`) is authenticated to project `gen-lang-client-0015012023`:

```bash
firebase use gen-lang-client-0015012023
```

### Deploy Security Rules (Firestore + Storage) and Web PWA Together
```bash
firebase deploy --only firestore:rules,storage,hosting
```

### Deploy Web PWA Updates Only
```bash
firebase deploy --only hosting
```

### Verify Local Security Rules via Firestore Emulator
```bash
firebase emulators:exec --only firestore "node --test firestore.test.js"
```

---

## 3. Native Android APK & Play Store AAB Build Guide

### Debug APK (Local / Testing)
```bash
gradle :app:assembleDebug
```
The compiled APK is copied to `apk/ICS-Digital-Register.apk`.

### Release Signing & Google Play App Bundle (`.aab`)
`app/build.gradle.kts` reads upload keystore credentials from environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) so secrets are never committed:

```bash
export KEYSTORE_PATH="/secure/path/upload-keystore.jks"
export STORE_PASSWORD="<your-store-password>"
export KEY_PASSWORD="<your-key-password>"
gradle :app:bundleRelease
```

### Important: Register Release SHA-1 & SHA-256 for Google Sign-In
When publishing to Google Play with Play App Signing:
1. Copy the **App signing key certificate** SHA-1 & SHA-256 from Play Console.
2. Add both fingerprints in **Firebase Console → Project Settings → Android app (`com.aistudio.icsregister.vnqrwt`)**.
3. Download updated `app/google-services.json` if needed so Google Sign-In (`CredentialManager`) succeeds on Play Store builds.

---

## 4. Installable PWA Instructions
- **Android (Chrome / Edge)**: Open `https://gen-lang-client-0015012023.web.app`, tap **অ্যাপ ইনস্টল (PWA)** or browser menu → **Install app / Add to Home Screen**.
- **Windows / macOS (Chrome / Edge)**: Click the **Install** icon in the address bar or the top **Install App (PWA)** button.
- **iPhone / iPad (Safari)**: Tap **Share** → **Add to Home Screen**.
- **Offline Sync Behavior**: Notes and document drafts created offline are stored in the browser offline queue. When connectivity returns, click **Sync Queue**; if a server edit occurred concurrently, an explicit conflict prompt prevents silent overwrites.

---

## 5. Security & Privacy Verification Checklist
1. **Authentication**: Exclusively Google Sign-In (`CredentialManager` on Android, `GoogleAuthProvider` on Web). Zero anonymous auth.
2. **Service Worker Hygiene (`web-pwa/sw.js`)**: Precaches static shell files only. Never caches `/__/auth/`, `firestore.googleapis.com`, `firebasestorage.googleapis.com`, or query-token routes. Clears runtime caches on sign-out.
3. **Public QR Receipts (`public_verifications/{code}`)**: Exposes only non-sensitive metadata (`publicTitle`, `docVersion`, `approvalStatus`, `issueDateLabel`, `sha256Hash`, `approvingAccountLabel`) via `get` only (`allow list: if false`). Displays explicit notice that verification confirms integrity only, not a legal digital signature.
4. **Zero Broad Storage Permissions**: Android uses `ActivityResultContracts.PickVisualMedia` + `OpenDocument` + runtime `CAMERA` only (no `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`).
5. **Financial & Approved Revision Lock**: Updating Approved or Financial documents requires a non-empty correction/revision reason recorded in version snapshots and the audit trail.

---

## 6. সংক্ষিপ্ত ব্যবহারকারী নির্দেশিকা (বাংলা)
1. **সাইন ইন ও ওয়ার্কস্পেস নির্বাচন**: Google অ্যাকাউন্ট দিয়ে লগইন করে আপনার নির্ধারিত ওয়ার্কস্পেস (Central / District / Thana / Ward) বেছে নিন।
2. **ডকুমেন্ট স্ক্যান ও আপলোড**: অ্যান্ড্রয়েড অ্যাপে **ডকুমেন্ট স্ক্যানার** বা ওয়েবে **ডকুমেন্ট সেন্টার** থেকে PDF/ছবি/অফিস ফাইল আপলোড করুন (সর্বোচ্চ ২৫ MB)।
3. **অনুমোদন ও QR যাচাই**: অ্যাডমিন অনুমোদনের পর স্বয়ংক্রিয়ভাবে ভেরিফিকেশন কোড ও QR তৈরি হয়, যা `verify.html` থেকে যে কেউ যাচাই করতে পারেন।
4. **ব্যাকআপ ও প্রিন্ট**: যেকোনো সময় JSON/CSV ব্যাকআপ এবং A4 প্রিন্ট-রেডি PDF এক্সপোর্ট করা যাবে।
