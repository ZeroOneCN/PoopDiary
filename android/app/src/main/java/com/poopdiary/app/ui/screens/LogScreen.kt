package com.poopdiary.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poopdiary.app.data.AppState
import com.poopdiary.app.data.BRISTOL
import com.poopdiary.app.data.POOP_COLORS
import com.poopdiary.app.data.POOP_FEELINGS
import com.poopdiary.app.data.PoopTimer
import com.poopdiary.app.data.dateOf
import com.poopdiary.app.data.hhmm
import com.poopdiary.app.data.humanTime
import com.poopdiary.app.data.mmdd
import com.poopdiary.app.data.today
import com.poopdiary.app.data.weekdayCn
import com.poopdiary.app.service.TimerService
import com.poopdiary.app.ui.AppCard
import com.poopdiary.app.ui.CardBg
import com.poopdiary.app.ui.Chip
import com.poopdiary.app.ui.FieldLabel
import com.poopdiary.app.ui.Ink
import com.poopdiary.app.ui.Ink2
import com.poopdiary.app.ui.Ink3
import com.poopdiary.app.ui.Line
import com.poopdiary.app.ui.Mint
import com.poopdiary.app.ui.Pill
import com.poopdiary.app.ui.PoopArt
import com.poopdiary.app.ui.PrimaryButton
import com.poopdiary.app.ui.SectionHeader
import com.poopdiary.app.ui.TagBadge
import com.poopdiary.app.ui.groupBg
import com.poopdiary.app.ui.groupText

@Composable
fun LogScreen(
    state: AppState,
    initialDurationSec: Int = 0,
    onSaved: (Int) -> Unit
) {
    var selected by remember { mutableIntStateOf(3) }
    var color by remember { mutableStateOf("棕色") }
    var feeling by remember { mutableStateOf("轻松") }
    var whenMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showPicker by remember { mutableStateOf(false) }
    var durationSec by remember(initialDurationSec) { mutableIntStateOf(initialDurationSec) }
    val ctx = LocalContext.current

    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Spacer(Modifier.height(14.dp))
            Text("记录这一次", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
            Spacer(Modifier.height(4.dp))
            Text(
                "${humanTime(whenMillis)} · 周${weekdayCn(dateOf(whenMillis))}",
                fontSize = 11.sp,
                color = Ink3
            )

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Pill(
                    text = "时间 ${humanTime(whenMillis)}",
                    selected = true,
                    onClick = { showPicker = true }
                )
                Pill(
                    text = if (durationSec > 0) "用时 ${PoopTimer.humanDuration(durationSec)}" else "用时 未计时",
                    selected = durationSec > 0
                )
                Pill("量 中等")
            }

            SectionHeader("挑一个最像的", "布里斯托分级")

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GradeRow(listOf(0, 1), selected) { selected = it }
                GradeRow(listOf(2, 3), selected) { selected = it }
                GradeRow(listOf(4, 5), selected) { selected = it }
                GradeCardWide(BRISTOL[6], selected == 6) { selected = 6 }
            }

            SectionHeader("补充一点", "可选")

            AppCard {
                FieldLabel("颜色")
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    POOP_COLORS.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            row.forEach { c ->
                                Chip(c, c == color) { color = c }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                FieldLabel("感受")
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    POOP_FEELINGS.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            row.forEach { f ->
                                Chip(f, f == feeling) { feeling = f }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }

        // 底部保存条
        Surface(
            color = CardBg,
            border = BorderStroke(1.dp, Line.copy(alpha = 0.8f))
        ) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                Text(
                    "已选：${BRISTOL[selected].level} 型 · ${BRISTOL[selected].title} · $color · $feeling" +
                        if (durationSec > 0) " · 计时 ${PoopTimer.format(durationSec)}" else "",
                    fontSize = 10.sp,
                    color = Ink3
                )
                Spacer(Modifier.height(8.dp))
                PrimaryButton(
                    text = "保存记录",
                    onClick = {
                        // 计时还在跑就直接保存：先结算，别让用户白拉一场
                        val effective = if (PoopTimer.running.value) {
                            val d = PoopTimer.finish()
                            TimerService.stop(ctx)
                            d
                        } else {
                            durationSec
                        }
                        state.addPoop(selected + 1, color, feeling, whenMillis, effective)
                        onSaved(selected + 1)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    height = 52.dp,
                    showPlus = false
                )
            }
        }
    }

    if (showPicker) {
        DateTimeDialog(
            initialMillis = whenMillis,
            onDismiss = { showPicker = false },
            onConfirm = {
                whenMillis = it
                showPicker = false
            }
        )
    }
}

@Composable
private fun GradeRow(indices: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        indices.forEach { idx ->
            GradeCard(
                level = BRISTOL[idx].level,
                selected = selected == idx,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(idx) }
            )
        }
    }
}

@Composable
private fun GradeCard(
    level: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val b = BRISTOL[level - 1]
    Surface(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        color = if (selected) Color(0xFFF3FBF7) else CardBg,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Mint else Line)
    ) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 11.dp)) {
            Text(
                "TYPE $level",
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (selected) Color(0xFF3E9472) else Ink3,
                letterSpacing = 0.5.sp
            )
            Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.Center) {
                PoopArt(level = level, modifier = Modifier.size(50.dp))
            }
            Spacer(Modifier.height(4.dp))
            Text(b.title, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
            Spacer(Modifier.height(3.dp))
            Text(b.desc, fontSize = 9.5.sp, color = Ink3, maxLines = 1, lineHeight = 13.sp)
            Spacer(Modifier.height(8.dp))
            TagBadge(b.label, groupBg(b.group), groupText(b.group))
        }
    }
}

@Composable
private fun GradeCardWide(b: com.poopdiary.app.data.BristolType, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        color = if (selected) Color(0xFFF3FBF7) else CardBg,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Mint else Line)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFF7F1E7)),
                contentAlignment = Alignment.Center
            ) {
                PoopArt(level = b.level, modifier = Modifier.size(46.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("TYPE ${b.level}", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = Ink3, letterSpacing = 0.5.sp)
                Spacer(Modifier.height(3.dp))
                Text(b.title, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
                Spacer(Modifier.height(3.dp))
                Text(b.desc, fontSize = 9.5.sp, color = Ink3)
                Spacer(Modifier.height(8.dp))
                TagBadge(b.label, groupBg(b.group), groupText(b.group))
            }
        }
    }
}
