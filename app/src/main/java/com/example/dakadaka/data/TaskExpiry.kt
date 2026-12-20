package com.example.dakadaka.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 任务有效期的纯计算逻辑：
 * 按自然日从创建当天算第 1 天；endDate 当天仍可打卡/提醒，次日 00:00 起视为过期。
 */
object TaskExpiry {

    const val MIN_DAYS = 1
    const val MAX_DAYS = 365

    /** 创建日为第 1 天，共 days 天，返回最后一天（endDate）。 */
    fun endDateFor(createdDate: LocalDate, days: Int): LocalDate =
        createdDate.plusDays((days.coerceIn(MIN_DAYS, MAX_DAYS) - 1).toLong())

    /** 从创建日与结束日反推出「共几天」，用于编辑面板回显。 */
    fun durationDays(createdDate: LocalDate, endDate: LocalDate): Int =
        (ChronoUnit.DAYS.between(createdDate, endDate) + 1).toInt().coerceIn(MIN_DAYS, MAX_DAYS)

    fun endDateOf(task: HabitTask): LocalDate? = task.endDate?.let { DateText.parse(it) }

    /** 今天是否已经超过结束日（超过即过期，结束日当天不算过期）。 */
    fun isExpired(task: HabitTask, today: LocalDate = DateText.today()): Boolean {
        val end = endDateOf(task) ?: return false
        return today.isAfter(end)
    }

    /** 到期后选择归档的任务：仍保留在数据库里，进入已归档列表。 */
    fun isArchived(task: HabitTask, today: LocalDate = DateText.today()): Boolean =
        !task.paused && task.expireAction == ExpireAction.ARCHIVE && isExpired(task, today)

    /** 首页和提醒里真正生效的任务：未暂停且尚未过期。 */
    fun isActive(task: HabitTask, today: LocalDate = DateText.today()): Boolean =
        !task.paused && !isExpired(task, today)

    /** 剩余天数（含今天）；已经是最后一天时返回 1，永久任务或已过期返回 null。 */
    fun remainingDays(task: HabitTask, today: LocalDate = DateText.today()): Int? {
        val end = endDateOf(task) ?: return null
        if (today.isAfter(end)) return null
        return (ChronoUnit.DAYS.between(today, end) + 1).toInt()
    }
}