package com.example.security

enum class RateLimitedAction(val maxRequests: Int, val windowMillis: Long) {
    AI_QUERY(maxRequests = 8, windowMillis = 60_000L),
    ANALYTICS_EXPORT(maxRequests = 10, windowMillis = 60_000L),
    QR_VERIFY_LOOKUP(maxRequests = 15, windowMillis = 60_000L),
    BACKUP_OPERATION(maxRequests = 5, windowMillis = 60_000L),
    AUTH_ATTEMPT(maxRequests = 6, windowMillis = 60_000L)
}

data class RateLimitDecision(
    val allowed: Boolean,
    val remainingAttempts: Int,
    val retryAfterSeconds: Long
)

/**
 * Thread-safe in-memory sliding-window rate limiter to protect sensitive exports,
 * AI calls, public verification lookups, and backup triggers against rapid abuse.
 */
object ActionRateLimiter {
    private val lock = Any()
    private val historyByKey = mutableMapOf<String, MutableList<Long>>()

    fun checkAndConsume(
        action: RateLimitedAction,
        actorKey: String = "default",
        nowMillis: Long = System.currentTimeMillis()
    ): RateLimitDecision {
        val bucketKey = "${action.name}:${actorKey.trim().ifBlank { "default" }}"
        synchronized(lock) {
            val cutoff = nowMillis - action.windowMillis
            val timestamps = historyByKey.getOrPut(bucketKey) { mutableListOf() }
            timestamps.removeAll { it <= cutoff }
            if (timestamps.size >= action.maxRequests) {
                val oldest = timestamps.minOrNull() ?: nowMillis
                val retryMs = ((oldest + action.windowMillis) - nowMillis).coerceAtLeast(1_000L)
                return RateLimitDecision(
                    allowed = false,
                    remainingAttempts = 0,
                    retryAfterSeconds = (retryMs + 999L) / 1000L
                )
            }
            timestamps += nowMillis
            return RateLimitDecision(
                allowed = true,
                remainingAttempts = (action.maxRequests - timestamps.size).coerceAtLeast(0),
                retryAfterSeconds = 0L
            )
        }
    }

    fun reset(actorKey: String? = null) {
        synchronized(lock) {
            if (actorKey == null) {
                historyByKey.clear()
            } else {
                val suffix = ":$actorKey"
                historyByKey.keys.removeAll { it.endsWith(suffix) }
            }
        }
    }
}
