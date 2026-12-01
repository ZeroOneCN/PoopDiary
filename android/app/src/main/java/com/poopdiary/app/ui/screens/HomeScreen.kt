package com.poopdiary.app.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poopdiary.app.data.AppState
import com.poopdiary.app.data.PoopEntry
import com.poopdiary.app.data.bristolOf
import com.poopdiary.app.data.greeting
import com.poopdiary.app.data.humanTime
import com.poopdiary.app.data.mmdd
import com.poopdiary.app.data.today
import com.poopdiary.app.data.weekdayCn
import com.poopdiary.app.ui.CardBg
import com.poopdiary.app.ui.Ink
import com.poopdiary.app.ui.Ink2
import com.poopdiary.app.ui.Ink3
import com.poopdiary.app.ui.Line
import com.poopdiary.app.ui.PoopArt
import com.poopdiary.app.ui.PrimaryButton
import com.poopdiary.app.ui.SectionHeader
import com.poopdiary.app.ui.StatCard
import com.poopdiary.app.ui.TagBadge
import com.poopdiary.app.ui.Tan
import com.poopdiary.app.ui.groupBg
import com.poopdiary.app.ui.groupText

@Composable
fun HomeScreen(state: AppState, onAdd: () -> Unit, onSeeAll: () -> Unit) {
    val todayList = state.todayPoops()
    val recent = state.recent(4)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(14.dp))

        // 顶部问候
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "${greeting()}，今天还好吗",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Ink
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${mmdd(System.currentTimeMillis())} 周${weekdayCn(today())} · 已连续打卡 ${state.streak} 天",
                    fontSize = 11.sp,
                    color = Ink3
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFFFD9A8), Color(0xFFF6B97C)))),
                contentAlignment = Alignment.Center
            ) {
                Text("便", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF7A4F30))
            }
        }

        Spacer(Modifier.height(16.dp))

        // Hero
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFFFFF4E2), Color(0xFFFDE8D3), Color(0xFFF7DEC7))
                    )
                )
                .border(1.dp, Color(0x148B5E3C), RoundedCornerShape(28.dp))
                .padding(18.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "TODAY",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFB5834E),
                            letterSpacing = 1.5.sp
                        )
                        Spacer(Modifier.height(7.dp))
                        Text(
                            text = if (todayList.isEmpty()) "今天还没\n记录便便哦" else "今天已记录\n${todayList.size} 次",
                            fontSize = 21.sp,
                            lineHeight = 27.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Ink
                        )
                        Spacer(Modifier.height(7.dp))
                        Text(
                            text = "拉完顺手点一下，\n身体的小信号就不会漏掉。",
                            fontSize = 11.sp,
                            lineHeight = 17.sp,
                            color = Color(0xFF8C6B4C)
                        )
                    }
                    FloatingMascot()
                }
                Spacer(Modifier.height(14.dp))
                PrimaryButton(
                    text = "记录这一次",
                    onClick = onAdd,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("${state.streak}", "天", "连续打卡", Modifier.weight(1f))
            StatCard("${state.thisWeekCount}", "次", "本周次数", Modifier.weight(1f))
            StatCard(
                if (state.avgType7 == 0f) "—" else String.format("%.1f", state.avgType7),
                if (state.avgType7 == 0f) "" else "型",
                "平均分型",
                Modifier.weight(1f)
            )
        }

        SectionHeader("最近记录", "全部", onSeeAll)

        if (recent.isEmpty()) {
            EmptyHint("还没有任何记录")
        } else {
            recent.forEach { entry -> PoopRow(entry) }
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun FloatingMascot() {
    val transition = rememberInfiniteTransition(label = "mascot")
    val dy by transition.animateFloat(
        initialValue = 0f,
        targetValue = -8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dy"
    )
    Box(
        modifier = Modifier
            .width(112.dp)
            .height(112.dp)
            .offset(y = dy.dp),
        contentAlignment = Alignment.Center
    ) {
        PoopArt(level = 4, modifier = Modifier.size(112.dp))
    }
}

@Composable
fun PoopRow(entry: PoopEntry, trailing: @Composable (() -> Unit)? = null) {
    val b = bristolOf(entry.type)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 9.dp),
        shape = RoundedCornerShape(18.dp),
        color = CardBg,
        border = androidx.compose.foundation.BorderStroke(1.dp, Line.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Tan),
                contentAlignment = Alignment.Center
            ) {
                PoopArt(level = entry.type, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = b.title,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Ink
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${humanTime(entry.time)} · ${entry.feeling}",
                    fontSize = 10.5.sp,
                    color = Ink3
                )
            }
            if (trailing != null) {
                trailing()
            } else {
                TagBadge(b.label, groupBg(b.group), groupText(b.group))
            }
        }
    }
}

@Composable
fun EmptyHint(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFFF7F1E7)
    ) {
        Text(
            text = text,
            fontSize = 11.5.sp,
            color = Ink2,
            modifier = Modifier.padding(20.dp)
        )
    }
}
