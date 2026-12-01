package com.poopdiary.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// ---------- 调色板 ----------
val Cream = Color(0xFFFBF6EF)
val CardBg = Color(0xFFFFFCF7)
val Ink = Color(0xFF2C231C)
val Ink2 = Color(0xFF6E6259)
val Ink3 = Color(0xFFA2948A)
val Brown = Color(0xFF8B5E3C)
val BrownDeep = Color(0xFF6B462B)
val Amber = Color(0xFFE8A34B)
val Mint = Color(0xFF5FBF9A)
val Coral = Color(0xFFF07A56)
val Line = Color(0xFFEDE3D6)
val Tan = Color(0xFFF3E7D8)

val MintBg = Color(0xFFE7F7F0)
val MintText = Color(0xFF3E9472)
val AmberBg = Color(0xFFFDF0DC)
val AmberText = Color(0xFFB57C2A)
val CoralBg = Color(0xFFFDECE6)
val CoralText = Color(0xFFD45F3C)
val GreyBg = Color(0xFFF2EDE6)
val GreyText = Color(0xFF8A7E72)

/** 0 便秘 / 1 正常 / 2 腹泻 */
fun groupColor(group: Int): Color = when (group) {
    0 -> Amber
    2 -> Coral
    else -> Mint
}

fun groupBg(group: Int): Color = when (group) {
    0 -> AmberBg
    2 -> CoralBg
    else -> MintBg
}

fun groupText(group: Int): Color = when (group) {
    0 -> AmberText
    2 -> CoralText
    else -> MintText
}

private val AppTypography = Typography(
    bodyLarge = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, color = Ink),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, color = Ink),
    bodySmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, color = Ink3),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, color = Ink),
    titleMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.ExtraBold, color = Ink),
    titleSmall = TextStyle(fontSize = 12.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = Ink),
    labelSmall = TextStyle(fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, color = Ink3)
)

@Composable
fun PoopDiaryTheme(content: @Composable () -> Unit) {
    // 应用固定浅色，不跟随系统深色模式
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Brown,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFBEEDD),
            onPrimaryContainer = BrownDeep,
            secondary = Mint,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFFBEEDD),
            onSecondaryContainer = BrownDeep,
            tertiary = Brown,
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFF7F1E7),
            onTertiaryContainer = BrownDeep,
            background = Cream,
            onBackground = Ink,
            surface = CardBg,
            onSurface = Ink,
            surfaceVariant = Tan,
            onSurfaceVariant = Ink2,
            surfaceTint = Brown,
            outline = Line,
            outlineVariant = Line,
            error = Coral,
            onError = Color.White,
            // 选择器 / 弹窗底板，默认是 M3 的淡紫色，这里全部拉回米色系
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = CardBg,
            surfaceContainer = Color(0xFFFBF6EF),
            surfaceContainerHigh = Color(0xFFF7F1E7),
            surfaceContainerHighest = Tan,
            inverseSurface = BrownDeep,
            inverseOnSurface = Color(0xFFFFF7EC)
        ),
        typography = AppTypography,
        content = content
    )
}
