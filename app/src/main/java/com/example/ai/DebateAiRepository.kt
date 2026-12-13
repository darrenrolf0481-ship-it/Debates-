package com.example.ai

import android.util.Log
import com.example.model.AgentConfig
import com.example.model.AppSettings
import com.example.model.Provider
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

private const val TAG = "DebateAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val DEFAULT_PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_GEMINI_MODEL = "gemini-3.5-flash-lite"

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

class DebateAiRepository {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun generateResponse(
        prompt: String,
        agent: AgentConfig,
        settings: AppSettings,
        onStreamingChunk: (String) -> Unit
    ): String {
        return when (agent.provider) {
            Provider.GOOGLE -> generateWithFirebaseAi(prompt, agent, onStreamingChunk)
            Provider.OPENROUTER -> generateWithOpenRouter(prompt, agent, settings, onStreamingChunk)
            Provider.OLLAMA -> generateWithOllama(prompt, agent, settings, onStreamingChunk)
        }
    }

    private fun resolveSupportedGeminiModel(requested: String): Pair<String, ThinkingLevel> {
        val normalized = requested.trim().lowercase()
        return when (normalized) {
            "gemini-4-hydrogen" -> "gemini-4-hydrogen" to ThinkingLevel.LOW
            "gemini-3.5-flash-lite" -> "gemini-3.5-flash-lite" to ThinkingLevel.MINIMAL
            "gemini-3.8-flash" -> "gemini-3.8-flash" to ThinkingLevel.LOW
            "gemini-4-argon" -> "gemini-4-argon" to ThinkingLevel.LOW
            else -> DEFAULT_PRIMARY_MODEL to ThinkingLevel.LOW
        }
    }

    private fun createGeminiModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel {
        val sysInstruction = systemPrompt.trim().takeIf { it.isNotEmpty() }?.let {
            content { text(it) }
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = sysInstruction
        )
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

    private suspend fun streamFromModel(
        model: GenerativeModel,
        prompt: String,
        onStreamingChunk: (String) -> Unit
    ): String {
        val accumulated = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                accumulated.append(delta)
                onStreamingChunk(accumulated.toString())
            }
        }
        return accumulated.toString()
    }

    private suspend fun generateWithFirebaseAi(
        prompt: String,
        agent: AgentConfig,
        onStreamingChunk: (String) -> Unit
    ): String {
        val (primaryName, primaryLevel) = resolveSupportedGeminiModel(agent.model)
        val primaryModel = createGeminiModel(primaryName, primaryLevel, agent.systemPrompt)

        if (primaryName == FALLBACK_GEMINI_MODEL) {
            return withTimeout(FALLBACK_TIMEOUT_MS) {
                streamFromModel(primaryModel, prompt, onStreamingChunk)
            }
        }

        val fallbackModel = createGeminiModel(
            modelName = FALLBACK_GEMINI_MODEL,
            level = ThinkingLevel.MINIMAL,
            systemPrompt = agent.systemPrompt
        )

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                streamFromModel(primaryModel, prompt, onStreamingChunk)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ($primaryName) timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $FALLBACK_GEMINI_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model ($primaryName) hit transient error; falling back to $FALLBACK_GEMINI_MODEL", e)
        }

        onStreamingChunk("")
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            streamFromModel(fallbackModel, prompt, onStreamingChunk)
        }
    }

    private suspend fun generateWithOpenRouter(
        prompt: String,
        agent: AgentConfig,
        settings: AppSettings,
        onStreamingChunk: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val apiKey = settings.openRouterApiKey.trim()
        if (apiKey.isEmpty()) {
            throw IllegalStateException("OpenRouter API key is required for ${agent.name}. Add it in Engine settings or switch provider to Gemini AI.")
        }

        val messages = JSONArray().apply {
            if (agent.systemPrompt.isNotBlank()) {
                put(JSONObject().put("role", "system").put("content", agent.systemPrompt))
            }
            put(JSONObject().put("role", "user").put("content", prompt))
        }

        val payload = JSONObject()
            .put("model", agent.model.ifBlank { Provider.OPENROUTER.defaultModel })
            .put("messages", messages)

        val request = Request.Builder()
            .url("https://openrouter.ai/api/v1/chat/completions")
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(bodyStr) }.getOrNull()
            if (!response.isSuccessful) {
                val errMsg = extractJsonError(json, "OpenRouter HTTP ${response.code}")
                throw IOException(errMsg)
            }
            val text = json
                ?.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content", "")
                .orEmpty()
            onStreamingChunk(text)
            text
        }
    }

    private suspend fun generateWithOllama(
        prompt: String,
        agent: AgentConfig,
        settings: AppSettings,
        onStreamingChunk: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val baseUrl = settings.ollamaBaseUrl.trim().trimEnd('/').ifBlank { "http://10.0.2.2:11434" }
        val payload = JSONObject()
            .put("model", agent.model.ifBlank { Provider.OLLAMA.defaultModel })
            .put("prompt", prompt)
            .put("system", agent.systemPrompt)
            .put("stream", false)

        val request = Request.Builder()
            .url("$baseUrl/api/generate")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(bodyStr) }.getOrNull()
            if (!response.isSuccessful) {
                val errMsg = extractJsonError(json, "Ollama HTTP ${response.code}")
                throw IOException(errMsg)
            }
            val text = json?.optString("response", "").orEmpty()
            onStreamingChunk(text)
            text
        }
    }

    private fun extractJsonError(json: JSONObject?, fallback: String): String {
        if (json == null) return fallback
        val errObj = json.opt("error")
        return when (errObj) {
            is String -> errObj.ifBlank { fallback }
            is JSONObject -> errObj.optString("message", fallback).ifBlank { fallback }
            else -> fallback
        }
    }
}
