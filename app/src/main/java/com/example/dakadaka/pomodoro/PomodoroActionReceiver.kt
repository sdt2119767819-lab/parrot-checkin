package com.example.dakadaka.pomodoro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 常驻通知上的「暂停 / 继续 / 结束」按钮，以及到点兜底闹钟。 */
class PomodoroActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        when (intent.action) {
            ACTION_PAUSE -> PomodoroManager.pause(appContext)
            ACTION_RESUME -> PomodoroManager.resume(appContext)
            ACTION_ABANDON -> PomodoroManager.abandon(appContext)
            ACTION_FINISH -> {
                // 到点广播临时申请一枚 5 秒有界 PARTIAL_WAKE_LOCK，覆盖「退出免打扰 → 发完成通知」窗口；
                // 同时用 goAsync 把进程留住，完成通知发出后（或超时兜底）立即释放短锁
                val pendingResult = goAsync()
                val shortLock = acquireShortWakeLock(appContext)
                PomodoroManager.onFinishAlarm(appContext)
                CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
                    try {
                        delay(HOLD_MILLIS)
                    } finally {
                        runCatching { if (shortLock?.isHeld == true) shortLock.release() }
                        runCatching { pendingResult.finish() }
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_PAUSE = "com.example.dakadaka.action.POMODORO_PAUSE"
        const val ACTION_RESUME = "com.example.dakadaka.action.POMODORO_RESUME"
        const val ACTION_ABANDON = "com.example.dakadaka.action.POMODORO_ABANDON"
        const val ACTION_FINISH = "com.example.dakadaka.action.POMODORO_FINISH"

        /** 覆盖「延迟 400ms 发通知」并留出系统调度余量。 */
        private const val HOLD_MILLIS = 1500L
        private const val SHORT_WAKE_LOCK_TAG = "daka:pomodoro:finish"
        private const val SHORT_WAKE_LOCK_TIMEOUT_MS = 5_000L

        /** 5 秒有界短 WakeLock：仅到点结算瞬间持有，拿不到也不影响结算。 */
        private fun acquireShortWakeLock(context: Context): PowerManager.WakeLock? = runCatching {
            val manager = context.getSystemService(PowerManager::class.java) ?: return@runCatching null
            val lock = manager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, SHORT_WAKE_LOCK_TAG)
            lock.setReferenceCounted(false)
            lock.acquire(SHORT_WAKE_LOCK_TIMEOUT_MS)
            lock
        }.getOrNull()
    }
}