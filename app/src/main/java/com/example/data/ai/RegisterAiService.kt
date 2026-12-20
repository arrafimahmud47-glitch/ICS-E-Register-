package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.security.AppHealthMonitor
import com.example.security.SecurityRedactor
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "RegisterAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class RegisterAspectRatio(val label: String, val ratioValue: Float) {
    RATIO_1_1("1:1", 1f),
    RATIO_2_3("2:3", 2f / 3f),
    RATIO_3_2("3:2", 3f / 2f),
    RATIO_3_4("3:4", 3f / 4f),
    RATIO_4_3("4:3", 4f / 3f),
    RATIO_9_16("9:16", 9f / 16f),
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_21_9("21:9", 21f / 9f);

    fun toFirebaseAspectRatio(): AspectRatio = when (this) {
        RATIO_1_1 -> AspectRatio.SQUARE_1x1
        RATIO_2_3 -> AspectRatio.PORTRAIT_2x3
        RATIO_3_2 -> AspectRatio.LANDSCAPE_3x2
        RATIO_3_4 -> AspectRatio.PORTRAIT_3x4
        RATIO_4_3 -> AspectRatio.LANDSCAPE_4x3
        RATIO_9_16 -> AspectRatio.PORTRAIT_9x16
        RATIO_16_9 -> AspectRatio.LANDSCAPE_16x9
        RATIO_21_9 -> AspectRatio.LANDSCAPE_21x9
    }
}

enum class ImageQualityTier(val modelName: String) {
    STANDARD("gemini-nano-banana-2.1"),
    STUDIO("gemini-3-pro-image")
}

data class GroundingSource(
    val title: String,
    val url: String
)

data class GroundedSearchResult(
    val answerText: String,
    val searchQueries: List<String>,
    val sources: List<GroundingSource>,
    val searchEntryPointHtml: String? = null
)

class RegisterAiService {

    private fun createGroundedSearchModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            tools = listOf(Tool.googleSearch()),
            systemInstruction = content {
                text(
                    "You are an administrative research assistant for E-Register. " +
                        "Respond concisely and accurately in the same language as the user's query (Bengali or English). " +
                        "Use Google Search grounding for up-to-date regulations, dates, currency rates, and public administrative facts."
                )
            }
        )

    private val primarySearchModel by lazy {
        createGroundedSearchModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackSearchModel by lazy {
        createGroundedSearchModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun createAssistantModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(com.example.data.model.AiSafetyContextBuilder.SYSTEM_SAFETY_RULES)
            }
        )

    private val primaryAssistantModel by lazy {
        createAssistantModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackAssistantModel by lazy {
        createAssistantModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    suspend fun assistStream(
        redactedPrompt: String,
        onPartialText: (String) -> Unit
    ): String {
        return runWithFallback(primaryAssistantModel, fallbackAssistantModel) { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(redactedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartialText(accumulated.toString())
                }
            }
            if (accumulated.isBlank()) {
                val unary = model.generateContent(redactedPrompt)
                unary.text?.takeIf { it.isNotBlank() }?.let { accumulated.append(it) }
            }
            val fullText = SecurityRedactor.redact(accumulated.toString(), 6000)
            if (fullText.isBlank()) {
                throw IllegalStateException("Assistant returned an empty response.")
            }
            fullText
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            val safe = SecurityRedactor.safeThrowableSummary(e)
            AppHealthMonitor.recordEvent("AI", "WARN", "Primary search timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back")
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back ($safe)")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            val safe = SecurityRedactor.safeThrowableSummary(e)
            AppHealthMonitor.recordEvent("AI", "WARN", "Primary transient failure; falling back: $safe")
            Log.w(TAG, "Primary model hit transient error; falling back ($safe)")
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun searchGroundedStream(
        query: String,
        onPartialText: (String) -> Unit
    ): GroundedSearchResult {
        return runWithFallback(primarySearchModel, fallbackSearchModel) { model ->
            val accumulated = StringBuilder()
            val queries = linkedSetOf<String>()
            val sources = linkedMapOf<String, GroundingSource>()
            var entryPointHtml: String? = null

            model.generateContentStream(query).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartialText(accumulated.toString())
                }
                val meta = chunk.candidates.firstOrNull()?.groundingMetadata
                meta?.searchEntryPoint?.renderedContent?.takeIf { it.isNotBlank() }?.let {
                    entryPointHtml = it
                }
                meta?.webSearchQueries?.forEach { q ->
                    if (q.isNotBlank()) queries.add(q)
                }
                meta?.groundingChunks?.forEach { gChunk ->
                    val web = gChunk.web
                    val uri = web?.uri
                    val title = web?.title
                    if (!uri.isNullOrBlank()) {
                        sources[uri] = GroundingSource(
                            title = title?.takeIf { it.isNotBlank() } ?: uri,
                            url = uri
                        )
                    }
                }
            }

            if (accumulated.isBlank()) {
                val unary = model.generateContent(query)
                unary.text?.takeIf { it.isNotBlank() }?.let { accumulated.append(it) }
                val meta = unary.candidates.firstOrNull()?.groundingMetadata
                meta?.searchEntryPoint?.renderedContent?.takeIf { it.isNotBlank() }?.let {
                    entryPointHtml = it
                }
                meta?.webSearchQueries?.forEach { q ->
                    if (q.isNotBlank()) queries.add(q)
                }
                meta?.groundingChunks?.forEach { gChunk ->
                    val web = gChunk.web
                    val uri = web?.uri
                    val title = web?.title
                    if (!uri.isNullOrBlank()) {
                        sources[uri] = GroundingSource(
                            title = title?.takeIf { it.isNotBlank() } ?: uri,
                            url = uri
                        )
                    }
                }
            }

            val fullText = accumulated.toString()
            if (fullText.isBlank()) {
                throw IllegalStateException("Model returned an empty response for grounded search.")
            }
            GroundedSearchResult(
                answerText = fullText,
                searchQueries = queries.toList(),
                sources = sources.values.toList(),
                searchEntryPointHtml = entryPointHtml
            )
        }
    }

    suspend fun generateVisualAsset(
        prompt: String,
        aspectRatio: RegisterAspectRatio,
        qualityTier: ImageQualityTier
    ): Bitmap {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(aspectRatio.toFirebaseAspectRatio())
                .setImageSize(ImageSize.SIZE_1K)
                .build()
        }
        val model = Firebase.ai.generativeModel(
            modelName = qualityTier.modelName,
            generationConfig = config
        )
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = model.generateContent(prompt)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image
                ?: throw IllegalStateException("No image was returned by ${qualityTier.modelName}.")
        }
    }

    companion object {
        fun formatSearchErrorMessage(error: Throwable, languageIsBengali: Boolean): String {
            val raw = SecurityRedactor.redact(error.localizedMessage, 220)
            val lower = raw.lowercase()
            return when {
                "app check" in lower || "403" in lower -> if (languageIsBengali) {
                    "Firebase App Check যাচাইকরণ ব্যর্থ হয়েছে (HTTP 403)। নিচের 'Google.com-এ সার্চ করুন' বাটন ব্যবহার করুন বা ইন্টেন্ট টোকেন/অ্যাপ যাচাই নিশ্চিত করুন।\nবিস্তারিত: $raw"
                } else {
                    "Firebase App Check attestation failed (HTTP 403). You can use 'Open in Google Search' below or check App Check configuration.\nDetails: $raw"
                }
                "unable to resolve host" in lower || "network" in lower || "connect" in lower -> if (languageIsBengali) {
                    "ইন্টারনেট সংযোগ পাওয়া যায়নি। সংযোগ পরীক্ষা করে আবার চেষ্টা করুন।\nবিস্তারিত: $raw"
                } else {
                    "No internet connection detected. Check your network and try again.\nDetails: $raw"
                }
                else -> raw.ifBlank {
                    if (languageIsBengali) "Google Search গ্রাউন্ডিং ব্যর্থ হয়েছে।" else "Grounded search failed."
                }
            }
        }
    }
}
