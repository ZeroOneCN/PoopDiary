package com.poopdiary.app.data

import androidx.compose.runtime.mutableStateListOf
import java.time.LocalDate

/** 全局状态：唯一的真实数据源，写入即落盘 */
class AppState(private val store: Store) {

    val poops = mutableStateListOf<PoopEntry>()
    val foods = mutableStateListOf<FoodEntry>()

    init {
        poops.addAll(store.loadPoops().sortedByDescending { it.time })
        foods.addAll(store.loadFoods().sortedByDescending { it.time })
        if (!store.seeded && poops.isEmpty() && foods.isEmpty()) {
            seedDemo()
        }
    }

    // ---------- 写入 ----------

    fun addPoop(
        type: Int,
        color: String,
        feeling: String,
        time: Long = System.currentTimeMillis(),
        durationSec: Int = 0,
        amount: String = "中等"
    ): PoopEntry {
        val e = PoopEntry(
            id = System.currentTimeMillis(),
            time = time,
            type = type,
            color = color,
            feeling = feeling,
            durationSec = durationSec,
            amount = amount
        )
        poops.add(e)
        poops.sortByDescending { it.time }
        persist()
        return e
    }

    fun addFood(meal: String, name: String, tags: List<String>): FoodEntry {
        val e = FoodEntry(
            id = System.currentTimeMillis() + 1,
            time = System.currentTimeMillis(),
            meal = meal,
            name = name,
            tags = tags
        )
        foods.add(0, e)
        persist()
        return e
    }

    fun removePoop(id: Long) {
        poops.removeAll { it.id == id }
        persist()
    }

    fun removeFood(id: Long) {
        foods.removeAll { it.id == id }
        persist()
    }

    fun resetAll() {
        poops.clear()
        foods.clear()
        store.clearAll()
        store.seeded = true
        persist()
    }

    private fun persist() {
        store.savePoops(poops)
        store.saveFoods(foods)
    }

    private fun seedDemo() {
        fun at(daysAgo: Int, hour: Int, minute: Int): Long {
            val d = today().minusDays(daysAgo.toLong())
            return startOfDay(d) + hour * 3_600_000L + minute * 60_000L
        }

        val now = System.currentTimeMillis()
        val dayStart = startOfDay(today())

        /**
         * 今天的模拟餐点必须落在「今天已过去的时间段」里。
         * 之前写死 08:12，装完当天还算“今天”，隔天就全部变昨天，饮食页直接空掉；
         * 早上 7 点装的话还会出现比现在更晚的记录。
         */
        fun hoursAgo(h: Long): Long? {
            val t = now - h * 3_600_000L
            return if (t >= dayStart + 5 * 60_000L) t else null
        }

        poops.addAll(
            listOf(
                PoopEntry(now + 6, at(1, 8, 42), 4, "棕色", "轻松"),
                PoopEntry(now + 5, at(2, 21, 10), 6, "偏黄", "腹痛"),
                PoopEntry(now + 4, at(2, 9, 5), 3, "棕色", "有点费力"),
                PoopEntry(now + 3, at(3, 7, 58), 4, "棕色", "轻松"),
                PoopEntry(now + 2, at(5, 8, 20), 3, "深褐", "轻松"),
                PoopEntry(now + 1, at(6, 19, 40), 5, "棕色", "胀气")
            )
        )

        val seeds = mutableListOf<FoodEntry>()
        val used = mutableSetOf<String>()

        fun mealOf(hour: Int): String = when (hour) {
            in 5..9 -> "早餐"
            in 10..13 -> "午餐"
            in 17..21 -> "晚餐"
            else -> "加餐"
        }

        /** 按餐型配食物，避免出现「凌晨一点的早餐 · 麻辣香锅」这种鬼东西 */
        fun dishOf(meal: String): Pair<String, List<String>> = when (meal) {
            "早餐" -> listOf(
                "燕麦牛奶 · 蓝莓" to listOf("乳制品", "高纤"),
                "全麦吐司 · 鸡蛋" to listOf("高纤")
            )
            "午餐" -> listOf(
                "麻辣香锅 · 冰美式" to listOf("辛辣", "生冷", "油炸"),
                "番茄牛腩饭" to listOf("高纤")
            )
            "晚餐" -> listOf(
                "沙拉 · 冷萃" to listOf("生冷", "高纤"),
                "清蒸鲈鱼 · 米饭" to listOf()
            )
            else -> listOf(
                "无糖酸奶" to listOf("乳制品"),
                "一小把坚果" to listOf("高纤")
            )
        }.let { opts -> opts.firstOrNull { it.first !in used } ?: opts.first() }

        // 8/4/1 小时的偏移比 6/4/2 更容易落进早/午/加餐三个不同时段
        listOf(8L, 4L, 1L).forEachIndexed { i, h ->
            val t = hoursAgo(h) ?: return@forEachIndexed
            val hour = java.util.Calendar.getInstance().apply { timeInMillis = t }
                .get(java.util.Calendar.HOUR_OF_DAY)
            val meal = mealOf(hour)
            val (dish, tags) = dishOf(meal)
            used += dish
            seeds += FoodEntry(now + (20 - i).toLong(), t, meal, dish, tags)
        }

        seeds += listOf(
            FoodEntry(now + 12, at(1, 8, 12), "早餐", "全麦吐司 · 鸡蛋", listOf("高纤")),
            FoodEntry(now + 11, at(1, 15, 40), "加餐", "无糖酸奶", listOf("乳制品")),
            FoodEntry(now + 10, at(2, 12, 30), "午餐", "麻辣香锅 · 冰美式", listOf("辛辣", "生冷", "油炸")),
            FoodEntry(now + 9, at(2, 18, 20), "晚餐", "沙拉 · 冷萃", listOf("生冷", "高纤"))
        )
        foods.addAll(seeds)

        poops.sortByDescending { it.time }
        foods.sortByDescending { it.time }
        store.seeded = true
        persist()
    }

    // ---------- 派生 ----------

    fun todayPoops(): List<PoopEntry> =
        poops.filter { dateOf(it.time) == today() }.sortedByDescending { it.time }

    fun todayFoods(): List<FoodEntry> =
        foods.filter { dateOf(it.time) == today() }.sortedByDescending { it.time }

    /** 近 7 天饮食，按天分组（新→旧）。今天没有记录时用来兜底，避免整页空白 */
    fun foodsByDay7(): List<Pair<LocalDate, List<FoodEntry>>> {
        val since = startOfDay(today().minusDays(6))
        return foods.filter { it.time >= since }
            .groupBy { dateOf(it.time) }
            .toSortedMap(compareByDescending { it })
            .map { (d, list) -> d to list.sortedBy { it.time } }
    }

    val foodCount7: Int
        get() = foods.count { it.time >= startOfDay(today().minusDays(6)) }

    fun recent(n: Int): List<PoopEntry> = poops.sortedByDescending { it.time }.take(n)

    /** 连续打卡天数（今天还没记就从昨天开始算） */
    val streak: Int
        get() {
            val days = poops.map { dateOf(it.time) }.toHashSet()
            var d = today()
            if (!days.contains(d)) d = d.minusDays(1)
            var n = 0
            while (days.contains(d)) {
                n++
                d = d.minusDays(1)
            }
            return n
        }

    /** 近 7 天平均分型 */
    val avgType7: Float
        get() {
            val since = startOfDay(today().minusDays(6))
            val list = poops.filter { it.time >= since }
            if (list.isEmpty()) return 0f
            return list.sumOf { it.type }.toFloat() / list.size
        }

    val thisWeekCount: Int
        get() {
            val since = startOfDay(today().minusDays(6))
            return poops.count { it.time >= since }
        }

    /** 近 7 天平均用时（秒），只统计计过时的记录 */
    val avgDuration7: Int
        get() {
            val since = startOfDay(today().minusDays(6))
            val list = poops.filter { it.time >= since && it.durationSec > 0 }
            if (list.isEmpty()) return 0
            return list.sumOf { it.durationSec } / list.size
        }

    /** 近 30 天三档占比，顺序：便秘 / 正常 / 腹泻 */
    fun distribution30(): List<Float> {
        val since = startOfDay(today().minusDays(29))
        val list = poops.filter { it.time >= since }
        if (list.isEmpty()) return listOf(0f, 0f, 0f)
        val counts = IntArray(3)
        list.forEach { counts[bristolOf(it.type).group]++ }
        return counts.map { it.toFloat() / list.size }
    }

    /** 近 7 天每天的记录（取当天最后一条） */
    fun weekStrip(): List<Pair<LocalDate, PoopEntry?>> {
        return (6 downTo 0).map { back ->
            val d = today().minusDays(back.toLong())
            val e = poops.filter { dateOf(it.time) == d }.maxByOrNull { it.time }
            d to e
        }
    }

    /** 近 28 天打卡矩阵，7 列 × 4 行，null 表示没有记录 */
    fun heat28(): List<Int?> {
        return (27 downTo 0).map { back ->
            val d = today().minusDays(back.toLong())
            poops.filter { dateOf(it.time) == d }.maxByOrNull { it.time }?.type
        }
    }

    data class Correlation(val hits: Int, val tags: List<String>)

    /** 食物标签 → 4 小时内出现 6–7 型便的次数 */
    fun correlation7d(): Correlation {
        val since = startOfDay(today().minusDays(6))
        val loose = poops.filter { it.time >= since && it.type >= 6 }
        var hits = 0
        val tags = linkedSetOf<String>()
        loose.forEach { p ->
            val before = foods.filter { f ->
                f.time <= p.time && f.time >= p.time - 4 * 3_600_000L &&
                    f.tags.any { it in RISKY_TAGS }
            }
            if (before.isNotEmpty()) {
                hits++
                before.forEach { f -> f.tags.filter { it in RISKY_TAGS }.forEach { tags += it } }
            }
        }
        return Correlation(hits, tags.toList())
    }

    fun weekSummary(): String {
        val week = weekStrip().mapNotNull { it.second }
        if (week.isEmpty()) return "这一周还是空白，从今天开始记吧。"
        val good = week.count { it.type == 3 || it.type == 4 }
        val loose = week.count { it.type >= 6 }
        val sb = StringBuilder()
        sb.append("7 天里 ")
        sb.append(if (good > 0) "$good 次" else "没有一次")
        sb.append("落在 3–4 型")
        if (good > 0) sb.append("，状态不错") else sb.append("，需要留意")
        sb.append("。")
        if (loose > 0) sb.append("有 $loose 次偏稀，建议对照饮食时间轴看前 4 小时吃了什么。") else sb.append("没有出现腹泻型记录。")
        return sb.toString()
    }
}
