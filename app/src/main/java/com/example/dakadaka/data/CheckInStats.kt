package com.example.dakadaka.data

import java.time.LocalDate

/**
 * 打卡天数统计：累计天数、当前连续天数、最长连续天数（支持每天 / 指定星期 / 每周 N 次）。
 *
 * 请假（skipped）规则：
 * - 累计天数只计 done == true 的天数，请假日不增加累计；
 * - 连续天数遇到请假日「桥接」：不断签、也不虚增天数（例如 1 号打卡、2 号请假、3 号打卡 → 连续 2 天）；
 * - 每周 N 次：某周有效目标 = min(配额, 有效天数 - 当周请假天数)，整周全请假则该周豁免桥接。
 */
object CheckInStats {

    fun total(checkIns: Set<String>): Int = checkIns.size

    /**
     * 当前连续天数（每天频率，兼容旧调用）。
     * 今天已打卡：从今天往前数；
     * 今天还没打卡：从昨天往前数（今天还没结束，连续记录先不算断）。
     */
    fun currentStreak(checkIns: Set<String>, today: LocalDate): Int {
        if (checkIns.isEmpty()) return 0
        var cursor = if (today.toString() in checkIns) today else today.minusDays(1)
        var streak = 0
        while (cursor.toString() in checkIns) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /** 历史上最长的一段连续打卡天数（每天频率，兼容旧调用）。 */
    fun longestStreak(checkIns: Set<String>): Int {
        if (checkIns.isEmpty()) return 0
        val dates = checkIns.mapNotNull { DateText.parse(it) }.distinct().sorted()
        if (dates.isEmpty()) return 0
        var best = 1
        var run = 1
        for (i in 1 until dates.size) {
            run = if (dates[i] == dates[i - 1].plusDays(1)) run + 1 else 1
            if (run > best) best = run
        }
        return best
    }

    /** 按任务频率计算当前连续天数；anchor 为参考日期（归档任务用截止日）。 */
    fun currentStreak(task: HabitTask, anchor: LocalDate): Int = when (task.frequencyType) {
        FrequencyType.DAILY -> currentStreakDaily(task, anchor)
        FrequencyType.DAYS_OF_WEEK -> currentStreakDaysOfWeek(task, anchor)
        FrequencyType.WEEKLY_QUOTA -> currentStreakWeeklyQuota(task, anchor)
    }

    /** 按任务频率计算历史最长连续天数。 */
    fun longestStreak(task: HabitTask, today: LocalDate = DateText.today()): Int = when (task.frequencyType) {
        FrequencyType.DAILY -> longestStreakDaily(task)
        FrequencyType.DAYS_OF_WEEK -> longestStreakDaysOfWeek(task)
        FrequencyType.WEEKLY_QUOTA -> longestStreakWeeklyQuota(task, today)
    }

    // ---------- 每天 ----------

    private fun currentStreakDaily(task: HabitTask, anchor: LocalDate): Int {
        if (task.checkIns.isEmpty()) return 0
        val earliest = task.checkIns.mapNotNull { DateText.parse(it) }.minOrNull() ?: return 0
        var cursor = anchor
        val anchorKey = cursor.toString()
        // 今天既未打卡也未请假：从昨天起算（今天还没结束）；
        // 今天已请假：从今天开始循环，请假当天桥接跳过、不计数。
        if (anchorKey !in task.checkIns && !task.skippedOn(anchorKey)) {
            cursor = cursor.minusDays(1)
        }
        var streak = 0
        while (!cursor.isBefore(earliest)) {
            val key = cursor.toString()
            when {
                key in task.checkIns -> streak++
                task.skippedOn(key) -> Unit // 请假桥接：不断签、不计数
                else -> break
            }
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    private fun longestStreakDaily(task: HabitTask): Int {
        if (task.checkIns.isEmpty()) return 0
        val doneDates = task.checkIns.mapNotNull { DateText.parse(it) }.distinct()
        val skippedDates = task.checkInRecords.values
            .filter { it.skipped && !it.done }
            .mapNotNull { DateText.parse(it.date) }
        val start = (doneDates + skippedDates).minOrNull() ?: return 0
        val end = (doneDates + skippedDates).maxOrNull() ?: return 0
        var best = 0
        var run = 0
        var cursor = start
        while (!cursor.isAfter(end)) {
            val key = cursor.toString()
            when {
                task.doneOn(key) -> {
                    run++
                    if (run > best) best = run
                }
                task.skippedOn(key) -> Unit // 请假桥接
                else -> run = 0
            }
            cursor = cursor.plusDays(1)
        }
        return best
    }

    // ---------- 指定星期 ----------

    private fun currentStreakDaysOfWeek(task: HabitTask, anchor: LocalDate): Int {
        if (task.checkIns.isEmpty()) return 0
        val mask = TaskFrequency.sanitizeValue(FrequencyType.DAYS_OF_WEEK, task.frequencyValue)
        val earliest = task.checkIns.mapNotNull { DateText.parse(it) }.minOrNull() ?: return 0
        var cursor = anchor
        // 参考日当天是指定星期但既没打卡也没请假时，允许从前一天算起（当天还没结束）
        if (TaskFrequency.hitsWeekday(mask, cursor) &&
            cursor.toString() !in task.checkIns &&
            !task.skippedOn(cursor.toString())
        ) {
            cursor = cursor.minusDays(1)
        }
        var streak = 0
        while (!cursor.isBefore(earliest)) {
            val key = cursor.toString()
            val scheduled = TaskFrequency.hitsWeekday(mask, cursor)
            if (scheduled) {
                when {
                    key in task.checkIns -> streak++
                    task.skippedOn(key) -> Unit // 请假视同休息日桥接
                    else -> break
                }
            } else if (key in task.checkIns) {
                // 非指定星期几打过卡也计入连续，没打卡直接跳过不断签
                streak++
            }
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    private fun longestStreakDaysOfWeek(task: HabitTask): Int {
        if (task.checkIns.isEmpty()) return 0
        val mask = TaskFrequency.sanitizeValue(FrequencyType.DAYS_OF_WEEK, task.frequencyValue)
        val checkInDates = task.checkIns.mapNotNull { DateText.parse(it) }.distinct()
        if (checkInDates.isEmpty()) return 0
        val created = DateText.parse(task.createdDate)
        val start = listOfNotNull(created, checkInDates.minOrNull()).minOrNull() ?: return 0
        val end = checkInDates.maxOrNull() ?: return 0
        if (end.isBefore(start)) return 0
        var best = 0
        var run = 0
        var cursor = start
        while (!cursor.isAfter(end)) {
            val key = cursor.toString()
            val checked = key in task.checkIns
            if (TaskFrequency.hitsWeekday(mask, cursor)) {
                when {
                    checked -> run++
                    task.skippedOn(key) -> Unit // 请假桥接，不断签
                    else -> run = 0
                }
            } else if (checked) {
                run++
            }
            if (run > best) best = run
            cursor = cursor.plusDays(1)
        }
        return best
    }

    // ---------- 每周 N 次 ----------

    /** 某自然周的有效目标 = min(配额, (有效天数 - 当周请假天数).coerceAtLeast(0))；0 表示整周豁免。 */
    private fun weeklyTarget(task: HabitTask, weekStart: LocalDate): Int {
        val quota = TaskFrequency.sanitizeValue(FrequencyType.WEEKLY_QUOTA, task.frequencyValue)
        val validDays = TaskFrequency.validDaysInWeek(task, weekStart)
        val skippedDays = TaskFrequency.skippedDaysInWeek(task, weekStart)
        return minOf(quota, (validDays - skippedDays).coerceAtLeast(0))
    }

    private fun currentStreakWeeklyQuota(task: HabitTask, anchor: LocalDate): Int {
        if (task.checkIns.isEmpty()) return 0
        val created = DateText.parse(task.createdDate)
        if (created != null && anchor.isBefore(created)) return 0
        val anchorWeekStart = TaskFrequency.weekStart(anchor)
        val anchorWeekEnd = TaskFrequency.weekEnd(anchor)
        val endDate = TaskExpiry.endDateOf(task)
        // 归档任务以截止日作为 anchor：截止日所在的那一周已经随任务结束，必须校验当周达标
        val anchorWeekClosed = endDate != null && anchor == endDate

        val anchorWeekDone = task.checkIns.count { raw ->
            val date = DateText.parse(raw) ?: return@count false
            date in anchorWeekStart..anchorWeekEnd &&
                !date.isAfter(anchor) &&
                TaskFrequency.isWithinDates(task, date)
        }
        // 当前周（尚未结束）内已完成的打卡天数直接连续累加
        var streak = anchorWeekDone
        if (anchorWeekClosed) {
            val target = weeklyTarget(task, anchorWeekStart)
            // target == 0：整周有效日全请假，该周豁免桥接
            if (target >= 1 && anchorWeekDone < target) return 0
        }

        val earliest = task.checkIns.mapNotNull { DateText.parse(it) }.minOrNull()
        val earliestWeekStart = earliest?.let(TaskFrequency::weekStart)
        var weekStart = anchorWeekStart.minusWeeks(1)
        while (true) {
            if (created != null && TaskFrequency.weekEnd(weekStart).isBefore(created)) break
            if (earliestWeekStart != null && weekStart.isBefore(earliestWeekStart)) break
            val validDays = TaskFrequency.validDaysInWeek(task, weekStart)
            if (validDays <= 0) {
                weekStart = weekStart.minusWeeks(1)
                continue
            }
            val target = weeklyTarget(task, weekStart)
            val weekEnd = weekStart.plusDays(6)
            val done = task.checkIns.count { raw ->
                val date = DateText.parse(raw) ?: return@count false
                !date.isBefore(weekStart) && !date.isAfter(weekEnd) && TaskFrequency.isWithinDates(task, date)
            }
            if (target == 0) {
                // 整周有效日全部请假：豁免桥接，不断签也不加天数
                weekStart = weekStart.minusWeeks(1)
                continue
            }
            if (done < target) break
            streak += done
            weekStart = weekStart.minusWeeks(1)
        }
        return streak
    }

    private fun longestStreakWeeklyQuota(task: HabitTask, today: LocalDate): Int {
        if (task.checkIns.isEmpty()) return 0
        val checkInDates = task.checkIns.mapNotNull { DateText.parse(it) }.distinct()
        if (checkInDates.isEmpty()) return 0
        val created = DateText.parse(task.createdDate) ?: checkInDates.minOrNull() ?: return 0
        val endDate = TaskExpiry.endDateOf(task)
        val endLimit = if (endDate != null && endDate.isBefore(today)) endDate else today
        if (endLimit.isBefore(created)) return 0
        val lastWeekStart = TaskFrequency.weekStart(endLimit)
        val currentOpenWeek = endDate == null || !endDate.isBefore(today)

        var best = 0
        var run = 0
        var weekStart = TaskFrequency.weekStart(created)
        while (!weekStart.isAfter(lastWeekStart)) {
            val validDays = TaskFrequency.validDaysInWeek(task, weekStart)
            if (validDays > 0) {
                val weekEnd = weekStart.plusDays(6)
                val done = task.checkIns.count { raw ->
                    val date = DateText.parse(raw) ?: return@count false
                    !date.isBefore(weekStart) && !date.isAfter(weekEnd) &&
                        TaskFrequency.isWithinDates(task, date) && !date.isAfter(endLimit)
                }
                val target = weeklyTarget(task, weekStart)
                when {
                    target == 0 -> Unit // 整周请假豁免：桥接不断签、不加天数
                    weekStart == lastWeekStart && currentOpenWeek -> run += done
                    done < target -> run = 0
                    else -> run += done
                }
                if (run > best) best = run
            }
            weekStart = weekStart.plusWeeks(1)
        }
        return best
    }
}