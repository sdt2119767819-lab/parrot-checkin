package com.example.dakadaka.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.example.dakadaka.data.CheckInStats
import com.example.dakadaka.data.CountdownOrdering
import com.example.dakadaka.data.DateText
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.TaskEditInput
import com.example.dakadaka.data.TaskFrequency
import com.example.dakadaka.data.TempTodo
import com.example.dakadaka.data.TempTodoInput
import com.example.dakadaka.data.TempTodoRules
import com.example.dakadaka.data.TimeSlot
import com.example.dakadaka.pomodoro.PomodoroNotifier
import com.example.dakadaka.pomodoro.PomodoroState
import com.example.dakadaka.ui.DakaUiState
import com.example.dakadaka.ui.NavigationDockRules
import com.example.dakadaka.ui.TempTodoCollapseRules
import com.example.dakadaka.ui.components.CheckCircleButton
import com.example.dakadaka.ui.components.ChevronIcon
import com.example.dakadaka.ui.components.CountdownIcon
import com.example.dakadaka.ui.components.DakaSurfaceCard
import com.example.dakadaka.ui.components.HeaderCreateButton
import com.example.dakadaka.ui.components.LocalBottomDockInset
import com.example.dakadaka.ui.components.LocalMinimalMode
import com.example.dakadaka.ui.components.PlusIcon
import com.example.dakadaka.ui.components.PomodoroIcon
import com.example.dakadaka.ui.components.RootTitleStartPadding
import com.example.dakadaka.ui.components.SummonTitle
import com.example.dakadaka.ui.components.TaskGlyph
import com.example.dakadaka.ui.components.TaskEditorDialog
import com.example.dakadaka.ui.components.TempTodoEditorDialog
import com.example.dakadaka.ui.components.TempTodoIcon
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
import com.example.dakadaka.ui.theme.DakaOnGreen
import com.example.dakadaka.ui.theme.DakaOnTomato
import com.example.dakadaka.ui.theme.DakaTomato
import com.example.dakadaka.ui.theme.DakaTomatoDark
import com.example.dakadaka.ui.theme.DakaTomatoSoft
import com.example.dakadaka.ui.theme.DakaSubText
import com.example.dakadaka.ui.theme.DakaText
import com.example.dakadaka.ui.theme.DakaTheme
import com.example.dakadaka.ui.theme.DakaTabularNumbers
import com.example.dakadaka.ui.theme.habitColorAt
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/** 首页时段筛选：null 表示「全部」。 */
private val slotFilters: List<Pair<TimeSlot?, String>> = listOf(
    null to "全部",
    TimeSlot.MORNING to "晨间",
    TimeSlot.EVENING to "晚间",
    TimeSlot.ANYTIME to "随时"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: DakaUiState,
    onToggleToday: (String) -> Unit,
    onSetSkipped: (taskId: String, skipped: Boolean) -> Unit,
    onOpenTask: (String) -> Unit,
    onOpenStats: () -> Unit,
    onOpenPomodoro: () -> Unit,
    onStartPomodoro: (HabitTask) -> Unit,
    onCreateTask: (TaskEditInput) -> Unit,
    onUpdateTask: (String, TaskEditInput) -> Unit,
    onDeleteTask: (HabitTask) -> Unit,
    onRestoreTask: (HabitTask) -> Unit,
    onMoveTask: (taskId: String, direction: Int) -> Unit,
    onAddTempTodo: (TempTodoInput) -> Unit,
    onUpdateTempTodo: (String, TempTodoInput) -> Unit = { _, _ -> },
    onSetTempTodoDone: (String, Boolean) -> Unit,
    onDeleteTempTodo: (TempTodo) -> Unit,
    onRestoreTempTodo: (TempTodo) -> Unit,
    onDeleteTempTodos: (List<TempTodo>) -> Unit = {},
    onRestoreTempTodos: (List<TempTodo>) -> Unit = {},
    onTempTodosExpandedChange: (Boolean) -> Unit = {},
    onDoneGroupExpandedChange: (Boolean) -> Unit = {},
    openNewTaskRequest: Boolean = false,
    onNewTaskRequestHandled: () -> Unit = {},
    onSummonDock: () -> Unit = {}
) {
    val haptic = rememberDakaHaptic()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val minimal = LocalMinimalMode.current
    val dockInset = LocalBottomDockInset.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showCreateChooser by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var showTempEditor by remember { mutableStateOf(false) }
    var editingTempTodo by remember { mutableStateOf<TempTodo?>(null) }
    var editingTask by remember { mutableStateOf<HabitTask?>(null) }
    var isSorting by rememberSaveable { mutableStateOf(false) }
    var slotFilter by rememberSaveable { mutableStateOf<TimeSlot?>(null) }
    // v0.9.5：首页两个折叠分组改为 DataStore 持久化（跨进程保留），不再使用本地 rememberSaveable
    val doneExpanded = state.settings.homeDoneGroupExpanded
    val tempTodosExpanded = state.settings.homeTempTodosExpanded
    var menuTaskId by remember { mutableStateOf<String?>(null) }

    val tasks = state.activeTasks
    val today = state.today
    val todayKey = DateText.key(today)
    val totalCount = tasks.size
    // 顶部进度只统计今天真正需要打卡的任务（按频率：休息日 / 本周配额已满 / 已请假不计入）
    val dueTasks = tasks.filter { TaskFrequency.isDueOn(it, today) }
    val dueCount = dueTasks.size
    val doneCount = dueTasks.count { it.doneOn(todayKey) }
    // 至少有一个活跃任务设置了晨间 / 晚间时段，才显示时段筛选胶囊栏（不给轻度用户增加视觉噪音）
    val hasSlotTasks = remember(tasks) { tasks.any { it.timeSlot != TimeSlot.ANYTIME } }
    val showSlotBar = hasSlotTasks && !isSorting
    // 筛选条隐藏（全是「随时」任务）或进入排序时，旧筛选条件自动失效，避免把列表滤空
    val activeFilter: TimeSlot? = NavigationDockRules.resolveEffectiveSlotFilter(
        isSorting = isSorting,
        hasSlotTasks = hasSlotTasks,
        selected = slotFilter
    )
    val visibleTasks = remember(tasks, activeFilter, isSorting) {
        if (isSorting || activeFilter == null) tasks else tasks.filter { it.timeSlot == activeFilter }
    }
    val pendingTasks = visibleTasks.filter { TaskFrequency.isDueOn(it, today) && !it.doneOn(todayKey) }
    val doneGroupTasks = visibleTasks.filter { !(TaskFrequency.isDueOn(it, today) && !it.doneOn(todayKey)) }
    val focusMinutesToday = remember(state.focusSessions, todayKey) {
        state.focusSessions.filter { it.date == todayKey }.sumOf { it.minutes }
    }
    // v0.9.0：最近倒数日微提示改为结构化数据，由概览卡用线性 CountdownIcon + 纯文案渲染
    val countdownHint = remember(state.countdowns, today) {
        val nearest = CountdownOrdering.sorted(state.countdowns, today)
            .firstOrNull { it.second.primaryDays >= 0 } ?: return@remember null
        val (event, display) = nearest
        CountdownHint(title = event.title, primaryDays = display.primaryDays)
    }
    val menuTask = menuTaskId?.let { id -> tasks.firstOrNull { it.id == id } }

    LaunchedEffect(openNewTaskRequest) {
        if (openNewTaskRequest) {
            showEditor = true
            onNewTaskRequestHandled()
        }
    }

    LaunchedEffect(totalCount) {
        if (totalCount < 2) isSorting = false
    }

    LaunchedEffect(hasSlotTasks) {
        if (!hasSlotTasks) slotFilter = null
    }

    // 首次有多个任务时提示一次长按快捷操作，避免常驻说明文字占空间
    LaunchedEffect(totalCount, state.isLoading) {
        if (!state.isLoading && totalCount >= 2 && !minimal) {
            val prefs = context.getSharedPreferences("daka_ui_hints", android.content.Context.MODE_PRIVATE)
            if (!prefs.getBoolean("sort_hint_shown", false)) {
                prefs.edit { putBoolean("sort_hint_shown", true) }
                snackbarHostState.showSnackbar(
                    message = "长按任务可请假、开始专注或调整顺序",
                    duration = SnackbarDuration.Short
                )
            }
        }
    }

    fun deleteWithUndo(task: HabitTask) {
        haptic.confirm()
        onDeleteTask(task)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "已将「${task.name}」移入回收站",
                actionLabel = "撤销",
                withDismissAction = false,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                haptic.confirm()
                onRestoreTask(task)
            }
        }
    }

    fun deleteTempTodoWithUndo(todo: TempTodo) {
        haptic.confirm()
        onDeleteTempTodo(todo)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "已删除临时待办「${TempTodoRules.shortLabel(todo.content)}」",
                actionLabel = "撤销",
                withDismissAction = false,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                haptic.confirm()
                onRestoreTempTodo(todo)
            }
        }
    }

    fun clearDoneTempTodosWithUndo() {
        val doneTodos = TempTodoRules.completedTodos(state.tempTodos)
        if (doneTodos.isEmpty()) return
        haptic.confirm()
        onDeleteTempTodos(doneTodos)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "已清理 ${doneTodos.size} 条已完成临时待办",
                actionLabel = "撤销",
                withDismissAction = false,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                haptic.confirm()
                onRestoreTempTodos(doneTodos)
            }
        }
    }

    if (showCreateChooser) {
        CreateChoiceDialog(
            onDismiss = { showCreateChooser = false },
            onCreateTask = {
                showCreateChooser = false
                showEditor = true
            },
            onCreateTempTodo = {
                showCreateChooser = false
                editingTempTodo = null
                showTempEditor = true
            }
        )
    }

    if (showTempEditor) {
        val editingTodo = editingTempTodo
        TempTodoEditorDialog(
            initial = editingTodo,
            onDismiss = {
                showTempEditor = false
                editingTempTodo = null
            },
            onSave = { input ->
                if (editingTodo == null) {
                    onAddTempTodo(input)
                } else {
                    onUpdateTempTodo(editingTodo.id, input)
                }
                showTempEditor = false
                editingTempTodo = null
            },
            onDelete = editingTodo?.let { todo ->
                {
                    showTempEditor = false
                    editingTempTodo = null
                    deleteTempTodoWithUndo(todo)
                }
            }
        )
    }

    if (showEditor) {
        TaskEditorDialog(
            initial = null,
            onDismiss = { showEditor = false },
            onSave = { input ->
                onCreateTask(input)
                showEditor = false
            }
        )
    }
    editingTask?.let { task ->
        TaskEditorDialog(
            initial = task,
            onDismiss = { editingTask = null },
            onSave = { input ->
                onUpdateTask(task.id, input)
                editingTask = null
            }
        )
    }

    if (menuTask != null) {
        val task = menuTask
        val skippedToday = task.skippedOn(todayKey)
        val doneToday = task.doneOn(todayKey)
        ModalBottomSheet(
            onDismissRequest = { menuTaskId = null },
            sheetState = sheetState,
            containerColor = DakaCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 26.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val palette = habitColorAt(task.colorIndex)
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.soft),
                        contentAlignment = Alignment.Center
                    ) {
                        TaskGlyph(icon = task.emoji, tint = palette.accent, size = 20.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = task.name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DakaText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = TaskFrequency.restLabel(task, today)
                                ?: "连续 ${CheckInStats.currentStreak(task, today)} 天",
                            fontSize = 12.sp,
                            color = DakaSubText
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (!doneToday) {
                    QuickMenuRow(
                        text = if (skippedToday) "取消今日请假" else "今日请假（不断签）",
                        onClick = {
                            haptic.confirm()
                            menuTaskId = null
                            onSetSkipped(task.id, !skippedToday)
                        }
                    )
                }
                QuickMenuRow(
                    text = "开始番茄专注",
                    onClick = {
                        haptic.tick()
                        menuTaskId = null
                        onStartPomodoro(task)
                    }
                )
                QuickMenuRow(
                    text = "编辑任务",
                    onClick = {
                        haptic.tick()
                        menuTaskId = null
                        editingTask = task
                    }
                )
                if (tasks.size >= 2 && !isSorting) {
                    QuickMenuRow(
                        text = "调整列表顺序",
                        onClick = {
                            haptic.tick()
                            menuTaskId = null
                            slotFilter = null
                            isSorting = true
                        }
                    )
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = DakaBg,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = dockInset)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(14.dp),
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    actionColor = MaterialTheme.colorScheme.inversePrimary
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = RootTitleStartPadding,
                end = 20.dp,
                top = 14.dp,
                bottom = (if (isSorting) 32.dp else 24.dp) + dockInset
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "header") {
                HomeHeader(
                    today = today,
                    showCreate = !isSorting,
                    onCreate = {
                        haptic.tick()
                        showCreateChooser = true
                    },
                    onSummonDock = onSummonDock
                )
            }

            state.pomodoro?.let { session ->
                item(key = "pomodoro_banner") {
                    PomodoroBanner(
                        session = session,
                        onClick = {
                            haptic.tick()
                            onOpenPomodoro()
                        }
                    )
                }
            }

            if (!state.isLoading) {
                item(key = "overview") {
                    TodayOverviewCard(
                        done = doneCount,
                        total = dueCount,
                        focusMinutes = focusMinutesToday,
                        countdownHint = countdownHint,
                        onClick = {
                            haptic.tick()
                            onOpenStats()
                        }
                    )
                }
            }

            // v0.8.0 临时待办：位于「今日概览」下方、习惯任务列表（含时段 / 排序栏）上方，空时整栏隐藏
            // v0.9.5：等待任务与 DataStore 设置均就绪后再渲染，避免冷启动先展开再收起闪烁
            if (!state.isLoading && state.tempTodos.isNotEmpty()) {
                item(key = "temp_todo_header") {
                    TempTodoSectionHeader(
                        todos = state.tempTodos,
                        expanded = tempTodosExpanded,
                        onToggle = {
                            haptic.tick()
                            onTempTodosExpandedChange(TempTodoCollapseRules.toggle(tempTodosExpanded))
                        },
                        onClearDone = { clearDoneTempTodosWithUndo() }
                    )
                }
                if (tempTodosExpanded) {
                    itemsIndexed(
                        items = state.tempTodos,
                        key = { _, todo -> "temp_${todo.id}" }
                    ) { _, todo ->
                        SwipeToDeleteTaskRow(
                            taskId = "temp_${todo.id}",
                            isSorting = false,
                            onDelete = { deleteTempTodoWithUndo(todo) },
                            modifier = Modifier.animateItem()
                        ) {
                            TempTodoRow(
                                todo = todo,
                                today = today,
                                onToggle = {
                                    haptic.toggle(!todo.done)
                                    onSetTempTodoDone(todo.id, !todo.done)
                                },
                                onEdit = {
                                    haptic.tick()
                                    editingTempTodo = todo
                                    showTempEditor = true
                                }
                            )
                        }
                    }
                }
            }

            // v0.8.1 与下方普通打卡任务之间加一条极简淡线（没有普通任务时不显示）
            if (!state.isLoading && state.tempTodos.isNotEmpty() && visibleTasks.isNotEmpty()) {
                item(key = "temp_todo_divider") {
                    TempTodoSectionDivider()
                }
            }

            if (showSlotBar) {
                item(key = "slot_bar") {
                    SlotFilterBar(
                        selected = activeFilter,
                        onSelect = { slot ->
                            haptic.tick()
                            slotFilter = slot
                        }
                    )
                }
            }

            if (isSorting) {
                item(key = "sort_bar") {
                    SortModeBar(
                        onDone = {
                            haptic.tick()
                            isSorting = false
                        }
                    )
                }
            }

            when {
                state.isLoading -> {
                    item(key = "loading") {
                        LoadingState()
                    }
                }

                tasks.isEmpty() -> {
                    item(key = "empty") {
                        EmptyState(hasTempTodos = state.tempTodos.isNotEmpty())
                    }
                }

                isSorting -> {
                    itemsIndexed(
                        items = tasks,
                        key = { _, task -> task.id }
                    ) { index, task ->
                        SwipeToDeleteTaskRow(
                            taskId = task.id,
                            isSorting = true,
                            onDelete = { deleteWithUndo(task) },
                            modifier = Modifier.animateItem()
                        ) {
                            TaskRow(
                                task = task,
                                today = today,
                                sortMode = true,
                                dimmed = false,
                                showSlotTag = true,
                                canMoveUp = index > 0,
                                canMoveDown = index < tasks.lastIndex,
                                onToggle = {},
                                onOpen = {},
                                onLongClick = {},
                                onMoveUp = {
                                    haptic.tick()
                                    onMoveTask(task.id, -1)
                                },
                                onMoveDown = {
                                    haptic.tick()
                                    onMoveTask(task.id, 1)
                                }
                            )
                        }
                    }
                }

                else -> {
                    itemsIndexed(
                        items = pendingTasks,
                        key = { _, task -> task.id }
                    ) { _, task ->
                        SwipeToDeleteTaskRow(
                            taskId = task.id,
                            isSorting = false,
                            onDelete = { deleteWithUndo(task) },
                            modifier = Modifier.animateItem()
                        ) {
                            TaskRow(
                                task = task,
                                today = today,
                                sortMode = false,
                                dimmed = false,
                                showSlotTag = activeFilter == null,
                                canMoveUp = false,
                                canMoveDown = false,
                                onToggle = {
                                    val target = task.dailyTarget.coerceAtLeast(1)
                                    if (target <= 1) {
                                        haptic.toggle(!task.doneOn(todayKey))
                                    } else if (task.doneOn(todayKey)) {
                                        haptic.toggle(false)
                                    } else if (task.countOn(todayKey) + 1 >= target) {
                                        haptic.toggle(true)
                                    } else {
                                        haptic.tick()
                                    }
                                    onToggleToday(task.id)
                                },
                                onOpen = { onOpenTask(task.id) },
                                onLongClick = {
                                    haptic.confirm()
                                    menuTaskId = task.id
                                },
                                onMoveUp = {},
                                onMoveDown = {}
                            )
                        }
                    }

                    if (doneGroupTasks.isNotEmpty()) {
                        item(key = "done_header") {
                            DoneGroupHeader(
                                count = doneGroupTasks.size,
                                expanded = doneExpanded,
                                onToggle = {
                                    haptic.tick()
                                    onDoneGroupExpandedChange(!doneExpanded)
                                }
                            )
                        }
                        if (doneExpanded) {
                            itemsIndexed(
                                items = doneGroupTasks,
                                key = { _, task -> "done_${task.id}" }
                            ) { _, task ->
                                SwipeToDeleteTaskRow(
                                    taskId = task.id,
                                    isSorting = false,
                                    onDelete = { deleteWithUndo(task) },
                                    modifier = Modifier.animateItem()
                                ) {
                                    TaskRow(
                                        task = task,
                                        today = today,
                                        sortMode = false,
                                        dimmed = true,
                                        showSlotTag = activeFilter == null,
                                        canMoveUp = false,
                                        canMoveDown = false,
                                        onToggle = {
                                            val target = task.dailyTarget.coerceAtLeast(1)
                                            if (target <= 1) {
                                                haptic.toggle(!task.doneOn(todayKey))
                                            } else if (task.doneOn(todayKey)) {
                                                haptic.toggle(false)
                                            } else if (task.countOn(todayKey) + 1 >= target) {
                                                haptic.toggle(true)
                                            } else {
                                                haptic.tick()
                                            }
                                            onToggleToday(task.id)
                                        },
                                        onOpen = { onOpenTask(task.id) },
                                        onLongClick = {
                                            haptic.confirm()
                                            menuTaskId = task.id
                                        },
                                        onMoveUp = {},
                                        onMoveDown = {}
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
    today: LocalDate,
    showCreate: Boolean,
    onCreate: () -> Unit,
    onSummonDock: () -> Unit
) {
    val minimal = LocalMinimalMode.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            // 上下各 4dp 的无涟漪触控留白，既补足点击高度，也让标题 / 日期视觉位置与旧版一致
            SummonTitle(
                text = "今天",
                onClick = onSummonDock,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = DakaText,
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
            )
            if (!minimal) {
                Text(
                    text = DateText.header(today),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = DakaSubText
                )
            }
        }
        // v0.7.2：「＋新建」从右下角移到页面右上角，排序时柔和隐藏
        AnimatedVisibility(
            visible = showCreate,
            enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.9f),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.92f)
        ) {
            HeaderCreateButton(
                label = "新建",
                containerColor = DakaGreen,
                contentColor = DakaOnGreen,
                contentDescription = "新建：选择任务或临时待办",
                onClick = onCreate,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun PomodoroBanner(session: PomodoroState, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        shape = RoundedCornerShape(14.dp),
        color = DakaTomatoSoft
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PomodoroIcon(
                modifier = Modifier.size(16.dp),
                color = DakaTomatoDark,
                strokeWidth = 1.8.dp
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (session.running) "专注中 · ${session.taskName}" else "已暂停 · ${session.taskName}",
                modifier = Modifier.weight(1f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = DakaTomatoDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = PomodoroNotifier.formatTime(session.remainingSeconds),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = DakaTomatoDark,
                style = DakaDisplayNumbers
            )
            Spacer(Modifier.width(4.dp))
            ChevronIcon(
                pointLeft = false,
                modifier = Modifier.size(14.dp),
                color = DakaTomatoDark,
                strokeWidth = 1.8.dp
            )
        }
    }
}

/** 首页概览卡最近倒数日微提示：标题 + 还有 / 已过天数（0 表示就是今天）。 */
private data class CountdownHint(val title: String, val primaryDays: Long)

/** 顶部「今日概览 Bento 主卡」：大号等宽进度 + 圆润进度条 + 今日专注时长 / 最近倒数日微提示；点击进入数据回顾。 */
@Composable
private fun TodayOverviewCard(
    done: Int,
    total: Int,
    focusMinutes: Int,
    countdownHint: CountdownHint?,
    onClick: () -> Unit
) {
    val target = if (total == 0) 0f else done.toFloat() / total.toFloat()
    val minimal = LocalMinimalMode.current
    val animated by animateFloatAsState(
        targetValue = target.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 420),
        label = "today_progress"
    )
    val allDone = total > 0 && done == total
    val statusLabel = when {
        total == 0 -> "今日无待办"
        allDone -> "全部完成"
        else -> "今日进度"
    }

    DakaSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "$done / $total",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = DakaText,
                    style = DakaDisplayNumbers
                )
                if (!minimal) {
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = statusLabel,
                        modifier = Modifier.padding(bottom = 5.dp),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (allDone) DakaGreenDark else DakaSubText
                    )
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        if (focusMinutes > 0) {
                            Text(
                                text = "专注 $focusMinutes 分钟",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = DakaTomatoDark,
                                style = DakaTabularNumbers
                            )
                        }
                        if (countdownHint != null) {
                            if (focusMinutes > 0) Spacer(Modifier.height(3.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CountdownIcon(
                                    modifier = Modifier.size(12.dp),
                                    color = DakaSubText,
                                    strokeWidth = 1.6.dp
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (countdownHint.primaryDays == 0L) {
                                        "${countdownHint.title} 就是今天"
                                    } else {
                                        "距${countdownHint.title} ${countdownHint.primaryDays} 天"
                                    },
                                    fontSize = 11.sp,
                                    color = DakaSubText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(DakaFieldBg)
            ) {
                if (animated > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animated)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (allDone) DakaGreenDark else DakaGreen)
                    )
                }
            }
            if (!minimal) {
                Spacer(Modifier.height(7.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "数据回顾",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaSubText
                    )
                    Spacer(Modifier.width(2.dp))
                    ChevronIcon(
                        pointLeft = false,
                        modifier = Modifier.size(11.dp),
                        color = DakaSubText,
                        strokeWidth = 1.8.dp
                    )
                }
            }
        }
    }
}

/** 智能时段筛选胶囊栏：全部 · 晨间 · 晚间 · 随时。 */
@Composable
private fun SlotFilterBar(selected: TimeSlot?, onSelect: (TimeSlot?) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        slotFilters.forEach { (slot, label) ->
            val isSelected = selected == slot
            Surface(
                onClick = { onSelect(slot) },
                shape = RoundedCornerShape(50),
                color = if (isSelected) DakaGreenSoft else DakaCard,
                border = BorderStroke(0.8.dp, if (isSelected) DakaGreen.copy(alpha = 0.35f) else DakaLine),
                modifier = Modifier.semantics { contentDescription = "时段筛选：$label" }
            ) {
                Text(
                    text = label,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) DakaGreenDark else DakaSubText
                )
            }
        }
    }
}

@Composable
private fun DoneGroupHeader(count: Int, expanded: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "已完成与免签 · $count",
            modifier = Modifier.weight(1f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = DakaSubText
        )
        ChevronIcon(
            pointLeft = false,
            modifier = Modifier
                .size(14.dp)
                .rotate(if (expanded) 90f else 0f),
            color = DakaSubText,
            strokeWidth = 1.8.dp
        )
    }
}

@Composable
private fun QuickMenuRow(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 14.dp),
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        color = DakaText
    )
}

@Composable
private fun SortModeBar(onDone: () -> Unit) {
    val minimal = LocalMinimalMode.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "调整顺序",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = DakaText
            )
            if (!minimal) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "点右侧箭头移动，自动保存",
                    fontSize = 12.sp,
                    color = DakaSubText
                )
            }
        }
        TextButton(
            onClick = onDone,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = "完成",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = DakaGreenDark
            )
        }
    }
}

/**
 * 自定义左滑删除行：横向拖动露出红色「删除」背景，超过阈值松手后滑出并删除。
 * 只有真正向左拖动（offsetX < -1f）时才绘制红底，避免未拖动时透出抗锯齿红边。
 */
@Composable
private fun SwipeToDeleteTaskRow(
    taskId: String,
    isSorting: Boolean,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptic = rememberDakaHaptic()
    var offsetX by remember(taskId) { mutableFloatStateOf(0f) }
    var widthPx by remember(taskId) { mutableFloatStateOf(0f) }
    val deleting = remember(taskId) { booleanArrayOf(false) }
    val thresholdCrossed = remember(taskId) { booleanArrayOf(false) }

    val maxRevealPx = with(density) { 104.dp.toPx() }
    val deleteThresholdPx = with(density) { 68.dp.toPx() }
    val flingVelocityPx = with(density) { 900.dp.toPx() }
    val showRedBg = offsetX < -1f

    val dragState = rememberDraggableState { delta ->
        if (!deleting[0]) {
            val next = (offsetX + delta).coerceIn(-maxRevealPx, 0f)
            if (!thresholdCrossed[0] && next <= -deleteThresholdPx) {
                thresholdCrossed[0] = true
                haptic.tick()
            } else if (thresholdCrossed[0] && next > -deleteThresholdPx) {
                thresholdCrossed[0] = false
            }
            offsetX = next
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (showRedBg) DakaError else Color.Transparent)
            .graphicsLayer {
                val fade = if (widthPx > maxRevealPx && offsetX < -maxRevealPx) {
                    ((offsetX + widthPx) / (widthPx - maxRevealPx)).coerceIn(0f, 1f)
                } else {
                    1f
                }
                alpha = fade
            }
            .onSizeChanged { widthPx = it.width.toFloat() }
    ) {
        if (showRedBg) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 26.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = "删除",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.roundToInt(), 0) }
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    enabled = !isSorting,
                    onDragStopped = { velocity ->
                        if (!deleting[0]) {
                            val shouldDelete = offsetX <= -deleteThresholdPx ||
                                velocity <= -flingVelocityPx
                            if (shouldDelete) {
                                deleting[0] = true
                                val target = if (widthPx > 0f) -widthPx else -maxRevealPx * 4f
                                scope.launch {
                                    animate(
                                        initialValue = offsetX,
                                        targetValue = target,
                                        animationSpec = tween(durationMillis = 140)
                                    ) { value, _ -> offsetX = value }
                                    onDelete()
                                }
                            } else {
                                thresholdCrossed[0] = false
                                animate(
                                    initialValue = offsetX,
                                    targetValue = 0f,
                                    initialVelocity = velocity,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                ) { value, _ -> offsetX = value }
                            }
                        }
                    }
                )
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TaskRow(
    task: HabitTask,
    today: LocalDate,
    sortMode: Boolean,
    dimmed: Boolean,
    showSlotTag: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onLongClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val palette = habitColorAt(task.colorIndex)
    val minimal = LocalMinimalMode.current
    val todayKey = DateText.key(today)
    val checkedToday = task.doneOn(todayKey)
    val skippedToday = task.skippedOn(todayKey)
    val todayCount = task.countOn(todayKey)
    val streakDays = CheckInStats.currentStreak(task, today)
    val restLabel = TaskFrequency.restLabel(task, today)
    val shape = RoundedCornerShape(18.dp)
    val subtitle = buildString {
        if (showSlotTag && task.timeSlot != TimeSlot.ANYTIME) {
            append(task.timeSlot.label)
            append(" · ")
        }
        append(restLabel ?: "连续 $streakDays 天")
    }

    val rowModifier = Modifier
        .fillMaxWidth()
        .alpha(if (dimmed) 0.72f else 1f)
        .clip(shape)
        .background(DakaCard)
        .border(BorderStroke(0.7.dp, DakaLine.copy(alpha = 0.85f)), shape)
        .then(
            if (sortMode) {
                Modifier
            } else {
                Modifier.combinedClickable(
                    onClick = onOpen,
                    onLongClick = onLongClick
                )
            }
        )
        .padding(vertical = 11.dp, horizontal = if (sortMode) 12.dp else 14.dp)

    Row(
        modifier = rowModifier,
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
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = DakaText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!minimal) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = DakaSubText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        if (sortMode) {
            SortArrowButton(
                pointsUp = true,
                enabled = canMoveUp,
                onClick = onMoveUp
            )
            Spacer(Modifier.width(2.dp))
            SortArrowButton(
                pointsUp = false,
                enabled = canMoveDown,
                onClick = onMoveDown
            )
        } else {
            CheckCircleButton(
                checked = checkedToday,
                accent = palette.accent,
                onToggle = onToggle,
                currentCount = todayCount,
                targetCount = task.dailyTarget,
                skipped = skippedToday
            )
        }
    }
}

@Composable
private fun SortArrowButton(
    pointsUp: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val tint = if (enabled) DakaGreenDark else DakaFaint.copy(alpha = 0.35f)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = if (pointsUp) "上移" else "下移" },
        contentAlignment = Alignment.Center
    ) {
        ChevronIcon(
            pointLeft = true,
            modifier = Modifier
                .size(18.dp)
                .rotate(if (pointsUp) 90f else -90f),
            color = tint,
            strokeWidth = 2.dp
        )
    }
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(24.dp),
            color = DakaGreen,
            strokeWidth = 2.5.dp
        )
    }
}

@Composable
private fun EmptyState(hasTempTodos: Boolean = false) {
    val minimal = LocalMinimalMode.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // v0.9.0：首页已有临时待办但还没有长期习惯时，上下留白收紧，避免整页空荡
            .padding(
                top = if (hasTempTodos) 36.dp else 72.dp,
                bottom = if (hasTempTodos) 36.dp else 48.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (hasTempTodos) "还没有长期打卡习惯" else "还没有任务",
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
            color = DakaText
        )
        if (!minimal) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "点右上角「新建」开始",
                fontSize = 13.sp,
                color = DakaSubText,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** v0.8.1 临时待办卡片行渐变：牡丹小鹦鹉的珊瑚红 → 暖黄 → 嫩绿。 */
private val TempTodoGradientLight = listOf(
    Color(0xFFF8D4CA),
    Color(0xFFF8E5B0),
    Color(0xFFCDE9C5)
)
private val TempTodoGradientDark = listOf(
    Color(0xFF432A25),
    Color(0xFF403821),
    Color(0xFF223C2B)
)

/** 临时待办栏与下方普通打卡任务之间的简约淡线。 */
@Composable
private fun TempTodoSectionDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 1.dp)
            .height(0.7.dp)
            .background(DakaLine.copy(alpha = 0.85f))
    )
}

/**
 * 临时待办栏标题：v0.9.3 去掉左侧小鹦鹉图标，标题文字直接对齐；
 * 点击整行折叠/展开，最右侧 ChevronIcon 随状态平滑旋转。
 * 保留未完成数量与展开态下的「清理已完成」（单独消费点击，不误触折叠）。
 */
@Composable
private fun TempTodoSectionHeader(
    todos: List<TempTodo>,
    expanded: Boolean,
    onToggle: () -> Unit,
    onClearDone: () -> Unit
) {
    val pendingCount = todos.count { !it.done }
    val doneCount = todos.size - pendingCount
    val minimal = LocalMinimalMode.current
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        label = "temp_todo_chevron"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onToggle)
            .padding(top = 6.dp, bottom = 6.dp, start = 2.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "临时待办",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = DakaText
        )
        Spacer(Modifier.weight(1f))
        if (expanded && doneCount > 0) {
            Text(
                text = "清理已完成",
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onClearDone)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = DakaSubText
            )
            Spacer(Modifier.width(2.dp))
        }
        if (!minimal) {
            Text(
                text = if (pendingCount > 0) "$pendingCount 件待完成" else "全部完成",
                fontSize = 12.sp,
                color = DakaSubText
            )
            Spacer(Modifier.width(4.dp))
        }
        ChevronIcon(
            modifier = Modifier.size(18.dp),
            rotation = rotation,
            color = DakaSubText
        )
    }
}

/**
 * 临时待办行：
 * - 固定简约线条鹦鹉图标，卡片底色为牡丹小鹦鹉的红 → 黄 → 绿三色渐变；
 * - 完成后留在原栏，文字划线变淡，点右侧圆圈可取消；
 * - 左滑可随时删除并撤销，不参与每日重置与统计。
 */
@Composable
private fun TempTodoRow(
    todo: TempTodo,
    today: LocalDate,
    onToggle: () -> Unit,
    onEdit: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    val minimal = LocalMinimalMode.current
    val done = todo.done
    val contentColor = if (done) DakaFaint else DakaText
    val metaColor = if (done) DakaFaint.copy(alpha = 0.85f) else DakaSubText
    val gradientAlpha = if (done) 0.5f else 1f
    val gradientColors = if (DakaTheme.colors.isDark) TempTodoGradientDark else TempTodoGradientLight
    val rowBrush = Brush.horizontalGradient(
        colors = gradientColors.map { it.copy(alpha = gradientAlpha) }
    )
    val metaText = buildList {
        TempTodoRules.creationLabel(todo.createdDate, today).takeIf { it.isNotBlank() }?.let { add(it) }
        todo.reminderTime?.let { add("提醒时间 $it") }
    }.joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(DakaCard)
            .background(rowBrush)
            .border(
                BorderStroke(0.7.dp, DakaLine.copy(alpha = if (done) 0.5f else 0.85f)),
                shape
            )
            // v0.9.0：整行点击进入编辑弹窗；右侧圆圈子节点会优先消费点击，不误触编辑
            .clickable(role = Role.Button, onClick = onEdit)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TempTodoIcon(
            modifier = Modifier
                .size(38.dp)
                .alpha(if (done) 0.55f else 1f)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = todo.content,
                fontSize = 15.sp,
                fontWeight = if (done) FontWeight.Normal else FontWeight.Medium,
                color = contentColor,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                lineHeight = 20.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (!minimal && metaText.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = metaText,
                    fontSize = 11.5.sp,
                    color = metaColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!minimal) {
                todo.note?.takeIf { it.isNotBlank() }?.let { note ->
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "备注：$note",
                        fontSize = 12.sp,
                        color = metaColor,
                        lineHeight = 17.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(Modifier.width(4.dp))
        CheckCircleButton(
            checked = done,
            accent = DakaGreen,
            onToggle = onToggle
        )
    }
}

/** 「＋新建」选择面板：新建任务 / 临时待办。 */
@Composable
private fun CreateChoiceDialog(
    onDismiss: () -> Unit,
    onCreateTask: () -> Unit,
    onCreateTempTodo: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        containerColor = DakaCard,
        title = {
            Text(
                text = "新建",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = DakaText
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CreateChoiceCard(
                    title = "新建任务",
                    subtitle = "长期打卡习惯 · 图标、颜色、频率与提醒",
                    leading = {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(DakaGreenSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            PlusIcon(
                                modifier = Modifier.size(19.dp),
                                color = DakaGreenDark,
                                strokeWidth = 2.2.dp
                            )
                        }
                    },
                    onClick = onCreateTask
                )
                CreateChoiceCard(
                    title = "临时待办",
                    subtitle = "容易忘记的小事 · 不参与打卡与统计",
                    leading = {
                        TempTodoIcon(modifier = Modifier.size(40.dp))
                    },
                    onClick = onCreateTempTodo
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = DakaSubText)
            }
        }
    )
}

@Composable
private fun CreateChoiceCard(
    title: String,
    subtitle: String,
    leading: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = DakaFieldBg.copy(alpha = 0.72f),
        border = BorderStroke(0.7.dp, DakaLine)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leading()
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = DakaSubText,
                    lineHeight = 17.sp
                )
            }
            Spacer(Modifier.width(6.dp))
            ChevronIcon(
                pointLeft = false,
                modifier = Modifier.size(16.dp),
                color = DakaSubText,
                strokeWidth = 1.8.dp
            )
        }
    }
}