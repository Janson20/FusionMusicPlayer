package com.fusionlab.fusionmusic.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * 品牌主色。界面所有强调色都从这组种子色生成完整的 Material 3 色板，
 * 不再只覆盖 primary / surface 这几个角色。
 */
val FusionPurple = Color(0xFF6C4DF6)

data class FusionAccentOption(
    val name: String,
    val hex: String,
    val color: Color
)

val FusionAccentOptions = listOf(
    FusionAccentOption("紫", "#6C4DF6", Color(0xFF6C4DF6)),
    FusionAccentOption("蓝", "#3B82F6", Color(0xFF3B82F6)),
    FusionAccentOption("青", "#0EA5A4", Color(0xFF0EA5A4)),
    FusionAccentOption("红", "#E5484D", Color(0xFFE5484D)),
    FusionAccentOption("橙", "#F59E0B", Color(0xFFF59E0B)),
    FusionAccentOption("粉", "#EC4899", Color(0xFFEC4899))
)

/**
 * 由 Material Color Utilities 的 Fidelity 方案离线生成，运行时没有额外依赖。
 * 每个数组的顺序与 [roleNames] 一致，取自 2021 Material 3 动态配色规范。
 */
private val roleNames = listOf(
    "primary", "onPrimary", "primaryContainer", "onPrimaryContainer", "inversePrimary",
    "secondary", "onSecondary", "secondaryContainer", "onSecondaryContainer",
    "tertiary", "onTertiary", "tertiaryContainer", "onTertiaryContainer",
    "background", "onBackground", "surface", "onSurface", "surfaceVariant", "onSurfaceVariant", "surfaceTint",
    "inverseSurface", "inverseOnSurface", "error", "onError", "errorContainer", "onErrorContainer",
    "outline", "outlineVariant", "scrim", "surfaceBright", "surfaceDim",
    "surfaceContainerLowest", "surfaceContainerLow", "surfaceContainer", "surfaceContainerHigh", "surfaceContainerHighest"
)

private class Palette(
    val light: LongArray,
    val dark: LongArray
) {
    init {
        require(light.size == roleNames.size && dark.size == roleNames.size)
    }

    fun at(darkTheme: Boolean, index: Int): Color = Color(if (darkTheme) dark[index] else light[index])
}

private val palettes: Map<Int, Palette> = mapOf(
    0xFF6C4DF6.toInt() to Palette(
        light = longArrayOf(0xFF532DDD, 0xFFFFFFFF, 0xFF6C4DF6, 0xFFF3EDFF, 0xFFC9BFFF, 0xFF5F549F, 0xFFFFFFFF, 0xFFB8ACFE, 0xFF483C86, 0xFF8A3E00, 0xFFFFFFFF, 0xFFB05100, 0xFFFFEBE2, 0xFFFDF8FF, 0xFF1C1A24, 0xFFFDF8FF, 0xFF1C1A24, 0xFFE5DFF5, 0xFF484555, 0xFF5D3BE7, 0xFF312F39, 0xFFF4EEFD, 0xFFBA1A1A, 0xFFFFFFFF, 0xFFFFDAD6, 0xFF93000A, 0xFF797587, 0xFFC9C4D8, 0xFF000000, 0xFFFDF8FF, 0xFFDDD8E6, 0xFFFFFFFF, 0xFFF7F1FF, 0xFFF1EBFA, 0xFFEBE6F4, 0xFFE5E0EE),
        dark = longArrayOf(0xFFC9BFFF, 0xFF2F009C, 0xFF6C4DF6, 0xFFF3EDFF, 0xFF5D3BE7, 0xFFC9BFFF, 0xFF30246E, 0xFF493E88, 0xFFBAAEFF, 0xFFFFB68C, 0xFF532200, 0xFFB05100, 0xFFFFEBE2, 0xFF14121C, 0xFFE5E0EE, 0xFF14121C, 0xFFE5E0EE, 0xFF484555, 0xFFC9C4D8, 0xFFC9BFFF, 0xFFE5E0EE, 0xFF312F39, 0xFFFFB4AB, 0xFF690005, 0xFF93000A, 0xFFFFDAD6, 0xFF938EA1, 0xFF484555, 0xFF000000, 0xFF3A3842, 0xFF14121C, 0xFF0E0D16, 0xFF1C1A24, 0xFF201E28, 0xFF2B2933, 0xFF35333E)
    ),
    0xFF3B82F6.toInt() to Palette(
        light = longArrayOf(0xFF0058BE, 0xFFFFFFFF, 0xFF2170E4, 0xFFFEFCFF, 0xFFADC6FF, 0xFF495E8A, 0xFFFFFFFF, 0xFFB6CCFF, 0xFF405682, 0xFF924700, 0xFFFFFFFF, 0xFFB75B00, 0xFFFFFBFF, 0xFFF9F9FF, 0xFF191B23, 0xFFF9F9FF, 0xFF191B23, 0xFFDEE2F2, 0xFF424754, 0xFF005AC2, 0xFF2E3038, 0xFFEFF0FA, 0xFFBA1A1A, 0xFFFFFFFF, 0xFFFFDAD6, 0xFF93000A, 0xFF727785, 0xFFC2C6D6, 0xFF000000, 0xFFF9F9FF, 0xFFD8D9E3, 0xFFFFFFFF, 0xFFF2F3FD, 0xFFECEDF7, 0xFFE6E7F2, 0xFFE1E2EC),
        dark = longArrayOf(0xFFADC6FF, 0xFF002E6A, 0xFF4D8EFF, 0xFF001C46, 0xFF005AC2, 0xFFB1C6F9, 0xFF182F59, 0xFF304671, 0xFF9FB5E7, 0xFFFFB786, 0xFF502400, 0xFFDF7412, 0xFF351600, 0xFF10131A, 0xFFE1E2EC, 0xFF10131A, 0xFFE1E2EC, 0xFF424754, 0xFFC2C6D6, 0xFFADC6FF, 0xFFE1E2EC, 0xFF2E3038, 0xFFFFB4AB, 0xFF690005, 0xFF93000A, 0xFFFFDAD6, 0xFF8C909F, 0xFF424754, 0xFF000000, 0xFF363941, 0xFF10131A, 0xFF0B0E15, 0xFF191B23, 0xFF1D2027, 0xFF272A31, 0xFF32353C)
    ),
    0xFF0EA5A4.toInt() to Palette(
        light = longArrayOf(0xFF006A69, 0xFFFFFFFF, 0xFF0EA5A4, 0xFF003333, 0xFF5ED9D7, 0xFF3C6564, 0xFFFFFFFF, 0xFFBFEBE9, 0xFF426B6B, 0xFF95491D, 0xFFFFFFFF, 0xFFD87D4D, 0xFF511E00, 0xFFF5FAF9, 0xFF171D1C, 0xFFF5FAF9, 0xFF171D1C, 0xFFD8E5E4, 0xFF3D4949, 0xFF006A69, 0xFF2C3231, 0xFFECF2F1, 0xFFBA1A1A, 0xFFFFFFFF, 0xFFFFDAD6, 0xFF93000A, 0xFF6D7A79, 0xFFBCC9C8, 0xFF000000, 0xFFF5FAF9, 0xFFD5DBDA, 0xFFFFFFFF, 0xFFEFF5F4, 0xFFE9EFEE, 0xFFE4E9E8, 0xFFDEE4E3),
        dark = longArrayOf(0xFF5ED9D7, 0xFF003736, 0xFF0EA5A4, 0xFF003333, 0xFF006A69, 0xFFA3CFCD, 0xFF073636, 0xFF234D4D, 0xFF92BDBC, 0xFFFFB692, 0xFF562000, 0xFFD87D4D, 0xFF511E00, 0xFF0F1414, 0xFFDEE4E3, 0xFF0F1414, 0xFFDEE4E3, 0xFF3D4949, 0xFFBCC9C8, 0xFF5ED9D7, 0xFFDEE4E3, 0xFF2C3231, 0xFFFFB4AB, 0xFF690005, 0xFF93000A, 0xFFFFDAD6, 0xFF869393, 0xFF3D4949, 0xFF000000, 0xFF343A3A, 0xFF0F1414, 0xFF090F0F, 0xFF171D1C, 0xFF1B2120, 0xFF252B2B, 0xFF303636)
    ),
    0xFFE5484D.toInt() to Palette(
        light = longArrayOf(0xFFB1212D, 0xFFFFFFFF, 0xFFD43C42, 0xFFFFFBFF, 0xFFFFB3B0, 0xFF984443, 0xFFFFFFFF, 0xFFFF9693, 0xFF782C2C, 0xFF006859, 0xFFFFFFFF, 0xFF008470, 0xFFF4FFFA, 0xFFFFF8F7, 0xFF261817, 0xFFFFF8F7, 0xFF261817, 0xFFFFDAD8, 0xFF5A403F, 0xFFB5242F, 0xFF3D2C2C, 0xFFFFEDEB, 0xFFBA1A1A, 0xFFFFFFFF, 0xFFFFDAD6, 0xFF93000A, 0xFF8E706E, 0xFFE2BEBC, 0xFF000000, 0xFFFFF8F7, 0xFFEFD4D2, 0xFFFFFFFF, 0xFFFFF0EF, 0xFFFFE9E7, 0xFFFDE2E0, 0xFFF7DCDB),
        dark = longArrayOf(0xFFFFB3B0, 0xFF68000F, 0xFFFB585B, 0xFF3A0005, 0xFFB5242F, 0xFFFFB3B0, 0xFF5D1719, 0xFF7D2F30, 0xFFFF9E9B, 0xFF6BD9C1, 0xFF00382E, 0xFF29A28C, 0xFF001C16, 0xFF1D100F, 0xFFF7DCDB, 0xFF1D100F, 0xFFF7DCDB, 0xFF5A403F, 0xFFE2BEBC, 0xFFFFB3B0, 0xFFF7DCDB, 0xFF3D2C2C, 0xFFFFB4AB, 0xFF690005, 0xFF93000A, 0xFFFFDAD6, 0xFFA98987, 0xFF5A403F, 0xFF000000, 0xFF463534, 0xFF1D100F, 0xFF170B0A, 0xFF261817, 0xFF2B1C1B, 0xFF362625, 0xFF413130)
    ),
    0xFFF59E0B.toInt() to Palette(
        light = longArrayOf(0xFF855300, 0xFFFFFFFF, 0xFFF59E0B, 0xFF613B00, 0xFFFFB95F, 0xFF7D5725, 0xFFFFFFFF, 0xFFFFCB8F, 0xFF795423, 0xFF00658B, 0xFFFFFFFF, 0xFF1ABDFF, 0xFF004966, 0xFFFFF8F4, 0xFF221A12, 0xFFFFF8F4, 0xFF221A12, 0xFFF5DFC8, 0xFF534434, 0xFF855300, 0xFF382F25, 0xFFFEEEDF, 0xFFBA1A1A, 0xFFFFFFFF, 0xFFFFDAD6, 0xFF93000A, 0xFF867461, 0xFFD8C3AD, 0xFF000000, 0xFFFFF8F4, 0xFFE7D7C9, 0xFFFFFFFF, 0xFFFFF1E5, 0xFFFBEBDD, 0xFFF5E6D7, 0xFFF0E0D1),
        dark = longArrayOf(0xFFFFC174, 0xFF472A00, 0xFFF59E0B, 0xFF613B00, 0xFF855300, 0xFFF0BD82, 0xFF472A00, 0xFF62400F, 0xFFDDAC72, 0xFF8FD5FF, 0xFF00344A, 0xFF1ABDFF, 0xFF004966, 0xFF19120A, 0xFFF0E0D1, 0xFF19120A, 0xFFF0E0D1, 0xFF534434, 0xFFD8C3AD, 0xFFFFB95F, 0xFFF0E0D1, 0xFF382F25, 0xFFFFB4AB, 0xFF690005, 0xFF93000A, 0xFFFFDAD6, 0xFFA08E7A, 0xFF534434, 0xFF000000, 0xFF41382E, 0xFF19120A, 0xFF140D06, 0xFF221A12, 0xFF261E15, 0xFF31281F, 0xFF3C3329)
    ),
    0xFFEC4899.toInt() to Palette(
        light = longArrayOf(0xFFB10E6B, 0xFFFFFFFF, 0xFFD23284, 0xFFFFFBFF, 0xFFFFB0CD, 0xFF964167, 0xFFFFFFFF, 0xFFFD96C0, 0xFF792A4F, 0xFF136B00, 0xFFFFFFFF, 0xFF1B8700, 0xFFF8FFEF, 0xFFFFF8F8, 0xFF25181D, 0xFFFFF8F8, 0xFF25181D, 0xFFFBDAE4, 0xFF574048, 0xFFB4136D, 0xFF3B2C31, 0xFFFFECF1, 0xFFBA1A1A, 0xFFFFFFFF, 0xFFFFDAD6, 0xFF93000A, 0xFF8B7079, 0xFFDEBEC8, 0xFF000000, 0xFFFFF8F8, 0xFFECD4DB, 0xFFFFFFFF, 0xFFFFF0F3, 0xFFFFE8EE, 0xFFFBE2E9, 0xFFF5DCE3),
        dark = longArrayOf(0xFFFFB0CD, 0xFF640039, 0xFFF751A1, 0xFF480028, 0xFFB4136D, 0xFFFFB0CD, 0xFF5C1238, 0xFF7C2C51, 0xFFFF99C2, 0xFF68E04B, 0xFF063900, 0xFF2DA710, 0xFF032800, 0xFF1C1014, 0xFFF5DCE3, 0xFF1C1014, 0xFFF5DCE3, 0xFF574048, 0xFFDEBEC8, 0xFFFFB0CD, 0xFFF5DCE3, 0xFF3B2C31, 0xFFFFB4AB, 0xFF690005, 0xFF93000A, 0xFFFFDAD6, 0xFFA68992, 0xFF574048, 0xFF000000, 0xFF45353A, 0xFF1C1014, 0xFF160B0F, 0xFF25181D, 0xFF291C21, 0xFF34262B, 0xFF403136)
    )
)

/**
 * Material 3 Expressive 的固定色调角色。它们不随明暗主题变化，
 * 由与 [palettes] 相同的 Material Color Utilities Fidelity 方案生成。
 * 顺序：primary / secondary / tertiary 各 4 个（Fixed、FixedDim、On、OnVariant）。
 */
private val fixedRolePalettes: Map<Int, LongArray> = mapOf(
    0xFF6C4DF6.toInt() to longArrayOf(
        0xFFE5DEFF, 0xFFC9BFFF, 0xFF1A0063, 0xFF4512D0,
        0xFFE5DEFF, 0xFFC9BFFF, 0xFF1B0859, 0xFF473C86,
        0xFFFFDBC9, 0xFFFFB68C, 0xFF321200, 0xFF753400
    ),
    0xFF3B82F6.toInt() to longArrayOf(
        0xFFD8E2FF, 0xFFADC6FF, 0xFF001A42, 0xFF004395,
        0xFFD8E2FF, 0xFFB1C6F9, 0xFF001A42, 0xFF304671,
        0xFFFFDCC6, 0xFFFFB786, 0xFF311400, 0xFF723600
    ),
    0xFF0EA5A4.toInt() to longArrayOf(
        0xFF7DF5F4, 0xFF5ED9D7, 0xFF002020, 0xFF00504F,
        0xFFBFEBE9, 0xFFA3CFCD, 0xFF002020, 0xFF234D4D,
        0xFFFFDBCB, 0xFFFFB692, 0xFF341100, 0xFF773206
    ),
    0xFFE5484D.toInt() to longArrayOf(
        0xFFFFDAD8, 0xFFFFB3B0, 0xFF410006, 0xFF92011A,
        0xFFFFDAD8, 0xFFFFB3B0, 0xFF3F0207, 0xFF7A2D2E,
        0xFF88F6DD, 0xFF6BD9C1, 0xFF00201A, 0xFF005144
    ),
    0xFFF59E0B.toInt() to longArrayOf(
        0xFFFFDDB8, 0xFFFFB95F, 0xFF2A1700, 0xFF653E00,
        0xFFFFDDB8, 0xFFF0BD82, 0xFF2A1700, 0xFF62400F,
        0xFFC5E7FF, 0xFF7FD0FF, 0xFF001E2D, 0xFF004C6A
    ),
    0xFFEC4899.toInt() to longArrayOf(
        0xFFFFD9E4, 0xFFFFB0CD, 0xFF3E0022, 0xFF8C0053,
        0xFFFFD9E4, 0xFFFFB0CD, 0xFF3E0022, 0xFF792A4F,
        0xFF84FD64, 0xFF68E04B, 0xFF022100, 0xFF0D5300
    )
)

fun parseAccent(hex: String): Color {
    return try {
        val clean = hex.trim().removePrefix("#")
        val value = when (clean.length) {
            6 -> 0xFF000000L or clean.toLong(16)
            8 -> clean.toLong(16)
            else -> return FusionPurple
        }
        Color(value)
    } catch (_: Exception) {
        FusionPurple
    }
}

private fun paletteFor(accent: Color): Palette {
    val argb = accent.toArgb() or 0xFF000000.toInt()
    return palettes[argb] ?: palettes.getValue(FusionPurple.toArgb() or 0xFF000000.toInt())
}

internal fun fusionColorScheme(accent: Color, darkTheme: Boolean): ColorScheme {
    val palette = paletteFor(accent)
    fun color(index: Int): Color = palette.at(darkTheme, index)
    val fixedRoles = fixedRolePalettes[accent.toArgb() or 0xFF000000.toInt()]
        ?: fixedRolePalettes.getValue(FusionPurple.toArgb() or 0xFF000000.toInt())
    fun fixed(index: Int): Color = Color(fixedRoles[index])
    return if (darkTheme) {
        darkColorScheme(
            primary = color(0),
            onPrimary = color(1),
            primaryContainer = color(2),
            onPrimaryContainer = color(3),
            inversePrimary = color(4),
            secondary = color(5),
            onSecondary = color(6),
            secondaryContainer = color(7),
            onSecondaryContainer = color(8),
            tertiary = color(9),
            onTertiary = color(10),
            tertiaryContainer = color(11),
            onTertiaryContainer = color(12),
            background = color(13),
            onBackground = color(14),
            surface = color(15),
            onSurface = color(16),
            surfaceVariant = color(17),
            onSurfaceVariant = color(18),
            surfaceTint = color(19),
            inverseSurface = color(20),
            inverseOnSurface = color(21),
            error = color(22),
            onError = color(23),
            errorContainer = color(24),
            onErrorContainer = color(25),
            outline = color(26),
            outlineVariant = color(27),
            scrim = color(28),
            surfaceBright = color(29),
            surfaceDim = color(30),
            surfaceContainerLowest = color(31),
            surfaceContainerLow = color(32),
            surfaceContainer = color(33),
            surfaceContainerHigh = color(34),
            surfaceContainerHighest = color(35),
            primaryFixed = fixed(0),
            primaryFixedDim = fixed(1),
            onPrimaryFixed = fixed(2),
            onPrimaryFixedVariant = fixed(3),
            secondaryFixed = fixed(4),
            secondaryFixedDim = fixed(5),
            onSecondaryFixed = fixed(6),
            onSecondaryFixedVariant = fixed(7),
            tertiaryFixed = fixed(8),
            tertiaryFixedDim = fixed(9),
            onTertiaryFixed = fixed(10),
            onTertiaryFixedVariant = fixed(11)
        )
    } else {
        lightColorScheme(
            primary = color(0),
            onPrimary = color(1),
            primaryContainer = color(2),
            onPrimaryContainer = color(3),
            inversePrimary = color(4),
            secondary = color(5),
            onSecondary = color(6),
            secondaryContainer = color(7),
            onSecondaryContainer = color(8),
            tertiary = color(9),
            onTertiary = color(10),
            tertiaryContainer = color(11),
            onTertiaryContainer = color(12),
            background = color(13),
            onBackground = color(14),
            surface = color(15),
            onSurface = color(16),
            surfaceVariant = color(17),
            onSurfaceVariant = color(18),
            surfaceTint = color(19),
            inverseSurface = color(20),
            inverseOnSurface = color(21),
            error = color(22),
            onError = color(23),
            errorContainer = color(24),
            onErrorContainer = color(25),
            outline = color(26),
            outlineVariant = color(27),
            scrim = color(28),
            surfaceBright = color(29),
            surfaceDim = color(30),
            surfaceContainerLowest = color(31),
            surfaceContainerLow = color(32),
            surfaceContainer = color(33),
            surfaceContainerHigh = color(34),
            surfaceContainerHighest = color(35),
            primaryFixed = fixed(0),
            primaryFixedDim = fixed(1),
            onPrimaryFixed = fixed(2),
            onPrimaryFixedVariant = fixed(3),
            secondaryFixed = fixed(4),
            secondaryFixedDim = fixed(5),
            onSecondaryFixed = fixed(6),
            onSecondaryFixedVariant = fixed(7),
            tertiaryFixed = fixed(8),
            tertiaryFixedDim = fixed(9),
            onTertiaryFixed = fixed(10),
            onTertiaryFixedVariant = fixed(11)
        )
    }
}
