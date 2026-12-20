package com.example.dakadaka.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dakadaka.data.DateText
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.TaskExpiry
import com.example.dakadaka.ui.components.BackArrowIcon
import com.example.dakadaka.ui.components.LocalMinimalMode
import com.example.dakadaka.ui.components.TaskGlyph
import com.example.dakadaka.ui.components.rememberDakaHaptic
import com.example.dakadaka.ui.theme.DakaBg
import com.example.dakadaka.ui.theme.DakaCard
import com.example.dakadaka.ui.theme.DakaError
import com.example.dakadaka.ui.theme.DakaSkyDark
import com.example.dakadaka.ui.theme.DakaLine
import com.example.dakadaka.ui.theme.DakaSubText
import com.example.dakadaka.ui.theme.DakaText
import com.example.dakadaka.ui.theme.habitColorAt
import java.time.LocalDate

/** 已暂停 / 已归档任务管理页：可点开只读详情，恢复为进行中/永久，或彻底删除。 */
@Composable
fun PausedTasksScreen(
    tasks: List<HabitTask>,
    today: LocalDate,
    onBack: () -> Unit,
    onOpenTask: (String) -> Unit,
    onResumeTask: (String) -> Unit,
    onRestoreArchivedTask: (String) -> Unit,
    onDeleteTask: (HabitTask) -> Unit
) {
    val haptic = rememberDakaHaptic()
    var pendingDelete by remember { mutableStateOf<HabitTask?>(null) }

    pendingDelete?.let { task ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            shape = RoundedCornerShape(20.dp),
            containerColor = DakaCard,
            title = {
                Text(
                    text = "移入回收站？",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
            },
            text = {
                Text(
                    text = "「${task.name}」将移入回收站，不再显示与提醒，但会保留全部打卡记录；可在「设置 → 回收站」中恢复或永久删除。",
                    fontSize = 14.sp,
                    color = DakaSubText,
                    lineHeight = 21.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        haptic.confirm()
                        onDeleteTask(task)
                    }
                ) {
                    Text("移入回收站", color = DakaError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("取消", color = DakaSubText)
                }
            }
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
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                Text(
                    text = "已暂停 / 已归档",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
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
                .padding(top = 10.dp, bottom = 40.dp)
        ) {
            if (tasks.isEmpty()) {
                Text(
                    text = "没有已暂停或已归档的任务",
                    modifier = Modifier.padding(top = 24.dp),
                    fontSize = 14.sp,
                    color = DakaSubText
                )
            } else {
                tasks.forEachIndexed { index, task ->
                    val archived = TaskExpiry.isArchived(task, today)
                    val expiredWhilePaused = task.paused && TaskExpiry.isExpired(task, today)
                    val restoreAsPermanent = archived || expiredWhilePaused
                    PausedTaskRow(
                        task = task,
                        archived = archived,
                        expiredWhilePaused = expiredWhilePaused,
                        onClick = {
                            haptic.tick()
                            onOpenTask(task.id)
                        },
                        onResume = {
                            haptic.confirm()
                            if (restoreAsPermanent) {
                                onRestoreArchivedTask(task.id)
                            } else {
                                onResumeTask(task.id)
                            }
                        },
                        onDelete = {
                            haptic.tick()
                            pendingDelete = task
                        }
                    )
                    if (index < tasks.lastIndex) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(DakaLine)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PausedTaskRow(
    task: HabitTask,
    archived: Boolean,
    expiredWhilePaused: Boolean,
    onClick: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = habitColorAt(task.colorIndex)
    val minimal = LocalMinimalMode.current
    val endDate = TaskExpiry.endDateOf(task)
    val restoreAsPermanent = archived || expiredWhilePaused
    val statusText = when {
        archived -> {
            val endText = endDate?.let { "截止 ${DateText.full(it)} · " }.orEmpty()
            "已归档 · ${endText}累计 ${task.checkIns.size} 天"
        }
        expiredWhilePaused -> "已暂停（已过截止日） · 累计 ${task.checkIns.size} 天"
        else -> "已暂停 · 累计 ${task.checkIns.size} 天"
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(top = 14.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.soft),
                contentAlignment = Alignment.Center
            ) {
                TaskGlyph(icon = task.emoji, tint = palette.accent, size = 20.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = DakaText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!minimal) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = statusText,
                        fontSize = 12.sp,
                        color = DakaSubText
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onDelete,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text("删除", fontSize = 13.sp, color = DakaError)
            }
            TextButton(
                onClick = onResume,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = if (restoreAsPermanent) "恢复为永久" else "恢复",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaSkyDark
                )
            }
        }
    }
}