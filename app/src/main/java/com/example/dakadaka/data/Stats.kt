package com.example.dakadaka.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 某一天的完成情况：done / total（total=0 表示当天还没有任务）。 */
data class DayCompletion(
    val date: LocalDate,
    val done: Int,
    val total: Int
) {
    val ratio: Float get() = if (total <= 0) 0f else (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
}

/** 单个任务在一段时间内的表现。 */
data class TaskRangeStat(
    val taskId: String,
    val name: String,
    val emoji: String,
    val colorIndex: Int,
    val doneDays: Int,
    val targetDays: Int,
    val completionRate: Float,
    val currentStreak: Int
)

/** 数据回顾用的纯计算逻辑，方便单元测试。 */
object StatsCalculator {

    fun rangeStart(today: LocalDate, days: Int): LocalDate =
        today.minusDays((days.coerceAtLeast(1) - 1).toLong())

    /**
     * 纳入统计的任务：未暂停，且仍在进行或到期后归档（保留到期前历史）。
     * 到期后选择「删除」的任务一旦过期就不再计入（即使物理清理还没执行）。
     */
    private fun isCounted(task: HabitTask, today: LocalDate): Boolean =
        TaskExpiry.isActive(task, today) || TaskExpiry.isArchived(task, today)

    private fun isWithinDates(task: HabitTask, date: LocalDate): Boolean {
        val created = DateText.parse(task.createdDate)
        val end = TaskExpiry.endDateOf(task)
        return (created == null || !date.isBefore(created)) &&
            (end == null || !date.isAfter(end))
    }

    /**
     * 某天是否计入完成率分母：
     * - 每天：有效期内都计入；
     * - 指定星期：命中计划星期，或当天超额打卡（休息日也打了卡）才计入；
     * - 每周 N 次：当周尚未打满配额时每天都计入；已打满后仅已打卡的日期计入。
     */
    private fun isEligible(task: HabitTask, date: LocalDate, key: String): Boolean {
        if (!isWithinDates(task, date)) return false
        // 当天已请假：不计入每日完成率分母
        if (task.skippedOn(key)) return false
        return when (task.frequencyType) {
            FrequencyType.DAILY -> true
            FrequencyType.DAYS_OF_WEEK -> {
                val mask = TaskFrequency.sanitizeValue(FrequencyType.DAYS_OF_WEEK, task.frequencyValue)
                TaskFrequency.hitsWeekday(mask, date) || key in task.checkIns
            }
            FrequencyType.WEEKLY_QUOTA -> {
                val quota = TaskFrequency.sanitizeValue(FrequencyType.WEEKLY_QUOTA, task.frequencyValue)
                val weekDone = task.checkIns.count { raw ->
                    val d = DateText.parse(raw) ?: return@count false
                    !d.isBefore(TaskFrequency.weekStart(date)) &&
                        !d.isAfter(TaskFrequency.weekEnd(date)) &&
                        isWithinDates(task, d)
                }
                weekDone < quota || key in task.checkIns
            }
        }
    }

    /** 只统计有效任务；任务从创建当天开始计入分母，有限期任务只计到 endDate。 */
    fun dailyCompletion(tasks: List<HabitTask>, today: LocalDate, days: Int): List<DayCompletion> {
        val start = rangeStart(today, days)
        val active = tasks.filter { isCounted(it, today) }
        val dayCount = days.coerceAtLeast(1)
        return (0 until dayCount).map { offset ->
            val date = start.plusDays(offset.toLong())
            val key = DateText.key(date)
            val eligible = active.filter { task -> isEligible(task, date, key) }
            DayCompletion(
                date = date,
                done = eligible.count { key in it.checkIns },
                total = eligible.size
            )
        }
    }

    fun totalDone(daily: List<DayCompletion>): Int = daily.sumOf { it.done }

    fun totalTarget(daily: List<DayCompletion>): Int = daily.sumOf { it.total }

    fun completionRate(daily: List<DayCompletion>): Float {
        val target = totalTarget(daily)
        return if (target <= 0) 0f else (totalDone(daily).toFloat() / target.toFloat()).coerceIn(0f, 1f)
    }

    /** 区间内实际应完成天数（计划天数 / 每周配额折算之和，已剔除请假日）。 */
    private fun targetDaysInRange(task: HabitTask, start: LocalDate, end: LocalDate): Int {
        if (start.isAfter(end)) return 0
        return when (task.frequencyType) {
            FrequencyType.DAILY -> {
                val total = (ChronoUnit.DAYS.between(start, end).toInt() + 1).coerceAtLeast(0)
                var skipped = 0
                var cursor = start
                while (!cursor.isAfter(end)) {
                    if (task.skippedOn(DateText.key(cursor))) skipped++
                    cursor = cursor.plusDays(1)
                }
                (total - skipped).coerceAtLeast(0)
            }
            FrequencyType.DAYS_OF_WEEK -> {
                val mask = TaskFrequency.sanitizeValue(FrequencyType.DAYS_OF_WEEK, task.frequencyValue)
                var count = 0
                var cursor = start
                while (!cursor.isAfter(end)) {
                    val key = DateText.key(cursor)
                    if (TaskFrequency.hitsWeekday(mask, cursor) && !task.skippedOn(key)) count++
                    cursor = cursor.plusDays(1)
                }
                count
            }
            FrequencyType.WEEKLY_QUOTA -> {
                val quota = TaskFrequency.sanitizeValue(FrequencyType.WEEKLY_QUOTA, task.frequencyValue)
                var total = 0
                var weekStart = TaskFrequency.weekStart(start)
                while (!weekStart.isAfter(end)) {
                    val weekEnd = weekStart.plusDays(6)
                    val segmentStart = if (weekStart.isBefore(start)) start else weekStart
                    val segmentEnd = if (weekEnd.isAfter(end)) end else weekEnd
                    if (!segmentStart.isAfter(segmentEnd)) {
                        val validDays = ChronoUnit.DAYS.between(segmentStart, segmentEnd).toInt() + 1
                        var skippedInSegment = 0
                        var cursor = segmentStart
                        while (!cursor.isAfter(segmentEnd)) {
                            if (task.skippedOn(DateText.key(cursor))) skippedInSegment++
                            cursor = cursor.plusDays(1)
                        }
                        total += minOf(quota, (validDays - skippedInSegment).coerceAtLeast(0))
                    }
                    weekStart = weekStart.plusWeeks(1)
                }
                total
            }
        }
    }

    /** 各任务在这段时间内的打卡天数排行（按打卡天数降序，其次连续天数）。 */
    fun taskStats(tasks: List<HabitTask>, today: LocalDate, days: Int): List<TaskRangeStat> {
        val start = rangeStart(today, days)
        return tasks
            .filter { isCounted(it, today) }
            .map { task ->
                val created = DateText.parse(task.createdDate) ?: today
                val effectiveStart = if (created.isAfter(start)) created else start
                val taskEnd = TaskExpiry.endDateOf(task)
                val effectiveEnd = if (taskEnd != null && taskEnd.isBefore(today)) taskEnd else today
                val targetDays = targetDaysInRange(task, effectiveStart, effectiveEnd)
                val doneDays = task.checkIns.count { raw ->
                    val date = DateText.parse(raw) ?: return@count false
                    !date.isBefore(effectiveStart) && !date.isAfter(effectiveEnd)
                }
                TaskRangeStat(
                    taskId = task.id,
                    name = task.name,
                    emoji = task.emoji,
                    colorIndex = task.colorIndex,
                    doneDays = doneDays,
                    targetDays = targetDays,
                    completionRate = if (targetDays > 0) {
                        (doneDays.toFloat() / targetDays.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    },
                    currentStreak = CheckInStats.currentStreak(task, effectiveEnd)
                )
            }
            .sortedWith(
                compareByDescending<TaskRangeStat> { it.doneDays }
                    .thenByDescending { it.currentStreak }
                    .thenBy { it.name }
            )
    }
}