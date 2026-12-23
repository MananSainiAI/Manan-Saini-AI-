package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max

private const val TAG = "GeminiAiService"
private const val ULTIMATE_PRIMARY_TIMEOUT_MS = 28_000L
private const val APEX_PRIMARY_TIMEOUT_MS = 38_000L
private const val FALLBACK_TIMEOUT_MS = 22_000L
private const val UTILITY_TIMEOUT_MS = 14_000L
private const val MAX_IMAGE_DIM = 1536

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

class GeminiAiService {
    private val followUpSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.string(description = "A concise follow-up question under 58 characters"),
                description = "Exactly 3 crisp follow-up questions the user could tap next"
            )
        )
    )

    private val titleSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "A crisp 3 to 5 word conversation title without quotes or punctuation")
        )
    )

    private val followUpModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = followUpSchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val titleModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = titleSchema
                maxOutputTokens = 512
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private fun buildSystemPrompt(persona: AssistantPersona, customInstruction: String): Content {
        val combined = buildString {
            append(persona.systemDirective)
            append("\nDeliver elite, accurate, deeply structured answers with zero filler. Use clean Markdown headings, bold key phrases, tables when comparing, and fenced code blocks with language tags for code.")
            if (customInstruction.isNotBlank()) {
                append("\n\nUser custom preferences:\n")
                append(customInstruction.trim())
            }
        }
        return content("system") { text(combined) }
    }

    private fun createModel(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                this.thinkingLevel = thinkingLevel
            }
        },
        systemInstruction = systemInstruction
    )

    private fun isTransientFailure(e: Exception): Boolean {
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

    suspend fun streamReply(
        history: List<ChatMessage>,
        userPrompt: String,
        imageBitmap: Bitmap?,
        mode: AiMode,
        persona: AssistantPersona,
        customInstruction: String,
        onChunk: (String) -> Unit
    ): String {
        val sysPrompt = buildSystemPrompt(persona, customInstruction)
        val sdkHistory = history.takeLast(24).map { msg ->
            content(role = if (msg.isUser) "user" else "model") {
                text(msg.text)
            }
        }
        val promptContent = content("user") {
            if (imageBitmap != null) {
                image(imageBitmap)
            }
            text(userPrompt)
        }

        // Set peak reasoning levels: MEDIUM for Ultimate, HIGH (Apex Max) for Deep Think
        val primaryName = when (mode) {
            AiMode.FLASH -> "gemini-3.5-flash-lite"
            AiMode.ULTIMATE, AiMode.DEEP_THINK -> "gemini-4-hydrogen"
        }
        val primaryLevel = when (mode) {
            AiMode.FLASH -> ThinkingLevel.MINIMAL
            AiMode.ULTIMATE -> ThinkingLevel.MEDIUM
            AiMode.DEEP_THINK -> ThinkingLevel.HIGH
        }
        val primaryTimeout = when (mode) {
            AiMode.DEEP_THINK -> APEX_PRIMARY_TIMEOUT_MS
            else -> ULTIMATE_PRIMARY_TIMEOUT_MS
        }

        val primaryModel by lazy { createModel(primaryName, primaryLevel, sysPrompt) }
        val fallbackModel by lazy {
            createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sysPrompt)
        }

        suspend fun execute(model: GenerativeModel): String {
            val chat = model.startChat(history = sdkHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            return buffer.toString()
        }

        if (mode == AiMode.FLASH) {
            return withTimeout(30_000L) { execute(primaryModel) }
        }

        try {
            return withTimeout(primaryTimeout) { execute(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeout}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; failing over to flash-lite", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) { execute(fallbackModel) }
    }

    suspend fun generateFollowUps(userPrompt: String, modelReply: String): List<String> {
        return try {
            val prompt = "User asked:\n${userPrompt.take(500)}\n\nAssistant replied:\n${modelReply.take(900)}\n\nGenerate 3 crisp, genuinely helpful next questions the user might want to ask."
            val raw = withTimeout(UTILITY_TIMEOUT_MS) {
                val buffer = StringBuilder()
                followUpModel.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (raw.isBlank()) return emptyList()
            val arr = JSONObject(raw).optJSONArray("suggestions") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length().coerceAtMost(3)) {
                    val item = arr.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Follow-up suggestions skipped: ${e.message}")
            emptyList()
        }
    }

    suspend fun generateSmartTitle(firstPrompt: String): String? {
        return try {
            val prompt = "Create a sharp 3 to 5 word title for a chat starting with:\n${firstPrompt.take(400)}"
            val raw = withTimeout(UTILITY_TIMEOUT_MS) {
                val buffer = StringBuilder()
                titleModel.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (raw.isBlank()) return null
            JSONObject(raw).optString("title").trim().take(60).ifBlank { null }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Smart title skipped: ${e.message}")
            null
        }
    }

    suspend fun loadScaledBitmap(context: Context, uri: Uri): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val largest = max(bounds.outWidth, bounds.outHeight)
                var sampleSize = 1
                while (largest / sampleSize > MAX_IMAGE_DIM * 2) {
                    sampleSize *= 2
                }
                val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOptions)
                } ?: return@withContext null

                val maxSide = max(raw.width, raw.height)
                if (maxSide <= MAX_IMAGE_DIM) {
                    raw
                } else {
                    val ratio = MAX_IMAGE_DIM.toFloat() / maxSide.toFloat()
                    Bitmap.createScaledBitmap(
                        raw,
                        (raw.width * ratio).toInt().coerceAtLeast(1),
                        (raw.height * ratio).toInt().coerceAtLeast(1),
                        true
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode attached image", e)
                null
            }
        }
}
