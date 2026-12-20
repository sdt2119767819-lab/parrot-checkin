package com.example.dakadaka.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

/** 每个任务可选的柔和主题色。 */
@Immutable
data class HabitColor(val soft: Color, val accent: Color)

@Immutable
data class DakaColors(
    val isDark: Boolean,
    val background: Color,
    val card: Color,
    val green: Color,
    val onGreen: Color,
    val greenDark: Color,
    val greenSoft: Color,
    val text: Color,
    val subText: Color,
    val faint: Color,
    val line: Color,
    val fieldBg: Color,
    val error: Color,
    val summaryStart: Color,
    val summaryEnd: Color,
    val summaryBorder: Color,
    val ringTrack: Color,
    val ringProgress: Color,
    val checkBorder: Color,
    // v0.8.2 番茄钟专属番茄红色板（不改变应用整体的松绿主色）
    val tomato: Color,
    val onTomato: Color,
    val tomatoDark: Color,
    val tomatoSoft: Color,
    val tomatoTrack: Color,
    // v0.9.8 四个一级页面专属强调色（与松绿 / 番茄红共同构成 6-Tab 色系）
    val blue: Color,
    val onBlue: Color,
    val blueDark: Color,
    val blueSoft: Color,
    val amber: Color,
    val onAmber: Color,
    val amberDark: Color,
    val amberSoft: Color,
    val purple: Color,
    val onPurple: Color,
    val purpleDark: Color,
    val purpleSoft: Color,
    val sky: Color,
    val onSky: Color,
    val skyDark: Color,
    val skySoft: Color,
    val habitPalette: List<HabitColor>
)

/**
 * 12 套低饱和主题色。前 4 套（松绿 / 雾蓝 / 暖沙 / 灰紫）保持历史顺序不变，
 * 保证老任务的颜色索引不会变；新增 8 套按「琥珀金 → 岩板灰」顺序追加。
 */
private val LightHabitPalette = listOf(
    HabitColor(Color(0xFFE7F0EA), Color(0xFF3E7C63)), // 0 松绿
    HabitColor(Color(0xFFE8EEF4), Color(0xFF5B7FA3)), // 1 雾蓝
    HabitColor(Color(0xFFF3ECE4), Color(0xFFB0835D)), // 2 暖沙
    HabitColor(Color(0xFFECEAF2), Color(0xFF7E7597)), // 3 灰紫
    HabitColor(Color(0xFFF5EDDD), Color(0xFFA87C22)), // 4 琥珀金（攒钱 / 金币）
    HabitColor(Color(0xFFF7E7E3), Color(0xFFB85C50)), // 5 珊瑚红
    HabitColor(Color(0xFFE2F0EC), Color(0xFF3C887B)), // 6 薄荷青
    HabitColor(Color(0xFFF5E8DF), Color(0xFFAF6A45)), // 7 赤陶橘
    HabitColor(Color(0xFFE5EAF3), Color(0xFF4A6795)), // 8 靛青蓝
    HabitColor(Color(0xFFEBEFDE), Color(0xFF6B7C3C)), // 9 橄榄绿
    HabitColor(Color(0xFFF6E9EF), Color(0xFFB05F86)), // 10 樱花粉
    HabitColor(Color(0xFFECEEEF), Color(0xFF5F6C76))  // 11 岩板灰
)

private val DarkHabitPalette = listOf(
    HabitColor(Color(0xFF22332B), Color(0xFF6FA88E)), // 0 松绿
    HabitColor(Color(0xFF222E3A), Color(0xFF7EA2C4)), // 1 雾蓝
    HabitColor(Color(0xFF342D27), Color(0xFFC79A74)), // 2 暖沙
    HabitColor(Color(0xFF2D2A36), Color(0xFF9F96B8)), // 3 灰紫
    HabitColor(Color(0xFF332C1C), Color(0xFFD9B25E)), // 4 琥珀金
    HabitColor(Color(0xFF352420), Color(0xFFE08C7E)), // 5 珊瑚红
    HabitColor(Color(0xFF1E302C), Color(0xFF6CBCAA)), // 6 薄荷青
    HabitColor(Color(0xFF332620), Color(0xFFD69570)), // 7 赤陶橘
    HabitColor(Color(0xFF202A3A), Color(0xFF869FCB)), // 8 靛青蓝
    HabitColor(Color(0xFF282E1D), Color(0xFFA8BB6E)), // 9 橄榄绿
    HabitColor(Color(0xFF33232B), Color(0xFFD894B2)), // 10 樱花粉
    HabitColor(Color(0xFF24292C), Color(0xFF9AABB6))  // 11 岩板灰
)

internal val LightDakaColors = DakaColors(
    isDark = false,
    background = Color(0xFFF3F4F1),
    card = Color(0xFFFFFFFF),
    green = Color(0xFF2E7D5B),
    onGreen = Color.White,
    greenDark = Color(0xFF245F47),
    greenSoft = Color(0xFFE9F1EC),
    text = Color(0xFF20211F),
    subText = Color(0xFF7C807A),
    faint = Color(0xFFB4B8B2),
    line = Color(0xFFE3E5E0),
    fieldBg = Color(0xFFECEDE9),
    error = Color(0xFFC65A4F),
    summaryStart = Color(0xFFF0F2EE),
    summaryEnd = Color(0xFFF3F4F1),
    summaryBorder = Color(0xFFE3E5E0),
    ringTrack = Color(0xFFE3E7E2),
    ringProgress = Color(0xFF2E7D5B),
    checkBorder = Color(0xFFC9CEC9),
    tomato = Color(0xFFC94E43),
    onTomato = Color.White,
    tomatoDark = Color(0xFF96372F),
    tomatoSoft = Color(0xFFF7E7E3),
    tomatoTrack = Color(0xFFF0DAD6),
    blue = Color(0xFF3563A8),
    onBlue = Color.White,
    blueDark = Color(0xFF264B82),
    blueSoft = Color(0xFFE6EDF8),
    amber = Color(0xFFB87D14),
    onAmber = Color.White,
    amberDark = Color(0xFF855809),
    amberSoft = Color(0xFFF7EFDB),
    purple = Color(0xFF6F5BA8),
    onPurple = Color.White,
    purpleDark = Color(0xFF524182),
    purpleSoft = Color(0xFFEFEBF8),
    sky = Color(0xFF4F9AC2),
    onSky = Color.White,
    skyDark = Color(0xFF317094),
    skySoft = Color(0xFFE6F4FA),
    habitPalette = LightHabitPalette
)

internal val DarkDakaColors = DakaColors(
    isDark = true,
    background = Color(0xFF0E100E),
    card = Color(0xFF171A16),
    green = Color(0xFF63B18D),
    onGreen = Color(0xFF08120D),
    greenDark = Color(0xFF8CC9AB),
    greenSoft = Color(0xFF1F2E27),
    text = Color(0xFFECEEE9),
    subText = Color(0xFF9A9F98),
    faint = Color(0xFF636962),
    line = Color(0xFF262B25),
    fieldBg = Color(0xFF1E221D),
    error = Color(0xFFE58479),
    summaryStart = Color(0xFF1B211C),
    summaryEnd = Color(0xFF141713),
    summaryBorder = Color(0xFF262B25),
    ringTrack = Color(0xFF2D3831),
    ringProgress = Color(0xFF63B18D),
    checkBorder = Color(0xFF444A44),
    tomato = Color(0xFFE07A6E),
    onTomato = Color(0xFF260C09),
    tomatoDark = Color(0xFFF0A59B),
    tomatoSoft = Color(0xFF362321),
    tomatoTrack = Color(0xFF3D2A28),
    blue = Color(0xFF6B9BE0),
    onBlue = Color(0xFF0A1629),
    blueDark = Color(0xFF9AC0F2),
    blueSoft = Color(0xFF1C293D),
    amber = Color(0xFFE3B44C),
    onAmber = Color(0xFF241905),
    amberDark = Color(0xFFF2CE7A),
    amberSoft = Color(0xFF332B1A),
    purple = Color(0xFF9F8BD9),
    onPurple = Color(0xFF171129),
    purpleDark = Color(0xFFC0B1EC),
    purpleSoft = Color(0xFF282238),
    sky = Color(0xFF84CBEF),
    onSky = Color(0xFF0A1D29),
    skyDark = Color(0xFFB0E0F7),
    skySoft = Color(0xFF1B2F3B),
    habitPalette = DarkHabitPalette
)

/** 瑞士数字排版：统一等宽数字（tabular numbers），避免数字跳动。 */
val DakaTabularNumbers = TextStyle(fontFeatureSettings = "tnum")

/** 大号展示数字：等宽数字 + 紧凑字距。 */
val DakaDisplayNumbers = TextStyle(
    fontFeatureSettings = "tnum",
    letterSpacing = (-0.8).sp
)

private val LocalDakaColors = staticCompositionLocalOf { LightDakaColors }

object DakaTheme {
    val colors: DakaColors
        @Composable
        @ReadOnlyComposable
        get() = LocalDakaColors.current

    @Composable
    operator fun invoke(
        darkTheme: Boolean = isSystemInDarkTheme(),
        content: @Composable () -> Unit
    ) {
        val colors = if (darkTheme) DarkDakaColors else LightDakaColors
        val colorScheme = remember(darkTheme) {
            if (darkTheme) {
                darkColorScheme(
                    primary = colors.green,
                    onPrimary = colors.onGreen,
                    primaryContainer = colors.greenSoft,
                    onPrimaryContainer = colors.greenDark,
                    secondary = colors.green,
                    onSecondary = colors.onGreen,
                    background = colors.background,
                    onBackground = colors.text,
                    surface = colors.card,
                    onSurface = colors.text,
                    surfaceVariant = colors.fieldBg,
                    onSurfaceVariant = colors.subText,
                    outline = colors.line,
                    outlineVariant = colors.line,
                    error = colors.error,
                    onError = Color.White
                )
            } else {
                lightColorScheme(
                    primary = colors.green,
                    onPrimary = colors.onGreen,
                    primaryContainer = colors.greenSoft,
                    onPrimaryContainer = colors.greenDark,
                    secondary = colors.green,
                    onSecondary = colors.onGreen,
                    background = colors.background,
                    onBackground = colors.text,
                    surface = colors.card,
                    onSurface = colors.text,
                    surfaceVariant = colors.fieldBg,
                    onSurfaceVariant = colors.subText,
                    outline = colors.line,
                    outlineVariant = colors.line,
                    error = colors.error,
                    onError = Color.White
                )
            }
        }
        CompositionLocalProvider(LocalDakaColors provides colors) {
            MaterialTheme(
                colorScheme = colorScheme,
                typography = Typography(),
                content = content
            )
        }
    }
}

// 供各个界面直接使用的语义色（随浅色 / 深色主题自动变化）
val DakaBg: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.background
val DakaCard: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.card
val DakaGreen: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.green
val DakaOnGreen: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.onGreen
val DakaGreenDark: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.greenDark
val DakaGreenSoft: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.greenSoft
val DakaText: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.text
val DakaSubText: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.subText
val DakaFaint: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.faint
val DakaLine: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.line
val DakaFieldBg: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.fieldBg
val DakaError: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.error
val DakaSummaryStart: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.summaryStart
val DakaSummaryEnd: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.summaryEnd
val DakaSummaryBorder: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.summaryBorder
val DakaRingTrack: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.ringTrack
val DakaRingProgress: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.ringProgress
val DakaCheckBorder: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.checkBorder
val DakaTomato: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.tomato
val DakaOnTomato: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.onTomato
val DakaTomatoDark: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.tomatoDark
val DakaTomatoSoft: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.tomatoSoft
val DakaTomatoTrack: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.tomatoTrack

// v0.9.8 四个一级页面专属语义色
val DakaBlue: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.blue
val DakaOnBlue: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.onBlue
val DakaBlueDark: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.blueDark
val DakaBlueSoft: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.blueSoft
val DakaAmber: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.amber
val DakaOnAmber: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.onAmber
val DakaAmberDark: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.amberDark
val DakaAmberSoft: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.amberSoft
val DakaPurple: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.purple
val DakaOnPurple: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.onPurple
val DakaPurpleDark: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.purpleDark
val DakaPurpleSoft: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.purpleSoft
val DakaSky: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.sky
val DakaOnSky: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.onSky
val DakaSkyDark: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.skyDark
val DakaSkySoft: Color
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.skySoft

val HabitPalette: List<HabitColor>
    @Composable @ReadOnlyComposable get() = LocalDakaColors.current.habitPalette

@Composable
@ReadOnlyComposable
fun habitColorAt(index: Int): HabitColor {
    val palette = LocalDakaColors.current.habitPalette
    val safeIndex = ((index % palette.size) + palette.size) % palette.size
    return palette[safeIndex]
}