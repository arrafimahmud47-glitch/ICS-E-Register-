package com.example.security

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.ArrayDeque

data class HealthEvent(
    val timestampMs: Long,
    val module: String,
    val severity: String,
    val message: String,
    val retryCount: Int = 0
)

data class HealthMetricsSnapshot(
    val totalEvents: Int = 0,
    val errorCount: Int = 0,
    val warnCount: Int = 0,
    val retrySuccessCount: Int = 0,
    val lastErrorSummary: String = ""
)

/**
 * Lightweight, privacy-safe health monitor with an in-memory bounded ring buffer
 * and safe exponential retry helper. All recorded strings pass through SecurityRedactor.
 */
object AppHealthMonitor {
    private const val MAX_EVENTS = 100
    private val lock = Any()
    private val buffer = ArrayDeque<HealthEvent>(MAX_EVENTS)
    private var totalErrors = 0
    private var totalWarns = 0
    private var totalRetrySuccesses = 0
    private var lastError = ""

    private val _snapshot = MutableStateFlow(HealthMetricsSnapshot())
    val snapshot: StateFlow<HealthMetricsSnapshot> = _snapshot.asStateFlow()

    fun recordEvent(
        module: String,
        severity: String,
        message: String,
        retryCount: Int = 0
    ) {
        val safeModule = module.trim().ifBlank { "SYSTEM" }.take(40)
        val safeSeverity = severity.trim().uppercase().let {
            if (it in setOf("INFO", "WARN", "ERROR")) it else "INFO"
        }
        val safeMessage = SecurityRedactor.redact(message, 280).ifBlank { "Event recorded" }
        val event = HealthEvent(
            timestampMs = System.currentTimeMillis(),
            module = safeModule,
            severity = safeSeverity,
            message = safeMessage,
            retryCount = retryCount.coerceAtLeast(0)
        )
        synchronized(lock) {
            if (buffer.size >= MAX_EVENTS) {
                buffer.removeFirst()
            }
            buffer.addLast(event)
            if (safeSeverity == "ERROR") {
                totalErrors += 1
                lastError = "[$safeModule] $safeMessage"
            } else if (safeSeverity == "WARN") {
                totalWarns += 1
            }
            _snapshot.value = HealthMetricsSnapshot(
                totalEvents = buffer.size,
                errorCount = totalErrors,
                warnCount = totalWarns,
                retrySuccessCount = totalRetrySuccesses,
                lastErrorSummary = lastError
            )
        }
    }

    fun recordThrowable(module: String, severity: String, error: Throwable, retryCount: Int = 0) {
        recordEvent(module, severity, SecurityRedactor.safeThrowableSummary(error), retryCount)
    }

    fun snapshotEvents(): List<HealthEvent> = synchronized(lock) { buffer.toList() }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
            totalErrors = 0
            totalWarns = 0
            totalRetrySuccesses = 0
            lastError = ""
            _snapshot.value = HealthMetricsSnapshot()
        }
    }

    suspend fun <T> withRetry(
        module: String,
        maxAttempts: Int = 2,
        initialDelayMs: Long = 350L,
        shouldRetry: (Throwable) -> Boolean = { true },
        block: suspend (attempt: Int) -> T
    ): T {
        val attempts = maxAttempts.coerceIn(1, 4)
        var currentDelay = initialDelayMs.coerceAtLeast(50L)
        var lastThrowable: Throwable? = null
        for (attempt in 1..attempts) {
            try {
                val res = block(attempt)
                if (attempt > 1) {
                    synchronized(lock) {
                        totalRetrySuccesses += 1
                        _snapshot.value = _snapshot.value.copy(retrySuccessCount = totalRetrySuccesses)
                    }
                    recordEvent(module, "INFO", "Recovered on retry attempt #$attempt", retryCount = attempt - 1)
                }
                return res
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastThrowable = t
                if (attempt >= attempts || !shouldRetry(t)) {
                    recordThrowable(module, "ERROR", t, retryCount = attempt - 1)
                    throw t
                }
                recordThrowable(module, "WARN", t, retryCount = attempt)
                delay(currentDelay)
                currentDelay = (currentDelay * 2).coerceAtMost(2_500L)
            }
        }
        throw (lastThrowable ?: IllegalStateException("Retry exhausted"))
    }
}
