package com.example.dakadaka.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.dakadaka.DakaApplication
import com.example.dakadaka.data.toTempTodo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalTime

/**
 * v0.9.0 临时待办一次性到点接收器：
 * 1. 先清除持久化触发映射并记入 fired（即使后续被免打扰/已删除吞掉，也不会重排，严格一次性）；
 * 2. 再读取待办，若已删除 / 已完成 / 提醒总开关关闭 / 处于免打扰则静默忽略；
 * 3. 否则发一条带「标记完成」按钮的本地通知。
 */
class TempTodoReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_TEMP_TODO_REMINDER) return
        val todoId = intent.getStringExtra(ReminderScheduler.EXTRA_TEMP_TODO_ID) ?: return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = appContext as? DakaApplication ?: return@launch
                // 严格一次性：到点立即消费映射，绝不跨天重复
                app.reminderScheduler.consumeTempTodoAlarm(todoId)
                val settings = app.settingsRepository.settings.first()
                val entity = app.database.tempTodoDao().getTodo(todoId)
                val quiet = ReminderScheduler.isInDnd(settings, LocalTime.now())
                if (TempTodoReminderRules.shouldNotifyOnFire(
                        todoExists = entity != null,
                        todoDone = entity?.done == true,
                        remindersEnabled = settings.remindersEnabled,
                        inDnd = quiet
                    )
                ) {
                    val todo = entity?.toTempTodo()
                    if (todo != null && todo.content.isNotBlank()) {
                        ReminderNotifier.showTempTodo(appContext, todo)
                    }
                }
            } catch (_: Exception) {
                // 后台提醒失败不影响主流程
            } finally {
                pendingResult.finish()
            }
        }
    }
}