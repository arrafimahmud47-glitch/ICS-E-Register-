package com.example.data.model

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class LocalPhoneAccountRecord(
    val uid: String,
    val phoneHash: String,
    val phoneMasked: String,
    val countryDialCode: String,
    val displayName: String,
    val workspaceName: String,
    val role: String,
    val saltHex: String,
    val passwordHashHex: String,
    val iterations: Int = PhonePasswordAccountEngine.PBKDF2_ITERATIONS,
    val failedLoginAttempts: Int = 0,
    val lockedUntilMs: Long = 0L,
    val linkedGoogleUid: String = "",
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

data class SignupValidationOutcome(
    val valid: Boolean,
    val cleanName: String = "",
    val cleanWorkspace: String = "",
    val normalizedPhone: PhoneNormalizationResult? = null,
    val errorBn: String = "",
    val errorEn: String = ""
) {
    fun errorMessage(lang: AppLanguage): String =
        if (lang == AppLanguage.BENGALI) errorBn else errorEn
}

data class PasswordValidationOutcome(
    val valid: Boolean,
    val errorBn: String = "",
    val errorEn: String = ""
) {
    fun errorMessage(lang: AppLanguage): String =
        if (lang == AppLanguage.BENGALI) errorBn else errorEn
}

object PhonePasswordAccountEngine {
    const val PBKDF2_ITERATIONS: Int = 120_000
    const val PBKDF2_KEY_BITS: Int = 256
    const val MIN_PASSWORD_LENGTH: Int = 8
    const val MAX_PASSWORD_LENGTH: Int = 128
    const val MAX_FAILED_LOGIN_ATTEMPTS: Int = 5
    const val LOCKOUT_DURATION_MS: Long = 5L * 60L * 1000L

    private val secureRandom = SecureRandom()

    fun buildLocalAccountUid(phoneHash: String): String =
        "local_ph_${phoneHash.take(20)}"

    fun isLocalPhoneUid(uid: String?): Boolean =
        !uid.isNullOrBlank() && uid.startsWith("local_ph_")

    fun validatePasswordPair(
        password: String,
        confirmPassword: String
    ): PasswordValidationOutcome {
        if (password.length < MIN_PASSWORD_LENGTH) {
            return PasswordValidationOutcome(
                valid = false,
                errorBn = "পাসওয়ার্ড কমপক্ষে $MIN_PASSWORD_LENGTH অক্ষরের হতে হবে।",
                errorEn = "Password must be at least $MIN_PASSWORD_LENGTH characters long."
            )
        }
        if (password.length > MAX_PASSWORD_LENGTH) {
            return PasswordValidationOutcome(
                valid = false,
                errorBn = "পাসওয়ার্ড সর্বোচ্চ $MAX_PASSWORD_LENGTH অক্ষরের মধ্যে হতে হবে।",
                errorEn = "Password must be $MAX_PASSWORD_LENGTH characters or fewer."
            )
        }
        if (password.isBlank()) {
            return PasswordValidationOutcome(
                valid = false,
                errorBn = "শুধু ফাঁকা স্থান (Space) দিয়ে পাসওয়ার্ড দেওয়া যাবে না।",
                errorEn = "Password cannot consist only of whitespace."
            )
        }
        if (confirmPassword.isEmpty()) {
            return PasswordValidationOutcome(
                valid = false,
                errorBn = "অনুগ্রহ করে কনফার্মেশন পাসওয়ার্ড দ্বিতীয়বার লিখুন।",
                errorEn = "Please enter the confirmation password a second time."
            )
        }
        if (password != confirmPassword) {
            return PasswordValidationOutcome(
                valid = false,
                errorBn = "দুইবারের পাসওয়ার্ড মিলছে না। একই পাসওয়ার্ড দুবার লিখুন।",
                errorEn = "Passwords do not match. Enter the exact same password twice."
            )
        }
        return PasswordValidationOutcome(valid = true)
    }

    fun validateSignupInputs(
        fullName: String,
        workspaceName: String,
        rawPhone: String,
        countryDialCode: String,
        password: String,
        confirmPassword: String
    ): SignupValidationOutcome {
        val cleanName = fullName.trim()
        if (cleanName.length < 2) {
            return SignupValidationOutcome(
                valid = false,
                errorBn = "অনুগ্রহ করে আপনার পূর্ণ নাম লিখুন (কমপক্ষে ২ অক্ষর)।",
                errorEn = "Please enter your full name (at least 2 characters)."
            )
        }
        val cleanWorkspace = workspaceName.trim().ifBlank { "Central Register" }.take(100)
        val normPhone = PhoneIdentityEngine.normalizeAndValidate(rawPhone, countryDialCode)
        if (!normPhone.valid) {
            return SignupValidationOutcome(
                valid = false,
                errorBn = normPhone.errorBn,
                errorEn = normPhone.errorEn
            )
        }
        val pwOutcome = validatePasswordPair(password, confirmPassword)
        if (!pwOutcome.valid) {
            return SignupValidationOutcome(
                valid = false,
                errorBn = pwOutcome.errorBn,
                errorEn = pwOutcome.errorEn
            )
        }
        return SignupValidationOutcome(
            valid = true,
            cleanName = cleanName.take(80),
            cleanWorkspace = cleanWorkspace,
            normalizedPhone = normPhone
        )
    }

    fun generateSaltHex(byteCount: Int = 16): String {
        val bytes = ByteArray(byteCount.coerceAtLeast(16))
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun derivePasswordHashHex(
        password: String,
        saltHex: String,
        iterations: Int = PBKDF2_ITERATIONS
    ): String {
        val saltBytes = hexToBytes(saltHex)
        val spec = PBEKeySpec(
            password.toCharArray(),
            saltBytes,
            iterations.coerceAtLeast(10_000),
            PBKDF2_KEY_BITS
        )
        return try {
            val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val hash = skf.generateSecret(spec).encoded
            hash.joinToString("") { "%02x".format(it) }
        } finally {
            spec.clearPassword()
        }
    }

    fun verifyPassword(
        password: String,
        saltHex: String,
        expectedHashHex: String,
        iterations: Int = PBKDF2_ITERATIONS
    ): Boolean {
        if (password.isEmpty() || saltHex.isBlank() || expectedHashHex.isBlank()) return false
        val actual = derivePasswordHashHex(password, saltHex, iterations)
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.UTF_8),
            expectedHashHex.toByteArray(Charsets.UTF_8)
        )
    }

    fun isAccountLocked(record: LocalPhoneAccountRecord, nowMs: Long = System.currentTimeMillis()): Boolean =
        record.lockedUntilMs > nowMs

    fun remainingLockoutSeconds(record: LocalPhoneAccountRecord, nowMs: Long = System.currentTimeMillis()): Long =
        ((record.lockedUntilMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim()
        if (clean.length % 2 != 0) return ByteArray(0)
        return ByteArray(clean.length / 2) { idx ->
            clean.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
    }
}
