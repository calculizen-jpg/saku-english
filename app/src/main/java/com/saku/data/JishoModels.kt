package com.saku.data

/**
 * 英语词典的词条模型（数据来自有道词典）。
 */
data class JishoExample(
    val sentence: String = "",
    val translation: String = ""
)

data class JishoSense(
    val chineseDefinitions: List<String> = emptyList(),
    val partsOfSpeech: List<String> = emptyList(),
    val info: List<String> = emptyList()
)

data class JishoWord(
    val slug: String,
    val word: String = slug,
    val phonetic: String = "",
    val isCommon: Boolean = false,
    val examTags: List<String> = emptyList(),
    val senses: List<JishoSense> = emptyList(),
    val examples: List<JishoExample> = emptyList(),
    val wordForms: List<String> = emptyList(),
    val phrases: List<String> = emptyList()
) {
    val primaryWord: String
        get() = word

    val primaryReading: String
        get() = phonetic

    val otherForms: List<String>
        get() = wordForms
}
