# Troubleshooting Guide — ICS Digital Register

## 1. Google Sign-In Fails on Fresh Debug/Release Build
- **Symptom**: `CredentialManager` returns a developer configuration or cancelled error on Android.
- **Cause**: SHA-1 / SHA-256 fingerprint of the signing key is missing from Firebase Project Settings.
- **Fix**: Add your debug or Play App Signing SHA-1 & SHA-256 fingerprints in Firebase Console → Project Settings → Android App (`com.aistudio.icsregister.vnqrwt`), then sync `app/google-services.json`.

## 2. `Missing or insufficient permissions` in Firestore
- **Symptom**: Reads or writes fail after schema/rule edits.
- **Cause**: Either the user is signed out, writing outside `/users/{auth.uid}/...`, or `firestore.rules` was modified locally without deployment.
- **Fix**: Ensure user is authenticated via Google Sign-In and deploy updated rules via `firebase deploy --only firestore:rules`. Verify rules locally with `firebase emulators:exec --only firestore "node --test firestore.test.js"`.

## 3. Gradle Cache / Sandbox Home Directory Permission Error
- **Symptom**: Gradle fails writing `.gradle` in a restricted environment.
- **Fix**: Pass writable user home directory: `JAVA_TOOL_OPTIONS="-Duser.home=$HOME" gradle :app:testDebugUnitTest`. Never run `./gradlew`; use system `gradle`.

## 4. Web PWA Shows Older Cached Shell After Hosting Deploy
- **Symptom**: Browser loads stale JavaScript assets after deploying to `firebase hosting`.
- **Fix**: Click **অ্যাপ ইনস্টল / আপডেট** banner when `sw.js` (`v2`) activates, or perform a hard refresh (`Ctrl+Shift+R`). Never cache `/sw.js` (`Cache-Control: no-cache, no-store, must-revalidate` is already set in `firebase.json`).

## 5. Offline Sync Conflict Warning
- **Symptom**: Sync stops with `Sync Conflict Detected`.
- **Cause**: The same record was edited from another device while offline.
- **Fix**: Choose **Keep Local**, **Use Server**, or **Save as Copy** in the Conflict banner—the app intentionally never overwrites remote changes silently.
