package com.example.dakadaka

import android.app.NotificationManager
import androidx.compose.ui.graphics.Color
import com.example.dakadaka.system.OemKeepAlive
import com.example.dakadaka.ui.theme.DakaColors
import com.example.dakadaka.ui.theme.DarkDakaColors
import com.example.dakadaka.ui.theme.LightDakaColors
import com.example.dakadaka.ui.theme.PageSectionTheme
import com.example.dakadaka.ui.theme.sectionThemeOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.9.8 纯逻辑单测：渠道可响可震判定、6 页面主题色映射互斥、浅/深色 6 套主题主色精确值。 */
class V98LogicTest {

    // ---------- 1. 单渠道告警可用性（声音 / 震动至少一项 + 重要性达标 + 总开关） ----------

    @Test
    fun isChannelAlertReady_requiresAllNotificationSwitchOn() {
        assertFalse(
            OemKeepAlive.isChannelAlertReady(
                notificationsAllowed = false,
                importance = NotificationManager.IMPORTANCE_HIGH,
                hasSound = true,
                vibrationEnabled = true
            )
        )
        assertTrue(
            OemKeepAlive.isChannelAlertReady(
                notificationsAllowed = true,
                importance = NotificationManager.IMPORTANCE_HIGH,
                hasSound = true,
                vibrationEnabled = true
            )
        )
    }

    @Test
    fun isChannelAlertReady_rejectsImportanceBelowDefault() {
        assertFalse(
            "IMPORTANCE_LOW 属于静音级别，不能算可响铃",
            OemKeepAlive.isChannelAlertReady(
                notificationsAllowed = true,
                importance = NotificationManager.IMPORTANCE_LOW,
                hasSound = true,
                vibrationEnabled = true
            )
        )
        assertFalse(
            OemKeepAlive.isChannelAlertReady(
                notificationsAllowed = true,
                importance = NotificationManager.IMPORTANCE_MIN,
                hasSound = true,
                vibrationEnabled = true
            )
        )
        assertFalse(
            OemKeepAlive.isChannelAlertReady(
                notificationsAllowed = true,
                importance = NotificationManager.IMPORTANCE_NONE,
                hasSound = true,
                vibrationEnabled = true
            )
        )
        assertTrue(
            "IMPORTANCE_DEFAULT 是最低可用门槛",
            OemKeepAlive.isChannelAlertReady(
                notificationsAllowed = true,
                importance = NotificationManager.IMPORTANCE_DEFAULT,
                hasSound = true,
                vibrationEnabled = false
            )
        )
    }

    @Test
    fun isChannelAlertReady_rejectsSilentAndNoVibration() {
        assertFalse(
            OemKeepAlive.isChannelAlertReady(
                notificationsAllowed = true,
                importance = NotificationManager.IMPORTANCE_DEFAULT,
                hasSound = false,
                vibrationEnabled = false
            )
        )
        assertFalse(
            OemKeepAlive.isChannelAlertReady(
                notificationsAllowed = true,
                importance = NotificationManager.IMPORTANCE_HIGH,
                hasSound = false,
                vibrationEnabled = false
            )
        )
    }

    @Test
    fun isChannelAlertReady_soundOnlyOrVibrationOnlyBothPass() {
        assertTrue(
            OemKeepAlive.isChannelAlertReady(
                notificationsAllowed = true,
                importance = NotificationManager.IMPORTANCE_DEFAULT,
                hasSound = true,
                vibrationEnabled = false
            )
        )
        assertTrue(
            OemKeepAlive.isChannelAlertReady(
                notificationsAllowed = true,
                importance = NotificationManager.IMPORTANCE_DEFAULT,
                hasSound = false,
                vibrationEnabled = true
            )
        )
        assertTrue(
            OemKeepAlive.isChannelAlertReady(
                notificationsAllowed = true,
                importance = NotificationManager.IMPORTANCE_HIGH,
                hasSound = true,
                vibrationEnabled = true
            )
        )
    }

    // ---------- 2. 6 个一级页面与二级页面主题映射 ----------

    @Test
    fun sectionThemeOf_sixPrimaryScreensMapToOwnThemes() {
        assertEquals(PageSectionTheme.HOME_GREEN, sectionThemeOf(Screen.Home))
        assertEquals(PageSectionTheme.SCHEDULE_BLUE, sectionThemeOf(Screen.Schedule))
        assertEquals(PageSectionTheme.POMODORO_RED, sectionThemeOf(Screen.Pomodoro(null)))
        assertEquals(PageSectionTheme.COUNTDOWN_AMBER, sectionThemeOf(Screen.Countdowns))
        assertEquals(PageSectionTheme.STATS_PURPLE, sectionThemeOf(Screen.Stats))
        assertEquals(PageSectionTheme.SETTINGS_SKY, sectionThemeOf(Screen.Settings))
    }

    @Test
    fun sectionThemeOf_secondaryScreensBelongToExpectedThemes() {
        assertEquals(PageSectionTheme.HOME_GREEN, sectionThemeOf(Screen.TaskDetail("task-1")))
        assertEquals(PageSectionTheme.SETTINGS_SKY, sectionThemeOf(Screen.PausedTasks))
        assertEquals(PageSectionTheme.SETTINGS_SKY, sectionThemeOf(Screen.Trash))
        assertEquals(
            PageSectionTheme.POMODORO_RED,
            sectionThemeOf(Screen.Pomodoro("task-1"))
        )
    }

    @Test
    fun sixPrimaryPageThemes_arePairwiseDistinctAndComplete() {
        val primaryThemes = listOf(
            sectionThemeOf(Screen.Home),
            sectionThemeOf(Screen.Schedule),
            sectionThemeOf(Screen.Pomodoro(null)),
            sectionThemeOf(Screen.Countdowns),
            sectionThemeOf(Screen.Stats),
            sectionThemeOf(Screen.Settings)
        )
        assertEquals(6, primaryThemes.size)
        assertEquals("6 个一级页面必须各自独占一套主题色", 6, primaryThemes.toSet().size)
        assertEquals(6, PageSectionTheme.entries.size)
        assertEquals(PageSectionTheme.entries.toSet(), primaryThemes.toSet())
    }

    // ---------- 3. 浅 / 深色 6 套主题主色精确值与互异性 ----------

    @Test
    fun lightDakaColors_sixPrimaryColorsAreDistinctOpaqueAndExact() {
        assertSixPrimaryColors(OemLightColors)
        assertEquals(Color(0xFF2E7D5B), LightDakaColors.green)
        assertEquals(Color(0xFF3563A8), LightDakaColors.blue)
        assertEquals(Color(0xFFC94E43), LightDakaColors.tomato)
        assertEquals(Color(0xFFB87D14), LightDakaColors.amber)
        assertEquals(Color(0xFF6F5BA8), LightDakaColors.purple)
        assertEquals(Color(0xFF4F9AC2), LightDakaColors.sky)
        // 配套 on / dark / soft 精确值抽检
        assertEquals(Color.White, LightDakaColors.onBlue)
        assertEquals(Color(0xFF264B82), LightDakaColors.blueDark)
        assertEquals(Color(0xFFE6EDF8), LightDakaColors.blueSoft)
        assertEquals(Color(0xFF855809), LightDakaColors.amberDark)
        assertEquals(Color(0xFFF7EFDB), LightDakaColors.amberSoft)
        assertEquals(Color(0xFF524182), LightDakaColors.purpleDark)
        assertEquals(Color(0xFFE6F4FA), LightDakaColors.skySoft)
    }

    @Test
    fun darkDakaColors_sixPrimaryColorsAreDistinctOpaqueAndExact() {
        assertSixPrimaryColors(OemDarkColors)
        assertEquals(Color(0xFF63B18D), DarkDakaColors.green)
        assertEquals(Color(0xFF6B9BE0), DarkDakaColors.blue)
        assertEquals(Color(0xFFE07A6E), DarkDakaColors.tomato)
        assertEquals(Color(0xFFE3B44C), DarkDakaColors.amber)
        assertEquals(Color(0xFF9F8BD9), DarkDakaColors.purple)
        assertEquals(Color(0xFF84CBEF), DarkDakaColors.sky)
        // 配套 on / dark / soft 精确值抽检
        assertEquals(Color(0xFF0A1629), DarkDakaColors.onBlue)
        assertEquals(Color(0xFF9AC0F2), DarkDakaColors.blueDark)
        assertEquals(Color(0xFF1C293D), DarkDakaColors.blueSoft)
        assertEquals(Color(0xFFF2CE7A), DarkDakaColors.amberDark)
        assertEquals(Color(0xFF282238), DarkDakaColors.purpleSoft)
        assertEquals(Color(0xFFB0E0F7), DarkDakaColors.skyDark)
    }

    private val OemLightColors: DakaColors = LightDakaColors
    private val OemDarkColors: DakaColors = DarkDakaColors

    private fun assertSixPrimaryColors(colors: DakaColors) {
        val six = listOf(colors.green, colors.blue, colors.tomato, colors.amber, colors.purple, colors.sky)
        assertEquals(six.size, six.toSet().size)
        six.forEach { color ->
            assertEquals("主色必须为不透明 alpha=1", 1f, color.alpha, 0f)
        }
    }
}