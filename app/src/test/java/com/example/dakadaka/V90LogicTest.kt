package com.example.dakadaka

import com.example.dakadaka.data.EmojiText
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.QuickTemplate
import com.example.dakadaka.data.QuickTemplateCodec
import com.example.dakadaka.data.TaskIconCatalog
import com.example.dakadaka.data.TempTodo
import com.example.dakadaka.data.TempTodoInput
import com.example.dakadaka.data.TempTodoRules
import com.example.dakadaka.data.backup.BackupCodec
import com.example.dakadaka.data.backup.BackupReminderRules
import com.example.dakadaka.data.settings.AppSettings
import com.example.dakadaka.reminder.TempTodoReminderRules
import com.example.dakadaka.ui.DockSummonRules
import com.example.dakadaka.ui.NavigationDockRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** v0.9.0 纯逻辑单测：线条图标体系、临时待办闭环、召唤导航规则与备份防丢。 */
class V90LogicTest {

    // ---------- 模块一：线条图标目录与防截断 ----------

    @Test
    fun taskIconCatalog_has24PresetIdsAndRecognizesOnlyValidIds() {
        assertEquals(24, TaskIconCatalog.entries.size)
        assertEquals(24, TaskIconCatalog.allIds.distinct().size)
        assertEquals(TaskIconCatalog.COLUMNS, 6)
        assertTrue(TaskIconCatalog.allIds.all { it.startsWith(TaskIconCatalog.PREFIX) })
        assertTrue(TaskIconCatalog.isPresetIcon(TaskIconCatalog.DEFAULT_ICON))
        assertTrue(TaskIconCatalog.DEFAULT_ICON in TaskIconCatalog.allIds)
        assertEquals("icon:sprout", TaskIconCatalog.DEFAULT_ICON)
        // 未知 key / 不带前缀 / 老 Emoji 都不算合法预设
        assertFalse(TaskIconCatalog.isPresetIcon("icon:not_exists"))
        assertFalse(TaskIconCatalog.isPresetIcon("money_bag"))
        assertFalse(TaskIconCatalog.isPresetIcon("💰"))
        assertFalse(TaskIconCatalog.isPresetIcon(null))
        assertEquals("钱袋", TaskIconCatalog.defOf("icon:money_bag")?.label)
        assertEquals("sprout", TaskIconCatalog.byKeyOrNull("sprout")?.key)
        assertNull(TaskIconCatalog.byKeyOrNull("unknown"))
    }

    @Test
    fun taskIconCatalog_legacyEmojiCompatibilityAndSafeFallback() {
        // 方案 A：老任务 Emoji 保持原值，仍能识别对应新版线条预设
        assertEquals("icon:money_bag", TaskIconCatalog.presetIdForLegacyEmoji("💰"))
        assertEquals("icon:book", TaskIconCatalog.presetIdForLegacyEmoji("📚"))
        assertNull(TaskIconCatalog.presetIdForLegacyEmoji("🦜"))
        assertEquals("💰", TaskIconCatalog.sanitizeForStorage("💰"))
        assertEquals("icon:book", TaskIconCatalog.sanitizeForStorage(" icon:book "))
        // 畸形 icon: 脏值回退默认图标，绝不外露前缀
        assertEquals(TaskIconCatalog.DEFAULT_ICON, TaskIconCatalog.sanitizeForStorage("icon:broken"))
        assertNull(TaskIconCatalog.sanitizeForStorage("   "))
    }

    @Test
    fun taskTitleFormatting_neverLeaksIconPrefix() {
        assertEquals("阅读", TaskIconCatalog.formatTaskTitle("icon:book", "阅读"))
        assertEquals("💰 存钱", TaskIconCatalog.formatTaskTitle("💰", "存钱"))
        assertEquals("任务名", TaskIconCatalog.formatTaskTitle("icon:broken_prefix", "任务名"))
        assertEquals("", TaskIconCatalog.plainPrefix("icon:book"))
        assertEquals("", TaskIconCatalog.plainPrefix("icon:broken"))
        assertEquals("💰", TaskIconCatalog.plainPrefix("💰"))
        assertEquals("阅读", TaskIconCatalog.accessibilityLabel("icon:book"))
        assertEquals("任务图标", TaskIconCatalog.accessibilityLabel("icon:broken"))
        assertEquals("🏃", TaskIconCatalog.accessibilityLabel("🏃"))
    }

    @Test
    fun emojiText_preservesPresetIconIdsWithoutTruncation() {
        TaskIconCatalog.allIds.forEach { id ->
            assertEquals(id, EmojiText.sanitize("  $id  "))
        }
        // 老 Emoji 清洗行为保持不变
        assertEquals("💰", EmojiText.sanitize("  💰  "))
        assertEquals("👨‍👩‍👧", EmojiText.sanitize("👨‍👩‍👧 全家"))
        assertNull(EmojiText.sanitize("   "))
    }

    @Test
    fun quickTemplateCodec_preservesPresetIconAndSanitizesBrokenPrefix() {
        val preset = QuickTemplate(id = "q1", name = "  阅读 20 页 ", emoji = " icon:book ", colorIndex = 2)
        val clean = QuickTemplateCodec.sanitize(preset)!!
        assertEquals("q1", clean.id)
        assertEquals("阅读 20 页", clean.name)
        assertEquals("icon:book", clean.emoji)
        assertEquals("icon:book", QuickTemplateCodec.sanitizeAll(listOf(preset)).single().emoji)
        val broken = QuickTemplate(id = "q2", name = "坏图标", emoji = "icon:oops", colorIndex = 0)
        assertEquals(TaskIconCatalog.DEFAULT_ICON, QuickTemplateCodec.sanitize(broken)!!.emoji)
        val restored = QuickTemplateCodec.decode(QuickTemplateCodec.encode(listOf(preset, broken)))
        assertEquals(listOf("icon:book", TaskIconCatalog.DEFAULT_ICON), restored.map { it.emoji })
    }

    @Test
    fun backupCodec_preservesPresetIconsAndLegacyEmoji() {
        val vectorTask = HabitTask(
            id = "t-vector",
            name = "每天存 10 块",
            emoji = "icon:money_bag",
            colorIndex = 0,
            createdDate = "2026-12-19"
        )
        val legacyTask = HabitTask(
            id = "t-legacy",
            name = "看书",
            emoji = "📚",
            colorIndex = 1,
            createdDate = "2026-12-19"
        )
        val template = QuickTemplate(id = "q1", name = "喝水", emoji = "icon:droplet", colorIndex = 3)
        val json = BackupCodec.encode(
            tasks = listOf(vectorTask, legacyTask),
            countdowns = emptyList(),
            focusSessions = emptyList(),
            appVersion = "0.9.0",
            exportedAt = Instant.parse("2026-12-19T02:00:00Z"),
            quickTemplates = listOf(template)
        )
        val decoded = BackupCodec.decode(json)
        assertEquals("icon:money_bag", decoded.tasks.first { it.id == "t-vector" }.emoji)
        assertEquals("📚", decoded.tasks.first { it.id == "t-legacy" }.emoji)
        assertEquals("icon:droplet", decoded.quickTemplates?.single()?.emoji)
        assertEquals(8, decoded.schemaVersion)
    }

    // ---------- 模块二：临时待办编辑、清理与一次性提醒 ----------

    private fun todo(
        id: String = "tt1",
        content: String = "取快递",
        createdDate: String = "2026-12-19",
        reminderTime: String? = "18:30",
        note: String? = "带取件码",
        done: Boolean = false,
        sortOrder: Int = 4
    ): TempTodo = TempTodo(
        id = id,
        content = content,
        createdDate = createdDate,
        reminderTime = reminderTime,
        note = note,
        done = done,
        sortOrder = sortOrder
    )

    @Test
    fun tempTodoEdit_updatesEditableFieldsAndPreservesIdentity() {
        val existing = todo(done = false, sortOrder = 4)
        val updated = TempTodoRules.applyEdit(
            existing,
            TempTodoInput(content = "  交电费  ", reminderTime = "7:05", note = "  支付宝  ")
        )!!
        assertEquals("tt1", updated.id)
        assertEquals("2026-12-19", updated.createdDate)
        assertEquals(false, updated.done)
        assertEquals(4, updated.sortOrder)
        assertEquals("交电费", updated.content)
        assertEquals("07:05", updated.reminderTime)
        assertEquals("支付宝", updated.note)
        // 编辑时清空提醒时间与备注
        val cleared = TempTodoRules.applyEdit(updated, TempTodoInput(content = "交电费", reminderTime = null, note = " "))!!
        assertNull(cleared.reminderTime)
        assertNull(cleared.note)
        // 编辑内容不能清空
        assertNull(TempTodoRules.applyEdit(existing, TempTodoInput(content = "   \n ")))
        // 已完成状态编辑后仍保持已完成
        val doneEdit = TempTodoRules.applyEdit(existing.copy(done = true), TempTodoInput("交电费"))!!
        assertTrue(doneEdit.done)
    }

    @Test
    fun tempTodoCleanupCompleted_batchDeleteAndUndoRestore() {
        val list = listOf(
            todo(id = "a", content = "已完成 1", done = true, sortOrder = 3),
            todo(id = "b", content = "未完成", done = false, sortOrder = 2),
            todo(id = "c", content = "已完成 2", done = true, sortOrder = 1)
        )
        val doneTodos = TempTodoRules.completedTodos(list)
        assertEquals(listOf("a", "c"), doneTodos.map { it.id })
        // 批量删除后剩余未完成项；撤销恢复原样（含创建日期、完成态与排序）
        val remaining = list.filterNot { it.id in doneTodos.map { done -> done.id }.toSet() }
        assertEquals(listOf("b"), remaining.map { it.id })
        val restored = (remaining + doneTodos).sortedBy { it.sortOrder }
        assertEquals(list.sortedBy { it.sortOrder }, restored)
        assertTrue(TempTodoRules.completedTodos(remaining).isEmpty())
    }

    @Test
    fun tempTodoReminder_nextTriggerTodayWhenStillFutureElseTomorrow() {
        val zone = ZoneId.of("Asia/Shanghai")
        val reference = LocalDateTime.of(2026, 12, 19, 10, 0, 0)
        fun millis(y: Int, m: Int, d: Int, h: Int, min: Int): Long =
            LocalDateTime.of(y, m, d, h, min).atZone(zone).toInstant().toEpochMilli()

        // 今天 10:30 还没到 → 排今天
        assertEquals(
            millis(2026, 12, 19, 10, 30),
            TempTodoReminderRules.nextTriggerMillis("10:30", reference, zone)
        )
        // 恰好等于当前时刻 10:00 不算未来 → 排明天 10:00
        assertEquals(
            millis(2026, 12, 20, 10, 0),
            TempTodoReminderRules.nextTriggerMillis("10:00", reference, zone)
        )
        // 今天 09:59 已经过去 → 排明天 09:59
        assertEquals(
            millis(2026, 12, 20, 9, 59),
            TempTodoReminderRules.nextTriggerMillis("09:59", reference, zone)
        )
        // 00:05 已过 → 明天 00:05
        assertEquals(
            millis(2026, 12, 20, 0, 5),
            TempTodoReminderRules.nextTriggerMillis("00:05", reference, zone)
        )
        // 跨月：12 月 31 日 08:00 已过 → 次年 1 月 1 日 08:00
        assertEquals(
            millis(2027, 1, 1, 8, 0),
            TempTodoReminderRules.nextTriggerMillis(
                "08:00",
                LocalDateTime.of(2026, 12, 31, 23, 0),
                zone
            )
        )
        assertEquals(
            millis(2026, 12, 31, 8, 0),
            TempTodoReminderRules.nextTriggerMillis(
                "08:00",
                LocalDateTime.of(2026, 12, 30, 23, 0),
                zone
            )
        )
        assertNull(TempTodoReminderRules.nextTriggerMillis(null, reference, zone))
        assertNull(TempTodoReminderRules.nextTriggerMillis("25:99", reference, zone))
    }

    @Test
    fun tempTodoReminder_consumeMappingPreventsDuplicateFire() {
        val map = mapOf(
            "tt1" to 1_800_000_000_000L,
            "tt2" to 1_800_000_060_000L
        )
        val raw = map.map { (id, trigger) -> TempTodoReminderRules.encodeEntry(id, trigger) }.toSet()
        val decoded = TempTodoReminderRules.decodeEntries(raw + setOf("broken", "|empty", "0|zero", "123|"))
        assertEquals(map, decoded)

        val (afterFirst, firedAt) = TempTodoReminderRules.consumeAlarm(decoded, "tt1")
        assertEquals(1_800_000_000_000L, firedAt)
        assertFalse("tt1" in afterFirst)
        assertTrue("tt2" in afterFirst)

        // 已触发过：严格一次性，再次消费返回 null，不会重复响
        val (afterSecond, secondFire) = TempTodoReminderRules.consumeAlarm(afterFirst, "tt1")
        assertNull(secondFire)
        assertEquals(afterFirst, afterSecond)
    }

    @Test
    fun tempTodoReminder_scheduleAndCancelRules() {
        val enabled = AppSettings(remindersEnabled = true)
        val disabled = AppSettings(remindersEnabled = false)
        // 未完成 + 合法时间 + 总开关开启 → 排程
        assertTrue(TempTodoReminderRules.shouldSchedule(todo(), enabled))
        // 完成后立即取消排程
        assertFalse(TempTodoReminderRules.shouldSchedule(todo(done = true), enabled))
        // 删除对应 todoExists = false / 没有提醒时间 / 总开关关闭 → 不排程
        assertFalse(TempTodoReminderRules.shouldSchedule(todo(reminderTime = null), enabled))
        assertFalse(TempTodoReminderRules.shouldSchedule(todo(), disabled))

        // 到点通知判定：已删除 / 已完成 / 总开关关闭 / 免打扰都静默忽略
        assertTrue(TempTodoReminderRules.shouldNotifyOnFire(true, false, true, false))
        assertFalse(TempTodoReminderRules.shouldNotifyOnFire(false, false, true, false))
        assertFalse(TempTodoReminderRules.shouldNotifyOnFire(true, true, true, false))
        assertFalse(TempTodoReminderRules.shouldNotifyOnFire(true, false, false, false))
        assertFalse(TempTodoReminderRules.shouldNotifyOnFire(true, false, true, true))
    }

    @Test
    fun tempTodoReminder_restoreOnlyFutureExistingIncompleteAlarms() {
        val now = 1_800_000_000_000L
        val future = now + 60_000L
        assertTrue(TempTodoReminderRules.shouldRestoreStoredAlarm(future, now, true, false, true))
        // 刚好到点 / 已过期 → 不恢复
        assertFalse(TempTodoReminderRules.shouldRestoreStoredAlarm(now, now, true, false, true))
        assertFalse(TempTodoReminderRules.shouldRestoreStoredAlarm(now - 1L, now, true, false, true))
        // 待办不存在 / 已完成 / 提醒总开关关闭 → 不恢复
        assertFalse(TempTodoReminderRules.shouldRestoreStoredAlarm(future, now, false, false, true))
        assertFalse(TempTodoReminderRules.shouldRestoreStoredAlarm(future, now, true, true, true))
        assertFalse(TempTodoReminderRules.shouldRestoreStoredAlarm(future, now, true, false, false))
        assertFalse(TempTodoReminderRules.shouldRestoreStoredAlarm(null, now, true, false, true))
    }

    // ---------- 模块三：召唤导航与转场规则 ----------

    @Test
    fun dockRules_alwaysVisibleModeAndSummonMode() {
        // 常驻模式：无需召唤，只要路由允许就显示
        assertTrue(DockSummonRules.isDockVisible(allowedByNavigation = true, summoned = false, alwaysVisible = true))
        // 番茄钟沉浸 / 不允许挂载导航的路由仍然隐藏
        assertFalse(DockSummonRules.isDockVisible(allowedByNavigation = false, summoned = false, alwaysVisible = true))
        assertFalse(DockSummonRules.isDockVisible(allowedByNavigation = false, summoned = true, alwaysVisible = true))
        // 三连击临时召唤模式保持不变（默认 alwaysVisible = false）
        assertFalse(DockSummonRules.isDockVisible(allowedByNavigation = true, summoned = false))
        assertTrue(DockSummonRules.isDockVisible(allowedByNavigation = true, summoned = true))
        // 常驻模式不受 10 秒 / 5 秒自动收回；普通召唤才倒计时收回
        assertFalse(DockSummonRules.shouldAutoHide(alwaysVisible = true, dockVisible = true, summoned = true))
        assertFalse(DockSummonRules.shouldAutoHide(alwaysVisible = true, dockVisible = true, summoned = false))
        assertTrue(DockSummonRules.shouldAutoHide(alwaysVisible = false, dockVisible = true, summoned = true))
        assertFalse(DockSummonRules.shouldAutoHide(alwaysVisible = false, dockVisible = true, summoned = false))
        assertFalse(DockSummonRules.shouldAutoHide(alwaysVisible = false, dockVisible = false, summoned = true))
    }

    @Test
    fun dockRules_guideHintsAreCleanAndOneTimeKeyMatches() {
        assertEquals("summon_hint_shown", DockSummonRules.SUMMON_HINT_SHOWN_KEY)
        assertEquals("连点左上角标题 3 次可打开底部导航", DockSummonRules.guideHint())
        assertEquals("再点 2 次打开导航", DockSummonRules.countingHint(2))
        assertEquals("再点 1 次打开导航", DockSummonRules.countingHint(1))
        assertEquals("专注计时中，暂停或结束后可切换页面", DockSummonRules.immersiveHint())
        assertTrue(DockSummonRules.GUIDE_VISIBLE_MS > DockSummonRules.HINT_VISIBLE_MS)
        // 提示文案中不再包含彩色 emoji
        listOf(
            DockSummonRules.guideHint(),
            DockSummonRules.countingHint(2),
            DockSummonRules.immersiveHint()
        ).forEach { hint -> assertFalse(hint.contains("🦜")) }
    }

    @Test
    fun navigation_secondaryStatsTransitionUsesDepthAwareSlide() {
        val fade = NavigationDockRules.ScreenTransitionStyle.TAB_FADE
        val push = NavigationDockRules.ScreenTransitionStyle.PUSH
        val pop = NavigationDockRules.ScreenTransitionStyle.POP

        // 首页概览卡 → 二级回顾：虽然两者都是「一级 Tab」类型，但深度 1 → 2，必须横向推入
        assertEquals(push, NavigationDockRules.transitionStyle(Screen.Home, Screen.Stats, 1, 2))
        // 二级回顾按返回回首页：深度 2 → 1，横向弹出
        assertEquals(pop, NavigationDockRules.transitionStyle(Screen.Stats, Screen.Home, 2, 1))
        // 一级 Tab 之间切换：淡入淡出
        assertEquals(fade, NavigationDockRules.transitionStyle(Screen.Home, Screen.Countdowns, 1, 1))
        assertEquals(fade, NavigationDockRules.transitionStyle(Screen.Stats, Screen.Home, 1, 1))
        assertEquals(fade, NavigationDockRules.transitionStyle(Screen.Settings, Screen.Pomodoro(null), 1, 1))
        // 首页 → 任务详情 / 详情 → 首页
        assertEquals(push, NavigationDockRules.transitionStyle(Screen.Home, Screen.TaskDetail("t1"), 1, 2))
        assertEquals(pop, NavigationDockRules.transitionStyle(Screen.TaskDetail("t1"), Screen.Home, 2, 1))
        // 二级回顾 ↔ 任务详情仍然按深度推入 / 弹出，而不是错误地淡入淡出
        assertEquals(push, NavigationDockRules.transitionStyle(Screen.Stats, Screen.TaskDetail("t1"), 2, 3))
        assertEquals(pop, NavigationDockRules.transitionStyle(Screen.TaskDetail("t1"), Screen.Stats, 3, 2))
        // 从二级回顾通过底栏切到其它一级 Tab：淡入淡出
        assertEquals(fade, NavigationDockRules.transitionStyle(Screen.Stats, Screen.Countdowns, 2, 1))
        // 二级回顾页依然允许挂载导航，其余二级页不允许
        assertTrue(NavigationDockRules.isDockCapable(Screen.Stats, 2))
        assertFalse(NavigationDockRules.isDockCapable(Screen.TaskDetail("t1"), 2))
    }

    // ---------- 模块四：备份防丢 ----------

    @Test
    fun backupDefaultFileName_usesIsoDate() {
        assertEquals(
            "鹦鹉打卡-2026-12-19.json",
            BackupReminderRules.defaultExportFileName(LocalDate.of(2026, 12, 19))
        )
        assertEquals(
            "鹦鹉打卡-2027-01-05.json",
            BackupReminderRules.defaultExportFileName(LocalDate.of(2027, 1, 5))
        )
    }

    @Test
    fun backupReminder_fourteenDayBoundaryAndNeverBackedUp() {
        val last = Instant.parse("2026-12-01T08:00:00Z").toEpochMilli()
        val exact14Days = last + 14L * BackupReminderRules.DAY_MILLIS
        // 刚好 14 天不提醒；超过 14 天才提醒
        assertFalse(BackupReminderRules.shouldShowReminder(last, exact14Days, hasEnoughData = true))
        assertFalse(BackupReminderRules.shouldShowReminder(last, exact14Days - 1L, hasEnoughData = true))
        assertTrue(BackupReminderRules.shouldShowReminder(last, exact14Days + 1L, hasEnoughData = true))
        assertTrue(BackupReminderRules.shouldShowReminder(last, exact14Days + 1L, hasEnoughData = false))
        // 从未备份：只有已有 ≥3 条任务/记录时才温和提醒
        assertFalse(BackupReminderRules.shouldShowReminder(null, exact14Days, hasEnoughData = false))
        assertTrue(BackupReminderRules.shouldShowReminder(null, exact14Days, hasEnoughData = true))
    }

    @Test
    fun backupReminder_hasEnoughDataAndFormatting() {
        assertFalse(BackupReminderRules.hasEnoughData(taskCount = 1, checkInCount = 1))
        assertTrue(BackupReminderRules.hasEnoughData(taskCount = 3, checkInCount = 0))
        assertTrue(BackupReminderRules.hasEnoughData(taskCount = 1, checkInCount = 2))
        assertTrue(BackupReminderRules.hasEnoughData(taskCount = 0, checkInCount = 0, tempTodoCount = 2, countdownCount = 1))
        assertEquals("尚未导出过备份", BackupReminderRules.formatLastBackup(null))
        assertEquals("尚未导出过备份", BackupReminderRules.formatLastBackup(0L))
        val millis = Instant.parse("2026-12-19T08:05:00Z").toEpochMilli()
        assertEquals(
            "上次备份：2026-12-19 08:05",
            BackupReminderRules.formatLastBackup(millis, ZoneOffset.UTC)
        )
    }
}