package com.example.dakadaka.reminder

import com.example.dakadaka.data.ReminderTime
import com.example.dakadaka.data.TempTodo
import com.example.dakadaka.data.settings.AppSettings
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * v0.9.0 临时待办一次性本地提醒纯逻辑（不依赖 Android，方便单测）：
 * - 新建 / 编辑时按 HH:mm 计算下一次未来触发时间：今天该时刻晚于当前排今天，否则明天；
 * - SharedPreferences 映射用 `"<triggerAtMillis>|<todoId>"` 持久化，触发后立即删掉该条目；
 * - 启动 / 时间变更后只恢复 `triggerAtMillis > now` 且未完成的待办闹钟。
 */
object TempTodoReminderRules {

    /** 临时待办是否应被安排提醒：总开关开启、未完成、且设置了合法 HH:mm。 */
    fun shouldSchedule(todo: TempTodo, settings: AppSettings): Boolean =
        settings.remindersEnabled &&
            !todo.done &&
            ReminderTime.parse(todo.reminderTime) != null

    /**
     * 计算临时待办下一次未来触发时间（毫秒）：
     * 今天该时刻严格晚于 reference 就排今天，否则排明天；提醒时间不合法返回 null。
     */
    fun nextTriggerMillis(
        reminderTime: String?,
        reference: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long? {
        val time = ReminderTime.parse(reminderTime) ?: return null
        var candidate = reference.toLocalDate().atTime(time)
        if (!candidate.isAfter(reference)) {
            candidate = candidate.plusDays(1)
        }
        return candidate.atZone(zone).toInstant().toEpochMilli()
    }

    fun encodeEntry(todoId: String, triggerAtMillis: Long): String = "$triggerAtMillis|$todoId"

    /** 解析持久化映射；坏条目静默跳过，同一 id 保留较晚写入的条目。 */
    fun decodeEntries(raw: Set<String>): Map<String, Long> {
        val result = LinkedHashMap<String, Long>()
        raw.forEach { entry ->
            val split = entry.split('|', limit = 2)
            if (split.size == 2) {
                val trigger = split[0].toLongOrNull()
                val id = split[1]
                if (trigger != null && trigger > 0L && id.isNotEmpty()) {
                    result[id] = trigger
                }
            }
        }
        return result
    }

    /** 触发一次后清理：返回移除的触发时间（不存在返回 null）与新的映射。 */
    fun consumeAlarm(map: Map<String, Long>, todoId: String): Pair<Map<String, Long>, Long?> {
        val trigger = map[todoId]
        if (trigger == null) return map to null
        return (map - todoId) to trigger
    }

    /** 启动 / 时间变更后恢复校验：只有触发时间仍在未来、待办存在且未完成、总开关开启才保留。 */
    fun shouldRestoreStoredAlarm(
        triggerAtMillis: Long?,
        nowMillis: Long,
        todoExists: Boolean,
        todoDone: Boolean,
        remindersEnabled: Boolean
    ): Boolean = triggerAtMillis != null &&
        triggerAtMillis > nowMillis &&
        todoExists &&
        !todoDone &&
        remindersEnabled

    /** 触发后是否应真正弹出通知（已删除 / 已完成 / 总开关关闭 / 免打扰时段则静默忽略）。 */
    fun shouldNotifyOnFire(
        todoExists: Boolean,
        todoDone: Boolean,
        remindersEnabled: Boolean,
        inDnd: Boolean
    ): Boolean = todoExists && !todoDone && remindersEnabled && !inDnd
}