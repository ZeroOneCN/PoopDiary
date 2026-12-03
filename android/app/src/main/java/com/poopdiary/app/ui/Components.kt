package com.poopdiary.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    shape: Dp = 22.dp,
    color: Color = CardBg,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(shape),
        color = color,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.padding(padding), content = content)
    }
}

@Composable
fun SectionHeader(
    title: String,
    action: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 20.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Ink,
            modifier = Modifier.weight(1f)
        )
        if (action != null) {
            Text(
                text = action,
                fontSize = 11.sp,
                color = Ink3,
                modifier = Modifier.clickable(enabled = onAction != null) { onAction?.invoke() }
            )
        }
    }
}

/** 胶囊按钮（时间 / 用时 / 量） */
@Composable
fun Pill(
    text: String,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = if (selected) Color(0xFFFBEEDD) else CardBg,
        border = BorderStroke(1.dp, if (selected) Color(0xFFF0D5B4) else Line),
        modifier = Modifier.clickable(enabled = onClick != null) { onClick?.invoke() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) BrownDeep else Ink2
            )
        }
    }
}

/** 补充信息选项 */
@Composable
fun Chip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = if (selected) Color(0xFFFBEEDD) else Color(0xFFF7F1E7),
        border = BorderStroke(1.dp, if (selected) Color(0xFFF0D5B4) else Color.Transparent),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) BrownDeep else Ink2,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun TagBadge(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(99.dp), color = bg) {
        Text(
            text = text,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun StatCard(value: String, unit: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = CardBg,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Ink
                )
                if (unit.isNotEmpty()) {
                    Text(
                        text = unit,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink3,
                        modifier = Modifier.padding(start = 1.dp, bottom = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(text = label, fontSize = 10.sp, color = Ink3)
        }
    }
}

/** 自绘线性图标，避免引入 material-icons 依赖 */
@Composable
fun NavIcon(kind: Int, tint: Color, sizeDp: Dp = 21.dp) {
    Canvas(Modifier.size(sizeDp)) {
        val s = this.size.minDimension / 22f
        val w = 1.9f
        val style = Stroke(width = w * s, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun p(build: Path.() -> Unit): Path = Path().apply {
            build()
        }

        when (kind) {
            // 首页
            0 -> {
                val path = p {
                    moveTo(3f * s, 10.2f * s)
                    lineTo(11f * s, 3.5f * s)
                    lineTo(19f * s, 10.2f * s)
                    lineTo(19f * s, 18.6f * s)
                    lineTo(13.8f * s, 18.6f * s)
                    lineTo(13.8f * s, 13.3f * s)
                    lineTo(8.2f * s, 13.3f * s)
                    lineTo(8.2f * s, 18.6f * s)
                    lineTo(3f * s, 18.6f * s)
                    close()
                }
                drawPath(path, tint, style = style)
            }
            // 记录（加号）
            1 -> {
                drawCircle(tint, radius = 7.6f * s, center = Offset(11f * s, 11f * s), style = style)
                drawLine(tint, Offset(11f * s, 7.4f * s), Offset(11f * s, 14.6f * s), w * s, StrokeCap.Round)
                drawLine(tint, Offset(7.4f * s, 11f * s), Offset(14.6f * s, 11f * s), w * s, StrokeCap.Round)
            }
            // 饮食（碗）
            2 -> {
                val bowl = p {
                    moveTo(3f * s, 10.5f * s)
                    lineTo(19f * s, 10.5f * s)
                    cubicTo(19f * s, 15f * s, 15.4f * s, 18.4f * s, 11f * s, 18.4f * s)
                    cubicTo(6.6f * s, 18.4f * s, 3f * s, 15f * s, 3f * s, 10.5f * s)
                    close()
                }
                drawPath(bowl, tint, style = style)
                val steam = p {
                    moveTo(8f * s, 7.4f * s)
                    cubicTo(8f * s, 6f * s, 9f * s, 5.4f * s, 9f * s, 4.2f * s)
                    moveTo(13f * s, 7.4f * s)
                    cubicTo(13f * s, 6f * s, 14f * s, 5.4f * s, 14f * s, 4.2f * s)
                }
                drawPath(steam, tint, style = style)
            }
            // 趋势（柱状）
            3 -> {
                val bars = p {
                    moveTo(4.5f * s, 17f * s); lineTo(4.5f * s, 9.5f * s)
                    moveTo(9.5f * s, 17f * s); lineTo(9.5f * s, 5.5f * s)
                    moveTo(14.5f * s, 17f * s); lineTo(14.5f * s, 12f * s)
                    moveTo(19.5f * s, 17f * s); lineTo(19.5f * s, 8f * s)
                }
                drawPath(bars, tint, style = Stroke(width = w * s, cap = StrokeCap.Round))
            }
            // 排行（奖杯）
            else -> {
                val cup = p {
                    moveTo(6.4f * s, 4f * s)
                    lineTo(15.6f * s, 4f * s)
                    lineTo(14.9f * s, 10.6f * s)
                    cubicTo(14.5f * s, 13.2f * s, 12.9f * s, 15.2f * s, 11f * s, 15.2f * s)
                    cubicTo(9.1f * s, 15.2f * s, 7.5f * s, 13.2f * s, 7.1f * s, 10.6f * s)
                    close()
                }
                drawPath(cup, tint, style = style)
                val handles = p {
                    moveTo(6.3f * s, 6.2f * s)
                    cubicTo(4.2f * s, 6.2f * s, 4.2f * s, 10.4f * s, 7.1f * s, 10.6f * s)
                    moveTo(15.7f * s, 6.2f * s)
                    cubicTo(17.8f * s, 6.2f * s, 17.8f * s, 10.4f * s, 14.9f * s, 10.6f * s)
                }
                drawPath(handles, tint, style = style)
                drawLine(tint, Offset(11f * s, 15.2f * s), Offset(11f * s, 18f * s), w * s, StrokeCap.Round)
                drawLine(tint, Offset(7.6f * s, 18.6f * s), Offset(14.4f * s, 18.6f * s), w * s, StrokeCap.Round)
            }
        }
    }
}

/** 通用小标题 */
@Composable
fun FieldLabel(text: String) {
    Text(
        text = text,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.ExtraBold,
        color = Ink3,
        modifier = Modifier.padding(bottom = 9.dp)
    )
}

@Composable
fun HSpacer(w: Dp) = Spacer(Modifier.width(w))

@Composable
fun VSpacer(h: Dp) = Spacer(Modifier.height(h))

@Composable
fun DividerLine(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Line)
    )
}

@Composable
fun RowChips(items: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        items.forEach { item ->
            Chip(text = item, selected = item == selected) { onSelect(item) }
        }
    }
}

/** 主行动按钮（棕色渐变） */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 50.dp,
    showPlus: Boolean = true
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(17.dp))
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color(0xFF9E6C45), Color(0xFF7A4F30))
                )
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showPlus) {
                Canvas(Modifier.size(16.dp)) {
                    val s = size.minDimension / 16f
                    drawLine(Color(0xFFFFF7EC), Offset(8f * s, 3f * s), Offset(8f * s, 13f * s), 2.2f * s, StrokeCap.Round)
                    drawLine(Color(0xFFFFF7EC), Offset(3f * s, 8f * s), Offset(13f * s, 8f * s), 2.2f * s, StrokeCap.Round)
                }
                HSpacer(8.dp)
            }
            Text(
                text = text,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFFFFF7EC)
            )
        }
    }
}

/**
 * 通用左滑删除容器：卡片轮廓固定不动，内容在卡片内部平移，
 * 右侧露出内嵌的红色删除区；松手越过阈值即删除并触发一次震动反馈。
 *
 * content 会收到当前露出进度 p（0f~1f）。内容卡片应把自身圆角随 p 收缩到 0，
 * 这样平移时卡片右缘是直角，与红色删除区无缝贴合，而不是露出圆弧缺口。
 */
@Composable
fun SwipeToDeleteBox(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "删除",
    bottomInset: Dp = 0.dp,
    content: @Composable (progress: Float) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val offsetX = remember { Animatable(0f) }
    val maxRevealPx = with(density) { 104.dp.toPx() }
    val thresholdPx = with(density) { 56.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .pointerInput(maxRevealPx, thresholdPx) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        scope.launch {
                            offsetX.snapTo((offsetX.value + dragAmount).coerceIn(-maxRevealPx, 0f))
                        }
                    },
                    onDragEnd = {
                        if (offsetX.value <= -thresholdPx) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDelete()
                        } else {
                            scope.launch { offsetX.animateTo(0f) }
                        }
                    },
                    onDragCancel = { scope.launch { offsetX.animateTo(0f) } }
                )
            }
    ) {
        val reveal = (-offsetX.value).coerceIn(0f, maxRevealPx)
        val p = if (maxRevealPx > 0f) reveal / maxRevealPx else 0f

        // 红色删除层：只占据卡片内部让出的那一块，左边缘是直线，右边缘由外层圆角裁出
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(if (bottomInset > 0.dp) Modifier.padding(bottom = bottomInset) else Modifier)
                .clip(RoundedCornerShape(18.dp))
        ) {
            if (reveal > 0.5f) {
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(Color(0xFFF59A6F), Color(0xFFE4573A)),
                            startX = size.width - reveal,
                            endX = size.width
                        ),
                        topLeft = Offset(size.width - reveal, 0f),
                        size = androidx.compose.ui.geometry.Size(reveal, size.height)
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 22.dp)
                        .graphicsLayer {
                            alpha = ((p - 0.12f) / 0.88f).coerceIn(0f, 1f)
                            val scale = 0.82f + 0.18f * p
                            scaleX = scale
                            scaleY = scale
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Canvas(Modifier.size(16.dp)) {
                        val s = size.minDimension / 16f
                        val w = 1.8f * s
                        val stroke = Stroke(width = w, cap = StrokeCap.Round)
                        // 桶盖
                        drawLine(Color.White, Offset(2.6f * s, 4.6f * s), Offset(13.4f * s, 4.6f * s), w, StrokeCap.Round)
                        // 提手
                        drawLine(Color.White, Offset(6.2f * s, 2.6f * s), Offset(9.8f * s, 2.6f * s), w, StrokeCap.Round)
                        drawLine(Color.White, Offset(6.2f * s, 2.6f * s), Offset(6.2f * s, 4.6f * s), w, StrokeCap.Round)
                        drawLine(Color.White, Offset(9.8f * s, 2.6f * s), Offset(9.8f * s, 4.6f * s), w, StrokeCap.Round)
                        // 桶身
                        val body = Path().apply {
                            moveTo(4f * s, 6.4f * s)
                            lineTo(5.1f * s, 13.4f * s)
                            cubicTo(5.2f * s, 14.2f * s, 5.7f * s, 14.6f * s, 6.4f * s, 14.6f * s)
                            lineTo(9.6f * s, 14.6f * s)
                            cubicTo(10.3f * s, 14.6f * s, 10.8f * s, 14.2f * s, 10.9f * s, 13.4f * s)
                            lineTo(12f * s, 6.4f * s)
                        }
                        drawPath(body, Color.White, style = stroke)
                        drawLine(Color.White, Offset(6.7f * s, 8.4f * s), Offset(7f * s, 12.6f * s), 1.3f * s, StrokeCap.Round)
                        drawLine(Color.White, Offset(9.3f * s, 8.4f * s), Offset(9f * s, 12.6f * s), 1.3f * s, StrokeCap.Round)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        label,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }
        }

        // 卡片内容在固定轮廓内平移，永远滑不出这张卡；把进度交给内容，用于收缩圆角
        Box(
            modifier = Modifier.offset { IntOffset(offsetX.value.roundToInt(), 0) }
        ) {
            content(p)
        }
    }
}
