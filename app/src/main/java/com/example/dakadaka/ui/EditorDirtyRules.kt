package com.example.dakadaka.ui

import com.example.dakadaka.data.CountdownEvent
import com.example.dakadaka.data.CountdownRepeat
import com.example.dakadaka.data.DateText
import com.example.dakadaka.data.ExpireAction
import com.example.dakadaka.data.FrequencyType
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.ScheduleItem
import com.example.dakadaka.data.TaskExpiry
import com.example.dakadaka.data.TaskFrequency
import com.example.dakadaka.data.TaskIconCatalog
import com.example.dakadaka.data.TempTodo
import com.example.dakadaka.data.TimeSlot
import java.time.LocalDate

/**
 * v0.9.3 编辑面板「未保存改动」判定规则（纯逻辑，便于单测）。
 *
 * 统一约定：
 * - 新建（initial == null）：只要输入了名称，或任意字段偏离默认值，即视为有改动；
 * - 编辑（initial != null）：任一字段与初始记录不一致即视为有改动；
 * - 各面板表单状态需按编辑器初始化时的口径规整后再传入（例如频率值、有效天数），
 *   这样「打开后原样关闭」不会被误判为脏数据。
 */
object EditorDirtyRules {

    /** 与主题配色数量保持一致；仅用于编辑面板颜色的安全取模。 */
    private const val PALETTE_SIZE = 12

    /** 打卡任务编辑面板的表单快照。 */
    data class TaskForm(
        val name: String,
        val emoji: String,
        val colorIndex: Int,
        val reminderTime: String?,
        val reminderMessage: String,
        val paused: Boolean,
        val durationDays: Int?,
        val expireAction: ExpireAction,
        val frequencyType: FrequencyType,
        val weekMask: Int,
        val weeklyQuota: Int,
        val dailyTarget: Int,
        val timeSlot: TimeSlot
    )

    /** 临时待办编辑面板的表单快照。 */
    data class TempTodoForm(
        val content: String,
        val reminderTime: String?,
        val note: String
    )

    /** 日程条目编辑面板的表单快照。 */
    data class ScheduleForm(
        val title: String,
        val startTime: String,
        val endTime: String?,
        val note: String,
        val colorIndex: Int,
        val remindEnabled: Boolean
    )

    /** 倒数日编辑面板的表单快照。 */
    data class CountdownForm(
        val title: String,
        val anchorDate: String,
        val repeat: CountdownRepeat,
        val colorIndex: Int
    )

    /** 新建打卡任务时的默认表单（与 TaskEditorDialog 初始化保持一致）。 */
    fun blankTaskForm(): TaskForm = TaskForm(
        name = "",
        emoji = TaskIconCatalog.DEFAULT_ICON,
        colorIndex = 0,
        reminderTime = null,
        reminderMessage = "",
        paused = false,
        durationDays = null,
        expireAction = ExpireAction.ARCHIVE,
        frequencyType = FrequencyType.DAILY,
        weekMask = TaskFrequency.ALL_DAYS_MASK,
        weeklyQuota = 3,
        dailyTarget = 1,
        timeSlot = TimeSlot.ANYTIME
    )

    /** 由已有任务还原 TaskEditorDialog 打开时呈现的初始表单。 */
    fun taskFormOf(initial: HabitTask): TaskForm {
        val createdDate = DateText.parse(initial.createdDate) ?: DateText.today()
        val durationDays = initial.endDate?.let { end ->
            DateText.parse(end)?.let { TaskExpiry.durationDays(createdDate, it) }
        }
        val safeColor = ((initial.colorIndex.coerceAtLeast(0)) % PALETTE_SIZE)
        val weekMask = if (initial.frequencyType == FrequencyType.DAYS_OF_WEEK) {
            TaskFrequency.sanitizeValue(FrequencyType.DAYS_OF_WEEK, initial.frequencyValue)
        } else {
            TaskFrequency.ALL_DAYS_MASK
        }
        val weeklyQuota = if (initial.frequencyType == FrequencyType.WEEKLY_QUOTA) {
            TaskFrequency.sanitizeValue(FrequencyType.WEEKLY_QUOTA, initial.frequencyValue)
        } else {
            3
        }
        return TaskForm(
            name = initial.name,
            emoji = initial.emoji,
            colorIndex = safeColor,
            reminderTime = initial.reminderTime,
            reminderMessage = initial.reminderMessage.orEmpty(),
            paused = initial.paused,
            durationDays = durationDays,
            expireAction = initial.expireAction,
            frequencyType = initial.frequencyType,
            weekMask = weekMask,
            weeklyQuota = weeklyQuota,
            dailyTarget = (initial.dailyTarget).coerceIn(1, TaskFrequency.MAX_DAILY_TARGET),
            timeSlot = initial.timeSlot
        )
    }

    /** 打卡任务是否有未保存改动。 */
    fun isTaskDirty(initial: HabitTask?, current: TaskForm): Boolean {
        if (initial == null) {
            if (current.name.isNotEmpty()) return true
            return current != blankTaskForm()
        }
        return current != taskFormOf(initial)
    }

    /** 新建临时待办时的默认表单。 */
    fun blankTempTodoForm(): TempTodoForm = TempTodoForm(
        content = "",
        reminderTime = null,
        note = ""
    )

    /** 由已有临时待办还原 TempTodoEditorDialog 打开时的初始表单。 */
    fun tempTodoFormOf(initial: TempTodo): TempTodoForm = TempTodoForm(
        content = initial.content.orEmpty(),
        reminderTime = initial.reminderTime,
        note = initial.note.orEmpty()
    )

    /** 临时待办是否有未保存改动。 */
    fun isTempTodoDirty(initial: TempTodo?, current: TempTodoForm): Boolean {
        if (initial == null) {
            if (current.content.isNotEmpty()) return true
            return current != blankTempTodoForm()
        }
        return current != tempTodoFormOf(initial)
    }

    /** 新建日程时的默认表单。 */
    fun blankScheduleForm(): ScheduleForm = ScheduleForm(
        title = "",
        startTime = "",
        endTime = null,
        note = "",
        colorIndex = 0,
        remindEnabled = false
    )

    /** 由已有日程条目还原 ScheduleItemEditorSheet 打开时的初始表单。 */
    fun scheduleFormOf(initial: ScheduleItem): ScheduleForm = ScheduleForm(
        title = initial.title.orEmpty(),
        startTime = initial.startTime.orEmpty(),
        endTime = initial.endTime,
        note = initial.note.orEmpty(),
        colorIndex = initial.colorIndex,
        remindEnabled = initial.remindEnabled
    )

    /** 日程条目是否有未保存改动。 */
    fun isScheduleItemDirty(initial: ScheduleItem?, current: ScheduleForm): Boolean {
        if (initial == null) {
            if (current.title.isNotEmpty()) return true
            return current != blankScheduleForm()
        }
        return current != scheduleFormOf(initial)
    }

    /** 新建倒数日时的默认表单（日期默认今天，配色默认进入页面时的配色索引）。 */
    fun blankCountdownForm(
        today: LocalDate = DateText.today(),
        defaultColorIndex: Int = 0
    ): CountdownForm = CountdownForm(
        title = "",
        anchorDate = DateText.key(today),
        repeat = CountdownRepeat.NONE,
        colorIndex = defaultColorIndex.coerceIn(0, PALETTE_SIZE - 1)
    )

    /** 由已有倒数日还原 CountdownEditorSheet 打开时的初始表单。 */
    fun countdownFormOf(initial: CountdownEvent, fallbackToday: LocalDate = DateText.today()): CountdownForm {
        val anchor = DateText.parse(initial.anchorDate) ?: fallbackToday
        return CountdownForm(
            title = initial.title.orEmpty(),
            anchorDate = DateText.key(anchor),
            repeat = initial.repeat,
            colorIndex = initial.colorIndex.coerceIn(0, PALETTE_SIZE - 1)
        )
    }

    /** 倒数日是否有未保存改动。 */
    fun isCountdownDirty(
        initial: CountdownEvent?,
        current: CountdownForm,
        today: LocalDate = DateText.today(),
        defaultColorIndex: Int = 0
    ): Boolean {
        if (initial == null) {
            if (current.title.isNotEmpty()) return true
            return current != blankCountdownForm(today, defaultColorIndex)
        }
        return current != countdownFormOf(initial, today)
    }
}