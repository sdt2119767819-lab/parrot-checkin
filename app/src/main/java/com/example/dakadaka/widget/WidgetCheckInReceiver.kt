package com.example.dakadaka.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.dakadaka.DakaApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 小组件上点圆圈：直接记为今天已打卡，并和通知栏打卡走同一套收尾同步。 */
class WidgetCheckInReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_WIDGET_CHECK_IN) return
        val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val app = appContext as? DakaApplication ?: return@launch
                app.completeTodayFromBackground(taskId)
            } catch (_: Exception) {
                // 忽略，打开 App 后仍可手动打卡
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_WIDGET_CHECK_IN = "com.example.dakadaka.action.WIDGET_CHECK_IN"
        const val EXTRA_TASK_ID = "task_id"
    }
}