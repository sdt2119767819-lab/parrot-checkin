package com.example.dakadaka.reminder

import com.example.dakadaka.data.ScheduleItem
import com.example.dakadaka.data.SchedulePlan
import com.example.dakadaka.data.ScheduleRules
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * v0.9.1 日程到点提醒纯逻辑：
 * - 只有「当前生效日程表」里开启提醒的条目才参与排程；
 * - 提醒映射独立编码保存在 SharedPreferences 的 schedule_ids 键下，不与任务 / 临时待办撞号。
 */
object ScheduleReminderRules {

    private const val SEPARATOR = "|"

    /** 当前生效表中应参与排程的条目（已开启总开关、开启到点提醒、开始时间合法）。 */
    fun eligibleItems(plans: List<SchedulePlan>, remindersEnabled: Boolean): List<ScheduleItem> {
        if (!remindersEnabled) return emptyList()
        val active = ScheduleRules.activePlan(plans) ?: return emptyList()
        return ScheduleRules.sortItems(
            active.items.filter { item ->
                item.remindEnabled && ScheduleRules.parseTime(item.startTime) != null
            }
        )
    }

    /** 到点触发时校验条目：必须仍存在、仍属于当前生效表且仍开启提醒。 */
    fun activeRemindItem(plans: List<SchedulePlan>, itemId: String): ScheduleItem? {
        val active = ScheduleRules.activePlan(plans) ?: return null
        return active.items.firstOrNull { it.id == itemId && it.remindEnabled }
    }

    /** 下一次触发时间：今天该时刻还没到排今天，否则排明天。 */
    fun nextTriggerMillis(
        item: ScheduleItem,
        reference: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long? {
        val time = ScheduleRules.parseTime(item.startTime) ?: return null
        return ReminderScheduler.computeNextTriggerMillis(time, reference, zone)
    }

    fun encodeEntry(id: String, triggerAtMillis: Long): String = "$id$SEPARATOR$triggerAtMillis"

    /** 解码持久化映射；格式不对的条目直接忽略（脏数据不影响其余提醒）。 */
    fun decodeEntries(raw: Set<String>): Map<String, Long> {
        val result = LinkedHashMap<String, Long>()
        raw.forEach { entry ->
            val index = entry.lastIndexOf(SEPARATOR)
            if (index <= 0) return@forEach
            val id = entry.substring(0, index)
            val trigger = entry.substring(index + 1).toLongOrNull() ?: return@forEach
            if (id.isNotBlank() && trigger > 0L) result[id] = trigger
        }
        return result
    }

    /** 计算在给定条目集合中需要取消（之前排过、现在不再需要）的 id。 */
    fun staleIds(previousIds: Set<String>, desiredIds: Set<String>): Set<String> = previousIds - desiredIds

    /**
     * v0.9.2 重启闹钟修复：desired 中所有条目都必须无条件调用 AlarmManager 注册。
     * 手机重启后系统里的旧闹钟已全部清空，但 SharedPreferences 里仍保留相同时间戳，
     * 因此绝不能因 previous[id] == trigger 而跳过注册；previous 仅用于取消失效 id。
     */
    @Suppress("UNUSED_PARAMETER")
    fun alarmsToSchedule(
        previous: Map<String, Long>,
        desired: Map<String, Long>
    ): List<Pair<String, Long>> = desired.map { (id, trigger) -> id to trigger }
}