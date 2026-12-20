package com.example.dakadaka

import com.example.dakadaka.data.CountdownEvent
import com.example.dakadaka.data.CountdownMath
import com.example.dakadaka.data.CountdownRepeat
import com.example.dakadaka.data.DateText
import com.example.dakadaka.data.ExpireAction
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.StatsCalculator
import com.example.dakadaka.data.TaskExpiry
import com.example.dakadaka.data.backup.BackupCodec
import com.example.dakadaka.data.backup.BackupFormatException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class V5LogicTest {

    private val today = LocalDate.of(2026, 12, 18)

    // ---------- 任务有效期 ----------

    @Test
    fun taskExpiry_countsNaturalDaysIncludingCreatedDay() {
        val created = LocalDate.of(2026, 12, 18)
        // 3 天任务：18、19、20 三天，20 日结束
        assertEquals(LocalDate.of(2026, 12, 20), TaskExpiry.endDateFor(created, 3))
        assertEquals(3, TaskExpiry.durationDays(created, LocalDate.of(2026, 12, 20)))
        // 1 天任务：当天结束
        assertEquals(created, TaskExpiry.endDateFor(created, 1))
        // 7 天任务：18 ~ 24
        assertEquals(LocalDate.of(2026, 12, 24), TaskExpiry.endDateFor(created, 7))
    }

    @Test
    fun taskExpiry_expiresAfterEndDateAndArchivesOrDeletes() {
        val archived = HabitTask(
            id = "a", name = "A", emoji = "✅", colorIndex = 0,
            createdDate = "2026-12-16", endDate = "2026-12-18",
            expireAction = ExpireAction.ARCHIVE
        )
        val toDelete = archived.copy(id = "b", expireAction = ExpireAction.DELETE)
        val permanent = archived.copy(id = "c", endDate = null, expireAction = ExpireAction.ARCHIVE)

        // 结束日当天仍有效，还能打卡与提醒
        assertFalse(TaskExpiry.isExpired(archived, today))
        assertTrue(TaskExpiry.isActive(archived, today))
        assertEquals(1, TaskExpiry.remainingDays(archived, today))
        assertFalse(TaskExpiry.isArchived(archived, today))

        // 次日 00:00 起过期
        val tomorrow = today.plusDays(1)
        assertTrue(TaskExpiry.isExpired(archived, tomorrow))
        assertFalse(TaskExpiry.isActive(archived, tomorrow))
        assertTrue(TaskExpiry.isArchived(archived, tomorrow))
        assertNull(TaskExpiry.remainingDays(archived, tomorrow))

        // 到期删除：过期后既不是 active 也不算 archived（等清理删除）
        assertFalse(TaskExpiry.isActive(toDelete, tomorrow))
        assertFalse(TaskExpiry.isArchived(toDelete, tomorrow))

        // 永久任务永远有效
        assertTrue(TaskExpiry.isActive(permanent, tomorrow.plusYears(1)))
        assertFalse(TaskExpiry.isArchived(permanent, tomorrow.plusYears(1)))
        assertNull(TaskExpiry.remainingDays(permanent, today))
    }

    @Test
    fun taskExpiry_pausedTaskIsNotActiveOrArchived() {
        val paused = HabitTask(
            id = "a", name = "A", emoji = "✅", colorIndex = 0,
            createdDate = "2026-12-01", endDate = "2026-12-03", paused = true
        )
        assertFalse(TaskExpiry.isActive(paused, today))
        assertFalse(TaskExpiry.isArchived(paused, today))
    }

    @Test
    fun stats_archivedTaskKeepsHistoryUntilEndDate_deleteTaskDisappears() {
        val archived = HabitTask(
            id = "a", name = "A", emoji = "✅", colorIndex = 0,
            createdDate = "2026-12-16",
            checkIns = setOf("2026-12-16", "2026-12-17"),
            endDate = "2026-12-17",
            expireAction = ExpireAction.ARCHIVE
        )
        val deleted = HabitTask(
            id = "b", name = "B", emoji = "✅", colorIndex = 0,
            createdDate = "2026-12-16",
            checkIns = setOf("2026-12-16", "2026-12-17"),
            endDate = "2026-12-17",
            expireAction = ExpireAction.DELETE
        )
        // 12-16 ~ 12-18：归档任务只计到 12-17，12-18 不再计入分母
        val daily = StatsCalculator.dailyCompletion(listOf(archived), today, 3)
        assertEquals(1, daily[0].total)
        assertEquals(1, daily[0].done)
        assertEquals(1, daily[1].total)
        assertEquals(1, daily[1].done)
        assertEquals(0, daily[2].total)
        assertEquals(0, daily[2].done)

        // 过期且选择删除的任务即使还没来得及物理清理，也不再计入统计
        assertTrue(StatsCalculator.dailyCompletion(listOf(deleted), today, 3).all { it.total == 0 })
        assertTrue(StatsCalculator.taskStats(listOf(deleted), today, 7).isEmpty())

        val stats = StatsCalculator.taskStats(listOf(archived), today, 7).single()
        assertEquals(2, stats.doneDays)
        assertEquals(2, stats.targetDays)
        assertEquals(1f, stats.completionRate, 0.0001f)
        assertEquals(2, stats.currentStreak)
    }

    // ---------- 倒数日计算 ----------

    private fun event(anchor: String, repeat: CountdownRepeat) =
        CountdownEvent(id = "e", title = "测试", anchorDate = anchor, repeat = repeat)

    @Test
    fun countdown_fixedDate_futurePastToday() {
        val future = CountdownMath.compute(event("2026-12-21", CountdownRepeat.NONE), today)
        assertEquals(3L, future.primaryDays)
        assertEquals(LocalDate.of(2026, 12, 21), future.primaryDate)
        assertNull(future.previousDays)

        val past = CountdownMath.compute(event("2026-11-26", CountdownRepeat.NONE), today)
        assertEquals(-22L, past.primaryDays)
        assertEquals(LocalDate.of(2026, 11, 26), past.primaryDate)

        val todayEvent = CountdownMath.compute(event("2026-12-18", CountdownRepeat.NONE), today)
        assertEquals(0L, todayEvent.primaryDays)
    }

    @Test
    fun countdown_weekly_nextAndPrevious() {
        // 锚点周五 2026-12-04，今天也是周五 2026-12-18 -> 就是今天，上次 7 天前
        val onDay = CountdownMath.compute(event("2026-12-04", CountdownRepeat.WEEKLY), today)
        assertEquals(0L, onDay.primaryDays)
        assertEquals(LocalDate.of(2026, 12, 18), onDay.primaryDate)
        assertEquals(LocalDate.of(2026, 12, 11), onDay.previousDate)
        assertEquals(7L, onDay.previousDays)

        // 今天周六，锚点周五 -> 下次 6 天后（12-25），上次 12-18 已过 0 天
        val dayAfter = today.plusDays(1)
        val next = CountdownMath.compute(event("2026-12-04", CountdownRepeat.WEEKLY), dayAfter)
        assertEquals(LocalDate.of(2026, 12, 25), next.primaryDate)
        assertEquals(6L, next.primaryDays)
        assertEquals(LocalDate.of(2026, 12, 18), next.previousDate)
        assertEquals(1L, next.previousDays)

        // 锚点在未来：第一次发生就是锚点，没有上一次
        val futureAnchor = CountdownMath.compute(event("2026-12-25", CountdownRepeat.WEEKLY), today)
        assertEquals(LocalDate.of(2026, 12, 25), futureAnchor.primaryDate)
        assertEquals(7L, futureAnchor.primaryDays)
        assertNull(futureAnchor.previousDate)
    }

    @Test
    fun countdown_monthly_31thClampsToMonthEndWithoutDrift() {
        val anchor = event("2026-01-31", CountdownRepeat.MONTHLY)

        // 2026-02 只有 28 天：下次 2 月 28 日，而不是 3 月 3 日
        val feb = CountdownMath.compute(anchor, LocalDate.of(2026, 2, 10))
        assertEquals(LocalDate.of(2026, 2, 28), feb.primaryDate)
        assertEquals(18L, feb.primaryDays)
        assertEquals(LocalDate.of(2026, 1, 31), feb.previousDate)
        assertEquals(10L, feb.previousDays)

        // 2 月 28 日当天就是今天
        val feb28 = CountdownMath.compute(anchor, LocalDate.of(2026, 2, 28))
        assertEquals(0L, feb28.primaryDays)
        assertEquals(LocalDate.of(2026, 2, 28), feb28.primaryDate)
        assertEquals(LocalDate.of(2026, 1, 31), feb28.previousDate)

        // 3 月恢复 31 号，不漂移到 28 号
        val march = CountdownMath.compute(anchor, LocalDate.of(2026, 3, 1))
        assertEquals(LocalDate.of(2026, 3, 31), march.primaryDate)
        assertEquals(30L, march.primaryDays)
        assertEquals(LocalDate.of(2026, 2, 28), march.previousDate)

        // 闰年 2028 年 2 月恢复 29 号
        val leapFeb = CountdownMath.compute(anchor, LocalDate.of(2028, 2, 1))
        assertEquals(LocalDate.of(2028, 2, 29), leapFeb.primaryDate)
    }

    @Test
    fun countdown_yearly_feb29ClampsToFeb28InCommonYear() {
        val anchor = event("2024-02-29", CountdownRepeat.YEARLY)

        val common = CountdownMath.compute(anchor, LocalDate.of(2025, 2, 1))
        assertEquals(LocalDate.of(2025, 2, 28), common.primaryDate)
        assertEquals(27L, common.primaryDays)
        assertEquals(LocalDate.of(2024, 2, 29), common.previousDate)

        val onClampedDay = CountdownMath.compute(anchor, LocalDate.of(2025, 2, 28))
        assertEquals(0L, onClampedDay.primaryDays)
        assertEquals(LocalDate.of(2025, 2, 28), onClampedDay.primaryDate)

        // 闰年回到 2 月 29 日
        val leap = CountdownMath.compute(anchor, LocalDate.of(2028, 2, 28))
        assertEquals(LocalDate.of(2028, 2, 29), leap.primaryDate)
        assertEquals(1L, leap.primaryDays)
        assertEquals(LocalDate.of(2027, 2, 28), leap.previousDate)

        // 锚点在未来：第一次就是锚点
        val future = CountdownMath.compute(event("2027-02-28", CountdownRepeat.YEARLY), today)
        assertEquals(LocalDate.of(2027, 2, 28), future.primaryDate)
        assertNull(future.previousDate)
    }

    // ---------- 备份 schema 3 ----------

    @Test
    fun backupCodec_schema3RoundTripKeepsExpiryAndCountdowns() {
        val task = HabitTask(
            id = "t1", name = "考研冲刺", emoji = "📚", colorIndex = 2,
            createdDate = "2026-12-18", checkIns = setOf("2026-12-18"),
            sortOrder = 1, reminderTime = "07:30", reminderMessage = "背书",
            endDate = "2026-12-24", expireAction = ExpireAction.DELETE
        )
        val countdown = CountdownEvent(
            id = "c1", title = "考研", anchorDate = "2026-12-21",
            repeat = CountdownRepeat.YEARLY, colorIndex = 3, sortOrder = 2
        )
        val json = BackupCodec.encode(
            tasks = listOf(task),
            countdowns = listOf(countdown),
            appVersion = "0.5.0",
            exportedAt = Instant.parse("2026-12-18T02:00:00Z")
        )
        val decoded = BackupCodec.decode(json)
        assertEquals(BackupCodec.SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(task.copy(checkInRecords = emptyMap()), decoded.tasks.single().copy(checkInRecords = emptyMap()))
        assertEquals(countdown, decoded.countdowns.single())
        assertEquals(1, decoded.countdownCount)
        assertEquals(1, decoded.checkInCount)
    }

    @Test
    fun backupCodec_v2BackupDefaultsToPermanentTaskAndNoCountdowns() {
        val raw = """{"schemaVersion":2,"appVersion":"0.4.3","tasks":[{"id":"a","name":"喝水","emoji":"💧","colorIndex":1,"createdDate":"2026-12-01","sortOrder":0,"checkIns":["2026-12-01"],"paused":false}]}"""
        val decoded = BackupCodec.decode(raw)
        val task = decoded.tasks.single()
        assertNull(task.endDate)
        assertEquals(ExpireAction.ARCHIVE, task.expireAction)
        assertTrue(decoded.countdowns.isEmpty())
    }

    @Test
    fun backupCodec_schema3SanitizesInvalidCountdownsAndEndDate() {
        val raw = """{"schemaVersion":3,"tasks":[{"id":"a","name":"A","emoji":"✅","colorIndex":0,"createdDate":"2026-12-01","endDate":"bad-date","expireAction":"DELETE"}],"countdowns":[{"id":"c1","title":" 生日 ","anchorDate":"2026-12-31","repeat":"YEARLY","colorIndex":99,"sortOrder":0},{"id":"c1","title":"重复ID","anchorDate":"2026-12-31"},{"id":"c2","title":"坏日期","anchorDate":"bad"},{"id":"","title":"无ID","anchorDate":"2026-12-31"}]}"""
        val decoded = BackupCodec.decode(raw)
        // 无效 endDate 视为永久任务，到期处理方式归一为归档
        assertNull(decoded.tasks.single().endDate)
        assertEquals(ExpireAction.ARCHIVE, decoded.tasks.single().expireAction)
        assertEquals(1, decoded.countdowns.size)
        val event = decoded.countdowns.single()
        assertEquals("c1", event.id)
        assertEquals("生日", event.title)
        assertEquals(CountdownRepeat.YEARLY, event.repeat)
        assertEquals(BackupCodec.MAX_COLOR_INDEX, event.colorIndex)
    }

    @Test
    fun backupCodec_rejectsFutureSchemaVersion() {
        val raw = """{"schemaVersion":9,"tasks":[],"countdowns":[]}"""
        try {
            BackupCodec.decode(raw)
            fail("应当抛出 BackupFormatException")
        } catch (_: BackupFormatException) {
            // expected
        }
    }

    @Test
    fun dateText_parseRoundTrip() {
        val date = LocalDate.of(2026, 12, 18)
        assertEquals(date, DateText.parse(DateText.key(date)))
        assertNull(DateText.parse("not-a-date"))
    }
}