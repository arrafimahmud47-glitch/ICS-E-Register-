package com.example.data.local

import android.content.Context
import com.example.data.model.AppLanguage
import com.example.data.model.LocalPhoneAccountRecord
import com.example.data.model.PhoneIdentityEngine
import com.example.data.model.PhonePasswordAccountEngine
import com.example.data.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class LocalAccountVaultStore(context: Context) {
    private val appContext = context.applicationContext
    private val vaultFile: File
        get() = File(appContext.filesDir, "ics_phone_account_vault.json")

    private val mutex = Mutex()

    suspend fun findByUid(uid: String): LocalPhoneAccountRecord? = mutex.withLock {
        withContext(Dispatchers.IO) {
            readAllLocked().firstOrNull { it.uid == uid || it.linkedGoogleUid == uid }
        }
    }

    suspend fun findByPhoneHash(phoneHash: String): LocalPhoneAccountRecord? = mutex.withLock {
        withContext(Dispatchers.IO) {
            readAllLocked().firstOrNull { it.phoneHash == phoneHash }
        }
    }

    suspend fun registerAccount(
        fullName: String,
        workspaceName: String,
        role: UserRole,
        rawPhone: String,
        dialCode: String,
        password: String,
        confirmPassword: String,
        language: AppLanguage
    ): Result<LocalPhoneAccountRecord> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val bn = language == AppLanguage.BENGALI
            val validation = PhonePasswordAccountEngine.validateSignupInputs(
                fullName = fullName,
                workspaceName = workspaceName,
                rawPhone = rawPhone,
                countryDialCode = dialCode,
                password = password,
                confirmPassword = confirmPassword
            )
            if (!validation.valid || validation.normalizedPhone == null) {
                return@withContext Result.failure(IllegalArgumentException(validation.errorMessage(language)))
            }

            val norm = validation.normalizedPhone
            val existing = readAllLocked().toMutableList()
            if (existing.any { it.phoneHash == norm.phoneHash }) {
                val msg = if (bn) {
                    "এই মোবাইল নম্বরটি (${norm.masked}) দিয়ে ইতিমধ্যে একটি অ্যাকাউন্ট তৈরি করা আছে। অনুগ্রহ করে লগইন করুন।"
                } else {
                    "An account already exists with mobile number ${norm.masked}. Please sign in instead."
                }
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val saltHex = PhonePasswordAccountEngine.generateSaltHex()
            val hashHex = PhonePasswordAccountEngine.derivePasswordHashHex(password, saltHex)
            val nowMs = System.currentTimeMillis()
            val safeRole = if (role == UserRole.SUPER_ADMIN) UserRole.ADMIN else role
            val record = LocalPhoneAccountRecord(
                uid = PhonePasswordAccountEngine.buildLocalAccountUid(norm.phoneHash),
                phoneHash = norm.phoneHash,
                phoneMasked = norm.masked,
                countryDialCode = norm.countryDialCode,
                displayName = validation.cleanName,
                workspaceName = validation.cleanWorkspace,
                role = safeRole.name,
                saltHex = saltHex,
                passwordHashHex = hashHex,
                iterations = PhonePasswordAccountEngine.PBKDF2_ITERATIONS,
                failedLoginAttempts = 0,
                lockedUntilMs = 0L,
                linkedGoogleUid = "",
                createdAtMs = nowMs,
                updatedAtMs = nowMs
            )
            existing.add(record)
            writeAllLocked(existing)
            Result.success(record)
        }
    }

    suspend fun authenticate(
        rawPhone: String,
        dialCode: String,
        password: String,
        language: AppLanguage
    ): Result<LocalPhoneAccountRecord> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val bn = language == AppLanguage.BENGALI
            val norm = PhoneIdentityEngine.normalizeAndValidate(rawPhone, dialCode)
            if (!norm.valid) {
                return@withContext Result.failure(IllegalArgumentException(norm.errorMessage(language)))
            }
            if (password.isEmpty()) {
                val msg = if (bn) "অনুগ্রহ করে পাসওয়ার্ড লিখুন।" else "Please enter your password."
                return@withContext Result.failure(IllegalArgumentException(msg))
            }

            val list = readAllLocked().toMutableList()
            val idx = list.indexOfFirst { it.phoneHash == norm.phoneHash }
            if (idx < 0) {
                val msg = if (bn) {
                    "এই মোবাইল নম্বরে (${norm.masked}) কোনো অ্যাকাউন্ট পাওয়া যায়নি। নতুন অ্যাকাউন্ট তৈরি করুন।"
                } else {
                    "No account found for ${norm.masked}. Please create a new account first."
                }
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val record = list[idx]
            val nowMs = System.currentTimeMillis()
            if (PhonePasswordAccountEngine.isAccountLocked(record, nowMs)) {
                val remSec = PhonePasswordAccountEngine.remainingLockoutSeconds(record, nowMs)
                val msg = if (bn) {
                    "অনেকবার ভুল পাসওয়ার্ড দেওয়ার কারণে অ্যাকাউন্ট সাময়িকভাবে লক আছে। ${remSec} সেকেন্ড পর চেষ্টা করুন।"
                } else {
                    "Too many failed attempts. Try again in ${remSec}s."
                }
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val ok = PhonePasswordAccountEngine.verifyPassword(
                password = password,
                saltHex = record.saltHex,
                expectedHashHex = record.passwordHashHex,
                iterations = record.iterations
            )
            if (!ok) {
                val nextFails = record.failedLoginAttempts + 1
                val lockedUntil = if (nextFails >= PhonePasswordAccountEngine.MAX_FAILED_LOGIN_ATTEMPTS) {
                    nowMs + PhonePasswordAccountEngine.LOCKOUT_DURATION_MS
                } else {
                    0L
                }
                list[idx] = record.copy(
                    failedLoginAttempts = nextFails,
                    lockedUntilMs = lockedUntil,
                    updatedAtMs = nowMs
                )
                writeAllLocked(list)
                val remaining = (PhonePasswordAccountEngine.MAX_FAILED_LOGIN_ATTEMPTS - nextFails).coerceAtLeast(0)
                val msg = if (lockedUntil > 0L) {
                    if (bn) "পাসওয়ার্ড ভুল হয়েছে। নিরাপত্তার স্বার্থে ৫ মিনিটের জন্য লক করা হয়েছে।"
                    else "Incorrect password. Account locked for 5 minutes for security."
                } else {
                    if (bn) "পাসওয়ার্ড সঠিক নয়। আর $remaining বার চেষ্টা বাকি আছে।"
                    else "Incorrect password. $remaining attempt(s) remaining."
                }
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val cleanRecord = record.copy(
                failedLoginAttempts = 0,
                lockedUntilMs = 0L,
                updatedAtMs = nowMs
            )
            list[idx] = cleanRecord
            writeAllLocked(list)
            Result.success(cleanRecord)
        }
    }

    suspend fun changePassword(
        uid: String,
        currentPassword: String,
        newPassword: String,
        confirmNewPassword: String,
        language: AppLanguage
    ): Result<Unit> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val bn = language == AppLanguage.BENGALI
            val list = readAllLocked().toMutableList()
            val idx = list.indexOfFirst { it.uid == uid || it.linkedGoogleUid == uid }
            if (idx < 0) {
                val msg = if (bn) "মোবাইল-পাসওয়ার্ড অ্যাকাউন্ট পাওয়া যায়নি।" else "Mobile-password account not found."
                return@withContext Result.failure(IllegalStateException(msg))
            }
            val record = list[idx]
            if (!PhonePasswordAccountEngine.verifyPassword(
                    password = currentPassword,
                    saltHex = record.saltHex,
                    expectedHashHex = record.passwordHashHex,
                    iterations = record.iterations
                )
            ) {
                val msg = if (bn) "বর্তমান পাসওয়ার্ড সঠিক নয়।" else "Current password is incorrect."
                return@withContext Result.failure(IllegalArgumentException(msg))
            }
            val pwCheck = PhonePasswordAccountEngine.validatePasswordPair(newPassword, confirmNewPassword)
            if (!pwCheck.valid) {
                return@withContext Result.failure(IllegalArgumentException(pwCheck.errorMessage(language)))
            }
            val nextSalt = PhonePasswordAccountEngine.generateSaltHex()
            val nextHash = PhonePasswordAccountEngine.derivePasswordHashHex(newPassword, nextSalt)
            list[idx] = record.copy(
                saltHex = nextSalt,
                passwordHashHex = nextHash,
                iterations = PhonePasswordAccountEngine.PBKDF2_ITERATIONS,
                failedLoginAttempts = 0,
                lockedUntilMs = 0L,
                updatedAtMs = System.currentTimeMillis()
            )
            writeAllLocked(list)
            Result.success(Unit)
        }
    }

    suspend fun updateAccountPhone(
        uid: String,
        currentPassword: String,
        newRawPhone: String,
        newDialCode: String,
        language: AppLanguage
    ): Result<LocalPhoneAccountRecord> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val bn = language == AppLanguage.BENGALI
            val list = readAllLocked().toMutableList()
            val idx = list.indexOfFirst { it.uid == uid || it.linkedGoogleUid == uid }
            if (idx < 0) {
                val msg = if (bn) "অ্যাকাউন্ট পাওয়া যায়নি।" else "Account not found."
                return@withContext Result.failure(IllegalStateException(msg))
            }
            val record = list[idx]
            if (!PhonePasswordAccountEngine.verifyPassword(
                    password = currentPassword,
                    saltHex = record.saltHex,
                    expectedHashHex = record.passwordHashHex,
                    iterations = record.iterations
                )
            ) {
                val msg = if (bn) "পাসওয়ার্ড সঠিক নয়।" else "Password verification failed."
                return@withContext Result.failure(IllegalArgumentException(msg))
            }
            val norm = PhoneIdentityEngine.normalizeAndValidate(newRawPhone, newDialCode)
            if (!norm.valid) {
                return@withContext Result.failure(IllegalArgumentException(norm.errorMessage(language)))
            }
            if (list.any { it.phoneHash == norm.phoneHash && it.uid != record.uid }) {
                val msg = if (bn) "এই মোবাইল নম্বরটি অন্য অ্যাকাউন্টে ব্যবহৃত হচ্ছে।" else "This mobile number is already used by another account."
                return@withContext Result.failure(IllegalStateException(msg))
            }
            val updated = record.copy(
                phoneHash = norm.phoneHash,
                phoneMasked = norm.masked,
                countryDialCode = norm.countryDialCode,
                updatedAtMs = System.currentTimeMillis()
            )
            list[idx] = updated
            writeAllLocked(list)
            Result.success(updated)
        }
    }

    suspend fun linkOrSetMobileCredentialsForGoogleUser(
        googleUid: String,
        displayName: String,
        workspaceName: String,
        role: UserRole,
        rawPhone: String,
        dialCode: String,
        password: String,
        confirmPassword: String,
        language: AppLanguage
    ): Result<LocalPhoneAccountRecord> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val bn = language == AppLanguage.BENGALI
            val validation = PhonePasswordAccountEngine.validateSignupInputs(
                fullName = displayName.ifBlank { "Administrator" },
                workspaceName = workspaceName.ifBlank { "Central Register" },
                rawPhone = rawPhone,
                countryDialCode = dialCode,
                password = password,
                confirmPassword = confirmPassword
            )
            if (!validation.valid || validation.normalizedPhone == null) {
                return@withContext Result.failure(IllegalArgumentException(validation.errorMessage(language)))
            }
            val norm = validation.normalizedPhone
            val list = readAllLocked().toMutableList()
            val duplicate = list.firstOrNull {
                it.phoneHash == norm.phoneHash && it.uid != googleUid && it.linkedGoogleUid != googleUid
            }
            if (duplicate != null) {
                val msg = if (bn) "এই মোবাইল নম্বরটি অন্য একটি অ্যাকাউন্টে যুক্ত রয়েছে।" else "This mobile number is already linked to another account."
                return@withContext Result.failure(IllegalStateException(msg))
            }
            val saltHex = PhonePasswordAccountEngine.generateSaltHex()
            val hashHex = PhonePasswordAccountEngine.derivePasswordHashHex(password, saltHex)
            val nowMs = System.currentTimeMillis()
            val existingIdx = list.indexOfFirst { it.uid == googleUid || it.linkedGoogleUid == googleUid }
            val record = if (existingIdx >= 0) {
                list[existingIdx].copy(
                    phoneHash = norm.phoneHash,
                    phoneMasked = norm.masked,
                    countryDialCode = norm.countryDialCode,
                    displayName = validation.cleanName,
                    workspaceName = validation.cleanWorkspace,
                    role = role.name,
                    saltHex = saltHex,
                    passwordHashHex = hashHex,
                    iterations = PhonePasswordAccountEngine.PBKDF2_ITERATIONS,
                    linkedGoogleUid = googleUid,
                    updatedAtMs = nowMs
                ).also { list[existingIdx] = it }
            } else {
                LocalPhoneAccountRecord(
                    uid = PhonePasswordAccountEngine.buildLocalAccountUid(norm.phoneHash),
                    phoneHash = norm.phoneHash,
                    phoneMasked = norm.masked,
                    countryDialCode = norm.countryDialCode,
                    displayName = validation.cleanName,
                    workspaceName = validation.cleanWorkspace,
                    role = role.name,
                    saltHex = saltHex,
                    passwordHashHex = hashHex,
                    iterations = PhonePasswordAccountEngine.PBKDF2_ITERATIONS,
                    linkedGoogleUid = googleUid,
                    createdAtMs = nowMs,
                    updatedAtMs = nowMs
                ).also { list.add(it) }
            }
            writeAllLocked(list)
            Result.success(record)
        }
    }

    suspend fun markLinkedGoogleUid(localUid: String, googleUid: String) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val list = readAllLocked().toMutableList()
            val idx = list.indexOfFirst { it.uid == localUid }
            if (idx >= 0) {
                list[idx] = list[idx].copy(linkedGoogleUid = googleUid, updatedAtMs = System.currentTimeMillis())
                writeAllLocked(list)
            }
        }
    }

    suspend fun removeAccount(uid: String) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val list = readAllLocked().filterNot { it.uid == uid || it.linkedGoogleUid == uid }
            writeAllLocked(list)
        }
    }

    private fun readAllLocked(): List<LocalPhoneAccountRecord> {
        val f = vaultFile
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val uid = obj.optString("uid")
                val phoneHash = obj.optString("phoneHash")
                if (uid.isBlank() || phoneHash.isBlank()) return@mapNotNull null
                LocalPhoneAccountRecord(
                    uid = uid,
                    phoneHash = phoneHash,
                    phoneMasked = obj.optString("phoneMasked"),
                    countryDialCode = obj.optString("countryDialCode", "+880"),
                    displayName = obj.optString("displayName", "User"),
                    workspaceName = obj.optString("workspaceName", "Central Register"),
                    role = obj.optString("role", UserRole.ADMIN.name),
                    saltHex = obj.optString("saltHex"),
                    passwordHashHex = obj.optString("passwordHashHex"),
                    iterations = obj.optInt("iterations", PhonePasswordAccountEngine.PBKDF2_ITERATIONS),
                    failedLoginAttempts = obj.optInt("failedLoginAttempts", 0),
                    lockedUntilMs = obj.optLong("lockedUntilMs", 0L),
                    linkedGoogleUid = obj.optString("linkedGoogleUid", ""),
                    createdAtMs = obj.optLong("createdAtMs", 0L),
                    updatedAtMs = obj.optLong("updatedAtMs", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeAllLocked(records: List<LocalPhoneAccountRecord>) {
        val arr = JSONArray()
        records.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("uid", r.uid)
                    put("phoneHash", r.phoneHash)
                    put("phoneMasked", r.phoneMasked)
                    put("countryDialCode", r.countryDialCode)
                    put("displayName", r.displayName)
                    put("workspaceName", r.workspaceName)
                    put("role", r.role)
                    put("saltHex", r.saltHex)
                    put("passwordHashHex", r.passwordHashHex)
                    put("iterations", r.iterations)
                    put("failedLoginAttempts", r.failedLoginAttempts)
                    put("lockedUntilMs", r.lockedUntilMs)
                    put("linkedGoogleUid", r.linkedGoogleUid)
                    put("createdAtMs", r.createdAtMs)
                    put("updatedAtMs", r.updatedAtMs)
                }
            )
        }
        vaultFile.writeText(arr.toString())
    }
}
