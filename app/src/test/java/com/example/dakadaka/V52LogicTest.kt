package com.example.dakadaka

import com.example.dakadaka.data.CountdownEvent
import com.example.dakadaka.data.CountdownRepeat
import com.example.dakadaka.data.ExpireAction
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.RestoreOrdering
import com.example.dakadaka.data.TaskExpiry
import com.example.dakadaka.data.TaskOrdering
import com.example.dakadaka.data.settings.AppSettings
import com.example.dakadaka.reminder.ReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class V52LogicTest {

    private val today = LocalDate.of(2026, 12, 18)

    private fun task(
        id: String,
        reminderTime: String? = null,
        paused: Boolean = false,
        endDate: String? = null,
        sortOrder: Int = 0,
        createdDate: String = "2026-12-01",
        expireAction: ExpireAction = ExpireAction.ARCHIVE
    ) = HabitTask(
        id = id,
        name = "任务 $id",
        emoji = "✅",
        colorIndex = 0,
        createdDate = createdDate,
        sortOrder = sortOrder,
        reminderTime = reminderTime,
        paused = paused,
        endDate = endDate,
        expireAction = expireAction
    )

    // ---------- 1. 单任务提醒重排不吞掉下一分钟的其他任务 ----------

    @Test
    fun reminderReschedule_plusOneMinuteOnlyAffectsTriggeredTask() {
        val zone = ZoneId.of("Asia/Shanghai")
        val firedAt = LocalDateTime.of(2026, 12, 18, 8, 0, 5)
        val settings = AppSettings(remindersEnabled = true)
        val taskAtEight = task(id = "a", reminderTime = "08:00")
        val taskAtEightOne = task(id = "b", reminderTime = "08:01")

        // 08:00 的任务响过后，用 now + 1 分钟重排自己 -> 排到明天 08:00
        val nextA = ReminderScheduler.nextTaskTriggerMillis(
            task = taskAtEight,
            settings = settings,
            reference = firedAt.plusMinutes(1),
            zone = zone
        )
        assertEquals(
            LocalDateTime.of(2026, 12, 19, 8, 0).atZone(zone).toInstant().toEpochMilli(),
            nextA
        )

        // 08:01 的另一条任务没有被动过，仍应在今天 08:01 触发
        val nextB = ReminderScheduler.nextTaskTriggerMillis(
            task = taskAtEightOne,
            settings = settings,
            reference = firedAt,
            zone = zone
        )
        assertEquals(
            LocalDateTime.of(2026, 12, 18, 8, 1).atZone(zone).toInstant().toEpochMilli(),
            nextB
        )
    }

    @Test
    fun reminderReschedule_cancelsWhenDisabledPausedExpiredOrNoTime() {
        val zone = ZoneId.of("Asia/Shanghai")
        val reference = LocalDateTime.of(2026, 12, 18, 8, 0, 5)

        assertNull(
            ReminderScheduler.nextTaskTriggerMillis(
                task("a", reminderTime = "08:00"),
                AppSettings(remindersEnabled = false),
                reference,
                zone
            )
        )
        assertNull(
            ReminderScheduler.nextTaskTriggerMillis(
                task("a", reminderTime = "08:00", paused = true),
                AppSettings(remindersEnabled = true),
                reference,
                zone
            )
        )
        assertNull(
            ReminderScheduler.nextTaskTriggerMillis(
                task("a", reminderTime = "08:00", endDate = "2026-12-17"),
                AppSettings(remindersEnabled = true),
                reference,
                zone
            )
        )
        assertNull(
            ReminderScheduler.nextTaskTriggerMillis(
                task("a", reminderTime = null),
                AppSettings(remindersEnabled = true),
                reference,
                zone
            )
        )
    }

    // ---------- 2. 首页排序跳过暂停/归档任务 ----------

    @Test
    fun taskOrdering_moveSkipsPausedAndArchivedNeighbors() {
        val tasks = listOf(
            task(id = "a", sortOrder = 0),
            task(id = "paused", paused = true, sortOrder = 1),
            task(id = "archived", endDate = "2026-12-17", sortOrder = 2),
            task(id = "b", sortOrder = 3),
            task(id = "c", endDate = "2026-12-18", sortOrder = 4) // 结束日当天仍活跃
        )
        val activeIds = tasks
            .filter { TaskOrdering.isActive(it.paused, it.endDate, today) }
            .map { it.id }
        assertEquals(listOf("a", "b", "c"), activeIds)

        // a 下移一位：跨过中间的暂停/归档任务，与 b 交换，暂停/归档任务不挡路
        val movedDown = TaskOrdering.move(
            orderedIds = tasks.map { it.id },
            activeIds = activeIds,
            id = "a",
            direction = 1
        )
        assertEquals(listOf("paused", "archived", "b", "a", "c"), movedDown)

        // b 上移一位：与 a 交换
        val movedUp = TaskOrdering.move(
            orderedIds = tasks.map { it.id },
            activeIds = activeIds,
            id = "b",
            direction = -1
        )
        assertEquals(listOf("b", "a", "paused", "archived", "c"), movedUp)

        // 边界与不可见任务不移动
        assertNull(TaskOrdering.move(tasks.map { it.id }, activeIds, "a", -1))
        assertNull(TaskOrdering.move(tasks.map { it.id }, activeIds, "paused", 1))
        assertNull(TaskOrdering.move(tasks.map { it.id }, activeIds, "archived", -1))
    }

    // ---------- 3. 暂停期间过了截止日：状态判定与不自动清理 ----------

    @Test
    fun pausedPastEndDate_isExpiredButNotArchivedAndNotAutoDeleted() {
        val pausedExpired = task(
            id = "p",
            paused = true,
            endDate = "2026-12-17",
            expireAction = ExpireAction.DELETE
        )
        assertTrue(TaskExpiry.isExpired(pausedExpired, today))
        assertFalse(TaskExpiry.isActive(pausedExpired, today))
        assertFalse(TaskExpiry.isArchived(pausedExpired, today))
        // 手动暂停中，即使设置的是到期删除也不参与自动清理
        assertFalse(
            TaskOrdering.shouldAutoDelete(
                paused = true,
                expireAction = ExpireAction.DELETE,
                endDate = "2026-12-17",
                today = today
            )
        )

        // 未暂停且到期删除的任务次日才会被清理
        assertFalse(
            TaskOrdering.shouldAutoDelete(
                paused = false,
                expireAction = ExpireAction.DELETE,
                endDate = "2026-12-18",
                today = today
            )
        )
        assertTrue(
            TaskOrdering.shouldAutoDelete(
                paused = false,
                expireAction = ExpireAction.DELETE,
                endDate = "2026-12-17",
                today = today
            )
        )
        assertFalse(
            TaskOrdering.shouldAutoDelete(
                paused = false,
                expireAction = ExpireAction.ARCHIVE,
                endDate = "2026-12-17",
                today = today
            )
        )
    }

    // ---------- 4. 备份恢复按 sortOrder 保留自定义排序 ----------

    @Test
    fun restoreOrdering_sortsShuffledBackupBySortOrderThenDateThenId() {
        val shuffledTasks = listOf(
            task(id = "third", sortOrder = 2, createdDate = "2026-12-01"),
            task(id = "first-b", sortOrder = 0, createdDate = "2026-12-03"),
            task(id = "second", sortOrder = 1, createdDate = "2026-12-05"),
            task(id = "first-a", sortOrder = 0, createdDate = "2026-12-03")
        )
        assertEquals(
            listOf("first-a", "first-b", "second", "third"),
            RestoreOrdering.sortTasks(shuffledTasks).map { it.id }
        )

        val shuffledCountdowns = listOf(
            CountdownEvent(id = "c3", title = "三", anchorDate = "2026-12-20", repeat = CountdownRepeat.NONE, sortOrder = 2),
            CountdownEvent(id = "c1-b", title = "一B", anchorDate = "2026-12-25", repeat = CountdownRepeat.NONE, sortOrder = 0),
            CountdownEvent(id = "c2", title = "二", anchorDate = "2026-12-21", repeat = CountdownRepeat.NONE, sortOrder = 1),
            CountdownEvent(id = "c1-a", title = "一A", anchorDate = "2026-12-25", repeat = CountdownRepeat.NONE, sortOrder = 0)
        )
        assertEquals(
            listOf("c1-a", "c1-b", "c2", "c3"),
            RestoreOrdering.sortCountdowns(shuffledCountdowns).map { it.id }
        )
    }
}