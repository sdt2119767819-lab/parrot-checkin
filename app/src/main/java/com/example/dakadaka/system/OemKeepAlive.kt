package com.example.dakadaka.system

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.example.dakadaka.pomodoro.PomodoroNotifier
import com.example.dakadaka.reminder.ReminderNotifier

/**
 * 全品牌国产手机系统适配：
 * - 纯逻辑品牌识别、真实就绪态判定与分品牌指引（可单元测试）；
 * - 电池优化 / 厂商后台高耗电 / 自启动 / 应用详情 / 通知管理 / 精确闹钟的安全检测与跳转（绝不抛异常）。
 */
enum class OemBrand {
    OPPO,
    VIVO,
    XIAOMI,
    HUAWEI_HONOR,
    SAMSUNG,
    GENERIC
}

/** 本机系统名称与 3 步精简指引。 */
data class OemGuideProfile(
    val systemName: String,
    val steps: List<String>
)

object OemKeepAlive {

    /** 大小写不敏感识别厂商；同时看 MANUFACTURER 与 BRAND，兼容 OnePlus / Redmi / iQOO 等子品牌。 */
    fun detectBrand(manufacturer: String?, brand: String?): OemBrand {
        val key = "${manufacturer.orEmpty()} ${brand.orEmpty()}".lowercase()
        return when {
            listOf("oppo", "oneplus", "realme").any { it in key } -> OemBrand.OPPO
            listOf("vivo", "iqoo").any { it in key } -> OemBrand.VIVO
            listOf("xiaomi", "redmi", "poco").any { it in key } -> OemBrand.XIAOMI
            listOf("huawei", "honor", "hihonor").any { it in key } -> OemBrand.HUAWEI_HONOR
            "samsung" in key -> OemBrand.SAMSUNG
            else -> OemBrand.GENERIC
        }
    }

    fun currentBrand(): OemBrand = detectBrand(Build.MANUFACTURER, Build.BRAND)

    /**
     * v0.9.5：国产 ROM 的「允许后台高耗电 / 自启动」属于厂商私有能力，
     * 标准 PowerManager 白名单返回 true 并不代表已经放行，必须由用户按指引手动确认。
     */
    fun requiresOemManualConfirm(brand: OemBrand): Boolean = when (brand) {
        OemBrand.VIVO,
        OemBrand.OPPO,
        OemBrand.XIAOMI,
        OemBrand.HUAWEI_HONOR -> true
        OemBrand.SAMSUNG,
        OemBrand.GENERIC -> false
    }

    /**
     * 后台适配是否真正就绪：4 项系统状态全通过 + 国产 ROM 额外要求手动确认。
     * 避免仅凭系统 API 显示「已就绪」的假绿灯。
     */
    fun isKeepAliveReady(
        brand: OemBrand,
        batteryUnrestricted: Boolean,
        notificationAllowed: Boolean,
        exactAlarmAllowed: Boolean,
        dndAccessAllowed: Boolean,
        oemManualConfirmed: Boolean
    ): Boolean {
        val systemReady = batteryUnrestricted && notificationAllowed &&
            exactAlarmAllowed && dndAccessAllowed
        if (!systemReady) return false
        return !requiresOemManualConfirm(brand) || oemManualConfirmed
    }

    /** 每个品牌的 3 步中文操作指引：后台高耗电 / 自启动与后台 / 通知与横幅。 */
    fun guideFor(brand: OemBrand): OemGuideProfile = when (brand) {
        OemBrand.VIVO -> OemGuideProfile(
            systemName = "vivo / iQOO · OriginOS",
            steps = listOf(
                "设置 → 电量 → 后台电量管理 → 鹦鹉打卡 → 允许后台耗电（关闭默认「智能控制后台耗电」，找不到时：应用详情 → 耗电）",
                "应用详情 → 权限 → 开启「自启动」，并建议在多任务列表下拉锁定本应用",
                "通知管理 → 「番茄钟完成」开启悬浮通知、锁屏通知与声音震动"
            )
        )
        OemBrand.XIAOMI -> OemGuideProfile(
            systemName = "小米 / 红米 · HyperOS / MIUI",
            steps = listOf(
                "省电策略 → 改为「无限制」",
                "应用设置 → 开启「自启动」，并建议多任务长按锁定本应用",
                "通知管理 → 「番茄钟完成」开启悬浮通知与锁屏通知"
            )
        )
        OemBrand.OPPO -> OemGuideProfile(
            systemName = "OPPO / 一加 / 真我 · ColorOS",
            steps = listOf(
                "应用详情 → 耗电管理 → 开启「允许完全后台行为」与「允许后台活动」",
                "应用管理 → 开启「允许自启动」，并建议多任务下拉锁定本应用",
                "通知管理 → 「番茄钟完成」开启横幅通知与锁屏通知"
            )
        )
        OemBrand.HUAWEI_HONOR -> OemGuideProfile(
            systemName = "华为 / 荣耀 · HarmonyOS / MagicOS",
            steps = listOf(
                "应用启动管理 → 关闭自动管理，改为「手动管理」并全开三项",
                "电池优化 → 设为「不允许」",
                "通知管理 → 开启横幅与锁屏通知"
            )
        )
        OemBrand.SAMSUNG -> OemGuideProfile(
            systemName = "三星 · One UI",
            steps = listOf(
                "电池 → 后台使用限制 → 设为「不受限制」",
                "应用信息 → 电池 → 允许后台活动",
                "通知 → 开启横幅、锁屏通知与精确闹钟"
            )
        )
        OemBrand.GENERIC -> OemGuideProfile(
            systemName = "通用 Android",
            steps = listOf(
                "电池 → 将本应用设为「不受限制」",
                "允许应用发送通知并开启悬浮横幅",
                "允许设置精确闹钟，避免到点提醒被延迟"
            )
        )
    }

    /** 当前是否已加入电池优化白名单（即允许无限制后台运行）。 */
    fun isIgnoringBatteryOptimizations(context: Context): Boolean = runCatching {
        val manager = context.applicationContext.getSystemService(PowerManager::class.java) ?: return false
        manager.isIgnoringBatteryOptimizations(context.packageName)
    }.getOrDefault(false)

    /** 通知总开关 + Android 13+ 运行时通知权限。 */
    fun isNotificationAllowed(context: Context): Boolean {
        val appContext = context.applicationContext
        val enabled = runCatching { NotificationManagerCompat.from(appContext).areNotificationsEnabled() }
            .getOrDefault(false)
        if (!enabled) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    /**
     * v0.9.8：单个通知渠道是否真正「能响 / 能震」的纯逻辑。
     * 总开关必须打开、重要性不低于 DEFAULT，且声音与震动至少有一个开启。
     */
    fun isChannelAlertReady(
        notificationsAllowed: Boolean,
        importance: Int,
        hasSound: Boolean,
        vibrationEnabled: Boolean
    ): Boolean = notificationsAllowed &&
        importance >= NotificationManager.IMPORTANCE_DEFAULT &&
        (hasSound || vibrationEnabled)

    /**
     * v0.9.8：主提醒渠道（daka_reminders）与番茄钟完成渠道（pomodoro_done_v4）都必须能响或震动。
     * 先确保渠道已创建，再读取系统里真实的重要性 / 声音 / 震动状态。
     */
    fun isNotificationSoundVibrationReady(context: Context): Boolean {
        val appContext = context.applicationContext
        val allowed = isNotificationAllowed(appContext)
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return false
        runCatching { PomodoroNotifier.ensureChannels(appContext) }
        runCatching { ReminderNotifier.ensureChannel(appContext) }
        val done = runCatching { manager.getNotificationChannel(PomodoroNotifier.DONE_CHANNEL_ID) }.getOrNull()
        val reminder = runCatching { manager.getNotificationChannel(ReminderNotifier.CHANNEL_ID) }.getOrNull()
        if (done == null || reminder == null) return false
        val doneReady = runCatching {
            isChannelAlertReady(
                notificationsAllowed = allowed,
                importance = done.importance,
                hasSound = done.sound != null,
                vibrationEnabled = done.shouldVibrate()
            )
        }.getOrDefault(false)
        val reminderReady = runCatching {
            isChannelAlertReady(
                notificationsAllowed = allowed,
                importance = reminder.importance,
                hasSound = reminder.sound != null,
                vibrationEnabled = reminder.shouldVibrate()
            )
        }.getOrDefault(false)
        return doneReady && reminderReady
    }

    /** v0.9.8：直达本应用「番茄钟完成」渠道的声音、震动与横幅设置页，不支持时回退应用通知页。 */
    fun openNotificationSoundSettings(context: Context) {
        val appContext = context.applicationContext
        val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, appContext.packageName)
            putExtra(Settings.EXTRA_CHANNEL_ID, PomodoroNotifier.DONE_CHANNEL_ID)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching {
            @Suppress("DEPRECATION")
            if (intent.resolveActivity(appContext.packageManager) == null) return@runCatching false
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!opened) openAppNotificationSettings(appContext)
    }

    /** 是否允许设置精确闹钟。 */
    fun isExactAlarmAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return runCatching {
            val manager = context.applicationContext.getSystemService(AlarmManager::class.java)
            manager?.canScheduleExactAlarms() ?: false
        }.getOrDefault(false)
    }

    /** 是否已授予修改系统免打扰策略的权限。 */
    fun isDndAccessAllowed(context: Context): Boolean = runCatching {
        val manager = context.applicationContext.getSystemService(NotificationManager::class.java)
        manager?.isNotificationPolicyAccessGranted ?: false
    }.getOrDefault(false)

    /**
     * v0.9.5：请求忽略电池优化。
     * - 尚未忽略时先弹系统白名单请求框；
     * - 已经允许后再点，直接进入厂商「后台高耗电 / 省电无限制」页面，避免被 AOSP 的
     *   ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS 拦截或停留在无意义的系统白名单列表。
     */
    // 番茄钟属于用户主动开启的计时场景，申请电池优化白名单是保证到点提醒的核心能力
    @SuppressLint("BatteryLife")
    fun openBatteryOptimization(context: Context) {
        val appContext = context.applicationContext
        if (isIgnoringBatteryOptimizations(appContext)) {
            openOemBackgroundPowerSettings(appContext)
            return
        }
        val packageUri = "package:${appContext.packageName}".toUri()
        val candidates = listOf(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri),
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        )
        launchFirst(appContext, candidates)
    }

    /**
     * v0.9.6：各品牌「后台高耗电 / 省电无限制」候选组件，纯逻辑便于单测与维护。
     * 注意：VIVO 的 `AppStartUpSettingsActivity` 是自启动页，只保留在 [openAutoStartSettings]，
     * 绝不能混进后台高耗电候选；VIVO 第一优先为 OriginOS 的 ExcessivePowerManagerActivity。
     */
    fun backgroundPowerComponents(brand: OemBrand): List<Pair<String, String>> = when (brand) {
        OemBrand.VIVO -> listOf(
            "com.vivo.abe" to "com.vivo.applicationbehaviorengine.ui.ExcessivePowerManagerActivity",
            "com.iqoo.secure" to "com.iqoo.secure.ui.batterymanager.BatteryManagerActivity",
            "com.vivo.settings" to "com.vivo.settings.VivoBatteryActivity"
        )
        OemBrand.XIAOMI -> listOf(
            "com.miui.powerkeeper" to "com.miui.powerkeeper.ui.HiddenAppsConfigActivity",
            "com.miui.securitycenter" to "com.miui.powerkeeper.ui.PowerHideModeActivity",
            "com.miui.powerkeeper" to "com.miui.powerkeeper.ui.PowerSettingsActivity"
        )
        OemBrand.OPPO -> listOf(
            "com.oplus.battery" to "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity",
            "com.oplus.battery" to "com.oplus.powermanager.fuelgaue.PowerConsumptionActivity",
            "com.coloros.oppoguardelf" to "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity",
            "com.coloros.oppoguardelf" to "com.coloros.powermanager.fuelgaue.PowerConsumptionActivity"
        )
        OemBrand.HUAWEI_HONOR -> listOf(
            "com.huawei.systemmanager" to "com.huawei.systemmanager.power.ui.HwPowerManagerActivity",
            "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            "com.hihonor.systemmanager" to "com.hihonor.systemmanager.power.ui.HwPowerManagerActivity",
            "com.hihonor.systemmanager" to "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
        )
        OemBrand.SAMSUNG -> listOf(
            "com.samsung.android.lool" to "com.samsung.android.sm.ui.battery.BatteryActivity",
            "com.samsung.android.lool" to "com.samsung.android.sm.battery.ui.BatteryActivity"
        )
        OemBrand.GENERIC -> emptyList()
    }

    /**
     * 专门跳厂商「允许后台高耗电 / 省电无限制」页，绝不被 AOSP 电池优化 Intent 拦截。
     * 所有候选先 resolveActivity 再 runCatching，全部不可用时兜底直达本应用详情页。
     */
    fun openOemBackgroundPowerSettings(context: Context) {
        val appContext = context.applicationContext
        val candidates = backgroundPowerComponents(currentBrand()).map { (packageName, className) ->
            componentIntent(packageName, className) {
                if (packageName == "com.miui.powerkeeper" &&
                    className.endsWith("HiddenAppsConfigActivity")
                ) {
                    putExtra("package_name", appContext.packageName)
                    putExtra("package_label", "鹦鹉打卡")
                }
            }
        }
        launchFirst(appContext, candidates)
    }

    /** 尝试打开厂商自启动管理页；找不到就兜底到本应用详情页。 */
    fun openAutoStartSettings(context: Context) {
        val appContext = context.applicationContext
        val candidates = when (currentBrand()) {
            OemBrand.OPPO -> listOf(
                componentIntent("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                componentIntent("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
                componentIntent("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
                componentIntent("com.oplus.safecenter", "com.oplus.safecenter.startupapp.StartupAppListActivity"),
                componentIntent("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity")
            )
            OemBrand.VIVO -> listOf(
                componentIntent("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
                componentIntent("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
                componentIntent("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                componentIntent("com.vivo.abe", "com.vivo.abe.ui.apprecommend.AppStartUpSettingsActivity")
            )
            OemBrand.XIAOMI -> listOf(
                componentIntent("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
                componentIntent("com.miui.securitycenter", "com.miui.powerkeeper.ui.PowerHideModeActivity"),
                componentIntent("com.miui.securitycenter", "com.miui.powerkeeper.ui.AutoStartActivity")
            )
            OemBrand.HUAWEI_HONOR -> listOf(
                componentIntent("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                componentIntent("com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"),
                componentIntent("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
                componentIntent("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                componentIntent("com.hihonor.systemmanager", "com.hihonor.systemmanager.appcontrol.activity.StartupAppControlActivity"),
                componentIntent("com.hihonor.systemmanager", "com.hihonor.systemmanager.optimize.process.ProtectActivity")
            )
            OemBrand.SAMSUNG -> listOf(
                componentIntent("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"),
                componentIntent("com.samsung.android.lool", "com.samsung.android.sm.ui.ram.AutoRunActivity")
            )
            OemBrand.GENERIC -> emptyList()
        }
        launchFirst(appContext, candidates)
    }

    /** 直达本应用的系统通知管理页。 */
    fun openAppNotificationSettings(context: Context) {
        val appContext = context.applicationContext
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, appContext.packageName)
        }
        launchFirst(appContext, listOf(intent))
    }

    /** 直达精确闹钟权限页。 */
    fun openExactAlarmSettings(context: Context) {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val packageUri = "package:${appContext.packageName}".toUri()
            launchFirst(
                appContext,
                listOf(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri),
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                )
            )
        } else {
            openAppDetails(appContext)
        }
    }

    private fun componentIntent(
        packageName: String,
        className: String,
        configure: Intent.() -> Unit = {}
    ): Intent = Intent().setComponent(ComponentName(packageName, className)).apply(configure)

    /**
     * 依次探测候选 Intent 并启动；每个候选都先 resolveActivity，再包一层 runCatching
     * 防止厂商页面未导出触发 SecurityException；全部失败时优雅兜底到应用详情页。
     */
    private fun launchFirst(context: Context, candidates: List<Intent>): Boolean {
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        for (raw in candidates) {
            val ok = runCatching {
                val intent = Intent(raw).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                @Suppress("DEPRECATION")
                if (intent.resolveActivity(pm) == null) return@runCatching false
                appContext.startActivity(intent)
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        return openAppDetails(appContext)
    }

    /** 最终安全兜底：打开系统里的本应用详情页（同时供设置页 / 番茄钟快捷入口使用）。 */
    fun openAppDetails(context: Context): Boolean {
        val appContext = context.applicationContext
        return runCatching {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                "package:${appContext.packageName}".toUri()
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            @Suppress("DEPRECATION")
            if (intent.resolveActivity(appContext.packageManager) != null) {
                appContext.startActivity(intent)
            }
            true
        }.getOrDefault(false)
    }
}