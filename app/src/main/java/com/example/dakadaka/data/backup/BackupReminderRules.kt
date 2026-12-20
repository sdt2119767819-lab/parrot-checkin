package com.example.dakadaka.data.backup

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * v0.9.0 备份防丢纯逻辑：
 * - 导出默认文件名带日期：`鹦鹉打卡-yyyy-MM-dd.json`；
 * - 设置页「上次备份」格式化；超过 14 天未备份，或已有 ≥3 条任务/记录却从未备份时温和提醒。
 */
object BackupReminderRules {

    const val REMINDER_THRESHOLD_DAYS = 14L
    const val DAY_MILLIS = 24L * 60L * 60L * 1000L
    const val MIN_DATA_COUNT_FOR_REMINDER = 3

    private val DATE_PATTERN = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val TIME_PATTERN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    /** 默认导出文件名：例如 鹦鹉打卡-2026-12-19.json（同一天重复导出由系统文件选择器提示覆盖或另存）。 */
    fun defaultExportFileName(date: LocalDate = LocalDate.now()): String =
        "鹦鹉打卡-${date.format(DATE_PATTERN)}.json"

    /** 已有至少 3 条任务 / 打卡记录 / 临时待办 / 日程表时视为「有值得备份的数据」。 */
    fun hasEnoughData(
        taskCount: Int,
        checkInCount: Int,
        tempTodoCount: Int = 0,
        countdownCount: Int = 0,
        schedulePlanCount: Int = 0
    ): Boolean =
        taskCount + checkInCount + tempTodoCount + countdownCount + schedulePlanCount >= MIN_DATA_COUNT_FOR_REMINDER

    /**
     * 是否展示温和备份提醒：
     * - 从未备份：已有 ≥3 条任务/记录才提醒；
     * - 备份过：距上次备份严格超过 14 天才提醒（恰好 14 天不提醒）。
     */
    fun shouldShowReminder(
        lastBackupAtMillis: Long?,
        nowMillis: Long,
        hasEnoughData: Boolean
    ): Boolean {
        if (lastBackupAtMillis == null) return hasEnoughData
        if (lastBackupAtMillis <= 0L) return hasEnoughData
        return nowMillis - lastBackupAtMillis > REMINDER_THRESHOLD_DAYS * DAY_MILLIS
    }

    /** 上次备份文案：有记录显示「上次备份：yyyy-MM-dd HH:mm」，否则「尚未导出过备份」。 */
    fun formatLastBackup(
        lastBackupAtMillis: Long?,
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        if (lastBackupAtMillis == null || lastBackupAtMillis <= 0L) return "尚未导出过备份"
        return "上次备份：" + TIME_PATTERN.format(Instant.ofEpochMilli(lastBackupAtMillis).atZone(zone))
    }
}