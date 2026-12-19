package com.saku.data

import androidx.compose.ui.graphics.Color

data class ThemeBadgeStyle(
    val backgroundColor: Color,
    val contentColor: Color,
    val borderColor: Color
)

object StoryThemes {

    val CATEGORIES: Map<String, List<String>> = linkedMapOf(
        "Happy" to listOf(
            "Love story - first love",
            "Love story - reunited after years apart",
            "Unexpected romance",
            "Passing a dream university",
            "Passing a big exam after struggling",
            "Reconciling with an estranged family member",
            "Achieving a long-held dream (music, art, sports)",
            "Landing a dream career",
            "Adopting a pet",
            "Childhood friends reuniting",
            "A small act of kindness from a stranger",
            "Starting a new job that turns out great",
            "Surprise birthday celebration",
            "Surprise promotion at work",
            "A proposal",
            "Finding a lost item after a long search",
            "Finding a lost person after a long search",
            "Overcoming a fear of heights",
            "Overcoming a fear of public speaking",
            "Overcoming a fear of swimming",
            "A community coming together to help someone",
            "Winning a competition after many failed attempts",
            "A long-distance friendship finally meeting in person"
        ),
        "Sad" to listOf(
            "Broken love story - breakup",
            "Unrequited love",
            "A loved one passing away",
            "Trying your best but failing anyway",
            "Losing touch with an old friend",
            "A pet passing away",
            "Moving away from a beloved hometown",
            "Betrayal by someone trusted",
            "Regret over a missed opportunity",
            "Watching someone you love struggle and being unable to help",
            "Growing apart from family",
            "A promise that couldn't be kept",
            "Saying goodbye to a childhood home",
            "Realizing a dream is no longer achievable",
            "A friendship ending after a big fight",
            "Missing someone who moved far away",
            "Letting go of something you've held onto for years"
        ),
        "SliceOfLife" to listOf(
            "A day at school",
            "First day at a new school",
            "Office life",
            "First day at a new job",
            "Coworker dynamics",
            "A trip to somewhere cool - a big city",
            "A trip to somewhere cool - nature/mountains",
            "A trip abroad",
            "A rainy day at home",
            "Grocery shopping",
            "Cooking a meal for someone",
            "Commuting and people-watching",
            "A weekend with no plans",
            "Family dinner conversations",
            "Late-night conversation with a friend",
            "The first snow of winter",
            "The start of summer break",
            "An autumn walk",
            "A quiet hobby session (painting, gardening, gaming)",
            "Running errands and small daily encounters",
            "A lazy Sunday morning",
            "Studying together with friends"
        ),
        "Mystery" to listOf(
            "A strange letter with no sender",
            "A neighbor who suddenly disappeared",
            "An unsolved local legend",
            "A locked room with no explanation",
            "Following a trail of clues left behind by someone",
            "A hidden message found in an old book",
            "Someone who seems to know too much about you"
        ),
        "Horror" to listOf(
            "A haunted house on the edge of town",
            "An urban legend that turns out to be real",
            "A ghost story passed down in a family",
            "Something strange happening at midnight",
            "A doll or object that shouldn't move on its own",
            "A road that isn't supposed to exist"
        ),
        "Adventure" to listOf(
            "A treasure hunt with an old map",
            "Survival in the wild after getting lost",
            "A road trip that goes completely sideways",
            "Exploring an abandoned place",
            "A journey to find something rare",
            "Racing against time to reach a destination"
        ),
        "Inspirational" to listOf(
            "An underdog story",
            "A comeback after public failure",
            "A mentor who changes someone's life",
            "Someone overcoming a disability to achieve a goal",
            "Starting over from nothing",
            "A community rebuilding after a disaster"
        ),
        "Fantasy" to listOf(
            "A hidden magic school",
            "Discovering a hidden world within our own",
            "An encounter with a mythical creature",
            "A cursed object that grants wishes with a price",
            "A prophecy that a young person must fulfill",
            "Two rival kingdoms and an unlikely alliance"
        ),
        "Comedy" to listOf(
            "A case of mistaken identity",
            "An awkward first date",
            "A workplace mishap that spirals out of control",
            "A wedding where everything goes wrong",
            "Getting stuck somewhere with an annoying acquaintance",
            "A misunderstanding that escalates absurdly"
        ),
        "Nostalgic" to listOf(
            "Childhood summer memories",
            "Looking through old photographs",
            "Revisiting a hometown after years away",
            "An old friend group reminiscing",
            "Finding an old diary or letter",
            "A childhood tradition remembered as an adult"
        )
    )

    val ALL_THEMES: List<String> = CATEGORIES.keys.toList()

    /**
     * Formats the raw category key into a friendly user-facing Chinese name.
     * The raw keys are kept for persistence and prompts.
     */
    fun formatThemeName(themeKey: String): String {
        return when (themeKey) {
            "Happy" -> "欢乐"
            "Sad" -> "忧伤"
            "SliceOfLife" -> "日常"
            "Mystery" -> "悬疑"
            "Horror" -> "恐怖"
            "Adventure" -> "冒险"
            "Inspirational" -> "励志"
            "Fantasy" -> "奇幻"
            "Comedy" -> "喜剧"
            "Nostalgic" -> "怀旧"
            else -> themeKey
        }
    }

    private val TOPIC_DISPLAY_NAMES: Map<String, String> = mapOf(
        "Love story - first love" to "爱情故事——初恋",
        "Love story - reunited after years apart" to "爱情故事——多年分别后重逢",
        "Unexpected romance" to "意外的恋情",
        "Passing a dream university" to "考上理想的大学",
        "Passing a big exam after struggling" to "历经苦读通过重要考试",
        "Reconciling with an estranged family member" to "与疏远的家人和好",
        "Achieving a long-held dream (music, art, sports)" to "实现长久以来的梦想（音乐、艺术、体育）",
        "Landing a dream career" to "找到理想的工作",
        "Adopting a pet" to "领养宠物",
        "Childhood friends reuniting" to "儿时好友重逢",
        "A small act of kindness from a stranger" to "陌生人小小的善举",
        "Starting a new job that turns out great" to "新工作顺利如意",
        "Surprise birthday celebration" to "惊喜生日派对",
        "Surprise promotion at work" to "意外的工作晋升",
        "A proposal" to "求婚",
        "Finding a lost item after a long search" to "久寻之后找回失物",
        "Finding a lost person after a long search" to "久寻之后找到走失的人",
        "Overcoming a fear of heights" to "克服恐高",
        "Overcoming a fear of public speaking" to "克服公开演讲的恐惧",
        "Overcoming a fear of swimming" to "克服对游泳的恐惧",
        "A community coming together to help someone" to "社区众人齐心帮助他人",
        "Winning a competition after many failed attempts" to "屡败屡战后赢得比赛",
        "A long-distance friendship finally meeting in person" to "远距离的友情终于相见",
        "Broken love story - breakup" to "爱情故事——分手",
        "Unrequited love" to "单相思",
        "A loved one passing away" to "挚爱之人的离世",
        "Trying your best but failing anyway" to "竭尽全力却依然失败",
        "Losing touch with an old friend" to "与老友失去联系",
        "A pet passing away" to "宠物离世",
        "Moving away from a beloved hometown" to "离开心爱的故乡",
        "Betrayal by someone trusted" to "被信任的人背叛",
        "Regret over a missed opportunity" to "错失机会的遗憾",
        "Watching someone you love struggle and being unable to help" to "看着所爱之人受苦却无能为力",
        "Growing apart from family" to "与家人渐行渐远",
        "A promise that couldn't be kept" to "未能兑现的承诺",
        "Saying goodbye to a childhood home" to "告别儿时的家",
        "Realizing a dream is no longer achievable" to "意识到梦想已无法实现",
        "A friendship ending after a big fight" to "一场大吵后友谊终结",
        "Missing someone who moved far away" to "思念远走他乡的人",
        "Letting go of something you've held onto for years" to "放下多年来的执念",
        "A day at school" to "学校的一天",
        "First day at a new school" to "新学校的第一天",
        "Office life" to "办公室日常",
        "First day at a new job" to "新工作的第一天",
        "Coworker dynamics" to "同事之间的相处",
        "A trip to somewhere cool - a big city" to "去好地方的旅行——大城市",
        "A trip to somewhere cool - nature/mountains" to "去好地方的旅行——自然与山野",
        "A trip abroad" to "出国旅行",
        "A rainy day at home" to "雨天的居家时光",
        "Grocery shopping" to "买菜",
        "Cooking a meal for someone" to "为某人做饭",
        "Commuting and people-watching" to "通勤路上看人间百态",
        "A weekend with no plans" to "没有安排的周末",
        "Family dinner conversations" to "家庭晚餐的对话",
        "Late-night conversation with a friend" to "与朋友的深夜长谈",
        "The first snow of winter" to "冬日初雪",
        "The start of summer break" to "暑假的开始",
        "An autumn walk" to "秋日散步",
        "A quiet hobby session (painting, gardening, gaming)" to "安静的爱好时光（绘画、园艺、游戏）",
        "Running errands and small daily encounters" to "跑腿办事与日常小邂逅",
        "A lazy Sunday morning" to "慵懒的周日早晨",
        "Studying together with friends" to "和朋友一起学习",
        "A strange letter with no sender" to "一封没有寄件人的奇怪来信",
        "A neighbor who suddenly disappeared" to "突然消失的邻居",
        "An unsolved local legend" to "未解的当地传说",
        "A locked room with no explanation" to "无法解释的密室",
        "Following a trail of clues left behind by someone" to "循着某人留下的线索",
        "A hidden message found in an old book" to "旧书中发现的隐藏信息",
        "Someone who seems to know too much about you" to "某个对你了如指掌的人",
        "A haunted house on the edge of town" to "小镇边缘的鬼屋",
        "An urban legend that turns out to be real" to "成真的都市传说",
        "A ghost story passed down in a family" to "家传的鬼故事",
        "Something strange happening at midnight" to "午夜发生的怪事",
        "A doll or object that shouldn't move on its own" to "自己动起来的玩偶或物品",
        "A road that isn't supposed to exist" to "本不该存在的路",
        "A treasure hunt with an old map" to "用旧地图寻宝",
        "Survival in the wild after getting lost" to "迷路后的野外求生",
        "A road trip that goes completely sideways" to "状况百出的公路旅行",
        "Exploring an abandoned place" to "探索废弃之地",
        "A journey to find something rare" to "寻找珍稀之物的旅程",
        "Racing against time to reach a destination" to "与时间赛跑赶往目的地",
        "An underdog story" to "弱者的逆袭故事",
        "A comeback after public failure" to "公开失败后的东山再起",
        "A mentor who changes someone's life" to "改变人生的导师",
        "Someone overcoming a disability to achieve a goal" to "身有残障仍实现目标",
        "Starting over from nothing" to "从零开始重新出发",
        "A community rebuilding after a disaster" to "灾后重建的家园",
        "A hidden magic school" to "隐秘的魔法学校",
        "Discovering a hidden world within our own" to "发现我们身边的隐藏世界",
        "An encounter with a mythical creature" to "邂逅神话生物",
        "A cursed object that grants wishes with a price" to "许愿要付出代价的诅咒之物",
        "A prophecy that a young person must fulfill" to "年轻人必须履行的预言",
        "Two rival kingdoms and an unlikely alliance" to "两个敌对国家与意想不到的联盟",
        "A case of mistaken identity" to "认错人的乌龙",
        "An awkward first date" to "尴尬的初次约会",
        "A workplace mishap that spirals out of control" to "愈演愈烈的职场乌龙",
        "A wedding where everything goes wrong" to "状况百出的婚礼",
        "Getting stuck somewhere with an annoying acquaintance" to "和讨厌的熟人一起被困",
        "A misunderstanding that escalates absurdly" to "荒唐升级的误会",
        "Childhood summer memories" to "童年的夏日回忆",
        "Looking through old photographs" to "翻看老照片",
        "Revisiting a hometown after years away" to "阔别多年重游故乡",
        "An old friend group reminiscing" to "老友聚会忆当年",
        "Finding an old diary or letter" to "发现旧日记或旧信",
        "A childhood tradition remembered as an adult" to "成年后仍记得的童年传统",
        "A memorable event" to "难忘的一件事"
    )

    fun formatTopicName(topic: String): String {
        return TOPIC_DISPLAY_NAMES[topic] ?: topic
    }

    /**
     * Selects a random theme and topic, respecting disabled themes and topics.
     * If all themes or all topics in a theme are disabled, falls back to the full dataset safely.
     */
    fun getRandomThemeAndTopic(
        disabledThemes: Set<String> = emptySet(),
        disabledTopics: Set<String> = emptySet()
    ): Pair<String, String> {
        val eligibleThemes = ALL_THEMES.filter { it !in disabledThemes }.ifEmpty { ALL_THEMES }
        val theme = eligibleThemes.random()

        val allTopicsForTheme = CATEGORIES[theme] ?: emptyList()
        val eligibleTopics = allTopicsForTheme.filter { it !in disabledTopics }.ifEmpty { allTopicsForTheme }
        val topic = if (eligibleTopics.isNotEmpty()) eligibleTopics.random() else "A memorable event"

        return Pair(theme, topic)
    }

    /**
     * Returns a distinct, subtle pastel badge color styling for each theme.
     */
    fun getThemeBadgeColors(themeKey: String): ThemeBadgeStyle {
        return when (themeKey) {
            "Happy" -> ThemeBadgeStyle(
                backgroundColor = Color(0xFF33261D),
                contentColor = Color(0xFFFFB74D),
                borderColor = Color(0x66FFB74D)
            )
            "Sad" -> ThemeBadgeStyle(
                backgroundColor = Color(0xFF1E2836),
                contentColor = Color(0xFF90CAF9),
                borderColor = Color(0x6690CAF9)
            )
            "SliceOfLife" -> ThemeBadgeStyle(
                backgroundColor = Color(0xFF1E2F26),
                contentColor = Color(0xFFA5D6A7),
                borderColor = Color(0x66A5D6A7)
            )
            "Mystery" -> ThemeBadgeStyle(
                backgroundColor = Color(0xFF28203E),
                contentColor = Color(0xFFCE93D8),
                borderColor = Color(0x66CE93D8)
            )
            "Horror" -> ThemeBadgeStyle(
                backgroundColor = Color(0xFF381C20),
                contentColor = Color(0xFFEF9A9A),
                borderColor = Color(0x66EF9A9A)
            )
            "Adventure" -> ThemeBadgeStyle(
                backgroundColor = Color(0xFF38291A),
                contentColor = Color(0xFFFFCC80),
                borderColor = Color(0x66FFCC80)
            )
            "Inspirational" -> ThemeBadgeStyle(
                backgroundColor = Color(0xFF1B2F33),
                contentColor = Color(0xFF80DEEA),
                borderColor = Color(0x6680DEEA)
            )
            "Fantasy" -> ThemeBadgeStyle(
                backgroundColor = Color(0xFF2B213A),
                contentColor = Color(0xFFB39DDB),
                borderColor = Color(0x66B39DDB)
            )
            "Comedy" -> ThemeBadgeStyle(
                backgroundColor = Color(0xFF33301B),
                contentColor = Color(0xFFFFF59D),
                borderColor = Color(0x66FFF59D)
            )
            "Nostalgic" -> ThemeBadgeStyle(
                backgroundColor = Color(0xFF332724),
                contentColor = Color(0xFFD7CCC8),
                borderColor = Color(0x66D7CCC8)
            )
            else -> ThemeBadgeStyle(
                backgroundColor = Color(0xFF232730),
                contentColor = Color(0xFFB0BEC5),
                borderColor = Color(0x66B0BEC5)
            )
        }
    }
}
