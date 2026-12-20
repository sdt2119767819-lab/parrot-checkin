package com.example.dakadaka.data

import com.example.dakadaka.data.local.TempTodoEntity
import java.time.LocalDate

/**
 * 临时待办：随手记下、容易忘记的小事。
 * 与打卡任务完全独立：没有频率、时段、连续天数、番茄钟或通知提醒；
 * 创建后长期保留，直到用户左滑删除为止，不参与每日重置与任何统计。
 */
data class TempTodo(
    val id: String,
    /** 待办内容（必填，最多 80 字）。 */
    val content: String,
    /** 创建日期（ISO yyyy-MM-dd），创建时自动记录。 */
    val createdDate: String,
    /** 可选提醒时间（HH:mm）；v0.8.0 仅作记录与展示，不发送通知。 */
    val reminderTime: String? = null,
    /** 可选备注（最多 200 字）。 */
    val note: String? = null,
    /** 是否已完成；完成后留在原栏划线变淡，可再次点击取消。 */
    val done: Boolean = false,
    /** 创建顺序：新待办排在最上方。 */
    val sortOrder: Int = 0
)

/** v0.9.0：后台接收器把 Room 实体转换为领域对象（复用同一套清洗规则）。 */
fun TempTodoEntity.toTempTodo(): TempTodo = TempTodo(
    id = id,
    content = TempTodoRules.normalizeContent(content).orEmpty(),
    createdDate = createdDate,
    reminderTime = TempTodoRules.normalizeReminderTime(reminderTime),
    note = TempTodoRules.normalizeNote(note),
    done = done,
    sortOrder = sortOrder
)

/** 新建临时待办面板提交的内容；创建日期由数据层自动记录为当天。 */
data class TempTodoInput(
    val content: String,
    val reminderTime: String? = null,
    val note: String? = null
)

/** 临时待办的清洗、展示与恢复规则（纯逻辑，便于单测与备份复用）。 */
object TempTodoRules {

    const val MAX_CONTENT_LENGTH = 80
    const val MAX_NOTE_LENGTH = 200

    fun normalizeContent(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_CONTENT_LENGTH)

    fun normalizeNote(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_NOTE_LENGTH)

    /** 提醒时间只接受合法的 HH:mm；空白或非法输入视为未设置。 */
    fun normalizeReminderTime(raw: String?): String? = ReminderTime.normalize(raw)

    fun sanitize(todo: TempTodo): TempTodo? {
        val id = todo.id.trim()
        val content = normalizeContent(todo.content) ?: return null
        val created = DateText.parse(todo.createdDate)?.let { DateText.key(it) } ?: return null
        if (id.isEmpty()) return null
        return TempTodo(
            id = id,
            content = content,
            createdDate = created,
            reminderTime = normalizeReminderTime(todo.reminderTime),
            note = normalizeNote(todo.note),
            done = todo.done,
            sortOrder = todo.sortOrder
        )
    }

    /** 依次清洗并按 id 去重；重复 id 保留第一条。 */
    fun sanitizeAll(list: List<TempTodo>): List<TempTodo> {
        val seen = mutableSetOf<String>()
        val result = mutableListOf<TempTodo>()
        list.forEach { todo ->
            val clean = sanitize(todo) ?: return@forEach
            if (seen.add(clean.id)) result += clean
        }
        return result
    }

    /** v0.9.0 编辑临时待办：保留原 id / 创建日期 / 完成状态 / 排序，只更新内容、提醒时间与备注。 */
    fun applyEdit(existing: TempTodo, input: TempTodoInput): TempTodo? {
        val content = normalizeContent(input.content) ?: return null
        return existing.copy(
            content = content,
            reminderTime = normalizeReminderTime(input.reminderTime),
            note = normalizeNote(input.note)
        )
    }

    /** v0.9.0 待清理的已完成临时待办（「清理已完成」批量删除与撤销恢复共用）。 */
    fun completedTodos(list: List<TempTodo>): List<TempTodo> = list.filter { it.done }

    /** 首页行副标题的创建日期文案，例如「12月19日创建」。 */
    fun creationLabel(createdDate: String, today: LocalDate): String {
        val date = DateText.parse(createdDate) ?: return ""
        return if (date.year == today.year) {
            "${date.monthValue}月${date.dayOfMonth}日创建"
        } else {
            "${date.year}年${date.monthValue}月${date.dayOfMonth}日创建"
        }
    }

    /** 删除提示中的短标题，避免长内容撑爆 Snackbar。 */
    fun shortLabel(content: String, maxLength: Int = 14): String {
        val clean = content.trim().replace(Regex("\\s+"), " ")
        return if (clean.length <= maxLength) clean else clean.take(maxLength) + "…"
    }
}