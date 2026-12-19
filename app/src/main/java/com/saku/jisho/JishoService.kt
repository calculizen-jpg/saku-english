package com.saku.jisho

import com.saku.data.JishoExample
import com.saku.data.JishoSense
import com.saku.data.JishoWord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * 英语词典查询服务。数据来自有道词典的公开 JSON 接口（中文释义）。
 */
class JishoService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {

    private val cache = object : LinkedHashMap<String, List<JishoWord>>(30, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<JishoWord>>?): Boolean {
            return size > 50
        }
    }

    suspend fun searchWords(query: String): Result<List<JishoWord>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.success(emptyList())
        }

        synchronized(cache) {
            cache[trimmed.lowercase()]?.let { cached ->
                return@withContext Result.success(cached)
            }
        }

        try {
            val encodedQuery = URLEncoder.encode(trimmed, "UTF-8")
            val url = "https://dict.youdao.com/jsonapi?q=$encodedQuery"

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36")
                .get()
                .build()

            val bodyString = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("英语词典请求失败：HTTP ${response.code} ${response.message}")
                    )
                }
                response.body?.string()
                    ?: return@withContext Result.failure(IOException("英语词典返回了空响应"))
            }

            val jsonObject = JSONObject(bodyString)
            val wordsList = parseWords(jsonObject, trimmed)

            synchronized(cache) {
                cache[trimmed.lowercase()] = wordsList
            }

            Result.success(wordsList)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseWords(root: JSONObject, query: String): List<JishoWord> {
        val result = mutableListOf<JishoWord>()

        // 英汉词条：ec.word
        val ecWords = root.optJSONObject("ec")?.optJSONArray("word")
        if (ecWords != null) {
            for (i in 0 until ecWords.length()) {
                val entry = ecWords.optJSONObject(i) ?: continue
                result.add(parseEcEntry(root, entry, i, query))
            }
        }

        // 汉英词条：ce.word（输入中文时）
        if (result.isEmpty()) {
            val ceWords = root.optJSONObject("ce")?.optJSONArray("word")
            if (ceWords != null) {
                for (i in 0 until ceWords.length()) {
                    val entry = ceWords.optJSONObject(i) ?: continue
                    result.add(parseCeEntry(entry, i, query))
                }
            }
        }

        // 最后兜底：网络释义
        if (result.isEmpty()) {
            val webEntries = root.optJSONObject("web_trans")?.optJSONArray("web-translation")
            if (webEntries != null) {
                val defs = mutableListOf<String>()
                for (i in 0 until webEntries.length()) {
                    val entry = webEntries.optJSONObject(i) ?: continue
                    val trans = entry.optJSONArray("trans") ?: continue
                    for (j in 0 until trans.length()) {
                        val value = trans.optJSONObject(j)?.optString("value").orEmpty()
                        if (value.isNotBlank()) defs.add(value)
                    }
                }
                if (defs.isNotEmpty()) {
                    result.add(
                        JishoWord(
                            slug = "web-${query.lowercase()}",
                            word = query,
                            senses = listOf(JishoSense(chineseDefinitions = defs.distinct().take(8)))
                        )
                    )
                }
            }
        }

        return result
    }

    private fun parseEcEntry(root: JSONObject, entry: JSONObject, index: Int, query: String): JishoWord {
        val word = textFrom(entry.optJSONObject("return-phrase")?.optJSONObject("l")?.opt("i"))
            .ifBlank { query }

        val uk = entry.optString("ukphone").trim()
        val us = entry.optString("usphone").trim()
        val phonetic = buildList {
            if (uk.isNotBlank()) add("英 /$uk/")
            if (us.isNotBlank()) add("美 /$us/")
        }.joinToString("  ")

        val senses = mutableListOf<JishoSense>()
        val trs = entry.optJSONArray("trs")
        if (trs != null) {
            for (i in 0 until trs.length()) {
                val group = trs.optJSONObject(i) ?: continue
                val tr = group.optJSONArray("tr") ?: continue
                for (j in 0 until tr.length()) {
                    val l = tr.optJSONObject(j)?.optJSONObject("l") ?: continue
                    val rawDefinition = textFrom(l.opt("i")).trim()
                    if (rawDefinition.isBlank()) continue

                    val match = Regex("^([A-Za-z]+\\.)\\s*(.+)$").matchEntire(rawDefinition)
                    val posRaw = match?.groupValues?.getOrNull(1).orEmpty()
                    val definition = match?.groupValues?.getOrNull(2) ?: rawDefinition

                    senses.add(
                        JishoSense(
                            chineseDefinitions = listOf(definition),
                            partsOfSpeech = if (posRaw.isNotBlank()) listOf(localizePartOfSpeech(posRaw)) else emptyList()
                        )
                    )
                }
            }
        }

        val examples = parseExamples(root)
        val wordForms = parseWordForms(entry)
        val phrases = parsePhrases(root)
        val examTags = parseExamTags(root.optJSONObject("ec") ?: root)

        return JishoWord(
            slug = if (index == 0) word.lowercase() else "${word.lowercase()}-$index",
            word = word,
            phonetic = phonetic,
            examTags = examTags,
            senses = senses,
            examples = examples,
            wordForms = wordForms,
            phrases = phrases
        )
    }

    private fun parseCeEntry(entry: JSONObject, index: Int, query: String): JishoWord {
        val word = textFrom(entry.optJSONObject("return-phrase")?.optJSONObject("l")?.opt("i"))
            .ifBlank { query }
        val senses = mutableListOf<JishoSense>()
        val trs = entry.optJSONArray("trs")
        if (trs != null) {
            for (i in 0 until trs.length()) {
                val group = trs.optJSONObject(i) ?: continue
                val tr = group.optJSONArray("tr") ?: continue
                for (j in 0 until tr.length()) {
                    val l = tr.optJSONObject(j)?.optJSONObject("l") ?: continue
                    val english = textFrom(l.opt("i")).trim()
                    val tran = l.optString("#tran").trim()
                    if (english.isBlank() && tran.isBlank()) continue
                    val pos = l.optString("pos").trim().let { if (it.isNotBlank()) localizePartOfSpeech(it) else "" }
                    senses.add(
                        JishoSense(
                            chineseDefinitions = listOf(if (english.isNotBlank()) english else tran),
                            partsOfSpeech = if (pos.isNotBlank()) listOf(pos) else emptyList(),
                            info = if (tran.isNotBlank() && english.isNotBlank()) listOf(tran) else emptyList()
                        )
                    )
                }
            }
        }
        return JishoWord(
            slug = if (index == 0) "cn-${query.lowercase()}" else "cn-${query.lowercase()}-$index",
            word = word,
            senses = senses
        )
    }

    private fun parseExamples(root: JSONObject): List<JishoExample> {
        val pairs = root.optJSONObject("blng_sents_part")?.optJSONArray("sentence-pair") ?: return emptyList()
        val out = mutableListOf<JishoExample>()
        for (i in 0 until pairs.length()) {
            val obj = pairs.optJSONObject(i) ?: continue
            val sentence = obj.optString("sentence").replace(Regex("<[^>]+>"), "").trim()
            val translation = obj.optString("sentence-translation").replace(Regex("<[^>]+>"), "").trim()
            if (sentence.isNotBlank()) out.add(JishoExample(sentence = sentence, translation = translation))
        }
        return out.distinctBy { it.sentence }.take(5)
    }

    private fun parseWordForms(entry: JSONObject): List<String> {
        val wfs = entry.optJSONArray("wfs") ?: return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until wfs.length()) {
            val wf = wfs.optJSONObject(i)?.optJSONObject("wf") ?: continue
            val name = wf.optString("name").trim()
            val value = wf.optString("value").trim()
            if (name.isNotBlank() && value.isNotBlank()) out.add("$name：$value")
        }
        return out
    }

    private fun parsePhrases(root: JSONObject): List<String> {
        val phrs = root.optJSONObject("phrs")?.optJSONArray("phrs") ?: return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until phrs.length()) {
            val phr = phrs.optJSONObject(i)?.optJSONObject("phr") ?: continue
            val head = textFrom(phr.optJSONObject("headword")?.optJSONObject("l")?.opt("i")).trim()
            val trs = phr.optJSONArray("trs") ?: continue
            val translations = mutableListOf<String>()
            for (j in 0 until trs.length()) {
                val l = trs.optJSONObject(j)?.optJSONObject("tr")?.optJSONObject("l") ?: continue
                val text = textFrom(l.opt("i")).trim()
                if (text.isNotBlank()) translations.add(text)
            }
            if (head.isNotBlank() && translations.isNotEmpty()) out.add("$head — ${translations.joinToString("；")}")
        }
        return out.distinct().take(8)
    }

    private fun parseExamTags(root: JSONObject): List<String> {
        val value = root.opt("exam_type") ?: return emptyList()
        if (value == JSONObject.NULL) return emptyList()
        return textFrom(value)
            .split(",", "，", " ", "\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(4)
    }

    private fun localizePartOfSpeech(pos: String): String {
        return when (pos.trim().trimEnd('.').lowercase()) {
            "n" -> "名词"
            "v" -> "动词"
            "vi" -> "不及物动词"
            "vt" -> "及物动词"
            "adj" -> "形容词"
            "adv" -> "副词"
            "prep" -> "介词"
            "conj" -> "连词"
            "pron" -> "代词"
            "num" -> "数词"
            "art" -> "冠词"
            "int" -> "感叹词"
            "aux" -> "助动词"
            "abbr" -> "缩写"
            "modal" -> "情态动词"
            "det" -> "限定词"
            "pl" -> "复数"
            else -> pos.trim()
        }
    }

    private fun textFrom(value: Any?): String {
        if (value == null || value == JSONObject.NULL) return ""
        return when (value) {
            is JSONArray -> {
                val parts = mutableListOf<String>()
                for (i in 0 until value.length()) {
                    val part = textFrom(value.opt(i)).trim()
                    if (part.isNotBlank()) parts.add(part)
                }
                parts.joinToString(" ")
            }
            is JSONObject -> value.optString("#text").ifBlank { value.optString("i") }
            else -> value.toString()
        }.trim()
    }
}
