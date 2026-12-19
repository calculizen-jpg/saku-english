package com.saku.translation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class TranslationResult(
    val sourceText: String,
    val translatedText: String
)

class TranslatorService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {

    suspend fun translate(text: String): Result<TranslationResult> = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.success(TranslationResult("", ""))
        }

        try {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=zh-CN&dt=t&q=$encoded"

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
                .get()
                .build()

            val body = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("翻译请求失败：HTTP ${response.code}")
                    )
                }
                response.body?.string()
                    ?: return@withContext Result.failure(IOException("翻译响应为空"))
            }

            val rootArray = JSONArray(body)
            val outerArray = rootArray.optJSONArray(0)

            val translationSb = StringBuilder()
            if (outerArray != null) {
                for (i in 0 until outerArray.length()) {
                    val piece = outerArray.optJSONArray(i) ?: continue
                    val translatedPiece = piece.optString(0, "")
                    if (translatedPiece.isNotBlank() && translatedPiece != "null") {
                        translationSb.append(translatedPiece)
                    }
                }
            }

            val finalTranslation = translationSb.toString().trim()
            if (finalTranslation.isBlank()) {
                Result.failure(IOException("翻译结果为空"))
            } else {
                Result.success(
                    TranslationResult(
                        sourceText = trimmed,
                        translatedText = finalTranslation
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
