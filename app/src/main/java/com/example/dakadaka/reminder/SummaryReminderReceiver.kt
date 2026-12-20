package com.example.dakadaka.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.dakadaka.DakaApplication
import com.example.dakadaka.data.DateText
import com.example.dakadaka.data.TaskExpiry
import com.example.dakadaka.data.TaskFrequency
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.LocalTime

/** 每日未完成汇总提醒：只列出今天真正需要打卡且还没达标的任务，并把每日汇总闹钟排到下一次。 */
class SummaryReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != ReminderScheduler.ACTION_SUMMARY && action != ReminderScheduler.ACTION_SUMMARY_SNOOZE) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = appContext as? DakaApplication ?: return@launch
                val settings = app.settingsRepository.settings.first()
                val quiet = ReminderScheduler.isInDnd(settings, LocalTime.now())

                if (settings.remindersEnabled && settings.dailySummaryEnabled && !quiet) {
                    val today = DateText.today()
                    val todayKey = DateText.key(today)
                    val pendingTasks = app.repository.snapshotTasks()
                        .filter {
                            TaskExpiry.isActive(it, today) &&
                                TaskFrequency.isDueOn(it, today) &&
                                !it.doneOn(todayKey)
                        }
                    if (pendingTasks.isNotEmpty()) {
                        ReminderNotifier.showSummary(appContext, pendingTasks)
                    } else {
                        ReminderNotifier.cancelSummary(appContext)
                    }
                }

                if (action == ReminderScheduler.ACTION_SUMMARY) {
                    app.reminderScheduler.rescheduleSummary(
                        settings = settings,
                        reference = LocalDateTime.now().plusMinutes(1)
                    )
                }
            } catch (_: Exception) {
                // 后台汇总提醒失败不影响主流程
            } finally {
                pendingResult.finish()
            }
        }
    }
}