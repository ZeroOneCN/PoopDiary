package com.poopdiary.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp

/**
 * 卡通便便。全部用 Canvas 手绘，7 个分型各有自己的轮廓和表情，
 * 在任意 dp 下都清晰。坐标系固定为 120 × 120。
 *
 * 为了不画成「一张贴纸」，每一块都用竖向渐变做体积，
 * 底部压一层地面阴影，左上打一块高光。
 */
@Composable
fun PoopArt(
    level: Int,
    modifier: Modifier = Modifier,
    mono: Color? = null,
    showFace: Boolean = true
) {
    Canvas(modifier) {
        val s = size.minDimension / 120f
        val ox = (size.width - 120f * s) / 2f
        val oy = (size.height - 120f * s) / 2f
        withTransform({
            translate(ox, oy)
            scale(s, s, Offset.Zero)
        }) {
            drawPoop(level, mono, showFace)
        }
    }
}

private val C_TOP = Color(0xFF9C6D42)
private val C_MID = Color(0xFF7C4F2E)
private val C_BOT = Color(0xFF603D1D)
private val C_INK = Color(0xFF2C231C)
private val C_CHEEK = Color(0xFFF79C86)

private fun lite(c: Color, f: Float) = lerp(c, Color.White, f)
private fun dark(c: Color, f: Float) = lerp(c, Color.Black, f)

/** 带体积的椭圆：上亮下暗 */
private fun DrawScope.shadedOval(cx: Float, cy: Float, rx: Float, ry: Float, base: Color) {
    if (base.alpha < 1f) {
        drawOval(
            color = base,
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f)
        )
        return
    }
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(lite(base, 0.20f), base, dark(base, 0.16f)),
            startY = cy - ry,
            endY = cy + ry
        ),
        topLeft = Offset(cx - rx, cy - ry),
        size = Size(rx * 2f, ry * 2f)
    )
}

private fun DrawScope.dot(cx: Float, cy: Float, r: Float, color: Color) {
    drawCircle(color = color, radius = r, center = Offset(cx, cy))
}

private fun DrawScope.stroke(path: Path, color: Color, width: Float) {
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

/** 落地的软阴影，让图形「坐」在卡片上而不是飘着 */
private fun DrawScope.groundShadow(rx: Float) {
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x38000000), Color(0x00000000)),
            center = Offset(60f, 108f),
            radius = rx * 1.7f
        ),
        topLeft = Offset(60f - rx * 1.7f, 101f),
        size = Size(rx * 3.4f, 14f)
    )
}

/**
 * 主轮廓：三层起伏的软体形状，左右各两个「台阶」，
 * 底部宽厚、顶部收窄，比三个独立椭圆更像一坨。
 */
private fun bodyPath(): Path = Path().apply {
    moveTo(58f, 26f)
    cubicTo(70f, 26f, 77f, 33f, 74f, 42f)
    cubicTo(86f, 41f, 95f, 50f, 93f, 60f)
    cubicTo(105f, 62f, 111f, 72f, 106f, 82f)
    cubicTo(100f, 95f, 83f, 103f, 60f, 103f)
    cubicTo(37f, 103f, 20f, 95f, 14f, 82f)
    cubicTo(9f, 72f, 15f, 62f, 27f, 60f)
    cubicTo(25f, 50f, 34f, 41f, 46f, 42f)
    cubicTo(43f, 33f, 46f, 26f, 58f, 26f)
    close()
}

/** 顶部那一撮：既是软冰淇淋的尖，也是一个勾 */
private fun tipPath(): Path = Path().apply {
    moveTo(49f, 31f)
    cubicTo(44f, 17f, 56f, 6f, 71f, 12f)
    cubicTo(61f, 15f, 57f, 23f, 63f, 31f)
    close()
}

private fun DrawScope.tiered(color: Color) {
    drawPath(
        tipPath(),
        Brush.verticalGradient(
            listOf(lite(color, 0.24f), dark(color, 0.08f)),
            startY = 8f, endY = 34f
        )
    )
    drawPath(
        bodyPath(),
        Brush.verticalGradient(
            listOf(lite(color, 0.26f), color, dark(color, 0.24f)),
            startY = 24f, endY = 104f
        )
    )

    val seams = Path().apply {
        moveTo(74f, 43f)
        cubicTo(67f, 47f, 53f, 47f, 46f, 43f)
        moveTo(93f, 61f)
        cubicTo(82f, 67f, 38f, 67f, 27f, 61f)
    }
    drawPath(
        seams,
        Color(0xFF3E260F).copy(alpha = 0.22f),
        style = Stroke(width = 2.6f, cap = StrokeCap.Round)
    )

    clipPath(bodyPath()) {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.36f), Color.Transparent),
                center = Offset(44f, 50f),
                radius = 30f
            ),
            topLeft = Offset(20f, 34f),
            size = Size(54f, 36f)
        )
    }
}

private fun DrawScope.smile(y: Float, half: Float, depth: Float, ink: Color) {
    val p = Path().apply {
        moveTo(60f - half, y)
        cubicTo(60f - half * 0.45f, y + depth, 60f + half * 0.45f, y + depth, 60f + half, y)
    }
    stroke(p, ink, 3.8f)
}

private fun DrawScope.frown(y: Float, half: Float, depth: Float, ink: Color) {
    val p = Path().apply {
        moveTo(60f - half, y)
        cubicTo(60f - half * 0.45f, y - depth, 60f + half * 0.45f, y - depth, 60f + half, y)
    }
    stroke(p, ink, 3.6f)
}

private fun DrawScope.drawPoop(level: Int, mono: Color?, showFace: Boolean) {
    val top = mono ?: C_TOP
    val mid = mono ?: C_MID
    val bot = mono ?: C_BOT
    val ink = mono ?: C_INK
    val face = showFace && mono == null

    if (mono == null) groundShadow(if (level >= 6) 40f else 30f)

    when (level) {
        // 1 硬球
        1 -> {
            shadedOval(33f, 62f, 16.5f, 16.5f, bot)
            shadedOval(64f, 60f, 13.5f, 13.5f, bot)
            shadedOval(48f, 36f, 12f, 12f, mid)
            if (face) {
                dot(26f, 57f, 2.9f, ink)
                dot(40f, 57f, 2.9f, ink)
                frown(71f, 6.5f, 5f, ink)
            }
        }

        // 2 结块香肠
        2 -> {
            shadedOval(48f, 68f, 27f, 11f, bot)
            shadedOval(29f, 61f, 16f, 13f, mid)
            shadedOval(49f, 51f, 16f, 14f, mid)
            shadedOval(68f, 58f, 15f, 13f, mid)
            if (face) {
                dot(43f, 49f, 2.8f, ink)
                dot(56f, 49f, 2.8f, ink)
                val p = Path().apply {
                    moveTo(44f, 59f)
                    cubicTo(46f, 63f, 53f, 63f, 55f, 59f)
                }
                stroke(p, ink, 3.3f)
            }
        }

        // 3 有裂纹
        3 -> {
            tiered(mid)
            val cracks = Path().apply {
                moveTo(30f, 47f); cubicTo(33f, 51f, 31f, 54f, 34f, 57f)
                moveTo(70f, 45f); cubicTo(67f, 49f, 69f, 52f, 66f, 55f)
                moveTo(53f, 74f); cubicTo(56f, 77f, 54f, 80f, 57f, 82f)
            }
            drawPath(
                cracks,
                Color(0xFF3E260F).copy(alpha = 0.45f),
                style = Stroke(width = 2.2f, cap = StrokeCap.Round)
            )
            if (face) {
                dot(47f, 73f, 4.4f, ink)
                dot(73f, 73f, 4.4f, ink)
                val p = Path().apply {
                    moveTo(51f, 86f)
                    cubicTo(55f, 89f, 65f, 89f, 69f, 86f)
                }
                stroke(p, ink, 3.6f)
            }
        }

        // 4 完美香蕉便
        4 -> {
            tiered(mid)
            if (face) {
                shadedOval(32f, 82f, 6.4f, 3.8f, C_CHEEK.copy(alpha = 0.5f))
                shadedOval(88f, 82f, 6.4f, 3.8f, C_CHEEK.copy(alpha = 0.5f))
                dot(47f, 73f, 4.6f, ink)
                dot(73f, 73f, 4.6f, ink)
                dot(48.5f, 71.4f, 1.6f, Color(0xFFFFF7EC))
                dot(74.5f, 71.4f, 1.6f, Color(0xFFFFF7EC))
                smile(85f, 9f, 7f, ink)
            }
        }

        // 5 柔软块状
        5 -> {
            shadedOval(34f, 64f, 23f, 15f, bot)
            shadedOval(67f, 66f, 20f, 13f, bot)
            shadedOval(50f, 48f, 19f, 13f, mid)
            if (face) {
                dot(44f, 47f, 2.9f, ink)
                dot(57f, 47f, 2.9f, ink)
                val p = Path().apply {
                    moveTo(45f, 57f)
                    cubicTo(48f, 61f, 54f, 61f, 57f, 57f)
                }
                stroke(p, ink, 3.3f)
            }
        }

        // 6 糊状
        6 -> {
            val dome = Path().apply {
                moveTo(13f, 82f)
                cubicTo(6f, 74f, 4f, 64f, 9f, 55f)
                cubicTo(15f, 42f, 31f, 33f, 50f, 33f)
                cubicTo(69f, 33f, 85f, 42f, 91f, 55f)
                cubicTo(96f, 64f, 94f, 74f, 87f, 82f)
                cubicTo(80f, 89f, 66f, 93f, 50f, 93f)
                cubicTo(34f, 93f, 20f, 89f, 13f, 82f)
                close()
            }
            drawPath(
                dome,
                Brush.verticalGradient(
                    listOf(lite(mid, 0.24f), mid, dark(mid, 0.22f)),
                    startY = 32f, endY = 94f
                )
            )
            shadedOval(24f, 90f, 7f, 4f, mid)
            shadedOval(72f, 92f, 9f, 4.5f, mid)
            clipPath(dome) {
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.32f), Color.Transparent),
                        center = Offset(38f, 52f),
                        radius = 34f
                    ),
                    topLeft = Offset(14f, 38f),
                    size = Size(56f, 34f)
                )
            }
            if (face) {
                dot(41f, 58f, 2.9f, ink)
                dot(59f, 58f, 2.9f, ink)
                frown(72f, 8f, 5f, ink)
            }
        }

        // 7 水样
        else -> {
            shadedOval(50f, 78f, 43f, 14f, Color(0xFF7C4F2E).copy(alpha = 0.42f))
            shadedOval(50f, 76f, 32f, 10f, Color(0xFF7C4F2E).copy(alpha = 0.82f))
            shadedOval(50f, 74f, 18f, 6.5f, bot)

            val ripples = Path().apply {
                moveTo(6f, 68f); cubicTo(10f, 64f, 17f, 64f, 21f, 68f)
                moveTo(79f, 68f); cubicTo(83f, 64f, 90f, 64f, 94f, 68f)
            }
            drawPath(ripples, Color(0xFF7C4F2E).copy(alpha = 0.5f), style = Stroke(width = 2f, cap = StrokeCap.Round))

            if (face) {
                val x = Path().apply {
                    moveTo(41f, 69f); lineTo(47f, 75f)
                    moveTo(47f, 69f); lineTo(41f, 75f)
                    moveTo(53f, 69f); lineTo(59f, 75f)
                    moveTo(59f, 69f); lineTo(53f, 75f)
                }
                drawPath(x, ink, style = Stroke(width = 2.4f, cap = StrokeCap.Round))
                val mouth = Path().apply {
                    moveTo(43f, 82f)
                    cubicTo(45f, 79f, 48f, 79f, 50f, 82f)
                    cubicTo(52f, 85f, 55f, 85f, 57f, 82f)
                }
                stroke(mouth, ink, 2.3f)
            }
        }
    }
}
