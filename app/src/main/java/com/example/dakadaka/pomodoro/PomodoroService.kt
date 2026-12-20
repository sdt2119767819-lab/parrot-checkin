package com.example.dakadaka.pomodoro

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 番茄钟前台服务：在通知栏常驻显示剩余时间与暂停/结束按钮，
 * 保证计时期间进程不被轻易回收；真正的计时状态由 [PomodoroManager] 持有。
 *
 * v0.9.4 四重到点结算中的服务侧能力：
 * 1. 运行态启动一支只结算、不刷新通知、不持长锁的精准哨兵协程（亮屏切其他 App 也卡 00:00 结算）；
 * 2. `ACTION_FINISH` 可由 setAlarmClock 直接拉起前台服务，冷启动严格先 startForeground；
 * 3. 收到 `state == null` 时立即移除通知栏倒计时与常驻通知，延迟 900ms 再 stopSelf，保护 400ms 完成通知窗口；
 * 4. 动态监听亮屏 / 解锁广播，亮屏瞬间核对墙钟并结算已经到期的会话。
 */
class PomodoroService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var foregroundStarted = false
    private var lastNotifyKey: OngoingNotifyKey? = null
    private var finishWatchdogJob: Job? = null
    private var watchdogEndAt: Long = 0L
    private var stopJob: Job? = null
    private var screenReceiver: BroadcastReceiver? = null

    override fun onCreate() {
        super.onCreate()
        PomodoroManager.restoreIfActive(applicationContext)
        registerScreenReceiver()
        val initial = PomodoroManager.state.value
        if (initial != null) {
            startInForeground(initial)
        }
        scope.launch {
            PomodoroManager.state.collect { state ->
                if (state == null) {
                    syncWatchdog(null)
                    if (foregroundStarted || lastNotifyKey != null) {
                        removeForegroundAndStop()
                    }
                } else {
                    // 延迟退场期间用户又开启了新会话：取消停止并重新进入前台
                    stopJob?.cancel()
                    stopJob = null
                    syncWatchdog(state)
                    if (!foregroundStarted) {
                        startInForeground(state)
                    } else {
                        refreshOngoingIfNeeded(state)
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        PomodoroManager.restoreIfActive(applicationContext)
        if (intent?.action == ACTION_FINISH) {
            if (!foregroundStarted) {
                val current = PomodoroManager.state.value
                if (current != null) {
                    startInForeground(current)
                } else {
                    // 冷启动被 startForegroundService 拉起但会话已结算：先满足前台服务契约
                    startSettlingForeground()
                }
            }
            PomodoroManager.onFinishAlarm(applicationContext)
            if (PomodoroManager.state.value == null) {
                removeForegroundAndStop()
                return START_NOT_STICKY
            }
            return START_STICKY
        }

        val state = PomodoroManager.state.value
        if (state == null) {
            // 任何通过 startForegroundService 启动的路径都先满足 startForeground 契约再安全退场
            if (!foregroundStarted) startSettlingForeground()
            removeForegroundAndStop()
            return START_NOT_STICKY
        }
        if (!foregroundStarted) {
            startInForeground(state)
        } else {
            refreshOngoingIfNeeded(state)
        }
        return START_STICKY
    }

    private fun registerScreenReceiver() {
        if (screenReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT ->
                        PomodoroManager.checkIfExpired(applicationContext)
                }
            }
        }
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            screenReceiver = receiver
        }
    }

    private fun unregisterScreenReceiver() {
        val receiver = screenReceiver ?: return
        screenReceiver = null
        runCatching { unregisterReceiver(receiver) }
    }

    private fun refreshOngoingIfNeeded(state: PomodoroState) {
        val key = state.toNotifyKey()
        if (key == lastNotifyKey) return
        lastNotifyKey = key
        val manager = getSystemService(NotificationManager::class.java)
        runCatching {
            manager?.notify(
                PomodoroNotifier.ONGOING_NOTIFICATION_ID,
                PomodoroNotifier.ongoingNotification(this, state)
            )
        }
    }

    private fun startInForeground(state: PomodoroState) {
        val ok = startForegroundWithNotification(PomodoroNotifier.ongoingNotification(this, state))
        if (ok) {
            lastNotifyKey = state.toNotifyKey()
        }
    }

    private fun startSettlingForeground() {
        startForegroundWithNotification(PomodoroNotifier.settlingNotification(this))
    }

    private fun startForegroundWithNotification(notification: Notification): Boolean {
        val ok = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    PomodoroNotifier.ONGOING_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(PomodoroNotifier.ONGOING_NOTIFICATION_ID, notification)
            }
        }.isSuccess
        foregroundStarted = ok
        if (!ok) {
            // 极端情况下系统不允许前台服务：计时仍由 PomodoroManager 与闹钟继续，不崩溃
            stopSelf()
        }
        return ok
    }

    /**
     * 安全退场（v0.9.4）：
     * 第一步立即移除前台通知与常驻倒计时，保证 00:00 瞬间不再出现负秒；
     * 第二步延迟 900ms 再 stopSelf，让 finishInternal 的「退出免打扰 → 400ms → 完成通知」完整走完。
     */
    private fun removeForegroundAndStop() {
        if (stopJob?.isActive == true) return
        runCatching {
            // minSdk = 26，直接使用 API 24+ 的 stopForeground(int)
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
        foregroundStarted = false
        lastNotifyKey = null
        PomodoroNotifier.cancelOngoing(this)
        stopJob = scope.launch {
            delay(STOP_SELF_DELAY_MS)
            stopJob = null
            if (PomodoroManager.state.value == null) {
                stopSelf()
            }
        }
    }

    /** 精准结算哨兵：只在运行态工作，只读墙钟并在到点瞬间触发结算，绝不调用 notify()。 */
    private fun syncWatchdog(state: PomodoroState?) {
        if (state == null || !state.running || state.endAtMillis <= 0L) {
            finishWatchdogJob?.cancel()
            finishWatchdogJob = null
            watchdogEndAt = 0L
            return
        }
        if (finishWatchdogJob?.isActive == true && watchdogEndAt == state.endAtMillis) return
        finishWatchdogJob?.cancel()
        watchdogEndAt = state.endAtMillis
        val targetEndAt = state.endAtMillis
        finishWatchdogJob = scope.launch {
            while (isActive) {
                val current = PomodoroManager.state.value ?: break
                if (!current.running || current.endAtMillis != targetEndAt) break
                val remainingMs = current.endAtMillis - System.currentTimeMillis()
                if (remainingMs <= 0L) {
                    PomodoroManager.onFinishAlarm(applicationContext)
                    break
                }
                val sleepMs = PomodoroWatchdogRules.nextSleepMillis(remainingMs)
                if (sleepMs <= 0L) {
                    PomodoroManager.onFinishAlarm(applicationContext)
                    break
                }
                delay(sleepMs)
            }
        }
    }

    override fun onDestroy() {
        finishWatchdogJob?.cancel()
        finishWatchdogJob = null
        stopJob?.cancel()
        stopJob = null
        unregisterScreenReceiver()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // v0.9.3：通知去重键与状态映射见文件末尾的顶层声明；v0.9.4：新增直连前台服务的到点动作
    companion object {
        /** 主闹钟直连前台服务的动作，与备份广播 [PomodoroActionReceiver.ACTION_FINISH] 完全独立。 */
        const val ACTION_FINISH = "com.example.dakadaka.action.POMODORO_FINISH_SERVICE"

        /** 收到 state == null 后延迟退场，覆盖 400ms 免打扰恢复与完成通知发送窗口。 */
        private const val STOP_SELF_DELAY_MS = 900L

        fun start(context: Context) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, PomodoroService::class.java)
            runCatching { ContextCompat.startForegroundService(appContext, intent) }
        }
    }
}

/**
 * 通知去重键：运行态只保留 running / endAtMillis / taskId，绝不包含每秒变化的剩余秒数；
 * 暂停态（running == false）才附带暂停瞬间的剩余秒数用于展示。
 */
internal data class OngoingNotifyKey(
    val running: Boolean,
    val endAtMillis: Long,
    val taskId: String,
    val pausedRemainingSeconds: Int? = null
)

internal fun PomodoroState.toNotifyKey(): OngoingNotifyKey = OngoingNotifyKey(
    running = running,
    endAtMillis = if (running) endAtMillis else 0L,
    taskId = taskId,
    pausedRemainingSeconds = if (running) null else remainingSeconds
)