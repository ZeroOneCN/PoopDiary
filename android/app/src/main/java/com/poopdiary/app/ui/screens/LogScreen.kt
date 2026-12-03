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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.poopdiary.app.data.BristolType
import com.poopdiary.app.data.POOP_AMOUNTS
import com.poopdiary.app.data.POOP_COLORS
import com.poopdiary.app.data.POOP_FEELINGS
import com.poopdiary.app.data.PoopReporter
import com.poopdiary.app.data.PoopTimer
import com.poopdiary.app.data.dateOf
import com.poopdiary.app.data.humanTime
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
import com.poopdiary.app.ui.Tan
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
    var amount by remember { mutableStateOf("中等") }
    var whenMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showPicker by remember { mutableStateOf(false) }
    var amountMenu by remember { mutableStateOf(false) }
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
                Box {
                    Pill(
                        text = "量 $amount",
                        selected = amount != "中等",
                        onClick = { amountMenu = true }
                    )
                    DropdownMenu(
                        expanded = amountMenu,
                        onDismissRequest = { amountMenu = false }
                    ) {
                        POOP_AMOUNTS.forEach { a ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        a,
                                        fontSize = 13.sp,
                                        fontWeight = if (a == amount) FontWeight.ExtraBold else FontWeight.Normal,
                                        color = if (a == amount) Ink else Ink2
                                    )
                                },
                                onClick = {
                                    amount = a
                                    amountMenu = false
                                }
                            )
                        }
                    }
                }
            }

            SectionHeader("挑一个最像的", "布里斯托分级")

            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                BRISTOL.forEach { b ->
                    GradeRow(
                        b = b,
                        selected = selected == b.level - 1,
                        onClick = { selected = b.level - 1 }
                    )
                }
            }

            SectionHeader("补充一点", "可选")

            AppCard {
                FieldLabel("颜色")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    POOP_COLORS.forEach { c ->
                        Chip(c, c == color) { color = c }
                    }
                }
                Spacer(Modifier.height(14.dp))
                FieldLabel("感受")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    POOP_FEELINGS.forEach { f ->
                        Chip(f, f == feeling) { feeling = f }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }

        Surface(
            color = CardBg,
            border = BorderStroke(1.dp, Line.copy(alpha = 0.8f))
        ) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                Text(
                    "已选：${BRISTOL[selected].level} 型 · ${BRISTOL[selected].title} · $amount · $color · $feeling" +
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
                            val d = PoopTimer.elapsedSec()
                            TimerService.finishTiming(ctx)
                            d
                        } else {
                            durationSec
                        }
                        val entry = state.addPoop(
                            type = selected + 1,
                            color = color,
                            feeling = feeling,
                            time = whenMillis,
                            durationSec = effective,
                            amount = amount
                        )
                        // 同步到排行榜统计，失败不影响本地记录
                        PoopReporter.reportRecord(ctx, entry)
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

/** 一行一个的矩形分级卡 */
@Composable
private fun GradeRow(b: BristolType, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = if (selected) Color(0xFFF3FBF7) else CardBg,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Mint else Line)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(if (selected) Color(0xFFEAF7F0) else Tan),
                contentAlignment = Alignment.Center
            ) {
                PoopArt(level = b.level, modifier = Modifier.size(42.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "TYPE ${b.level}",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (selected) Color(0xFF3E9472) else Ink3,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        b.title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Ink
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(b.desc, fontSize = 10.5.sp, color = Ink3, maxLines = 1)
            }
            Spacer(Modifier.width(10.dp))
            TagBadge(b.label, groupBg(b.group), groupText(b.group))
        }
    }
}
