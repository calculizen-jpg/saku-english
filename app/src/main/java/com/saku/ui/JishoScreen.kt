package com.saku.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.saku.data.JishoWord
import com.saku.data.PreferencesManager
import com.saku.jisho.JishoService
import com.saku.util.EnglishTtsHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun JishoScreen(
    padding: PaddingValues,
    prefs: PreferencesManager,
    initialQuery: String = "",
    onInitialQueryConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    val jishoService = remember { JishoService() }
    val ttsHelper = remember { EnglishTtsHelper(context) }

    DisposableEffect(Unit) {
        onDispose {
            ttsHelper.shutdown()
        }
    }

    var query by remember { mutableStateOf("") }
    var lastExecutedQuery by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<JishoWord>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var recentSearches by remember { mutableStateOf(prefs.recentJishoSearches) }
    var searchToDelete by remember { mutableStateOf<String?>(null) }
    val expandedSlugs = remember { mutableStateListOf<String>() }

    fun executeSearch(searchTerm: String) {
        val trimmed = searchTerm.trim()
        if (trimmed.isBlank()) {
            results = emptyList()
            isLoading = false
            errorMessage = null
            lastExecutedQuery = ""
            return
        }
        if (trimmed == lastExecutedQuery && results.isNotEmpty()) {
            return
        }

        lastExecutedQuery = trimmed
        isLoading = true
        errorMessage = null

        scope.launch {
            val res = jishoService.searchWords(trimmed)
            res.onSuccess { list ->
                results = list
                isLoading = false
                if (list.isNotEmpty()) {
                    prefs.addRecentJishoSearch(trimmed)
                    recentSearches = prefs.recentJishoSearches
                }
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "无法连接到英语词典"
                isLoading = false
            }
        }
    }

    // Debounced search when query changes
    LaunchedEffect(query) {
        if (query.isBlank()) {
            results = emptyList()
            isLoading = false
            errorMessage = null
            return@LaunchedEffect
        }
        if (query.trim() == lastExecutedQuery) {
            return@LaunchedEffect
        }
        delay(500)
        executeSearch(query)
    }

    // React to external initialQuery changes (e.g. from Reading tab lookup)
    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) {
            query = initialQuery
            executeSearch(initialQuery)
            onInitialQueryConsumed()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
    ) {
        // Search Bar Area
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        text = "输入英语单词或短语…",
                        fontSize = 14.sp,
                        color = SakuColors.TextTertiary
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "搜索",
                        tint = SakuColors.SagePrimary
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = {
                            query = ""
                            results = emptyList()
                            errorMessage = null
                        }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "清除",
                                tint = SakuColors.TextSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SakuColors.SurfaceElevated,
                    unfocusedContainerColor = SakuColors.SurfaceElevated,
                    focusedBorderColor = SakuColors.SagePrimary,
                    unfocusedBorderColor = SakuColors.Border,
                    cursorColor = SakuColors.SagePrimary,
                    focusedTextColor = SakuColors.TextPrimary,
                    unfocusedTextColor = SakuColors.TextPrimary
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        executeSearch(query)
                    }
                )
            )
        }

        // Main Body: Recent/Suggested Searches vs Loading vs Results
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (query.isBlank()) {
                // Empty state: Show Recents + Suggestions
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    contentPadding = PaddingValues(bottom = 120.dp)
                ) {
                    if (recentSearches.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "最近搜索",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SakuColors.TextTertiary,
                                    letterSpacing = 0.8.sp
                                )
                                TextButton(
                                    onClick = {
                                        prefs.clearRecentJishoSearches()
                                        recentSearches = emptyList()
                                    },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text(
                                        text = "清除",
                                        fontSize = 12.sp,
                                        color = SakuColors.SagePrimary
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                recentSearches.forEach { term ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = SakuColors.SurfaceElevated,
                                        border = BorderStroke(1.dp, SakuColors.Border),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .combinedClickable(
                                                onClick = {
                                                    query = term
                                                    keyboardController?.hide()
                                                    executeSearch(term)
                                                },
                                                onLongClick = {
                                                    searchToDelete = term
                                                }
                                            )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.History,
                                                contentDescription = null,
                                                tint = SakuColors.TextTertiary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = term,
                                                fontSize = 13.sp,
                                                color = SakuColors.TextPrimary
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }

                    // Popular / Suggested Searches
                    item {
                        Text(
                            text = "推荐探索",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SakuColors.TextTertiary,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        val suggested = listOf(
                            "apple", "beautiful", "run", "happy", "travel",
                            "environment", "achieve", "picture", "book", "listen"
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            suggested.forEach { term ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = SakuColors.SageContainer.copy(alpha = 0.5f),
                                    border = BorderStroke(1.dp, SakuColors.SagePrimary.copy(alpha = 0.3f)),
                                    modifier = Modifier.clickable {
                                        query = term
                                        keyboardController?.hide()
                                        executeSearch(term)
                                    }
                                ) {
                                    Text(
                                        text = term,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = SakuColors.SagePrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(28.dp))

                        // Info card explaining English dictionary search
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SakuColors.SurfaceElevated,
                            border = BorderStroke(1.dp, SakuColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        tint = SakuColors.SagePrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "英语词典",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = SakuColors.TextPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "输入英语单词或短语（如 “eat”、“look up”），也可以输入中文查英文。可查看英美音标、中文释义、例句、词形变化和常用短语。",
                                    fontSize = 13.sp,
                                    color = SakuColors.TextSecondary,
                                    lineHeight = 20.sp
                                )
                            }
                        }
                    }
                }
            } else if (isLoading) {
                // Loading indicator
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 80.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(
                        color = SakuColors.SagePrimary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "正在查询英语词典…",
                        fontSize = 14.sp,
                        color = SakuColors.TextSecondary
                    )
                }
            } else if (errorMessage != null) {
                // Error card
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = errorMessage ?: "连接失败",
                        fontSize = 14.sp,
                        color = SakuColors.AccentAmber,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    OutlinedButton(
                        onClick = { executeSearch(query) },
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            contentColor = SakuColors.SagePrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("重试")
                    }
                }
            } else if (results.isEmpty()) {
                // Empty search results
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "未找到“$query”的结果",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SakuColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "请检查拼写，或换一个更常见的单词试试。",
                        fontSize = 13.sp,
                        color = SakuColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            } else {
                // Results List
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    contentPadding = PaddingValues(bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Text(
                            text = "${results.size} 条结果：“$query”",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SakuColors.TextTertiary,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    items(results, key = { it.slug + it.primaryReading }) { word ->
                        val isExpanded = expandedSlugs.contains(word.slug)
                        JishoWordCard(
                            word = word,
                            isExpanded = isExpanded,
                            onToggleExpand = {
                                if (isExpanded) {
                                    expandedSlugs.remove(word.slug)
                                } else {
                                    expandedSlugs.add(word.slug)
                                }
                            },
                            onPronounce = {
                                ttsHelper.speak(word.primaryWord.ifBlank { word.primaryReading })
                            },
                            onCopy = {
                                val copyContent = if (word.primaryReading.isNotBlank() && word.primaryReading != word.primaryWord) {
                                    "${word.primaryWord} [${word.primaryReading}]"
                                } else {
                                    word.primaryWord
                                }
                                clipboardManager.setText(AnnotatedString(copyContent))
                                Toast.makeText(context, "已复制：$copyContent", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }
    }

    // Confirmation Dialog for deleting single history item
    if (searchToDelete != null) {
        val targetTerm = searchToDelete ?: ""
        Dialog(onDismissRequest = { searchToDelete = null }) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SakuColors.Surface),
                border = BorderStroke(1.dp, SakuColors.Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "确定要删除这条搜索历史吗？",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = SakuColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "\"$targetTerm\"",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = SakuColors.SagePrimary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    // Red text saying delete
                    TextButton(
                        onClick = {
                            prefs.removeRecentJishoSearch(targetTerm)
                            recentSearches = prefs.recentJishoSearches
                            searchToDelete = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "删除",
                            color = Color(0xFFE53935),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Another one at the bottom saying cancel with grey text
                    TextButton(
                        onClick = {
                            searchToDelete = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "取消",
                            color = SakuColors.TextSecondary,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JishoWordCard(
    word: JishoWord,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onPronounce: () -> Unit,
    onCopy: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SakuColors.SurfaceElevated,
        border = BorderStroke(1.dp, SakuColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Top Row: Word, Reading, Romaji & Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    // Furigana / Kana reading above if kanji present
                    if (word.primaryReading.isNotBlank() && word.primaryReading != word.primaryWord) {
                        Text(
                            text = word.primaryReading,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SakuColors.SagePrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }

                    // Main Word / Kanji
                    Text(
                        text = word.primaryWord,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = SakuColors.TextPrimary
                    )

                }

                // Action Icons: Speak, Copy, Expand
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPronounce,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "朗读",
                            tint = SakuColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "复制",
                            tint = SakuColors.TextSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    IconButton(
                        onClick = onToggleExpand,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isExpanded) "收起" else "展开",
                            tint = SakuColors.SagePrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Badges Row: 核心词汇 / 考试标签
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (word.isCommon) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF43A047).copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, Color(0xFF43A047).copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "核心词汇",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF43A047),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                word.examTags.forEach { badge ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = SakuColors.SageContainer,
                        border = BorderStroke(1.dp, SakuColors.SagePrimary.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = badge,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = SakuColors.SagePrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = SakuColors.Border, thickness = 0.8.dp)

            Spacer(modifier = Modifier.height(10.dp))

            // Definitions section
            val sensesToShow = if (isExpanded) word.senses else word.senses.take(1)

            sensesToShow.forEachIndexed { sIdx, sense ->
                if (sIdx > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Column {
                    // Parts of Speech
                    if (sense.partsOfSpeech.isNotEmpty()) {
                        Text(
                            text = sense.partsOfSpeech.joinToString(", "),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SakuColors.SagePrimary,
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                    }

                    // 中文释义
                    val defsText = sense.chineseDefinitions.mapIndexed { dIdx, def ->
                        if (sense.chineseDefinitions.size > 1) "${dIdx + 1}. $def" else def
                    }.joinToString("; ")

                    Text(
                        text = defsText,
                        fontSize = 14.sp,
                        color = SakuColors.TextPrimary,
                        lineHeight = 20.sp
                    )

                    // Additional sense tags or info (e.g. Usually written using kana alone)
                    if (isExpanded) {
                        val tagsAndInfo = sense.info.distinct()
                        if (tagsAndInfo.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = tagsAndInfo.joinToString(" • "),
                                fontSize = 11.sp,
                                color = SakuColors.TextTertiary,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                            )
                        }

                    }
                }
            }

            // 例句、词形变化、常用短语（展开后显示）
            if (isExpanded && word.examples.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = SakuColors.Border, thickness = 0.8.dp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "例句",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = SakuColors.SagePrimary
                )
                word.examples.forEach { example ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = example.sentence,
                        fontSize = 13.sp,
                        color = SakuColors.TextPrimary
                    )
                    if (example.translation.isNotBlank()) {
                        Text(
                            text = example.translation,
                            fontSize = 12.sp,
                            color = SakuColors.TextSecondary
                        )
                    }
                }
            }

            if (isExpanded && word.wordForms.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "词形变化：" + word.wordForms.joinToString("；"),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = SakuColors.TextTertiary
                )
            }

            if (isExpanded && word.phrases.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "常用短语：",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = SakuColors.SagePrimary
                )
                word.phrases.forEach { phrase ->
                    Text(
                        text = "· $phrase",
                        fontSize = 12.sp,
                        color = SakuColors.TextSecondary
                    )
                }
            }

            // Other forms when expanded
            if (isExpanded && word.otherForms.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = SakuColors.Border, thickness = 0.8.dp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "其他写法：" + word.otherForms.joinToString(", "),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = SakuColors.TextTertiary
                )
            }
        }
    }
}
