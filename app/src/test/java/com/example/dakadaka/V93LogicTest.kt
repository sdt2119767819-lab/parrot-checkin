package com.example.dakadaka

import com.example.dakadaka.data.CountdownEvent
import com.example.dakadaka.data.CountdownRepeat
import com.example.dakadaka.data.ExpireAction
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.ScheduleItem
import com.example.dakadaka.data.TaskIconCatalog
import com.example.dakadaka.data.TempTodo
import com.example.dakadaka.data.backup.BackupCodec
import com.example.dakadaka.pomodoro.PomodoroNotifier
import com.example.dakadaka.pomodoro.PomodoroState
import com.example.dakadaka.pomodoro.toNotifyKey
import com.example.dakadaka.system.OemBrand
import com.example.dakadaka.system.OemKeepAlive
import com.example.dakadaka.ui.EditorDirtyRules
import com.example.dakadaka.ui.SettingsSectionRules
import com.example.dakadaka.ui.TempTodoCollapseRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** v0.9.3 纯逻辑单测：OEM 保活识别、编辑面板未保存判定、折叠规则与番茄钟通知去重键。 */
class V93LogicTest {

    // ---------- 1. OemKeepAlive：品牌识别与分品牌指引 ----------

    @Test
    fun oemKeepAlive_detectsMainstreamBrandsAndSubBrands() {
        assertEquals(OemBrand.OPPO, OemKeepAlive.detectBrand("OPPO", "OPPO"))
        assertEquals(OemBrand.OPPO, OemKeepAlive.detectBrand("OnePlus", "OnePlus"))
        assertEquals(OemBrand.OPPO, OemKeepAlive.detectBrand("realme", "realme"))
        assertEquals(OemBrand.VIVO, OemKeepAlive.detectBrand("vivo", "vivo"))
        assertEquals(OemBrand.VIVO, OemKeepAlive.detectBrand("iQOO", "iQOO"))
        assertEquals(OemBrand.XIAOMI, OemKeepAlive.detectBrand("Xiaomi", "Xiaomi"))
        assertEquals(OemBrand.XIAOMI, OemKeepAlive.detectBrand("Redmi", "Redmi"))
        assertEquals(OemBrand.XIAOMI, OemKeepAlive.detectBrand("POCO", "POCO"))
        assertEquals(OemBrand.HUAWEI_HONOR, OemKeepAlive.detectBrand("HUAWEI", "HUAWEI"))
        assertEquals(OemBrand.HUAWEI_HONOR, OemKeepAlive.detectBrand("HONOR", "HONOR"))
        assertEquals(OemBrand.HUAWEI_HONOR, OemKeepAlive.detectBrand("HONOR", "HIHONOR"))
        assertEquals(OemBrand.SAMSUNG, OemKeepAlive.detectBrand("samsung", "samsung"))
        assertEquals(OemBrand.GENERIC, OemKeepAlive.detectBrand("Google", "google"))
        assertEquals(OemBrand.GENERIC, OemKeepAlive.detectBrand(null, null))
    }

    @Test
    fun oemKeepAlive_guidesAreNonEmptyAndBrandSpecific() {
        OemBrand.entries.forEach { brand ->
            val profile = OemKeepAlive.guideFor(brand)
            assertTrue("${brand.name} 系统名不能为空", profile.systemName.isNotBlank())
            assertEquals("${brand.name} 指引应为 3 步", 3, profile.steps.size)
            profile.steps.forEach { step -> assertTrue(step.isNotBlank()) }
        }
        assertTrue(OemKeepAlive.guideFor(OemBrand.VIVO).systemName.contains("vivo"))
        assertTrue(OemKeepAlive.guideFor(OemBrand.XIAOMI).systemName.contains("小米"))
        assertTrue(OemKeepAlive.guideFor(OemBrand.OPPO).systemName.contains("OPPO"))
        assertTrue(OemKeepAlive.guideFor(OemBrand.HUAWEI_HONOR).systemName.contains("荣耀"))
        assertTrue(OemKeepAlive.guideFor(OemBrand.SAMSUNG).systemName.contains("三星"))
        assertTrue(OemKeepAlive.guideFor(OemBrand.GENERIC).systemName.contains("Android"))
        assertTrue(OemKeepAlive.guideFor(OemBrand.VIVO).steps.first().contains("后台电量管理"))
        assertTrue(OemKeepAlive.guideFor(OemBrand.XIAOMI).steps.first().contains("省电策略"))
        assertTrue(OemKeepAlive.guideFor(OemBrand.OPPO).steps.first().contains("允许完全后台行为"))
    }

    // ---------- 2. 设置页与首页临时待办折叠规则 ----------

    @Test
    fun settingsSectionRules_defaultCollapsedAndIndependentToggle() {
        assertEquals(
            listOf("appearance", "reminders", "keep_alive", "tasks", "data"),
            SettingsSectionRules.ALL_SECTIONS
        )
        assertTrue(SettingsSectionRules.DEFAULT_EXPANDED.isEmpty())
        SettingsSectionRules.ALL_SECTIONS.forEach { id ->
            assertFalse(SettingsSectionRules.isExpanded(SettingsSectionRules.DEFAULT_EXPANDED, id))
        }

        var expanded = SettingsSectionRules.toggle(SettingsSectionRules.DEFAULT_EXPANDED, SettingsSectionRules.REMINDERS)
        assertEquals(setOf(SettingsSectionRules.REMINDERS), expanded)
        assertTrue(SettingsSectionRules.isExpanded(expanded, SettingsSectionRules.REMINDERS))
        assertFalse(SettingsSectionRules.isExpanded(expanded, SettingsSectionRules.DATA))

        // 可同时展开多个分组
        expanded = SettingsSectionRules.toggle(expanded, SettingsSectionRules.DATA)
        assertEquals(
            setOf(SettingsSectionRules.REMINDERS, SettingsSectionRules.DATA),
            expanded
        )
        assertTrue(SettingsSectionRules.isExpanded(expanded, SettingsSectionRules.REMINDERS))
        assertTrue(SettingsSectionRules.isExpanded(expanded, SettingsSectionRules.DATA))

        // 再次点击只收起自己，不影响其它已展开分组
        expanded = SettingsSectionRules.toggle(expanded, SettingsSectionRules.REMINDERS)
        assertEquals(setOf(SettingsSectionRules.DATA), expanded)
        assertFalse(SettingsSectionRules.isExpanded(expanded, SettingsSectionRules.REMINDERS))
        assertTrue(SettingsSectionRules.isExpanded(expanded, SettingsSectionRules.DATA))
    }

    @Test
    fun tempTodoCollapseRules_defaultExpandedAndToggle() {
        assertTrue(TempTodoCollapseRules.DEFAULT_EXPANDED)
        assertFalse(TempTodoCollapseRules.toggle(TempTodoCollapseRules.DEFAULT_EXPANDED))
        assertTrue(TempTodoCollapseRules.toggle(false))
    }

    // ---------- 3. EditorDirtyRules：四类编辑面板未保存改动判定 ----------

    private val taskInitial = HabitTask(
        id = "t1",
        name = "喝水",
        emoji = "icon:droplet",
        colorIndex = 1,
        createdDate = "2026-12-01",
        reminderTime = "08:00",
        reminderMessage = "记得喝水",
        endDate = "2026-12-31",
        expireAction = ExpireAction.ARCHIVE
    )

    @Test
    fun editorDirtyRules_taskNewBlankIsCleanAndAnyInputIsDirty() {
        val blank = EditorDirtyRules.blankTaskForm()
        assertFalse(EditorDirtyRules.isTaskDirty(null, blank))
        assertTrue(EditorDirtyRules.isTaskDirty(null, blank.copy(name = "备考")))
        // 只改任一非默认字段（尚未输入名称）也算有改动
        assertTrue(EditorDirtyRules.isTaskDirty(null, blank.copy(emoji = "icon:book")))
        assertTrue(EditorDirtyRules.isTaskDirty(null, blank.copy(reminderTime = "09:00")))
        assertTrue(EditorDirtyRules.isTaskDirty(null, blank.copy(paused = true)))
        assertTrue(EditorDirtyRules.isTaskDirty(null, blank.copy(durationDays = 7)))
        assertTrue(EditorDirtyRules.isTaskDirty(null, blank.copy(dailyTarget = 3)))
        assertTrue(EditorDirtyRules.isTaskDirty(null, blank.copy(reminderMessage = "加油")))
    }

    @Test
    fun editorDirtyRules_taskEditUnchangedIsCleanAndModifiedIsDirty() {
        val initialForm = EditorDirtyRules.taskFormOf(taskInitial)
        assertFalse(EditorDirtyRules.isTaskDirty(taskInitial, initialForm))
        assertEquals("2026-12-01 至 2026-12-31 按自然日含首尾共 31 天", 31, initialForm.durationDays)

        assertTrue(EditorDirtyRules.isTaskDirty(taskInitial, initialForm.copy(name = "多喝水")))
        assertTrue(EditorDirtyRules.isTaskDirty(taskInitial, initialForm.copy(emoji = "icon:sprout")))
        assertTrue(EditorDirtyRules.isTaskDirty(taskInitial, initialForm.copy(colorIndex = 2)))
        assertTrue(EditorDirtyRules.isTaskDirty(taskInitial, initialForm.copy(reminderTime = null)))
        assertTrue(EditorDirtyRules.isTaskDirty(taskInitial, initialForm.copy(reminderMessage = "")))
        assertTrue(EditorDirtyRules.isTaskDirty(taskInitial, initialForm.copy(paused = true)))
        assertTrue(EditorDirtyRules.isTaskDirty(taskInitial, initialForm.copy(durationDays = null)))
        assertTrue(EditorDirtyRules.isTaskDirty(taskInitial, initialForm.copy(expireAction = ExpireAction.DELETE)))
        assertTrue(EditorDirtyRules.isTaskDirty(taskInitial, initialForm.copy(dailyTarget = 2)))
        assertTrue(EditorDirtyRules.isTaskDirty(taskInitial, initialForm.copy(timeSlot = com.example.dakadaka.data.TimeSlot.EVENING)))

        // 改完再改回原值应重新视为干净
        val backToOriginal = initialForm.copy(name = "多喝水").copy(name = taskInitial.name)
        assertFalse(EditorDirtyRules.isTaskDirty(taskInitial, backToOriginal))
    }

    private val tempInitial = TempTodo(
        id = "temp1",
        content = "取快递",
        createdDate = "2026-12-19",
        reminderTime = "18:30",
        note = "带身份证"
    )

    @Test
    fun editorDirtyRules_tempTodo() {
        val blank = EditorDirtyRules.blankTempTodoForm()
        assertFalse(EditorDirtyRules.isTempTodoDirty(null, blank))
        assertTrue(EditorDirtyRules.isTempTodoDirty(null, blank.copy(content = "买牛奶")))
        assertTrue(EditorDirtyRules.isTempTodoDirty(null, blank.copy(reminderTime = "09:00")))
        assertTrue(EditorDirtyRules.isTempTodoDirty(null, blank.copy(note = "备注")))

        val initialForm = EditorDirtyRules.tempTodoFormOf(tempInitial)
        assertFalse(EditorDirtyRules.isTempTodoDirty(tempInitial, initialForm))
        assertTrue(EditorDirtyRules.isTempTodoDirty(tempInitial, initialForm.copy(content = "取文件")))
        assertTrue(EditorDirtyRules.isTempTodoDirty(tempInitial, initialForm.copy(reminderTime = null)))
        assertTrue(EditorDirtyRules.isTempTodoDirty(tempInitial, initialForm.copy(note = "")))
        assertFalse(EditorDirtyRules.isTempTodoDirty(tempInitial, EditorDirtyRules.tempTodoFormOf(tempInitial)))
    }

    private val scheduleInitial = ScheduleItem(
        id = "s1",
        planId = "p1",
        title = "晨会",
        startTime = "09:00",
        endTime = "09:30",
        note = "同步进度",
        colorIndex = 2,
        remindEnabled = true
    )

    @Test
    fun editorDirtyRules_scheduleItem() {
        val blank = EditorDirtyRules.blankScheduleForm()
        assertFalse(EditorDirtyRules.isScheduleItemDirty(null, blank))
        assertTrue(EditorDirtyRules.isScheduleItemDirty(null, blank.copy(title = "晨会")))
        assertTrue(EditorDirtyRules.isScheduleItemDirty(null, blank.copy(startTime = "09:00")))
        assertTrue(EditorDirtyRules.isScheduleItemDirty(null, blank.copy(endTime = "10:00")))
        assertTrue(EditorDirtyRules.isScheduleItemDirty(null, blank.copy(note = "备注")))
        assertTrue(EditorDirtyRules.isScheduleItemDirty(null, blank.copy(colorIndex = 1)))
        assertTrue(EditorDirtyRules.isScheduleItemDirty(null, blank.copy(remindEnabled = true)))

        val initialForm = EditorDirtyRules.scheduleFormOf(scheduleInitial)
        assertFalse(EditorDirtyRules.isScheduleItemDirty(scheduleInitial, initialForm))
        assertTrue(EditorDirtyRules.isScheduleItemDirty(scheduleInitial, initialForm.copy(title = "周会")))
        assertTrue(EditorDirtyRules.isScheduleItemDirty(scheduleInitial, initialForm.copy(startTime = "09:15")))
        assertTrue(EditorDirtyRules.isScheduleItemDirty(scheduleInitial, initialForm.copy(endTime = null)))
        assertTrue(EditorDirtyRules.isScheduleItemDirty(scheduleInitial, initialForm.copy(note = "")))
        assertTrue(EditorDirtyRules.isScheduleItemDirty(scheduleInitial, initialForm.copy(colorIndex = 3)))
        assertTrue(EditorDirtyRules.isScheduleItemDirty(scheduleInitial, initialForm.copy(remindEnabled = false)))
    }

    private val today = LocalDate.of(2026, 12, 19)
    private val countdownInitial = CountdownEvent(
        id = "c1",
        title = "考试",
        anchorDate = "2027-06-07",
        repeat = CountdownRepeat.YEARLY,
        colorIndex = 4
    )

    @Test
    fun editorDirtyRules_countdown() {
        val blank = EditorDirtyRules.blankCountdownForm(today, defaultColorIndex = 3)
        assertFalse(EditorDirtyRules.isCountdownDirty(null, blank, today, 3))
        assertTrue(EditorDirtyRules.isCountdownDirty(null, blank.copy(title = "生日"), today, 3))
        assertTrue(EditorDirtyRules.isCountdownDirty(null, blank.copy(anchorDate = "2026-12-20"), today, 3))
        assertTrue(EditorDirtyRules.isCountdownDirty(null, blank.copy(repeat = CountdownRepeat.MONTHLY), today, 3))
        assertTrue(EditorDirtyRules.isCountdownDirty(null, blank.copy(colorIndex = 5), today, 3))
        // 默认配色不是 0 时，原样打开-关闭不能误判为脏
        assertFalse(EditorDirtyRules.isCountdownDirty(null, blank.copy(colorIndex = 3), today, 3))

        val initialForm = EditorDirtyRules.countdownFormOf(countdownInitial, today)
        assertFalse(EditorDirtyRules.isCountdownDirty(countdownInitial, initialForm, today, 0))
        assertTrue(EditorDirtyRules.isCountdownDirty(countdownInitial, initialForm.copy(title = "考研"), today, 0))
        assertTrue(EditorDirtyRules.isCountdownDirty(countdownInitial, initialForm.copy(anchorDate = "2027-06-08"), today, 0))
        assertTrue(EditorDirtyRules.isCountdownDirty(countdownInitial, initialForm.copy(repeat = CountdownRepeat.NONE), today, 0))
        assertTrue(EditorDirtyRules.isCountdownDirty(countdownInitial, initialForm.copy(colorIndex = 5), today, 0))
    }

    // ---------- 4. Pomodoro：通知渠道升级与去重键 ----------

    @Test
    fun pomodoroNotifier_channelsUpgradedToV2AndV3() {
        assertEquals("pomodoro_ongoing_v2", PomodoroNotifier.ONGOING_CHANNEL_ID)
        assertEquals("pomodoro_done_v4", PomodoroNotifier.DONE_CHANNEL_ID)
        assertNotEquals("pomodoro_ongoing", PomodoroNotifier.ONGOING_CHANNEL_ID)
        assertNotEquals("pomodoro_done", PomodoroNotifier.DONE_CHANNEL_ID)
        assertNotEquals("pomodoro_done_v2", PomodoroNotifier.DONE_CHANNEL_ID)
        assertNotEquals("pomodoro_done_v3", PomodoroNotifier.DONE_CHANNEL_ID)
    }

    private fun pomodoroState(
        running: Boolean,
        remaining: Int,
        endAt: Long = 1_800_000_000_000L
    ) = PomodoroState(
        taskId = "task-1",
        taskName = "阅读",
        taskEmoji = TaskIconCatalog.DEFAULT_ICON,
        totalSeconds = 1500,
        remainingSeconds = remaining,
        running = running,
        endAtMillis = endAt
    )

    @Test
    fun pomodoroNotifyKey_runningIgnoresPerSecondRemaining() {
        // 运行态：remainingSeconds 每秒变化，但去重键必须保持完全一致，通知只发一次由原生计时器跳秒
        val keyA = pomodoroState(running = true, remaining = 1500).toNotifyKey()
        val keyB = pomodoroState(running = true, remaining = 1499).toNotifyKey()
        assertEquals(keyA, keyB)
        assertEquals(keyA.hashCode(), keyB.hashCode())
        assertEquals("task-1", keyA.taskId)
        assertEquals(1_800_000_000_000L, keyA.endAtMillis)
        assertEquals(null, keyA.pausedRemainingSeconds)

        // 结束时间变化（继续 / 切换任务）或任务变化时才应刷新通知
        val keyChangedEnd = pomodoroState(running = true, remaining = 1500, endAt = 1_800_000_050_000L).toNotifyKey()
        assertNotEquals(keyA, keyChangedEnd)
        val keyChangedTask = pomodoroState(running = true, remaining = 1500).copy(taskId = "task-2").toNotifyKey()
        assertNotEquals(keyA, keyChangedTask)
    }

    @Test
    fun pomodoroNotifyKey_pausedCarriesPausedRemaining() {
        val pausedA = pomodoroState(running = false, remaining = 900, endAt = 0L).toNotifyKey()
        val pausedB = pomodoroState(running = false, remaining = 899, endAt = 0L).toNotifyKey()
        assertEquals(900, pausedA.pausedRemainingSeconds)
        assertEquals(0L, pausedA.endAtMillis)
        assertNotEquals(pausedA, pausedB)
        // 暂停后再继续：运行态键与暂停态键不同，保证通知能切回倒计时样式
        val resumed = pomodoroState(running = true, remaining = 900).toNotifyKey()
        assertNotEquals(pausedA, resumed)
        assertNotNull(resumed)
    }

    // ---------- 5. 版本边界：数据库与备份 schema 保持不变 ----------

    @Test
    fun v093_keepsBackupSchemaUnchanged() {
        // v0.9.3 不改数据结构：仅做界面 / 保活 / 计时体验升级，Room 保持 v9、备份保持 schema 8
        assertEquals(8, BackupCodec.SCHEMA_VERSION)
    }
}