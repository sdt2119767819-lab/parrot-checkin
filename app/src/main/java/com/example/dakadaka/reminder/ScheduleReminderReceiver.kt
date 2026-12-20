package com.example.dakadaka.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.dakadaka.DakaApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalTime

/**
 * v0.9.1 日程到点接收器（仅当前生效日程表）：
 * 1. 先按当前数据同步重排闹钟：刚触发的条目若仍生效且开启提醒，会自然排到明天的同一时刻；
 * 2. 再校验全局提醒开关、免打扰、条目仍存在且属于当前生效表并开启提醒；
 * 3. 满足条件时发本地通知，点击通知直达「日程」Tab。
 */
class ScheduleReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_SCHEDULE_REMINDER) return
        val itemId = intent.getStringExtra(ReminderScheduler.EXTRA_SCHEDULE_ITEM_ID) ?: return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = appContext as? DakaApplication ?: return@launch
                val settings = app.settingsRepository.settings.first()
                val plans = app.repository.snapshotSchedulePlans()
                // 触发后立刻重排下一次（此刻已到达/超过开始时间，下一次自动落到明天）
                runCatching { app.reminderScheduler.syncScheduleAlarms(plans, settings) }
                if (!settings.remindersEnabled) return@launch
                if (ReminderScheduler.isInDnd(settings, LocalTime.now())) return@launch
                val item = ScheduleReminderRules.activeRemindItem(plans, itemId) ?: return@launch
                ReminderNotifier.showSchedule(appContext, item)
            } catch (_: Exception) {
                // 后台提醒失败不影响主流程，下次打开 App 会重新同步
            } finally {
                pendingResult.finish()
            }
        }
    }
}