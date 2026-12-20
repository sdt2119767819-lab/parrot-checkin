package com.example.dakadaka.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 任务到期后的处理方式。 */
enum class ExpireAction {
    /** 保留全部记录，自动移入「已暂停 / 已归档」列表。 */
    ARCHIVE,
    /** 到期后移入回收站（v0.9.2 起不再静默永久删除，可在设置 → 回收站恢复或清理）。 */
    DELETE;

    companion object {
        fun fromStorage(raw: String?): ExpireAction =
            if (raw == DELETE.name) DELETE else ARCHIVE
    }
}

/** 单日打卡记录：次数、是否达标、是否请假、一句话随笔。done 与 skipped 互斥。 */
data class CheckInRecord(
    val date: String,
    val count: Int = 1,
    val done: Boolean = true,
    val note: String? = null,
    val skipped: Boolean = false
)

/** 新建 / 编辑任务面板提交的内容；durationDays 为 null 表示永久任务。 */
data class TaskEditInput(
    val name: String,
    val emoji: String,
    val colorIndex: Int,
    val reminderTime: String?,
    val reminderMessage: String?,
    val paused: Boolean = false,
    val durationDays: Int? = null,
    val expireAction: ExpireAction = ExpireAction.ARCHIVE,
    val frequencyType: FrequencyType = FrequencyType.DAILY,
    val frequencyValue: Int = TaskFrequency.ALL_DAYS_MASK,
    val dailyTarget: Int = 1,
    val timeSlot: TimeSlot = TimeSlot.ANYTIME
)

/** 一个打卡任务；checkIns 存已达标完成的日期（yyyy-MM-dd），checkInRecords 保留次数与随笔。 */
data class HabitTask(
    val id: String,
    val name: String,
    val emoji: String,
    val colorIndex: Int,
    val createdDate: String,
    val checkIns: Set<String> = emptySet(),
    val sortOrder: Int = 0,
    /** 每日提醒时间，格式 HH:mm；null 表示不提醒。 */
    val reminderTime: String? = null,
    /** 自定义提醒文案；null 或空白表示使用默认文案。 */
    val reminderMessage: String? = null,
    /** 暂停：不在首页显示、不响提醒，但保留全部打卡记录。 */
    val paused: Boolean = false,
    /** 有效期最后一天（ISO yyyy-MM-dd，当天仍可打卡）；null 表示永久有效。 */
    val endDate: String? = null,
    /** 到期后的处理方式（仅 endDate 非空时生效）。 */
    val expireAction: ExpireAction = ExpireAction.ARCHIVE,
    /** 打卡频率：每天 / 指定星期 / 每周 N 次。 */
    val frequencyType: FrequencyType = FrequencyType.DAILY,
    /** 指定星期掩码（1..127）或每周目标天数（1..6）；DAILY 固定 127。 */
    val frequencyValue: Int = TaskFrequency.ALL_DAYS_MASK,
    /** 每日目标次数（1..20）。 */
    val dailyTarget: Int = 1,
    /** 某天的完整打卡记录（含未达标次数与随笔）；旧数据只读 checkIns 时自动兼容。 */
    val checkInRecords: Map<String, CheckInRecord> = emptyMap(),
    /** 所属时段：随时 / 晨间 / 晚间。 */
    val timeSlot: TimeSlot = TimeSlot.ANYTIME,
    /** v0.9.2 回收站删除时间戳（毫秒）；null 表示正常任务，非空表示在回收站中。 */
    val deletedAt: Long? = null
) {
    /** 某天已完成次数；只有 checkIns 的旧数据按 1 次处理。 */
    fun countOn(dateKey: String): Int =
        checkInRecords[dateKey]?.count ?: if (dateKey in checkIns) 1 else 0

    /** 某天的一句话随笔。 */
    fun noteOn(dateKey: String): String? =
        checkInRecords[dateKey]?.note?.let { CheckInNote.normalize(it) }

    /** 某天是否已达标完成。 */
    fun doneOn(dateKey: String): Boolean =
        checkInRecords[dateKey]?.done ?: (dateKey in checkIns)

    /** 某天是否已请假（请假日与达标完成互斥，不虚增累计天数，但连续打卡不断签）。 */
    fun skippedOn(dateKey: String): Boolean =
        checkInRecords[dateKey]?.skipped == true && !doneOn(dateKey)

    /** 合并 checkIns 与 checkInRecords，得到包含随笔与请假记录在内的全部记录。 */
    fun allRecords(): List<CheckInRecord> {
        val merged = LinkedHashMap<String, CheckInRecord>()
        checkInRecords.forEach { (key, record) ->
            if (DateText.parse(key) != null) {
                val done = record.done || key in checkIns
                merged[key] = record.copy(
                    date = key,
                    done = done,
                    // done 与 skipped 互斥：已达标时清除请假标记
                    skipped = record.skipped && !done,
                    note = CheckInNote.normalize(record.note)
                )
            }
        }
        checkIns.forEach { key ->
            if (DateText.parse(key) != null && key !in merged) {
                merged[key] = CheckInRecord(date = key, count = 1, done = true, note = null, skipped = false)
            } else if (DateText.parse(key) != null) {
                val existing = merged.getValue(key)
                if (!existing.done) {
                    merged[key] = existing.copy(
                        done = true,
                        count = existing.count.coerceAtLeast(1),
                        skipped = false
                    )
                }
            }
        }
        return merged.values.toList()
    }
}

/** 日期与中文文案的统一格式化入口。 */
object DateText {
    private val headerFormatter = DateTimeFormatter.ofPattern("M月d日 · EEEE", Locale.CHINA)

    fun today(): LocalDate = LocalDate.now()

    fun key(date: LocalDate): String = date.toString()

    fun parse(key: String): LocalDate? = runCatching { LocalDate.parse(key) }.getOrNull()

    /** 例：12月18日 · 星期五 */
    fun header(date: LocalDate): String = headerFormatter.format(date)

    /** 例：2026年12月18日 */
    fun full(date: LocalDate): String =
        "${date.year}年${date.monthValue}月${date.dayOfMonth}日"

    /** 例：2026年12月 */
    fun yearMonth(date: LocalDate): String = "${date.year}年${date.monthValue}月"
}