package com.example.data.model

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

enum class PhoneAuthProviderType(val labelBn: String, val labelEn: String) {
    FIREBASE_PHONE_AUTH(
        "Firebase ফোন OTP (Play Integrity / reCAPTCHA)",
        "Firebase Phone OTP (Play Integrity / reCAPTCHA)"
    ),
    DISABLED(
        "ফ্রি-ফার্স্ট মোড (SMS OTP বন্ধ — শুধু Google সাইন-ইন)",
        "Free-First Mode (SMS OTP Paused — Google Sign-In Only)"
    );

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.BENGALI) labelBn else labelEn

    companion object {
        fun fromRaw(raw: String?): PhoneAuthProviderType =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: FIREBASE_PHONE_AUTH
    }
}

data class CountryDialOption(
    val isoCode: String,
    val dialCode: String,
    val nameBn: String,
    val nameEn: String,
    val sampleLocal: String
)

data class PhoneNormalizationResult(
    val valid: Boolean,
    val e164: String = "",
    val masked: String = "",
    val phoneHash: String = "",
    val countryDialCode: String = "+880",
    val errorBn: String = "",
    val errorEn: String = ""
) {
    fun errorMessage(lang: AppLanguage): String =
        if (lang == AppLanguage.BENGALI) errorBn else errorEn
}

data class PhoneOtpGuardSnapshot(
    val sendTimestampsMs: List<Long> = emptyList(),
    val resendAvailableAtMs: Long = 0L,
    val otpExpiresAtMs: Long = 0L,
    val failedVerifyAttempts: Int = 0
)

data class RateLimitDecision(
    val allowed: Boolean,
    val retryAfterSeconds: Long = 0L,
    val reasonBn: String = "",
    val reasonEn: String = ""
) {
    fun message(lang: AppLanguage): String =
        if (lang == AppLanguage.BENGALI) reasonBn else reasonEn
}

object PhoneIdentityEngine {
    const val OTP_EXPIRY_SECONDS: Long = 300L
    const val RESEND_COOLDOWN_SECONDS: Long = 60L
    const val RATE_WINDOW_MS: Long = 15L * 60L * 1000L
    const val MAX_OTP_SENDS_PER_WINDOW: Int = 5
    const val MAX_VERIFY_ATTEMPTS_PER_OTP: Int = 5
    const val FREE_SMS_DAILY_QUOTA_BLAZE: Int = 10
    const val MAX_SMS_DAILY_SAFETY_CAP: Int = 3000
    const val ESTIMATED_BD_SMS_COST_USD: String = "$0.06"

    val supportedCountries: List<CountryDialOption> = listOf(
        CountryDialOption("BD", "+880", "বাংলাদেশ", "Bangladesh", "01712345678"),
        CountryDialOption("SA", "+966", "সৌদি আরব", "Saudi Arabia", "501234567"),
        CountryDialOption("AE", "+971", "সংযুক্ত আরব আমিরাত", "UAE", "501234567"),
        CountryDialOption("MY", "+60", "মালয়েশিয়া", "Malaysia", "123456789"),
        CountryDialOption("SG", "+65", "সিঙ্গাপুর", "Singapore", "81234567"),
        CountryDialOption("GB", "+44", "যুক্তরাজ্য", "United Kingdom", "7123456789"),
        CountryDialOption("US", "+1", "যুক্তরাষ্ট্র / কানাডা", "USA / Canada", "2025550143"),
        CountryDialOption("IN", "+91", "ভারত", "India", "9876543210")
    )

    private val bdE164Regex = Regex("^\\+8801[3-9]\\d{8}$")
    private val genericE164Regex = Regex("^\\+[1-9]\\d{6,14}$")

    fun convertBengaliDigitsToAscii(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                in '০'..'৯' -> sb.append(('0'.code + (ch.code - '০'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun normalizeAndValidate(
        rawInput: String,
        countryDialCode: String = "+880"
    ): PhoneNormalizationResult {
        val ascii = convertBengaliDigitsToAscii(rawInput).trim()
        val dialClean = "+" + convertBengaliDigitsToAscii(countryDialCode).filter { it.isDigit() }
        if (dialClean.length < 2) {
            return PhoneNormalizationResult(
                valid = false,
                countryDialCode = "+880",
                errorBn = "সঠিক কান্ট্রি কোড নির্বাচন করুন।",
                errorEn = "Please select a valid country code."
            )
        }

        val stripped = ascii.replace(Regex("[\\s\\-().]"), "")
        if (stripped.isEmpty()) {
            return PhoneNormalizationResult(
                valid = false,
                countryDialCode = dialClean,
                errorBn = "মোবাইল নম্বর লিখুন।",
                errorEn = "Please enter a mobile number."
            )
        }

        if (stripped.any { !it.isDigit() && it != '+' } || stripped.count { it == '+' } > 1 || (stripped.contains('+') && !stripped.startsWith('+'))) {
            return PhoneNormalizationResult(
                valid = false,
                countryDialCode = dialClean,
                errorBn = "মোবাইল নম্বরে কেবল সংখ্যা এবং '+' ব্যবহার করুন।",
                errorEn = "Phone number may only contain digits and a leading '+'."
            )
        }

        val e164: String
        val resolvedDial: String
        if (stripped.startsWith("+")) {
            if (stripped.startsWith("+8800") && stripped.length == 15) {
                // Handle common BD typo "+88001712345678" -> "+8801712345678"
                e164 = "+880" + stripped.substring(5)
                resolvedDial = "+880"
            } else {
                e164 = stripped
                resolvedDial = if (e164.startsWith("+880")) "+880" else dialClean
            }
        } else if (dialClean == "+880") {
            val digitsOnly = stripped.filter { it.isDigit() }
            e164 = when {
                digitsOnly.startsWith("8800") && digitsOnly.length == 14 -> "+880" + digitsOnly.substring(4)
                digitsOnly.startsWith("880") && digitsOnly.length == 13 -> "+$digitsOnly"
                digitsOnly.startsWith("0") && digitsOnly.length == 11 -> "+880" + digitsOnly.substring(1)
                digitsOnly.length == 10 && digitsOnly.startsWith("1") -> "+880$digitsOnly"
                else -> "+880$digitsOnly"
            }
            resolvedDial = "+880"
        } else {
            val digitsOnly = stripped.filter { it.isDigit() }
            val dialDigits = dialClean.substring(1)
            val localTrimmed = when {
                digitsOnly.startsWith(dialDigits) && digitsOnly.length > dialDigits.length + 5 ->
                    digitsOnly.substring(dialDigits.length)
                digitsOnly.startsWith("0") -> digitsOnly.dropWhile { it == '0' }
                else -> digitsOnly
            }
            e164 = "$dialClean$localTrimmed"
            resolvedDial = dialClean
        }

        if (resolvedDial == "+880" || e164.startsWith("+880")) {
            if (!bdE164Regex.matches(e164)) {
                return PhoneNormalizationResult(
                    valid = false,
                    e164 = e164,
                    countryDialCode = "+880",
                    errorBn = "সঠিক বাংলাদেশি মোবাইল নম্বর দিন (যেমন: 017XXXXXXXX বা +88017XXXXXXXX)।",
                    errorEn = "Enter a valid Bangladesh mobile number (e.g., 017XXXXXXXX or +88017XXXXXXXX)."
                )
            }
        } else if (!genericE164Regex.matches(e164)) {
            return PhoneNormalizationResult(
                valid = false,
                e164 = e164,
                countryDialCode = resolvedDial,
                errorBn = "সঠিক আন্তর্জাতিক E.164 ফরম্যাটে মোবাইল নম্বর দিন।",
                errorEn = "Enter a valid international E.164 phone number."
            )
        }

        return PhoneNormalizationResult(
            valid = true,
            e164 = e164,
            masked = maskPhoneNumber(e164),
            phoneHash = computePhoneHashHex(e164),
            countryDialCode = resolvedDial
        )
    }

    fun maskPhoneNumber(e164: String): String {
        val clean = e164.trim()
        if (clean.length <= 6) return "***"
        val prefixLen = if (clean.startsWith("+880")) 6 else 4.coerceAtMost(clean.length - 4)
        val suffixLen = 4.coerceAtMost((clean.length - prefixLen).coerceAtLeast(1))
        val maskedCount = (clean.length - prefixLen - suffixLen).coerceAtLeast(2)
        return clean.take(prefixLen) + "*".repeat(maskedCount) + clean.takeLast(suffixLen)
    }

    fun computePhoneHashHex(e164: String): String {
        val normalized = "ics_phone_v1:${e164.trim()}"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun evaluateSendRateLimit(
        snapshot: PhoneOtpGuardSnapshot,
        nowMs: Long = System.currentTimeMillis()
    ): RateLimitDecision {
        if (snapshot.resendAvailableAtMs > nowMs) {
            val waitSec = ((snapshot.resendAvailableAtMs - nowMs) + 999L) / 1000L
            return RateLimitDecision(
                allowed = false,
                retryAfterSeconds = waitSec,
                reasonBn = "অনুগ্রহ করে ${waitSec} সেকেন্ড পর আবার OTP পাঠান।",
                reasonEn = "Please wait ${waitSec}s before requesting another OTP."
            )
        }
        val recent = snapshot.sendTimestampsMs.filter { nowMs - it < RATE_WINDOW_MS }
        if (recent.size >= MAX_OTP_SENDS_PER_WINDOW) {
            val oldest = recent.minOrNull() ?: nowMs
            val waitSec = (((oldest + RATE_WINDOW_MS) - nowMs).coerceAtLeast(1000L) + 999L) / 1000L
            val waitMin = ((waitSec + 59L) / 60L).coerceAtLeast(1L)
            return RateLimitDecision(
                allowed = false,
                retryAfterSeconds = waitSec,
                reasonBn = "নিরাপত্তার স্বার্থে সাময়িক সীমা পূর্ণ হয়েছে। প্রায় ${waitMin} মিনিট পর আবার চেষ্টা করুন।",
                reasonEn = "OTP rate limit reached for security. Please try again in about ${waitMin} minute(s)."
            )
        }
        return RateLimitDecision(allowed = true)
    }

    fun recordOtpDispatched(
        snapshot: PhoneOtpGuardSnapshot,
        nowMs: Long = System.currentTimeMillis()
    ): PhoneOtpGuardSnapshot {
        val recent = snapshot.sendTimestampsMs
            .filter { nowMs - it < RATE_WINDOW_MS }
            .plus(nowMs)
            .takeLast(MAX_OTP_SENDS_PER_WINDOW + 2)
        return snapshot.copy(
            sendTimestampsMs = recent,
            resendAvailableAtMs = nowMs + (RESEND_COOLDOWN_SECONDS * 1000L),
            otpExpiresAtMs = nowMs + (OTP_EXPIRY_SECONDS * 1000L),
            failedVerifyAttempts = 0
        )
    }

    fun isOtpExpired(snapshot: PhoneOtpGuardSnapshot, nowMs: Long = System.currentTimeMillis()): Boolean =
        snapshot.otpExpiresAtMs <= 0L || nowMs >= snapshot.otpExpiresAtMs

    fun remainingResendSeconds(snapshot: PhoneOtpGuardSnapshot, nowMs: Long = System.currentTimeMillis()): Long =
        ((snapshot.resendAvailableAtMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L

    fun remainingExpirySeconds(snapshot: PhoneOtpGuardSnapshot, nowMs: Long = System.currentTimeMillis()): Long =
        ((snapshot.otpExpiresAtMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L

    fun evaluateVerifyAttempt(
        code: String,
        snapshot: PhoneOtpGuardSnapshot,
        nowMs: Long = System.currentTimeMillis()
    ): RateLimitDecision {
        val clean = convertBengaliDigitsToAscii(code).trim()
        if (clean.length != 6 || !clean.all { it.isDigit() }) {
            return RateLimitDecision(
                allowed = false,
                reasonBn = "৬-অঙ্কের সঠিক যাচাইকরণ কোড (OTP) লিখুন।",
                reasonEn = "Enter the 6-digit numeric verification code."
            )
        }
        if (isOtpExpired(snapshot, nowMs)) {
            return RateLimitDecision(
                allowed = false,
                reasonBn = "এই OTP কোডের মেয়াদ শেষ হয়ে গেছে। অনুগ্রহ করে নতুন OTP পাঠান।",
                reasonEn = "This OTP has expired. Please request a new code."
            )
        }
        if (snapshot.failedVerifyAttempts >= MAX_VERIFY_ATTEMPTS_PER_OTP) {
            return RateLimitDecision(
                allowed = false,
                reasonBn = "অনেকবার ভুল কোড দেওয়া হয়েছে। কুলডাউনের পর নতুন OTP নিন।",
                reasonEn = "Too many incorrect attempts. Please request a fresh OTP after cooldown."
            )
        }
        return RateLimitDecision(allowed = true)
    }

    fun recordFailedVerifyAttempt(snapshot: PhoneOtpGuardSnapshot): PhoneOtpGuardSnapshot =
        snapshot.copy(failedVerifyAttempts = snapshot.failedVerifyAttempts + 1)

    fun mapFirebasePhoneError(error: Throwable, lang: AppLanguage): String {
        val bn = lang == AppLanguage.BENGALI
        val code = (error as? FirebaseAuthException)?.errorCode.orEmpty().uppercase()
        val msg = error.localizedMessage.orEmpty()
        return when {
            error is FirebaseAuthUserCollisionException || code == "ERROR_CREDENTIAL_ALREADY_IN_USE" ->
                if (bn) {
                    "এই মোবাইল নম্বরটি ইতিমধ্যে অন্য একটি অ্যাকাউন্টের সাথে যুক্ত। ডুপ্লিকেট অ্যাকাউন্ট তৈরি করা হয়নি—মূল অ্যাকাউন্টে সাইন-ইন করুন।"
                } else {
                    "This mobile number is already linked to an existing account. Sign in with that account instead of creating a duplicate."
                }
            code == "ERROR_INVALID_VERIFICATION_CODE" ->
                if (bn) "প্রদত্ত OTP কোডটি সঠিক নয়। আবার যাচাই করুন।" else "Invalid OTP verification code. Please check and try again."
            code == "ERROR_SESSION_EXPIRED" ->
                if (bn) "OTP সেশনের মেয়াদ শেষ। অনুগ্রহ করে নতুন OTP পাঠান।" else "OTP session expired. Please send a new code."
            code == "ERROR_INVALID_PHONE_NUMBER" ->
                if (bn) "অবৈধ মোবাইল নম্বর ফরম্যাট (+880 ফরম্যাটে দিন)।" else "Invalid phone number format. Use valid +880 format."
            error is FirebaseTooManyRequestsException || code == "ERROR_TOO_MANY_REQUESTS" || code == "ERROR_QUOTA_EXCEEDED" ->
                if (bn) "অতিরিক্ত অনুরোধ বা দৈনিক SMS কোটা সীমা অতিক্রম করেছে। কিছুক্ষণ পর আবার চেষ্টা করুন।" else "Too many requests or SMS quota exceeded. Please wait before retrying."
            error is FirebaseAuthRecentLoginRequiredException ->
                if (bn) "নিরাপত্তার জন্য নম্বর পরিবর্তন বা মুছতে অনুগ্রহ করে পুনরায় লগইন করুন।" else "For security, please re-authenticate before updating or removing your mobile number."
            code == "ERROR_OPERATION_NOT_ALLOWED" || msg.contains("BILLING_NOT_ENABLED", ignoreCase = true) ->
                if (bn) {
                    "প্রজেক্টে Phone SMS Auth সক্রিয় বা Blaze বিলিং কনফিগার করা নেই। Firebase Console-এ টেস্ট নম্বর অথবা Google সাইন-ইন ব্যবহার করুন।"
                } else {
                    "Live SMS Auth requires Firebase Phone Auth enabled (or Blaze plan beyond Console test numbers). Use configured test numbers or sign in with Google."
                }
            error is FirebaseNetworkException ->
                if (bn) "ইন্টারনেট সংযোগ পাওয়া যায়নি। নেটওয়ার্ক পরীক্ষা করে আবার চেষ্টা করুন।" else "Network unavailable. Check your internet connection and retry."
            else ->
                error.localizedMessage ?: if (bn) "ফোন যাচাইকরণ সম্পন্ন করা যায়নি।" else "Phone verification failed."
        }
    }
}
