package com.example.dakadaka.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dakadaka.ui.theme.DakaCard
import com.example.dakadaka.ui.theme.DakaCheckBorder
import com.example.dakadaka.ui.theme.DakaLine
import com.example.dakadaka.ui.theme.DakaSubText
import com.example.dakadaka.ui.theme.DakaText

/** 当前页面被悬浮胶囊底栏占用的底部高度；一级 Tab 页列表在 contentPadding 中加上它，避免最后一条被遮挡。 */
val LocalBottomDockInset = compositionLocalOf { 0.dp }

/** v0.9.4 极简模式全局开关：开启后各页面隐藏副标题、注释与辅助说明，只保留核心标题、图标与必要数据。 */
val LocalMinimalMode = compositionLocalOf { false }

/**
 * v0.8.0 五个一级页面左上角大标题的统一位置基准：
 * 文字左边距 20dp（与首页列表左边缘对齐），文字顶端距状态栏下沿 18dp。
 * 其余四页根状态 Row 用 start = RootTitleStartPadding、top = RootTitleRowTopPadding，
 * 叠加 SummonTitle 默认的 8dp 字内上留白后与首页（14dp 列表上边距 + 4dp 字内留白）完全齐平。
 */
val RootTitleStartPadding: Dp = 20.dp
val RootTitleRowTopPadding: Dp = 10.dp

/**
 * 通用微边框卡片（Things 3 / Linear 风格 Bento 卡片）：
 * 18dp 圆角、纯卡片底色、0.7dp 发丝描边、0dp 阴影（绝不使用脏灰 elevation）。
 */
@Composable
fun DakaSurfaceCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    borderWidth: Dp = 0.7.dp,
    borderColor: Color = DakaLine.copy(alpha = 0.85f),
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val base = modifier
        .clip(shape)
        .background(DakaCard)
        .border(BorderStroke(borderWidth, borderColor), shape)
    Box(
        modifier = if (onClick != null) base.clickable(onClick = onClick) else base,
        content = content
    )
}

/**
 * 任务行的圆形打卡按钮：视觉上是轻量小圆圈，外层保留 48dp 触控区域。
 * 每日目标大于 1 时：未达标用圆环进度 + 「当前/目标」小字；达标后平滑切换为实心主题色 + 白色对勾；
 * skipped = true（今日已请假）时绘制主题色空心外环 + 中心一枚精致短横线，与未打卡灰圈、已打卡实心对勾清晰区分。
 */
@Composable
fun CheckCircleButton(
    checked: Boolean,
    accent: Color,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    currentCount: Int = if (checked) 1 else 0,
    targetCount: Int = 1,
    skipped: Boolean = false
) {
    val multiTarget = targetCount > 1
    val safeTarget = targetCount.coerceAtLeast(1)
    val safeCurrent = currentCount.coerceIn(0, safeTarget)
    val showSkipped = skipped && !checked
    val uncheckedBorder = DakaCheckBorder
    val bg by animateColorAsState(
        targetValue = if (checked) accent else Color.Transparent,
        label = "check_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            checked -> accent
            showSkipped -> accent
            else -> uncheckedBorder
        },
        label = "check_border"
    )
    val iconAlpha by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        label = "check_alpha"
    )
    // 打卡完成点亮对勾：克制润泽的弹簧回弹手感
    val iconScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.55f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "check_scale"
    )
    val ringAlpha by animateFloatAsState(
        targetValue = if (checked || showSkipped) 0f else 1f,
        label = "check_ring_alpha"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (checked || showSkipped) 0f else 1f,
        label = "check_text_alpha"
    )
    val skipAlpha by animateFloatAsState(
        targetValue = if (showSkipped) 1f else 0f,
        label = "check_skip_alpha"
    )
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else (safeCurrent.toFloat() / safeTarget.toFloat()).coerceIn(0f, 1f),
        label = "check_progress"
    )

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() }),
        contentAlignment = Alignment.Center
    ) {
        val innerSize: Dp = if (multiTarget) 32.dp else 26.dp
        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(CircleShape)
                .background(bg)
                .then(
                    if (multiTarget && !showSkipped) {
                        Modifier
                    } else {
                        Modifier.border(width = 1.8.dp, color = borderColor, shape = CircleShape)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (multiTarget) {
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = ringAlpha }
                ) {
                    val stroke = 2.dp.toPx()
                    val radius = (size.minDimension - stroke) / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(
                        color = uncheckedBorder,
                        radius = radius,
                        center = center,
                        style = Stroke(width = stroke)
                    )
                    if (progress > 0f) {
                        drawArc(
                            color = accent,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            topLeft = Offset(center.x - radius, center.y - radius),
                            size = Size(radius * 2f, radius * 2f),
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                }
                Text(
                    text = "$safeCurrent/$safeTarget",
                    color = if (safeCurrent > 0) accent else DakaSubText,
                    fontSize = if (safeTarget >= 10) 8.sp else 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.graphicsLayer { alpha = textAlpha }
                )
            }
            // 请假：中心一枚精致短横线
            Canvas(
                modifier = Modifier
                    .size(if (multiTarget) 15.dp else 14.dp)
                    .graphicsLayer { alpha = skipAlpha }
            ) {
                drawLine(
                    color = accent,
                    start = Offset(size.width * 0.22f, size.height * 0.5f),
                    end = Offset(size.width * 0.78f, size.height * 0.5f),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            Canvas(
                modifier = Modifier
                    .size(if (multiTarget) 15.dp else 14.dp)
                    .graphicsLayer {
                        alpha = iconAlpha
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            ) {
                val path = Path().apply {
                    moveTo(size.width * 0.14f, size.height * 0.53f)
                    lineTo(size.width * 0.41f, size.height * 0.78f)
                    lineTo(size.width * 0.87f, size.height * 0.25f)
                }
                drawPath(
                    path = path,
                    color = Color.White,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

/** 手绘加号图标，避免额外引入图标库。 */
@Composable
fun PlusIcon(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    strokeWidth: Dp = 2.2.dp
) {
    Canvas(modifier = modifier) {
        val stroke = strokeWidth.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.5f, size.height * 0.16f),
            end = Offset(size.width * 0.5f, size.height * 0.84f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.16f, size.height * 0.5f),
            end = Offset(size.width * 0.84f, size.height * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

/** 手绘返回箭头。 */
@Composable
fun BackArrowIcon(
    modifier: Modifier = Modifier,
    color: Color = DakaText,
    strokeWidth: Dp = 2.2.dp
) {
    Canvas(modifier = modifier) {
        val stroke = strokeWidth.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.84f, size.height * 0.5f),
            end = Offset(size.width * 0.18f, size.height * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        val path = Path().apply {
            moveTo(size.width * 0.44f, size.height * 0.20f)
            lineTo(size.width * 0.15f, size.height * 0.5f)
            lineTo(size.width * 0.44f, size.height * 0.80f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/** 手绘时钟图标，用于倒计时 / 倒数日入口。 */
@Composable
fun CountdownIcon(
    modifier: Modifier = Modifier,
    color: Color = DakaText,
    strokeWidth: Dp = 1.8.dp
) {
    Canvas(modifier = modifier) {
        val stroke = strokeWidth.toPx()
        val radius = size.minDimension * 0.36f
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        drawCircle(color = color, radius = radius, center = center, style = Stroke(width = stroke))
        drawLine(
            color = color,
            start = center,
            end = Offset(center.x, center.y - radius * 0.56f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = center,
            end = Offset(center.x + radius * 0.42f, center.y + radius * 0.30f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

/** 手绘番茄图标，用于首页右上角番茄钟入口。 */
@Composable
fun PomodoroIcon(
    modifier: Modifier = Modifier,
    color: Color = DakaText,
    strokeWidth: Dp = 1.8.dp
) {
    Canvas(modifier = modifier) {
        val stroke = strokeWidth.toPx()
        val w = size.width
        val h = size.height
        drawOval(
            color = color,
            topLeft = Offset(w * 0.18f, h * 0.33f),
            size = Size(w * 0.64f, h * 0.53f),
            style = Stroke(width = stroke)
        )
        drawLine(
            color = color,
            start = Offset(w * 0.50f, h * 0.14f),
            end = Offset(w * 0.50f, h * 0.33f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        val leaf = Path().apply {
            moveTo(w * 0.32f, h * 0.34f)
            lineTo(w * 0.50f, h * 0.25f)
            lineTo(w * 0.68f, h * 0.34f)
        }
        drawPath(
            path = leaf,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/** 手绘滑杆设置图标，替代表情符号，保持界面线条统一。 */
@Composable
fun SettingsIcon(
    modifier: Modifier = Modifier,
    color: Color = DakaText,
    strokeWidth: Dp = 1.8.dp
) {
    Canvas(modifier = modifier) {
        val stroke = strokeWidth.toPx()
        val knobRadius = size.minDimension * 0.10f
        val rows = listOf(
            0.24f to 0.36f,
            0.50f to 0.64f,
            0.76f to 0.44f
        )
        rows.forEach { (yFraction, knobFraction) ->
            val y = size.height * yFraction
            drawLine(
                color = color,
                start = Offset(size.width * 0.12f, y),
                end = Offset(size.width * 0.88f, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = color,
                radius = knobRadius,
                center = Offset(size.width * knobFraction, y)
            )
        }
    }
}

/** 手绘左右箭头，用于日历月份切换与排序。 */
@Composable
fun ChevronIcon(
    pointLeft: Boolean,
    modifier: Modifier = Modifier,
    color: Color = DakaText,
    strokeWidth: Dp = 2.dp
) {
    Canvas(modifier = modifier) {
        val path = Path().apply {
            if (pointLeft) {
                moveTo(size.width * 0.62f, size.height * 0.20f)
                lineTo(size.width * 0.32f, size.height * 0.50f)
                lineTo(size.width * 0.62f, size.height * 0.80f)
            } else {
                moveTo(size.width * 0.38f, size.height * 0.20f)
                lineTo(size.width * 0.68f, size.height * 0.50f)
                lineTo(size.width * 0.38f, size.height * 0.80f)
            }
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = strokeWidth.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

/** 悬浮胶囊底栏「今天」图标：线性日历 + 对勾，与其它 1.8dp 线性图标风格统一。 */
@Composable
fun TodayTabIcon(
    modifier: Modifier = Modifier,
    color: Color = DakaText,
    strokeWidth: Dp = 1.8.dp
) {
    Canvas(modifier = modifier) {
        val stroke = strokeWidth.toPx()
        val w = size.width
        val h = size.height
        val left = w * 0.16f
        val top = h * 0.22f
        val right = w * 0.84f
        val bottom = h * 0.86f
        val radius = w * 0.12f
        // 日历外框
        val frame = Path().apply {
            moveTo(left + radius, top)
            lineTo(right - radius, top)
            quadraticTo(right, top, right, top + radius)
            lineTo(right, bottom - radius)
            quadraticTo(right, bottom, right - radius, bottom)
            lineTo(left + radius, bottom)
            quadraticTo(left, bottom, left, bottom - radius)
            lineTo(left, top + radius)
            quadraticTo(left, top, left + radius, top)
        }
        drawPath(frame, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // 顶部装订环
        drawLine(color, Offset(w * 0.34f, h * 0.12f), Offset(w * 0.34f, h * 0.28f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.66f, h * 0.12f), Offset(w * 0.66f, h * 0.28f), stroke, StrokeCap.Round)
        // 内部对勾
        val check = Path().apply {
            moveTo(w * 0.34f, h * 0.58f)
            lineTo(w * 0.46f, h * 0.70f)
            lineTo(w * 0.68f, h * 0.46f)
        }
        drawPath(check, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** v0.9.1 悬浮胶囊底栏「日程」图标：极简竖向时间轴 + 三条刻度列表，与其余 1.8dp 线条图标统一。 */
@Composable
fun ScheduleTabIcon(
    modifier: Modifier = Modifier,
    color: Color = DakaText,
    strokeWidth: Dp = 1.8.dp
) {
    Canvas(modifier = modifier) {
        val stroke = strokeWidth.toPx()
        val w = size.width
        val h = size.height
        // 左侧竖向时间轴
        drawLine(
            color = color,
            start = Offset(w * 0.28f, h * 0.16f),
            end = Offset(w * 0.28f, h * 0.84f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        // 三枚时间节点 + 右侧刻度线
        val rows = listOf(0.26f, 0.50f, 0.74f)
        rows.forEach { fraction ->
            val y = h * fraction
            drawCircle(
                color = color,
                radius = w * 0.072f,
                center = Offset(w * 0.28f, y)
            )
            drawLine(
                color = color,
                start = Offset(w * 0.48f, y),
                end = Offset(w * 0.84f, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

/** 悬浮胶囊底栏「回顾」图标：线性柱状统计图。 */
@Composable
fun StatsTabIcon(
    modifier: Modifier = Modifier,
    color: Color = DakaText,
    strokeWidth: Dp = 1.8.dp
) {
    Canvas(modifier = modifier) {
        val stroke = strokeWidth.toPx()
        val w = size.width
        val h = size.height
        val cap = StrokeCap.Round
        // 三根圆头竖柱
        drawLine(color, Offset(w * 0.26f, h * 0.56f), Offset(w * 0.26f, h * 0.84f), stroke * 1.5f, cap)
        drawLine(color, Offset(w * 0.50f, h * 0.30f), Offset(w * 0.50f, h * 0.84f), stroke * 1.5f, cap)
        drawLine(color, Offset(w * 0.74f, h * 0.46f), Offset(w * 0.74f, h * 0.84f), stroke * 1.5f, cap)
        // 底线
        drawLine(color, Offset(w * 0.14f, h * 0.86f), Offset(w * 0.86f, h * 0.86f), stroke, cap)
    }
}

/** 底部导航触发圆钮图标：2×2 Bento 圆角小方格线性网格，与其它 1.8dp 线性图标风格统一。 */
@Composable
fun DockMenuIcon(
    modifier: Modifier = Modifier,
    color: Color = DakaText,
    strokeWidth: Dp = 1.8.dp
) {
    Canvas(modifier = modifier) {
        val stroke = strokeWidth.toPx()
        val w = size.width
        val h = size.height
        val left = w * 0.14f
        val top = h * 0.14f
        val right = w * 0.86f
        val bottom = h * 0.86f
        val gap = w * 0.12f
        val cellW = (right - left - gap) / 2f
        val cellH = (bottom - top - gap) / 2f
        val radius = minOf(cellW, cellH) * 0.30f
        val style = Stroke(width = stroke, join = StrokeJoin.Round)
        for (row in 0..1) {
            for (col in 0..1) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(
                        left + col * (cellW + gap),
                        top + row * (cellH + gap)
                    ),
                    size = Size(cellW, cellH),
                    cornerRadius = CornerRadius(radius, radius),
                    style = style
                )
            }
        }
    }
}

/**
 * 底部导航召唤圆钮的「黑白小鹦鹉头」图标（v0.8.2 简化可爱版）：
 * 侧面朝右的胖圆脑袋 + 一撮向后卷的软呆毛 + 标志性的大弯钩喙 + 大眼睛；
 * 喙和脸之间留一条细白缝，小尺寸下也能一眼认出是鹦鹉而不是普通小鸟。
 */
@Composable
fun ParrotHeadIcon(
    modifier: Modifier = Modifier,
    color: Color = DakaText,
    eyeColor: Color = DakaCard
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = size.minDimension * 0.065f
        val stroke = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        // 头顶一撮向后卷的软呆毛：一笔圆润的小卷
        val crest = Path().apply {
            moveTo(w * 0.34f, h * 0.30f)
            cubicTo(w * 0.20f, h * 0.26f, w * 0.18f, h * 0.12f, w * 0.31f, h * 0.09f)
            cubicTo(w * 0.39f, h * 0.08f, w * 0.43f, h * 0.14f, w * 0.39f, h * 0.19f)
            cubicTo(w * 0.36f, h * 0.23f, w * 0.35f, h * 0.26f, w * 0.37f, h * 0.29f)
        }
        drawPath(crest, color = color, style = stroke)
        // 胖圆脑袋的干净描边（白底留空，黑白线条更清爽）
        drawOval(
            color = color,
            topLeft = Offset(w * 0.13f, h * 0.27f),
            size = Size(w * 0.60f, h * 0.60f),
            style = stroke
        )
        // 实心的小弯钩喙：向右伸出、向下钩回，是鹦鹉最醒目的标记
        val beak = Path().apply {
            moveTo(w * 0.68f, h * 0.41f)
            cubicTo(w * 0.86f, h * 0.34f, w * 0.97f, h * 0.45f, w * 0.93f, h * 0.59f)
            cubicTo(w * 0.90f, h * 0.69f, w * 0.83f, h * 0.74f, w * 0.76f, h * 0.71f)
            cubicTo(w * 0.83f, h * 0.65f, w * 0.82f, h * 0.56f, w * 0.74f, h * 0.53f)
            cubicTo(w * 0.71f, h * 0.50f, w * 0.69f, h * 0.46f, w * 0.68f, h * 0.41f)
            close()
        }
        drawPath(beak, color = color)
        // 圆眼睛 + 一点高光
        drawCircle(
            color = color,
            radius = w * 0.065f,
            center = Offset(w * 0.44f, h * 0.49f)
        )
        drawCircle(
            color = eyeColor,
            radius = w * 0.022f,
            center = Offset(w * 0.425f, h * 0.472f)
        )
    }
}

/**
 * v0.8.2 临时待办固定图标：侧身朝右的圆滚滚小鹦鹉线条。
 * 简化成胖乎乎的头身一体轮廓、一撮卷呆毛、标志性弯钩喙、大圆眼、一笔小翅膀和两只小脚丫；
 * 去掉长尾羽与多层羽毛细节，保留鹦鹉最醒目的弯喙，小尺寸下也简单软萌。
 */
@Composable
fun TempTodoIcon(
    modifier: Modifier = Modifier,
    color: Color = DakaText.copy(alpha = 0.82f)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = size.minDimension * 0.074f
        val stroke = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        // 头身一体的胖蛋轮廓：侧面朝右，留出额头和胸口
        val body = Path().apply {
            moveTo(w * 0.57f, h * 0.22f)
            cubicTo(w * 0.70f, h * 0.22f, w * 0.78f, h * 0.32f, w * 0.76f, h * 0.45f)
            cubicTo(w * 0.75f, h * 0.50f, w * 0.75f, h * 0.53f, w * 0.74f, h * 0.55f)
            cubicTo(w * 0.76f, h * 0.66f, w * 0.68f, h * 0.81f, w * 0.53f, h * 0.83f)
            cubicTo(w * 0.41f, h * 0.85f, w * 0.28f, h * 0.77f, w * 0.25f, h * 0.64f)
            cubicTo(w * 0.22f, h * 0.51f, w * 0.27f, h * 0.34f, w * 0.40f, h * 0.26f)
            cubicTo(w * 0.45f, h * 0.23f, w * 0.51f, h * 0.22f, w * 0.57f, h * 0.22f)
            close()
        }
        drawPath(body, color = color, style = stroke)

        // 头顶一撮卷卷呆毛
        val tuft = Path().apply {
            moveTo(w * 0.48f, h * 0.23f)
            cubicTo(w * 0.42f, h * 0.13f, w * 0.50f, h * 0.06f, w * 0.58f, h * 0.10f)
            cubicTo(w * 0.54f, h * 0.14f, w * 0.54f, h * 0.18f, w * 0.56f, h * 0.22f)
        }
        drawPath(tuft, color = color, style = stroke)

        // 标志性弯钩喙：小小一只实心钩，尖端向下轻钩，小尺寸也清楚
        val beak = Path().apply {
            moveTo(w * 0.75f, h * 0.38f)
            cubicTo(w * 0.88f, h * 0.33f, w * 0.98f, h * 0.43f, w * 0.95f, h * 0.55f)
            cubicTo(w * 0.93f, h * 0.62f, w * 0.88f, h * 0.68f, w * 0.82f, h * 0.70f)
            cubicTo(w * 0.86f, h * 0.62f, w * 0.84f, h * 0.52f, w * 0.75f, h * 0.48f)
            close()
        }
        drawPath(beak, color = color)

        // 大眼睛：一颗圆点，朝喙的方向看
        drawCircle(
            color = color,
            radius = strokeWidth * 0.72f,
            center = Offset(w * 0.60f, h * 0.35f)
        )

        // 一笔小翅膀：圆滚滚的小弧线
        val wing = Path().apply {
            moveTo(w * 0.42f, h * 0.49f)
            cubicTo(w * 0.34f, h * 0.53f, w * 0.33f, h * 0.63f, w * 0.40f, h * 0.68f)
        }
        drawPath(wing, color = color, style = stroke)

        // 两只小脚丫：短短一撇
        drawLine(
            color = color,
            start = Offset(w * 0.43f, h * 0.83f),
            end = Offset(w * 0.42f, h * 0.90f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.55f, h * 0.82f),
            end = Offset(w * 0.56f, h * 0.89f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}

/** v0.9.2 回收站极简手绘线条垃圾桶：1.8dp 圆头线条，空状态与设置入口共用。 */
@Composable
fun TrashIcon(
    modifier: Modifier = Modifier,
    color: Color = DakaText.copy(alpha = 0.82f)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val round = StrokeCap.Round
        val roundJoin = StrokeJoin.Round

        // 桶盖横线
        drawLine(
            color = color,
            start = Offset(w * 0.18f, h * 0.28f),
            end = Offset(w * 0.82f, h * 0.28f),
            strokeWidth = stroke,
            cap = round
        )
        // 桶盖提手（圆角小拱门）
        val handle = Path().apply {
            moveTo(w * 0.38f, h * 0.28f)
            lineTo(w * 0.38f, h * 0.20f)
            cubicTo(w * 0.38f, h * 0.12f, w * 0.62f, h * 0.12f, w * 0.62f, h * 0.20f)
            lineTo(w * 0.62f, h * 0.28f)
        }
        drawPath(handle, color = color, style = Stroke(stroke, cap = round, join = roundJoin))

        // 桶身：上宽下略收，底部圆润
        val body = Path().apply {
            moveTo(w * 0.26f, h * 0.29f)
            lineTo(w * 0.30f, h * 0.78f)
            cubicTo(w * 0.305f, h * 0.88f, w * 0.36f, h * 0.90f, w * 0.43f, h * 0.90f)
            lineTo(w * 0.57f, h * 0.90f)
            cubicTo(w * 0.64f, h * 0.90f, w * 0.695f, h * 0.88f, w * 0.70f, h * 0.78f)
            lineTo(w * 0.74f, h * 0.29f)
        }
        drawPath(body, color = color, style = Stroke(stroke, cap = round, join = roundJoin))

        // 桶内两条竖线
        drawLine(
            color = color,
            start = Offset(w * 0.42f, h * 0.43f),
            end = Offset(w * 0.43f, h * 0.72f),
            strokeWidth = stroke,
            cap = round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.58f, h * 0.43f),
            end = Offset(w * 0.57f, h * 0.72f),
            strokeWidth = stroke,
            cap = round
        )
    }
}

/**
 * v0.9.3：手绘极简状态小箭头（向右为折叠 0°，旋转 90° 为向下展开态）。
 * rotation 由调用方用 animateFloatAsState 驱动，视觉与全局线条图标一致。
 */
@Composable
fun ChevronIcon(
    modifier: Modifier = Modifier,
    rotation: Float = 0f,
    color: Color = DakaSubText
) {
    Canvas(
        modifier = modifier.graphicsLayer { rotationZ = rotation }
    ) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val path = Path().apply {
            moveTo(w * 0.36f, h * 0.24f)
            lineTo(w * 0.66f, h * 0.50f)
            lineTo(w * 0.36f, h * 0.76f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * 可三连击打开底部导航的页面左上角标题：
 * 六个一级页面统一为 30sp Bold（与首页「今天」一致），无涟漪点击（不破坏静态标题的观感），
 * 垂直方向补足触控高度，文字本身即为触发区域。
 */
@Composable
fun SummonTitle(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 30.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    color: Color = DakaText,
    contentPadding: PaddingValues = PaddingValues(horizontal = 0.dp, vertical = 8.dp)
) {
    val interactionSource = remember { MutableInteractionSource() }
    Text(
        text = text,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(contentPadding),
        fontSize = fontSize,
        fontWeight = fontWeight,
        color = color
    )
}