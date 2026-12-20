package com.example.dakadaka

import com.example.dakadaka.ui.DockSummonRules
import com.example.dakadaka.ui.NavigationDockRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.8.2 纯逻辑单测：首页概览卡进入的数据回顾二级页也允许临时召唤导航。 */
class V82LogicTest {

    @Test
    fun rootTabs_remainDockCapable() {
        val rootTabs = listOf(
            Screen.Home,
            Screen.Schedule,
            Screen.Pomodoro(null),
            Screen.Countdowns,
            Screen.Stats,
            Screen.Settings
        )
        rootTabs.forEach { screen ->
            assertTrue("栈根一级页 $screen 应允许导航", NavigationDockRules.isDockCapable(screen, 1))
            val allowed = NavigationDockRules.isDockVisible(
                screen,
                atRootTab = NavigationDockRules.isDockCapable(screen, 1),
                pomodoroRunning = false
            )
            assertTrue("栈根一级页 $screen 应允许召唤", allowed)
        }
    }

    @Test
    fun statsReviewSubpage_isDockCapableForTemporarySummon() {
        // 首页概览卡 → 数据回顾：返回栈 [Home, Stats]，深度 2
        assertTrue(NavigationDockRules.isDockCapable(Screen.Stats, 2))
        val allowed = NavigationDockRules.isDockVisible(
            Screen.Stats,
            atRootTab = NavigationDockRules.isDockCapable(Screen.Stats, 2),
            pomodoroRunning = false
        )
        assertTrue("数据回顾二级页应允许临时召唤鹦鹉圆钮", allowed)
        // 自动召唤后可见；10 秒无操作自动收回的规则不变
        assertTrue(DockSummonRules.isDockVisible(allowed, summoned = true))
        assertFalse(DockSummonRules.isDockVisible(allowed, summoned = false))
        assertEquals(10_000L, DockSummonRules.autoHideDelayMs(afterTabSwitch = false))
        // 从二级页切走 Tab 后仍维持 5 秒停留
        assertEquals(5_000L, DockSummonRules.autoHideDelayMs(afterTabSwitch = true))
    }

    @Test
    fun otherSecondaryPages_areNotDockCapable() {
        listOf(
            Screen.TaskDetail("task-1"),
            Screen.Pomodoro("task-1"),
            Screen.PausedTasks,
            Screen.Home,
            Screen.Countdowns,
            Screen.Settings
        ).forEach { screen ->
            assertFalse("二级页 $screen 不应允许导航", NavigationDockRules.isDockCapable(screen, 2))
        }
        // 带 taskId 的专注页即使在栈根也不是一级 Tab
        assertFalse(NavigationDockRules.isDockCapable(Screen.Pomodoro("task-1"), 1))
        // 二级页的「数据回顾」仍受番茄钟沉浸规则约束（当前页不是番茄钟，因此不触发；保留原规则一致性）
        assertFalse(NavigationDockRules.isPomodoroImmersive(Screen.Stats, pomodoroRunning = true))
    }
}