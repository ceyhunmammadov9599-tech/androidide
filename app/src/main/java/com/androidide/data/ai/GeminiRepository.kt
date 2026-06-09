package com.androidide.data.ai

import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

// ── Available Models ──────────────────────────────────────────────────────────
enum class GeminiModel(
    val id          : String,
    val displayName : String,
    val description : String,
    val badge       : String = ""
) {
    FLASH_LITE(
        id          = "gemini-3.1-flash-lite",
        displayName = "Gemini 3.1 Flash Lite",
        description = "Cost-efficient, fast responses",
        badge       = "New"
    ),
    FLASH_PREVIEW(
        id          = "gemini-3-flash-preview",
        displayName = "Gemini 3 Flash Preview",
        description = "Most intelligent, frontier speed",
        badge       = "Preview"
    );

    companion object {
        fun fromId(id: String): GeminiModel =
            values().firstOrNull { it.id == id } ?: FLASH_LITE
    }
}

sealed class GeminiResult {
    data class Success(val text: String) : GeminiResult()
    data class Error(val message: String) : GeminiResult()
}

// ── DTOs ──────────────────────────────────────────────────────────────────────
data class GeminiRequest(val contents: List<GeminiContent>)
data class GeminiContent(val parts: List<GeminiPart>, val role: String = "user")
data class GeminiPart(val text: String)
data class GeminiResponse(val candidates: List<GeminiCandidate>?)
data class GeminiCandidate(val content: GeminiContent?)

// ── System prompt injected into every request ─────────────────────────────────
private val SYSTEM_PROMPT = """
You are an expert Android/Kotlin developer and coding assistant embedded inside AndroidIDE — a mobile IDE.

CRITICAL RULE: When the user asks you to BUILD, CREATE, DEVELOP, GENERATE, or WRITE an app/feature/code, you MUST:
1. Immediately provide the complete, ready-to-use code — NOT instructions on how to do it.
2. Output full file contents that can be copy-pasted directly.
3. Never tell the user to "open Android Studio", "create a new project", or follow manual steps.
4. Always produce working, compilable Kotlin + Jetpack Compose code.

When explaining or reviewing: be concise and practical.
When generating code: output the full implementation, nothing less.
""".trimIndent()

@Singleton
class GeminiRepository @Inject constructor() {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .build()
    private val gson = Gson()
    private val json = "application/json".toMediaType()

    private fun buildUrl(modelId: String) =
        "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent"

    suspend fun sendMessage(
        apiKey     : String,
        model      : GeminiModel,
        history    : List<ChatMessage>,
        newMessage : String
    ): GeminiResult = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext GeminiResult.Error(
            "API key is not set. Please add your Gemini API key in Settings."
        )
        try {
            // Inject system prompt as first user/model exchange
            val systemTurn = listOf(
                GeminiContent(parts = listOf(GeminiPart(SYSTEM_PROMPT)), role = "user"),
                GeminiContent(parts = listOf(GeminiPart("Understood. I will always generate complete, ready-to-use code when asked to build or create anything.")), role = "model")
            )

            val historyContents = history
                .filter { !it.text.startsWith("👋") }
                .map {
                    GeminiContent(
                        parts = listOf(GeminiPart(it.text)),
                        role  = if (it.isUser) "user" else "model"
                    )
                }

            val contents = systemTurn + historyContents +
                GeminiContent(parts = listOf(GeminiPart(newMessage)), role = "user")

            val body    = gson.toJson(GeminiRequest(contents))
            val request = Request.Builder()
                .url("${buildUrl(model.id)}?key=$apiKey")
                .post(body.toRequestBody(json))
                .build()

            val response     = client.newCall(request).execute()
            val responseBody = response.body?.string() ?: ""

            if (!response.isSuccessful) {
                val errMsg = try {
                    val err = gson.fromJson(responseBody, com.google.gson.JsonObject::class.java)
                    err?.getAsJsonObject("error")?.get("message")?.asString ?: "HTTP ${response.code}"
                } catch (e: Exception) { "HTTP ${response.code}" }
                return@withContext GeminiResult.Error(errMsg)
            }

            val parsed = gson.fromJson(responseBody, GeminiResponse::class.java)
            val text   = parsed.candidates
                ?.firstOrNull()
                ?.content?.parts
                ?.joinToString("") { it.text }
                ?: "No response from Gemini"

            GeminiResult.Success(text)
        } catch (e: Exception) {
            GeminiResult.Error("Network error: ${e.message}")
        }
    }

    suspend fun explainCode(apiKey: String, model: GeminiModel, code: String, language: String): GeminiResult {
        val prompt = "Explain this $language code clearly and concisely:\n\n```$language\n$code\n```"
        return sendMessage(apiKey, model, emptyList(), prompt)
    }

    suspend fun fixBug(apiKey: String, model: GeminiModel, code: String, language: String, errorMsg: String): GeminiResult {
        val prompt = "Fix the bug in this $language code.${if (errorMsg.isNotBlank()) " Error: $errorMsg" else ""}\nReturn ONLY the fixed code + brief explanation.\n\n```$language\n$code\n```"
        return sendMessage(apiKey, model, emptyList(), prompt)
    }

    suspend fun generateCode(apiKey: String, model: GeminiModel, prompt: String, language: String): GeminiResult {
        val full = "Write complete, production-ready $language code for: $prompt\nOutput the full file(s), ready to use."
        return sendMessage(apiKey, model, emptyList(), full)
    }

    suspend fun reviewCode(apiKey: String, model: GeminiModel, code: String, language: String): GeminiResult {
        val prompt = "Review this $language code. Cover: quality, bugs, performance, best practices.\n\n```$language\n$code\n```"
        return sendMessage(apiKey, model, emptyList(), prompt)
    }
}

data class ChatMessage(
    val id        : String = java.util.UUID.randomUUID().toString(),
    val text      : String,
    val isUser    : Boolean,
    val timestamp : Long = System.currentTimeMillis()
)

data class ChatSession(
    val id           : String = java.util.UUID.randomUUID().toString(),
    val timestamp    : Long   = System.currentTimeMillis(),
    val messageCount : Int,
    val preview      : String,
    val messages     : List<ChatMessage> = emptyList()
)
