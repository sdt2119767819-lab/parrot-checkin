package com.example.dakadaka

import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.ReminderTime
import com.example.dakadaka.data.StatsCalculator
import com.example.dakadaka.data.backup.BackupCodec
import com.example.dakadaka.data.settings.AppSettings
import com.example.dakadaka.reminder.ReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

class V4LogicTest {

    private val today = LocalDate.of(2026, 12, 18)

    @Test
    fun reminderMessage_normalizesTrimLengthAndBlank() {
        assertEquals("该喝水了", ReminderTime.normalizeMessage("  该喝水了  "))
        assertNull(ReminderTime.normalizeMessage("   "))
        assertNull(ReminderTime.normalizeMessage(null))
        val long = "一".repeat(80)
        assertEquals(ReminderTime.REMINDER_MESSAGE_MAX_LENGTH, ReminderTime.normalizeMessage(long)?.length)
    }

    @Test
    fun dnd_normalRange_andCrossMidnight() {
        // 22:00–07:00 跨午夜
        assertTrue(ReminderTime.isWithinDnd(LocalTime.of(22, 0), "22:00", "07:00"))
        assertTrue(ReminderTime.isWithinDnd(LocalTime.of(23, 30), "22:00", "07:00"))
        assertTrue(ReminderTime.isWithinDnd(LocalTime.of(0, 30), "22:00", "07:00"))
        assertTrue(ReminderTime.isWithinDnd(LocalTime.of(6, 59), "22:00", "07:00"))
        assertFalse(ReminderTime.isWithinDnd(LocalTime.of(7, 0), "22:00", "07:00"))
        assertFalse(ReminderTime.isWithinDnd(LocalTime.of(21, 59), "22:00", "07:00"))

        // 13:00–14:30 普通白天时段
        assertTrue(ReminderTime.isWithinDnd(LocalTime.of(13, 0), "13:00", "14:30"))
        assertTrue(ReminderTime.isWithinDnd(LocalTime.of(14, 29), "13:00", "14:30"))
        assertFalse(ReminderTime.isWithinDnd(LocalTime.of(14, 30), "13:00", "14:30"))
        assertFalse(ReminderTime.isWithinDnd(LocalTime.of(12, 59), "13:00", "14:30"))
        // 起止相同视为关闭；非法输入不生效
        assertFalse(ReminderTime.isWithinDnd(LocalTime.of(23, 0), "22:00", "22:00"))
        assertFalse(ReminderTime.isWithinDnd(LocalTime.of(23, 0), "bad", "07:00"))
    }

    @Test
    fun dnd_settingRespectsToggle() {
        val off = AppSettings(dndEnabled = false, dndStart = "22:00", dndEnd = "07:00")
        val on = off.copy(dndEnabled = true)
        assertFalse(ReminderScheduler.isInDnd(off, LocalTime.of(23, 0)))
        assertTrue(ReminderScheduler.isInDnd(on, LocalTime.of(23, 0)))
        assertFalse(ReminderScheduler.isInDnd(on, LocalTime.of(12, 0)))
    }

    @Test
    fun backupCodec_roundTripKeepsV4Fields() {
        val task = HabitTask(
            id = "t1",
            name = "喝水",
            emoji = "💧",
            colorIndex = 1,
            createdDate = "2026-12-01",
            checkIns = setOf("2026-12-17"),
            sortOrder = 0,
            reminderTime = "08:30",
            reminderMessage = "起来喝一杯水",
            paused = true
        )
        val json = BackupCodec.encode(listOf(task), "0.4.0", Instant.parse("2026-12-18T02:00:00Z"))
        val decoded = BackupCodec.decode(json)
        assertEquals(BackupCodec.SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(task.copy(checkInRecords = emptyMap()), decoded.tasks.single().copy(checkInRecords = emptyMap()))
    }

    @Test
    fun backupCodec_oldBackupDefaultsToActiveAndNoMessage() {
        val raw = """{"schemaVersion":1,"appVersion":"0.3.2","tasks":[{"id":"a","name":"跑步","emoji":"🏃","colorIndex":2,"createdDate":"2026-12-01","sortOrder":0,"reminderTime":"07:30","checkIns":["2026-12-01"]}]}"""
        val task = BackupCodec.decode(raw).tasks.single()
        assertEquals("07:30", task.reminderTime)
        assertNull(task.reminderMessage)
        assertFalse(task.paused)
    }

    @Test
    fun backupCodec_sanitizesMessageAndDropsItWithoutReminder() {
        val raw = """{"schemaVersion":2,"tasks":[{"id":"a","name":"A","emoji":"✅","colorIndex":0,"createdDate":"2026-12-01","reminderTime":"08:00","reminderMessage":"  ${"长".repeat(80)}  ","paused":true},{"id":"b","name":"B","emoji":"✅","colorIndex":0,"createdDate":"2026-12-01","reminderTime":null,"reminderMessage":"不应保留"}]}"""
        val tasks = BackupCodec.decode(raw).tasks
        assertEquals(ReminderTime.REMINDER_MESSAGE_MAX_LENGTH, tasks[0].reminderMessage?.length)
        assertTrue(tasks[0].paused)
        assertNull(tasks[1].reminderMessage)
        assertFalse(tasks[1].paused)
    }

    @Test
    fun stats_dailyCompletion_excludesPausedAndCountsFromCreatedDate() {
        val tasks = listOf(
            HabitTask(
                id = "a", name = "喝水", emoji = "💧", colorIndex = 0,
                createdDate = "2026-12-17", checkIns = setOf("2026-12-17", "2026-12-18")
            ),
            HabitTask(
                id = "b", name = "读书", emoji = "📚", colorIndex = 0,
                createdDate = "2026-12-16", checkIns = setOf("2026-12-16")
            ),
            HabitTask(
                id = "c", name = "暂停的", emoji = "⏸", colorIndex = 0,
                createdDate = "2026-12-01", checkIns = setOf("2026-12-16", "2026-12-17", "2026-12-18"),
                paused = true
            )
        )
        val daily = StatsCalculator.dailyCompletion(tasks, today, 3) // 12-16 ~ 12-18
        assertEquals(3, daily.size)
        // 12-16：只有读书（创建于 16 日）且已打卡 -> 1/1
        assertEquals(1, daily[0].done)
        assertEquals(1, daily[0].total)
        // 12-17：喝水 + 读书 -> 1/2
        assertEquals(1, daily[1].done)
        assertEquals(2, daily[1].total)
        // 12-18：喝水 + 读书 -> 1/2
        assertEquals(1, daily[2].done)
        assertEquals(2, daily[2].total)
        assertEquals(3, StatsCalculator.totalDone(daily))
        assertEquals(5, StatsCalculator.totalTarget(daily))
        assertEquals(0.6f, StatsCalculator.completionRate(daily), 0.0001f)
    }

    @Test
    fun stats_taskStats_sortedAndRangeLimited() {
        val tasks = listOf(
            HabitTask(
                id = "a", name = "A", emoji = "🅰", colorIndex = 0,
                createdDate = "2026-12-01",
                checkIns = setOf("2026-12-16", "2026-12-17", "2026-12-18")
            ),
            HabitTask(
                id = "b", name = "B", emoji = "🅱", colorIndex = 0,
                createdDate = "2026-12-17",
                checkIns = setOf("2026-12-17")
            ),
            HabitTask(
                id = "c", name = "C", emoji = "©", colorIndex = 0,
                createdDate = "2026-12-01",
                checkIns = setOf("2026-12-16", "2026-12-17", "2026-12-18"),
                paused = true
            )
        )
        val stats = StatsCalculator.taskStats(tasks, today, 7)
        assertEquals(2, stats.size)
        assertEquals("a", stats[0].taskId)
        assertEquals(3, stats[0].doneDays)
        assertEquals(7, stats[0].targetDays)
        assertEquals(3, stats[0].currentStreak)
        assertEquals("b", stats[1].taskId)
        assertEquals(1, stats[1].doneDays)
        assertEquals(2, stats[1].targetDays)
        assertEquals(0.5f, stats[1].completionRate, 0.0001f)
    }

    @Test
    fun stats_noTasksProducesZeroWithoutCrash() {
        val daily = StatsCalculator.dailyCompletion(emptyList(), today, 7)
        assertEquals(7, daily.size)
        assertTrue(daily.all { it.total == 0 && it.done == 0 })
        assertEquals(0f, StatsCalculator.completionRate(daily), 0.0001f)
        assertTrue(StatsCalculator.taskStats(emptyList(), today, 30).isEmpty())
    }
}