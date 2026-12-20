package com.example.dakadaka.data

import java.time.LocalDate

/** 三种打卡频率。 */
enum class FrequencyType {
    /** 每天。 */
    DAILY,
    /** 指定星期（frequencyValue 为周一 bit0 ～ 周日 bit6 的 7 位掩码）。 */
    DAYS_OF_WEEK,
    /** 每周 N 次（frequencyValue 为每周目标天数 1..6）。 */
    WEEKLY_QUOTA;

    companion object {
        fun fromStorage(raw: String?): FrequencyType =
            entries.firstOrNull { it.name == raw } ?: DAILY
    }
}

/** 打卡随笔的统一清洗规则：去首尾空白，超长截断，空白视为 null。 */
object CheckInNote {
    const val MAX_LENGTH = 80

    fun normalize(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return trimmed.take(MAX_LENGTH)
    }
}

/** 打卡频率的纯逻辑：某天是否需要打卡、频率文案、每周配额统计辅助。 */
object TaskFrequency {

    const val ALL_DAYS_MASK = 127
    const val MAX_QUOTA = 6
    const val MAX_DAILY_TARGET = 20

    private val weekdayNames = listOf("一", "二", "三", "四", "五", "六", "日")

    /** 把频率参数规整到合法范围。 */
    fun sanitizeValue(type: FrequencyType, value: Int): Int = when (type) {
        FrequencyType.DAILY -> ALL_DAYS_MASK
        FrequencyType.DAYS_OF_WEEK -> value.coerceIn(1, ALL_DAYS_MASK)
        FrequencyType.WEEKLY_QUOTA -> value.coerceIn(1, MAX_QUOTA)
    }

    /** 日期是否在任务创建日～截止日之间（不检查暂停状态）。 */
    fun isWithinDates(task: HabitTask, date: LocalDate): Boolean {
        val created = DateText.parse(task.createdDate)
        if (created != null && date.isBefore(created)) return false
        val end = TaskExpiry.endDateOf(task)
        if (end != null && date.isAfter(end)) return false
        return true
    }

    /** 指定星期掩码是否命中该日期。 */
    fun hitsWeekday(mask: Int, date: LocalDate): Boolean {
        val safeMask = mask.coerceIn(1, ALL_DAYS_MASK)
        return (safeMask and (1 shl (date.dayOfWeek.value - 1))) != 0
    }

    /** 某天是否需要打卡（任务未暂停、在有效期内，并符合频率规则）。当天已请假则直接豁免。 */
    fun isDueOn(task: HabitTask, date: LocalDate): Boolean {
        if (task.paused) return false
        if (!TaskExpiry.isActive(task, date)) return false
        if (!isWithinDates(task, date)) return false
        if (task.skippedOn(DateText.key(date))) return false
        return when (task.frequencyType) {
            FrequencyType.DAILY -> true
            FrequencyType.DAYS_OF_WEEK -> hitsWeekday(
                sanitizeValue(FrequencyType.DAYS_OF_WEEK, task.frequencyValue),
                date
            )
            FrequencyType.WEEKLY_QUOTA -> {
                val key = DateText.key(date)
                if (task.doneOn(key)) {
                    true
                } else {
                    val quota = sanitizeValue(FrequencyType.WEEKLY_QUOTA, task.frequencyValue)
                    doneCountInWeek(task, date) < quota
                }
            }
        }
    }

    fun weekStart(date: LocalDate): LocalDate =
        date.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))

    fun weekEnd(date: LocalDate): LocalDate = weekStart(date).plusDays(6)

    /** 统计 date 所在自然周（周一～周日）内已达标完成的天数。 */
    fun doneCountInWeek(task: HabitTask, date: LocalDate): Int {
        val start = weekStart(date)
        val end = weekEnd(date)
        return task.checkIns.count { raw ->
            val parsed = DateText.parse(raw) ?: return@count false
            !parsed.isBefore(start) && !parsed.isAfter(end) && isWithinDates(task, parsed)
        }
    }

    /** 该自然周内落在任务有效期中的有效天数（用于每周配额折算）。 */
    fun validDaysInWeek(task: HabitTask, weekStart: LocalDate): Int {
        val created = DateText.parse(task.createdDate) ?: return 0
        val end = TaskExpiry.endDateOf(task)
        var count = 0
        for (offset in 0..6) {
            val date = weekStart.plusDays(offset.toLong())
            if (date.isBefore(created)) continue
            if (end != null && date.isAfter(end)) continue
            count++
        }
        return count
    }

    /** 该自然周内有效期内标记为请假的天数（用于每周配额折算豁免）。 */
    fun skippedDaysInWeek(task: HabitTask, weekStart: LocalDate): Int {
        var count = 0
        for (offset in 0..6) {
            val date = weekStart.plusDays(offset.toLong())
            if (!isWithinDates(task, date)) continue
            if (task.skippedOn(DateText.key(date))) count++
        }
        return count
    }

    /** 指定星期列表文案，如「周一、三、五」。 */
    fun daysOfWeekLabel(mask: Int): String {
        val safeMask = mask.coerceIn(1, ALL_DAYS_MASK)
        val names = weekdayNames.filterIndexed { index, _ ->
            (safeMask and (1 shl index)) != 0
        }
        return "周" + names.joinToString("、")
    }

    /** 完整的频率说明：每天 / 每周一、三、五 / 每周 3 次。 */
    fun description(task: HabitTask): String = when (task.frequencyType) {
        FrequencyType.DAILY -> "每天"
        FrequencyType.DAYS_OF_WEEK -> {
            val mask = sanitizeValue(FrequencyType.DAYS_OF_WEEK, task.frequencyValue)
            "每${daysOfWeekLabel(mask)}"
        }
        FrequencyType.WEEKLY_QUOTA -> {
            val quota = sanitizeValue(FrequencyType.WEEKLY_QUOTA, task.frequencyValue)
            "每周 $quota 次"
        }
    }

    /** 首页副标题里的「今日非待办」柔和标注。 */
    fun restLabel(task: HabitTask, today: LocalDate): String? {
        if (task.skippedOn(DateText.key(today))) {
            return "今日已请假 · 连续 ${CheckInStats.currentStreak(task, today)} 天"
        }
        if (isDueOn(task, today)) return null
        return when (task.frequencyType) {
            FrequencyType.DAYS_OF_WEEK -> {
                val mask = sanitizeValue(FrequencyType.DAYS_OF_WEEK, task.frequencyValue)
                "${daysOfWeekLabel(mask)} · 今日休息"
            }
            FrequencyType.WEEKLY_QUOTA -> {
                val quota = sanitizeValue(FrequencyType.WEEKLY_QUOTA, task.frequencyValue)
                "每周 $quota 次 · 本周已达标"
            }
            FrequencyType.DAILY -> null
        }
    }
}