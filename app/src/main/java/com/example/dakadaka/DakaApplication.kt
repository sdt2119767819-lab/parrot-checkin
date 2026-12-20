package com.example.dakadaka

import android.app.Application
import com.example.dakadaka.data.CheckInRepository
import com.example.dakadaka.data.DateText
import com.example.dakadaka.data.RoomCheckInRepository
import com.example.dakadaka.data.TaskExpiry
import com.example.dakadaka.data.TaskFrequency
import com.example.dakadaka.data.backup.BackupManager
import com.example.dakadaka.data.local.DakaDatabase
import com.example.dakadaka.data.local.FocusSessionEntity
import com.example.dakadaka.data.settings.DataStoreSettingsRepository
import com.example.dakadaka.data.settings.SettingsRepository
import com.example.dakadaka.pomodoro.PomodoroManager
import com.example.dakadaka.pomodoro.PomodoroNotifier
import com.example.dakadaka.reminder.ReminderNotifier
import com.example.dakadaka.reminder.ReminderScheduler
import com.example.dakadaka.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * 应用级依赖容器：数据库、仓库、设置、备份和提醒排程只创建一份。
 */
class DakaApplication : Application() {

    val database: DakaDatabase by lazy { DakaDatabase.getInstance(this) }

    val repository: CheckInRepository by lazy {
        RoomCheckInRepository(
            context = this,
            dao = database.taskDao(),
            countdownDao = database.countdownDao(),
            focusDao = database.focusDao(),
            tempTodoDao = database.tempTodoDao(),
            scheduleDao = database.scheduleDao(),
            database = database
        )
    }

    val settingsRepository: SettingsRepository by lazy {
        DataStoreSettingsRepository(this)
    }

    val backupManager: BackupManager by lazy {
        BackupManager(context = this, repository = repository)
    }

    val reminderScheduler: ReminderScheduler by lazy {
        ReminderScheduler(this)
    }

    /** 应用级后台协程作用域：专注记录落库等不需要跟随页面生命周期的写入。 */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        ReminderNotifier.ensureChannel(this)
        PomodoroNotifier.ensureChannels(this)
        PomodoroManager.restoreIfActive(this)
        WidgetUpdater.refreshAll(this)
    }

    /**
     * 番茄钟自然完成时异步写入一条专注记录。
     * 任务可能已在计时期间被删除，所以先检查任务是否存在，并用 runCatching 兜底外键异常。
     */
    fun recordFocusSession(taskId: String, minutes: Int) {
        if (taskId.isBlank() || minutes <= 0) return
        appScope.launch {
            runCatching {
                if (database.taskDao().getActiveTask(taskId) == null) return@runCatching
                database.focusDao().insert(
                    FocusSessionEntity(
                        id = UUID.randomUUID().toString(),
                        taskId = taskId,
                        date = DateText.key(DateText.today()),
                        minutes = minutes,
                        completedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    /**
     * 通知栏或桌面小组件在后台完成今日打卡后的统一收尾：
     * 写库 -> 仅当该任务今日达标(done=true)时收起单条提醒 -> 今日应打卡任务全部达标时收起汇总 -> 每次都刷新桌面小组件。
     */
    suspend fun completeTodayFromBackground(taskId: String) {
        // v0.9.2：旧通知 / 桌面小组件可能还拿着已移入回收站的任务 id，先校验正常任务再操作
        if (database.taskDao().getActiveTask(taskId) == null) {
            runCatching { reminderScheduler.cancelNotification(taskId) }
            return
        }
        val today = DateText.today()
        repository.markCheckedIn(taskId, today)
        val todayKey = DateText.key(today)
        val tasks = repository.snapshotTasks()
        val task = tasks.firstOrNull { it.id == taskId }
        if (task == null || task.doneOn(todayKey)) {
            runCatching { reminderScheduler.cancelNotification(taskId) }
        }
        val remaining = tasks.any {
            TaskExpiry.isActive(it, today) &&
                TaskFrequency.isDueOn(it, today) &&
                !it.doneOn(todayKey)
        }
        if (!remaining) {
            runCatching { ReminderNotifier.cancelSummary(this) }
        }
        // 统一刷新今日待办、倒数日、月度格子三个桌面小组件
        runCatching { WidgetUpdater.update(this) }
    }

    /** v0.9.0 通知栏「标记完成」临时待办：标完成、取消一次性闹钟与通知。 */
    suspend fun completeTempTodoFromBackground(todoId: String) {
        repository.setTempTodoDone(todoId, true)
        runCatching { reminderScheduler.cancelTempTodo(todoId) }
        runCatching { ReminderNotifier.cancelTempTodo(this, todoId) }
    }
}