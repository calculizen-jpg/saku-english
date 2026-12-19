package com.saku.reading

import com.saku.data.AnkiVocabularyItem
import com.saku.data.GeneratedStory
import com.saku.data.PreferencesManager
import com.saku.data.StoryQuizQuestion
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

class GeminiStoryService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun generateStory(
        apiKey: String,
        jlptLevel: String,
        vocabularyList: List<AnkiVocabularyItem>,
        preferredModel: String = PreferencesManager.DEFAULT_GEMINI_MODEL,
        theme: String? = null,
        topic: String? = null
    ): Result<GeneratedStory> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("请先设置 Gemini API 密钥"))
        }

        // Select up to 25 target words from available learned flashcards (studied or suspended)
        val studiedPool = vocabularyList.filter { !it.isSuspended }
        val suspendedPool = vocabularyList.filter { it.isSuspended }

        val selectedWords = if (studiedPool.isNotEmpty() && suspendedPool.isNotEmpty()) {
            (studiedPool.shuffled().take(18) + suspendedPool.shuffled().take(10)).distinctBy { it.displayWord }
        } else if (studiedPool.isNotEmpty()) {
            studiedPool.shuffled().take(25).distinctBy { it.displayWord }
        } else if (suspendedPool.isNotEmpty()) {
            suspendedPool.shuffled().take(25).distinctBy { it.displayWord }
        } else {
            emptyList()
        }

        val wordPromptList = if (selectedWords.isNotEmpty()) {
            selectedWords.joinToString(", ") { item ->
                val word = item.displayWord
                val reading = if (item.reading.isNotBlank() && item.reading != word) " (${item.reading})" else ""
                val meaning = if (item.meaning.isNotBlank()) " [${item.meaning.take(30)}]" else ""
                "$word$reading$meaning"
            }
        } else {
            ""
        }

        val prompt = buildJlptStoryPrompt(jlptLevel, wordPromptList, theme, topic)

        // Directly call preferred model with zero fallbacks to ensure maximum speed.
        // If an error occurs, fail immediately and prompt the user to switch models.
        try {
            val story = callGeminiApi(
                apiKey = apiKey,
                model = preferredModel,
                prompt = prompt,
                jlptLevel = jlptLevel,
                targetWords = selectedWords.map { it.displayWord },
                theme = theme,
                topic = topic
            )
            Result.success(story)
        } catch (e: Exception) {
            val errorDetails = e.message ?: "未知错误"
            val userMsg = "模型「$preferredModel」调用失败：$errorDetails\n请点击上方的模型选择器，切换到其他模型（例如 Gemini 3.5 Flash-Lite 或 Gemini 3.8 Flash）。"
            Result.failure(IOException(userMsg, e))
        }
    }

    private fun callGeminiApi(
        apiKey: String,
        model: String,
        prompt: String,
        jlptLevel: String,
        targetWords: List<String>,
        theme: String? = null,
        topic: String? = null
    ): GeneratedStory {
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

        val requestJson = JSONObject().apply {
            val contentsArr = JSONArray().apply {
                val contentObj = JSONObject().apply {
                    val partsArr = JSONArray().apply {
                        val partObj = JSONObject().apply {
                            put("text", prompt)
                        }
                        put(partObj)
                    }
                    put("parts", partsArr)
                }
                put(contentObj)
            }
            put("contents", contentsArr)

            val generationConfig = JSONObject().apply {
                put("temperature", 0.7)
                put("maxOutputTokens", 2048)
                put("responseMimeType", "application/json")
            }
            put("generationConfig", generationConfig)
        }

        val requestBody = requestJson.toString().toRequestBody(jsonMediaType)
        val request = Request.Builder()
            .url(endpoint)
            .post(requestBody)
            .build()

        val responseBody = client.newCall(request).execute().use { response ->
            val body = response.body?.string() ?: ""
            if (!response.isSuccessful) {
                val errorMsg = try {
                    val errorJson = JSONObject(body)
                    errorJson.optJSONObject("error")?.optString("message") ?: "HTTP ${response.code}: ${response.message}"
                } catch (e: Exception) {
                    "HTTP ${response.code}: ${response.message}"
                }
                throw IOException(errorMsg)
            }
            body
        }

        val responseJson = JSONObject(responseBody)
        val candidates = responseJson.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            throw IOException("Gemini 未生成任何响应")
        }

        val firstCandidate = candidates.getJSONObject(0)
        val contentObj = firstCandidate.optJSONObject("content")
        val partsArr = contentObj?.optJSONArray("parts")
        if (partsArr == null || partsArr.length() == 0) {
            throw IOException("Gemini 返回的响应内容为空")
        }

        val rawText = partsArr.getJSONObject(0).optString("text", "").trim()
        if (rawText.isBlank()) {
            throw IOException("故事文本为空")
        }

        return parseStoryResponse(rawText, jlptLevel, targetWords, theme, topic)
    }

    private fun parseStoryResponse(
        rawText: String,
        jlptLevel: String,
        targetWords: List<String>,
        theme: String? = null,
        topic: String? = null
    ): GeneratedStory {
        val clean = cleanJsonString(rawText)
        return try {
            val json = JSONObject(clean)
            val title = json.optString("title", "英语故事 ($jlptLevel)").ifBlank { "英语故事 ($jlptLevel)" }
            val storyContent = json.optString("storyEnglish", "").ifBlank { json.optString("content", rawText) }

            val qArray = json.optJSONArray("questions")
            val questions = mutableListOf<StoryQuizQuestion>()
            if (qArray != null) {
                for (i in 0 until qArray.length()) {
                    val qObj = qArray.optJSONObject(i) ?: continue
                    val optsArray = qObj.optJSONArray("options")
                    val opts = mutableListOf<String>()
                    if (optsArray != null) {
                        for (j in 0 until optsArray.length()) {
                            opts.add(optsArray.getString(j))
                        }
                    }
                    if (opts.isNotEmpty()) {
                        questions.add(
                            StoryQuizQuestion(
                                id = qObj.optInt("id", i + 1),
                                questionText = qObj.optString("questionText", ""),
                                options = opts,
                                correctOptionIndex = qObj.optInt("correctOptionIndex", 0),
                                explanation = qObj.optString("explanation", "")
                            )
                        )
                    }
                }
            }

            GeneratedStory(
                id = UUID.randomUUID().toString(),
                title = title,
                content = storyContent,
                jlptLevel = jlptLevel,
                createdAt = System.currentTimeMillis(),
                targetWords = targetWords,
                questions = questions,
                theme = theme,
                topic = topic
            )
        } catch (e: Exception) {
            // Fallback for raw text responses
            var title = "英语故事 ($jlptLevel)"
            var body = rawText
            val lines = rawText.lines()
            if (lines.isNotEmpty()) {
                val firstLine = lines.first().trim()
                if (firstLine.startsWith("Title:") || firstLine.startsWith("Title：") || firstLine.startsWith("#")) {
                    title = firstLine.removePrefix("Title:").removePrefix("Title：").removePrefix("#").trim()
                    body = lines.drop(1).joinToString("\n").trim()
                }
            }
            GeneratedStory(
                id = UUID.randomUUID().toString(),
                title = title,
                content = body,
                jlptLevel = jlptLevel,
                createdAt = System.currentTimeMillis(),
                targetWords = targetWords,
                questions = emptyList(),
                theme = theme,
                topic = topic
            )
        }
    }

    private fun cleanJsonString(raw: String): String {
        var clean = raw.trim()
        if (clean.startsWith("```json", ignoreCase = true)) {
            clean = clean.substring(7)
        } else if (clean.startsWith("```")) {
            clean = clean.substring(3)
        }
        if (clean.endsWith("```")) {
            clean = clean.substring(0, clean.length - 3)
        }
        return clean.trim()
    }

    internal fun buildJlptStoryPrompt(
        jlptLevel: String,
        wordPromptList: String,
        theme: String? = null,
        topic: String? = null
    ): String {
        val levelRules = when (jlptLevel) {
            "A1" -> "Strictly CEFR A1 (Beginner): Use very short, simple sentences (5-10 words), present simple and basic past tense, and only the most common English words. Keep the plot simple and concrete."
            "A2" -> "Strictly CEFR A2 (Elementary): Use short connected sentences, common everyday vocabulary, basic past and future forms, and clear sequence words."
            "B1" -> "Strictly CEFR B1 (Intermediate): Use clear standard English with some complex sentences, common expressions, and a straightforward narrative."
            "B2" -> "Strictly CEFR B2 (Upper Intermediate): Use varied sentence structures, rich vocabulary, and natural storytelling with some nuanced expression."
            "C1" -> "Strictly CEFR C1 (Advanced): Use sophisticated, idiomatic English, varied narrative techniques, and a wide descriptive vocabulary."
            else -> "Use natural English suitable for CEFR $jlptLevel learners."
        }

        val themeSection = if (!theme.isNullOrBlank() && !topic.isNullOrBlank()) {
            val formattedTheme = if (theme == "SliceOfLife") "Slice of Life" else theme
            """
            [Story Theme & Narrative Premise]
            Theme: $formattedTheme
            Topic / Premise: $topic
            Actively center the story's narrative, characters, emotional tone, and premise around this specific theme and topic.
            """.trimIndent()
        } else if (!theme.isNullOrBlank()) {
            val formattedTheme = if (theme == "SliceOfLife") "Slice of Life" else theme
            """
            [Story Theme & Narrative Premise]
            Theme: $formattedTheme
            Actively center the story's narrative, characters, and emotional tone around this specific theme.
            """.trimIndent()
        } else {
            ""
        }

        val vocabSection = if (wordPromptList.isNotBlank()) {
            """
            [Target Vocabulary from Learner's Flashcards to Naturally Integrate]
            The learner has studied the following target words from their Anki deck. Actively prioritize weaving these specific words into the story so the reader encounters their learned vocabulary in real context:
            $wordPromptList
            """.trimIndent()
        } else {
            """
            [Target Vocabulary]
            No specific flashcard vocabulary constraints. Freely choose natural and creative English vocabulary strictly appropriate for CEFR $jlptLevel learners. You have complete creative freedom.
            """.trimIndent()
        }

        val quizSection = """
            [English Reading Comprehension Quiz Guidelines]
            Design 3 to 4 multiple-choice reading comprehension questions calibrated strictly to CEFR $jlptLevel.
            The questions must be intellectually engaging and test true comprehension—NEVER make basic questions that can be answered at a single glance.

            1. Question Types & Traps:
               - Overlooked / Forgotten Early Details: Craft questions about crucial premises, reasons, settings, or character intentions established in the first or second paragraph. Readers frequently get absorbed in later plot developments and forget or overlook these earlier details.
               - True Motivation vs. False Clues: Ask why a character acted, felt, or chose something. The genuine reason was established earlier, while subsequent events or superficial excuses act as tempting distractor traps.
               - Timeline & Sequence: Ask what occurred before/after or what triggered a change in events, testing whether the reader maintained clear chronological awareness.
               - Content Verification: Craft questions asking which statement accurately reflects the passage.

            2. Distractor (Trap Choice) Engineering (MANDATORY):
               - ZERO Obvious / Out-of-Context Choices: Every single wrong option MUST reference real characters, events, locations, or dialogue that ACTUALLY appeared in the story. NEVER include absurd, silly, or obviously fake options.
               - Recency Bias / Timeline Trap: An incorrect option accurately describes something that happened, but at the wrong point in the timeline (e.g., in the ending rather than the initial cause).
               - Subject / Object / Role Reversal: An option uses true actions from the text, but attributes them to the wrong character or inverts who did what to whom.
               - Partial Truth / Plausible Misunderstanding: An option sounds very plausible and contains real phrases from the story, but twists a crucial condition, relationship, or conclusion.
               - Uniform Length & Structure: All 4 options must be written in natural English at the CEFR $jlptLevel level, with similar sentence length and grammar style so the correct answer cannot be guessed by appearance.

            3. Language & Formatting:
               - "questionText" must be in simplified Chinese; all 4 "options" must be in English calibrated to CEFR $jlptLevel.
               - "explanation": Provide a concise explanation in simplified Chinese explaining why the correct choice is right (referencing where in the story the answer is found) and pointing out why the misleading options are traps.
        """.trimIndent()

        val req1 = if (!theme.isNullOrBlank() && !topic.isNullOrBlank()) {
            "1. Write a natural, compelling story in English (150-300 words) centered on the given theme and topic premise."
        } else {
            "1. Write a natural, compelling story in English (150-300 words)."
        }

        val req2 = if (wordPromptList.isNotBlank()) {
            "2. Actively prioritize and weave target vocabulary words from the learner's list above into the story wherever natural and appropriate."
        } else {
            "2. Use natural, creative English vocabulary appropriate for CEFR $jlptLevel learners without restriction."
        }

        val req4 = if (wordPromptList.isNotBlank()) {
            "4. Create 3 to 4 multiple-choice reading comprehension questions testing understanding of the story and key vocabulary from the target list in context, strictly adhering to the [English Reading Comprehension Quiz Guidelines] above.\n   Each question must have exactly 4 English options and the 0-indexed correctOptionIndex."
        } else {
            "4. Create 3 to 4 multiple-choice reading comprehension questions testing story comprehension and vocabulary in context, strictly adhering to the [English Reading Comprehension Quiz Guidelines] above.\n   Each question must have exactly 4 English options and the 0-indexed correctOptionIndex."
        }

        val middleSections = listOfNotNull(
            "[English Level Calibration]\n$levelRules",
            themeSection.takeIf { it.isNotBlank() },
            vocabSection,
            quizSection
        ).joinToString("\n\n")

        return """
            You are a master English teacher and graded-reader author specializing in immersive language learning for Chinese-speaking students.
            Write an engaging, coherent English reading passage calibrated strictly to CEFR $jlptLevel.

            $middleSections

            [Requirements]
            $req1
            $req2
            3. Write the story entirely in natural English. Do NOT include Chinese translations in the story text, and do NOT use pronunciation aids or annotations.
            $req4
            5. Return ONLY valid JSON with this exact schema (no markdown formatting, no code blocks):
            {
              "title": "Story Title in English",
              "storyEnglish": "Full English story text with natural paragraph breaks.",
              "questions": [
                {
                  "id": 1,
                  "questionText": "用中文提出的阅读理解问题",
                  "options": ["English option 1", "English option 2", "English option 3", "English option 4"],
                  "correctOptionIndex": 0,
                  "explanation": "Explanation citing story context and clarifying why distractors are traps"
                }
              ]
            }
        """.trimIndent()
    }
}
