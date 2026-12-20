package com.example.dakadaka.data

/** 任务所属时段：随时（默认）/ 晨间 / 晚间，用于首页时段分组筛选与卡片副标题标签。 */
enum class TimeSlot(val label: String) {
    ANYTIME("随时"),
    MORNING("晨间"),
    EVENING("晚间");

    companion object {
        /** 存储值解析：未知或空值一律回退 ANYTIME。 */
        fun fromStorage(raw: String?): TimeSlot =
            entries.firstOrNull { it.name == raw } ?: ANYTIME
    }
}