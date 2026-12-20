package com.example.dakadaka.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.dakadaka.DakaApplication

/** 通知栏点「稍后 10 分钟」：收起当前通知，并安排一次性稍后提醒。 */
class SnoozeActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SNOOZE) return
        val app = context.applicationContext as? DakaApplication ?: return
        val isSummary = intent.getBooleanExtra(EXTRA_IS_SUMMARY, false)
        if (isSummary) {
            ReminderNotifier.cancelSummary(app)
            app.reminderScheduler.scheduleSummarySnooze(ReminderScheduler.SNOOZE_MINUTES)
            return
        }
        val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
        ReminderNotifier.cancel(app, taskId)
        app.reminderScheduler.scheduleSnooze(taskId, ReminderScheduler.SNOOZE_MINUTES)
    }

    companion object {
        const val ACTION_SNOOZE = "com.example.dakadaka.action.SNOOZE"
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_IS_SUMMARY = "is_summary"
    }
}