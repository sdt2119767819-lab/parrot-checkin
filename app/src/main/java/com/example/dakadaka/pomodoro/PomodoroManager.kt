package com.example.dakadaka.pomodoro

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.edit
import androidx.core.net.toUri
import com.example.dakadaka.DakaApplication
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.TaskIconCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** 正在进行（或暂停中）的番茄钟会话。 */
data class PomodoroState(
    val taskId: String,
    val taskName: String,
    val taskEmoji: String,
    val totalSeconds: Int,
    val remainingSeconds: Int,
    val running: Boolean,
    /** 运行中时预计结束的本地时间戳（毫秒）；暂停时为 0。 */
    val endAtMillis: Long,
    /** 本次会话是否由 App 打开并需要结束时恢复的免打扰。 */
    val dndApplied: Boolean = false
) {
    val totalMinutes: Int get() = (totalSeconds + 59) / 60
    val progress: Float
        get() = if (totalSeconds <= 0) 0f else (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
}

/** 自然倒计时结束时发出的一次性事件（通知之外，用于正在看计时页时显示完成面板）。 */
data class PomodoroFinished(
    val taskId: String,
    val taskName: String,
    val taskEmoji: String,
    val minutes: Int
)

/**
 * 番茄钟会话管理器（进程内单例）：
 * - 用本地时间戳计算剩余秒数，切到后台/息屏后回来仍然准确；
 * - 开始计时时如果已授予「免打扰」权限，会临时把系统切到「优先」免打扰，暂停/结束/放弃后恢复；
 * - 用户中途手动改过免打扰则不覆盖用户设置；
 * - 用双路径 AlarmManager 兜底结算（v0.9.5 主备互换）：主闹钟 setAlarmClock 触发广播接收器（自带短锁与 goAsync），
 *   备份闹钟晚 1.5 秒拉起前台服务；
 *   不再持有计时期间的长 WakeLock，仅到点结算瞬间申请 5 秒有界 WakeLock 护送完成通知；
 * - 计时协程只在前台活跃时运行（250ms 刷新 UI），切到后台停止空转，
 *   后台由前台服务精准哨兵、系统闹钟与亮屏检查共同保证到点结算，通知栏由原生 Chronometer 实时跳秒；
 * - 结束时恢复本次会话开启的免打扰，若未改动过免打扰则立即发完成通知，否则等待 400ms 再发，不自动帮任务打卡。
 */
object PomodoroManager {

    const val MIN_MINUTES = POMODORO_MIN_MINUTES
    const val MAX_MINUTES = POMODORO_MAX_MINUTES
    const val DEFAULT_MINUTES = POMODORO_DEFAULT_MINUTES

    private const val PREFS_SESSION = "pomodoro_session"
    private const val PREFS_UI = "pomodoro_prefs"
    private const val KEY_PREF_MINUTES = "preferred_minutes"

    private const val KEY_TASK_ID = "task_id"
    private const val KEY_TASK_NAME = "task_name"
    private const val KEY_TASK_EMOJI = "task_emoji"
    private const val KEY_TOTAL = "total_seconds"
    private const val KEY_REMAINING = "remaining_seconds"
    private const val KEY_RUNNING = "running"
    private const val KEY_END_AT = "end_at"
    private const val KEY_DND = "dnd_applied"
    private const val KEY_PREV_FILTER = "previous_filter"

    /** 备份广播闹钟的请求码（与主服务闹钟必须独立）。 */
    const val FINISH_REQUEST_CODE = 0x9052
    /** 主闹钟直连 PomodoroService 的请求码（与备份广播必须独立）。 */
    const val FINISH_SERVICE_REQUEST_CODE = 0x9054
    private const val SHOW_REQUEST_CODE = 0x9053
    internal const val FINISH_BROADCAST_DATA = "daka://pomodoro/finish"
    internal const val FINISH_SERVICE_DATA = "daka://pomodoro/finish-service"
    /** 备份广播在结束时刻之后 1.5 秒触发，给主服务闹钟留出先结算的时间。 */
    private const val BACKUP_ALARM_DELAY_MS = 1_500L
    /** 自然完成后等系统跨进程退出免打扰的缓冲时间（毫秒）。 */
    private const val FINISH_NOTIFY_DELAY_MS = 400L
    /** 前台 UI 刷新间隔（毫秒）。 */
    private const val TICK_MILLIS = 250L
    /** 结算瞬间的有界短 WakeLock：覆盖退出免打扰与 400ms 延迟完成通知。 */
    private const val FINISH_WAKE_LOCK_TAG = "daka:pomodoro:finish-core"
    private const val FINISH_WAKE_LOCK_TIMEOUT_MS = 5_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow<PomodoroState?>(null)
    val state: StateFlow<PomodoroState?> = _state.asStateFlow()

    private val _finishedEvents = MutableSharedFlow<PomodoroFinished>(extraBufferCapacity = 4)
    val finishedEvents: SharedFlow<PomodoroFinished> = _finishedEvents.asSharedFlow()

    private var appContext: Context? = null
    private var initialized = false
    private var tickerJob: Job? = null
    private var finishNotifyJob: Job? = null
    private var previousFilter: Int = NotificationManager.INTERRUPTION_FILTER_ALL
    /** 宿主 Activity 是否处于前台；只有前台才运行 UI 刷新协程，后台不再空转唤醒 CPU。 */
    private var hostInForeground = false

    /** 读取上次选择的专注时长（分钟）。 */
    fun preferredMinutes(context: Context): Int =
        context.applicationContext
            .getSharedPreferences(PREFS_UI, Context.MODE_PRIVATE)
            .getInt(KEY_PREF_MINUTES, DEFAULT_MINUTES)
            .coerceIn(MIN_MINUTES, MAX_MINUTES)

    fun setPreferredMinutes(context: Context, minutes: Int) {
        context.applicationContext
            .getSharedPreferences(PREFS_UI, Context.MODE_PRIVATE)
            .edit {
                putInt(KEY_PREF_MINUTES, minutes.coerceIn(MIN_MINUTES, MAX_MINUTES))
            }
    }

    /** 是否已经拿到修改系统免打扰策略的权限。 */
    fun canChangeDnd(context: Context): Boolean {
        val manager = context.applicationContext.getSystemService(NotificationManager::class.java)
            ?: return false
        return runCatching { manager.isNotificationPolicyAccessGranted }.getOrDefault(false)
    }

    /** 进程启动时调用：如果上次有未结束的会话，恢复计时（已经到点则直接结算）。 */
    fun restoreIfActive(context: Context) {
        ensureInit(context)
    }

    /** Activity 回到前台：标记前台活跃、立即按 endAtMillis 重算剩余时间，并只在真实可计时时启动 UI 刷新。 */
    fun onHostResume(context: Context) {
        ensureInit(context)
        hostInForeground = true
        val current = _state.value ?: return
        tryApplyDndIfGrantedInternal()
        PomodoroService.start(context)
        if (current.running) {
            val remaining = remainingNow(current)
            if (remaining <= 0) {
                finishInternal(context)
                return
            }
            if (remaining != current.remainingSeconds) {
                _state.value = current.copy(remainingSeconds = remaining)
                persist()
            }
            startTicker()
        }
    }

    /** Activity 退到后台：停止 UI 刷新协程，后台计时交给前台服务哨兵、系统闹钟与原生倒计时通知。 */
    fun onHostPause() {
        hostInForeground = false
        stopTicker()
    }

    /** 亮屏 / 解锁后立即核对墙钟：已经到点就立刻结算，避免看到负倒计时。 */
    fun checkIfExpired(context: Context) {
        ensureInit(context)
        val ctx = appContext ?: context.applicationContext
        val current = _state.value ?: return
        if (PomodoroWatchdogRules.isExpired(current.running, current.endAtMillis, System.currentTimeMillis())) {
            finishInternal(ctx)
        }
    }

    /** 开始一个新的番茄钟；已有会话进行中时返回 false，不打断当前会话。 */
    fun start(context: Context, task: HabitTask, minutes: Int): Boolean {
        ensureInit(context)
        if (_state.value != null) return false
        val safeMinutes = minutes.coerceIn(MIN_MINUTES, MAX_MINUTES)
        val totalSeconds = safeMinutes * 60
        val endAt = System.currentTimeMillis() + totalSeconds * 1000L
        previousFilter = NotificationManager.INTERRUPTION_FILTER_ALL
        _state.value = PomodoroState(
            taskId = task.id,
            taskName = task.name,
            taskEmoji = task.emoji,
            totalSeconds = totalSeconds,
            remainingSeconds = totalSeconds,
            running = true,
            endAtMillis = endAt,
            dndApplied = false
        )
        persist()
        PomodoroNotifier.ensureChannels(context)
        tryApplyDndIfGrantedInternal()
        // v0.9.3：不再申请整段 WakeLock，后台计时交给精确闹钟与系统原生倒计时通知
        if (hostInForeground) startTicker()
        scheduleFinishAlarm(context, endAt)
        PomodoroService.start(context)
        return true
    }

    fun pause(context: Context) {
        ensureInit(context)
        val current = _state.value ?: return
        if (!current.running) return
        val remaining = remainingNow(current)
        if (remaining <= 0) {
            finishInternal(context)
            return
        }
        // 暂停时先恢复本次会话开启的免打扰，继续专注时会重新开启
        restoreDndInternal()
        cancelFinishAlarm(context)
        _state.value = current.copy(
            running = false,
            remainingSeconds = remaining,
            endAtMillis = 0L,
            dndApplied = false
        )
        persist()
        stopTicker()
    }

    fun resume(context: Context) {
        ensureInit(context)
        val current = _state.value ?: return
        if (current.running) return
        val remaining = current.remainingSeconds.coerceAtLeast(1)
        val newEndAt = System.currentTimeMillis() + remaining * 1000L
        _state.value = current.copy(
            running = true,
            endAtMillis = newEndAt,
            dndApplied = false
        )
        persist()
        tryApplyDndIfGrantedInternal()
        if (hostInForeground) startTicker()
        scheduleFinishAlarm(context, newEndAt)
        PomodoroService.start(context)
    }

    /** 放弃本次专注：恢复免打扰、停止计时，不发送完成通知。 */
    fun abandon(context: Context) {
        ensureInit(context)
        if (_state.value == null) return
        val ctx = appContext ?: context.applicationContext
        cancelFinishAlarm(ctx)
        restoreDndInternal()
        stopTicker()
        _state.value = null
        persist()
        PomodoroNotifier.cancelOngoing(ctx)
    }

    /** AlarmManager 到点兜底：真正到点就结算，略早唤醒则重新排闹钟并确保计时继续。 */
    fun onFinishAlarm(context: Context) {
        ensureInit(context)
        val ctx = appContext ?: context.applicationContext
        val current = _state.value ?: return
        if (!current.running) return
        val remaining = remainingNow(current)
        if (remaining <= 0) {
            finishInternal(ctx)
        } else {
            scheduleFinishAlarm(ctx, current.endAtMillis)
            // 后台被提前唤醒时只重新排闹钟，不启动 UI ticker 空转
            if (hostInForeground) startTicker()
            PomodoroService.start(ctx)
        }
    }

    /** 用户从系统设置授权返回后调用：如果会话还在且免打扰尚未打开，现在补开。 */
    fun tryApplyDndIfGranted(context: Context) {
        ensureInit(context)
        tryApplyDndIfGrantedInternal()
    }

    @SuppressLint("MissingPermission")
    private fun tryApplyDndIfGrantedInternal() {
        val context = appContext ?: return
        val current = _state.value ?: return
        // 只有运行中的专注才需要临时开启免打扰；暂停态已经恢复过系统设置
        if (!current.running) return
        if (current.dndApplied) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val granted = runCatching { manager.isNotificationPolicyAccessGranted }.getOrDefault(false)
        if (!granted) return
        val filter = runCatching { manager.currentInterruptionFilter }.getOrNull() ?: return
        // 仅当系统当前完全放行通知时才由本次会话临时开启「优先」免打扰；
        // 如果用户本来就开着某种免打扰，则不去改动它。
        if (filter != NotificationManager.INTERRUPTION_FILTER_ALL) return
        val ok = runCatching {
            manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        }.isSuccess
        if (ok) {
            previousFilter = NotificationManager.INTERRUPTION_FILTER_ALL
            _state.value = current.copy(dndApplied = true)
            persist()
        }
    }

    /**
     * 恢复系统免打扰。
     *
     * 说明：部分国产系统（ColorOS / HyperOS 等）开启免打扰后，`currentInterruptionFilter`
     * 返回的可能是 `INTERRUPTION_FILTER_NONE` 或 `INTERRUPTION_FILTER_ALARMS` 而不是 `PRIORITY`，
     * 所以这里不再只认 `PRIORITY`，改为「只要当前不是完全放行」就处理。
     *
     * @param forceTurnOffOnFinish 自然倒计时完成时为 true：专注结束必须让系统回到完全放行，
     * 避免「时间到了但手机还卡在免打扰、完成通知被吞掉」。
     */
    @SuppressLint("MissingPermission")
    private fun restoreDndInternal(forceTurnOffOnFinish: Boolean = false) {
        val context = appContext ?: return
        val current = _state.value ?: return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val granted = runCatching { manager.isNotificationPolicyAccessGranted }.getOrDefault(false)
        if (!granted) return
        val filter = runCatching { manager.currentInterruptionFilter }.getOrNull() ?: return
        if (forceTurnOffOnFinish) {
            // 自然完成：只要系统处于任何免打扰状态就强制切回全部放行
            if (filter != NotificationManager.INTERRUPTION_FILTER_ALL) {
                runCatching { manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL) }
            }
            return
        }
        // 暂停 / 放弃：只还原本次会话自己打开的免打扰，不覆盖用户中途手动切换的选择
        if (!current.dndApplied) return
        if (filter == NotificationManager.INTERRUPTION_FILTER_ALL) return
        runCatching { manager.setInterruptionFilter(previousFilter) }
    }

    /** 自然完成时主动震一下：看屏幕或揣兜里都能感知到时间结束。 */
    private fun vibrateOnFinished(context: Context) {
        val app = context.applicationContext as? DakaApplication
        if (app == null) {
            vibratePattern(context)
            return
        }
        scope.launch {
            val enabled = runCatching {
                app.settingsRepository.settings.first().hapticEnabled
            }.getOrDefault(true)
            if (enabled) vibratePattern(context.applicationContext)
        }
    }

    @Suppress("DEPRECATION")
    private fun vibratePattern(context: Context) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                context.getSystemService(Vibrator::class.java)
            } ?: return@runCatching
            if (!vibrator.hasVibrator()) return@runCatching
            // 双脉冲：短-停-短，明确但不扰人（minSdk 已是 26，可直接用 VibrationEffect）
            vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 260L, 130L, 260L), -1))
        }
    }

    private fun ensureInit(context: Context) {
        if (initialized) return
        appContext = context.applicationContext
        initialized = true
        restoreFromPrefs()
    }

    private fun restoreFromPrefs() {
        val context = appContext ?: return
        val prefs = context.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE)
        val taskId = prefs.getString(KEY_TASK_ID, null) ?: return
        val total = prefs.getInt(KEY_TOTAL, 0)
        if (total <= 0) {
            prefs.edit { clear() }
            return
        }
        val taskName = prefs.getString(KEY_TASK_NAME, "").orEmpty()
        val taskEmoji = prefs.getString(KEY_TASK_EMOJI, TaskIconCatalog.DEFAULT_ICON).orEmpty()
        val running = prefs.getBoolean(KEY_RUNNING, false)
        val storedRemaining = prefs.getInt(KEY_REMAINING, total).coerceIn(0, total)
        val endAt = prefs.getLong(KEY_END_AT, 0L)
        val dndApplied = prefs.getBoolean(KEY_DND, false)
        previousFilter = prefs.getInt(KEY_PREV_FILTER, NotificationManager.INTERRUPTION_FILTER_ALL)

        val restored = PomodoroState(
            taskId = taskId,
            taskName = taskName,
            taskEmoji = taskEmoji,
            totalSeconds = total,
            remainingSeconds = if (running) remainingFor(endAt, total) else storedRemaining,
            running = running,
            endAtMillis = if (running) endAt else 0L,
            dndApplied = dndApplied
        )
        if (restored.running && restored.remainingSeconds <= 0) {
            _state.value = restored
            finishInternal(context)
            return
        }
        _state.value = restored
        if (restored.running) {
            // 运行态且未到期：重新排结束闹钟，防止进程重启/系统清理后丢失兜底；
            // UI ticker 等 Activity 回到前台由 onHostResume 再启动
            scheduleFinishAlarm(context, restored.endAtMillis)
            tryApplyDndIfGrantedInternal()
            if (hostInForeground) startTicker()
        } else if (restored.dndApplied) {
            // 兼容旧版本暂停后残留的免打扰标记：恢复系统设置后清掉标记
            restoreDndInternal()
            _state.value = restored.copy(dndApplied = false)
            persist()
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        if (!hostInForeground) return
        tickerJob = scope.launch {
            while (isActive) {
                val current = _state.value
                if (current == null || !current.running) break
                val remaining = remainingNow(current)
                if (remaining <= 0) {
                    finishInternal(appContext ?: break)
                    break
                }
                if (remaining != current.remainingSeconds) {
                    _state.value = current.copy(remainingSeconds = remaining)
                }
                delay(TICK_MILLIS)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    /**
     * 幂等结算：ticker 与到点闹钟同时触发时只结算一次、只发一条完成通知。
     * 顺序：取消闹钟 → 停止计时 → 按需恢复免打扰 → 清状态 → 撤常驻通知 → 写专注记录 → 震动
     * → 若本次会话改过免打扰则等 400ms 再发完成通知，否则立即发出。
     */
    @Synchronized
    private fun finishInternal(context: Context) {
        val current = _state.value ?: return
        val wasDndApplied = current.dndApplied
        val finished = PomodoroFinished(
            taskId = current.taskId,
            taskName = current.taskName,
            taskEmoji = current.taskEmoji,
            minutes = current.totalMinutes
        )
        // v0.9.4：无论由哨兵、主服务闹钟、备份广播还是亮屏触发，都在结算入口自持一枚 5 秒有界短锁，
        // 护送「退出免打扰 → 400ms → 完成通知」整段流程，避免被 ColorOS 等系统后台冻结
        val finishWakeLock = acquireFinishWakeLock(context)
        cancelFinishAlarm(context)
        stopTicker()
        // 本次会话没改过系统免打扰时绝不强行改动用户原有设置，也不空等延迟
        if (wasDndApplied) {
            restoreDndInternal(forceTurnOffOnFinish = true)
        }
        _state.value = null
        persist()
        // 自然完成才写入专注记录（放弃、中途暂停不写）；异步落库，不影响免打扰恢复与通知
        (context.applicationContext as? DakaApplication)?.recordFocusSession(
            taskId = finished.taskId,
            minutes = finished.minutes
        )
        PomodoroNotifier.cancelOngoing(context)
        _finishedEvents.tryEmit(finished)
        vibrateOnFinished(context)
        val appContext = context.applicationContext
        if (!wasDndApplied) {
            // 未改动过免打扰：无需等待，立刻发完成通知
            try {
                PomodoroNotifier.showFinished(appContext, finished)
            } finally {
                releaseFinishWakeLockIfIdle(finishWakeLock)
            }
            return
        }
        // 退出免打扰是跨进程异步的，等系统真正退出后再发完成通知；短锁与前台服务的延迟退场共同护送
        finishNotifyJob = scope.launch {
            try {
                delay(FINISH_NOTIFY_DELAY_MS)
                PomodoroNotifier.showFinished(appContext, finished)
            } finally {
                releaseFinishWakeLockIfIdle(finishWakeLock)
            }
        }
    }

    private fun acquireFinishWakeLock(context: Context): PowerManager.WakeLock? = runCatching {
        val manager = context.getSystemService(PowerManager::class.java) ?: return@runCatching null
        val lock = manager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, FINISH_WAKE_LOCK_TAG)
        lock.setReferenceCounted(false)
        lock.acquire(FINISH_WAKE_LOCK_TIMEOUT_MS)
        lock
    }.getOrNull()

    /** 只有当前确实没有新会话时才释放，避免误放刚启动的新会话；否则交给 5 秒超时自动释放。 */
    private fun releaseFinishWakeLockIfIdle(lock: PowerManager.WakeLock?) {
        if (_state.value == null) {
            runCatching { if (lock?.isHeld == true) lock.release() }
        }
    }

    /**
     * v0.9.5 双路径闹钟（主备互换）：
     * - 主闹钟：setAlarmClock 触发标准广播 PomodoroActionReceiver（各厂商解冻放行率最高，接收器自带 goAsync + 短 WakeLock）；
     * - 备份闹钟：结束时刻 +1.5 秒拉起 PomodoroService 前台服务（ACTION_FINISH），主广播被拦截时兜底；
     * 配合服务内哨兵与亮屏检查，四路互补且幂等结算只执行一次。
     */
    private fun scheduleFinishAlarm(context: Context, endAtMillis: Long) {
        if (endAtMillis <= 0L) return
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            manager.canScheduleExactAlarms()
        val broadcastPending = buildFinishBroadcastPendingIntent(
            context,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val showIntent = buildShowPendingIntent(context)
        val alarmClockOk = runCatching {
            manager.setAlarmClock(
                AlarmManager.AlarmClockInfo(endAtMillis, showIntent),
                broadcastPending
            )
        }.isSuccess
        if (!alarmClockOk) {
            val exactOk = canExact && runCatching {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAtMillis, broadcastPending)
            }.isSuccess
            if (!exactOk) {
                runCatching {
                    manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAtMillis, broadcastPending)
                }
            }
        }

        // 备份服务闹钟独立存在：广播主路径被系统策略吞掉时，+1.5 秒由前台服务兜底结算
        val backupAt = endAtMillis + BACKUP_ALARM_DELAY_MS
        val servicePending = buildFinishServicePendingIntent(
            context,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (canExact) {
            val backupExactOk = runCatching {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, backupAt, servicePending)
            }.isSuccess
            if (!backupExactOk) {
                runCatching {
                    manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, backupAt, servicePending)
                }
            }
        } else {
            runCatching {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, backupAt, servicePending)
            }
        }
    }

    /** v0.9.5：设置页切换实时跳秒后立即刷新运行中的常驻通知。 */
    fun refreshOngoingNotification(context: Context) {
        val current = _state.value ?: return
        if (!current.running) return
        PomodoroNotifier.refreshOngoing(context.applicationContext, current)
    }

    /** setAlarmClock 需要的「点闹钟图标要打开的页面」。 */
    private fun buildShowPendingIntent(context: Context): PendingIntent? {
        val taskId = _state.value?.taskId ?: return null
        val intent = Intent(context, com.example.dakadaka.MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(PomodoroNotifier.EXTRA_OPEN_POMODORO, taskId)
        }
        return PendingIntent.getActivity(
            context,
            SHOW_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun cancelFinishAlarm(context: Context) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val servicePending = PendingIntent.getForegroundService(
            context,
            FINISH_SERVICE_REQUEST_CODE,
            buildFinishServiceIntent(context),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (servicePending != null) {
            manager.cancel(servicePending)
            servicePending.cancel()
        }
        val broadcastPending = PendingIntent.getBroadcast(
            context,
            FINISH_REQUEST_CODE,
            buildFinishBroadcastIntent(context),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (broadcastPending != null) {
            manager.cancel(broadcastPending)
            broadcastPending.cancel()
        }
    }

    private fun buildFinishServiceIntent(context: Context): Intent =
        Intent(context, PomodoroService::class.java).apply {
            action = PomodoroService.ACTION_FINISH
            data = FINISH_SERVICE_DATA.toUri()
        }

    private fun buildFinishBroadcastIntent(context: Context): Intent =
        Intent(context, PomodoroActionReceiver::class.java).apply {
            action = PomodoroActionReceiver.ACTION_FINISH
            data = FINISH_BROADCAST_DATA.toUri()
        }

    private fun buildFinishServicePendingIntent(context: Context, flags: Int): PendingIntent =
        PendingIntent.getForegroundService(
            context,
            FINISH_SERVICE_REQUEST_CODE,
            buildFinishServiceIntent(context),
            flags
        )

    private fun buildFinishBroadcastPendingIntent(context: Context, flags: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            FINISH_REQUEST_CODE,
            buildFinishBroadcastIntent(context),
            flags
        )

    private fun remainingNow(state: PomodoroState): Int =
        remainingFor(state.endAtMillis, state.totalSeconds)

    private fun remainingFor(endAtMillis: Long, totalSeconds: Int): Int {
        if (endAtMillis <= 0L) return 0
        val delta = endAtMillis - System.currentTimeMillis()
        if (delta <= 0L) return 0
        return ((delta + 999L) / 1000L).toInt().coerceIn(0, totalSeconds)
    }

    private fun persist() {
        val context = appContext ?: return
        val prefs = context.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE)
        val current = _state.value
        if (current == null) {
            prefs.edit { clear() }
            return
        }
        prefs.edit {
            putString(KEY_TASK_ID, current.taskId)
            putString(KEY_TASK_NAME, current.taskName)
            putString(KEY_TASK_EMOJI, current.taskEmoji)
            putInt(KEY_TOTAL, current.totalSeconds)
            putInt(KEY_REMAINING, current.remainingSeconds)
            putBoolean(KEY_RUNNING, current.running)
            putLong(KEY_END_AT, current.endAtMillis)
            putBoolean(KEY_DND, current.dndApplied)
            putInt(KEY_PREV_FILTER, previousFilter)
        }
    }
}