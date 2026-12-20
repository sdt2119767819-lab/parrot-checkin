package com.example.dakadaka

import com.example.dakadaka.data.CheckInStats
import com.example.dakadaka.data.DateText
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.ReminderTime
import com.example.dakadaka.data.backup.BackupCodec
import com.example.dakadaka.data.backup.BackupFormatException
import com.example.dakadaka.data.local.LegacyDataCodec
import com.example.dakadaka.reminder.ReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class V3LogicTest {

    @Test
    fun reminderTime_parsesAndNormalizes() {
        assertEquals("09:05", ReminderTime.normalize("9:05"))
        assertEquals("20:00", ReminderTime.normalize("20:00"))
        assertEquals(LocalTime.of(23, 59), ReminderTime.parse("23:59"))
        assertNull(ReminderTime.normalize("24:00"))
        assertNull(ReminderTime.normalize("abc"))
        assertNull(ReminderTime.normalize(null))
        assertEquals("07:08", ReminderTime.format(7, 8))
    }

    @Test
    fun backupCodec_roundTripKeepsReminderAndCheckIns() {
        val tasks = listOf(
            HabitTask(
                id = "t1", name = "喝水", emoji = "💧", colorIndex = 1,
                createdDate = "2026-12-01", checkIns = setOf("2026-12-17", "2026-12-18"),
                sortOrder = 0, reminderTime = "08:30"
            ),
            HabitTask(
                id = "t2", name = "读书", emoji = "📚", colorIndex = 2,
                createdDate = "2026-12-03", checkIns = emptySet(),
                sortOrder = 1, reminderTime = null
            )
        )
        val json = BackupCodec.encode(tasks, "0.4.0", Instant.parse("2026-12-18T02:00:00Z"))
        val decoded = BackupCodec.decode(json)
        assertEquals(BackupCodec.SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals("0.4.0", decoded.appVersion)
        assertEquals("2026-12-18T02:00:00Z", decoded.exportedAt)
        assertEquals(tasks.map { it.copy(checkInRecords = emptyMap()) }, decoded.tasks.map { it.copy(checkInRecords = emptyMap()) })
        assertEquals(2, decoded.checkInCount)
    }

    @Test
    fun backupCodec_acceptsOldBackupWithoutReminderField() {
        val raw = """{"schemaVersion":1,"appVersion":"0.2.0","exportedAt":"2026-12-18T02:00:00Z","tasks":[{"id":"a","name":"跑步","emoji":"🏃","colorIndex":2,"createdDate":"2026-12-01","sortOrder":0,"checkIns":["2026-12-01"]}]}"""
        val decoded = BackupCodec.decode(raw)
        assertEquals(1, decoded.tasks.size)
        assertNull(decoded.tasks[0].reminderTime)
        assertNull(decoded.tasks[0].reminderMessage)
        assertEquals(false, decoded.tasks[0].paused)
        assertEquals(setOf("2026-12-01"), decoded.tasks[0].checkIns)
    }

    @Test
    fun backupCodec_sanitizesInvalidFields() {
        val raw = """{"schemaVersion":1,"tasks":[{"id":"a","name":" A ","emoji":"","colorIndex":99,"createdDate":"bad","sortOrder":5,"reminderTime":"25:99","checkIns":["bad-date","2026-12-01"]},{"id":"a","name":"重复"},{"id":"","name":"无id"},{"id":"b","name":"B","reminderTime":"7:05"}]}"""
        val decoded = BackupCodec.decode(raw)
        assertEquals(2, decoded.tasks.size)
        val first = decoded.tasks[0]
        assertEquals("a", first.id)
        assertEquals("A", first.name)
        assertEquals("✅", first.emoji)
        // 12 套配色：越界颜色收敛到最大索引 11
        assertEquals(11, first.colorIndex)
        assertEquals(DateText.today().toString(), first.createdDate)
        assertNull(first.reminderTime)
        assertEquals(setOf("2026-12-01"), first.checkIns)
        assertEquals("07:05", decoded.tasks[1].reminderTime)
    }

    @Test
    fun backupCodec_rejectsBadFiles() {
        val badInputs = listOf(
            "",
            "{not json",
            """{"schemaVersion":1}""",
            """{"schemaVersion":99,"tasks":[]}""",
            """{"appVersion":"0.3.0","tasks":[]}"""
        )
        badInputs.forEach { raw ->
            try {
                BackupCodec.decode(raw)
                fail("应当抛出 BackupFormatException: $raw")
            } catch (_: BackupFormatException) {
                // expected
            }
        }
    }

    @Test
    fun backupCodec_allowsEmptyTaskList() {
        val json = BackupCodec.encode(emptyList(), "0.4.0", Instant.parse("2026-12-18T02:00:00Z"))
        val decoded = BackupCodec.decode(json)
        assertTrue(decoded.tasks.isEmpty())
        assertEquals(0, decoded.checkInCount)
    }

    @Test
    fun legacyCodec_stillWorks() {
        val raw = """[{"id":"t1","name":"喝水","emoji":"💧","colorIndex":1,"createdDate":"2026-12-01","checkIns":["2026-12-01","bad"]}]"""
        val tasks = LegacyDataCodec.parse(raw)
        assertEquals(1, tasks.size)
        assertEquals(setOf("2026-12-01"), tasks[0].checkIns)
        assertNull(tasks[0].reminderTime)
        assertEquals(false, tasks[0].paused)
    }

    @Test
    fun stats_stillWorks() {
        val today = LocalDate.of(2026, 12, 18)
        val set = setOf("2026-12-16", "2026-12-17")
        assertEquals(2, CheckInStats.currentStreak(set, today))
        assertEquals(2, CheckInStats.longestStreak(set))
        val set2 = set + "2026-12-18" + "2026-12-10"
        assertEquals(3, CheckInStats.currentStreak(set2, today))
        assertEquals(3, CheckInStats.longestStreak(set2))
        assertEquals(4, CheckInStats.total(set2))
    }

    @Test
    fun reminderTrigger_beforeTimeIsToday_afterTimeIsTomorrow() {
        val zone = ZoneOffset.ofHours(8)
        val morning = LocalDateTime.of(2026, 12, 18, 7, 30)
        val todayTrigger = ReminderScheduler.computeNextTriggerMillis(LocalTime.of(8, 0), morning, zone)
        assertEquals(
            LocalDateTime.of(2026, 12, 18, 8, 0).atZone(zone).toInstant().toEpochMilli(),
            todayTrigger
        )

        val exactTime = LocalDateTime.of(2026, 12, 18, 20, 0)
        val tomorrowTrigger = ReminderScheduler.computeNextTriggerMillis(LocalTime.of(20, 0), exactTime, zone)
        assertEquals(
            LocalDateTime.of(2026, 12, 19, 20, 0).atZone(zone).toInstant().toEpochMilli(),
            tomorrowTrigger
        )

        // ReminderReceiver 会用 now + 1 分钟作为参考，保证刚响过的提醒排到明天
        val receiverRef = LocalDateTime.of(2026, 12, 18, 20, 0, 1).plusMinutes(1)
        val nextAfterFire = ReminderScheduler.computeNextTriggerMillis(LocalTime.of(20, 0), receiverRef, zone)
        assertEquals(
            LocalDateTime.of(2026, 12, 19, 20, 0).atZone(zone).toInstant().toEpochMilli(),
            nextAfterFire
        )
    }

    @Test
    fun reminderTrigger_acrossMonthBoundary() {
        val zone = ZoneId.of("Asia/Shanghai")
        val ref = LocalDateTime.of(2026, 12, 31, 23, 59)
        val next = ReminderScheduler.computeNextTriggerMillis(LocalTime.of(23, 59), ref, zone)
        assertEquals(
            LocalDateTime.of(2027, 1, 1, 23, 59).atZone(zone).toInstant().toEpochMilli(),
            next
        )
    }
}