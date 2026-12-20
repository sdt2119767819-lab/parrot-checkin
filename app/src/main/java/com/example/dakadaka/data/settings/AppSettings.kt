package com.example.dakadaka.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.dakadaka.data.ReminderTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val hapticEnabled: Boolean = true,
    val remindersEnabled: Boolean = true,
    /** 每日未完成汇总提醒（默认关闭，避免打扰）。 */
    val dailySummaryEnabled: Boolean = false,
    val dailySummaryTime: String = "21:00",
    /** 免打扰时段内不发通知（支持跨午夜）。 */
    val dndEnabled: Boolean = false,
    val dndStart: String = "22:00",
    val dndEnd: String = "07:00",
    /** v0.9.7：隐藏底部导航栏（默认关闭 = 默认常驻显示；使用新 key，升级后所有用户立即默认常驻）。 */
    val hideBottomDock: Boolean = false,
    /** v0.9.0：记录最近一次导出备份成功的时间戳（毫秒），用于设置页温和提示。 */
    val lastBackupAtMillis: Long? = null,
    /** v0.9.4：极简模式，开启后全站隐藏副标题、注释与辅助说明，只保留核心信息与操作。 */
    val minimalMode: Boolean = false,
    /** v0.9.5：国产 ROM 后台高耗电 / 自启动已由用户按指引手动确认（默认关闭，避免假就绪）。 */
    val oemKeepAliveConfirmed: Boolean = false,
    /** v0.9.5：番茄钟通知栏实时跳秒；关闭后只显示预计结束时间，避免系统冻结时出现负倒计时。 */
    val pomodoroLiveChronometer: Boolean = true,
    /** v0.9.5：首页「临时待办」折叠状态（默认展开，持久化跨进程保留）。 */
    val homeTempTodosExpanded: Boolean = true,
    /** v0.9.5：首页「已完成与免签」折叠状态（默认展开，持久化跨进程保留）。 */
    val homeDoneGroupExpanded: Boolean = true,
    /** v0.9.7：首次进入的一站式核心权限引导是否已完成 / 不再打扰。 */
    val permissionOnboardingDone: Boolean = false
) {
    /** 底部 6-Tab 导航栏是否常驻（与 [hideBottomDock] 互斥，默认常驻）。 */
    val dockAlwaysVisible: Boolean get() = !hideBottomDock
}

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setHapticEnabled(enabled: Boolean)
    suspend fun setRemindersEnabled(enabled: Boolean)
    suspend fun setDailySummaryEnabled(enabled: Boolean)
    suspend fun setDailySummaryTime(time: String)
    suspend fun setDndEnabled(enabled: Boolean)
    suspend fun setDndStart(time: String)
    suspend fun setDndEnd(time: String)
    suspend fun setHideBottomDock(hidden: Boolean)
    suspend fun setLastBackupAt(millis: Long)
    suspend fun setMinimalMode(enabled: Boolean)
    suspend fun setOemKeepAliveConfirmed(confirmed: Boolean)
    suspend fun setPomodoroLiveChronometer(enabled: Boolean)
    suspend fun setHomeTempTodosExpanded(expanded: Boolean)
    suspend fun setHomeDoneGroupExpanded(expanded: Boolean)
    suspend fun setPermissionOnboardingDone(done: Boolean)
}

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "daka_settings")

class DataStoreSettingsRepository(context: Context) : SettingsRepository {

    private val dataStore = context.applicationContext.settingsDataStore

    private object Keys {
        val themeMode = stringPreferencesKey("theme_mode")
        val hapticEnabled = booleanPreferencesKey("haptic_enabled")
        val remindersEnabled = booleanPreferencesKey("reminders_enabled")
        val dailySummaryEnabled = booleanPreferencesKey("daily_summary_enabled")
        val dailySummaryTime = stringPreferencesKey("daily_summary_time")
        val dndEnabled = booleanPreferencesKey("dnd_enabled")
        val dndStart = stringPreferencesKey("dnd_start")
        val dndEnd = stringPreferencesKey("dnd_end")
        val hideBottomDock = booleanPreferencesKey("hide_bottom_dock")
        val lastBackupAt = longPreferencesKey("last_backup_at_millis")
        val minimalMode = booleanPreferencesKey("minimal_mode")
        val oemKeepAliveConfirmed = booleanPreferencesKey("oem_keep_alive_confirmed")
        val pomodoroLiveChronometer = booleanPreferencesKey("pomodoro_live_chronometer")
        val homeTempTodosExpanded = booleanPreferencesKey("home_temp_todos_expanded")
        val homeDoneGroupExpanded = booleanPreferencesKey("home_done_group_expanded")
        val permissionOnboardingDone = booleanPreferencesKey("permission_onboarding_done")
    }

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs ->
            val mode = prefs[Keys.themeMode]
                ?.let { raw -> ThemeMode.entries.firstOrNull { it.name == raw } }
                ?: ThemeMode.SYSTEM
            AppSettings(
                themeMode = mode,
                hapticEnabled = prefs[Keys.hapticEnabled] ?: true,
                remindersEnabled = prefs[Keys.remindersEnabled] ?: true,
                dailySummaryEnabled = prefs[Keys.dailySummaryEnabled] ?: false,
                dailySummaryTime = ReminderTime.normalize(prefs[Keys.dailySummaryTime]) ?: "21:00",
                dndEnabled = prefs[Keys.dndEnabled] ?: false,
                dndStart = ReminderTime.normalize(prefs[Keys.dndStart]) ?: "22:00",
                dndEnd = ReminderTime.normalize(prefs[Keys.dndEnd]) ?: "07:00",
                hideBottomDock = prefs[Keys.hideBottomDock] ?: false,
                lastBackupAtMillis = prefs[Keys.lastBackupAt],
                minimalMode = prefs[Keys.minimalMode] ?: false,
                oemKeepAliveConfirmed = prefs[Keys.oemKeepAliveConfirmed] ?: false,
                pomodoroLiveChronometer = prefs[Keys.pomodoroLiveChronometer] ?: true,
                homeTempTodosExpanded = prefs[Keys.homeTempTodosExpanded] ?: true,
                homeDoneGroupExpanded = prefs[Keys.homeDoneGroupExpanded] ?: true,
                permissionOnboardingDone = prefs[Keys.permissionOnboardingDone] ?: false
            )
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.themeMode] = mode.name }
    }

    override suspend fun setHapticEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.hapticEnabled] = enabled }
    }

    override suspend fun setRemindersEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.remindersEnabled] = enabled }
    }

    override suspend fun setDailySummaryEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.dailySummaryEnabled] = enabled }
    }

    override suspend fun setDailySummaryTime(time: String) {
        val normalized = ReminderTime.normalize(time) ?: "21:00"
        dataStore.edit { it[Keys.dailySummaryTime] = normalized }
    }

    override suspend fun setDndEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.dndEnabled] = enabled }
    }

    override suspend fun setDndStart(time: String) {
        val normalized = ReminderTime.normalize(time) ?: "22:00"
        dataStore.edit { it[Keys.dndStart] = normalized }
    }

    override suspend fun setDndEnd(time: String) {
        val normalized = ReminderTime.normalize(time) ?: "07:00"
        dataStore.edit { it[Keys.dndEnd] = normalized }
    }

    override suspend fun setHideBottomDock(hidden: Boolean) {
        dataStore.edit { it[Keys.hideBottomDock] = hidden }
    }

    override suspend fun setLastBackupAt(millis: Long) {
        dataStore.edit { it[Keys.lastBackupAt] = millis }
    }

    override suspend fun setMinimalMode(enabled: Boolean) {
        dataStore.edit { it[Keys.minimalMode] = enabled }
    }

    override suspend fun setOemKeepAliveConfirmed(confirmed: Boolean) {
        dataStore.edit { it[Keys.oemKeepAliveConfirmed] = confirmed }
    }

    override suspend fun setPomodoroLiveChronometer(enabled: Boolean) {
        dataStore.edit { it[Keys.pomodoroLiveChronometer] = enabled }
    }

    override suspend fun setHomeTempTodosExpanded(expanded: Boolean) {
        dataStore.edit { it[Keys.homeTempTodosExpanded] = expanded }
    }

    override suspend fun setHomeDoneGroupExpanded(expanded: Boolean) {
        dataStore.edit { it[Keys.homeDoneGroupExpanded] = expanded }
    }

    override suspend fun setPermissionOnboardingDone(done: Boolean) {
        dataStore.edit { it[Keys.permissionOnboardingDone] = done }
    }
}