package com.example.dakadaka.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.example.dakadaka.R
import com.example.dakadaka.data.TaskIconCatalog

/** 预设线条图标 -> VectorDrawable 资源映射（界面与桌面小组件共用唯一真相源）。 */
object TaskIconResources {

    /** 24 个预设 ID 对应的矢量资源；未知或老 Emoji 返回 null。 */
    @DrawableRes
    fun drawableResOf(icon: String?): Int? = when (TaskIconCatalog.defOf(icon)?.key) {
        "money_bag" -> R.drawable.ic_habit_money_bag
        "coin" -> R.drawable.ic_habit_coin
        "banknote" -> R.drawable.ic_habit_banknote
        "trend_up" -> R.drawable.ic_habit_trend_up
        "book" -> R.drawable.ic_habit_book
        "pen" -> R.drawable.ic_habit_pen
        "run" -> R.drawable.ic_habit_run
        "dumbbell" -> R.drawable.ic_habit_dumbbell
        "lotus" -> R.drawable.ic_habit_lotus
        "droplet" -> R.drawable.ic_habit_droplet
        "bowl" -> R.drawable.ic_habit_bowl
        "moon" -> R.drawable.ic_habit_moon
        "laptop" -> R.drawable.ic_habit_laptop
        "target" -> R.drawable.ic_habit_target
        "palette" -> R.drawable.ic_habit_palette
        "broom" -> R.drawable.ic_habit_broom
        "apple" -> R.drawable.ic_habit_apple
        "cup" -> R.drawable.ic_habit_cup
        "pill" -> R.drawable.ic_habit_pill
        "music" -> R.drawable.ic_habit_music
        "camera" -> R.drawable.ic_habit_camera
        "sprout" -> R.drawable.ic_habit_sprout
        "bed" -> R.drawable.ic_habit_bed
        "brain" -> R.drawable.ic_habit_brain
        else -> null
    }

    /** 展示用兜底：畸形 `"icon:xxx"` 一律回退默认小芽，绝不把前缀渲染成文字。 */
    @DrawableRes
    fun resolvedDrawableResOf(icon: String?): Int? =
        drawableResOf(icon) ?: if (TaskIconCatalog.looksLikePreset(icon)) {
            drawableResOf(TaskIconCatalog.DEFAULT_ICON)
        } else {
            null
        }
}

/**
 * 全站统一的任务图标组件：
 * - 新版预设 `"icon:<key>"` → 手绘线条 VectorDrawable，按任务色板着色；
 * - 老版本 Emoji / 自定义 Emoji → 原样文字渲染，零破坏兼容老任务。
 */
@Composable
fun TaskGlyph(
    icon: String,
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val resId = TaskIconResources.resolvedDrawableResOf(icon)
    if (resId != null) {
        Icon(
            painter = painterResource(resId),
            contentDescription = TaskIconCatalog.accessibilityLabel(icon),
            tint = tint,
            modifier = modifier.size(size)
        )
    } else {
        Text(
            text = icon,
            color = tint,
            fontSize = size.value.sp,
            maxLines = 1,
            modifier = modifier
        )
    }
}