package com.example.dakadaka

import com.example.dakadaka.ui.DockSummonRules
import com.example.dakadaka.ui.NavigationDockRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.7.3 纯逻辑单测：切换一级页面后 5-Tab 悬浮导航停留 5 秒再消失。 */
class V73LogicTest {

    @Test
    fun switchLinger_isFiveSeconds() {
        assertEquals(5_000L, DockSummonRules.SWITCH_LINGER_MS)
        assertEquals(5_000L, DockSummonRules.autoHideDelayMs(afterTabSwitch = true))
    }

    @Test
    fun summonAutoHide_remainsTenSeconds() {
        assertEquals(10_000L, DockSummonRules.AUTO_HIDE_MS)
        assertEquals(10_000L, DockSummonRules.autoHideDelayMs(afterTabSwitch = false))
    }

    @Test
    fun switchLinger_isShorterThanSummonAutoHide() {
        assertTrue(DockSummonRules.SWITCH_LINGER_MS < DockSummonRules.AUTO_HIDE_MS)
    }

    @Test
    fun switchedNav_staysVisibleWithinFiveSeconds_andStillRespectsImmersive() {
        // 刚切换页面：导航仍处于召唤态，只要当前一级页允许显示就继续可见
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
            assertTrue("切换一级页后 $screen 的导航应继续保留", DockSummonRules.isDockVisible(allowed, summoned = true))
        }
        // 若切到运行中的番茄钟页：沉浸规则优先，立刻隐藏而不是等 5 秒
        val immersiveAllowed = NavigationDockRules.isDockVisible(Screen.Pomodoro(null), atRootTab = true, pomodoroRunning = true)
        assertFalse(immersiveAllowed)
        assertFalse(DockSummonRules.isDockVisible(immersiveAllowed, summoned = true))
    }
}