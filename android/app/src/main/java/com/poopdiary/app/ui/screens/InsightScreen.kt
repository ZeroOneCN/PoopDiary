package com.poopdiary.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poopdiary.app.data.AppState
import com.poopdiary.app.data.PoopTimer
import com.poopdiary.app.data.bristolOf
import com.poopdiary.app.data.today
import com.poopdiary.app.data.weekdayCn
import com.poopdiary.app.ui.Amber
import com.poopdiary.app.ui.AmberText
import com.poopdiary.app.ui.AppCard
import com.poopdiary.app.ui.BrownDeep
import com.poopdiary.app.ui.CardBg
import com.poopdiary.app.ui.Coral
import com.poopdiary.app.ui.CoralText
import com.poopdiary.app.ui.Ink
import com.poopdiary.app.ui.Ink2
import com.poopdiary.app.ui.Ink3
import com.poopdiary.app.ui.Line
import com.poopdiary.app.ui.Mint
import com.poopdiary.app.ui.MintText
import com.poopdiary.app.ui.PoopArt
import com.poopdiary.app.ui.SectionHeader
import com.poopdiary.app.ui.StatCard

@Composable
fun InsightScreen(state: AppState) {
    var confirmReset by remember { mutableStateOf(false) }
    val weeks = state.weekStrip()
    val dist = state.distribution30()
    val heat = state.heat28()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Text("这一周的样子", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
        Spacer(Modifier.height(4.dp))
        Text("近 7 天共 ${state.thisWeekCount} 次记录 · 连续打卡 ${state.streak} 天", fontSize = 11.sp, color = Ink3)

        Spacer(Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            StatCard("${state.thisWeekCount}", "次", "本周记录", Modifier.weight(1f))
            StatCard(
                if (state.avgType7 == 0f) "—" else String.format(java.util.Locale.US, "%.1f", state.avgType7),
                if (state.avgType7 == 0f) "" else "型",
                "平均分型",
                Modifier.weight(1f)
            )
            StatCard(
                if (state.avgDuration7 == 0) "—" else PoopTimer.format(state.avgDuration7),
                "",
                "平均用时",
                Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(14.dp))

        // 一周条
        AppCard(padding = 12.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                weeks.forEach { (d, e) ->
                    val isToday = d == today()
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isToday) Color(0xFFFBEEDD) else Color(0xFFFBF6EF))
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(Modifier.height(34.dp), contentAlignment = Alignment.Center) {
                            if (e != null) {
                                PoopArt(level = e.type, modifier = Modifier.size(28.dp))
                            } else {
                                Box(
                                    Modifier
                                        .size(6.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(Color(0xFFE2D6C6))
                                )
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            "${d.dayOfMonth}",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isToday) BrownDeep else Ink3
                        )
                        Spacer(Modifier.height(2.dp))
                        Text("周${weekdayCn(d)}", fontSize = 8.sp, color = Ink3)
                    }
                }
            }
        }

        SectionHeader("分型分布", "近 30 天")
        AppCard {
            val total = dist.sum()
            if (total == 0f) {
                Text(
                    "还没有记录。记上几次，这里会显示便秘 / 正常 / 腹泻的占比。",
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                    color = Ink3
                )
            } else {
                val p0 = Math.round(dist[0] * 100f)
                val p1 = Math.round(dist[1] * 100f)
                val p2 = (100 - p0 - p1).coerceAtLeast(0)
                DistBar("便秘", dist[0], p0, Amber, AmberText)
                Spacer(Modifier.height(11.dp))
                DistBar("正常", dist[1], p1, Mint, MintText)
                Spacer(Modifier.height(11.dp))
                DistBar("腹泻", dist[2], p2, Coral, CoralText)
            }
        }

        SectionHeader("打卡热力", "近 4 周")
        AppCard(padding = 14.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                // 最近的 7 天放在第一行，免得首屏看到的全是空白历史
                heat.chunked(7).reversed().forEach { week ->
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        week.forEach { type ->
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(heatColor(type))
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("少", fontSize = 9.sp, color = Ink3)
                Spacer(Modifier.width(5.dp))
                listOf(Color(0xFFF0E8DC), Color(0xFFC9EBDE), Color(0xFF9BD9C0), Color(0xFF5FBF9A)).forEach {
                    Box(
                        Modifier
                            .size(11.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(it)
                    )
                    Spacer(Modifier.width(3.dp))
                }
                Text("理想", fontSize = 9.sp, color = Ink3)
                Spacer(Modifier.weight(1f))
                Text("琥珀=偏干 · 珊瑚=偏稀", fontSize = 9.sp, color = Ink3)
            }
        }

        Spacer(Modifier.height(16.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFEFF9F4), Color(0xFFE2F4EC))))
                .padding(15.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("本周小结", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = MintText)
                    Spacer(Modifier.width(7.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color(0xFF5FBF9A))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text("自动生成", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(state.weekSummary(), fontSize = 11.sp, lineHeight = 18.sp, color = Color(0xFF457C67))
            }
        }

        Spacer(Modifier.height(22.dp))

        Text(
            text = "便便日记 v${com.poopdiary.app.update.UpdateApi.currentVersion(LocalContext.current).name}",
            fontSize = 10.sp,
            color = Ink3,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { confirmReset = true }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("清空全部数据", fontSize = 11.sp, color = Ink3)
        }

        Spacer(Modifier.height(24.dp))
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = CardBg,
            shape = RoundedCornerShape(24.dp),
            title = { Text("清空全部数据？", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Ink) },
            text = {
                Text("所有排便记录和饮食记录都会被删除，且无法恢复。", fontSize = 12.sp, color = Ink2, lineHeight = 18.sp)
            },
            confirmButton = {
                TextButton(onClick = {
                    state.resetAll()
                    confirmReset = false
                }) { Text("确认清空", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = CoralText) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("取消", fontSize = 13.sp, color = Ink3) }
            }
        )
    }
}

@Composable
private fun DistBar(label: String, fraction: Float, percent: Int, color: Color, textColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = Ink2, modifier = Modifier.width(34.dp))
        Box(
            Modifier
                .weight(1f)
                .height(9.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(Color(0xFFF2EAE0))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(9.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(color)
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            "$percent%",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = textColor,
            modifier = Modifier.width(34.dp)
        )
    }
}

private fun heatColor(type: Int?): Color {
    if (type == null) return Color(0xFFF0E8DC)
    return when (bristolOf(type).group) {
        0 -> Color(0xFFF3C98A)
        2 -> Color(0xFFF6A88C)
        else -> if (type == 4) Color(0xFF5FBF9A) else Color(0xFF9BD9C0)
    }
}
