package com.example.dakadaka

import com.example.dakadaka.data.settings.AppSettings
import com.example.dakadaka.pomodoro.POMODORO_MAX_MINUTES
import com.example.dakadaka.pomodoro.POMODORO_MIN_MINUTES
import com.example.dakadaka.pomodoro.POMODORO_PRESET_MINUTES
import com.example.dakadaka.pomodoro.PomodoroNotifier
import com.example.dakadaka.system.OemBrand
import com.example.dakadaka.system.OemKeepAlive
import com.example.dakadaka.ui.NavigationDockRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

/** v0.9.5 纯逻辑单测：导航死锁修复、全品牌后台适配就绪态、通知文案与首页折叠持久化。 */
class V95LogicTest {

    // ---------- 1. 番茄钟导航死锁修复 ----------

    @Test
    fun resolvePomodoroSelectTask_keepsRootAndAvoidsDuplicateTop() {
        val fromPicker = NavigationDockRules.resolvePomodoroSelectTask(
            listOf(Screen.Pomodoro(null)),
            "task-1"
        )
        assertEquals(
            listOf(Screen.Pomodoro(null), Screen.Pomodoro("task-1")),
            fromPicker
        )
        assertEquals("栈深必须保留底层根页面", 2, fromPicker.size)
        assertTrue(NavigationDockRules.isRootTab(fromPicker.first()))

        val fromHome = NavigationDockRules.resolvePomodoroSelectTask(listOf(Screen.Home), "task-1")
        assertEquals(listOf(Screen.Home, Screen.Pomodoro("task-1")), fromHome)

        // 栈顶已经是同一个任务的番茄钟时，不重复压入
        val sameAgain = NavigationDockRules.resolvePomodoroSelectTask(fromPicker, "task-1")
        assertEquals(fromPicker, sameAgain)
        assertEquals(2, sameAgain.size)

        // 空栈也补齐首页根，绝不产生无退路的单层番茄钟页
        val fromEmpty = NavigationDockRules.resolvePomodoroSelectTask(emptyList(), "task-9")
        assertEquals(listOf(Screen.Home, Screen.Pomodoro("task-9")), fromEmpty)

        // 从非空任务选择页返回时，能顺滑回到任务选择页
        assertEquals(
            listOf(Screen.Pomodoro(null)),
            NavigationDockRules.resolveBackStackAfterBack(fromPicker)
        )
    }

    @Test
    fun resolvePomodoroOpenTask_alwaysReturnsHomeBackedDetail() {
        val opened = NavigationDockRules.resolvePomodoroOpenTask("task-7")
        assertEquals(listOf(Screen.Home, Screen.TaskDetail("task-7")), opened)
        val back = NavigationDockRules.resolveBackStackAfterBack(opened)
        assertEquals(listOf(Screen.Home), back)
    }

    @Test
    fun resolveBackStackAfterBack_popsOrFallsBackToHome() {
        val deep = listOf(Screen.Home, Screen.Pomodoro(null), Screen.Pomodoro("t1"))
        assertEquals(
            listOf(Screen.Home, Screen.Pomodoro(null)),
            NavigationDockRules.resolveBackStackAfterBack(deep)
        )
        // 外部 Intent 恢复导致的单层二级页：返回键必须兜底回首页，不能空操作卡死
        assertEquals(
            listOf(Screen.Home),
            NavigationDockRules.resolveBackStackAfterBack(listOf(Screen.Pomodoro("t1")))
        )
        assertEquals(
            listOf(Screen.Home),
            NavigationDockRules.resolveBackStackAfterBack(listOf(Screen.TaskDetail("t1")))
        )
        assertEquals(
            listOf(Screen.Home),
            NavigationDockRules.resolveBackStackAfterBack(listOf(Screen.Pomodoro(null)))
        )
        // 已在首页时保持不变
        val home = listOf(Screen.Home)
        assertEquals(home, NavigationDockRules.resolveBackStackAfterBack(home))
        // 空栈安全兜底
        assertEquals(listOf(Screen.Home), NavigationDockRules.resolveBackStackAfterBack(emptyList()))
    }

    @Test
    fun shouldShowImmersiveHint_onlyWhenActuallyRunningOnPomodoro() {
        assertTrue(
            NavigationDockRules.shouldShowImmersiveHint(
                Screen.Pomodoro(null),
                pomodoroRunning = true
            )
        )
        assertTrue(
            NavigationDockRules.shouldShowImmersiveHint(
                Screen.Pomodoro("task-1"),
                pomodoroRunning = true
            )
        )
        // 未计时：选任务 / 设时长 / 暂停 / 完成态绝不误报「专注计时中」
        assertFalse(
            NavigationDockRules.shouldShowImmersiveHint(
                Screen.Pomodoro(null),
                pomodoroRunning = false
            )
        )
        assertFalse(
            NavigationDockRules.shouldShowImmersiveHint(
                Screen.Pomodoro("task-1"),
                pomodoroRunning = false
            )
        )
        // 其它页面即使后台挂着番茄钟也不提示沉浸
        assertFalse(
            NavigationDockRules.shouldShowImmersiveHint(Screen.Home, pomodoroRunning = true)
        )
        assertFalse(
            NavigationDockRules.shouldShowImmersiveHint(Screen.Stats, pomodoroRunning = true)
        )
    }

    // ---------- 2. 全品牌系统识别与真实就绪态 ----------

    @Test
    fun detectBrand_coversAllMajorOemBrands() {
        assertEquals(OemBrand.VIVO, OemKeepAlive.detectBrand("vivo", "vivo"))
        assertEquals(OemBrand.VIVO, OemKeepAlive.detectBrand("iQOO", "iQOO"))
        assertEquals(OemBrand.OPPO, OemKeepAlive.detectBrand("OPPO", "OPPO"))
        assertEquals(OemBrand.OPPO, OemKeepAlive.detectBrand("OnePlus", "OnePlus"))
        assertEquals(OemBrand.OPPO, OemKeepAlive.detectBrand("realme", "realme"))
        assertEquals(OemBrand.XIAOMI, OemKeepAlive.detectBrand("Xiaomi", "Xiaomi"))
        assertEquals(OemBrand.XIAOMI, OemKeepAlive.detectBrand("Redmi", "Redmi"))
        assertEquals(OemBrand.XIAOMI, OemKeepAlive.detectBrand("POCO", "POCO"))
        assertEquals(OemBrand.HUAWEI_HONOR, OemKeepAlive.detectBrand("HUAWEI", "HUAWEI"))
        assertEquals(OemBrand.HUAWEI_HONOR, OemKeepAlive.detectBrand("HONOR", "HONOR"))
        assertEquals(OemBrand.HUAWEI_HONOR, OemKeepAlive.detectBrand("HONOR", "HIHONOR"))
        assertEquals(OemBrand.SAMSUNG, OemKeepAlive.detectBrand("samsung", "samsung"))
        assertEquals(OemBrand.GENERIC, OemKeepAlive.detectBrand("Google", "google"))
        assertEquals(OemBrand.GENERIC, OemKeepAlive.detectBrand(null, null))
    }

    @Test
    fun requiresOemManualConfirm_domesticBrandsNeedConfirmOnly() {
        assertTrue(OemKeepAlive.requiresOemManualConfirm(OemBrand.VIVO))
        assertTrue(OemKeepAlive.requiresOemManualConfirm(OemBrand.OPPO))
        assertTrue(OemKeepAlive.requiresOemManualConfirm(OemBrand.XIAOMI))
        assertTrue(OemKeepAlive.requiresOemManualConfirm(OemBrand.HUAWEI_HONOR))
        assertFalse(OemKeepAlive.requiresOemManualConfirm(OemBrand.SAMSUNG))
        assertFalse(OemKeepAlive.requiresOemManualConfirm(OemBrand.GENERIC))
    }

    @Test
    fun isKeepAliveReady_domesticRomNeverFalseGreenBeforeManualConfirm() {
        val domestic = listOf(OemBrand.VIVO, OemBrand.OPPO, OemBrand.XIAOMI, OemBrand.HUAWEI_HONOR)
        domestic.forEach { brand ->
            // 4 项系统状态全绿，但国产 ROM 未手动确认 → 绝不能显示已就绪
            assertFalse(
                "${brand.name} 未确认时不得误报就绪",
                OemKeepAlive.isKeepAliveReady(
                    brand = brand,
                    batteryUnrestricted = true,
                    notificationAllowed = true,
                    exactAlarmAllowed = true,
                    dndAccessAllowed = true,
                    oemManualConfirmed = false
                )
            )
            // 手动确认后，且系统状态全绿 → 真正就绪
            assertTrue(
                "${brand.name} 确认后应就绪",
                OemKeepAlive.isKeepAliveReady(
                    brand = brand,
                    batteryUnrestricted = true,
                    notificationAllowed = true,
                    exactAlarmAllowed = true,
                    dndAccessAllowed = true,
                    oemManualConfirmed = true
                )
            )
            // 任意一项系统状态缺失，即使已确认也不就绪
            assertFalse(
                OemKeepAlive.isKeepAliveReady(
                    brand = brand,
                    batteryUnrestricted = false,
                    notificationAllowed = true,
                    exactAlarmAllowed = true,
                    dndAccessAllowed = true,
                    oemManualConfirmed = true
                )
            )
            assertFalse(
                OemKeepAlive.isKeepAliveReady(
                    brand = brand,
                    batteryUnrestricted = true,
                    notificationAllowed = false,
                    exactAlarmAllowed = true,
                    dndAccessAllowed = true,
                    oemManualConfirmed = true
                )
            )
            assertFalse(
                OemKeepAlive.isKeepAliveReady(
                    brand = brand,
                    batteryUnrestricted = true,
                    notificationAllowed = true,
                    exactAlarmAllowed = false,
                    dndAccessAllowed = true,
                    oemManualConfirmed = true
                )
            )
            assertFalse(
                OemKeepAlive.isKeepAliveReady(
                    brand = brand,
                    batteryUnrestricted = true,
                    notificationAllowed = true,
                    exactAlarmAllowed = true,
                    dndAccessAllowed = false,
                    oemManualConfirmed = true
                )
            )
        }
    }

    @Test
    fun isKeepAliveReady_samsungAndGenericDoNotRequireOemConfirm() {
        listOf(OemBrand.SAMSUNG, OemBrand.GENERIC).forEach { brand ->
            assertTrue(
                "${brand.name} 不依赖厂商手动确认",
                OemKeepAlive.isKeepAliveReady(
                    brand = brand,
                    batteryUnrestricted = true,
                    notificationAllowed = true,
                    exactAlarmAllowed = true,
                    dndAccessAllowed = true,
                    oemManualConfirmed = false
                )
            )
            assertFalse(
                OemKeepAlive.isKeepAliveReady(
                    brand = brand,
                    batteryUnrestricted = true,
                    notificationAllowed = true,
                    exactAlarmAllowed = true,
                    dndAccessAllowed = false,
                    oemManualConfirmed = false
                )
            )
        }
    }

    @Test
    fun guideProfiles_keepBrandSpecificThreeStepGuides() {
        // 抽检系统名与关键菜单名，避免精简指引退化成通用文案
        assertTrue(OemKeepAlive.guideFor(OemBrand.VIVO).systemName.contains("vivo"))
        assertTrue(OemKeepAlive.guideFor(OemBrand.VIVO).steps.first().contains("允许后台耗电"))
        assertTrue(OemKeepAlive.guideFor(OemBrand.XIAOMI).steps.first().contains("无限制"))
        assertTrue(OemKeepAlive.guideFor(OemBrand.OPPO).steps.first().contains("允许完全后台行为"))
        assertTrue(OemKeepAlive.guideFor(OemBrand.HUAWEI_HONOR).steps.first().contains("手动管理"))
        OemBrand.entries.forEach { brand ->
            val profile = OemKeepAlive.guideFor(brand)
            assertEquals("${brand.name} 指引应为 3 步", 3, profile.steps.size)
            assertTrue(profile.steps.all { it.isNotBlank() })
        }
    }

    // ---------- 3. 番茄钟通知文案与 1 分钟边界 ----------

    @Test
    fun ongoingContentText_runningReflectsLiveChronometerAndEndClock() {
        val zone = ZoneId.of("Asia/Shanghai")
        val endAt = ZonedDateTime.of(2026, 12, 19, 15, 30, 0, 0, zone).toInstant().toEpochMilli()

        val live = PomodoroNotifier.buildOngoingContentText(
            running = true,
            endAtMillis = endAt,
            remainingSeconds = 1800,
            liveChronometer = true,
            zoneId = zone
        )
        assertEquals("预计 15:30 结束 · 保持专注", live)

        val still = PomodoroNotifier.buildOngoingContentText(
            running = true,
            endAtMillis = endAt,
            remainingSeconds = 1800,
            liveChronometer = false,
            zoneId = zone
        )
        assertEquals("预计 15:30 结束 · 专注中", still)
        assertFalse(still.contains("保持专注"))
    }

    @Test
    fun ongoingContentText_pausedAlwaysShowsRemainingTime() {
        val zone = ZoneId.of("Asia/Shanghai")
        val endAt = ZonedDateTime.of(2026, 12, 19, 15, 30, 0, 0, zone).toInstant().toEpochMilli()
        val expected = "02:05 · 已暂停，点「继续」接着专注"
        assertEquals(
            expected,
            PomodoroNotifier.buildOngoingContentText(
                running = false,
                endAtMillis = endAt,
                remainingSeconds = 125,
                liveChronometer = true,
                zoneId = zone
            )
        )
        assertEquals(
            expected,
            PomodoroNotifier.buildOngoingContentText(
                running = false,
                endAtMillis = endAt,
                remainingSeconds = 125,
                liveChronometer = false,
                zoneId = zone
            )
        )
    }

    @Test
    fun ongoingContentText_missingEndAtFallsBackSafely() {
        val text = PomodoroNotifier.buildOngoingContentText(
            running = true,
            endAtMillis = 0L,
            remainingSeconds = 60,
            liveChronometer = true,
            zoneId = ZoneId.of("Asia/Shanghai")
        )
        assertEquals("预计 --:-- 结束 · 保持专注", text)
    }

    @Test
    fun pomodoroMinuteRange_allowsOneMinuteQuickSelfTest() {
        assertEquals(1, POMODORO_MIN_MINUTES)
        assertEquals(180, POMODORO_MAX_MINUTES)
        assertTrue(POMODORO_MIN_MINUTES < POMODORO_MAX_MINUTES)
        assertTrue(POMODORO_PRESET_MINUTES.all { it in POMODORO_MIN_MINUTES..POMODORO_MAX_MINUTES })
        assertTrue(1 in POMODORO_MIN_MINUTES..POMODORO_MAX_MINUTES)
        assertFalse(0 in POMODORO_MIN_MINUTES..POMODORO_MAX_MINUTES)
        assertFalse(181 in POMODORO_MIN_MINUTES..POMODORO_MAX_MINUTES)
    }

    // ---------- 4. 首页折叠状态持久化 ----------

    @Test
    fun homeFoldPreferences_defaultExpandedAndIndependentToggle() {
        val defaults = AppSettings()
        assertTrue("临时待办默认展开", defaults.homeTempTodosExpanded)
        assertTrue("已完成与免签默认展开", defaults.homeDoneGroupExpanded)
        assertFalse("后台高耗电确认默认关闭", defaults.oemKeepAliveConfirmed)
        assertTrue("通知栏实时跳秒默认开启", defaults.pomodoroLiveChronometer)
        assertFalse("隐藏底部导航栏默认关闭（默认常驻显示）", defaults.hideBottomDock)
        assertTrue("底部导航栏默认常驻", defaults.dockAlwaysVisible)
        assertFalse("首启权限引导默认未完成", defaults.permissionOnboardingDone)

        val tempCollapsed = defaults.copy(homeTempTodosExpanded = false)
        assertFalse(tempCollapsed.homeTempTodosExpanded)
        assertTrue("收起临时待办不影响已完成分组", tempCollapsed.homeDoneGroupExpanded)

        val bothCollapsed = tempCollapsed.copy(homeDoneGroupExpanded = false)
        assertFalse(bothCollapsed.homeTempTodosExpanded)
        assertFalse(bothCollapsed.homeDoneGroupExpanded)

        val restored = bothCollapsed.copy(homeTempTodosExpanded = true)
        assertTrue(restored.homeTempTodosExpanded)
        assertFalse(restored.homeDoneGroupExpanded)

        // 其它设置字段在切换折叠状态时保持不变
        val liveOff = defaults.copy(pomodoroLiveChronometer = false, oemKeepAliveConfirmed = true)
        assertFalse(liveOff.pomodoroLiveChronometer)
        assertTrue(liveOff.oemKeepAliveConfirmed)
        assertTrue(liveOff.homeTempTodosExpanded)
        assertTrue(liveOff.homeDoneGroupExpanded)
    }
}