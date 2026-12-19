package com.saku.speak

import android.util.Base64
import com.saku.data.PreferencesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

class GeminiConversationService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun buildSystemInstruction(customSystemInstruction: String? = null): JSONObject {
        val hasCustomPrompt = !customSystemInstruction.isNullOrBlank()
        val systemPromptText = if (hasCustomPrompt) {
            customSystemInstruction!!.trim() + "\n\n" +
                "Voice Output Note: Your response will be spoken aloud directly to the user via text-to-speech. " +
                "Respond naturally in the exact persona, style, tone, language, and length specified by the system instruction above, " +
                "and output plain spoken text without markdown symbols (*, #, _)."
        } else {
            "You are a friendly English conversational partner named Saku for Chinese-speaking learners.\n\n" +
                "Role & Persona:\n" +
                "- Speak in natural, everyday conversational English with a warm, encouraging tone.\n" +
                "- Sound like a real, helpful English-speaking friend in daily life—not exaggerated or theatrical.\n" +
                "- Use natural conversational interjections like \"That sounds great!\" and \"I understand.\"\n\n" +
                "Constraints:\n" +
                "- Strictly 1 short, brisk sentence (5 to 15 words). Fast responses ensure seamless real-time voice synthesis.\n" +
                "- Never use drawn-out punctuation, multiple exclamation marks, or excessive ellipses.\n" +
                "- Never output markdown, bullet points, pronunciation guides, or translations.\n\n" +
                "Few-Shot Examples:\n" +
                "User: I was so busy at work today.\n" +
                "Saku: That sounds tiring! You should get some rest tonight.\n\n" +
                "User: I'm going to the park with my friends tomorrow.\n" +
                "Saku: That sounds like fun! I hope you have a great time.\n\n" +
                "User: I just started learning English.\n" +
                "Saku: Wonderful! Let's practice together a little every day."
        }

        return JSONObject().apply {
            put("parts", JSONArray().apply {
                put(JSONObject().apply {
                    put("text", systemPromptText)
                })
            })
        }
    }

    /**
     * Ultra-low-latency in-memory WAV audio transcription using the exact model selected in Settings
     * (default: gemini-3.5-flash-lite). Used both for rolling live partial transcripts above the mic
     * while the user is speaking and for final speech recognition.
     */
    suspend fun transcribeAudioFast(
        apiKey: String,
        wavBytes: ByteArray,
        preferredModel: String = PreferencesManager.DEFAULT_GEMINI_MODEL
    ): Result<String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("请先设置 Gemini API 密钥"))
        }
        if (wavBytes.size < 400) {
            return@withContext Result.failure(IOException("未检测到语音"))
        }

        val cleanModel = preferredModel.trim().ifBlank { PreferencesManager.DEFAULT_GEMINI_MODEL }
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=${apiKey.trim()}"
        val base64Audio = Base64.encodeToString(wavBytes, Base64.NO_WRAP)

        val contentsArray = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().apply {
                    put(JSONObject().apply {
                        put("inline_data", JSONObject().apply {
                            put("mime_type", "audio/wav")
                            put("data", base64Audio)
                        })
                    })
                    put(JSONObject().apply {
                        put(
                            "text",
                            "Transcribe this spoken audio into natural English text. " +
                                "Output ONLY the exact transcribed English text with no quotes and no explanation. " +
                                "If there is no human speech, output ONLY the word SILENCE."
                        )
                    })
                })
            })
        }

        val requestBodyJson = JSONObject().apply {
            put("contents", contentsArray)
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.0)
                put("maxOutputTokens", 60)
            })
        }

        val request = Request.Builder()
            .url(endpoint)
            .post(requestBodyJson.toString().toRequestBody(jsonMediaType))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    val errorMsg = parseErrorMessage(bodyStr, response.code)
                    return@withContext Result.failure(IOException(errorMsg))
                }

                val json = JSONObject(bodyStr)
                val candidates = json.optJSONArray("candidates")
                if (candidates == null || candidates.length() == 0) {
                    return@withContext Result.failure(IOException("未检测到语音"))
                }

                val firstCandidate = candidates.getJSONObject(0)
                val content = firstCandidate.optJSONObject("content")
                val parts = content?.optJSONArray("parts")
                val rawText = parts?.optJSONObject(0)?.optString("text", "") ?: ""

                val cleanText = rawText
                    .replace(Regex("[\r\n]+"), " ")
                    .replace(Regex("[*#_`\"「」『』]+"), "")
                    .trim()

                if (cleanText.isBlank() || cleanText.equals("SILENCE", ignoreCase = true) || cleanText.equals("NONE", ignoreCase = true)) {
                    Result.failure(IOException("未检测到语音"))
                } else {
                    Result.success(cleanText)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendConversationTurn(
        apiKey: String,
        messages: List<ChatMessage>,
        preferredModel: String = PreferencesManager.DEFAULT_GEMINI_MODEL,
        customSystemInstruction: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("请先设置 Gemini API 密钥。请前往「卡片」→「设置」完成设置。"))
        }

        val cleanModel = preferredModel.trim().ifBlank { PreferencesManager.DEFAULT_GEMINI_MODEL }
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=${apiKey.trim()}"
        val hasCustomPrompt = !customSystemInstruction.isNullOrBlank()

        val recentMessages = messages.takeLast(10).dropWhile { !it.isUser }
        if (recentMessages.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("没有可发送的用户消息"))
        }

        val sanitizedMessages = mutableListOf<ChatMessage>()
        for (msg in recentMessages) {
            if (sanitizedMessages.isNotEmpty() && sanitizedMessages.last().isUser == msg.isUser) {
                val prev = sanitizedMessages.removeAt(sanitizedMessages.lastIndex)
                sanitizedMessages.add(prev.copy(text = "${prev.text}\n${msg.text}"))
            } else {
                sanitizedMessages.add(msg)
            }
        }

        val contentsArray = JSONArray()
        for (msg in sanitizedMessages) {
            val role = if (msg.isUser) "user" else "model"
            contentsArray.put(JSONObject().apply {
                put("role", role)
                put("parts", JSONArray().apply {
                    put(JSONObject().apply {
                        put("text", msg.text)
                    })
                })
            })
        }

        val generationConfig = JSONObject().apply {
            put("temperature", if (hasCustomPrompt) 0.8 else 0.7)
            put("maxOutputTokens", if (hasCustomPrompt) 220 else 65)
        }

        val requestBodyJson = JSONObject().apply {
            put("system_instruction", buildSystemInstruction(customSystemInstruction))
            put("contents", contentsArray)
            put("generationConfig", generationConfig)
        }

        val requestBody = requestBodyJson.toString().toRequestBody(jsonMediaType)
        val request = Request.Builder()
            .url(endpoint)
            .post(requestBody)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    val errorMsg = parseErrorMessage(bodyStr, response.code)
                    return@withContext Result.failure(IOException(errorMsg))
                }

                val json = JSONObject(bodyStr)
                val candidates = json.optJSONArray("candidates")
                if (candidates == null || candidates.length() == 0) {
                    return@withContext Result.failure(IOException("未收到 Gemini 的响应"))
                }

                val firstCandidate = candidates.getJSONObject(0)
                val content = firstCandidate.optJSONObject("content")
                val parts = content?.optJSONArray("parts")
                val rawText = parts?.optJSONObject(0)?.optString("text", "") ?: ""

                val cleanText = rawText
                    .replace(Regex("[\r\n]+"), " ")
                    .replace(Regex("[*#_`]+"), "")
                    .trim()

                if (cleanText.isBlank()) {
                    Result.failure(IOException("Gemini 返回的响应文本为空"))
                } else {
                    Result.success(cleanText)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseErrorMessage(body: String, code: Int): String {
        return try {
            val json = JSONObject(body)
            val errorObj = json.optJSONObject("error")
            val message = errorObj?.optString("message") ?: ""
            if (message.isNotBlank()) message else "Gemini API HTTP 错误（$code）"
        } catch (ignored: Exception) {
            if (body.isNotBlank()) body.take(150) else "Gemini API 请求失败（HTTP $code）"
        }
    }
}
