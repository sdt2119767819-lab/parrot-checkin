package com.example.dakadaka.pomodoro

/**
 * 番茄钟精准结算哨兵的纯逻辑规则（v0.9.4）：
 * - 距离结束超过 10 秒时最多每 10 秒醒一次核对墙钟，并在剩余 5 秒左右进入精准等待；
 * - 最后 10 秒按实际剩余毫秒精准睡眠，卡着 00:00 触发结算，避免倒计时跌成负数。
 */
object PomodoroWatchdogRules {

    const val PRECISION_WINDOW_MS = 10_000L
    const val EARLY_WAKE_BUFFER_MS = 5_000L
    const val MAX_SLEEP_MS = 10_000L

    /** 下一次哨兵睡眠时长（毫秒）：已到期为 0，最后 10 秒精准睡眠，更早则最多每 10 秒检查一次。 */
    fun nextSleepMillis(remainingMs: Long): Long = when {
        remainingMs <= 0L -> 0L
        remainingMs <= PRECISION_WINDOW_MS -> remainingMs
        else -> minOf(remainingMs - EARLY_WAKE_BUFFER_MS, MAX_SLEEP_MS)
    }

    /** 当前运行中的会话是否已经到点（暂停、无结束时间或尚未到点均返回 false）。 */
    fun isExpired(running: Boolean, endAtMillis: Long, nowMillis: Long): Boolean =
        running && endAtMillis > 0L && nowMillis >= endAtMillis
}