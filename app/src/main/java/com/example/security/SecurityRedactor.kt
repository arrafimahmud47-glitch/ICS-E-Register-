package com.example.security

/**
 * Redacts PII (emails, phone numbers) and sensitive credentials (passwords, OTPs,
 * Bearer tokens, JWTs, API keys) before any diagnostic string reaches Logcat,
 * UI banners, system logs, or audit summaries.
 */
object SecurityRedactor {
    private val EMAIL_REGEX = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
    private val PHONE_REGEX = Regex("""(?<!\w)(?:\+?\d[\d\s\-()]{7,16}\d)(?!\w)""")
    private val BEARER_REGEX = Regex("""(?i)\bBearer\s+[A-Za-z0-9\-_.=+/]{8,}""")
    private val GOOGLE_API_KEY_REGEX = Regex("""\bAIza[0-9A-Za-z\-_]{20,}""")
    private val SECRET_KV_REGEX = Regex(
        """(?i)\b(password|passwd|passcode|otp|otpCode|pin|token|idToken|accessToken|refreshToken|secret|apiKey|privateKey|passwordHash|saltHex)\b(\s*[:=]\s*)(?:"[^"]*"|'[^']*'|[^\s,;}"']+)"""
    )

    fun maskEmail(email: String?): String {
        val clean = email?.trim().orEmpty()
        if (clean.isEmpty()) return ""
        val atIdx = clean.indexOf('@')
        if (atIdx <= 0 || atIdx >= clean.length - 1) return "***"
        val local = clean.substring(0, atIdx)
        val domain = clean.substring(atIdx + 1)
        val prefix = local.take(1)
        return "$prefix***@$domain"
    }

    fun maskPhone(phone: String?): String {
        val digits = phone.orEmpty().filter { it.isDigit() }
        if (digits.length < 4) return "***"
        return "***${digits.takeLast(4)}"
    }

    fun maskUid(uid: String?): String {
        val clean = uid?.trim().orEmpty()
        if (clean.isEmpty()) return "anonymous"
        if (clean.length <= 10) return "${clean.take(2)}***"
        return "${clean.take(6)}***${clean.takeLast(4)}"
    }

    fun redact(raw: String?, maxLength: Int = 500): String {
        if (raw.isNullOrBlank()) return ""
        var out = raw
        out = BEARER_REGEX.replace(out, "Bearer [REDACTED]")
        out = GOOGLE_API_KEY_REGEX.replace(out, "[REDACTED_KEY]")
        out = SECRET_KV_REGEX.replace(out) { m -> "${m.groupValues[1]}${m.groupValues[2]}[REDACTED]" }
        out = EMAIL_REGEX.replace(out) { m -> maskEmail(m.value) }
        out = PHONE_REGEX.replace(out) { m ->
            // Avoid redacting pure YYYY-MM-DD dates by requiring >= 10 digits or '+' prefix
            val v = m.value
            val digitCount = v.count { it.isDigit() }
            if (v.trim().startsWith("+") || digitCount >= 10) maskPhone(v) else v
        }
        val normalized = out.replace(Regex("""\s+"""), " ").trim()
        return if (normalized.length > maxLength) normalized.take(maxLength) else normalized
    }

    fun safeThrowableSummary(error: Throwable?, fallback: String = "Operation failed"): String {
        if (error == null) return fallback
        val kind = error::class.java.simpleName.ifBlank { "Error" }
        val msg = redact(error.localizedMessage ?: error.message, 220)
        return if (msg.isBlank()) kind else "$kind: $msg"
    }
}
