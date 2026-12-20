package com.example.dakadaka.data

import java.time.LocalDate

/** 番茄钟专注记录（领域模型）。 */
data class FocusSession(
    val id: String,
    val taskId: String,
    val date: String,
    val minutes: Int,
    val completedAt: Long
)

/** 专注记录统计与时长格式化。 */
object FocusStats {
    const val MINUTES_PER_HOUR = 60

    /** 满 60 分钟格式化为「X 小时 Y 分钟」，否则「Y 分钟」。 */
    fun formatDuration(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        return if (safe >= MINUTES_PER_HOUR) {
            val hours = safe / MINUTES_PER_HOUR
            val rest = safe % MINUTES_PER_HOUR
            "$hours 小时 $rest 分钟"
        } else {
            "$safe 分钟"
        }
    }

    fun totalMinutes(sessions: List<FocusSession>): Int = sessions.sumOf { it.minutes.coerceAtLeast(0) }

    fun sessionsForTask(sessions: List<FocusSession>, taskId: String): List<FocusSession> =
        sessions.filter { it.taskId == taskId }

    /** 统计 date 落在 [start, end] 内的专注记录。 */
    fun sessionsInRange(sessions: List<FocusSession>, start: LocalDate, end: LocalDate): List<FocusSession> =
        sessions.filter { session ->
            val date = DateText.parse(session.date) ?: return@filter false
            !date.isBefore(start) && !date.isAfter(end)
        }
}