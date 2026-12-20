package com.example.dakadaka

import com.example.dakadaka.data.TimeSlot
import com.example.dakadaka.ui.NavigationDockRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.7.1 纯逻辑单测：一级页面判定（v0.9.1 起扩展为 6 Tab）、番茄钟沉浸隐藏、首页时段筛选兜底。 */
class V71LogicTest {

    // ---------- 1. 一级 Tab 根路由（v0.9.1：新增日程，共 6 个） ----------

    @Test
    fun rootTab_recognizesSixPrimaryTabs() {
        assertTrue(NavigationDockRules.isRootTab(Screen.Home))
        assertTrue(NavigationDockRules.isRootTab(Screen.Schedule))
        assertTrue(NavigationDockRules.isRootTab(Screen.Pomodoro(null)))
        assertTrue(NavigationDockRules.isRootTab(Screen.Countdowns))
        assertTrue(NavigationDockRules.isRootTab(Screen.Stats))
        assertTrue(NavigationDockRules.isRootTab(Screen.Settings))
    }

    @Test
    fun rootTab_rejectsSecondaryPagesAndTaskBoundPomodoro() {
        assertFalse(NavigationDockRules.isRootTab(Screen.TaskDetail("task-1")))
        assertFalse(NavigationDockRules.isRootTab(Screen.Pomodoro("task-1")))
        assertFalse(NavigationDockRules.isRootTab(Screen.PausedTasks))
    }

    // ---------- 2. 番茄钟沉浸隐藏：仅番茄钟页 + 运行态才隐藏 ----------

    @Test
    fun pomodoroImmersive_onlyOnPomodoroScreenWhileRunning() {
        // 番茄钟页（一级专注 Tab）倒计时运行中：沉浸隐藏导航
        assertTrue(NavigationDockRules.isPomodoroImmersive(Screen.Pomodoro(null), pomodoroRunning = true))
        assertFalse(NavigationDockRules.isDockVisible(Screen.Pomodoro(null), atRootTab = true, pomodoroRunning = true))

        // 番茄钟页已暂停 / 未开始：照常显示导航触发钮
        assertFalse(NavigationDockRules.isPomodoroImmersive(Screen.Pomodoro(null), pomodoroRunning = false))
        assertTrue(NavigationDockRules.isDockVisible(Screen.Pomodoro(null), atRootTab = true, pomodoroRunning = false))

        // 带 taskId 的二级番茄钟页：本身不是根路由，导航不显示；也不与沉浸判定互相干扰
        assertTrue(NavigationDockRules.isPomodoroImmersive(Screen.Pomodoro("task-1"), pomodoroRunning = true))
        assertFalse(NavigationDockRules.isDockVisible(Screen.Pomodoro("task-1"), atRootTab = false, pomodoroRunning = true))
        assertFalse(NavigationDockRules.isDockVisible(Screen.Pomodoro("task-1"), atRootTab = false, pomodoroRunning = false))
    }

    @Test
    fun pomodoroRunningInBackground_doesNotHideDockOnOtherRootTabs() {
        val otherRootTabs = listOf(
            Screen.Home,
            Screen.Schedule,
            Screen.Countdowns,
            Screen.Stats,
            Screen.Settings
        )
        otherRootTabs.forEach { screen ->
            assertFalse(
                "后台挂着番茄钟不应影响 $screen 的导航显示",
                NavigationDockRules.isPomodoroImmersive(screen, pomodoroRunning = true)
            )
            assertTrue(NavigationDockRules.isDockVisible(screen, atRootTab = true, pomodoroRunning = true))
        }
        // 非根路由任何时候都不显示导航（返回键 / 二级页场景）
        assertFalse(NavigationDockRules.isDockVisible(Screen.Home, atRootTab = false, pomodoroRunning = false))
    }

    // ---------- 3. 首页时段筛选兜底 ----------

    @Test
    fun slotFilter_resetsToAllWhenNoSlotTasks() {
        assertNull(NavigationDockRules.resolveEffectiveSlotFilter(isSorting = false, hasSlotTasks = false, selected = TimeSlot.MORNING))
        assertNull(NavigationDockRules.resolveEffectiveSlotFilter(isSorting = false, hasSlotTasks = false, selected = TimeSlot.EVENING))
        assertNull(NavigationDockRules.resolveEffectiveSlotFilter(isSorting = false, hasSlotTasks = false, selected = TimeSlot.ANYTIME))
        assertNull(NavigationDockRules.resolveEffectiveSlotFilter(isSorting = false, hasSlotTasks = false, selected = null))
    }

    @Test
    fun slotFilter_resetsToAllWhileSorting() {
        assertNull(NavigationDockRules.resolveEffectiveSlotFilter(isSorting = true, hasSlotTasks = true, selected = TimeSlot.MORNING))
        assertNull(NavigationDockRules.resolveEffectiveSlotFilter(isSorting = true, hasSlotTasks = true, selected = TimeSlot.EVENING))
        assertNull(NavigationDockRules.resolveEffectiveSlotFilter(isSorting = true, hasSlotTasks = true, selected = TimeSlot.ANYTIME))
        assertNull(NavigationDockRules.resolveEffectiveSlotFilter(isSorting = true, hasSlotTasks = false, selected = TimeSlot.MORNING))
    }

    @Test
    fun slotFilter_keepsSelectionWhenSlotTasksExistAndNotSorting() {
        assertEquals(
            TimeSlot.MORNING,
            NavigationDockRules.resolveEffectiveSlotFilter(isSorting = false, hasSlotTasks = true, selected = TimeSlot.MORNING)
        )
        assertEquals(
            TimeSlot.EVENING,
            NavigationDockRules.resolveEffectiveSlotFilter(isSorting = false, hasSlotTasks = true, selected = TimeSlot.EVENING)
        )
        assertEquals(
            TimeSlot.ANYTIME,
            NavigationDockRules.resolveEffectiveSlotFilter(isSorting = false, hasSlotTasks = true, selected = TimeSlot.ANYTIME)
        )
        assertNull(NavigationDockRules.resolveEffectiveSlotFilter(isSorting = false, hasSlotTasks = true, selected = null))
    }
}