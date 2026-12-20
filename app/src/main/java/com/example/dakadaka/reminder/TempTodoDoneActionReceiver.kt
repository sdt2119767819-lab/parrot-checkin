package com.example.dakadaka.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.dakadaka.DakaApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** v0.9.0 临时待办通知栏「标记完成」：后台标记完成并收起通知与一次性闹钟。 */
class TempTodoDoneActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_MARK_DONE) return
        val todoId = intent.getStringExtra(EXTRA_TEMP_TODO_ID) ?: return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = appContext as? DakaApplication ?: return@launch
                app.completeTempTodoFromBackground(todoId)
            } catch (_: Exception) {
                // 忽略，下次打开 App 仍可手动完成
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_MARK_DONE = "com.example.dakadaka.action.TEMP_TODO_MARK_DONE"
        const val EXTRA_TEMP_TODO_ID = "temp_todo_id"
    }
}