package com.fusionlab.fusionmusic.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 中文界面使用系统字体，不额外打包字体。
 * 字号、行高沿用 Material 3 字阶，字距统一归零，避免汉字被拉散；
 * 同时补齐 Expressive 的 Emphasized 字阶，供顶栏、按钮与标题使用。
 */
private fun fusionTextStyle(
    size: Int,
    lineHeight: Int,
    weight: FontWeight
): TextStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = 0.sp
)

private val DisplayLargeStyle = fusionTextStyle(57, 64, FontWeight.Normal)
private val DisplayMediumStyle = fusionTextStyle(45, 52, FontWeight.Normal)
private val DisplaySmallStyle = fusionTextStyle(36, 44, FontWeight.Normal)
private val HeadlineLargeStyle = fusionTextStyle(32, 40, FontWeight.SemiBold)
private val HeadlineMediumStyle = fusionTextStyle(28, 36, FontWeight.SemiBold)
private val HeadlineSmallStyle = fusionTextStyle(24, 32, FontWeight.SemiBold)
private val TitleLargeStyle = fusionTextStyle(22, 28, FontWeight.SemiBold)
private val TitleMediumStyle = fusionTextStyle(16, 24, FontWeight.Medium)
private val TitleSmallStyle = fusionTextStyle(14, 20, FontWeight.Medium)
private val BodyLargeStyle = fusionTextStyle(16, 24, FontWeight.Normal)
private val BodyMediumStyle = fusionTextStyle(14, 20, FontWeight.Normal)
private val BodySmallStyle = fusionTextStyle(12, 16, FontWeight.Normal)
private val LabelLargeStyle = fusionTextStyle(14, 20, FontWeight.Medium)
private val LabelMediumStyle = fusionTextStyle(12, 16, FontWeight.Medium)
// 辅助信息下限 12sp：11sp 在中文小屏上会明显发虚。
private val LabelSmallStyle = fusionTextStyle(12, 16, FontWeight.Medium)

val FusionTypography = Typography(
    displayLarge = DisplayLargeStyle,
    displayMedium = DisplayMediumStyle,
    displaySmall = DisplaySmallStyle,
    headlineLarge = HeadlineLargeStyle,
    headlineMedium = HeadlineMediumStyle,
    headlineSmall = HeadlineSmallStyle,
    titleLarge = TitleLargeStyle,
    titleMedium = TitleMediumStyle,
    titleSmall = TitleSmallStyle,
    bodyLarge = BodyLargeStyle,
    bodyMedium = BodyMediumStyle,
    bodySmall = BodySmallStyle,
    labelLarge = LabelLargeStyle,
    labelMedium = LabelMediumStyle,
    labelSmall = LabelSmallStyle,
    displayLargeEmphasized = DisplayLargeStyle.copy(fontWeight = FontWeight.SemiBold),
    displayMediumEmphasized = DisplayMediumStyle.copy(fontWeight = FontWeight.SemiBold),
    displaySmallEmphasized = DisplaySmallStyle.copy(fontWeight = FontWeight.SemiBold),
    headlineLargeEmphasized = HeadlineLargeStyle.copy(fontWeight = FontWeight.Bold),
    headlineMediumEmphasized = HeadlineMediumStyle.copy(fontWeight = FontWeight.Bold),
    headlineSmallEmphasized = HeadlineSmallStyle.copy(fontWeight = FontWeight.Bold),
    titleLargeEmphasized = TitleLargeStyle.copy(fontWeight = FontWeight.Bold),
    titleMediumEmphasized = TitleMediumStyle.copy(fontWeight = FontWeight.SemiBold),
    titleSmallEmphasized = TitleSmallStyle.copy(fontWeight = FontWeight.SemiBold),
    bodyLargeEmphasized = BodyLargeStyle.copy(fontWeight = FontWeight.Medium),
    bodyMediumEmphasized = BodyMediumStyle.copy(fontWeight = FontWeight.Medium),
    bodySmallEmphasized = BodySmallStyle.copy(fontWeight = FontWeight.Medium),
    labelLargeEmphasized = LabelLargeStyle.copy(fontWeight = FontWeight.Bold),
    labelMediumEmphasized = LabelMediumStyle.copy(fontWeight = FontWeight.SemiBold),
    labelSmallEmphasized = LabelSmallStyle.copy(fontWeight = FontWeight.SemiBold)
)
