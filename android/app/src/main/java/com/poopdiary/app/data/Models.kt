package com.poopdiary.app.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 一次排便记录 */
data class PoopEntry(
    val id: Long,
    val time: Long,
    val type: Int,
    val color: String,
    val feeling: String,
    /** 计时秒数，0 表示没计时（直接记录的） */
    val durationSec: Int = 0,
    /** 量：少 / 中等 / 多 */
    val amount: String = "中等"
)

/** 一条饮食记录 */
data class FoodEntry(
    val id: Long,
    val time: Long,
    val meal: String,
    val name: String,
    val tags: List<String>
)

/** 布里斯托分型定义 */
data class BristolType(
    val level: Int,
    val title: String,
    val desc: String,
    val label: String,
    val group: Int
)

val BRISTOL: List<BristolType> = listOf(
    BristolType(1, "一颗颗硬球", "像小石子，很难排出", "便秘", 0),
    BristolType(2, "香肠状结块", "成条但一块块黏着", "偏干", 0),
    BristolType(3, "表面有裂纹", "成形，但表面干裂", "正常", 1),
    BristolType(4, "光滑香蕉状", "柔软顺滑，一冲就走", "理想", 1),
    BristolType(5, "柔软块状", "边缘清晰的软块", "偏软", 1),
    BristolType(6, "糊状蓬松", "边缘不清，像泥糊", "腹泻", 2),
    BristolType(7, "完全水样", "没有一点固体，全是水", "严重腹泻", 2)
)

fun bristolOf(level: Int): BristolType = BRISTOL[(level - 1).coerceIn(0, 6)]

val POOP_COLORS = listOf("棕色", "偏黄", "偏绿", "深褐", "带血丝")
val POOP_FEELINGS = listOf("轻松", "有点费力", "胀气", "腹痛", "黏腻")
val POOP_AMOUNTS = listOf("少", "中等", "多")
val FOOD_TAGS = listOf("辛辣", "乳制品", "生冷", "油炸", "酒精", "高纤", "咖啡")
val MEALS = listOf("早餐", "午餐", "晚餐", "加餐")

/** 高风险标签：出现 6–7 型时优先做关联 */
val RISKY_TAGS = setOf("辛辣", "生冷", "酒精", "油炸")

private val zone: ZoneId = ZoneId.systemDefault()
private val timeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val dayFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日")

fun today(): LocalDate = LocalDate.now()

fun dateOf(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

fun hhmm(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(zone).format(timeFmt)

fun mmdd(millis: Long): String = dateOf(millis).format(dayFmt)

fun startOfDay(d: LocalDate): Long =
    d.atStartOfDay(zone).toInstant().toEpochMilli()

fun startOfToday(): Long = startOfDay(today())

/** 「今天 08:42」「昨天 21:10」「11月29日 09:05」 */
fun humanTime(millis: Long): String {
    val d = dateOf(millis)
    val t = today()
    val prefix = when (d) {
        t -> "今天"
        t.minusDays(1) -> "昨天"
        t.minusDays(2) -> "前天"
        else -> mmdd(millis)
    }
    return "$prefix ${hhmm(millis)}"
}

fun greeting(): String {
    val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    return when {
        h < 5 -> "还没睡呢"
        h < 11 -> "早上好"
        h < 14 -> "中午好"
        h < 18 -> "下午好"
        else -> "晚上好"
    }
}

fun weekdayCn(d: LocalDate): String {
    return when (d.dayOfWeek.value) {
        1 -> "一"; 2 -> "二"; 3 -> "三"; 4 -> "四"
        5 -> "五"; 6 -> "六"; else -> "日"
    }
}
