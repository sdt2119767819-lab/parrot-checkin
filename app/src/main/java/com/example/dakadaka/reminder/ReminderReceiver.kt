package com.example.dakadaka.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.dakadaka.DakaApplication
import com.example.dakadaka.data.CheckInNote
import com.example.dakadaka.data.CheckInRecord
import com.example.dakadaka.data.DateText
import com.example.dakadaka.data.ExpireAction
import com.example.dakadaka.data.FrequencyType
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.TaskFrequency
import com.example.dakadaka.data.TimeSlot
import com.example.dakadaka.data.local.CheckInEntity
import com.example.dakadaka.data.local.TaskEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * 每日提醒闹钟（以及「稍后 10 分钟」的一次性闹钟）：
 * 只在任务今天需要打卡（按频率判断）、尚未达标、未暂停、未过期、提醒总开关开启且不在免打扰时段时发通知。
 * 每日提醒响过之后，把下一次闹钟排到明天。
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != ReminderScheduler.ACTION_REMINDER && action != ReminderScheduler.ACTION_SNOOZE) return
        val taskId = intent.getStringExtra(ReminderScheduler.EXTRA_TASK_ID) ?: return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = appContext as? DakaApplication ?: return@launch
                val settings = app.settingsRepository.settings.first()
                val dao = app.database.taskDao()
                val task = dao.getActiveTask(taskId)
                val today = DateText.today()
                val todayKey = DateText.key(today)
                // 只查询当前任务的打卡记录，用于判断今天是否已达标与每周配额是否已满
                val checkIns = if (task != null) dao.getCheckInsForTask(taskId) else emptyList()
                val alreadyChecked = checkIns.any { it.date == todayKey && it.done }
                val quiet = ReminderScheduler.isInDnd(settings, LocalTime.now())
                // 完整映射当日记录（含 skipped 与 done），保证后台闹钟能识别「今日已请假」并静默跳过
                val domainTask = task?.let { entity ->
                    entity.toDomain(checkIns.toRecords())
                }

                val shouldNotify = domainTask != null &&
                    TaskFrequency.isDueOn(domainTask, today) &&
                    settings.remindersEnabled &&
                    !alreadyChecked &&
                    !quiet &&
                    (action == ReminderScheduler.ACTION_SNOOZE || task?.reminderTime != null)

                if (shouldNotify) {
                    ReminderNotifier.show(
                        context = appContext,
                        taskId = task.id,
                        name = task.name,
                        emoji = task.emoji,
                        reminderTime = task.reminderTime,
                        reminderMessage = task.reminderMessage
                    )
                }

                if (action == ReminderScheduler.ACTION_REMINDER) {
                    // 只重排当前触发的任务；直接由 TaskEntity 构造轻量 HabitTask，避免全表扫描 check_ins
                    if (task == null) {
                        app.reminderScheduler.cancelTask(taskId)
                    } else {
                        val reference = LocalDateTime.now().plusMinutes(1)
                        app.reminderScheduler.rescheduleTask(task.toLightweightTask(), settings, reference)
                    }
                }
            } catch (_: Exception) {
                // 后台提醒失败不影响主流程
            } finally {
                pendingResult.finish()
            }
        }
    }

    /** 提醒展示与今天是否到期判断用的领域对象（带完整打卡记录，含请假标记）。 */
    private fun TaskEntity.toDomain(records: Map<String, CheckInRecord>): HabitTask = HabitTask(
        id = id,
        name = name,
        emoji = emoji,
        colorIndex = colorIndex,
        createdDate = createdDate,
        checkIns = records.values.filter { it.done }.map { it.date }.toSet(),
        sortOrder = sortOrder,
        reminderTime = reminderTime,
        reminderMessage = reminderMessage,
        paused = paused,
        endDate = endDate,
        expireAction = ExpireAction.fromStorage(expireAction),
        frequencyType = FrequencyType.fromStorage(frequencyType),
        frequencyValue = frequencyValue,
        dailyTarget = dailyTarget,
        checkInRecords = records,
        timeSlot = TimeSlot.fromStorage(timeSlot),
        deletedAt = deletedAt
    )

    /** 把数据库打卡行映射为领域记录；done 与 skipped 互斥。 */
    private fun List<CheckInEntity>.toRecords(): Map<String, CheckInRecord> =
        mapNotNull { row ->
            if (DateText.parse(row.date) == null) return@mapNotNull null
            val done = row.done
            row.date to CheckInRecord(
                date = row.date,
                count = row.count.coerceAtLeast(0),
                done = done,
                note = CheckInNote.normalize(row.note),
                skipped = row.skipped && !done
            )
        }.toMap()

    /** 只用于重排下一次闹钟的轻量转换，不需要查询打卡记录。 */
    private fun TaskEntity.toLightweightTask(): HabitTask = HabitTask(
        id = id,
        name = name,
        emoji = emoji,
        colorIndex = colorIndex,
        createdDate = createdDate,
        sortOrder = sortOrder,
        reminderTime = reminderTime,
        reminderMessage = reminderMessage,
        paused = paused,
        endDate = endDate,
        expireAction = ExpireAction.fromStorage(expireAction),
        frequencyType = FrequencyType.fromStorage(frequencyType),
        frequencyValue = frequencyValue,
        dailyTarget = dailyTarget,
        timeSlot = TimeSlot.fromStorage(timeSlot),
        deletedAt = deletedAt
    )
}