package com.example.dakadaka.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.dakadaka.DakaApplication
import com.example.dakadaka.pomodoro.PomodoroManager
import com.example.dakadaka.pomodoro.PomodoroService
import com.example.dakadaka.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 开机、应用更新、系统时间或时区变化后重新排程所有提醒。 */
class ReminderBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = appContext as? DakaApplication ?: return@launch
                runCatching {
                    val settings = app.settingsRepository.settings.first()
                    app.reminderScheduler.syncAll(
                        tasks = app.repository.snapshotTasks(),
                        settings = settings
                    )
                    // v0.9.0：只恢复触发时间仍在未来且未完成的临时待办一次性提醒
                    app.reminderScheduler.restoreTempTodoAlarms(
                        todos = app.repository.snapshotTempTodos(),
                        settings = settings
                    )
                    // v0.9.1：按当前生效日程表重排到点提醒（改时间/时区后也按新的当前时间计算）
                    app.reminderScheduler.syncScheduleAlarms(
                        plans = app.repository.snapshotSchedulePlans(),
                        settings = settings
                    )
                }
                // 系统重启/应用更新后恢复未结束的番茄钟（重新排结束闹钟并恢复前台服务）
                runCatching {
                    PomodoroManager.restoreIfActive(appContext)
                    if (PomodoroManager.state.value?.running == true) {
                        PomodoroService.start(appContext)
                    }
                }
                // 开机 / 时间或时区变更 / 包更新后刷新三个桌面小组件
                runCatching { WidgetUpdater.refreshAll(appContext) }
            } catch (_: Exception) {
                // 下次打开 App 时 ViewModel 会再次同步提醒
            } finally {
                pendingResult.finish()
            }
        }
    }
}