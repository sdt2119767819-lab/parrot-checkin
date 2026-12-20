package com.example.dakadaka.data

import java.time.LocalTime

/** 一张日程表（可创建多套，例如「工作日」「周末」），同一时间最多只有一张处于生效状态。 */
data class SchedulePlan(
    val id: String,
    val name: String,
    val sortOrder: Int,
    val isActive: Boolean,
    val items: List<ScheduleItem> = emptyList()
)

/** 日程表中的一条时间安排。 */
data class ScheduleItem(
    val id: String,
    val planId: String,
    val title: String,
    /** 必填，规范为 HH:mm。 */
    val startTime: String,
    /** 可选结束时间，规范为 HH:mm；填写时必须严格晚于 startTime。 */
    val endTime: String? = null,
    val note: String? = null,
    /** 复用 HabitPalette 的 12 套配色。 */
    val colorIndex: Int = 0,
    val remindEnabled: Boolean = false
)

/** 新建 / 编辑日程条目的表单输入。 */
data class ScheduleItemInput(
    val title: String,
    val startTime: String,
    val endTime: String? = null,
    val note: String? = null,
    val colorIndex: Int = 0,
    val remindEnabled: Boolean = false
)

/** 时间轴条目状态：已过 / 当前进行中 / 未开始。 */
enum class ScheduleTimelineStatus { PAST, CURRENT, UPCOMING }

data class ScheduleTimelineEntry(
    val item: ScheduleItem,
    val status: ScheduleTimelineStatus
)

/** 某一时刻的完整时间轴快照：每条状态 + 当前进行项 + 下一条即将开始项。 */
data class ScheduleTimelineState(
    val entries: List<ScheduleTimelineEntry> = emptyList(),
    val current: ScheduleItem? = null,
    val nextUpcoming: ScheduleItem? = null
)

/** 表单校验结果，界面直接展示对应行内错误。 */
data class ScheduleInputValidation(
    val titleError: String? = null,
    val startTimeError: String? = null,
    val endTimeError: String? = null
) {
    val isValid: Boolean get() = titleError == null && startTimeError == null && endTimeError == null
}

/**
 * v0.9.1 日程表纯逻辑：校验清洗、排序、时长格式化与当前时段判定。
 */
object ScheduleRules {

    const val MAX_PLAN_NAME_LENGTH = 20
    const val MAX_TITLE_LENGTH = 30
    const val MAX_NOTE_LENGTH = 120
    const val MAX_COLOR_INDEX = 11
    const val POINT_DURATION_MINUTES = 15

    private val TIME_REGEX = Regex("""^(\d{1,2}):(\d{2})$""")

    /** 清洗表名：去首尾空白，限 20 字；空白返回 null。 */
    fun normalizePlanName(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_PLAN_NAME_LENGTH)

    /** 清洗日程标题：去首尾空白，限 30 字；空白返回 null。 */
    fun normalizeTitle(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_TITLE_LENGTH)

    /** 清洗备注：去首尾空白，限 120 字；空白返回 null。 */
    fun normalizeNote(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_NOTE_LENGTH)

    /** 规范 HH:mm（允许 9:00 这类一位小时输入）；非法返回 null。 */
    fun normalizeTime(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val match = TIME_REGEX.matchEntire(raw.trim()) ?: return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return ReminderTime.format(hour, minute)
    }

    fun parseTime(raw: String?): LocalTime? = ReminderTime.parse(raw)

    /** 当天分钟数（0..1439）；非法返回 null。 */
    fun minutesOf(raw: String?): Int? = parseTime(raw)?.let { it.hour * 60 + it.minute }

    /** 规范配色索引：始终落在 0..11（负数也安全循环）。 */
    fun normalizeColorIndex(value: Int): Int {
        val size = MAX_COLOR_INDEX + 1
        return ((value % size) + size) % size
    }

    /** 校验表单输入；结束时间为非空时必须合法且严格晚于开始时间。 */
    fun validateInput(input: ScheduleItemInput): ScheduleInputValidation {
        val titleError = if (normalizeTitle(input.title) == null) "请输入日程标题" else null
        val startRaw = input.startTime.trim()
        val startTimeError = when {
            startRaw.isEmpty() -> "请选择开始时间"
            normalizeTime(startRaw) == null -> "开始时间格式应为 HH:mm"
            else -> null
        }
        val endRaw = input.endTime?.trim().orEmpty()
        val endTimeError = when {
            endRaw.isEmpty() -> null
            normalizeTime(endRaw) == null -> "结束时间格式应为 HH:mm"
            startTimeError != null -> null
            minutesOf(endRaw)!! <= minutesOf(startRaw)!! -> "结束时间必须晚于开始时间"
            else -> null
        }
        return ScheduleInputValidation(titleError, startTimeError, endTimeError)
    }

    /** 校验通过时返回清洗后的输入，否则返回 null。 */
    fun sanitizeInput(input: ScheduleItemInput): ScheduleItemInput? {
        if (!validateInput(input).isValid) return null
        return ScheduleItemInput(
            title = normalizeTitle(input.title)!!,
            startTime = normalizeTime(input.startTime)!!,
            endTime = normalizeTime(input.endTime),
            note = normalizeNote(input.note),
            colorIndex = normalizeColorIndex(input.colorIndex),
            remindEnabled = input.remindEnabled
        )
    }

    /** 生成一条合法日程；用于仓库写入与快捷操作。 */
    fun buildItem(id: String, planId: String, input: ScheduleItemInput): ScheduleItem? {
        if (id.isBlank() || planId.isBlank()) return null
        val clean = sanitizeInput(input) ?: return null
        return ScheduleItem(
            id = id,
            planId = planId,
            title = clean.title,
            startTime = clean.startTime,
            endTime = clean.endTime,
            note = clean.note,
            colorIndex = clean.colorIndex,
            remindEnabled = clean.remindEnabled
        )
    }

    /**
     * 备份 / 历史脏数据清洗：标题或开始时间非法则整条丢弃；
     * 结束时间非法或不晚于开始时间时温和回退为「无结束时间」，避免一条脏字段带走整条安排。
     */
    fun sanitizeStoredItem(raw: ScheduleItem): ScheduleItem? {
        val title = normalizeTitle(raw.title) ?: return null
        val start = normalizeTime(raw.startTime) ?: return null
        val endCandidate = normalizeTime(raw.endTime)
        val end = endCandidate?.takeIf { minutesOf(it)!! > minutesOf(start)!! }
        return ScheduleItem(
            id = raw.id.trim(),
            planId = raw.planId.trim(),
            title = title,
            startTime = start,
            endTime = end,
            note = normalizeNote(raw.note),
            colorIndex = normalizeColorIndex(raw.colorIndex),
            remindEnabled = raw.remindEnabled
        )
    }

    /** 表内条目排序：开始时间升序；同开始时，时间点优先，再按结束时间更早者在前，最后按 id 稳定排序。 */
    fun sortItems(items: List<ScheduleItem>): List<ScheduleItem> =
        items.sortedWith(
            compareBy<ScheduleItem> { minutesOf(it.startTime) ?: Int.MAX_VALUE }
                .thenBy { item -> item.endTime?.let { minutesOf(it) } ?: -1 }
                .thenBy { it.id }
        )

    /** 当前生效表：优先 isActive，脏数据意外没有 active 时回退第一张表。 */
    fun activePlan(plans: List<SchedulePlan>): SchedulePlan? =
        plans.firstOrNull { it.isActive } ?: plans.firstOrNull()

    /** 有效结束分钟（用于当前状态判定）；最后一条时间点最多持续到当天 24:00。 */
    private fun effectiveEndMinutes(
        item: ScheduleItem,
        nextStartMinutes: Int?
    ): Int {
        val start = minutesOf(item.startTime) ?: return 0
        val end = item.endTime?.let { minutesOf(it) }
        if (end != null && end > start) return end
        val pointEnd = start + POINT_DURATION_MINUTES
        val cap = nextStartMinutes ?: (24 * 60)
        return minOf(pointEnd, cap, 24 * 60)
    }

    /**
     * 当前时段高亮判定：
     * - 有结束时间：start <= now < end 为 CURRENT；
     * - 无结束时间（时间点）：start <= now < min(start + 15 分钟, 下一条 startTime) 为 CURRENT；
     * - now >= 有效结束边界为 PAST，now < start 为 UPCOMING；
     * - nextUpcoming 为第一条尚未开始的条目。
     */
    fun resolveTimelineStatus(
        sortedItems: List<ScheduleItem>,
        now: LocalTime
    ): ScheduleTimelineState {
        val ordered = sortItems(sortedItems)
        val nowMinutes = now.hour * 60 + now.minute
        val entries = ordered.mapIndexed { index, item ->
            val start = minutesOf(item.startTime) ?: Int.MAX_VALUE
            val nextStart = ordered.getOrNull(index + 1)?.let { minutesOf(it.startTime) }
            val end = effectiveEndMinutes(item, nextStart)
            val status = when {
                nowMinutes < start -> ScheduleTimelineStatus.UPCOMING
                nowMinutes < end -> ScheduleTimelineStatus.CURRENT
                else -> ScheduleTimelineStatus.PAST
            }
            ScheduleTimelineEntry(item = item, status = status)
        }
        val current = entries.firstOrNull { it.status == ScheduleTimelineStatus.CURRENT }?.item
        val nextUpcoming = entries.firstOrNull { it.status == ScheduleTimelineStatus.UPCOMING }?.item
        return ScheduleTimelineState(entries = entries, current = current, nextUpcoming = nextUpcoming)
    }

    /** 时长（分钟）：没有结束时间或不晚于开始时间返回 null。 */
    fun durationMinutes(startTime: String, endTime: String?): Int? {
        val start = minutesOf(startTime) ?: return null
        val end = minutesOf(endTime) ?: return null
        val diff = end - start
        return diff.takeIf { it > 0 }
    }

    /** 时长格式化：30 分钟 / 1 小时 / 1 小时 30 分钟；无有效结束时间返回 null。 */
    fun formatDuration(startTime: String, endTime: String?): String? {
        val minutes = durationMinutes(startTime, endTime) ?: return null
        val hours = minutes / 60
        val rest = minutes % 60
        return when {
            hours <= 0 -> "$rest 分钟"
            rest == 0 -> "$hours 小时"
            else -> "$hours 小时 $rest 分钟"
        }
    }

    fun formatDuration(item: ScheduleItem): String? = formatDuration(item.startTime, item.endTime)

    /** 时间点 / 时间段展示：09:00 或 09:00 – 10:00。 */
    fun formatTimeRange(item: ScheduleItem): String =
        if (item.endTime.isNullOrBlank()) item.startTime else "${item.startTime} – ${item.endTime}"

    /** 复制一份表时的默认名称：尽量追加「副本」，并限制在 20 字以内。 */
    fun duplicateName(sourceName: String): String {
        val base = normalizePlanName(sourceName) ?: "日程表"
        val suffix = " 副本"
        val maxBase = (MAX_PLAN_NAME_LENGTH - suffix.length).coerceAtLeast(1)
        return (base.take(maxBase) + suffix).take(MAX_PLAN_NAME_LENGTH)
    }

    /**
     * 备份解析后的日程表整体清洗：
     * - 表 id / 名称非法或重复时丢弃；
     * - 条目 id 全局去重、必须属于所在表、标题/开始时间非法时丢弃；
     * - 有表时保证恰好一张生效表：保留第一张 active，否则第一张设为 active。
     */
    fun sanitizePlans(rawPlans: List<SchedulePlan>): List<SchedulePlan> {
        val seenPlanIds = mutableSetOf<String>()
        val seenItemIds = mutableSetOf<String>()
        val cleaned = mutableListOf<SchedulePlan>()
        rawPlans.forEach { plan ->
            val id = plan.id.trim()
            val name = normalizePlanName(plan.name) ?: return@forEach
            if (id.isEmpty() || !seenPlanIds.add(id)) return@forEach
            val items = mutableListOf<ScheduleItem>()
            plan.items.forEach { rawItem ->
                val item = sanitizeStoredItem(rawItem.copy(planId = id)) ?: return@forEach
                if (item.id.isEmpty() || !seenItemIds.add(item.id)) return@forEach
                items += item
            }
            cleaned += plan.copy(
                id = id,
                name = name,
                items = sortItems(items)
            )
        }
        if (cleaned.isEmpty()) return emptyList()
        val activeIndex = cleaned.indexOfFirst { it.isActive }.let { if (it >= 0) it else 0 }
        return cleaned.mapIndexed { index, plan -> plan.copy(isActive = index == activeIndex) }
    }
}