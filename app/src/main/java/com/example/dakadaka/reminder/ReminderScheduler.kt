package com.example.dakadaka.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.edit
import androidx.core.net.toUri
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.ReminderTime
import com.example.dakadaka.data.SchedulePlan
import com.example.dakadaka.data.TaskExpiry
import com.example.dakadaka.data.TempTodo
import com.example.dakadaka.data.settings.AppSettings
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * 为每个设置了提醒时间的任务安排每日闹钟，同时负责每日汇总提醒和「稍后 10 分钟」。
 * 记录已排程的任务 id，任务删除、暂停、取消提醒或关闭提醒总开关时能把旧闹钟一并取消。
 */
class ReminderScheduler(context: Context) {

    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(AlarmManager::class.java)
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun syncAll(
        tasks: List<HabitTask>,
        settings: AppSettings,
        reference: LocalDateTime = LocalDateTime.now()
    ) {
        syncTaskAlarms(tasks, settings.remindersEnabled, reference)
        syncSummaryAlarm(settings, reference)
    }

    /**
     * 只重排单个任务的每日提醒，不影响同一分钟/下一分钟的其他任务。
     * 任务已暂停、已过期、关闭了提醒或没有提醒时间时，只取消该任务自己的闹钟。
     */
    fun rescheduleTask(
        task: HabitTask,
        settings: AppSettings,
        reference: LocalDateTime = LocalDateTime.now()
    ) {
        val triggerAt = nextTaskTriggerMillis(task, settings, reference)
        if (triggerAt == null) {
            cancelTask(task.id)
            return
        }
        scheduleAlarm(
            buildTaskPendingIntent(task.id, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            triggerAt
        )
        addScheduledId(task.id)
    }

    /** 按任务 id 取消每日提醒与稍后提醒，并从已排程集合里移除。 */
    fun cancelTask(taskId: String) {
        cancelTaskAlarm(taskId)
        cancelSnoozeAlarm(taskId)
        removeScheduledId(taskId)
    }

    /** 兼容旧调用：只同步任务提醒（不含汇总与免打扰设置）。 */
    fun syncAll(
        tasks: List<HabitTask>,
        masterEnabled: Boolean,
        reference: LocalDateTime = LocalDateTime.now()
    ) {
        syncAll(tasks, AppSettings(remindersEnabled = masterEnabled), reference)
    }

    private fun syncTaskAlarms(
        tasks: List<HabitTask>,
        masterEnabled: Boolean,
        reference: LocalDateTime
    ) {
        val today = reference.toLocalDate()
        val desired = if (masterEnabled) {
            tasks
                .filter {
                    TaskExpiry.isActive(it, today) &&
                        ReminderTime.parse(it.reminderTime) != null
                }
                .associateBy { it.id }
        } else {
            emptyMap()
        }

        val previous = prefs.getStringSet(KEY_IDS, emptySet()).orEmpty().toSet()
        (previous - desired.keys).forEach { id ->
            cancelTaskAlarm(id)
            cancelSnoozeAlarm(id)
        }

        desired.values.forEach { task ->
            val time = ReminderTime.parse(task.reminderTime)
            if (time == null) {
                cancelTaskAlarm(task.id)
            } else {
                scheduleAlarm(
                    buildTaskPendingIntent(task.id, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
                    nextTriggerMillis(time, reference)
                )
            }
        }

        prefs.edit { putStringSet(KEY_IDS, HashSet(desired.keys)) }
    }

    private fun syncSummaryAlarm(settings: AppSettings, reference: LocalDateTime) {
        val time = ReminderTime.parse(settings.dailySummaryTime)
        if (!settings.remindersEnabled || !settings.dailySummaryEnabled || time == null) {
            cancelAlarm(buildSummaryPendingIntent(PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE))
            cancelAlarm(buildSummarySnoozePendingIntent(PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE))
            return
        }
        scheduleAlarm(
            buildSummaryPendingIntent(PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            nextTriggerMillis(time, reference)
        )
        // 旧的汇总稍后提醒不应该跨天残留
        cancelAlarm(buildSummarySnoozePendingIntent(PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE))
    }

    /** 汇总提醒响过之后，把下一次排到明天（或今天稍后的正确时间）。 */
    fun rescheduleSummary(settings: AppSettings, reference: LocalDateTime = LocalDateTime.now()) {
        syncSummaryAlarm(settings, reference)
    }

    fun scheduleSnooze(taskId: String, delayMinutes: Int = SNOOZE_MINUTES) {
        val trigger = System.currentTimeMillis() + delayMinutes * 60_000L
        scheduleAlarm(
            buildTaskSnoozePendingIntent(taskId, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            trigger
        )
    }

    fun scheduleSummarySnooze(delayMinutes: Int = SNOOZE_MINUTES) {
        val trigger = System.currentTimeMillis() + delayMinutes * 60_000L
        scheduleAlarm(
            buildSummarySnoozePendingIntent(PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            trigger
        )
    }

    fun cancelNotification(taskId: String) {
        ReminderNotifier.cancel(appContext, taskId)
        cancelSnoozeAlarm(taskId)
    }

    fun cancelSnoozeAlarm(taskId: String) {
        cancelAlarm(buildTaskSnoozePendingIntent(taskId, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE))
    }

    // ---------- v0.9.0 临时待办一次性提醒 ----------

    /** 新建 / 编辑 / 完成状态变化后，安排或取消单条临时待办的一次性提醒。 */
    fun rescheduleTempTodo(
        todo: TempTodo,
        settings: AppSettings,
        reference: LocalDateTime = LocalDateTime.now()
    ) {
        val previous = readTempAlarms()
        val fired = prefs.getStringSet(KEY_TEMP_FIRED, emptySet()).orEmpty()
        // 已经触发过一次的待办不会因为取消完成/同步而被重新排程，除非编辑时显式 forget
        if (todo.id in fired) return
        val trigger = if (TempTodoReminderRules.shouldSchedule(todo, settings)) {
            TempTodoReminderRules.nextTriggerMillis(todo.reminderTime, reference)
        } else {
            null
        }
        if (trigger == null) {
            cancelTempTodo(todo.id)
            return
        }
        // 改过提醒时间先撤掉旧闹钟，再按新时间重新排
        if (previous[todo.id] != null && previous[todo.id] != trigger) {
            cancelTempTodoAlarmOnly(todo.id)
        }
        scheduleAlarm(
            buildTempPendingIntent(todo.id, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            trigger
        )
        writeTempAlarms(previous + (todo.id to trigger))
    }

    /**
     * 按当前临时待办列表同步（总开关切换、从系统设置返回时调用）：
     * 已触发过的 id 记在 fired 集合里，不会被重新安排，保证严格一次性。
     */
    fun syncTempTodoAlarms(
        todos: List<TempTodo>,
        settings: AppSettings,
        reference: LocalDateTime = LocalDateTime.now()
    ) {
        val previous = readTempAlarms()
        val fired = prefs.getStringSet(KEY_TEMP_FIRED, emptySet()).orEmpty().toSet()
        val desired = if (!settings.remindersEnabled) {
            emptyMap()
        } else {
            todos.mapNotNull { todo ->
                if (todo.done || todo.id in fired) return@mapNotNull null
                val trigger = TempTodoReminderRules.nextTriggerMillis(todo.reminderTime, reference)
                    ?: return@mapNotNull null
                todo.id to trigger
            }.toMap()
        }
        (previous.keys - desired.keys).forEach { id ->
            cancelTempTodoAlarmOnly(id)
            ReminderNotifier.cancelTempTodo(appContext, id)
        }
        desired.forEach { (id, trigger) ->
            if (previous[id] != trigger) {
                scheduleAlarm(
                    buildTempPendingIntent(id, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
                    trigger
                )
            }
        }
        writeTempAlarms(desired)
    }

    /**
     * 备份恢复 / 撤销恢复后整体重排：先清掉旧闹钟、通知与 fired 标记，
     * 再按恢复出来的未完成临时待办重新计算下一次未来提醒。
     */
    fun resyncTempTodoAlarms(
        todos: List<TempTodo>,
        settings: AppSettings,
        reference: LocalDateTime = LocalDateTime.now()
    ) {
        val previous = readTempAlarms()
        previous.keys.forEach { id ->
            cancelTempTodoAlarmOnly(id)
            ReminderNotifier.cancelTempTodo(appContext, id)
        }
        writeTempAlarms(emptyMap())
        prefs.edit { remove(KEY_TEMP_FIRED) }
        if (!settings.remindersEnabled) return
        val next = LinkedHashMap<String, Long>()
        todos.forEach { todo ->
            if (todo.done) return@forEach
            val trigger = TempTodoReminderRules.nextTriggerMillis(todo.reminderTime, reference) ?: return@forEach
            next[todo.id] = trigger
            scheduleAlarm(
                buildTempPendingIntent(todo.id, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
                trigger
            )
        }
        writeTempAlarms(next)
    }

    /** 开机 / 应用更新 / 改时间后：只恢复映射里仍在未来且未完成的闹钟，已过期的不重排。 */
    fun restoreTempTodoAlarms(
        todos: List<TempTodo>,
        settings: AppSettings,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val previous = readTempAlarms()
        val byId = todos.associateBy { it.id }
        val keep = LinkedHashMap<String, Long>()
        previous.forEach { (id, trigger) ->
            val todo = byId[id]
            val valid = TempTodoReminderRules.shouldRestoreStoredAlarm(
                triggerAtMillis = trigger,
                nowMillis = nowMillis,
                todoExists = todo != null,
                todoDone = todo?.done == true,
                remindersEnabled = settings.remindersEnabled
            )
            if (valid) {
                keep[id] = trigger
                scheduleAlarm(
                    buildTempPendingIntent(id, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
                    trigger
                )
            } else {
                cancelTempTodoAlarmOnly(id)
            }
        }
        writeTempAlarms(keep)
    }

    /** 闹钟到点：先清持久化映射并记入 fired（严格一次性），返回原触发时间供通知使用。 */
    fun consumeTempTodoAlarm(todoId: String): Long? {
        val previous = readTempAlarms()
        val (remaining, trigger) = TempTodoReminderRules.consumeAlarm(previous, todoId)
        if (trigger != null) {
            writeTempAlarms(remaining)
            val fired = prefs.getStringSet(KEY_TEMP_FIRED, emptySet()).orEmpty().toSet()
            prefs.edit { putStringSet(KEY_TEMP_FIRED, HashSet(fired + todoId)) }
        }
        return trigger
    }

    /** 编辑提醒时间时清除「已触发」标记，让新的提醒时间可以重新排程。 */
    fun forgetTempTodoFired(todoId: String) {
        val fired = prefs.getStringSet(KEY_TEMP_FIRED, emptySet()).orEmpty().toSet()
        if (todoId !in fired) return
        prefs.edit { putStringSet(KEY_TEMP_FIRED, HashSet(fired - todoId)) }
    }

    /** 取消单条临时待办的闹钟、通知与映射（完成、删除、清理、清除提醒时间时调用）。 */
    fun cancelTempTodo(todoId: String) {
        cancelTempTodoAlarmOnly(todoId)
        ReminderNotifier.cancelTempTodo(appContext, todoId)
        val previous = readTempAlarms()
        if (todoId in previous) {
            writeTempAlarms(previous - todoId)
        }
    }

    private fun readTempAlarms(): Map<String, Long> =
        TempTodoReminderRules.decodeEntries(prefs.getStringSet(KEY_TEMP_ALARMS, emptySet()).orEmpty())

    private fun writeTempAlarms(map: Map<String, Long>) {
        prefs.edit {
            putStringSet(
                KEY_TEMP_ALARMS,
                map.map { (id, trigger) -> TempTodoReminderRules.encodeEntry(id, trigger) }.toHashSet()
            )
        }
    }

    private fun cancelTempTodoAlarmOnly(todoId: String) {
        cancelAlarm(
            buildTempPendingIntent(
                todoId,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
        )
    }

    private fun buildTempPendingIntent(todoId: String, flags: Int): PendingIntent {
        val intent = Intent(appContext, TempTodoReminderReceiver::class.java).apply {
            action = ACTION_TEMP_TODO_REMINDER
            data = "daka://temp-reminder/${Uri.encode(todoId)}".toUri()
            putExtra(EXTRA_TEMP_TODO_ID, todoId)
        }
        return PendingIntent.getBroadcast(appContext, todoId.hashCode() xor TEMP_REQUEST_SALT, intent, flags)
    }

    // ---------- v0.9.1 日程到点本地提醒（仅当前生效表） ----------

    /**
     * 按当前全部日程表同步到点提醒：
     * 只有当前生效表里开启 remindEnabled 的条目会排闹钟，其余旧闹钟与通知一并取消。
     * 切换生效表、条目增删改、删表、全局提醒开关变化、备份恢复后都调用此方法。
     */
    fun syncScheduleAlarms(
        plans: List<SchedulePlan>,
        settings: AppSettings,
        reference: LocalDateTime = LocalDateTime.now()
    ) {
        val eligible = ScheduleReminderRules.eligibleItems(plans, settings.remindersEnabled)
        val desired = LinkedHashMap<String, Long>()
        eligible.forEach { item ->
            val trigger = ScheduleReminderRules.nextTriggerMillis(item, reference) ?: return@forEach
            desired[item.id] = trigger
        }
        val previous = readScheduleAlarms()
        (previous.keys - desired.keys).forEach { id ->
            cancelScheduleAlarmOnly(id)
            ReminderNotifier.cancelSchedule(appContext, id)
        }
        // v0.9.2：重启后系统闹钟已丢失，desired 中的全部条目必须无条件重新注册，
        // 不能因 previous[id] == trigger 跳过，否则开机广播后日程提醒会失效。
        ScheduleReminderRules.alarmsToSchedule(previous, desired).forEach { (id, trigger) ->
            scheduleAlarm(
                buildSchedulePendingIntent(id, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
                trigger
            )
        }
        writeScheduleAlarms(desired)
    }

    private fun readScheduleAlarms(): Map<String, Long> =
        ScheduleReminderRules.decodeEntries(prefs.getStringSet(KEY_SCHEDULE_ALARMS, emptySet()).orEmpty())

    private fun writeScheduleAlarms(map: Map<String, Long>) {
        prefs.edit {
            putStringSet(
                KEY_SCHEDULE_ALARMS,
                map.map { (id, trigger) -> ScheduleReminderRules.encodeEntry(id, trigger) }.toHashSet()
            )
        }
    }

    private fun cancelScheduleAlarmOnly(itemId: String) {
        cancelAlarm(
            buildSchedulePendingIntent(
                itemId,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
        )
    }

    private fun buildSchedulePendingIntent(itemId: String, flags: Int): PendingIntent {
        val intent = Intent(appContext, ScheduleReminderReceiver::class.java).apply {
            action = ACTION_SCHEDULE_REMINDER
            data = "daka://schedule/${Uri.encode(itemId)}".toUri()
            putExtra(EXTRA_SCHEDULE_ITEM_ID, itemId)
        }
        return PendingIntent.getBroadcast(appContext, itemId.hashCode() xor SCHEDULE_REQUEST_SALT, intent, flags)
    }

    private fun nextTriggerMillis(time: LocalTime, reference: LocalDateTime): Long =
        computeNextTriggerMillis(time, reference, ZoneId.systemDefault())

    private fun addScheduledId(taskId: String) {
        val previous = prefs.getStringSet(KEY_IDS, emptySet()).orEmpty().toSet()
        if (taskId in previous) return
        prefs.edit { putStringSet(KEY_IDS, HashSet(previous + taskId)) }
    }

    private fun removeScheduledId(taskId: String) {
        val previous = prefs.getStringSet(KEY_IDS, emptySet()).orEmpty().toSet()
        if (taskId !in previous) return
        prefs.edit { putStringSet(KEY_IDS, HashSet(previous - taskId)) }
    }

    private fun buildTaskPendingIntent(taskId: String, flags: Int): PendingIntent {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ACTION_REMINDER
            data = "daka://reminder/${Uri.encode(taskId)}".toUri()
            putExtra(EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(appContext, taskId.hashCode(), intent, flags)
    }

    private fun buildTaskSnoozePendingIntent(taskId: String, flags: Int): PendingIntent {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ACTION_SNOOZE
            data = "daka://snooze/${Uri.encode(taskId)}".toUri()
            putExtra(EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(appContext, taskId.hashCode() xor SNOOZE_SALT, intent, flags)
    }

    private fun buildSummaryPendingIntent(flags: Int): PendingIntent {
        val intent = Intent(appContext, SummaryReminderReceiver::class.java).apply {
            action = ACTION_SUMMARY
            data = "daka://summary".toUri()
        }
        return PendingIntent.getBroadcast(appContext, SUMMARY_REQUEST_CODE, intent, flags)
    }

    private fun buildSummarySnoozePendingIntent(flags: Int): PendingIntent {
        val intent = Intent(appContext, SummaryReminderReceiver::class.java).apply {
            action = ACTION_SUMMARY_SNOOZE
            data = "daka://summary-snooze".toUri()
        }
        return PendingIntent.getBroadcast(appContext, SUMMARY_SNOOZE_REQUEST_CODE, intent, flags)
    }

    private fun scheduleAlarm(pendingIntent: PendingIntent, triggerAtMillis: Long) {
        val manager = alarmManager ?: return
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            manager.canScheduleExactAlarms()
        if (canExact) {
            try {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
                return
            } catch (_: SecurityException) {
                // 权限被收回时退回非精确闹钟，仍能提醒但可能延迟几分钟
            }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }

    private fun cancelTaskAlarm(taskId: String) {
        cancelAlarm(buildTaskPendingIntent(taskId, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE))
    }

    private fun cancelAlarm(pendingIntent: PendingIntent?) {
        if (pendingIntent == null) return
        alarmManager?.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    companion object {
        const val ACTION_REMINDER = "com.example.dakadaka.action.REMINDER"
        const val ACTION_SNOOZE = "com.example.dakadaka.action.SNOOZE"
        const val ACTION_SUMMARY = "com.example.dakadaka.action.SUMMARY"
        const val ACTION_SUMMARY_SNOOZE = "com.example.dakadaka.action.SUMMARY_SNOOZE"
        const val ACTION_TEMP_TODO_REMINDER = "com.example.dakadaka.action.TEMP_TODO_REMINDER"
        const val ACTION_SCHEDULE_REMINDER = "com.example.dakadaka.action.SCHEDULE_REMINDER"
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_TEMP_TODO_ID = "temp_todo_id"
        const val EXTRA_SCHEDULE_ITEM_ID = "schedule_item_id"
        const val SNOOZE_MINUTES = 10
        private const val PREFS_NAME = "daka_reminders"
        private const val KEY_IDS = "scheduled_ids"
        private const val KEY_TEMP_ALARMS = "temp_todo_alarms"
        private const val KEY_TEMP_FIRED = "temp_todo_fired"
        private const val KEY_SCHEDULE_ALARMS = "schedule_ids"
        private const val SNOOZE_SALT = 0x5A02
        private const val SUMMARY_REQUEST_CODE = 0x5A11
        private const val SUMMARY_SNOOZE_REQUEST_CODE = 0x5A12
        private const val TEMP_REQUEST_SALT = 0x7E4D
        private const val SCHEDULE_REQUEST_SALT = 0x5C4E

        /** 当前时间是否处于免打扰时段。 */
        fun isInDnd(settings: AppSettings, time: LocalTime = LocalTime.now()): Boolean =
            settings.dndEnabled && ReminderTime.isWithinDnd(time, settings.dndStart, settings.dndEnd)

        /** 计算下一次提醒时间：今天该时刻还没到就排今天，否则排明天。 */
        internal fun computeNextTriggerMillis(
            time: LocalTime,
            reference: LocalDateTime,
            zone: ZoneId = ZoneId.systemDefault()
        ): Long {
            var candidate = reference.toLocalDate().atTime(time)
            if (!candidate.isAfter(reference)) {
                candidate = candidate.plusDays(1)
            }
            return candidate.atZone(zone).toInstant().toEpochMilli()
        }

        /** 计算单个任务下一次提醒应排到的时间；不满足提醒条件时返回 null（应取消闹钟）。 */
        internal fun nextTaskTriggerMillis(
            task: HabitTask,
            settings: AppSettings,
            reference: LocalDateTime,
            zone: ZoneId = ZoneId.systemDefault()
        ): Long? {
            if (!settings.remindersEnabled) return null
            if (!TaskExpiry.isActive(task, reference.toLocalDate())) return null
            val time = ReminderTime.parse(task.reminderTime) ?: return null
            return computeNextTriggerMillis(time, reference, zone)
        }
    }
}