package com.example.dakadaka.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dakadaka.data.DayCompletion
import com.example.dakadaka.data.FocusSession
import com.example.dakadaka.data.FocusStats
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.StatsCalculator
import com.example.dakadaka.data.TaskExpiry
import com.example.dakadaka.data.TaskRangeStat
import com.example.dakadaka.ui.components.BackArrowIcon
import com.example.dakadaka.ui.components.DakaSurfaceCard
import com.example.dakadaka.ui.components.PomodoroIcon
import com.example.dakadaka.ui.components.TaskGlyph
import com.example.dakadaka.ui.components.RootTitleRowTopPadding
import com.example.dakadaka.ui.components.RootTitleStartPadding
import com.example.dakadaka.ui.components.LocalBottomDockInset
import com.example.dakadaka.ui.components.LocalMinimalMode
import com.example.dakadaka.ui.components.SummonTitle
import com.example.dakadaka.ui.components.rememberDakaHaptic
import com.example.dakadaka.ui.theme.DakaTomatoDark
import com.example.dakadaka.ui.theme.DakaTomatoSoft
import com.example.dakadaka.ui.theme.DakaBg
import com.example.dakadaka.ui.theme.DakaCard
import com.example.dakadaka.ui.theme.DakaDisplayNumbers
import com.example.dakadaka.ui.theme.DakaFaint
import com.example.dakadaka.ui.theme.DakaFieldBg
import com.example.dakadaka.ui.theme.DakaPurple
import com.example.dakadaka.ui.theme.DakaPurpleDark
import com.example.dakadaka.ui.theme.DakaPurpleSoft
import com.example.dakadaka.ui.theme.DakaLine
import com.example.dakadaka.ui.theme.DakaOnPurple
import com.example.dakadaka.ui.theme.DakaSubText
import com.example.dakadaka.ui.theme.DakaTabularNumbers
import com.example.dakadaka.ui.theme.DakaText
import com.example.dakadaka.ui.theme.habitColorAt
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    tasks: List<HabitTask>,
    focusSessions: List<FocusSession>,
    today: LocalDate,
    onBack: () -> Unit,
    onOpenTask: (String) -> Unit,
    showBack: Boolean = true,
    onSummonDock: () -> Unit = {}
) {
    val haptic = rememberDakaHaptic()
    val dockInset = LocalBottomDockInset.current
    var rangeDays by rememberSaveable { mutableIntStateOf(7) }

    val daily = remember(tasks, today, rangeDays) {
        StatsCalculator.dailyCompletion(tasks, today, rangeDays)
    }
    val taskStats = remember(tasks, today, rangeDays) {
        StatsCalculator.taskStats(tasks, today, rangeDays)
    }
    val totalDone = remember(daily) { StatsCalculator.totalDone(daily) }
    val totalTarget = remember(daily) { StatsCalculator.totalTarget(daily) }
    val rate = remember(daily) { StatsCalculator.completionRate(daily) }
    val hasActiveTasks = remember(tasks, today) {
        tasks.any { TaskExpiry.isActive(it, today) || TaskExpiry.isArchived(it, today) }
    }
    val rangeFocus = remember(focusSessions, today, rangeDays) {
        FocusStats.sessionsInRange(
            focusSessions,
            StatsCalculator.rangeStart(today, rangeDays),
            today
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = DakaBg,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(
                        start = if (showBack) 14.dp else RootTitleStartPadding,
                        end = 14.dp,
                        top = if (showBack) 8.dp else RootTitleRowTopPadding,
                        bottom = if (showBack) 8.dp else 0.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBack) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.tick()
                                onBack()
                            }
                            .semantics { contentDescription = "返回" },
                        contentAlignment = Alignment.Center
                    ) {
                        BackArrowIcon(modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(2.dp))
                }
                // v0.8.2：二级页带返回箭头，但「数据回顾」仍保留三连击召唤能力（自动收回后的兜底）
                SummonTitle(
                    text = "数据回顾",
                    onClick = onSummonDock,
                    fontSize = if (showBack) 18.sp else 30.sp,
                    fontWeight = if (showBack) FontWeight.SemiBold else FontWeight.Bold,
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp)
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 10.dp, bottom = 40.dp + dockInset)
        ) {
            RangeSegmented(
                rangeDays = rangeDays,
                onSelect = { days ->
                    haptic.tick()
                    rangeDays = days
                }
            )

            // 完成率概览 Bento 卡（数字使用等宽 tnum，切换区间时不抖动）
            Spacer(Modifier.height(16.dp))
            DakaSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = "完成率",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaSubText
                    )
                    Spacer(Modifier.height(4.dp))
                    if (hasActiveTasks && totalTarget > 0) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${(rate * 100f).roundToInt()}",
                                fontSize = 46.sp,
                                fontWeight = FontWeight.Bold,
                                color = DakaPurple,
                                style = DakaDisplayNumbers
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = "%",
                                modifier = Modifier.padding(bottom = 8.dp),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium,
                                color = DakaPurpleDark
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "近 $rangeDays 天完成 $totalDone / $totalTarget 次",
                            fontSize = 12.5.sp,
                            color = DakaSubText,
                            style = DakaTabularNumbers
                        )
                    } else {
                        Text(
                            text = "—",
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold,
                            color = DakaFaint
                        )
                        if (!LocalMinimalMode.current) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "还没有进行中的任务，先新建一个吧",
                                fontSize = 12.5.sp,
                                color = DakaSubText
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    FocusSummaryLine(
                        rangeDays = rangeDays,
                        count = rangeFocus.size,
                        totalMinutes = FocusStats.totalMinutes(rangeFocus)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            DakaSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = "每日完成",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaSubText
                    )
                    Spacer(Modifier.height(10.dp))
                    DailyHeatmap(daily = daily, rangeDays = rangeDays)
                    if (!LocalMinimalMode.current) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "颜色越深，当天完成比例越高",
                            fontSize = 11.sp,
                            color = DakaSubText
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            DakaSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "任务排行",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaSubText
                    )
                    Spacer(Modifier.height(2.dp))
                    if (taskStats.isEmpty()) {
                        if (!LocalMinimalMode.current) {
                            Text(
                                text = "暂无任务数据",
                                modifier = Modifier.padding(vertical = 16.dp),
                                fontSize = 13.sp,
                                color = DakaSubText
                            )
                        }
                    } else {
                        taskStats.forEachIndexed { index, stat ->
                            TaskStatRow(
                                rank = index + 1,
                                stat = stat,
                                rangeDays = rangeDays,
                                onClick = {
                                    haptic.tick()
                                    onOpenTask(stat.taskId)
                                }
                            )
                            if (index < taskStats.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(DakaLine.copy(alpha = 0.7f))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 该时间段内的番茄钟专注统计：有记录时展示次数与总时长，0 次时柔和提示。 */
@Composable
private fun FocusSummaryLine(rangeDays: Int, count: Int, totalMinutes: Int) {
    if (count <= 0) {
        if (!LocalMinimalMode.current) {
            Text(
                text = "近 $rangeDays 天暂无番茄钟专注记录",
                fontSize = 13.sp,
                color = DakaSubText
            )
        }
    } else {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = DakaTomatoSoft
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PomodoroIcon(
                    modifier = Modifier.size(17.dp),
                    color = DakaTomatoDark,
                    strokeWidth = 1.8.dp
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "近 $rangeDays 天专注 $count 次 · 共 ${FocusStats.formatDuration(totalMinutes)}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = DakaTomatoDark
                )
            }
        }
    }
}

@Composable
private fun RangeSegmented(rangeDays: Int, onSelect: (Int) -> Unit) {
    val choices = listOf(7 to "近 7 天", 30 to "近 30 天")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DakaFieldBg)
            .padding(3.dp)
    ) {
        choices.forEach { (days, label) ->
            val selected = rangeDays == days
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) DakaPurpleSoft else Color.Transparent)
                    .clickable { onSelect(days) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 13.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) DakaPurpleDark else DakaSubText
                )
            }
        }
    }
}

@Composable
private fun DailyHeatmap(daily: List<DayCompletion>, rangeDays: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        daily.chunked(7).forEach { rowDays ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowDays.forEach { day ->
                    val ratio = day.ratio
                    val cellColor = when {
                        day.total == 0 -> DakaFieldBg
                        day.done == 0 -> DakaLine
                        else -> DakaPurple.copy(alpha = 0.32f + 0.68f * ratio)
                    }
                    val textColor = when {
                        day.total == 0 -> DakaFaint
                        day.done > 0 && ratio >= 0.5f -> DakaOnPurple
                        else -> DakaText
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(cellColor)
                            .semantics {
                                contentDescription = buildString {
                                    append("${day.date.monthValue}月${day.date.dayOfMonth}日")
                                    if (day.total == 0) {
                                        append("，没有任务")
                                    } else {
                                        append("，完成 ${day.done} / ${day.total}")
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = day.date.dayOfMonth.toString(),
                            fontSize = if (rangeDays >= 30) 11.sp else 12.sp,
                            fontWeight = if (day.done > 0) FontWeight.SemiBold else FontWeight.Normal,
                            color = textColor
                        )
                    }
                }
                repeat(7 - rowDays.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TaskStatRow(rank: Int, stat: TaskRangeStat, rangeDays: Int, onClick: () -> Unit) {
    val palette = habitColorAt(stat.colorIndex)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (rank <= 3) DakaPurpleSoft else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = rank.toString(),
                fontSize = 12.sp,
                fontWeight = if (rank <= 3) FontWeight.Bold else FontWeight.Medium,
                color = if (rank <= 3) DakaPurpleDark else DakaSubText
            )
        }
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.soft),
            contentAlignment = Alignment.Center
        ) {
            TaskGlyph(icon = stat.emoji, tint = palette.accent, size = 17.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stat.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = DakaText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!LocalMinimalMode.current) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "近 $rangeDays 天 ${(stat.completionRate * 100f).roundToInt()}% · 连续 ${stat.currentStreak} 天",
                    fontSize = 11.5.sp,
                    color = DakaSubText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(DakaPurpleSoft)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(stat.completionRate.coerceIn(0f, 1f))
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(DakaPurple)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = "${stat.doneDays} 天",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = DakaPurpleDark
        )
    }
}