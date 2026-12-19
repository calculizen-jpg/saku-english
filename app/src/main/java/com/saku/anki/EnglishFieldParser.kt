package com.saku.anki

import java.util.regex.Pattern

data class ReadingSegment(
    val text: String,
    val reading: String = "",
    val isTarget: Boolean = false
)

data class ParsedWordCard(
    val kanji: String,
    val kana: String,
    val furigana: String = "",
    val romaji: String,
    val meaning: String,
    val example: String,
    val exampleSentence: String = "",
    val exampleFurigana: String = "",
    val exampleTranslation: String = "",
    val exampleFuriganaLine: String = "",
    val exampleSentenceLine: String = ""
)

/**
 * Field parser for English vocabulary cards. The property names kept for compatibility follow the
 * app's card model: kanji=word, kana=furigana/phonetic, meaning=Chinese definition.
 */
object EnglishFieldParser {

    private val STYLE_TAG_PATTERN = Pattern.compile("(?i)<style[^>]*>.*?</style>", Pattern.DOTALL)
    private val SCRIPT_TAG_PATTERN = Pattern.compile("(?i)<script[^>]*>.*?</script>", Pattern.DOTALL)
    private val HTML_TAG_PATTERN = Pattern.compile("<[^>]*>")
    private val SOUND_TAG_PATTERN = Pattern.compile("\\[sound:[^]]+]")

    /**
     * Strips HTML, style/script blocks, and Anki sound tags from text.
     */
    fun cleanHtml(input: String): String {
        if (input.isEmpty()) return ""
        var clean = STYLE_TAG_PATTERN.matcher(input).replaceAll("")
        clean = SCRIPT_TAG_PATTERN.matcher(clean).replaceAll("")
        clean = SOUND_TAG_PATTERN.matcher(clean).replaceAll("")
        clean = clean.replace(Regex("(?i)<br\\s*/?>"), " ")
            .replace(Regex("(?i)</?p>"), " ")
            .replace(Regex("(?i)</?div>"), " ")
        clean = HTML_TAG_PATTERN.matcher(clean).replaceAll("")
        return decodeHtmlEntities(clean).trim().replace(Regex("\\s+"), " ")
    }

    private fun decodeHtmlEntities(input: String): String {
        return input.replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&minus;", "-")
            .replace("&#8217;", "'")
            .replace("&#8216;", "'")
            .replace("&#8220;", "\"")
            .replace("&#8221;", "\"")
    }

    /**
     * Splits an English example sentence around the target word so the card can highlight it.
     */
    fun parseReadingSegments(rawSentence: String, targetWord: String = ""): List<ReadingSegment> {
        val cleaned = cleanHtml(rawSentence)
        if (cleaned.isBlank()) return emptyList()
        val target = targetWord.trim()
        if (target.isNotEmpty() && cleaned.contains(target, ignoreCase = true)) {
            val segments = mutableListOf<ReadingSegment>()
            var index = 0
            while (index < cleaned.length) {
                val found = cleaned.indexOf(target, index, ignoreCase = true)
                if (found < 0) {
                    segments.add(ReadingSegment(cleaned.substring(index), isTarget = false))
                    break
                }
                if (found > index) {
                    segments.add(ReadingSegment(cleaned.substring(index, found), isTarget = false))
                }
                segments.add(ReadingSegment(cleaned.substring(found, found + target.length), isTarget = true))
                index = found + target.length
            }
            return segments
        }
        return listOf(ReadingSegment(cleaned, isTarget = false))
    }

    fun alignReadingLines(segments: List<ReadingSegment>): Pair<String, String> {
        return Pair("", segments.joinToString("") { it.text })
    }

    /**
     * Rejects empty cards and deck instruction/welcome notes.
     */
    fun isInstructionOrInvalidCard(word: String, reading: String = "", meaning: String = ""): Boolean {
        if (word.isBlank() && reading.isBlank()) return true
        val combined = "$word $reading $meaning".lowercase()
        val instructionKeywords = listOf(
            "welcome to", "read me", "readme", "instructions", "instruction",
            "how to use", "deck settings", "guide"
        )
        for (kw in instructionKeywords) {
            if (combined.contains(kw) && word.length > 20) return true
        }
        return false
    }

    fun mapFieldsToWordCard(
        fieldNames: List<String>,
        fieldValues: List<String>,
        fallbackQuestion: String = "",
        fallbackAnswer: String = ""
    ): ParsedWordCard {
        mapByExplicitFieldNames(fieldNames, fieldValues)?.let { return it }

        val fieldsByName = mutableMapOf<String, String>()
        for (i in fieldNames.indices) {
            fieldsByName[fieldNames[i].trim().lowercase()] = fieldValues.getOrNull(i) ?: ""
        }

        val rawWord = findFieldByKeywords(
            fieldsByName,
            listOf("vocabularyword", "vocabword", "targetword", "word", "expression", "term", "front", "englishword"),
            excludeKeywords = listOf("sentence", "sent", "example", "meaning", "definition", "translation", "reading", "phonetic", "pronunciation")
        )
        val rawPhonetic = findFieldByKeywords(
            fieldsByName,
            listOf("phonetic", "pronunciation", "ipa", "reading", "vocabularyreading", "vocabreading", "pronunciationus", "pronunciationuk"),
            excludeKeywords = listOf("sentence", "sent", "example")
        )
        val rawMeaning = findFieldByKeywords(
            fieldsByName,
            listOf("vocabularymeaning", "vocabmeaning", "meaning", "definition", "glossary", "translation", "chinesemeaning", "back"),
            excludeKeywords = listOf("sentence", "sent", "example")
        )
        val rawExample = findFieldByKeywords(
            fieldsByName,
            listOf("examplesentence", "example", "sentence", "examplesent", "sent", "sample"),
            excludeKeywords = listOf("audio", "image", "picture", "translation", "meaning", "chinese")
        )
        val rawExampleTranslation = findFieldByKeywords(
            fieldsByName,
            listOf("exampletranslation", "sentencetranslation", "examplemeaning", "sentencemeaning", "exampletrans", "senttrans", "chinesesentence")
        )

        val cleanValues = fieldValues.map { cleanHtml(it) }.filter { it.isNotEmpty() && !it.startsWith("[sound:") }
        val finalWord = cleanHtml(rawWord).ifEmpty {
            cleanValues.firstOrNull { it.length < 30 } ?: cleanValues.firstOrNull() ?: correctFallback(fallbackQuestion)
        }
        val finalPhonetic = cleanHtml(rawPhonetic)
        val finalMeaning = cleanHtml(rawMeaning).ifEmpty {
            cleanValues.firstOrNull { it != finalWord && it != finalPhonetic } ?: cleanHtml(fallbackAnswer)
        }
        val finalExample = cleanHtml(rawExample).ifEmpty {
            cleanValues.firstOrNull { it.length > finalWord.length + 4 && it != finalMeaning } ?: ""
        }
        val finalExampleTrans = cleanHtml(rawExampleTranslation)
        val fullExample = if (finalExample.isNotEmpty() && finalExampleTrans.isNotEmpty()) {
            "$finalExample • $finalExampleTrans"
        } else finalExample.ifEmpty { finalExampleTrans }

        val segments = parseReadingSegments(finalExample.ifEmpty { rawExample }, targetWord = finalWord)
        val sentenceLine = segments.joinToString("") { it.text }

        return ParsedWordCard(
            kanji = finalWord,
            kana = finalPhonetic.ifEmpty { finalWord },
            furigana = finalPhonetic.ifEmpty { finalWord },
            romaji = finalPhonetic,
            meaning = finalMeaning,
            example = fullExample,
            exampleSentence = finalExample,
            exampleFurigana = finalExample,
            exampleTranslation = finalExampleTrans,
            exampleFuriganaLine = finalExample,
            exampleSentenceLine = sentenceLine
        )
    }

    private fun correctFallback(fallbackQuestion: String): String {
        return cleanHtml(fallbackQuestion.replace(Regex("(?i)<hr\\s*(id=[\"']?answer[\"']?)?\\s*/?>"), " "))
    }

    /**
     * Maps cards from templates whose fields carry explicit Chinese names (vocabulary decks, 问答题, etc.)
     */
    private fun mapByExplicitFieldNames(
        fieldNames: List<String>,
        fieldValues: List<String>
    ): ParsedWordCard? {
        if (fieldNames.isEmpty()) return null
        data class F(val name: String, val value: String)
        val fields = fieldNames.mapIndexed { i, n -> F(n.trim(), fieldValues.getOrNull(i) ?: "") }

        val chineseAnchors = setOf(
            "英语单词", "单词", "英美音标", "音标", "中文释义", "释义", "英语例句", "英文例句",
            "中文例句", "单词释义", "基本释义", "中文意思", "正面", "背面", "正面内容", "背面内容"
        )
        if (fields.none { it.name in chineseAnchors }) return null

        fun pick(candidates: List<String>): F? {
            for (c in candidates) {
                val f = fields.firstOrNull {
                    it.name.equals(c, ignoreCase = true) &&
                        it.value.isNotBlank() &&
                        !it.value.trim().startsWith("[sound:")
                }
                if (f != null) return f
            }
            return null
        }

        val wordF = pick(listOf("英语单词", "单词", "正面", "词条", "正面内容", "英语", "句子"))
            ?: pick(listOf("word", "vocabulary", "vocab", "expression", "front", "text"))
        val phoneticF = pick(listOf("英美音标", "音标", "英音", "美音", "单词音标", "phonetic", "pronunciation", "ipa"))
        val meaningF = pick(listOf("中文释义", "释义", "中文意思", "意思", "中文解释", "单词释义", "基本释义", "背面", "背面内容", "答案", "回答"))
            ?: pick(listOf("meaning", "definition", "glossary", "translation", "back", "answer"))
        val exampleF = pick(listOf("英语例句", "英文例句", "例句英文", "例句", "example sentence", "example", "sentence"))
        val exampleTransF = pick(listOf("中文例句", "例句翻译", "中文翻译", "例句中文", "例句译文", "翻译", "example translation", "sentence translation"))

        val wordRaw = wordF?.value ?: return null
        val cleanWord = cleanHtml(wordRaw)
        if (cleanWord.isEmpty()) return null

        val phonetic = cleanHtml(phoneticF?.value ?: "")
        val meaning = cleanHtml(meaningF?.value ?: "")
        val example = cleanHtml(exampleF?.value ?: "")
        val exampleTrans = cleanHtml(exampleTransF?.value ?: "")
        val fullExample = if (example.isNotEmpty() && exampleTrans.isNotEmpty()) "$example • $exampleTrans" else example.ifEmpty { exampleTrans }

        return ParsedWordCard(
            kanji = cleanWord,
            kana = phonetic.ifEmpty { cleanWord },
            furigana = phonetic.ifEmpty { cleanWord },
            romaji = phonetic,
            meaning = meaning,
            example = fullExample,
            exampleSentence = example,
            exampleFurigana = example,
            exampleTranslation = exampleTrans,
            exampleFuriganaLine = example,
            exampleSentenceLine = example
        )
    }

    private fun normalizeKey(key: String): String {
        return key.lowercase().replace(Regex("[^a-z0-9]"), "")
    }

    private fun findFieldByKeywords(
        fieldsByName: Map<String, String>,
        keywords: List<String>,
        excludeKeywords: List<String> = emptyList()
    ): String {
        val normalizedMap = mutableMapOf<String, String>()
        for ((k, v) in fieldsByName) {
            val normKey = normalizeKey(k)
            val isExcluded = excludeKeywords.any { normKey.contains(normalizeKey(it)) }
            if (!isExcluded) normalizedMap[normKey] = v
        }
        for (keyword in keywords) {
            normalizedMap[normalizeKey(keyword)]?.let { if (it.isNotEmpty()) return it }
        }
        for (keyword in keywords) {
            val normKw = normalizeKey(keyword)
            for ((normKey, value) in normalizedMap) {
                if (normKey.contains(normKw) && value.isNotEmpty()) return value
            }
        }
        return ""
    }
}
