package com.example.dakadaka

import com.example.dakadaka.data.CheckInRecord
import com.example.dakadaka.data.CheckInSkipMutation
import com.example.dakadaka.data.CheckInSkipRules
import com.example.dakadaka.data.CheckInStats
import com.example.dakadaka.data.CountdownEvent
import com.example.dakadaka.data.CountdownOrdering
import com.example.dakadaka.data.CountdownRepeat
import com.example.dakadaka.data.FrequencyType
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.MonthCellState
import com.example.dakadaka.data.MonthGridCalculator
import com.example.dakadaka.data.StatsCalculator
import com.example.dakadaka.data.TaskEditInput
import com.example.dakadaka.data.TaskFrequency
import com.example.dakadaka.data.TimeSlot
import com.example.dakadaka.data.backup.BackupCodec
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** v0.7.0 纯逻辑单测：请假/跳过、时段、周配额折算、备份 schema 5、月度格子与倒数日排序。 */
class V70LogicTest {

    private fun task(
        id: String = "t1",
        createdDate: String = "2026-12-01",
        checkIns: Set<String> = emptySet(),
        endDate: String? = null,
        frequencyType: FrequencyType = FrequencyType.DAILY,
        frequencyValue: Int = TaskFrequency.ALL_DAYS_MASK,
        checkInRecords: Map<String, CheckInRecord> = emptyMap(),
        timeSlot: TimeSlot = TimeSlot.ANYTIME
    ): HabitTask = HabitTask(
        id = id,
        name = "测试任务",
        emoji = "✅",
        colorIndex = 0,
        createdDate = createdDate,
        checkIns = checkIns,
        endDate = endDate,
        frequencyType = frequencyType,
        frequencyValue = frequencyValue,
        checkInRecords = checkInRecords,
        timeSlot = timeSlot
    )

    private fun skipped(date: String, note: String? = null): CheckInRecord =
        CheckInRecord(date = date, count = 0, done = false, note = note, skipped = true)

    private fun done(date: String, note: String? = null): CheckInRecord =
        CheckInRecord(date = date, count = 1, done = true, note = note, skipped = false)

    // ---------- 1. 时段解析 ----------

    @Test
    fun timeSlot_fromStorage_andDefaults() {
        assertEquals(TimeSlot.ANYTIME, TimeSlot.fromStorage(null))
        assertEquals(TimeSlot.ANYTIME, TimeSlot.fromStorage(""))
        assertEquals(TimeSlot.ANYTIME, TimeSlot.fromStorage("NOON"))
        assertEquals(TimeSlot.MORNING, TimeSlot.fromStorage("MORNING"))
        assertEquals(TimeSlot.EVENING, TimeSlot.fromStorage("EVENING"))
        assertEquals("晨间", TimeSlot.MORNING.label)
        assertEquals("晚间", TimeSlot.EVENING.label)
        assertEquals("随时", TimeSlot.ANYTIME.label)

        assertEquals(TimeSlot.ANYTIME, task().timeSlot)
        val input = TaskEditInput(
            name = "早读",
            emoji = "📚",
            colorIndex = 1,
            reminderTime = null,
            reminderMessage = null
        )
        assertEquals(TimeSlot.ANYTIME, input.timeSlot)
    }

    // ---------- 2. skipped 状态与 allRecords 互斥 ----------

    @Test
    fun skippedRecord_mutualExclusion_andAllRecords() {
        val t = task(
            createdDate = "2026-12-01",
            checkIns = setOf("2026-12-01"),
            checkInRecords = mapOf(
                "2026-12-01" to done("2026-12-01", note = "完成"),
                "2026-12-02" to skipped("2026-12-02", note = "感冒请假"),
                // 脏数据：done=true 又带 skipped=true → 以 done 为准
                "2026-12-03" to CheckInRecord("2026-12-03", count = 1, done = true, note = null, skipped = true)
            )
        )
        assertTrue(t.doneOn("2026-12-01"))
        assertFalse(t.skippedOn("2026-12-01"))

        assertFalse(t.doneOn("2026-12-02"))
        assertTrue(t.skippedOn("2026-12-02"))
        assertEquals(0, t.countOn("2026-12-02"))
        assertEquals("感冒请假", t.noteOn("2026-12-02"))

        assertTrue(t.doneOn("2026-12-03"))
        assertFalse(t.skippedOn("2026-12-03"))

        val all = t.allRecords().associateBy { it.date }
        assertEquals(setOf("2026-12-01", "2026-12-02", "2026-12-03"), all.keys)
        assertTrue(all.getValue("2026-12-02").skipped)
        assertFalse(all.getValue("2026-12-02").done)
        assertFalse(all.getValue("2026-12-03").skipped)
        assertTrue(all.getValue("2026-12-03").done)

        // 旧数据只有 checkIns、没有 checkInRecords：自动补成 done=true、skipped=false 的记录
        val legacy = task(checkIns = setOf("2026-12-05"))
        val legacyRecord = legacy.allRecords().single()
        assertEquals("2026-12-05", legacyRecord.date)
        assertTrue(legacyRecord.done)
        assertFalse(legacyRecord.skipped)
        assertEquals(1, legacyRecord.count)
    }

    // ---------- 2b. 请假状态机（仓库与单测共用的纯规则） ----------

    @Test
    fun skipStateMachine_skipKeepsNoteAndClearsDone() {
        val withNote = CheckInSkipRules.toSkipped("感冒请假") as CheckInSkipMutation.Upsert
        assertEquals(0, withNote.count)
        assertFalse(withNote.done)
        assertTrue(withNote.skipped)
        assertEquals("感冒请假", withNote.note)

        val withoutNote = CheckInSkipRules.toSkipped(null) as CheckInSkipMutation.Upsert
        assertEquals(0, withoutNote.count)
        assertFalse(withoutNote.done)
        assertTrue(withoutNote.skipped)
        assertNull(withoutNote.note)
    }

    @Test
    fun skipStateMachine_cancelWithoutNoteDeletesRow_withNoteKeepsNote() {
        // 无随笔、无次数：取消请假时整行删除
        assertEquals(CheckInSkipMutation.Delete, CheckInSkipRules.fromSkipped(count = 0, note = null))
        // 有随笔：保留随笔并回到未打卡（count=0、done=false、skipped=false）
        val kept = CheckInSkipRules.fromSkipped(count = 0, note = "调整状态") as CheckInSkipMutation.Upsert
        assertEquals(0, kept.count)
        assertFalse(kept.done)
        assertFalse(kept.skipped)
        assertEquals("调整状态", kept.note)
        // 有次数残留：同样保留并清空次数与标记
        val cleared = CheckInSkipRules.fromSkipped(count = 2, note = null) as CheckInSkipMutation.Upsert
        assertEquals(0, cleared.count)
        assertFalse(cleared.done)
        assertFalse(cleared.skipped)
    }

    @Test
    fun skipStateMachine_advanceOnSkippedCancelsSkip_andCheckInClearsSkipped() {
        // 已请假且未达标：单击圆圈接管为取消请假、回到待打卡
        val day = skipped("2026-12-02", note = "感冒请假")
        val cancelKeepsNote = CheckInSkipRules.cancelSkipOnAdvance(
            skipped = day.skipped,
            done = day.done,
            count = day.count,
            note = day.note
        ) as CheckInSkipMutation.Upsert
        assertEquals(0, cancelKeepsNote.count)
        assertFalse(cancelKeepsNote.done)
        assertFalse(cancelKeepsNote.skipped)
        assertEquals("感冒请假", cancelKeepsNote.note)

        // 已请假但没有随笔：取消请假后回到 0 次待打卡（删行）
        assertEquals(
            CheckInSkipMutation.Delete,
            CheckInSkipRules.cancelSkipOnAdvance(
                skipped = true,
                done = false,
                count = 0,
                note = null
            )
        )

        // 未请假或已达标：不归请假状态机处理，走常规计次 / 重置
        assertNull(CheckInSkipRules.cancelSkipOnAdvance(skipped = false, done = false, count = 0, note = null))
        assertNull(CheckInSkipRules.cancelSkipOnAdvance(skipped = false, done = true, count = 1, note = "完成"))
        // 脏数据 done 与 skipped 同时为真：以打卡为准，不当作请假取消
        assertNull(CheckInSkipRules.cancelSkipOnAdvance(skipped = true, done = true, count = 1, note = null))

        // toggle / mark / 有效计次写入打卡后，请假标记一律清除
        assertFalse(CheckInSkipRules.skippedAfterCheckIn())
        val checkedViaToggle = CheckInRecord(
            date = "2026-12-02",
            count = 1,
            done = true,
            note = day.note,
            skipped = CheckInSkipRules.skippedAfterCheckIn()
        )
        assertTrue(checkedViaToggle.done)
        assertFalse(checkedViaToggle.skipped)
    }

    // ---------- 3. 每天：请假桥接不断签、不虚增 ----------

    @Test
    fun dailySkipped_bridgesStreakWithoutInflating() {
        val t = task(
            createdDate = "2026-12-01",
            checkIns = setOf("2026-12-01", "2026-12-03"),
            checkInRecords = mapOf(
                "2026-12-01" to done("2026-12-01"),
                "2026-12-02" to skipped("2026-12-02"),
                "2026-12-03" to done("2026-12-03")
            )
        )
        val anchor = LocalDate.of(2026, 12, 3)
        assertEquals(2, CheckInStats.currentStreak(t, anchor))
        assertEquals(2, CheckInStats.longestStreak(t, anchor))
        // 累计只算完成天数：2 天，不含请假日
        assertEquals(2, CheckInStats.total(t.checkIns))
    }

    @Test
    fun dailySkippedToday_doesNotBreakStreak() {
        val t = task(
            createdDate = "2026-12-01",
            checkIns = setOf("2026-12-01", "2026-12-02", "2026-12-03"),
            checkInRecords = mapOf(
                "2026-12-03" to done("2026-12-03"),
                "2026-12-04" to skipped("2026-12-04")
            )
        )
        val today = LocalDate.of(2026, 12, 4)
        // 今天请假：从今天起循环，请假桥接不计数 → 3
        assertEquals(3, CheckInStats.currentStreak(t, today))
        // 明天（12-05）既未打卡也未请假：自动从昨天算起，仍穿过 12-04 请假桥接 → 3
        assertEquals(3, CheckInStats.currentStreak(t, today.plusDays(1)))
        val longest = CheckInStats.longestStreak(t, today)
        assertEquals(3, longest)
        assertTrue(CheckInStats.currentStreak(t, today) <= longest)
    }

    @Test
    fun dailySkippedWithoutAnyDone_hasZeroStreak() {
        val t = task(
            createdDate = "2026-12-01",
            checkIns = emptySet(),
            checkInRecords = mapOf("2026-12-01" to skipped("2026-12-01"))
        )
        val day = LocalDate.of(2026, 12, 1)
        assertEquals(0, CheckInStats.currentStreak(t, day))
        assertEquals(0, CheckInStats.longestStreak(t, day))
        assertEquals(0, CheckInStats.total(t.checkIns))
    }

    // ---------- 4. 指定星期：请假日视同休息日桥接 ----------

    @Test
    fun daysOfWeek_skippedScheduledDayBridgesStreak() {
        // 周一(1) + 周三(4) + 周五(16) = 21；2026-12-02 是周三，12-04 周五，12-07 周一
        val mask = 21
        val t = task(
            createdDate = "2026-12-02",
            checkIns = setOf("2026-12-02", "2026-12-07"),
            frequencyType = FrequencyType.DAYS_OF_WEEK,
            frequencyValue = mask,
            checkInRecords = mapOf(
                "2026-12-02" to done("2026-12-02"),
                "2026-12-04" to skipped("2026-12-04"),
                "2026-12-07" to done("2026-12-07")
            )
        )
        val anchor = LocalDate.of(2026, 12, 7)
        assertEquals(2, CheckInStats.currentStreak(t, anchor))
        assertEquals(2, CheckInStats.longestStreak(t, anchor))

        // createdDate = 12-02：11-30、12-01 在创建前，不计入有效天数 → 当周有效 5 天
        val weekStart = LocalDate.of(2026, 11, 30)
        assertEquals(5, TaskFrequency.validDaysInWeek(t, weekStart))
        assertEquals(1, TaskFrequency.skippedDaysInWeek(t, weekStart))
    }

    // ---------- 5. 每周 N 次：部分请假折算配额 ----------

    @Test
    fun weeklyQuota_skippedDaysFoldIntoWeeklyTarget() {
        // 每周 6 次，2026-12-07（周一）创建，请假 3 天 → 当周有效目标 = min(6, 7-3) = 4
        val t = task(
            createdDate = "2026-12-07",
            checkIns = setOf("2026-12-07", "2026-12-11", "2026-12-12", "2026-12-13"),
            frequencyType = FrequencyType.WEEKLY_QUOTA,
            frequencyValue = 6,
            checkInRecords = mapOf(
                "2026-12-08" to skipped("2026-12-08"),
                "2026-12-09" to skipped("2026-12-09"),
                "2026-12-10" to skipped("2026-12-10"),
                "2026-12-07" to done("2026-12-07"),
                "2026-12-11" to done("2026-12-11"),
                "2026-12-12" to done("2026-12-12"),
                "2026-12-13" to done("2026-12-13")
            )
        )
        val today = LocalDate.of(2026, 12, 13)
        assertEquals(4, CheckInStats.currentStreak(t, today))
        assertEquals(4, CheckInStats.longestStreak(t, today))

        // 统计页：区间 12-07～12-13，目标天数折算为 4，完成 4 天，完成率 100%
        val stat = StatsCalculator.taskStats(listOf(t), today, 7).single()
        assertEquals(4, stat.doneDays)
        assertEquals(4, stat.targetDays)
        assertEquals(1.0f, stat.completionRate, 0.0001f)
    }

    // ---------- 6. 每周 N 次：整周请假豁免桥接 ----------

    @Test
    fun weeklyQuota_wholeWeekSkippedBridges() {
        // 每周 2 次；第 1 周（12-01 起）完成 2 天；第 2 周（12-07～12-13）整周请假豁免；
        // 第 3 周（12-14 起）完成 2 天 → 当前连续与最长连续都为 4 天
        val records = mutableMapOf<String, CheckInRecord>()
        val checkIns = linkedSetOf("2026-12-01", "2026-12-02", "2026-12-14", "2026-12-15")
        checkIns.forEach { records[it] = done(it) }
        for (day in 7..13) {
            val key = "2026-12-%02d".format(day)
            records[key] = skipped(key)
        }
        val t = task(
            createdDate = "2026-12-01",
            checkIns = checkIns,
            frequencyType = FrequencyType.WEEKLY_QUOTA,
            frequencyValue = 2,
            checkInRecords = records
        )
        val today = LocalDate.of(2026, 12, 15)
        assertEquals(4, CheckInStats.currentStreak(t, today))
        assertEquals(4, CheckInStats.longestStreak(t, today))
    }

    // ---------- 7. isDueOn 豁免与 restLabel 文案 ----------

    @Test
    fun skippedToday_isNotDue_andRestLabelShowsSeries() {
        val today = LocalDate.of(2026, 12, 18)
        val t = task(
            createdDate = "2026-12-01",
            checkIns = setOf("2026-12-15", "2026-12-16", "2026-12-17"),
            checkInRecords = mapOf(
                "2026-12-17" to done("2026-12-17"),
                "2026-12-18" to skipped("2026-12-18", note = "今天有事")
            )
        )
        assertFalse(TaskFrequency.isDueOn(t, today))
        // 没有请假时是待办
        assertTrue(TaskFrequency.isDueOn(t, today.minusDays(1)))
        assertEquals(
            "今日已请假 · 连续 3 天",
            TaskFrequency.restLabel(t, today)
        )
        assertNull(TaskFrequency.restLabel(t, today.minusDays(1)))
    }

    // ---------- 8. 完成率分母豁免请假日 ----------

    @Test
    fun stats_excludesSkippedDayFromDenominator() {
        val today = LocalDate.of(2026, 12, 16)
        val daily = task(
            createdDate = "2026-12-14",
            checkIns = setOf("2026-12-14", "2026-12-15"),
            checkInRecords = mapOf(
                "2026-12-14" to done("2026-12-14"),
                "2026-12-15" to done("2026-12-15"),
                "2026-12-16" to skipped("2026-12-16")
            )
        )
        val completion = StatsCalculator.dailyCompletion(listOf(daily), today, 3)
        assertEquals(3, completion.size)
        assertEquals(1, completion[0].done)
        assertEquals(1, completion[0].total)
        assertEquals(1, completion[1].done)
        assertEquals(1, completion[1].total)
        // 12-16 当天请假：不计入分母也不计完成
        assertEquals(0, completion[2].done)
        assertEquals(0, completion[2].total)
        assertEquals(2, StatsCalculator.totalDone(completion))
        assertEquals(2, StatsCalculator.totalTarget(completion))
        assertEquals(1.0f, StatsCalculator.completionRate(completion), 0.0001f)

        val stat = StatsCalculator.taskStats(listOf(daily), today, 7).single()
        assertEquals(2, stat.doneDays)
        assertEquals(2, stat.targetDays)
        assertEquals(1.0f, stat.completionRate, 0.0001f)

        // 指定星期（周一 + 周三）：12-14 周一计入，12-16 周三请假剔除 → 分母 1
        val monWed = task(
            createdDate = "2026-12-14",
            checkIns = setOf("2026-12-14"),
            frequencyType = FrequencyType.DAYS_OF_WEEK,
            frequencyValue = 1 or 4,
            checkInRecords = mapOf(
                "2026-12-14" to done("2026-12-14"),
                "2026-12-16" to skipped("2026-12-16")
            )
        )
        val monWedStat = StatsCalculator.taskStats(listOf(monWed), today, 7).single()
        assertEquals(1, monWedStat.doneDays)
        assertEquals(1, monWedStat.targetDays)
        val monWedDaily = StatsCalculator.dailyCompletion(listOf(monWed), today, 7)
        assertEquals(0, monWedDaily.first { it.date == LocalDate.of(2026, 12, 16) }.total)
    }

    // ---------- 9. 备份 schema 5：timeSlot 与 skipped 往返 ----------

    @Test
    fun backupCodec_schema5_roundTripsTimeSlotAndSkipped() {
        assertEquals(8, BackupCodec.SCHEMA_VERSION)
        val t = task(
            createdDate = "2026-12-01",
            checkIns = setOf("2026-12-01"),
            checkInRecords = mapOf(
                "2026-12-01" to done("2026-12-01", note = "完成"),
                "2026-12-02" to skipped("2026-12-02", note = "生病请假")
            ),
            timeSlot = TimeSlot.MORNING
        )
        val raw = BackupCodec.encode(listOf(t), appVersion = "0.7.0")
        val root = JSONObject(raw)
        assertEquals(8, root.getInt("schemaVersion"))
        val taskJson = root.getJSONArray("tasks").getJSONObject(0)
        assertEquals("MORNING", taskJson.getString("timeSlot"))
        val records = taskJson.getJSONArray("checkInRecords")
        val byDate = (0 until records.length()).associate { i ->
            val rec = records.getJSONObject(i)
            rec.getString("date") to rec
        }
        assertFalse(byDate.getValue("2026-12-01").getBoolean("skipped"))
        assertTrue(byDate.getValue("2026-12-02").getBoolean("skipped"))
        assertFalse(byDate.getValue("2026-12-02").getBoolean("done"))

        val decoded = BackupCodec.decode(raw)
        assertEquals(8, decoded.schemaVersion)
        val restored = decoded.tasks.single()
        assertEquals(TimeSlot.MORNING, restored.timeSlot)
        assertTrue(restored.doneOn("2026-12-01"))
        assertTrue(restored.skippedOn("2026-12-02"))
        assertEquals("生病请假", restored.noteOn("2026-12-02"))
        assertEquals(0, restored.countOn("2026-12-02"))
        assertEquals(setOf("2026-12-01"), restored.checkIns)
    }

    @Test
    fun backupCodec_v4Legacy_defaultsToAnytimeAndNotSkipped() {
        val legacy = BackupCodec.decode(
            """{"schemaVersion":4,"tasks":[{"id":"a","name":"喝水","createdDate":"2026-12-01","checkIns":["2026-12-01"]}]}"""
        )
        val t = legacy.tasks.single()
        assertEquals(TimeSlot.ANYTIME, t.timeSlot)
        assertTrue(t.doneOn("2026-12-01"))
        assertFalse(t.skippedOn("2026-12-01"))
    }

    // ---------- 10. 月度格子矩阵 ----------

    @Test
    fun monthGridCalculator_coversAllStates() {
        // 2026-12-01 是周二：月初 1 格留白；12 月 31 天 → 1+31=32 ≤ 35 → 5 行 = 35 格
        val t = task(
            createdDate = "2026-12-10",
            endDate = "2026-12-25",
            checkIns = setOf("2026-12-12", "2026-12-13"),
            checkInRecords = mapOf(
                "2026-12-11" to skipped("2026-12-11"),
                "2026-12-12" to done("2026-12-12"),
                "2026-12-13" to done("2026-12-13")
            )
        )
        val today = LocalDate.of(2026, 12, 16)
        val cells = MonthGridCalculator.buildMonthCells(t, YearMonth.of(2026, 12), today)
        assertEquals(35, cells.size)
        assertEquals(5, MonthGridCalculator.rowCount(cells))

        // 索引 0 为周一留白，day = d 位于索引 d
        assertEquals(MonthCellState.LEADING_EMPTY, cells[0].state)
        assertNull(cells[0].day)
        assertEquals(MonthCellState.OUT_OF_RANGE, cells[1].state) // 创建前
        assertEquals(MonthCellState.OUT_OF_RANGE, cells[9].state) // 12-09 创建前
        assertEquals(10, cells[10].day)
        assertEquals(MonthCellState.PENDING, cells[10].state)
        assertEquals(MonthCellState.SKIPPED, cells[11].state)
        assertEquals(MonthCellState.DONE, cells[12].state)
        assertEquals(MonthCellState.DONE, cells[13].state)
        assertEquals(MonthCellState.PENDING, cells[15].state)
        assertFalse(cells[15].isToday)
        assertEquals(MonthCellState.PENDING, cells[16].state) // 今天：过去未打卡 → PENDING + isToday
        assertTrue(cells[16].isToday)
        assertEquals(MonthCellState.FUTURE, cells[17].state)
        assertEquals(MonthCellState.FUTURE, cells[25].state)
        assertEquals(MonthCellState.OUT_OF_RANGE, cells[26].state) // 截止后

        // 2026-08-01 是周六：月初 5 格留白，31 天 → 36 格 → 6 行 = 42 格
        val aug = MonthGridCalculator.buildMonthCells(
            task(createdDate = "2026-01-01"),
            YearMonth.of(2026, 8),
            LocalDate.of(2026, 8, 20)
        )
        assertEquals(42, aug.size)
        assertEquals(6, MonthGridCalculator.rowCount(aug))
        assertEquals(MonthCellState.LEADING_EMPTY, aug[0].state)
        assertEquals(MonthCellState.LEADING_EMPTY, aug[4].state)
        assertEquals(1, aug[5].day)
        assertEquals(31, aug[35].day)
        assertEquals(MonthCellState.LEADING_EMPTY, aug[36].state)
        assertNull(aug[41].day)
        assertTrue(aug[5 + 19].isToday) // 8 月 20 日
    }

    // ---------- 11. 倒数日统一排序 ----------

    @Test
    fun countdownOrdering_futureFirstPastLast() {
        val today = LocalDate.of(2026, 12, 18)
        val events = listOf(
            CountdownEvent("c1", "考试", "2026-12-21", CountdownRepeat.NONE, sortOrder = 0),
            CountdownEvent("c2", "纪念日", "2026-12-10", CountdownRepeat.NONE, sortOrder = 0),
            CountdownEvent("c3", "今天", "2026-12-18", CountdownRepeat.NONE, sortOrder = 0),
            CountdownEvent("c4", "生日", "2005-10-11", CountdownRepeat.YEARLY, sortOrder = 0),
            CountdownEvent("c5", "更早", "2026-12-01", CountdownRepeat.NONE, sortOrder = 0)
        )
        val sorted = CountdownOrdering.sorted(events, today)
        assertEquals(listOf("c3", "c1", "c4", "c2", "c5"), sorted.map { it.first.id })
        assertEquals(0L, sorted[0].second.primaryDays)
        assertEquals(3L, sorted[1].second.primaryDays)
        assertEquals(-8L, sorted[3].second.primaryDays)
        assertEquals(-17L, sorted[4].second.primaryDays)
        // 重复事件主天数恒 >= 0
        assertTrue(sorted[2].second.primaryDays >= 0)
    }
}