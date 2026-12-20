package com.example.dakadaka

import com.example.dakadaka.ui.DockSummonRules
import com.example.dakadaka.ui.DockSummonTapOutcome
import com.example.dakadaka.ui.DockSummonTapState
import com.example.dakadaka.ui.NavigationDockRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.7.2 纯逻辑单测：左上角标题三连击召唤鹦鹉圆钮、提示文案、10 秒自动收回常量与默认隐藏。 */
class V72LogicTest {

    // ---------- 1. 三连击累计与底部提示 ----------

    @Test
    fun firstTap_showsRemainingTwoHint() {
        val (state, outcome) = DockSummonRules.onTap(DockSummonTapState(), 1_000L)
        assertEquals(1, state.taps)
        assertEquals(1_000L, state.lastTapAtMs)
        assertTrue(outcome is DockSummonTapOutcome.Counting)
        val counting = outcome as DockSummonTapOutcome.Counting
        assertEquals(2, counting.remaining)
        assertEquals("再点 2 次打开导航", counting.hint)
    }

    @Test
    fun secondTapWithinWindow_showsRemainingOneHint() {
        val (afterFirst, _) = DockSummonRules.onTap(DockSummonTapState(), 1_000L)
        val (afterSecond, outcome) = DockSummonRules.onTap(afterFirst, 1_400L)
        assertEquals(2, afterSecond.taps)
        assertEquals(1_400L, afterSecond.lastTapAtMs)
        assertTrue(outcome is DockSummonTapOutcome.Counting)
        val counting = outcome as DockSummonTapOutcome.Counting
        assertEquals(1, counting.remaining)
        assertEquals("再点 1 次打开导航", counting.hint)
    }

    @Test
    fun thirdTapWithinWindow_summonsAndResetsProgress() {
        var state = DockSummonTapState()
        val first = DockSummonRules.onTap(state, 1_000L)
        state = first.first
        val second = DockSummonRules.onTap(state, 1_600L)
        state = second.first
        val third = DockSummonRules.onTap(state, 2_200L)
        assertEquals(DockSummonTapOutcome.Summoned, third.second)
        // 召唤成功后连击进度清零，下一轮可以重新从 1 开始
        assertEquals(DockSummonTapState(), third.first)

        val nextCycle = DockSummonRules.onTap(third.first, 3_000L)
        val nextCounting = nextCycle.second as DockSummonTapOutcome.Counting
        assertEquals(2, nextCounting.remaining)
        assertEquals("再点 2 次打开导航", nextCounting.hint)
    }

    // ---------- 2. 超时 / 边界重置 ----------

    @Test
    fun tapGapOverWindow_restartsFromOne() {
        val (afterFirst, _) = DockSummonRules.onTap(DockSummonTapState(), 1_000L)
        // 超过 1500ms 才点第二下：不算连击，重新从第 1 下算起
        val (afterSecond, outcome) = DockSummonRules.onTap(afterFirst, 2_501L)
        assertEquals(1, afterSecond.taps)
        assertEquals(2_501L, afterSecond.lastTapAtMs)
        val counting = outcome as DockSummonTapOutcome.Counting
        assertEquals(2, counting.remaining)
        assertEquals("再点 2 次打开导航", counting.hint)
    }

    @Test
    fun tapGapExactlyAtWindowBoundary_stillCounts() {
        val (afterFirst, _) = DockSummonRules.onTap(DockSummonTapState(), 1_000L)
        val (afterSecond, outcome) = DockSummonRules.onTap(afterFirst, 2_500L)
        assertEquals(2, afterSecond.taps)
        assertEquals(1, (outcome as DockSummonTapOutcome.Counting).remaining)
    }

    @Test
    fun threeSlowTaps_neverSummon() {
        var state = DockSummonTapState()
        var outcome: DockSummonTapOutcome? = null
        val times = listOf(0L, 2_000L, 4_000L, 6_000L)
        times.forEach { now ->
            val result = DockSummonRules.onTap(state, now)
            state = result.first
            outcome = result.second
            assertEquals(1, state.taps)
            assertEquals(2, (result.second as DockSummonTapOutcome.Counting).remaining)
        }
        assertTrue(outcome is DockSummonTapOutcome.Counting)
    }

    @Test
    fun clockGoingBackward_restartsSafely() {
        val (afterFirst, _) = DockSummonRules.onTap(DockSummonTapState(), 5_000L)
        val (afterSecond, outcome) = DockSummonRules.onTap(afterFirst, 1_000L)
        assertEquals(1, afterSecond.taps)
        assertEquals(2, (outcome as DockSummonTapOutcome.Counting).remaining)
    }

    // ---------- 3. 自动收回 10 秒与提示文案 ----------

    @Test
    fun autoHideWindow_isTenSeconds() {
        // v0.9.1：去掉圆钮与「鹦鹉来啦」提示，文案正式化为导航相关表述
        assertEquals(10_000L, DockSummonRules.AUTO_HIDE_MS)
        assertEquals(3, DockSummonRules.REQUIRED_TAPS)
        assertEquals(1_500L, DockSummonRules.TAP_WINDOW_MS)
        assertEquals("专注计时中，暂停或结束后可切换页面", DockSummonRules.immersiveHint())
        assertEquals("再点 2 次打开导航", DockSummonRules.countingHint(2))
        assertEquals("再点 1 次打开导航", DockSummonRules.countingHint(1))
        assertEquals(84, DockSummonRules.DOCK_INSET_DP)
    }

    // ---------- 4. 默认隐藏：未召唤绝不显示，只有一级页允许时召唤才出现 ----------

    @Test
    fun dockHiddenByDefault_andShownOnlyWhenSummonedOnAllowedTab() {
        assertFalse(DockSummonRules.isDockVisible(allowedByNavigation = true, summoned = false))
        assertFalse(DockSummonRules.isDockVisible(allowedByNavigation = false, summoned = false))
        assertTrue(DockSummonRules.isDockVisible(allowedByNavigation = true, summoned = true))
        assertFalse(DockSummonRules.isDockVisible(allowedByNavigation = false, summoned = true))
    }

    @Test
    fun summonOnEachPrimaryTab_allowedUnlessPomodoroRunning() {
        val tabs = listOf(
            Screen.Home,
            Screen.Schedule,
            Screen.Pomodoro(null),
            Screen.Countdowns,
            Screen.Stats,
            Screen.Settings
        )
        tabs.forEach { screen ->
            val allowed = NavigationDockRules.isDockVisible(screen, atRootTab = true, pomodoroRunning = false)
            assertTrue("一级页 $screen 应允许召唤", allowed)
            assertTrue(DockSummonRules.isDockVisible(allowed, summoned = true))
        }
        // 番茄钟页倒计时运行中：保持沉浸，不可召唤
        val immersiveAllowed = NavigationDockRules.isDockVisible(Screen.Pomodoro(null), atRootTab = true, pomodoroRunning = true)
        assertFalse(immersiveAllowed)
        assertFalse(DockSummonRules.isDockVisible(immersiveAllowed, summoned = true))
        // 二级页 / 带 taskId 的专注页：不参与召唤
        listOf(Screen.TaskDetail("t1"), Screen.Pomodoro("t1"), Screen.PausedTasks).forEach { screen ->
            assertFalse(NavigationDockRules.isRootTab(screen))
        }
    }
}