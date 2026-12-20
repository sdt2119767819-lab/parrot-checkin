package com.example.dakadaka

import com.example.dakadaka.data.CheckInCounter
import com.example.dakadaka.data.CheckInNote
import com.example.dakadaka.data.CheckInRecord
import com.example.dakadaka.data.CheckInStats
import com.example.dakadaka.data.CountdownEvent
import com.example.dakadaka.data.CountdownRepeat
import com.example.dakadaka.data.FocusSession
import com.example.dakadaka.data.FocusStats
import com.example.dakadaka.data.FrequencyType
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.StatsCalculator
import com.example.dakadaka.data.TaskFrequency
import com.example.dakadaka.data.backup.BackupCodec
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class V60LogicTest {

    private fun task(
        id: String = "t1",
        createdDate: String = "2026-12-01",
        checkIns: Set<String> = emptySet(),
        paused: Boolean = false,
        endDate: String? = null,
        frequencyType: FrequencyType = FrequencyType.DAILY,
        frequencyValue: Int = TaskFrequency.ALL_DAYS_MASK,
        dailyTarget: Int = 1,
        checkInRecords: Map<String, CheckInRecord> = emptyMap()
    ): HabitTask = HabitTask(
        id = id,
        name = "测试任务",
        emoji = "✅",
        colorIndex = 0,
        createdDate = createdDate,
        checkIns = checkIns,
        paused = paused,
        endDate = endDate,
        frequencyType = frequencyType,
        frequencyValue = frequencyValue,
        dailyTarget = dailyTarget,
        checkInRecords = checkInRecords
    )

    // ---------- 频率判断 ----------

    @Test
    fun frequency_dailyAndDaysOfWeek_isDueOn() {
        val today = LocalDate.of(2026, 12, 18) // 星期五
        val daily = task(createdDate = "2026-12-01")
        assertTrue(TaskFrequency.isDueOn(daily, today))
        assertTrue(TaskFrequency.isDueOn(daily, LocalDate.of(2026, 12, 1)))
        assertFalse(TaskFrequency.isDueOn(daily, LocalDate.of(2026, 11, 30)))
        assertTrue(TaskFrequency.isDueOn(daily, LocalDate.of(2027, 1, 1))) // 永久任务
        assertFalse(TaskFrequency.isDueOn(daily.copy(endDate = "2026-12-31"), LocalDate.of(2027, 1, 1)))
        assertFalse(TaskFrequency.isDueOn(daily.copy(endDate = "2026-12-17"), today))
        assertFalse(TaskFrequency.isDueOn(daily.copy(paused = true), today))

        // 周一(1) + 周三(4) + 周五(16) = 21
        val monWedFri = task(
            createdDate = "2026-12-01",
            frequencyType = FrequencyType.DAYS_OF_WEEK,
            frequencyValue = 21
        )
        assertTrue(TaskFrequency.isDueOn(monWedFri, LocalDate.of(2026, 12, 18))) // 周五
        assertFalse(TaskFrequency.isDueOn(monWedFri, LocalDate.of(2026, 12, 17))) // 周四
        assertTrue(TaskFrequency.isDueOn(monWedFri, LocalDate.of(2026, 12, 21))) // 周一
        assertFalse(TaskFrequency.isDueOn(monWedFri.copy(paused = true), LocalDate.of(2026, 12, 21)))
        assertEquals("每周一、三、五", TaskFrequency.description(monWedFri))
        assertEquals("周一、三、五 · 今日休息", TaskFrequency.restLabel(monWedFri, LocalDate.of(2026, 12, 17)))
        assertNull(TaskFrequency.restLabel(monWedFri, LocalDate.of(2026, 12, 18)))

        // 全不选（0）被规整为至少周一，避免任务永远不触发
        assertEquals(1, TaskFrequency.sanitizeValue(FrequencyType.DAYS_OF_WEEK, 0))
        assertEquals("周一", TaskFrequency.daysOfWeekLabel(0))
        assertTrue(TaskFrequency.isDueOn(monWedFri.copy(frequencyValue = 0), LocalDate.of(2026, 12, 21)))
        assertFalse(TaskFrequency.isDueOn(monWedFri.copy(frequencyValue = 0), LocalDate.of(2026, 12, 22)))
    }

    @Test
    fun frequency_weeklyQuota_dueUntilQuotaReachedAndResetsNextWeek() {
        val quota3 = task(
            createdDate = "2026-12-07", // 周一
            frequencyType = FrequencyType.WEEKLY_QUOTA,
            frequencyValue = 3,
            checkIns = setOf("2026-12-14", "2026-12-15")
        )
        // 本周（12-14 ~ 12-20）已达标 2 天 < 3，周三仍待打卡
        assertTrue(TaskFrequency.isDueOn(quota3, LocalDate.of(2026, 12, 16)))
        assertEquals("每周 3 次", TaskFrequency.description(quota3))

        // 再完成一天，本周打满 3 次：未打卡的周四/周五今日休息
        val filled = quota3.copy(checkIns = quota3.checkIns + "2026-12-16")
        assertTrue(TaskFrequency.isDueOn(filled, LocalDate.of(2026, 12, 16))) // 当天已达标的日子仍显示已打卡
        assertFalse(TaskFrequency.isDueOn(filled, LocalDate.of(2026, 12, 17)))
        assertFalse(TaskFrequency.isDueOn(filled, LocalDate.of(2026, 12, 18)))
        assertEquals("每周 3 次 · 本周已达标", TaskFrequency.restLabel(filled, LocalDate.of(2026, 12, 17)))

        // 下周一（12-21）跨周清零，重新需要打卡
        assertTrue(TaskFrequency.isDueOn(filled, LocalDate.of(2026, 12, 21)))
        assertNull(TaskFrequency.restLabel(filled, LocalDate.of(2026, 12, 21)))
    }

    // ---------- 连续天数 ----------

    @Test
    fun checkInStats_daysOfWeek_skipsRestDaysAndBreaksOnMissedScheduledDay() {
        // 周一(1) + 周三(4) + 周五(16) = 21；2026-12-07 是周一
        val base = task(
            createdDate = "2026-12-07",
            checkIns = setOf("2026-12-07", "2026-12-09", "2026-12-11"),
            frequencyType = FrequencyType.DAYS_OF_WEEK,
            frequencyValue = 21
        )
        // 周六（非指定星期）未打卡直接跳过
        assertEquals(3, CheckInStats.currentStreak(base, LocalDate.of(2026, 12, 12)))
        // 周一当天还没打卡：允许从前一天算起
        assertEquals(3, CheckInStats.currentStreak(base, LocalDate.of(2026, 12, 14)))
        // 周二回看：周一是指定星期且缺卡，连续中断
        assertEquals(0, CheckInStats.currentStreak(base, LocalDate.of(2026, 12, 15)))

        // 非指定星期几（周二）超额打卡也计入连续
        val withExtra = base.copy(checkIns = base.checkIns + "2026-12-08")
        assertEquals(4, CheckInStats.currentStreak(withExtra, LocalDate.of(2026, 12, 12)))
        assertEquals(4, CheckInStats.longestStreak(withExtra, LocalDate.of(2026, 12, 20)))

        // 之后缺一个周一，最长连续仍保留 4 天
        val later = withExtra.copy(checkIns = withExtra.checkIns + "2026-12-16")
        assertEquals(4, CheckInStats.longestStreak(later, LocalDate.of(2026, 12, 20)))
        assertEquals(1, CheckInStats.currentStreak(later, LocalDate.of(2026, 12, 16)))
    }

    @Test
    fun checkInStats_weeklyQuota_accumulatesCompletedWeeksAndBreaksAcrossMissedWeek() {
        val quota2 = task(
            createdDate = "2026-12-07", // 周一
            checkIns = setOf(
                "2026-12-08", "2026-12-10", // 第 1 周完成 2 次
                "2026-12-15", "2026-12-17", // 第 2 周完成 2 次
                "2026-12-22"                // 当前周（第 3 周）完成 1 次
            ),
            frequencyType = FrequencyType.WEEKLY_QUOTA,
            frequencyValue = 2
        )
        val anchor = LocalDate.of(2026, 12, 23) // 周三
        assertEquals(5, CheckInStats.currentStreak(quota2, anchor))
        assertEquals(5, CheckInStats.longestStreak(quota2, anchor))
        assertEquals(5, CheckInStats.longestStreak(quota2, LocalDate.of(2026, 12, 27)))

        // 第 2 周只完成 1 次（未达配额）：当前周 1 次后在此中断
        val broken = quota2.copy(checkIns = quota2.checkIns - "2026-12-17")
        assertEquals(1, CheckInStats.currentStreak(broken, anchor))
        assertEquals(2, CheckInStats.longestStreak(broken, anchor))
    }

    @Test
    fun checkInStats_weeklyQuota_partialCreatedWeekUsesValidDayTarget() {
        // 任务 12-10（周四）创建，首周只剩 4 天，配额 3 次仍要求 3 次
        val partial = task(
            createdDate = "2026-12-10",
            checkIns = setOf("2026-12-10", "2026-12-11", "2026-12-12"),
            frequencyType = FrequencyType.WEEKLY_QUOTA,
            frequencyValue = 3
        )
        assertEquals(3, CheckInStats.currentStreak(partial, LocalDate.of(2026, 12, 13)))

        // 配额 6 次但首周只有 4 个有效日：目标降为 min(6, 4) = 4，完成 3 天仍中断（当前周 0 次）
        val partialHighQuota = task(
            createdDate = "2026-12-10",
            checkIns = setOf("2026-12-10", "2026-12-11", "2026-12-12"),
            frequencyType = FrequencyType.WEEKLY_QUOTA,
            frequencyValue = 6
        )
        // 当前周（12-07 ~ 12-13）本身是“尚未结束/参考周”，3 天直接计入
        assertEquals(3, CheckInStats.currentStreak(partialHighQuota, LocalDate.of(2026, 12, 13)))
        // 下一周周一看历史首周：要求 4 天只完成 3 天 -> 历史中断
        assertEquals(0, CheckInStats.currentStreak(partialHighQuota, LocalDate.of(2026, 12, 14)))
    }

    // ---------- 统计回顾 ----------

    @Test
    fun statsCalculator_dailyCompletionAndTargetDaysByFrequency() {
        val today = LocalDate.of(2026, 12, 18) // 周五

        val daily = task(createdDate = "2026-12-14", checkIns = setOf("2026-12-15", "2026-12-18"))
        val dailyRange = StatsCalculator.dailyCompletion(listOf(daily), today, 5)
        assertEquals(listOf(0, 1, 0, 0, 1), dailyRange.map { it.done })
        assertEquals(listOf(1, 1, 1, 1, 1), dailyRange.map { it.total })
        assertEquals(0.4f, StatsCalculator.completionRate(dailyRange), 0.0001f)
        val dailyStat = StatsCalculator.taskStats(listOf(daily), today, 5).single()
        assertEquals(5, dailyStat.targetDays)
        assertEquals(2, dailyStat.doneDays)

        // 指定星期：周一/三/五；周二超额打卡也计入分母与完成率，且完成率封顶 1
        val monWedFri = task(
            createdDate = "2026-12-14",
            checkIns = setOf("2026-12-14", "2026-12-15", "2026-12-16", "2026-12-18"),
            frequencyType = FrequencyType.DAYS_OF_WEEK,
            frequencyValue = 21
        )
        val fixedRange = StatsCalculator.dailyCompletion(listOf(monWedFri), today, 5)
        // 14 周一、15 周二（超额）、16 周三、17 周四休息不计、18 周五
        assertEquals(listOf(1, 1, 1, 0, 1), fixedRange.map { it.total })
        assertEquals(listOf(1, 1, 1, 0, 1), fixedRange.map { it.done })
        assertEquals(1f, StatsCalculator.completionRate(fixedRange), 0.0001f)
        val fixedStat = StatsCalculator.taskStats(listOf(monWedFri), today, 5).single()
        assertEquals(3, fixedStat.targetDays)
        assertEquals(4, fixedStat.doneDays)
        assertEquals(1f, fixedStat.completionRate, 0.0001f)
    }

    @Test
    fun statsCalculator_weeklyQuotaEligibilityAndTargetDays() {
        val today = LocalDate.of(2026, 12, 18) // 周五，本周 12-14 ~ 12-20

        // 本周尚未打满 3 次：当周每天都计入分母
        val notFull = task(
            createdDate = "2026-12-07",
            checkIns = setOf("2026-12-15", "2026-12-16"),
            frequencyType = FrequencyType.WEEKLY_QUOTA,
            frequencyValue = 3
        )
        val notFullRange = StatsCalculator.dailyCompletion(listOf(notFull), today, 5)
        assertEquals(listOf(1, 1, 1, 1, 1), notFullRange.map { it.total })
        assertEquals(listOf(0, 1, 1, 0, 0), notFullRange.map { it.done })

        // 本周已打满 3 次：未打卡的休息日不再计入分母，避免拉低完成率
        val full = notFull.copy(checkIns = notFull.checkIns + "2026-12-17")
        val fullRange = StatsCalculator.dailyCompletion(listOf(full), today, 5)
        assertEquals(listOf(0, 1, 1, 1, 0), fullRange.map { it.total })
        assertEquals(listOf(0, 1, 1, 1, 0), fullRange.map { it.done })
        assertEquals(1f, StatsCalculator.completionRate(fullRange), 0.0001f)

        val fullStat = StatsCalculator.taskStats(listOf(full), today, 5).single()
        assertEquals(3, fullStat.targetDays)
        assertEquals(3, fullStat.doneDays)
        assertEquals(1f, fullStat.completionRate, 0.0001f)

        // 两周区间：每周各折算 min(quota, 有效天数) = 3 + 3 = 6，超额完成时完成率封顶 1
        val overDone = full.copy(
            checkIns = full.checkIns + setOf("2026-12-08", "2026-12-09", "2026-12-10", "2026-12-12")
        )
        val twoWeekStat = StatsCalculator.taskStats(listOf(overDone), today, 12).single()
        assertEquals(6, twoWeekStat.targetDays)
        assertEquals(7, twoWeekStat.doneDays)
        assertEquals(1f, twoWeekStat.completionRate, 0.0001f)
    }

    // ---------- 单日计次 ----------

    @Test
    fun checkInCounter_advanceReachesTargetThenResets() {
        var step = CheckInCounter.advance(currentCount = 0, currentDone = false, target = 3)
        assertEquals(1, step.count)
        assertFalse(step.done)
        assertFalse(step.reset)

        step = CheckInCounter.advance(step.count, step.done, 3)
        assertEquals(2, step.count)
        assertFalse(step.done)

        step = CheckInCounter.advance(step.count, step.done, 3)
        assertEquals(3, step.count)
        assertTrue(step.done)
        assertFalse(step.reset)

        step = CheckInCounter.advance(step.count, step.done, 3)
        assertEquals(0, step.count)
        assertFalse(step.done)
        assertTrue(step.reset)

        // 每日 1 次时等价于原来的切换
        val single = CheckInCounter.advance(0, false, 1)
        assertEquals(1, single.count)
        assertTrue(single.done)
        assertTrue(CheckInCounter.advance(1, true, 1).reset)
    }

    @Test
    fun checkInCounter_toggleMarkSetAndTargetRecalculation() {
        val toggled = CheckInCounter.toggle(currentDone = false, target = 3)
        assertEquals(3, toggled.count)
        assertTrue(toggled.done)
        val toggledOff = CheckInCounter.toggle(currentDone = true, target = 3)
        assertEquals(0, toggledOff.count)
        assertTrue(toggledOff.reset)

        val marked = CheckInCounter.mark(currentCount = 1, currentDone = false, target = 3)
        assertEquals(2, marked.count)
        assertFalse(marked.done)
        val idempotent = CheckInCounter.mark(currentCount = 3, currentDone = true, target = 3)
        assertEquals(3, idempotent.count)
        assertTrue(idempotent.done)
        assertFalse(idempotent.reset)

        val set = CheckInCounter.set(count = 2, target = 3)
        assertEquals(2, set.count)
        assertFalse(set.done)
        assertTrue(CheckInCounter.set(3, 3).done)
        assertEquals(0, CheckInCounter.set(-5, 3).count)
        assertFalse(CheckInCounter.set(0, 3).done)

        // 修改每日目标只影响重新计算的那一天（由仓库仅对今天调用）
        assertFalse(CheckInCounter.recalculateDone(count = 2, newTarget = 3))
        assertTrue(CheckInCounter.recalculateDone(count = 2, newTarget = 2))
        assertTrue(CheckInCounter.recalculateDone(count = 3, newTarget = 1))
    }

    @Test
    fun habitTask_recordsAndLegacyCheckInsRemainCompatible() {
        val legacy = task(
            checkIns = setOf("2026-12-01"),
            checkInRecords = mapOf(
                "2026-12-02" to CheckInRecord(
                    date = "2026-12-02",
                    count = 1,
                    done = false,
                    note = "  今天先开个头  "
                )
            )
        )
        assertEquals(1, legacy.countOn("2026-12-01"))
        assertTrue(legacy.doneOn("2026-12-01"))
        assertNull(legacy.noteOn("2026-12-01"))
        assertEquals(1, legacy.countOn("2026-12-02"))
        assertFalse(legacy.doneOn("2026-12-02"))
        assertEquals("今天先开个头", legacy.noteOn("2026-12-02"))

        val all = legacy.allRecords().associateBy { it.date }
        assertEquals(2, all.size)
        assertEquals(CheckInRecord("2026-12-01", 1, true, null), all["2026-12-01"])
        assertEquals("今天先开个头", all["2026-12-02"]?.note)
    }

    // ---------- 随笔清洗 ----------

    @Test
    fun checkInNote_normalizeTrimsAndTruncatesTo80() {
        assertNull(CheckInNote.normalize(null))
        assertNull(CheckInNote.normalize(""))
        assertNull(CheckInNote.normalize("   \n\t  "))
        assertEquals("今天背完了", CheckInNote.normalize("\n 今天背完了 \n"))
        val long = "字".repeat(100)
        val normalized = CheckInNote.normalize("  $long  ")
        assertNotNull(normalized)
        assertEquals(CheckInNote.MAX_LENGTH, normalized!!.length)
        assertEquals("字".repeat(80), normalized)
    }

    // ---------- 专注记录 ----------

    @Test
    fun focusStats_formatDurationAndRangeQueries() {
        assertEquals("0 分钟", FocusStats.formatDuration(0))
        assertEquals("25 分钟", FocusStats.formatDuration(25))
        assertEquals("59 分钟", FocusStats.formatDuration(59))
        assertEquals("1 小时 0 分钟", FocusStats.formatDuration(60))
        assertEquals("1 小时 30 分钟", FocusStats.formatDuration(90))
        assertEquals("2 小时 5 分钟", FocusStats.formatDuration(125))

        val sessions = listOf(
            FocusSession("f1", "t1", "2026-12-17", 25, 100L),
            FocusSession("f2", "t2", "2026-12-18", 60, 200L),
            FocusSession("f3", "t1", "2026-12-18", 30, 300L)
        )
        assertEquals(115, FocusStats.totalMinutes(sessions))
        val task1 = FocusStats.sessionsForTask(sessions, "t1")
        assertEquals(2, task1.size)
        assertEquals(55, FocusStats.totalMinutes(task1))
        val inRange = FocusStats.sessionsInRange(
            sessions,
            LocalDate.of(2026, 12, 18),
            LocalDate.of(2026, 12, 18)
        )
        assertEquals(listOf("f2", "f3"), inRange.map { it.id })
        assertEquals(90, FocusStats.totalMinutes(inRange))
    }

    // ---------- 备份 schema v4 ----------

    @Test
    fun backupCodec_v4RoundTripKeepsRecordsTargetsAndFocusSessions() {
        val task = task(
            id = "t1",
            createdDate = "2026-12-01",
            checkIns = setOf("2026-12-01"),
            frequencyType = FrequencyType.DAYS_OF_WEEK,
            frequencyValue = 21,
            dailyTarget = 3,
            checkInRecords = mapOf(
                "2026-12-01" to CheckInRecord("2026-12-01", count = 3, done = true, note = "完成三组"),
                "2026-12-02" to CheckInRecord("2026-12-02", count = 1, done = false, note = "开始了")
            )
        )
        val countdown = CountdownEvent(
            id = "c1", title = "考研", anchorDate = "2026-12-21",
            repeat = CountdownRepeat.NONE, colorIndex = 2, sortOrder = 0
        )
        val focus = FocusSession(
            id = "f1", taskId = "t1", date = "2026-12-02", minutes = 25, completedAt = 1797579900000L
        )
        val orphan = FocusSession(
            id = "f2", taskId = "missing", date = "2026-12-02", minutes = 30, completedAt = 1797579901000L
        )

        val json = BackupCodec.encode(
            tasks = listOf(task),
            countdowns = listOf(countdown),
            focusSessions = listOf(focus, orphan),
            appVersion = "0.6.0",
            exportedAt = Instant.parse("2026-12-18T02:00:00Z")
        )
        val root = JSONObject(json)
        assertEquals(BackupCodec.SCHEMA_VERSION, root.getInt("schemaVersion"))
        val taskJson = root.getJSONArray("tasks").getJSONObject(0)
        assertEquals("DAYS_OF_WEEK", taskJson.getString("frequencyType"))
        assertEquals(21, taskJson.getInt("frequencyValue"))
        assertEquals(3, taskJson.getInt("dailyTarget"))
        assertEquals(setOf("2026-12-01"), taskJson.getJSONArray("checkIns").let { arr ->
            (0 until arr.length()).map { arr.getString(it) }.toSet()
        })
        assertEquals(2, taskJson.getJSONArray("checkInRecords").length())
        assertEquals(2, root.getJSONArray("focusSessions").length())

        val decoded = BackupCodec.decode(json)
        assertEquals(BackupCodec.SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(task, decoded.tasks.single())
        assertEquals(countdown, decoded.countdowns.single())
        // 孤儿专注记录（taskId 不在任务列表）解析时被过滤
        assertEquals(listOf(focus), decoded.focusSessions)
        assertEquals(1, decoded.focusSessionCount)
        assertEquals(1, decoded.checkInCount)
    }

    @Test
    fun backupCodec_legacyV1V2V3BackupsGetDefaultFrequencyAndNoFocus() {
        val legacyVersions = listOf(
            // v1：没有提醒/暂停/有效期/倒数日
            """{"schemaVersion":1,"tasks":[{"id":"a","name":"喝水","emoji":"💧","colorIndex":1,"createdDate":"2026-12-01","sortOrder":0,"checkIns":["2026-12-01"]}]}""",
            // v2：有提醒与暂停
            """{"schemaVersion":2,"appVersion":"0.4.3","tasks":[{"id":"a","name":"喝水","emoji":"💧","colorIndex":1,"createdDate":"2026-12-01","sortOrder":0,"checkIns":["2026-12-01"],"paused":false}]}""",
            // v3：有有效期与倒数日，但没有频率/计次/随笔/专注记录
            """{"schemaVersion":3,"appVersion":"0.5.2","tasks":[{"id":"a","name":"喝水","emoji":"💧","colorIndex":1,"createdDate":"2026-12-01","sortOrder":0,"paused":false,"endDate":"2026-12-31","expireAction":"ARCHIVE","checkIns":["2026-12-01"]}],"countdowns":[]}"""
        )
        legacyVersions.forEachIndexed { index, raw ->
            val decoded = BackupCodec.decode(raw)
            assertEquals(index + 1, decoded.schemaVersion)
            val t = decoded.tasks.single()
            assertEquals(FrequencyType.DAILY, t.frequencyType)
            assertEquals(TaskFrequency.ALL_DAYS_MASK, t.frequencyValue)
            assertEquals(1, t.dailyTarget)
            assertTrue(decoded.focusSessions.isEmpty())
            assertEquals(0, decoded.focusSessionCount)
            // 缺少 checkInRecords 时由 checkIns 自动补齐 count=1 / done=true 的记录
            assertEquals(1, t.countOn("2026-12-01"))
            assertTrue(t.doneOn("2026-12-01"))
            assertNull(t.noteOn("2026-12-01"))
            assertEquals(
                CheckInRecord("2026-12-01", count = 1, done = true, note = null),
                t.checkInRecords["2026-12-01"]
            )
        }
    }
}