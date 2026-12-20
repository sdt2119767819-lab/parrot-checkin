package com.example.dakadaka

import com.example.dakadaka.data.settings.AppSettings
import com.example.dakadaka.pomodoro.PomodoroActionReceiver
import com.example.dakadaka.pomodoro.PomodoroManager
import com.example.dakadaka.pomodoro.PomodoroService
import com.example.dakadaka.pomodoro.PomodoroWatchdogRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.9.4 纯逻辑单测：精准结算哨兵规则、双路径到点动作隔离与极简模式偏好字段。 */
class V94LogicTest {

    // ---------- 1. PomodoroWatchdogRules.nextSleepMillis ----------

    @Test
    fun nextSleepMillis_alreadyExpiredReturnsZero() {
        assertEquals(0L, PomodoroWatchdogRules.nextSleepMillis(0L))
        assertEquals(0L, PomodoroWatchdogRules.nextSleepMillis(-1L))
        assertEquals(0L, PomodoroWatchdogRules.nextSleepMillis(-5_000L))
    }

    @Test
    fun nextSleepMillis_precisionWindowUsesExactRemaining() {
        assertEquals(1L, PomodoroWatchdogRules.nextSleepMillis(1L))
        assertEquals(999L, PomodoroWatchdogRules.nextSleepMillis(999L))
        assertEquals(5_000L, PomodoroWatchdogRules.nextSleepMillis(5_000L))
        assertEquals(9_999L, PomodoroWatchdogRules.nextSleepMillis(9_999L))
        assertEquals(10_000L, PomodoroWatchdogRules.nextSleepMillis(10_000L))
    }

    @Test
    fun nextSleepMillis_beyondPrecisionWindowCapsAndKeepsFiveSecondBuffer() {
        // 10 秒零 1 毫秒：剩余 - 5 秒 = 5001ms，小于 10 秒上限，取 5001
        assertEquals(5_001L, PomodoroWatchdogRules.nextSleepMillis(10_001L))
        // 12 秒：12000 - 5000 = 7000，精准落在剩 5 秒处
        assertEquals(7_000L, PomodoroWatchdogRules.nextSleepMillis(12_000L))
        // 15 秒及以上：差值 >= 10 秒，封顶 10 秒轮询一次
        assertEquals(10_000L, PomodoroWatchdogRules.nextSleepMillis(15_000L))
        assertEquals(10_000L, PomodoroWatchdogRules.nextSleepMillis(15_001L))
        assertEquals(10_000L, PomodoroWatchdogRules.nextSleepMillis(60_000L))
        assertEquals(10_000L, PomodoroWatchdogRules.nextSleepMillis(25 * 60_000L))
    }

    @Test
    fun nextSleepMillis_iterativeCountdownConvergesToZeroWithoutOvershoot() {
        // 模拟哨兵从 25 分钟开始循环：每次睡眠后剩余时间按规则递减，最终必须精准落 0 且永不为负
        var remaining = 25 * 60_000L
        var rounds = 0
        while (remaining > 0L) {
            val sleep = PomodoroWatchdogRules.nextSleepMillis(remaining)
            assertTrue("第 $rounds 轮睡眠应大于 0", sleep > 0L)
            assertTrue("第 $rounds 轮睡眠不得超过剩余时间", sleep <= remaining)
            remaining -= sleep
            rounds++
            assertTrue("收敛轮数异常：$rounds", rounds < 400)
        }
        assertEquals(0L, remaining)
        assertTrue("最后阶段应进入精准窗口并按实际剩余毫秒结算", rounds > 1)
        assertTrue(PomodoroWatchdogRules.isExpired(true, endAtMillis = 100_000L, nowMillis = 100_000L))
    }

    // ---------- 2. PomodoroWatchdogRules.isExpired ----------

    @Test
    fun isExpired_runningAndNotYetDueIsFalse() {
        assertFalse(PomodoroWatchdogRules.isExpired(true, endAtMillis = 1_000L, nowMillis = 0L))
        assertFalse(PomodoroWatchdogRules.isExpired(true, endAtMillis = 1_000L, nowMillis = 999L))
    }

    @Test
    fun isExpired_runningAtOrAfterEndIsTrue() {
        assertTrue(PomodoroWatchdogRules.isExpired(true, endAtMillis = 1_000L, nowMillis = 1_000L))
        assertTrue(PomodoroWatchdogRules.isExpired(true, endAtMillis = 1_000L, nowMillis = 1_001L))
        assertTrue(PomodoroWatchdogRules.isExpired(running = true, endAtMillis = 1_000L, nowMillis = 99_999L))
    }

    @Test
    fun isExpired_pausedOrMissingEndNeverExpires() {
        assertFalse(PomodoroWatchdogRules.isExpired(running = false, endAtMillis = 1_000L, nowMillis = 50_000L))
        assertFalse(PomodoroWatchdogRules.isExpired(running = true, endAtMillis = 0L, nowMillis = 50_000L))
        assertFalse(PomodoroWatchdogRules.isExpired(running = true, endAtMillis = -1L, nowMillis = 50_000L))
    }

    // ---------- 3. 双路径到点动作与请求码隔离 ----------

    @Test
    fun finishServiceAndBackupBroadcastActionsAreDistinct() {
        assertTrue(PomodoroService.ACTION_FINISH.isNotBlank())
        assertTrue(PomodoroActionReceiver.ACTION_FINISH.isNotBlank())
        assertNotEquals(PomodoroService.ACTION_FINISH, PomodoroActionReceiver.ACTION_FINISH)
        assertTrue(PomodoroService.ACTION_FINISH.contains("POMODORO_FINISH_SERVICE"))
    }

    @Test
    fun finishServiceAndBackupBroadcastRequestCodesAreDistinct() {
        assertTrue(PomodoroManager.FINISH_SERVICE_REQUEST_CODE != 0)
        assertTrue(PomodoroManager.FINISH_REQUEST_CODE != 0)
        assertNotEquals(PomodoroManager.FINISH_SERVICE_REQUEST_CODE, PomodoroManager.FINISH_REQUEST_CODE)
    }

    @Test
    fun finishServiceAndBackupBroadcastDataUrisAreDistinct() {
        assertTrue(PomodoroManager.FINISH_SERVICE_DATA.isNotBlank())
        assertTrue(PomodoroManager.FINISH_BROADCAST_DATA.isNotBlank())
        assertNotEquals(PomodoroManager.FINISH_SERVICE_DATA, PomodoroManager.FINISH_BROADCAST_DATA)
    }

    // ---------- 4. 极简模式偏好默认值与数据流字段切换 ----------

    @Test
    fun appSettings_minimalModeDefaultsToFalse() {
        val defaults = AppSettings()
        assertFalse("极简模式默认必须关闭", defaults.minimalMode)
        assertTrue(defaults.hapticEnabled)
    }

    @Test
    fun appSettings_copyMinimalModeTruePreservesOtherFieldsAndOriginal() {
        val original = AppSettings()
        val minimal = original.copy(minimalMode = true)
        assertTrue(minimal.minimalMode)
        assertFalse("copy 不应修改原实例", original.minimalMode)
        assertEquals(original.themeMode, minimal.themeMode)
        assertEquals(original.hapticEnabled, minimal.hapticEnabled)
        assertEquals(original.dockAlwaysVisible, minimal.dockAlwaysVisible)
        assertEquals(original.remindersEnabled, minimal.remindersEnabled)
        assertEquals(original.lastBackupAtMillis, minimal.lastBackupAtMillis)

        val toggledBack = minimal.copy(minimalMode = false)
        assertFalse(toggledBack.minimalMode)
        assertTrue(minimal.minimalMode)
    }

    @Test
    fun appSettings_copyOtherFieldKeepsMinimalModeValue() {
        val minimal = AppSettings().copy(minimalMode = true)
        val hapticChanged = minimal.copy(hapticEnabled = !minimal.hapticEnabled)
        assertTrue("切换其它设置不得丢失极简模式", hapticChanged.minimalMode)
        val dockChanged = minimal.copy(hideBottomDock = true)
        assertTrue(dockChanged.minimalMode)
        assertFalse(dockChanged.dockAlwaysVisible)
        assertFalse("copy 不应修改原实例", minimal.hideBottomDock)
    }
}