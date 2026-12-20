package com.example.dakadaka.data

import java.time.LocalTime

/** 每日提醒时间的解析与统一格式（HH:mm）。 */
object ReminderTime {

    private val TIME_REGEX = Regex("""^(\d{1,2}):(\d{2})$""")

    fun format(hour: Int, minute: Int): String =
        hour.coerceIn(0, 23).toString().padStart(2, '0') + ":" +
            minute.coerceIn(0, 59).toString().padStart(2, '0')

    fun parse(raw: String?): LocalTime? {
        if (raw.isNullOrBlank()) return null
        val match = TIME_REGEX.matchEntire(raw.trim()) ?: return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return LocalTime.of(hour, minute)
    }

    fun normalize(raw: String?): String? {
        val parsed = parse(raw) ?: return null
        return format(parsed.hour, parsed.minute)
    }

    /** 自定义提醒文案的清洗：去首尾空白、限制长度，空文案视为未设置。 */
    fun normalizeMessage(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() }?.take(REMINDER_MESSAGE_MAX_LENGTH)

    /** 判断某个时刻是否落在免打扰时段内（支持跨午夜，例如 22:00–07:00）。 */
    fun isWithinDnd(time: LocalTime, startRaw: String?, endRaw: String?): Boolean {
        val start = parse(startRaw) ?: return false
        val end = parse(endRaw) ?: return false
        if (start == end) return false
        return if (start < end) {
            !time.isBefore(start) && time.isBefore(end)
        } else {
            !time.isBefore(start) || time.isBefore(end)
        }
    }

    const val REMINDER_MESSAGE_MAX_LENGTH = 60
}