package com.example.dakadaka.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dakadaka.data.CheckInNote
import com.example.dakadaka.data.CheckInStats
import com.example.dakadaka.data.DateText
import com.example.dakadaka.data.FocusSession
import com.example.dakadaka.data.FocusStats
import com.example.dakadaka.data.FrequencyType
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.TaskEditInput
import com.example.dakadaka.data.TaskExpiry
import com.example.dakadaka.data.TaskFrequency
import com.example.dakadaka.pomodoro.PomodoroNotifier
import com.example.dakadaka.pomodoro.PomodoroState
import com.example.dakadaka.ui.components.BackArrowIcon
import com.example.dakadaka.ui.components.CheckCircleButton
import com.example.dakadaka.ui.components.ChevronIcon
import com.example.dakadaka.ui.components.DakaSurfaceCard
import com.example.dakadaka.ui.components.LocalMinimalMode
import com.example.dakadaka.ui.components.PomodoroIcon
import com.example.dakadaka.ui.components.TaskGlyph
import com.example.dakadaka.ui.components.TaskEditorDialog
import com.example.dakadaka.ui.components.rememberDakaHaptic
import com.example.dakadaka.ui.theme.DakaBg
import com.example.dakadaka.ui.theme.DakaCard
import com.example.dakadaka.ui.theme.DakaDisplayNumbers
import com.example.dakadaka.ui.theme.DakaError
import com.example.dakadaka.ui.theme.DakaFaint
import com.example.dakadaka.ui.theme.DakaFieldBg
import com.example.dakadaka.ui.theme.DakaGreen
import com.example.dakadaka.ui.theme.DakaGreenDark
import com.example.dakadaka.ui.theme.DakaGreenSoft
import com.example.dakadaka.ui.theme.DakaLine
import com.example.dakadaka.ui.theme.DakaTomatoDark
import com.example.dakadaka.ui.theme.DakaTomatoSoft
import com.example.dakadaka.ui.theme.DakaSubText
import com.example.dakadaka.ui.theme.DakaTabularNumbers
import com.example.dakadaka.ui.theme.DakaText
import com.example.dakadaka.ui.theme.habitColorAt
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun TaskDetailScreen(
    task: HabitTask,
    today: LocalDate,
    pomodoro: PomodoroState?,
    focusSessions: List<FocusSession>,
    onBack: () -> Unit,
    onAdvanceToday: () -> Unit,
    onSetSkipped: (Boolean) -> Unit,
    onToggleDate: (LocalDate) -> Unit,
    onSetSkippedDate: (LocalDate, Boolean) -> Unit,
    onUpdateNote: (LocalDate, String?) -> Unit,
    onSetCheckInCount: (LocalDate, Int) -> Unit,
    onOpenPomodoro: () -> Unit,
    onEdit: (TaskEditInput) -> Unit,
    onDelete: () -> Unit
) {
    val haptic = rememberDakaHaptic()
    val createdDate = remember(task.createdDate) { DateText.parse(task.createdDate) ?: today }
    val endDate = remember(task.endDate) { TaskExpiry.endDateOf(task) }
    val expired = TaskExpiry.isExpired(task, today)
    val currentMonth = YearMonth.from(today)
    val createdMonth = YearMonth.from(createdDate)
    var monthCursor by remember(task.id) { mutableStateOf(currentMonth) }
    var showEdit by remember { mutableStateOf(false) }
    var editingDate by remember { mutableStateOf<LocalDate?>(null) }
    var showAllFootprints by rememberSaveable(task.id) { mutableStateOf(false) }
    // 只有「进入详情时本来就是活跃任务」，之后在编辑里手动改为暂停保存时才自动返回
    val pausedOnEntry = remember(task.id) { task.paused }

    val palette = habitColorAt(task.colorIndex)
    val minimal = LocalMinimalMode.current
    val todayKey = DateText.key(today)
    val totalDays = CheckInStats.total(task.checkIns)
    // 已过期（含归档）任务以截止日为连续统计基准，避免过期后日期空转到断签
    val streakAnchor = if (endDate != null && endDate.isBefore(today)) endDate else today
    val currentStreak = CheckInStats.currentStreak(task, streakAnchor)
    val longestStreak = CheckInStats.longestStreak(task, today)
    val checkedToday = task.doneOn(todayKey)
    val skippedToday = task.skippedOn(todayKey)
    val todayCount = task.countOn(todayKey)
    val todayNote = task.noteOn(todayKey)
    val readOnly = task.paused || expired
    val statusText = when {
        task.paused -> "已暂停"
        expired -> "已到期"
        checkedToday -> "今日已打卡"
        skippedToday -> "今日已请假"
        else -> "今日待打卡"
    }

    val taskFocusSessions = remember(focusSessions, task.id) {
        FocusStats.sessionsForTask(focusSessions, task.id)
    }
    val taskFocusMinutes = FocusStats.totalMinutes(taskFocusSessions)
    val footprintEntries = remember(task.checkInRecords) {
        task.checkInRecords.values
            .filter { !it.note.isNullOrBlank() }
            .sortedByDescending { it.date }
    }

    if (showEdit) {
        TaskEditorDialog(
            initial = task,
            onDismiss = { showEdit = false },
            onSave = { input ->
                val shouldClose = !pausedOnEntry && input.paused
                onEdit(input)
                showEdit = false
                if (shouldClose) onBack()
            },
            onDelete = {
                showEdit = false
                onDelete()
            }
        )
    }

    editingDate?.let { date ->
        val key = DateText.key(date)
        CheckInDayDialog(
            date = date,
            isToday = date == today,
            targetCount = task.dailyTarget.coerceAtLeast(1),
            currentCount = task.countOn(key),
            existingNote = task.noteOn(key),
            skipped = task.skippedOn(key),
            onDismiss = { editingDate = null },
            onSaveNote = { raw -> onUpdateNote(date, CheckInNote.normalize(raw)) },
            onClearNote = { onUpdateNote(date, null) },
            onSetCount = { count -> onSetCheckInCount(date, count) },
            onToggleSkipped = { skippedNow -> onSetSkippedDate(date, skippedNow) }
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
                    text = "任务详情",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = {
                        haptic.tick()
                        showEdit = true
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "编辑",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaGreenDark
                    )
                }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.soft),
                    contentAlignment = Alignment.Center
                ) {
                    TaskGlyph(icon = task.emoji, tint = palette.accent, size = 26.dp)
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.name,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = DakaText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!minimal) {
                        Spacer(Modifier.height(7.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            readOnly -> DakaFaint
                                            checkedToday -> palette.accent
                                            else -> DakaFaint
                                        }
                                    )
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = statusText,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (!readOnly && checkedToday) palette.accent else DakaSubText
                            )
                        }
                    }
                }
                if (!task.paused && !expired) {
                    CheckCircleButton(
                        checked = checkedToday,
                        accent = palette.accent,
                        onToggle = {
                            val target = task.dailyTarget.coerceAtLeast(1)
                            if (target <= 1) {
                                haptic.toggle(!checkedToday)
                            } else if (checkedToday) {
                                haptic.toggle(false)
                            } else if (todayCount + 1 >= target) {
                                haptic.toggle(true)
                            } else {
                                haptic.tick()
                            }
                            onAdvanceToday()
                        },
                        currentCount = todayCount,
                        targetCount = task.dailyTarget,
                        skipped = skippedToday
                    )
                }
            }

            if (!minimal) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "始于 ${DateText.full(createdDate)}",
                    fontSize = 12.5.sp,
                    color = DakaSubText
                )
                if (task.frequencyType != FrequencyType.DAILY || task.dailyTarget > 1) {
                    Spacer(Modifier.height(6.dp))
                    val frequencyText = buildString {
                        if (task.frequencyType != FrequencyType.DAILY) {
                            append("打卡频率：${TaskFrequency.description(task)}")
                        }
                        if (task.dailyTarget > 1) {
                            if (isNotEmpty()) append(" · ")
                            append("每日目标 ${task.dailyTarget} 次")
                        }
                    }
                    Text(
                        text = frequencyText,
                        fontSize = 12.5.sp,
                        color = DakaSubText,
                        lineHeight = 18.sp
                    )
                }
                if (task.reminderTime != null) {
                    Spacer(Modifier.height(6.dp))
                    val reminderText = buildString {
                        append("${task.reminderTime} 提醒")
                        task.reminderMessage?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                    }
                    Text(
                        text = reminderText,
                        fontSize = 12.5.sp,
                        color = DakaSubText,
                        lineHeight = 18.sp
                    )
                }
                if (endDate != null) {
                    Spacer(Modifier.height(6.dp))
                    val remainingDays = TaskExpiry.remainingDays(task, today)
                    val expiryText = when {
                        expired -> when {
                            task.paused -> "已于 ${DateText.full(endDate)} 到期"
                            task.expireAction == com.example.dakadaka.data.ExpireAction.ARCHIVE ->
                                "已于 ${DateText.full(endDate)} 到期 · 已自动归档"
                            else -> "已于 ${DateText.full(endDate)} 到期"
                        }
                        remainingDays != null ->
                            "有效期至 ${DateText.full(endDate)} · 还剩 $remainingDays 天"
                        else -> "有效期至 ${DateText.full(endDate)}"
                    }
                    Text(
                        text = expiryText,
                        fontSize = 12.5.sp,
                        color = DakaSubText,
                        lineHeight = 18.sp
                    )
                }
            }

            // 今日请假快捷胶囊：任务未暂停未过期且今日尚未达标时可用；已请假再点一次取消
            if (!task.paused && !expired && !checkedToday) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    onClick = {
                        haptic.confirm()
                        onSetSkipped(!skippedToday)
                    },
                    shape = RoundedCornerShape(50),
                    color = if (skippedToday) palette.soft else DakaCard,
                    border = BorderStroke(
                        1.dp,
                        if (skippedToday) palette.accent.copy(alpha = 0.55f) else DakaLine
                    )
                ) {
                    Text(
                        text = if (skippedToday) "今日已请假（点击取消）" else "今日请假",
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (skippedToday) palette.accent else DakaSubText
                    )
                }
            }

            // 今日随笔快捷入口：今天已有打卡记录、已请假或已写随笔时显示（请假当天也方便顺手记原因）
            if (!readOnly && (todayCount > 0 || checkedToday || skippedToday || todayNote != null)) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    onClick = {
                        haptic.tick()
                        editingDate = today
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = DakaCard,
                    border = BorderStroke(1.dp, DakaLine)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TaskGlyph(icon = "icon:pen", tint = DakaSubText, size = 16.dp)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "今日随笔",
                                fontSize = 11.sp,
                                color = DakaSubText
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = todayNote ?: if (skippedToday) "记一句今日请假原因或随笔…" else "记一句今日随笔…",
                                fontSize = 13.sp,
                                color = if (todayNote != null) DakaText else DakaSubText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (todayNote != null) "编辑" else "去写",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = DakaGreenDark
                        )
                    }
                }
            }

            if (!task.paused && !expired) {
                Spacer(Modifier.height(18.dp))
                val sessionForTask = pomodoro?.taskId == task.id
                val pomodoroTitle = when {
                    sessionForTask && pomodoro?.running == true -> "番茄钟进行中"
                    sessionForTask -> "番茄钟已暂停"
                    pomodoro != null -> "已有番茄钟进行中"
                    else -> "开始番茄钟"
                }
                val pomodoroSubtitle = when {
                    sessionForTask ->
                        "剩余 ${PomodoroNotifier.formatTime(pomodoro.remainingSeconds)} · 点击查看"
                    pomodoro != null -> "${pomodoro.taskName} · 点击查看"
                    else -> "专注计时，时长可自由设置"
                }
                Surface(
                    onClick = {
                        haptic.tick()
                        onOpenPomodoro()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = DakaTomatoSoft
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.7f)),
                            contentAlignment = Alignment.Center
                        ) {
                            PomodoroIcon(
                                modifier = Modifier.size(19.dp),
                                color = DakaTomatoDark,
                                strokeWidth = 1.8.dp
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pomodoroTitle,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = DakaTomatoDark
                            )
                            if (!minimal || sessionForTask || pomodoro != null) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = pomodoroSubtitle,
                                    fontSize = 12.sp,
                                    color = DakaSubText
                                )
                            }
                        }
                        ChevronIcon(
                            pointLeft = false,
                            modifier = Modifier.size(18.dp),
                            color = DakaTomatoDark
                        )
                    }
                }
            }

            // 3 列 Bento 统计卡：当前连续 | 累计完成 | 最长连续
            Spacer(Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BentoStatCard(
                    label = "当前连续",
                    value = currentStreak,
                    accent = palette.accent,
                    modifier = Modifier.weight(1f)
                )
                BentoStatCard(
                    label = "累计完成",
                    value = totalDays,
                    accent = palette.accent,
                    modifier = Modifier.weight(1f)
                )
                BentoStatCard(
                    label = "最长连续",
                    value = longestStreak,
                    accent = palette.accent,
                    modifier = Modifier.weight(1f)
                )
            }
            if (taskFocusMinutes > 0) {
                Spacer(Modifier.height(8.dp))
                DakaSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PomodoroIcon(
                            modifier = Modifier.size(15.dp),
                            color = DakaTomatoDark,
                            strokeWidth = 1.8.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "累计专注 ${taskFocusSessions.size} 次 · 共 ${FocusStats.formatDuration(taskFocusMinutes)}",
                            fontSize = 12.5.sp,
                            color = DakaSubText,
                            style = DakaTabularNumbers
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            // 柔光色块月历卡
            DakaSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MonthNavButton(
                            pointLeft = true,
                            enabled = monthCursor > createdMonth,
                            onClick = {
                                haptic.tick()
                                monthCursor = monthCursor.minusMonths(1)
                            }
                        )
                        Text(
                            text = DateText.yearMonth(monthCursor.atDay(1)),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DakaText
                        )
                        MonthNavButton(
                            pointLeft = false,
                            enabled = monthCursor < currentMonth,
                            onClick = {
                                haptic.tick()
                                monthCursor = monthCursor.plusMonths(1)
                            }
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("一", "二", "三", "四", "五", "六", "日").forEach { weekday ->
                            Text(
                                text = weekday,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = DakaSubText
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))

                    CalendarGrid(
                        month = monthCursor,
                        today = today,
                        createdDate = createdDate,
                        endDate = endDate,
                        checkIns = task.checkIns,
                        records = task.checkInRecords,
                        accent = palette.accent,
                        soft = palette.soft,
                        readOnly = readOnly,
                        onToggleDate = { date ->
                            val key = DateText.key(date)
                            haptic.toggle(key !in task.checkIns)
                            onToggleDate(date)
                        },
                        onLongPressDate = { date ->
                            haptic.tick()
                            editingDate = date
                        }
                    )
                }
            }

            if (footprintEntries.isNotEmpty()) {
                Spacer(Modifier.height(30.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "打卡足迹",
                        modifier = Modifier.weight(1f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaSubText
                    )
                    if (footprintEntries.size > 10) {
                        TextButton(
                            onClick = {
                                haptic.tick()
                                showAllFootprints = !showAllFootprints
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (showAllFootprints) "收起" else "展开全部（${footprintEntries.size}）",
                                fontSize = 12.sp,
                                color = DakaGreenDark
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                val visibleEntries = if (showAllFootprints) footprintEntries else footprintEntries.take(10)
                visibleEntries.forEachIndexed { index, record ->
                    val date = DateText.parse(record.date) ?: return@forEachIndexed
                    FootprintRow(
                        date = date,
                        note = record.note.orEmpty(),
                        enabled = !readOnly,
                        onClick = {
                            if (!readOnly) {
                                haptic.tick()
                                editingDate = date
                            }
                        }
                    )
                    if (index < visibleEntries.lastIndex) {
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
private fun BentoStatCard(
    label: String,
    value: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    DakaSurfaceCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value.toString(),
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold,
                    color = DakaText,
                    style = DakaDisplayNumbers
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = "天",
                    modifier = Modifier.padding(bottom = 3.dp),
                    fontSize = 10.5.sp,
                    color = DakaSubText
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(Modifier.width(4.dp))
                Text(text = label, fontSize = 11.sp, color = DakaSubText)
            }
        }
    }
}

@Composable
private fun FootprintRow(
    date: LocalDate,
    note: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Text(
            text = DateText.full(date),
            fontSize = 11.5.sp,
            color = DakaSubText
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = note,
            fontSize = 14.sp,
            color = DakaText,
            lineHeight = 21.sp
        )
    }
}

/** 单日记录弹窗：当日请假开关、编辑 / 清空一句话随笔；dailyTarget > 1 时还可微调当天完成次数。 */
@Composable
private fun CheckInDayDialog(
    date: LocalDate,
    isToday: Boolean,
    targetCount: Int,
    currentCount: Int,
    existingNote: String?,
    skipped: Boolean,
    onDismiss: () -> Unit,
    onSaveNote: (String) -> Unit,
    onClearNote: () -> Unit,
    onSetCount: (Int) -> Unit,
    onToggleSkipped: (Boolean) -> Unit
) {
    var noteText by remember(date, existingNote) { mutableStateOf(existingNote.orEmpty()) }
    val multiTarget = targetCount > 1
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        containerColor = DakaCard,
        title = {
            Text(
                text = buildString {
                    append(DateText.full(date))
                    if (isToday) append(" · 今天")
                },
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = DakaText
            )
        },
        text = {
            Column {
                // 当日请假切换：支持为今天或历史任意有效日期补标 / 取消请假，请假时仍可写随笔（请假原因）
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "当日请假",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = DakaText
                        )
                        if (!LocalMinimalMode.current) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (skipped) "已请假 · 不断签，也不计入累计天数" else "请假不断签，也不计入累计天数",
                                fontSize = 11.sp,
                                color = DakaSubText
                            )
                        }
                    }
                    Switch(
                        checked = skipped,
                        onCheckedChange = onToggleSkipped,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = DakaGreen,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = DakaFieldBg,
                            uncheckedBorderColor = DakaLine
                        )
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (multiTarget) {
                    Text(
                        text = "完成次数 · 每日目标 $targetCount 次",
                        fontSize = 12.5.sp,
                        color = DakaSubText
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CountStepButton(
                            label = "−",
                            enabled = currentCount > 0,
                            description = "减少一次",
                            onClick = { onSetCount(currentCount - 1) }
                        )
                        Text(
                            text = "$currentCount / $targetCount",
                            modifier = Modifier.width(84.dp),
                            textAlign = TextAlign.Center,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (currentCount >= targetCount) DakaGreenDark else DakaText
                        )
                        CountStepButton(
                            label = "+",
                            enabled = currentCount < targetCount,
                            description = "增加一次",
                            onClick = { onSetCount(currentCount + 1) }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { input ->
                        if (input.length <= CheckInNote.MAX_LENGTH) noteText = input
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("写一句当天的打卡随笔", color = DakaFaint, fontSize = 14.sp) },
                    minLines = 3,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DakaGreen,
                        unfocusedBorderColor = DakaLine,
                        cursorColor = DakaGreen,
                        focusedContainerColor = DakaCard,
                        unfocusedContainerColor = DakaCard
                    ),
                    supportingText = {
                        Text(
                            text = "${noteText.length}/${CheckInNote.MAX_LENGTH}",
                            fontSize = 11.sp,
                            color = DakaSubText
                        )
                    }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSaveNote(noteText)
                    onDismiss()
                }
            ) {
                Text("保存", color = DakaGreenDark, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            Row {
                if (existingNote != null) {
                    TextButton(
                        onClick = {
                            onClearNote()
                            onDismiss()
                        }
                    ) {
                        Text("清空随笔", color = DakaError)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("取消", color = DakaSubText)
                }
            }
        }
    )
}

@Composable
private fun CountStepButton(
    label: String,
    enabled: Boolean,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (enabled) DakaFieldBg else DakaFieldBg.copy(alpha = 0.45f))
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) DakaText else DakaFaint
        )
    }
}

@Composable
private fun MonthNavButton(
    pointLeft: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics {
                contentDescription = if (pointLeft) "上个月" else "下个月"
            },
        contentAlignment = Alignment.Center
    ) {
        ChevronIcon(
            pointLeft = pointLeft,
            modifier = Modifier.size(18.dp),
            color = if (enabled) DakaText else DakaFaint.copy(alpha = 0.45f)
        )
    }
}

@Composable
private fun CalendarGrid(
    month: YearMonth,
    today: LocalDate,
    createdDate: LocalDate,
    endDate: LocalDate?,
    checkIns: Set<String>,
    records: Map<String, com.example.dakadaka.data.CheckInRecord>,
    accent: Color,
    soft: Color,
    readOnly: Boolean,
    onToggleDate: (LocalDate) -> Unit,
    onLongPressDate: (LocalDate) -> Unit
) {
    val firstDay = month.atDay(1)
    val leadingEmpty = firstDay.dayOfWeek.value - 1
    val daysInMonth = month.lengthOfMonth()
    val totalCells = ((leadingEmpty + daysInMonth + 6) / 7) * 7

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        var rowStart = 0
        while (rowStart < totalCells) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (column in 0 until 7) {
                    val dayNumber = rowStart + column - leadingEmpty + 1
                    if (dayNumber in 1..daysInMonth) {
                        val date = month.atDay(dayNumber)
                        val key = DateText.key(date)
                        val checked = key in checkIns
                        CalendarDayCell(
                            modifier = Modifier.weight(1f),
                            date = date,
                            today = today,
                            createdDate = createdDate,
                            endDate = endDate,
                            checked = checked,
                            skipped = records[key]?.skipped == true && !checked,
                            hasNote = !records[key]?.note.isNullOrBlank(),
                            accent = accent,
                            soft = soft,
                            readOnly = readOnly,
                            onToggle = { onToggleDate(date) },
                            onLongClick = { onLongPressDate(date) }
                        )
                    } else {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        )
                    }
                }
            }
            rowStart += 7
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CalendarDayCell(
    date: LocalDate,
    today: LocalDate,
    createdDate: LocalDate,
    endDate: LocalDate?,
    checked: Boolean,
    skipped: Boolean,
    hasNote: Boolean,
    accent: Color,
    soft: Color,
    readOnly: Boolean,
    onToggle: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isFuture = date.isAfter(today)
    val beforeStart = date.isBefore(createdDate)
    val afterEnd = endDate != null && date.isAfter(endDate)
    val enabled = !readOnly && !isFuture && !beforeStart && !afterEnd
    val isToday = date == today

    val textColor = when {
        checked -> accent
        skipped -> accent
        !enabled -> DakaFaint.copy(alpha = 0.45f)
        isToday -> accent
        else -> DakaText
    }

    Box(
        modifier = modifier.height(48.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .combinedClickable(
                    enabled = enabled,
                    onClick = onToggle,
                    onLongClick = onLongClick
                )
                .semantics {
                    contentDescription = buildString {
                        append("${date.monthValue}月${date.dayOfMonth}日")
                        if (checked) append("，已打卡")
                        if (skipped) append("，已请假")
                        if (hasNote) append("，有随笔")
                        if (enabled) append("，长按编辑记录")
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // 格子底：已打卡 = 36dp 圆角柔光色块；已请假 = 1.5dp 空心圆圈；今天 = 细描边提示
            when {
                checked -> Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(11.dp))
                        .background(soft)
                )
                skipped -> Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(CircleShape)
                        .border(1.5.dp, accent, CircleShape)
                )
                isToday && enabled -> Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(11.dp))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(11.dp))
                )
            }
            Text(
                text = date.dayOfMonth.toString(),
                fontSize = 14.sp,
                fontWeight = if (checked || skipped || isToday) FontWeight.SemiBold else FontWeight.Normal,
                color = textColor
            )
            // 有随笔的日子：格子右上角点缀一枚精致小圆点
            if (hasNote) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 3.dp, end = 3.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
        }
    }
}