package com.saku.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import android.util.Log
import android.util.TypedValue
import android.view.View
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import com.saku.R
import com.saku.anki.AnkiDroidHelper
import com.saku.data.CardSessionManager

class SakuWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (widgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)

        when (intent.action) {
            ACTION_WIDGET_REVEAL -> {
                CardSessionManager.toggleReveal(context)
            }
            ACTION_WIDGET_AGAIN -> {
                val pendingResult = goAsync()
                CardSessionManager.gradeCard(context, 1) {
                    pendingResult.finish()
                }
            }
            ACTION_WIDGET_GOOD -> {
                val pendingResult = goAsync()
                CardSessionManager.gradeCard(context, 3) {
                    pendingResult.finish()
                }
            }
            ACTION_WIDGET_REFRESH -> {
                val pendingResult = goAsync()
                CardSessionManager.refresh(context) {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_WIDGET_REVEAL = "com.saku.widget.ACTION_REVEAL"
        const val ACTION_WIDGET_AGAIN = "com.saku.widget.ACTION_AGAIN"
        const val ACTION_WIDGET_GOOD = "com.saku.widget.ACTION_GOOD"
        const val ACTION_WIDGET_REFRESH = "com.saku.widget.ACTION_REFRESH"

        fun updateAllWidgets(context: Context) {
            try {
                val appWidgetManager = AppWidgetManager.getInstance(context)
                val thisWidget = ComponentName(context, SakuWidgetProvider::class.java)
                val allWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
                for (widgetId in allWidgetIds) {
                    updateWidget(context, appWidgetManager, widgetId)
                }
            } catch (t: Throwable) {
                Log.e("SakuWidgetProvider", "Failed to update all widgets", t)
            }
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            widgetId: Int
        ) {
            try {
                val ankiHelper = AnkiDroidHelper(context)
                val card = CardSessionManager.getOrFetchCard(context)
                val isRevealed = CardSessionManager.isRevealed
                val stats = CardSessionManager.currentStats

                val options = appWidgetManager.getAppWidgetOptions(widgetId)
                val minWidthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
                val minHeightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 0
                val maxHeightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) ?: 0
                // Taller widgets can afford the example sentence; a compact 4x2 widget keeps only word/pronunciation/meaning.
                val tallEnough = maxOf(minHeightDp, maxHeightDp) >= 170

                val isCloze = card?.isCloze == true
                // Cloze notes: before reveal show the sentence with blanks, after reveal show the
                // filled sentence. Other card fields are intentionally empty for cloze notes.
                val word = (if (isCloze && isRevealed) card?.kanjiMeaning else card?.kanji)
                    .orEmpty().trim()
                val phonetic = if (isCloze) "" else card?.kanjiFurigana.orEmpty().trim()
                    .takeIf { it.isNotEmpty() && it != word }.orEmpty()
                val meaning = if (isCloze) "" else card?.kanjiMeaning.orEmpty().trim()
                val sentence = if (isCloze) "" else card?.sentence.orEmpty().trim()
                    .takeIf { it.isNotEmpty() && it != word }.orEmpty()
                val sentenceMeaning = if (isCloze) "" else card?.sentenceMeaning.orEmpty().trim()
                    .takeIf { it.isNotEmpty() && it != sentence }.orEmpty()
                // AnkiDroid may return deck hierarchy with "::" or the raw "\u001f" separator.
                val fullDeckName = card?.deckName.orEmpty().trim()
                    .replace('\u001f', ':')
                val deckName = fullDeckName.substringAfterLast(':')
                Log.d("SakuWidgetProvider", "update: deck=$fullDeckName shown=$deckName cloze=$isCloze len=${word.length}")

                val rv = RemoteViews(context.packageName, R.layout.widget_card)
                val (newC, learnC, revC) = stats
                rv.setTextViewText(R.id.tv_widget_stats, if (word.isEmpty()) "" else "新 $newC · 学 $learnC · 复 $revC")
                rv.setTextViewText(R.id.tv_widget_deck, deckName)

                if (word.isEmpty()) {
                    rv.setTextViewText(R.id.tv_widget_word, "暂无待复习卡片")
                    rv.setTextViewTextSize(R.id.tv_widget_word, TypedValue.COMPLEX_UNIT_SP, 18f)
                    rv.setViewVisibility(R.id.tv_widget_phonetic, View.GONE)
                    rv.setViewVisibility(R.id.tv_widget_meaning, View.GONE)
                    rv.setViewVisibility(R.id.tv_widget_sentence, View.GONE)
                    rv.setViewVisibility(R.id.tv_widget_sentence_meaning, View.GONE)
                } else {
                    // 单词：使用原生 TextView 矢量字体渲染，任何分辨率下都清晰
                    val wLen = word.length
                    val wordSize = if (isCloze) {
                        // Chinese cloze / fill-in-the-blank text is long: use a readable body size
                        // with up to 5 wrapped lines instead of shrinking it to unreadable text.
                        when {
                            wLen <= 56 -> 21f
                            wLen <= 90 -> 19f
                            wLen <= 140 -> 17f
                            else -> 15f
                        }
                    } else if (!isRevealed) {
                        when {
                            wLen <= 10 -> 32f
                            wLen <= 16 -> 27f
                            wLen <= 24 -> 23f
                            wLen <= 40 -> 18f
                            wLen <= 70 -> 15f
                            else -> 13f
                        }
                    } else {
                        when {
                            wLen <= 10 -> if (tallEnough) 27f else 24f
                            wLen <= 16 -> if (tallEnough) 24f else 20f
                            wLen <= 24 -> 19f
                            wLen <= 40 -> 16f
                            else -> 14f
                        }
                    }
                    rv.setTextViewText(R.id.tv_widget_word, word)
                    rv.setTextViewTextSize(R.id.tv_widget_word, TypedValue.COMPLEX_UNIT_SP, wordSize)

                    // 音标（仅在显示答案后出现）
                    if (isRevealed && phonetic.isNotEmpty()) {
                        rv.setViewVisibility(R.id.tv_widget_phonetic, View.VISIBLE)
                        rv.setTextViewText(R.id.tv_widget_phonetic, phonetic)
                        val pSize = when {
                            phonetic.length > 44 -> 10f
                            tallEnough -> 13f
                            else -> 12f
                        }
                        rv.setTextViewTextSize(R.id.tv_widget_phonetic, TypedValue.COMPLEX_UNIT_SP, pSize)
                    } else {
                        rv.setViewVisibility(R.id.tv_widget_phonetic, View.GONE)
                    }

                    // 中文释义（仅在显示答案后出现）
                    if (isRevealed && meaning.isNotEmpty()) {
                        rv.setViewVisibility(R.id.tv_widget_meaning, View.VISIBLE)
                        rv.setTextViewText(R.id.tv_widget_meaning, meaning)
                        val mSize = when {
                            tallEnough && meaning.length <= 30 -> 16f
                            tallEnough -> 14f
                            meaning.length <= 14 -> 15f
                            meaning.length <= 30 -> 13.5f
                            else -> 12f
                        }
                        rv.setTextViewTextSize(R.id.tv_widget_meaning, TypedValue.COMPLEX_UNIT_SP, mSize)
                    } else {
                        rv.setViewVisibility(R.id.tv_widget_meaning, View.GONE)
                    }

                    // 例句与翻译：仅在高一点的尺寸（如 4x3）且释义不太长时显示
                    val wordLooksLikeSentence = wLen > 24 || word.count { it == ' ' } >= 3
                    val showExample = isRevealed && tallEnough && sentence.isNotEmpty() &&
                        !wordLooksLikeSentence && meaning.length <= 36
                    if (showExample) {
                        rv.setViewVisibility(R.id.tv_widget_sentence, View.VISIBLE)
                        rv.setTextViewText(R.id.tv_widget_sentence, sentence)
                        rv.setTextViewTextSize(R.id.tv_widget_sentence, TypedValue.COMPLEX_UNIT_SP, 12f)
                    } else {
                        rv.setViewVisibility(R.id.tv_widget_sentence, View.GONE)
                    }
                    if (showExample && sentenceMeaning.isNotEmpty()) {
                        rv.setViewVisibility(R.id.tv_widget_sentence_meaning, View.VISIBLE)
                        rv.setTextViewText(R.id.tv_widget_sentence_meaning, sentenceMeaning)
                        rv.setTextViewTextSize(R.id.tv_widget_sentence_meaning, TypedValue.COMPLEX_UNIT_SP, 12f)
                    } else {
                        rv.setViewVisibility(R.id.tv_widget_sentence_meaning, View.GONE)
                    }
                }

                rv.setTextViewText(
                    R.id.btn_widget_reveal,
                    if (isRevealed) "隐藏答案" else "显示答案"
                )

                val revealIntent = Intent(context, SakuWidgetProvider::class.java).apply {
                    action = ACTION_WIDGET_REVEAL
                }
                val revealPending = PendingIntent.getBroadcast(
                    context,
                    301,
                    revealIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                rv.setOnClickPendingIntent(R.id.btn_widget_reveal, revealPending)
                rv.setOnClickPendingIntent(R.id.widget_content_area, revealPending)

                val againIntent = Intent(context, SakuWidgetProvider::class.java).apply {
                    action = ACTION_WIDGET_AGAIN
                }
                val againPending = PendingIntent.getBroadcast(
                    context,
                    302,
                    againIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                rv.setOnClickPendingIntent(R.id.btn_widget_again, againPending)

                val goodIntent = Intent(context, SakuWidgetProvider::class.java).apply {
                    action = ACTION_WIDGET_GOOD
                }
                val goodPending = PendingIntent.getBroadcast(
                    context,
                    303,
                    goodIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                rv.setOnClickPendingIntent(R.id.btn_widget_good, goodPending)

                val targetDeckId = card?.deckId?.takeIf { it > 0 }
                    ?: com.saku.data.PreferencesManager(context).getSelectedDeckIdsAsLongs().let { if (it.size == 1) it.first() else null }
                val ankiIntent = ankiHelper.getAnkiLaunchIntent(targetDeckId)
                val ankiPending = PendingIntent.getActivity(
                    context,
                    304,
                    ankiIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                rv.setOnClickPendingIntent(R.id.btn_widget_open, ankiPending)

                appWidgetManager.updateAppWidget(widgetId, rv)
            } catch (t: Throwable) {
                Log.e("SakuWidgetProvider", "Failed to update widget $widgetId", t)
            }
        }
    }
}
