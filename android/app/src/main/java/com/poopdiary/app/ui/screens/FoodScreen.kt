package com.poopdiary.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poopdiary.app.data.AppState
import com.poopdiary.app.data.FOOD_TAGS
import com.poopdiary.app.data.FoodEntry
import com.poopdiary.app.data.MEALS
import com.poopdiary.app.data.hhmm
import com.poopdiary.app.data.mmdd
import com.poopdiary.app.data.weekdayCn
import com.poopdiary.app.data.today
import com.poopdiary.app.ui.AppCard
import com.poopdiary.app.ui.CardBg
import com.poopdiary.app.ui.Chip
import com.poopdiary.app.ui.CoralText
import com.poopdiary.app.ui.FieldLabel
import com.poopdiary.app.ui.Ink
import com.poopdiary.app.ui.Ink2
import com.poopdiary.app.ui.Ink3
import com.poopdiary.app.ui.Line
import com.poopdiary.app.ui.MintText
import com.poopdiary.app.ui.PoopArt
import com.poopdiary.app.ui.PrimaryButton
import com.poopdiary.app.ui.SectionHeader
import com.poopdiary.app.ui.StatCard
import com.poopdiary.app.ui.SwipeToDeleteBox

@Composable
fun FoodScreen(state: AppState) {
    var showAdd by remember { mutableStateOf(false) }
    val todayFoods = state.todayFoods()
    val groups = state.foodsByDay7()
    val hasToday = todayFoods.isNotEmpty()
    val fiberCount = todayFoods.count { it.tags.contains("高纤") }
    val riskCount = todayFoods.count { f -> f.tags.any { it in setOf("辛辣", "生冷", "酒精", "油炸") } }
    val corr = state.correlation7d()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Text("今天吃了什么", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
        Spacer(Modifier.height(4.dp))
        Text(
            "${mmdd(System.currentTimeMillis())} 周${weekdayCn(today())} · 今日 ${todayFoods.size} 条 · 近 7 天 ${state.foodCount7} 条",
            fontSize = 11.sp,
            color = Ink3
        )

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            StatCard("${todayFoods.size}", "条", "今日记录", Modifier.weight(1f))
            StatCard("$fiberCount", "次", "高纤", Modifier.weight(1f))
            StatCard("$riskCount", "次", "刺激", Modifier.weight(1f))
        }

        SectionHeader(
            title = if (hasToday) "今日时间轴" else "最近 7 天",
            action = "添加",
            onAction = { showAdd = true }
        )

        if (hasToday) {
            todayFoods.sortedBy { it.time }.forEach { f ->
                key(f.id) {
                    SwipeToDeleteBox(onDelete = { state.removeFood(f.id) }, bottomInset = 9.dp) { p ->
                        // 滑动时把 16dp 圆角收成直角，右缘与红色删除区无缝贴合
                        val radius = 16.dp * (1f - (p / 0.15f).coerceIn(0f, 1f))
                        FoodRow(f, RoundedCornerShape(radius))
                    }
                }
            }
        } else if (groups.isNotEmpty()) {
            // 今天还没记：把近 7 天的翻出来，别让整页空着像个 bug
            groups.forEach { (date, list) ->
                Text(
                    dayLabel(date),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Ink3,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                )
                list.forEach { f ->
                    key(f.id) {
                        SwipeToDeleteBox(onDelete = { state.removeFood(f.id) }, bottomInset = 9.dp) { p ->
                            val radius = 16.dp * (1f - (p / 0.15f).coerceIn(0f, 1f))
                            FoodRow(f, RoundedCornerShape(radius))
                        }
                    }
                }
            }
        } else {
            EmptyHint("还没有任何饮食记录。吃之前点一下，拉肚子的时候才查得出来。")
        }

        Spacer(Modifier.height(10.dp))
        PrimaryButton(
            text = "添加一条饮食",
            onClick = { showAdd = true },
            modifier = Modifier.fillMaxWidth(),
            height = 46.dp
        )

        Spacer(Modifier.height(20.dp))

        if (corr.hits > 0) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(listOf(Color(0xFFFFF2E6), Color(0xFFFDE6DA)))
                    )
                    .padding(15.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("发现 ${corr.hits} 次关联", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = CoralText)
                        Spacer(Modifier.width(7.dp))
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color(0xFFF07A56))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text("近 7 天", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "有 ${corr.hits} 次稀便出现在「${corr.tags.joinToString("、")}」之后 4 小时内。" +
                            "下次想吃的话，试试把冰饮换成常温，或者换个时间段。",
                        fontSize = 11.sp,
                        lineHeight = 17.sp,
                        color = Color(0xFF8E5C46)
                    )
                }
            }
        } else {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFEFF9F4), Color(0xFFE2F4EC))))
                    .padding(15.dp)
            ) {
                Column {
                    Text("暂未发现明显的食物关联", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = MintText)
                    Spacer(Modifier.height(7.dp))
                    Text(
                        "继续记录就好。累积到 2 次以上，这里会自动提示可能的元凶。",
                        fontSize = 11.sp,
                        lineHeight = 17.sp,
                        color = Color(0xFF457C67)
                    )
                }
            }
        }

        Spacer(Modifier.height(28.dp))
    }

    if (showAdd) {
        AddFoodDialog(
            onDismiss = { showAdd = false },
            onConfirm = { meal, name, tags ->
                if (name.isNotBlank()) {
                    state.addFood(meal, name.trim(), tags)
                }
                showAdd = false
            }
        )
    }
}

private fun dayLabel(d: java.time.LocalDate): String {
    val t = today()
    return when (d) {
        t -> "今天"
        t.minusDays(1) -> "昨天"
        t.minusDays(2) -> "前天"
        else -> "${d.monthValue} 月 ${d.dayOfMonth} 日"
    }
}

@Composable
private fun FoodRow(
    f: FoodEntry,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp)
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 9.dp)
    ) {
        Column(
            modifier = Modifier
                .width(46.dp)
                .padding(top = 12.dp)
        ) {
            Text(hhmm(f.time), fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = Ink2)
            Spacer(Modifier.height(2.dp))
            Text(f.meal, fontSize = 9.sp, color = Ink3)
        }
        Surface(
            modifier = Modifier.weight(1f),
            shape = shape,
            color = CardBg,
            border = BorderStroke(1.dp, Line.copy(alpha = 0.7f))
        ) {
            Column(Modifier.padding(12.dp)) {
                Text(f.name, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
                if (f.tags.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        f.tags.forEach { t ->
                            val risky = t in setOf("辛辣", "生冷", "酒精", "油炸")
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (risky) Color(0xFFFDECE6) else Color(0xFFF4EDE2))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    t,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (risky) CoralText else Color(0xFF9A8776)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddFoodDialog(
    onDismiss: () -> Unit,
    onConfirm: (meal: String, name: String, tags: List<String>) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var meal by remember { mutableStateOf("加餐") }
    val tags = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text("添加一条饮食", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
        },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("吃了什么", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                FieldLabel("哪一餐")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MEALS.forEach { m ->
                        Chip(m, m == meal) { meal = m }
                    }
                }
                Spacer(Modifier.height(14.dp))
                FieldLabel("标签（可多选）")
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    FOOD_TAGS.chunked(4).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { t ->
                                Chip(t, tags.contains(t)) {
                                    if (tags.contains(t)) tags.remove(t) else tags.add(t)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(meal, name, tags.toList()) }) {
                Text("保存", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF7A4F30))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", fontSize = 13.sp, color = Ink3)
            }
        }
    )
}
