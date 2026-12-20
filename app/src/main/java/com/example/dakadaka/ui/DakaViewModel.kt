package com.example.dakadaka.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.dakadaka.DakaApplication
import com.example.dakadaka.data.CheckInRepository
import com.example.dakadaka.data.CountdownEvent
import com.example.dakadaka.data.CountdownRepeat
import com.example.dakadaka.data.DateText
import com.example.dakadaka.data.ExpireAction
import com.example.dakadaka.data.FocusSession
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.ScheduleItem
import com.example.dakadaka.data.ScheduleItemInput
import com.example.dakadaka.data.SchedulePlan
import com.example.dakadaka.data.TaskEditInput
import com.example.dakadaka.data.TaskExpiry
import com.example.dakadaka.data.TempTodo
import com.example.dakadaka.data.TempTodoInput
import com.example.dakadaka.data.TaskFrequency
import com.example.dakadaka.data.backup.BackupManager
import com.example.dakadaka.data.backup.BackupPayload
import com.example.dakadaka.data.settings.AppSettings
import com.example.dakadaka.data.settings.SettingsRepository
import com.example.dakadaka.data.settings.ThemeMode
import com.example.dakadaka.pomodoro.PomodoroManager
import com.example.dakadaka.pomodoro.PomodoroNotifier
import com.example.dakadaka.pomodoro.PomodoroState
import com.example.dakadaka.reminder.ReminderNotifier
import com.example.dakadaka.reminder.ReminderScheduler
import com.example.dakadaka.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** 应用的主要状态：任务列表 + 倒数日 + 今天日期 + 加载状态 + 设置项 + 番茄钟。 */
data class DakaUiState(
    val tasks: List<HabitTask> = emptyList(),
    /** v0.9.2 回收站任务（按删除时间倒序）；与正常 tasks 完全隔离。 */
    val trashedTasks: List<HabitTask> = emptyList(),
    val countdowns: List<CountdownEvent> = emptyList(),
    val focusSessions: List<FocusSession> = emptyList(),
    val tempTodos: List<TempTodo> = emptyList(),
    val schedulePlans: List<SchedulePlan> = emptyList(),
    val today: LocalDate = DateText.today(),
    val isLoading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val pomodoro: PomodoroState? = null
) {
    /** 首页展示的任务：未暂停且未过期（到期选择删除的任务在清理前也立即隐藏）。 */
    val activeTasks: List<HabitTask> get() = tasks.filter { TaskExpiry.isActive(it, today) }
    /** 手动暂停的任务。 */
    val pausedTasks: List<HabitTask> get() = tasks.filter { it.paused }
    /** 到期后自动归档的任务（只读保留，可在已暂停/已归档页恢复或删除）。 */
    val archivedTasks: List<HabitTask> get() = tasks.filter { TaskExpiry.isArchived(it, today) }
    /** 设置页「已暂停 / 已归档」管理列表。 */
    val inactiveTasks: List<HabitTask> get() = pausedTasks + archivedTasks
}

data class BackupPreviewUi(
    val fileName: String? = null,
    val exportedAt: String? = null,
    val appVersion: String? = null,
    val taskCount: Int = 0,
    val checkInCount: Int = 0,
    val countdownCount: Int = 0,
    val focusCount: Int = 0,
    val quickCount: Int = 0,
    val tempTodoCount: Int = 0,
    val schedulePlanCount: Int = 0,
    val trashedTaskCount: Int = 0
)

data class BackupUiState(
    val isBusy: Boolean = false,
    val pendingImport: BackupPreviewUi? = null,
    val message: String? = null,
    val messageIsError: Boolean = false,
    val rollbackAvailable: Boolean = false
)

class DakaViewModel(
    private val appContext: Context,
    private val repository: CheckInRepository,
    private val settingsRepository: SettingsRepository,
    private val reminderScheduler: ReminderScheduler,
    private val backupManager: BackupManager
) : ViewModel() {

    /** null 表示首帧还没从数据库读出来，用来避免空状态一闪而过。 */
    private val loadedTasks = MutableStateFlow<List<HabitTask>?>(null)
    private val loadedTrashedTasks = MutableStateFlow<List<HabitTask>>(emptyList())
    private val loadedCountdowns = MutableStateFlow<List<CountdownEvent>>(emptyList())
    private val loadedFocusSessions = MutableStateFlow<List<FocusSession>>(emptyList())
    private val loadedTempTodos = MutableStateFlow<List<TempTodo>>(emptyList())
    private val loadedSchedulePlans = MutableStateFlow<List<SchedulePlan>>(emptyList())
    private val todayFlow = MutableStateFlow(DateText.today())

    private val _backupState = MutableStateFlow(
        BackupUiState(rollbackAvailable = backupManager.hasRollback())
    )
    val backupState: StateFlow<BackupUiState> = _backupState.asStateFlow()
    private var pendingPayload: BackupPayload? = null

    val uiState: StateFlow<DakaUiState> = combine(
        combine(loadedTasks, loadedTrashedTasks) { tasks, trashed -> tasks to trashed },
        combine(loadedCountdowns, loadedTempTodos) { countdowns, tempTodos -> countdowns to tempTodos },
        combine(loadedFocusSessions, loadedSchedulePlans) { focusSessions, schedulePlans ->
            focusSessions to schedulePlans
        },
        combine(
            todayFlow,
            // v0.9.5：首帧未读到 DataStore 设置前保持 isLoading，避免首页折叠分组先展开再收起闪烁
            settingsRepository.settings
                .map { it to true }
                .onStart { emit(AppSettings() to false) }
        ) { today, loaded -> today to loaded },
        PomodoroManager.state
    ) { taskLists, countdownAndTemp, focusAndSchedule, todayAndSettings, pomodoro ->
        val (tasks, trashedTasks) = taskLists
        val (countdowns, tempTodos) = countdownAndTemp
        val (focusSessions, schedulePlans) = focusAndSchedule
        val (today, loadedSettings) = todayAndSettings
        val (settings, settingsLoaded) = loadedSettings
        DakaUiState(
            tasks = tasks.orEmpty(),
            trashedTasks = trashedTasks,
            countdowns = countdowns,
            focusSessions = focusSessions,
            tempTodos = tempTodos,
            schedulePlans = schedulePlans,
            today = today,
            isLoading = tasks == null || !settingsLoaded,
            settings = settings,
            pomodoro = pomodoro
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DakaUiState()
    )

    init {
        // 订阅数据库：任何增删改查都会自动推送新列表，并同步刷新桌面小组件
        viewModelScope.launch {
            repository.tasks
                .catch { loadedTasks.value = emptyList() }
                .collect { tasks ->
                    loadedTasks.value = tasks
                    runCatching { WidgetUpdater.refreshAll(appContext) }
                }
        }

        // 订阅回收站任务：驱动设置页入口计数与回收站页面，不参与首页 / 统计 / 提醒 / 小组件
        viewModelScope.launch {
            repository.trashedTasks
                .catch { loadedTrashedTasks.value = emptyList() }
                .collect { loadedTrashedTasks.value = it }
        }

        // 清理到期且设置为「删除」的任务（v0.9.2 起改为移入回收站；归档任务保留记录按日期隐藏）
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { repository.cleanupExpired(DateText.today()) }
            }
        }

        // 订阅倒数日列表（变化时同步刷新倒数日小组件）
        viewModelScope.launch {
            repository.countdowns
                .catch { loadedCountdowns.value = emptyList() }
                .collect {
                    loadedCountdowns.value = it
                    runCatching { WidgetUpdater.refreshAll(appContext) }
                }
        }

        // 订阅番茄钟专注记录
        viewModelScope.launch {
            repository.focusSessions
                .catch { loadedFocusSessions.value = emptyList() }
                .collect { loadedFocusSessions.value = it }
        }

        // 订阅临时待办：只驱动首页独立栏位，不参与每日重置、打卡统计或桌面小组件
        viewModelScope.launch {
            repository.tempTodos
                .catch { loadedTempTodos.value = emptyList() }
                .collect { loadedTempTodos.value = it }
        }

        // 临时待办一次性提醒与设置联动（总开关关闭时取消所有一次性闹钟；fired 记录保证不重排）
        viewModelScope.launch {
            combine(repository.tempTodos, settingsRepository.settings) { todos, settings -> todos to settings }
                .catch { }
                .collectLatest { (todos, settings) ->
                    withContext(Dispatchers.IO) {
                        runCatching { reminderScheduler.syncTempTodoAlarms(todos, settings) }
                    }
                }
        }

        // v0.9.1 日程表订阅：驱动「日程」页；同时随数据 / 提醒总开关变化重排当前生效表的到点提醒
        viewModelScope.launch {
            repository.schedulePlans
                .catch { loadedSchedulePlans.value = emptyList() }
                .collect { loadedSchedulePlans.value = it }
        }
        viewModelScope.launch {
            combine(repository.schedulePlans, settingsRepository.settings) { plans, settings -> plans to settings }
                .catch { }
                .collectLatest { (plans, settings) ->
                    withContext(Dispatchers.IO) {
                        runCatching { reminderScheduler.syncScheduleAlarms(plans, settings) }
                    }
                }
        }

        // 任务、提醒或免打扰设置变化时，自动重新安排提醒与每日汇总
        viewModelScope.launch {
            combine(
                repository.tasks,
                settingsRepository.settings
            ) { tasks, settings -> tasks to settings }
                .catch { }
                .collectLatest { (tasks, settings) ->
                    withContext(Dispatchers.IO) {
                        runCatching { reminderScheduler.syncAll(tasks, settings) }
                    }
                }
        }

        // 每 15 秒检查一次日期，跨过零点自动切到新的一天并刷新小组件
        viewModelScope.launch {
            while (true) {
                delay(15_000)
                val now = DateText.today()
                if (now != todayFlow.value) {
                    todayFlow.value = now
                    runCatching { WidgetUpdater.refreshAll(appContext) }
                    withContext(Dispatchers.IO) {
                        runCatching { repository.cleanupExpired(now) }
                    }
                }
            }
        }
    }

    /** 首页与详情页顶部圆圈共用：按计次规则推进（未满 +1，刚好满 done=true，已达标重置）。 */
    fun advanceToday(taskId: String) {
        val today = todayFlow.value
        viewModelScope.launch {
            repository.advanceCheckIn(taskId, today)
            // 前台打卡也顺手收起已经弹出来的提醒：达标就撤掉该任务通知，今日全部达标再撤汇总。
            // 用 tasks.first() 取一次最新快照，避免读到 StateFlow 里还没刷新的旧 done 状态。
            val tasks = runCatching { repository.tasks.first() }.getOrElse { loadedTasks.value.orEmpty() }
            val todayKey = DateText.key(today)
            val updated = tasks.firstOrNull { it.id == taskId }
            if (updated != null && updated.doneOn(todayKey)) {
                runCatching { reminderScheduler.cancelNotification(taskId) }
                val dueTasks = tasks.filter { TaskFrequency.isDueOn(it, today) }
                if (dueTasks.isNotEmpty() && dueTasks.all { it.doneOn(todayKey) }) {
                    runCatching { ReminderNotifier.cancelSummary(appContext) }
                }
            }
        }
    }

    /** 月历单击：未达标直接达标，已达标取消并保留随笔。 */
    fun toggleDate(taskId: String, date: LocalDate) {
        viewModelScope.launch { repository.toggleCheckIn(taskId, date) }
    }

    /** 为任意有效日期（今天或历史）补标 / 取消请假（单日记录弹窗使用）。 */
    fun setSkippedOnDate(taskId: String, date: LocalDate, skipped: Boolean) {
        viewModelScope.launch {
            repository.setSkipped(taskId, date, skipped)
            if (date == todayFlow.value) {
                val tasks = runCatching { repository.tasks.first() }.getOrElse { loadedTasks.value.orEmpty() }
                val todayKey = DateText.key(date)
                if (skipped) {
                    runCatching { reminderScheduler.cancelNotification(taskId) }
                    val dueTasks = tasks.filter { TaskFrequency.isDueOn(it, date) }
                    if (dueTasks.all { it.doneOn(todayKey) }) {
                        runCatching { ReminderNotifier.cancelSummary(appContext) }
                    }
                }
            }
            runCatching { WidgetUpdater.refreshAll(appContext) }
        }
    }

    /**
     * 请假 / 取消请假（跳过今天，不断签）。
     * 请假后立即收起该任务的提醒通知；今日应打卡任务全部达标时一并收起每日汇总；刷新全部桌面小组件。
     */
    fun setSkippedToday(taskId: String, skipped: Boolean) {
        val today = todayFlow.value
        viewModelScope.launch {
            repository.setSkipped(taskId, today, skipped)
            val tasks = runCatching { repository.tasks.first() }.getOrElse { loadedTasks.value.orEmpty() }
            val todayKey = DateText.key(today)
            if (skipped) {
                runCatching { reminderScheduler.cancelNotification(taskId) }
                val dueTasks = tasks.filter { TaskFrequency.isDueOn(it, today) }
                if (dueTasks.all { it.doneOn(todayKey) }) {
                    runCatching { ReminderNotifier.cancelSummary(appContext) }
                }
            }
            runCatching { WidgetUpdater.refreshAll(appContext) }
        }
    }

    fun updateCheckInNote(taskId: String, date: LocalDate, note: String?) {
        viewModelScope.launch { repository.updateCheckInNote(taskId, date, note) }
    }

    fun setCheckInCount(taskId: String, date: LocalDate, count: Int) {
        viewModelScope.launch { repository.setCheckInCount(taskId, date, count) }
    }

    fun addTask(input: TaskEditInput) {
        viewModelScope.launch { repository.addTask(input) }
    }

    fun updateTask(id: String, input: TaskEditInput) {
        viewModelScope.launch {
            repository.updateTask(id, input)
            if (input.paused) runCatching { reminderScheduler.cancelNotification(id) }
            if (input.paused) abandonPomodoroIfTask(id)
        }
    }

    /** 暂停 / 恢复任务：暂停后首页隐藏、不再提醒，打卡记录保留。 */
    fun setTaskPaused(taskId: String, paused: Boolean) {
        viewModelScope.launch {
            repository.setPaused(taskId, paused)
            if (paused) {
                runCatching { reminderScheduler.cancelNotification(taskId) }
                abandonPomodoroIfTask(taskId)
            }
        }
    }

    /** 到期归档的任务点「恢复为永久」：清空有效期并回到首页。 */
    fun restoreArchivedTask(taskId: String) {
        val task = loadedTasks.value?.firstOrNull { it.id == taskId } ?: return
        viewModelScope.launch {
            repository.updateTask(
                taskId,
                TaskEditInput(
                    name = task.name,
                    emoji = task.emoji,
                    colorIndex = task.colorIndex,
                    reminderTime = task.reminderTime,
                    reminderMessage = task.reminderMessage,
                    paused = false,
                    durationDays = null,
                    expireAction = ExpireAction.ARCHIVE,
                    frequencyType = task.frequencyType,
                    frequencyValue = task.frequencyValue,
                    dailyTarget = task.dailyTarget,
                    timeSlot = task.timeSlot
                )
            )
        }
    }

    fun deleteTask(task: HabitTask) {
        viewModelScope.launch {
            abandonPomodoroIfTask(task.id)
            repository.deleteTask(task.id)
            runCatching { reminderScheduler.cancelTask(task.id) }
            runCatching { reminderScheduler.cancelNotification(task.id) }
        }
    }

    /** v0.9.2 回收站：恢复单个任务（已过期 DELETE 会由仓库自动转永久）。 */
    fun restoreFromTrash(taskId: String) {
        viewModelScope.launch { repository.restoreFromTrash(taskId) }
    }

    /** v0.9.2 回收站：批量恢复所选任务。 */
    fun restoreFromTrash(taskIds: List<String>) {
        viewModelScope.launch { repository.restoreFromTrash(taskIds) }
    }

    fun permanentlyDeleteTrashedTask(taskId: String) {
        viewModelScope.launch { repository.permanentlyDeleteTrashedTask(taskId) }
    }

    fun permanentlyDeleteTrashedTasks(taskIds: List<String>) {
        viewModelScope.launch { repository.permanentlyDeleteTrashedTasks(taskIds) }
    }

    fun permanentlyDeleteAllTrashed() {
        viewModelScope.launch { repository.permanentlyDeleteAllTrashed() }
    }

    // ---------- 番茄钟 ----------

    fun startPomodoro(task: HabitTask, minutes: Int) {
        PomodoroManager.start(appContext, task, minutes)
    }

    fun pausePomodoro() = PomodoroManager.pause(appContext)

    fun resumePomodoro() = PomodoroManager.resume(appContext)

    fun abandonPomodoro() = PomodoroManager.abandon(appContext)

    fun tryApplyPomodoroDnd() = PomodoroManager.tryApplyDndIfGranted(appContext)

    private fun abandonPomodoroIfTask(taskId: String) {
        if (PomodoroManager.state.value?.taskId == taskId) {
            PomodoroManager.abandon(appContext)
        }
    }

    // ---------- 倒数日 ----------

    fun addCountdown(title: String, anchorDate: LocalDate, repeat: CountdownRepeat, colorIndex: Int) {
        viewModelScope.launch { repository.addCountdown(title, anchorDate, repeat, colorIndex) }
    }

    fun updateCountdown(
        id: String,
        title: String,
        anchorDate: LocalDate,
        repeat: CountdownRepeat,
        colorIndex: Int
    ) {
        viewModelScope.launch { repository.updateCountdown(id, title, anchorDate, repeat, colorIndex) }
    }

    fun deleteCountdown(id: String) {
        viewModelScope.launch { repository.deleteCountdown(id) }
    }

    fun restoreTask(task: HabitTask) {
        viewModelScope.launch { repository.restoreTask(task) }
    }

    fun moveTask(taskId: String, direction: Int) {
        viewModelScope.launch { repository.moveTask(taskId, direction) }
    }

    // ---------- 临时待办 ----------

    fun addTempTodo(input: TempTodoInput) {
        viewModelScope.launch {
            val created = repository.addTempTodo(input)
            if (created != null) syncTempTodoAlarm(created.id)
        }
    }

    /** v0.9.0 编辑临时待办：保存后清除该条 fired 标记并按（可能改过的）提醒时间重排。 */
    fun updateTempTodo(id: String, input: TempTodoInput) {
        viewModelScope.launch {
            val updated = repository.updateTempTodo(id, input) ?: return@launch
            runCatching { reminderScheduler.forgetTempTodoFired(id) }
            if (updated.reminderTime == null || updated.done) {
                runCatching { reminderScheduler.cancelTempTodo(id) }
            } else {
                syncTempTodoAlarm(id)
            }
        }
    }

    fun setTempTodoDone(id: String, done: Boolean) {
        viewModelScope.launch {
            repository.setTempTodoDone(id, done)
            if (done) {
                runCatching { reminderScheduler.cancelTempTodo(id) }
            } else {
                syncTempTodoAlarm(id)
            }
        }
    }

    fun deleteTempTodo(todo: TempTodo) {
        viewModelScope.launch {
            runCatching { reminderScheduler.cancelTempTodo(todo.id) }
            repository.deleteTempTodo(todo.id)
        }
    }

    fun restoreTempTodo(todo: TempTodo) {
        viewModelScope.launch {
            repository.restoreTempTodo(todo)
            syncTempTodoAlarm(todo.id)
        }
    }

    /** v0.9.0 批量删除已完成临时待办：先撤销各自的一次性闹钟与通知，再统一删除。 */
    fun deleteTempTodos(todos: List<TempTodo>) {
        if (todos.isEmpty()) return
        viewModelScope.launch {
            todos.forEach { todo -> runCatching { reminderScheduler.cancelTempTodo(todo.id) } }
            repository.deleteTempTodos(todos.map { it.id })
        }
    }

    /** v0.9.0 撤销批量删除：原样恢复后重新同步各自的提醒。 */
    fun restoreTempTodos(todos: List<TempTodo>) {
        if (todos.isEmpty()) return
        viewModelScope.launch {
            todos.forEach { todo ->
                repository.restoreTempTodo(todo)
                syncTempTodoAlarm(todo.id)
            }
        }
    }

    /** 从数据库读取最新一条临时待办并按当前设置同步它的提醒。 */
    private suspend fun syncTempTodoAlarm(id: String) {
        runCatching {
            val latest = repository.snapshotTempTodos().firstOrNull { it.id == id } ?: return@runCatching
            val settings = settingsRepository.settings.first()
            withContext(Dispatchers.IO) { reminderScheduler.rescheduleTempTodo(latest, settings) }
        }
    }

    // ---------- 日程表（v0.9.1） ----------

    fun addSchedulePlan(name: String) {
        viewModelScope.launch { repository.addSchedulePlan(name) }
    }

    /** 新建表并直接添加第一条安排（「创建日程表」后立即进入编辑时可用）。 */
    fun addSchedulePlanWithItem(name: String, input: ScheduleItemInput) {
        viewModelScope.launch {
            val plan = repository.addSchedulePlan(name) ?: return@launch
            repository.addScheduleItem(plan.id, input)
        }
    }

    /** 生成一份简洁的工作日示例日程（空状态的可选快捷入口）。 */
    fun createSampleWorkdayPlan() {
        viewModelScope.launch {
            val plan = repository.addSchedulePlan("工作日") ?: return@launch
            val samples = listOf(
                ScheduleItemInput(title = "晨间学习", startTime = "09:00", endTime = "10:00", colorIndex = 0),
                ScheduleItemInput(title = "午饭", startTime = "12:00", endTime = "13:00", colorIndex = 2),
                ScheduleItemInput(title = "下午专注", startTime = "14:00", endTime = "17:30", colorIndex = 1),
                ScheduleItemInput(title = "复盘与整理", startTime = "22:00", endTime = "22:30", colorIndex = 3)
            )
            samples.forEach { input -> repository.addScheduleItem(plan.id, input) }
        }
    }

    fun renameSchedulePlan(id: String, name: String) {
        viewModelScope.launch { repository.renameSchedulePlan(id, name) }
    }

    fun duplicateSchedulePlan(id: String) {
        viewModelScope.launch { repository.duplicateSchedulePlan(id) }
    }

    fun deleteSchedulePlan(id: String) {
        viewModelScope.launch { repository.deleteSchedulePlan(id) }
    }

    fun setActiveSchedulePlan(id: String) {
        viewModelScope.launch { repository.setActiveSchedulePlan(id) }
    }

    fun addScheduleItem(planId: String, input: ScheduleItemInput) {
        viewModelScope.launch { repository.addScheduleItem(planId, input) }
    }

    fun updateScheduleItem(id: String, input: ScheduleItemInput) {
        viewModelScope.launch { repository.updateScheduleItem(id, input) }
    }

    fun deleteScheduleItem(item: ScheduleItem) {
        viewModelScope.launch { repository.deleteScheduleItem(item.id) }
    }

    fun restoreScheduleItem(item: ScheduleItem) {
        viewModelScope.launch { repository.restoreScheduleItem(item) }
    }

    // ---------- 设置 ----------

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setHapticEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHapticEnabled(enabled) }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setRemindersEnabled(enabled) }
    }

    fun setDailySummaryEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDailySummaryEnabled(enabled) }
    }

    fun setDailySummaryTime(time: String) {
        viewModelScope.launch { settingsRepository.setDailySummaryTime(time) }
    }

    fun setDndEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDndEnabled(enabled) }
    }

    fun setDndStart(time: String) {
        viewModelScope.launch { settingsRepository.setDndStart(time) }
    }

    fun setDndEnd(time: String) {
        viewModelScope.launch { settingsRepository.setDndEnd(time) }
    }

    /** v0.9.7：默认常驻底部导航；开启后隐藏，可连点左上角标题 3 次临时打开。 */
    fun setHideBottomDock(hidden: Boolean) {
        viewModelScope.launch { settingsRepository.setHideBottomDock(hidden) }
    }

    /** v0.9.4：极简模式开关，全站通过 LocalMinimalMode 实时生效。 */
    fun setMinimalMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setMinimalMode(enabled) }
    }

    /** v0.9.5：国产 ROM 后台高耗电 / 自启动手动确认。 */
    fun setOemKeepAliveConfirmed(confirmed: Boolean) {
        viewModelScope.launch { settingsRepository.setOemKeepAliveConfirmed(confirmed) }
    }

    /** v0.9.5：实时跳秒开关；同步写镜像供后台 Service 无阻塞读取，运行中立即刷新常驻通知。 */
    fun setPomodoroLiveChronometer(enabled: Boolean) {
        PomodoroNotifier.syncLiveChronometer(appContext, enabled)
        PomodoroManager.refreshOngoingNotification(appContext)
        viewModelScope.launch { settingsRepository.setPomodoroLiveChronometer(enabled) }
    }

    /** v0.9.5：首页临时待办折叠状态持久化。 */
    fun setHomeTempTodosExpanded(expanded: Boolean) {
        viewModelScope.launch { settingsRepository.setHomeTempTodosExpanded(expanded) }
    }

    /** v0.9.5：首页已完成与免签折叠状态持久化。 */
    fun setHomeDoneGroupExpanded(expanded: Boolean) {
        viewModelScope.launch { settingsRepository.setHomeDoneGroupExpanded(expanded) }
    }

    /** v0.9.7：一站式核心权限引导完成标记，避免每次打开 App 反复打扰。 */
    fun setPermissionOnboardingDone(done: Boolean) {
        viewModelScope.launch { settingsRepository.setPermissionOnboardingDone(done) }
    }

    fun sendTestReminder() {
        ReminderNotifier.showTest(appContext)
    }

    /** 从系统设置返回后重新排程（例如刚授予了精确闹钟权限）。 */
    fun rescheduleReminders() {
        viewModelScope.launch {
            runCatching {
                val tasks = loadedTasks.value ?: repository.snapshotTasks().also { loadedTasks.value = it }
                val settings = settingsRepository.settings.first()
                val tempTodos = repository.snapshotTempTodos()
                val schedulePlans = repository.snapshotSchedulePlans()
                withContext(Dispatchers.IO) {
                    reminderScheduler.syncAll(tasks, settings)
                    reminderScheduler.syncTempTodoAlarms(tempTodos, settings)
                    reminderScheduler.syncScheduleAlarms(schedulePlans, settings)
                }
            }
        }
    }

    // ---------- 备份导出 / 导入 ----------

    fun exportBackup(uri: Uri) {
        if (_backupState.value.isBusy) return
        _backupState.update { it.copy(isBusy = true, message = null) }
        viewModelScope.launch {
            runCatching { backupManager.exportTo(uri) }
                .onSuccess { summary ->
                    // v0.9.0：导出成功后记录「上次备份」时间，供设置页展示与防丢提醒
                    runCatching { settingsRepository.setLastBackupAt(System.currentTimeMillis()) }
                    _backupState.update {
                        it.copy(
                            isBusy = false,
                            message = backupSummaryMessage(
                                prefix = "已导出备份",
                                taskCount = summary.taskCount,
                                checkInCount = summary.checkInCount,
                                countdownCount = summary.countdownCount,
                                focusCount = summary.focusSessionCount,
                                tempTodoCount = summary.tempTodoCount,
                                schedulePlanCount = summary.schedulePlanCount,
                                trashedTaskCount = summary.trashedTaskCount
                            ),
                            messageIsError = false
                        )
                    }
                }
                .onFailure { error ->
                    _backupState.update {
                        it.copy(
                            isBusy = false,
                            message = "导出失败：${error.friendlyMessage()}",
                            messageIsError = true
                        )
                    }
                }
        }
    }

    fun prepareImport(uri: Uri, fileName: String? = null) {
        if (_backupState.value.isBusy) return
        _backupState.update { it.copy(isBusy = true, message = null) }
        viewModelScope.launch {
            runCatching { backupManager.readFrom(uri) }
                .onSuccess { payload ->
                    pendingPayload = payload
                    _backupState.update {
                        BackupUiState(
                            isBusy = false,
                            pendingImport = BackupPreviewUi(
                                fileName = fileName,
                                exportedAt = payload.exportedAt.takeIf { value -> value.isNotBlank() },
                                appVersion = payload.appVersion,
                                taskCount = payload.tasks.size,
                                checkInCount = payload.checkInCount,
                                countdownCount = payload.countdownCount,
                                focusCount = payload.focusSessionCount,
                                tempTodoCount = payload.tempTodoCount,
                                schedulePlanCount = payload.schedulePlanCount,
                                trashedTaskCount = payload.trashedTaskCount
                            )
                        )
                    }
                }
                .onFailure { error ->
                    pendingPayload = null
                    _backupState.update {
                        it.copy(
                            isBusy = false,
                            pendingImport = null,
                            message = "导入失败：${error.friendlyMessage()}",
                            messageIsError = true
                        )
                    }
                }
        }
    }

    fun confirmImport() {
        val payload = pendingPayload ?: return
        if (_backupState.value.isBusy) return
        _backupState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            runCatching { backupManager.restore(payload) }
                .onSuccess { summary ->
                    pendingPayload = null
                    runCatching { WidgetUpdater.refreshAll(appContext) }
                    // v0.9.0：恢复成功后按导入的未完成临时待办重新安排一次性提醒
                    runCatching {
                        val settings = settingsRepository.settings.first()
                        withContext(Dispatchers.IO) {
                            reminderScheduler.resyncTempTodoAlarms(repository.snapshotTempTodos(), settings)
                            reminderScheduler.syncScheduleAlarms(repository.snapshotSchedulePlans(), settings)
                        }
                    }
                    _backupState.value = BackupUiState(
                        message = backupSummaryMessage(
                            prefix = "已恢复",
                            taskCount = summary.taskCount,
                            checkInCount = summary.checkInCount,
                            countdownCount = summary.countdownCount,
                            focusCount = summary.focusSessionCount,
                            tempTodoCount = summary.tempTodoCount,
                            schedulePlanCount = summary.schedulePlanCount,
                            trashedTaskCount = summary.trashedTaskCount
                        ),
                        messageIsError = false,
                        rollbackAvailable = true
                    )
                }
                .onFailure { error ->
                    pendingPayload = null
                    _backupState.update {
                        it.copy(
                            isBusy = false,
                            pendingImport = null,
                            message = "恢复失败：${error.friendlyMessage()}",
                            messageIsError = true
                        )
                    }
                }
        }
    }

    fun cancelImport() {
        pendingPayload = null
        _backupState.update { it.copy(pendingImport = null) }
    }

    fun restoreRollback() {
        if (_backupState.value.isBusy) return
        _backupState.update { it.copy(isBusy = true, message = null) }
        viewModelScope.launch {
            runCatching { backupManager.restoreRollback() }
                .onSuccess { summary ->
                    runCatching { WidgetUpdater.refreshAll(appContext) }
                    // v0.9.0：撤销恢复同样重排临时待办一次性提醒
                    runCatching {
                        val settings = settingsRepository.settings.first()
                        withContext(Dispatchers.IO) {
                            reminderScheduler.resyncTempTodoAlarms(repository.snapshotTempTodos(), settings)
                            reminderScheduler.syncScheduleAlarms(repository.snapshotSchedulePlans(), settings)
                        }
                    }
                    _backupState.value = BackupUiState(
                        message = backupSummaryMessage(
                            prefix = "已撤销恢复",
                            taskCount = summary.taskCount,
                            checkInCount = summary.checkInCount,
                            countdownCount = summary.countdownCount,
                            focusCount = summary.focusSessionCount,
                            tempTodoCount = summary.tempTodoCount,
                            schedulePlanCount = summary.schedulePlanCount,
                            trashedTaskCount = summary.trashedTaskCount
                        ),
                        messageIsError = false,
                        rollbackAvailable = backupManager.hasRollback()
                    )
                }
                .onFailure { error ->
                    _backupState.update {
                        it.copy(
                            isBusy = false,
                            message = "撤销恢复失败：${error.friendlyMessage()}",
                            messageIsError = true,
                            rollbackAvailable = backupManager.hasRollback()
                        )
                    }
                }
        }
    }

    fun clearBackupMessage() {
        _backupState.update { it.copy(message = null) }
    }

    private fun Throwable.friendlyMessage(): String =
        message?.takeIf { it.isNotBlank() } ?: "请重试"

    /** 导出 / 恢复 / 回滚提示文案；有专注记录 / 临时待办 / 日程表 / 回收站任务时附带显示条数。 */
    private fun backupSummaryMessage(
        prefix: String,
        taskCount: Int,
        checkInCount: Int,
        countdownCount: Int,
        focusCount: Int,
        tempTodoCount: Int = 0,
        schedulePlanCount: Int = 0,
        trashedTaskCount: Int = 0
    ): String = buildString {
        append("$prefix：$taskCount 个任务，$checkInCount 条打卡记录，$countdownCount 个倒数日")
        if (focusCount > 0) append("，$focusCount 条专注记录")
        if (tempTodoCount > 0) append("，$tempTodoCount 条临时待办")
        if (schedulePlanCount > 0) append("，$schedulePlanCount 张日程表")
        if (trashedTaskCount > 0) append("，$trashedTaskCount 个回收站任务")
    }

    companion object {
        fun factory(app: DakaApplication): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                DakaViewModel(
                    appContext = app.applicationContext,
                    repository = app.repository,
                    settingsRepository = app.settingsRepository,
                    reminderScheduler = app.reminderScheduler,
                    backupManager = app.backupManager
                )
            }
        }
    }
}