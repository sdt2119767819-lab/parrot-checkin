package com.example.dakadaka

import com.example.dakadaka.reminder.NotificationBrand
import com.example.dakadaka.system.OemBrand
import com.example.dakadaka.system.OemKeepAlive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v0.9.6 有效能力回归：通知品牌适配与 vivo 后台高耗电候选。
 * v0.9.7：已移除自测 / 结算诊断模块，仅保留仍然有效的品牌与候选断言。
 */
class V96LogicTest {

    @Test
    fun notificationBrand_shouldAttachLargeIcon_onlyForBrandsWithoutDuplicateRightIcon() {
        assertFalse(NotificationBrand.shouldAttachLargeIcon(OemBrand.VIVO))
        assertFalse(NotificationBrand.shouldAttachLargeIcon(OemBrand.XIAOMI))
        assertTrue(NotificationBrand.shouldAttachLargeIcon(OemBrand.OPPO))
        assertTrue(NotificationBrand.shouldAttachLargeIcon(OemBrand.HUAWEI_HONOR))
        assertTrue(NotificationBrand.shouldAttachLargeIcon(OemBrand.SAMSUNG))
        assertTrue(NotificationBrand.shouldAttachLargeIcon(OemBrand.GENERIC))
    }

    @Test
    fun notificationBrand_colorStaysStable() {
        assertEquals(0xFF2E7D5B.toInt(), NotificationBrand.COLOR)
    }

    // ---------- vivo 后台高耗电跳转候选 ----------

    @Test
    fun backgroundPowerComponents_vivoStartsWithExcessivePowerManagerAndExcludesAutoStart() {
        val vivo = OemKeepAlive.backgroundPowerComponents(OemBrand.VIVO)
        assertEquals(3, vivo.size)
        assertEquals(
            "com.vivo.abe" to "com.vivo.applicationbehaviorengine.ui.ExcessivePowerManagerActivity",
            vivo.first()
        )
        assertEquals(
            "com.iqoo.secure" to "com.iqoo.secure.ui.batterymanager.BatteryManagerActivity",
            vivo[1]
        )
        assertEquals(
            "com.vivo.settings" to "com.vivo.settings.VivoBatteryActivity",
            vivo[2]
        )
        assertTrue(
            "vivo 后台高耗电候选不得包含自启动页 AppStartUpSettingsActivity",
            vivo.none { it.first.contains("AppStartUpSettingsActivity") || it.second.contains("AppStartUpSettingsActivity") }
        )
        // 其余品牌仍应有可用候选（通用 Android 为空，兜底应用详情）
        assertTrue(OemKeepAlive.backgroundPowerComponents(OemBrand.XIAOMI).isNotEmpty())
        assertTrue(OemKeepAlive.backgroundPowerComponents(OemBrand.OPPO).isNotEmpty())
        assertTrue(OemKeepAlive.backgroundPowerComponents(OemBrand.HUAWEI_HONOR).isNotEmpty())
        assertTrue(OemKeepAlive.backgroundPowerComponents(OemBrand.SAMSUNG).isNotEmpty())
        assertTrue(OemKeepAlive.backgroundPowerComponents(OemBrand.GENERIC).isEmpty())
    }

    @Test
    fun vivoGuideFirstStep_containsNewMenuPath() {
        val first = OemKeepAlive.guideFor(OemBrand.VIVO).steps.first()
        assertTrue(first.contains("设置 → 电量 → 后台电量管理 → 鹦鹉打卡"))
        assertTrue(first.contains("允许后台耗电"))
        assertTrue(first.contains("应用详情 → 耗电"))
    }
}