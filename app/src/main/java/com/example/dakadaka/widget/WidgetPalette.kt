package com.example.dakadaka.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.toArgb
import com.example.dakadaka.ui.theme.HabitColor

/**
 * 小组件离屏绘制与 RemoteViews 文字着色用的调色板（纯 Android 颜色 int）。
 * 数值与 ui/theme/Theme.kt 中 12 套 HabitPalette 的浅色 / 深色 accent、soft 保持一致。
 */
object WidgetPalette {

    private val lightAccents = intArrayOf(
        0xFF3E7C63.toInt(), // 0 松绿
        0xFF5B7FA3.toInt(), // 1 雾蓝
        0xFFB0835D.toInt(), // 2 暖沙
        0xFF7E7597.toInt(), // 3 灰紫
        0xFFA87C22.toInt(), // 4 琥珀金
        0xFFB85C50.toInt(), // 5 珊瑚红
        0xFF3C887B.toInt(), // 6 薄荷青
        0xFFAF6A45.toInt(), // 7 赤陶橘
        0xFF4A6795.toInt(), // 8 靛青蓝
        0xFF6B7C3C.toInt(), // 9 橄榄绿
        0xFFB05F86.toInt(), // 10 樱花粉
        0xFF5F6C76.toInt()  // 11 岩板灰
    )

    private val darkAccents = intArrayOf(
        0xFF6FA88E.toInt(),
        0xFF7EA2C4.toInt(),
        0xFFC79A74.toInt(),
        0xFF9F96B8.toInt(),
        0xFFD9B25E.toInt(),
        0xFFE08C7E.toInt(),
        0xFF6CBCAA.toInt(),
        0xFFD69570.toInt(),
        0xFF869FCB.toInt(),
        0xFFA8BB6E.toInt(),
        0xFFD894B2.toInt(),
        0xFF9AABB6.toInt()
    )

    private val lightSoft = intArrayOf(
        0xFFE7F0EA.toInt(), 0xFFE8EEF4.toInt(), 0xFFF3ECE4.toInt(), 0xFFECEAF2.toInt(),
        0xFFF5EDDD.toInt(), 0xFFF7E7E3.toInt(), 0xFFE2F0EC.toInt(), 0xFFF5E8DF.toInt(),
        0xFFE5EAF3.toInt(), 0xFFEBEFDE.toInt(), 0xFFF6E9EF.toInt(), 0xFFECEEEF.toInt()
    )

    private val darkSoft = intArrayOf(
        0xFF22332B.toInt(), 0xFF222E3A.toInt(), 0xFF342D27.toInt(), 0xFF2D2A36.toInt(),
        0xFF332C1C.toInt(), 0xFF352420.toInt(), 0xFF1E302C.toInt(), 0xFF332620.toInt(),
        0xFF202A3A.toInt(), 0xFF282E1D.toInt(), 0xFF33232B.toInt(), 0xFF24292C.toInt()
    )

    fun isNight(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    private fun safeIndex(index: Int, size: Int): Int = ((index % size) + size) % size

    fun accent(colorIndex: Int, dark: Boolean): Int {
        val list = if (dark) darkAccents else lightAccents
        return list[safeIndex(colorIndex, list.size)]
    }

    fun soft(colorIndex: Int, dark: Boolean): Int {
        val list = if (dark) darkSoft else lightSoft
        return list[safeIndex(colorIndex, list.size)]
    }

    // 卡片 / 文字 / 线条（与 Theme.kt 的浅色、深色表面对应）
    const val LIGHT_BG = 0xFFF3F4F1.toInt()
    const val LIGHT_CARD = 0xFFFFFFFF.toInt()
    const val LIGHT_TEXT = 0xFF20211F.toInt()
    const val LIGHT_SUB = 0xFF7C807A.toInt()
    const val LIGHT_LINE = 0xFFE3E5E0.toInt()

    const val DARK_BG = 0xFF0E100E.toInt()
    const val DARK_CARD = 0xFF171A16.toInt()
    const val DARK_TEXT = 0xFFECEEE9.toInt()
    const val DARK_SUB = 0xFF9A9F98.toInt()
    const val DARK_LINE = 0xFF262B25.toInt()

    fun card(dark: Boolean): Int = if (dark) DARK_CARD else LIGHT_CARD
    fun bg(dark: Boolean): Int = if (dark) DARK_BG else LIGHT_BG
    fun text(dark: Boolean): Int = if (dark) DARK_TEXT else LIGHT_TEXT
    fun sub(dark: Boolean): Int = if (dark) DARK_SUB else LIGHT_SUB
    fun line(dark: Boolean): Int = if (dark) DARK_LINE else LIGHT_LINE

    /** 把 Compose 的 HabitColor 转成 ARGB int（给离屏 Canvas 绘制使用，避免依赖 Compose 运行时）。 */
    fun habitAccentInt(color: HabitColor): Int = color.accent.toArgb()

    /** 给颜色叠加指定透明度（0..255）。 */
    fun withAlpha(color: Int, alpha: Int): Int =
        (color and 0x00FFFFFF) or ((alpha and 0xFF) shl 24)
}