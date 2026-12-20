package com.example.dakadaka

import com.example.dakadaka.data.settings.AppSettings
import com.example.dakadaka.pomodoro.PomodoroNotifier
import com.example.dakadaka.system.OemBrand
import com.example.dakadaka.system.OemKeepAlive
import com.example.dakadaka.system.PermissionOnboardingRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.9.7 纯逻辑单测：首启权限引导规则、底部导航默认常驻、通知音量渠道升级、6 参就绪判定。 */
class V97LogicTest {

    // ---------- 1. 首启核心权限引导规则 ----------

    @Test
    fun shouldShowOnboarding_onlyWhenLoadedNotDoneAndNotAllReady() {
        assertTrue(PermissionOnboardingRules.shouldShowOnboarding(false, false, false))
        assertFalse("加载中不弹", PermissionOnboardingRules.shouldShowOnboarding(true, false, false))
        assertFalse("已完成过不弹", PermissionOnboardingRules.shouldShowOnboarding(false, true, false))
        assertFalse("全部就绪不打扰", PermissionOnboardingRules.shouldShowOnboarding(false, false, true))
        assertFalse("加载中且已完成不弹", PermissionOnboardingRules.shouldShowOnboarding(true, true, true))
    }

    @Test
    fun brandPowerHint_allBrandsNonEmptyAndVivoContainsExactKeyword() {
        OemBrand.entries.forEach { brand ->
            assertTrue("${brand.name} 指引不能为空", PermissionOnboardingRules.brandPowerHint(brand).isNotBlank())
        }
        assertTrue(
            PermissionOnboardingRules.brandPowerHint(OemBrand.VIVO).contains("允许后台耗电")
        )
    }

    // ---------- 2. 底部导航默认常驻 + 权限引导默认状态 ----------

    @Test
    fun appSettingsDefaults_dockVisibleAndOnboardingNotDone() {
        val defaults = AppSettings()
        assertFalse(defaults.hideBottomDock)
        assertTrue(defaults.dockAlwaysVisible)
        assertFalse(defaults.permissionOnboardingDone)

        val hidden = defaults.copy(hideBottomDock = true)
        assertFalse(hidden.dockAlwaysVisible)
        assertTrue("隐藏底部导航不应影响权限引导状态", !hidden.permissionOnboardingDone)
    }

    // ---------- 3. 番茄钟完成渠道绑定系统通知音量（v4 + 旧渠道清理） ----------

    @Test
    fun pomodoroNotifier_doneChannelIsV4AndDiffersFromLegacyChannels() {
        assertEquals("pomodoro_done_v4", PomodoroNotifier.DONE_CHANNEL_ID)
        assertEquals(
            listOf("pomodoro_done", "pomodoro_done_v2", "pomodoro_done_v3"),
            PomodoroNotifier.LEGACY_DONE_CHANNEL_IDS
        )
        PomodoroNotifier.LEGACY_DONE_CHANNEL_IDS.forEach { legacy ->
            assertNotEquals(legacy, PomodoroNotifier.DONE_CHANNEL_ID)
        }
    }

    // ---------- 4. 后台适配 6 参就绪判定 + vivo 跳转候选 ----------

    @Test
    fun isKeepAliveReady_sixArgsRequireSystemReadyAndOemConfirmation() {
        // 通用 Android：系统 4 项全通过即就绪，不要求国产 ROM 手动确认
        assertTrue(
            OemKeepAlive.isKeepAliveReady(
                brand = OemBrand.GENERIC,
                batteryUnrestricted = true,
                notificationAllowed = true,
                exactAlarmAllowed = true,
                dndAccessAllowed = true,
                oemManualConfirmed = false
            )
        )
        // vivo：系统全通过但未手动确认 → 不就绪
        assertFalse(
            OemKeepAlive.isKeepAliveReady(
                brand = OemBrand.VIVO,
                batteryUnrestricted = true,
                notificationAllowed = true,
                exactAlarmAllowed = true,
                dndAccessAllowed = true,
                oemManualConfirmed = false
            )
        )
        // vivo：系统全通过 + 手动确认 → 就绪
        assertTrue(
            OemKeepAlive.isKeepAliveReady(
                brand = OemBrand.VIVO,
                batteryUnrestricted = true,
                notificationAllowed = true,
                exactAlarmAllowed = true,
                dndAccessAllowed = true,
                oemManualConfirmed = true
            )
        )
        // 任意一项系统权限未就绪 → 直接不就绪（即使已手动确认）
        assertFalse(
            OemKeepAlive.isKeepAliveReady(
                brand = OemBrand.XIAOMI,
                batteryUnrestricted = true,
                notificationAllowed = true,
                exactAlarmAllowed = false,
                dndAccessAllowed = true,
                oemManualConfirmed = true
            )
        )
        assertFalse(
            OemKeepAlive.isKeepAliveReady(
                brand = OemBrand.GENERIC,
                batteryUnrestricted = false,
                notificationAllowed = true,
                exactAlarmAllowed = true,
                dndAccessAllowed = true,
                oemManualConfirmed = true
            )
        )
    }

    @Test
    fun backgroundPowerComponents_vivoFirstIsExcessivePowerManager() {
        val vivo = OemKeepAlive.backgroundPowerComponents(OemBrand.VIVO)
        assertTrue(vivo.isNotEmpty())
        assertEquals(
            "com.vivo.abe" to "com.vivo.applicationbehaviorengine.ui.ExcessivePowerManagerActivity",
            vivo.first()
        )
        assertTrue(vivo.none { it.second.contains("AppStartUpSettingsActivity") })
    }
}