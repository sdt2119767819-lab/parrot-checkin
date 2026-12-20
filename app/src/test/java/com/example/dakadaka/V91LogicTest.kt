package com.example.dakadaka

import com.example.dakadaka.data.ScheduleItem
import com.example.dakadaka.data.ScheduleItemInput
import com.example.dakadaka.data.SchedulePlan
import com.example.dakadaka.data.ScheduleRules
import com.example.dakadaka.data.ScheduleTimelineStatus
import com.example.dakadaka.data.backup.BackupCodec
import com.example.dakadaka.data.backup.BackupReminderRules
import com.example.dakadaka.reminder.ScheduleReminderRules
import com.example.dakadaka.ui.DockSummonRules
import com.example.dakadaka.ui.DockSummonTapOutcome
import com.example.dakadaka.ui.DockSummonTapState
import com.example.dakadaka.ui.NavigationDockRules
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** v0.9.1 纯逻辑单测：6-Tab 三连击导航、日程表规则 / 时间轴 / 提醒、备份 schema 7。 */
class V91LogicTest {

    private fun item(
        id: String,
        start: String,
        end: String? = null,
        title: String = id,
        planId: String = "p1",
        colorIndex: Int = 0,
        remind: Boolean = false,
        note: String? = null
    ) = ScheduleItem(
        id = id,
        planId = planId,
        title = title,
        startTime = start,
        endTime = end,
        note = note,
        colorIndex = colorIndex,
        remindEnabled = remind
    )

    private fun plan(
        id: String,
        name: String,
        active: Boolean = false,
        items: List<ScheduleItem> = emptyList(),
        sortOrder: Int = 0
    ) = SchedulePlan(
        id = id,
        name = name,
        sortOrder = sortOrder,
        isActive = active,
        items = items
    )

    // ---------- 模块一：三连击直出 6-Tab 导航与正式文案 ----------

    @Test
    fun dockSummon_threeTapsStraightToSummonedWithoutExtraText() {
        val first = DockSummonRules.onTap(DockSummonTapState(), 1_000L)
        assertEquals(1, first.first.taps)
        val firstOutcome = first.second as DockSummonTapOutcome.Counting
        assertEquals(2, firstOutcome.remaining)
        assertEquals("再点 2 次打开导航", firstOutcome.hint)

        val second = DockSummonRules.onTap(first.first, 1_600L)
        assertEquals(2, second.first.taps)
        val secondOutcome = second.second as DockSummonTapOutcome.Counting
        assertEquals(1, secondOutcome.remaining)
        assertEquals("再点 1 次打开导航", secondOutcome.hint)

        val third = DockSummonRules.onTap(second.first, 2_200L)
        assertTrue(third.second is DockSummonTapOutcome.Summoned)
        // 第 3 下直接弹出胶囊，不再有「鹦鹉来啦」之类的文字提示，且连击计数清零
        assertEquals(DockSummonTapState(), third.first)
        assertEquals("再点 2 次打开导航", (DockSummonRules.onTap(third.first, 3_000L).second as DockSummonTapOutcome.Counting).hint)
    }

    @Test
    fun dockSummon_tapWindowIs1500MsAndRestartsOnTimeout() {
        assertEquals(1_500L, DockSummonRules.TAP_WINDOW_MS)
        val (afterFirst, _) = DockSummonRules.onTap(DockSummonTapState(), 1_000L)
        // 恰好 1500ms 边界仍算连击
        val (boundaryFirst, boundaryOutcome) = DockSummonRules.onTap(afterFirst, 2_500L)
        assertEquals(2, boundaryFirst.taps)
        assertEquals(1, (boundaryOutcome as DockSummonTapOutcome.Counting).remaining)

        // 超过 1500ms：从第 1 下重新计数
        val (afterTimeout, timeoutOutcome) = DockSummonRules.onTap(afterFirst, 2_501L)
        assertEquals(1, afterTimeout.taps)
        val counting = timeoutOutcome as DockSummonTapOutcome.Counting
        assertEquals(2, counting.remaining)
        assertEquals("再点 2 次打开导航", counting.hint)

        // 时钟回退同样安全重算
        val (back, backOutcome) = DockSummonRules.onTap(afterFirst, 500L)
        assertEquals(1, back.taps)
        assertEquals(2, (backOutcome as DockSummonTapOutcome.Counting).remaining)
    }

    @Test
    fun dockSummon_formalHintsAndTimingConstants() {
        assertEquals(10_000L, DockSummonRules.AUTO_HIDE_MS)
        assertEquals(5_000L, DockSummonRules.SWITCH_LINGER_MS)
        assertEquals(84, DockSummonRules.DOCK_INSET_DP)
        assertEquals("summon_hint_shown", DockSummonRules.SUMMON_HINT_SHOWN_KEY)
        assertEquals("再点 2 次打开导航", DockSummonRules.countingHint(2))
        assertEquals("再点 1 次打开导航", DockSummonRules.countingHint(1))
        assertEquals("专注计时中，暂停或结束后可切换页面", DockSummonRules.immersiveHint())
        assertEquals("连点左上角标题 3 次可打开底部导航", DockSummonRules.guideHint())
        assertTrue(DockSummonRules.GUIDE_VISIBLE_MS > DockSummonRules.HINT_VISIBLE_MS)
        assertFalse(DockSummonRules.guideHint().contains("🦜"))
        assertFalse(DockSummonRules.countingHint(2).contains("🦜"))
        assertFalse(DockSummonRules.immersiveHint().contains("🦜"))
        assertEquals(5_000L, DockSummonRules.autoHideDelayMs(afterTabSwitch = true))
        assertEquals(10_000L, DockSummonRules.autoHideDelayMs(afterTabSwitch = false))
    }

    @Test
    fun navigation_sixRootTabsIncludeScheduleAndKeepResidentToggleRules() {
        val roots = listOf(
            Screen.Home,
            Screen.Schedule,
            Screen.Pomodoro(null),
            Screen.Countdowns,
            Screen.Stats,
            Screen.Settings
        )
        roots.forEach { screen ->
            assertTrue("$screen 应为一级 Tab", NavigationDockRules.isRootTab(screen))
            val allowed = NavigationDockRules.isDockVisible(screen, atRootTab = true, pomodoroRunning = false)
            assertTrue("$screen 应允许显示导航", allowed)
            // 三连击模式：默认隐藏，召唤后显示并 10 秒自动收回
            assertFalse(DockSummonRules.isDockVisible(allowedByNavigation = allowed, summoned = false))
            assertTrue(DockSummonRules.isDockVisible(allowedByNavigation = allowed, summoned = true))
            assertTrue(DockSummonRules.shouldAutoHide(alwaysVisible = false, dockVisible = true, summoned = true))
            // 常驻模式：无需召唤、不参与自动收回
            assertTrue(DockSummonRules.isDockVisible(allowedByNavigation = allowed, summoned = false, alwaysVisible = true))
            assertFalse(DockSummonRules.shouldAutoHide(alwaysVisible = true, dockVisible = true, summoned = true))
        }
        // 番茄钟运行中保持沉浸：即便常驻也隐藏
        assertFalse(NavigationDockRules.isDockVisible(Screen.Pomodoro(null), atRootTab = true, pomodoroRunning = true))
        assertFalse(DockSummonRules.isDockVisible(allowedByNavigation = false, summoned = true, alwaysVisible = true))
        // 二级页 / 指定任务专注页不参与导航
        listOf(Screen.TaskDetail("t1"), Screen.Pomodoro("t1"), Screen.PausedTasks).forEach { screen ->
            assertFalse(NavigationDockRules.isRootTab(screen))
            assertFalse(NavigationDockRules.isDockCapable(screen, 2))
        }
        assertTrue(NavigationDockRules.isDockCapable(Screen.Schedule, 1))
        assertFalse(NavigationDockRules.isDockCapable(Screen.Schedule, 2))
        assertTrue(NavigationDockRules.isDockCapable(Screen.Stats, 2))
        assertEquals(
            NavigationDockRules.ScreenTransitionStyle.TAB_FADE,
            NavigationDockRules.transitionStyle(Screen.Home, Screen.Schedule, 1, 1)
        )
        assertEquals(
            NavigationDockRules.ScreenTransitionStyle.PUSH,
            NavigationDockRules.transitionStyle(Screen.Home, Screen.TaskDetail("t1"), 1, 2)
        )
    }

    // ---------- 模块二：日程规则、时间轴、多表与提醒 ----------

    @Test
    fun scheduleValidation_requiresTitleAndStartAndEndStrictlyAfterStart() {
        val blank = ScheduleRules.validateInput(ScheduleItemInput(title = "   ", startTime = ""))
        assertEquals("请输入日程标题", blank.titleError)
        assertEquals("请选择开始时间", blank.startTimeError)
        assertNull(blank.endTimeError)
        assertFalse(blank.isValid)

        val missingStart = ScheduleRules.validateInput(
            ScheduleItemInput(title = "晨学", startTime = "", endTime = "10:00")
        )
        assertEquals("请选择开始时间", missingStart.startTimeError)
        // 开始时间错误优先，不再叠加结束时间比较错误
        assertNull(missingStart.endTimeError)

        val invalidStart = ScheduleRules.validateInput(
            ScheduleItemInput(title = "晨学", startTime = "25:00")
        )
        assertEquals("开始时间格式应为 HH:mm", invalidStart.startTimeError)

        val equalEnd = ScheduleRules.validateInput(
            ScheduleItemInput(title = "晨学", startTime = "09:00", endTime = "09:00")
        )
        assertEquals("结束时间必须晚于开始时间", equalEnd.endTimeError)

        val earlierEnd = ScheduleRules.validateInput(
            ScheduleItemInput(title = "晨学", startTime = "09:00", endTime = "8:30")
        )
        assertEquals("结束时间必须晚于开始时间", earlierEnd.endTimeError)

        val validPoint = ScheduleRules.validateInput(
            ScheduleItemInput(title = " 晨学 ", startTime = "9:05")
        )
        assertTrue(validPoint.isValid)
        assertNull(validPoint.endTimeError)

        val validRange = ScheduleRules.validateInput(
            ScheduleItemInput(title = "晨学", startTime = "09:00", endTime = "10:30")
        )
        assertTrue(validRange.isValid)
    }

    @Test
    fun scheduleSanitize_trimsLimitsNormalizesColorAndBlankNote() {
        val raw = ScheduleItemInput(
            title = "  " + "a".repeat(40) + "  ",
            startTime = "9:05",
            endTime = "10:00",
            note = "   " + "b".repeat(150) + " ",
            colorIndex = 13,
            remindEnabled = true
        )
        val clean = ScheduleRules.sanitizeInput(raw)!!
        assertEquals(30, clean.title.length)
        assertEquals("a".repeat(30), clean.title)
        assertEquals("09:05", clean.startTime)
        assertEquals("10:00", clean.endTime)
        assertEquals(120, clean.note!!.length)
        assertEquals("b".repeat(120), clean.note)
        assertEquals(1, clean.colorIndex)
        assertTrue(clean.remindEnabled)

        val negativeColor = ScheduleRules.sanitizeInput(
            ScheduleItemInput(title = "跑步", startTime = "20:00", note = "  ", colorIndex = -1)
        )!!
        assertEquals(11, negativeColor.colorIndex)
        assertNull(negativeColor.endTime)
        assertNull(negativeColor.note)

        assertEquals("09:05", ScheduleRules.normalizeTime("9:05"))
        assertNull(ScheduleRules.normalizeTime("24:00"))
        assertNull(ScheduleRules.normalizeTime("12:60"))
        assertEquals("工作日", ScheduleRules.normalizePlanName(" 工作日 "))
        assertNull(ScheduleRules.normalizePlanName("   "))
        assertEquals("周末 副本", ScheduleRules.duplicateName("周末"))
        val longCopy = ScheduleRules.duplicateName("一二三四五六七八九十一二三四五六七八九十")
        assertEquals(20, longCopy.length)
        assertTrue(longCopy.endsWith(" 副本"))
    }

    @Test
    fun scheduleSanitizeStoredItem_dropsBadBasicsAndSoftensBadEndTime() {
        assertNull(ScheduleRules.sanitizeStoredItem(item("bad", "25:00")))
        assertNull(ScheduleRules.sanitizeStoredItem(item("bad", "09:00", title = "   ")))
        val softened = ScheduleRules.sanitizeStoredItem(
            item("s1", "10:00", end = "09:00", colorIndex = 99, note = "  备注  ")
        )!!
        assertNull(softened.endTime)
        assertEquals(3, softened.colorIndex)
        assertEquals("备注", softened.note)
        val equalEnd = ScheduleRules.sanitizeStoredItem(item("s2", "10:00", end = "10:00"))!!
        assertNull(equalEnd.endTime)
    }

    @Test
    fun scheduleSortAndDurationFormatting() {
        val items = listOf(
            item("i1", "09:00", "10:00"),
            item("i2", "09:00", null),
            item("i4", "09:00", "09:30"),
            item("i3", "09:00", "09:30"),
            item("i5", "08:30", "09:00")
        )
        assertEquals(listOf("i5", "i2", "i3", "i4", "i1"), ScheduleRules.sortItems(items).map { it.id })

        assertEquals(30, ScheduleRules.durationMinutes("09:00", "09:30"))
        assertNull(ScheduleRules.durationMinutes("09:00", null))
        assertNull(ScheduleRules.durationMinutes("09:00", "09:00"))
        assertNull(ScheduleRules.durationMinutes("bad", "10:00"))
        assertEquals("30 分钟", ScheduleRules.formatDuration("09:00", "09:30"))
        assertEquals("1 小时", ScheduleRules.formatDuration("09:00", "10:00"))
        assertEquals("1 小时 30 分钟", ScheduleRules.formatDuration("09:00", "10:30"))
        assertNull(ScheduleRules.formatDuration("09:00", null))
        assertEquals("09:00", ScheduleRules.formatTimeRange(item("p", "09:00")))
        assertEquals("09:00 – 10:00", ScheduleRules.formatTimeRange(item("r", "09:00", "10:00")))
    }

    @Test
    fun timelineStatus_handlesRangeBoundariesAndCurrentNext() {
        val items = listOf(
            item("a", "08:00", "09:00"),
            item("b", "09:00", "10:00"),
            item("c", "10:30", "11:00")
        )
        val atStart = ScheduleRules.resolveTimelineStatus(items, LocalTime.of(9, 0))
        assertEquals(
            listOf(
                ScheduleTimelineStatus.PAST,
                ScheduleTimelineStatus.CURRENT,
                ScheduleTimelineStatus.UPCOMING
            ),
            atStart.entries.map { it.status }
        )
        assertEquals("b", atStart.current?.id)
        assertEquals("c", atStart.nextUpcoming?.id)

        // 结束时间边界：now == end 即已过去（左闭右开）
        val atEnd = ScheduleRules.resolveTimelineStatus(items, LocalTime.of(10, 0))
        assertEquals(ScheduleTimelineStatus.PAST, atEnd.entries[1].status)
        assertNull(atEnd.current)
        assertEquals("c", atEnd.nextUpcoming?.id)

        val afterAll = ScheduleRules.resolveTimelineStatus(items, LocalTime.of(11, 0))
        assertNull(afterAll.current)
        assertNull(afterAll.nextUpcoming)
        assertTrue(afterAll.entries.all { it.status == ScheduleTimelineStatus.PAST })

        val beforeAll = ScheduleRules.resolveTimelineStatus(items, LocalTime.of(7, 0))
        assertNull(beforeAll.current)
        assertEquals("a", beforeAll.nextUpcoming?.id)
        assertTrue(beforeAll.entries.all { it.status == ScheduleTimelineStatus.UPCOMING })
    }

    @Test
    fun timelineStatus_pointItemsUse15MinuteCapAndNextStartCap() {
        val points = listOf(
            item("d", "09:00"),
            item("e", "09:10"),
            item("f", "10:00")
        )
        // 09:05：d 从 09:00 起算，但被下一条 09:10 截断
        val t1 = ScheduleRules.resolveTimelineStatus(points, LocalTime.of(9, 5))
        assertEquals("d", t1.current?.id)
        assertEquals("e", t1.nextUpcoming?.id)
        assertEquals(ScheduleTimelineStatus.UPCOMING, t1.entries[1].status)

        // 09:10：d 已过期，e 接棒
        val t2 = ScheduleRules.resolveTimelineStatus(points, LocalTime.of(9, 10))
        assertEquals("d", t2.entries[0].item.id)
        assertEquals(ScheduleTimelineStatus.PAST, t2.entries[0].status)
        assertEquals("e", t2.current?.id)
        assertEquals("f", t2.nextUpcoming?.id)

        // 09:30：e 的时间点窗口（09:10 + 15 = 09:25）已过期
        val t3 = ScheduleRules.resolveTimelineStatus(points, LocalTime.of(9, 30))
        assertNull(t3.current)
        assertEquals("f", t3.nextUpcoming?.id)

        // 单条时间点：15 分钟后自动 PAST；23:55 可被 24:00 截断
        val single = listOf(item("x", "09:00"))
        assertEquals(
            ScheduleTimelineStatus.CURRENT,
            ScheduleRules.resolveTimelineStatus(single, LocalTime.of(9, 14)).entries.single().status
        )
        assertEquals(
            ScheduleTimelineStatus.PAST,
            ScheduleRules.resolveTimelineStatus(single, LocalTime.of(9, 15)).entries.single().status
        )
        val late = listOf(item("late", "23:55"))
        assertEquals(
            ScheduleTimelineStatus.CURRENT,
            ScheduleRules.resolveTimelineStatus(late, LocalTime.of(23, 59)).entries.single().status
        )
    }

    @Test
    fun activePlanAndSanitizePlans_enforceExactlyOneActivePlan() {
        val p1 = plan("p1", "周末", active = false, sortOrder = 0)
        val p2 = plan("p2", "工作日", active = true, sortOrder = 1)
        assertEquals("p2", ScheduleRules.activePlan(listOf(p1, p2))?.id)
        // 脏数据无 active 时回退第一张
        assertEquals("p1", ScheduleRules.activePlan(listOf(p1, p1.copy(id = "p3")))?.id)
        assertNull(ScheduleRules.activePlan(emptyList()))

        // 多张 active：只保留第一张 active；复制出的 inactive 表保持 inactive
        val cleanedMulti = ScheduleRules.sanitizePlans(
            listOf(
                plan("p1", "工作日", active = true, sortOrder = 0),
                plan("p2", "工作日 副本", active = true, sortOrder = 1)
            )
        )
        assertEquals(listOf(true, false), cleanedMulti.map { it.isActive })
        assertEquals("p1", ScheduleRules.activePlan(cleanedMulti)?.id)

        // 没有任何 active：第一张自动生效
        val cleanedNone = ScheduleRules.sanitizePlans(listOf(p1, p2.copy(isActive = false)))
        assertEquals(listOf(true, false), cleanedNone.map { it.isActive })
        assertTrue(ScheduleRules.sanitizePlans(emptyList()).isEmpty())
    }

    @Test
    fun sanitizePlans_deduplicatesIdsAndDropsInvalidItemsAcrossPlans() {
        val raw = listOf(
            plan(
                id = " p1 ",
                name = " 工作日 ",
                active = true,
                items = listOf(
                    item("i1", "09:00", "10:00", title = " 晨学 ", planId = "hacked", colorIndex = 99),
                    item("i1", "11:00", title = "重复条目"),
                    item("bad", "25:00", title = "坏开始"),
                    item("i2", "12:00", "11:00", title = "倒挂", note = "  ")
                )
            ),
            plan(id = "p1", name = "重复表", active = true),
            plan(
                id = "p2",
                name = "周末",
                active = true,
                items = listOf(
                    item("i1", "12:00", planId = "p2"),
                    item("i3", "08:00", "09:00", title = "早读", planId = "p2", remind = true)
                )
            ),
            plan(id = "p3", name = "   ", active = true)
        )
        val cleaned = ScheduleRules.sanitizePlans(raw)
        assertEquals(listOf("p1", "p2"), cleaned.map { it.id })
        assertEquals(listOf(true, false), cleaned.map { it.isActive })
        assertEquals("工作日", cleaned[0].name)
        assertEquals(listOf("i1", "i2"), cleaned[0].items.map { it.id })
        val firstItem = cleaned[0].items[0]
        assertEquals("p1", firstItem.planId)
        assertEquals("晨学", firstItem.title)
        assertEquals(3, firstItem.colorIndex)
        assertNull(cleaned[0].items[1].endTime)
        assertNull(cleaned[0].items[1].note)
        // 跨表重复 id 的 i1 被丢弃，周末表只保留 i3
        assertEquals(listOf("i3"), cleaned[1].items.map { it.id })
        assertEquals("p2", cleaned[1].items.single().planId)
        assertTrue(cleaned[1].items.single().remindEnabled)
    }

    @Test
    fun scheduleReminderRules_onlyActivePlanEligibleItemsParticipate() {
        val plans = listOf(
            plan(
                id = "p1",
                name = "工作日",
                active = true,
                items = listOf(
                    item("r1", "10:00", remind = true),
                    item("r2", "08:00", remind = true),
                    item("r3", "09:00", remind = false),
                    item("bad", "25:00", remind = true)
                )
            ),
            plan(
                id = "p2",
                name = "周末",
                active = false,
                items = listOf(item("r4", "07:00", planId = "p2", remind = true))
            )
        )
        // 仅当前生效表、开启提醒、开始时间合法，且按时间升序
        assertEquals(listOf("r2", "r1"), ScheduleReminderRules.eligibleItems(plans, remindersEnabled = true).map { it.id })
        assertTrue(ScheduleReminderRules.eligibleItems(plans, remindersEnabled = false).isEmpty())
        assertTrue(ScheduleReminderRules.eligibleItems(emptyList(), remindersEnabled = true).isEmpty())

        // 到点触发校验：非生效表条目 / 未开启提醒 / 不存在 均返回 null
        assertEquals("r1", ScheduleReminderRules.activeRemindItem(plans, "r1")?.id)
        assertNull(ScheduleReminderRules.activeRemindItem(plans, "r3"))
        assertNull(ScheduleReminderRules.activeRemindItem(plans, "r4"))
        assertNull(ScheduleReminderRules.activeRemindItem(plans, "missing"))

        val zone = ZoneId.of("Asia/Shanghai")
        val r2 = plans[0].items.first { it.id == "r2" }
        val reference = LocalDateTime.of(2026, 12, 19, 7, 30)
        assertEquals(
            LocalDateTime.of(2026, 12, 19, 8, 0).atZone(zone).toInstant().toEpochMilli(),
            ScheduleReminderRules.nextTriggerMillis(r2, reference, zone)
        )
        // 恰好到点后自动顺延到次日
        assertEquals(
            LocalDateTime.of(2026, 12, 20, 8, 0).atZone(zone).toInstant().toEpochMilli(),
            ScheduleReminderRules.nextTriggerMillis(r2, LocalDateTime.of(2026, 12, 19, 8, 0), zone)
        )
        assertNull(ScheduleReminderRules.nextTriggerMillis(item("bad", "25:00", remind = true), reference, zone))
    }

    @Test
    fun scheduleReminderRules_encodeDecodeAndStaleIds() {
        val raw = mapOf(
            "s1" to 1_800_000_000_000L,
            "s:2" to 1_800_000_060_000L
        )
        val encoded = raw.map { (id, trigger) -> ScheduleReminderRules.encodeEntry(id, trigger) }.toSet()
        val decoded = ScheduleReminderRules.decodeEntries(
            encoded + setOf("broken", "|1", "id|not-a-number", "id|0", "id|-5", " |1")
        )
        assertEquals(raw, decoded)

        assertEquals(
            setOf("old1", "old2"),
            ScheduleReminderRules.staleIds(
                previousIds = setOf("old1", "keep", "old2"),
                desiredIds = setOf("keep", "fresh")
            )
        )
        assertTrue(ScheduleReminderRules.staleIds(setOf("a"), setOf("a")).isEmpty())
    }

    // ---------- 备份 schema 7 日程表往返、脏数据兼容与旧备份 ----------

    @Test
    fun backupCodec_schema7_roundTripsSchedulePlans() {
        assertEquals(8, BackupCodec.SCHEMA_VERSION)
        val workday = plan(
            id = "p-work",
            name = " 工作日 ",
            active = true,
            sortOrder = 0,
            items = listOf(
                item("i2", "14:00", "15:30", title = "下午专注", planId = "p-work", colorIndex = 2, remind = true, note = "图书馆"),
                item("i1", "09:00", "10:00", title = "晨间学习", planId = "p-work")
            )
        )
        val weekend = plan(
            id = "p-weekend",
            name = "周末",
            active = false,
            sortOrder = 1,
            items = listOf(item("i3", "10:00", title = "睡到自然醒", planId = "p-weekend", colorIndex = 5))
        )
        val raw = BackupCodec.encode(
            tasks = emptyList(),
            countdowns = emptyList(),
            focusSessions = emptyList(),
            appVersion = "0.9.1",
            exportedAt = Instant.parse("2026-12-19T02:00:00Z"),
            schedulePlans = listOf(workday, weekend)
        )
        val root = JSONObject(raw)
        assertEquals(8, root.getInt("schemaVersion"))
        assertEquals("0.9.1", root.getString("appVersion"))
        val plansJson = root.getJSONArray("schedulePlans")
        assertEquals(2, plansJson.length())
        val workJson = plansJson.getJSONObject(0)
        assertEquals("p-work", workJson.getString("id"))
        assertEquals("工作日", workJson.getString("name"))
        assertTrue(workJson.getBoolean("isActive"))
        val workItems = workJson.getJSONArray("items")
        assertEquals(listOf("i1", "i2"), (0 until workItems.length()).map { workItems.getJSONObject(it).getString("id") })
        assertEquals("10:00", workItems.getJSONObject(0).getString("endTime"))
        assertTrue(workItems.getJSONObject(0).isNull("note"))
        assertEquals("14:00", workItems.getJSONObject(1).getString("startTime"))
        assertEquals("图书馆", workItems.getJSONObject(1).getString("note"))
        assertTrue(workItems.getJSONObject(1).getBoolean("remindEnabled"))

        val decoded = BackupCodec.decode(raw)
        assertEquals(8, decoded.schemaVersion)
        assertEquals(2, decoded.schedulePlanCount)
        assertEquals(listOf("p-work", "p-weekend"), decoded.schedulePlans.map { it.id })
        assertEquals(listOf(true, false), decoded.schedulePlans.map { it.isActive })
        assertEquals("工作日", decoded.schedulePlans[0].name)
        assertEquals(listOf("i1", "i2"), decoded.schedulePlans[0].items.map { it.id })
        assertEquals(workday.items.first { it.id == "i2" }, decoded.schedulePlans[0].items[1])
        assertEquals("周末", decoded.schedulePlans[1].name)
        assertEquals("i3", decoded.schedulePlans[1].items.single().id)
        assertEquals(5, decoded.schedulePlans[1].items.single().colorIndex)
    }

    @Test
    fun backupCodec_schema7_decodeSanitizesDirtySchedulePlans() {
        val raw = """
            {
              "schemaVersion": 7,
              "appVersion": "0.9.1",
              "tasks": [],
              "schedulePlans": [
                {
                  "id": " p1 ",
                  "name": " 工作日 ",
                  "sortOrder": 0,
                  "isActive": true,
                  "items": [
                    {"id": "a", "planId": "hacked", "title": " 晨学 ", "startTime": "9:05", "endTime": "10:00", "note": "   ", "colorIndex": 99, "remindEnabled": true},
                    {"id": "a", "planId": "p1", "title": "重复", "startTime": "11:00"},
                    {"id": "b", "planId": "p1", "title": "坏开始", "startTime": "25:00"},
                    {"id": "c", "planId": "p1", "title": "倒挂", "startTime": "10:00", "endTime": "09:00"}
                  ]
                },
                {
                  "id": "p1",
                  "name": "重复表",
                  "items": []
                },
                {
                  "id": "p2",
                  "name": " 周末 ",
                  "isActive": true,
                  "items": [
                    {"id": "a", "planId": "p2", "title": "跨表重复ID", "startTime": "12:00"},
                    {"id": "d", "planId": "p2", "title": "午休", "startTime": "12:00", "endTime": "13:00"}
                  ]
                }
              ]
            }
        """.trimIndent()
        val decoded = BackupCodec.decode(raw)
        assertEquals(listOf("p1", "p2"), decoded.schedulePlans.map { it.id })
        // 多张 active 只保留第一张，第二张降为常驻外状态
        assertEquals(listOf(true, false), decoded.schedulePlans.map { it.isActive })
        assertEquals("工作日", decoded.schedulePlans[0].name)
        assertEquals(listOf("a", "c"), decoded.schedulePlans[0].items.map { it.id })
        val first = decoded.schedulePlans[0].items[0]
        assertEquals("p1", first.planId)
        assertEquals("晨学", first.title)
        assertEquals("09:05", first.startTime)
        assertEquals("10:00", first.endTime)
        assertNull(first.note)
        assertEquals(3, first.colorIndex)
        assertTrue(first.remindEnabled)
        // 结束时间不晚于开始时间时温和回退为时间点
        assertNull(decoded.schedulePlans[0].items[1].endTime)
        // 跨表重复条目 id 被丢弃
        assertEquals(listOf("d"), decoded.schedulePlans[1].items.map { it.id })
        assertEquals("周末", decoded.schedulePlans[1].name)
    }

    @Test
    fun backupCodec_legacySchemas1To6DefaultSchedulePlansToEmpty() {
        for (version in 1..6) {
            val raw = """{"schemaVersion":$version,"appVersion":"0.8.2","tasks":[]}"""
            val decoded = BackupCodec.decode(raw)
            assertEquals(version, decoded.schemaVersion)
            assertTrue("schema $version 旧备份应默认没有日程表", decoded.schedulePlans.isEmpty())
            assertEquals(0, decoded.schedulePlanCount)
        }
    }

    @Test
    fun backupReminderRules_countsSchedulePlansAsBackupWorthyData() {
        assertFalse(BackupReminderRules.hasEnoughData(taskCount = 0, checkInCount = 0, schedulePlanCount = 2))
        assertTrue(BackupReminderRules.hasEnoughData(taskCount = 0, checkInCount = 0, schedulePlanCount = 3))
        assertTrue(
            BackupReminderRules.hasEnoughData(
                taskCount = 0,
                checkInCount = 0,
                tempTodoCount = 1,
                countdownCount = 1,
                schedulePlanCount = 1
            )
        )
        assertEquals(
            3,
            BackupReminderRules.MIN_DATA_COUNT_FOR_REMINDER
        )
        val backup = BackupCodec.decode("""{"schemaVersion":7,"appVersion":"0.9.1","tasks":[],"schedulePlans":[]}""")
        assertEquals(0, backup.schedulePlanCount)
        assertEquals(7, backup.schemaVersion)
    }
}