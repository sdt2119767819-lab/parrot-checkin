package com.example.dakadaka.data

import java.time.LocalDate
import java.time.YearMonth

/** 月度格子（GitHub 绿格子矩阵）里单格的状态。 */
enum class MonthCellState {
    /** 月初留白（不绘制）。 */
    LEADING_EMPTY,
    /** 不在任务有效期（创建前 / 截止后）内：极淡低透明度底格。 */
    OUT_OF_RANGE,
    /** 未来还没到的日子：极淡低透明度底格。 */
    FUTURE,
    /** 过去未打卡或今日待打卡：柔和浅底格（今日额外细描边）。 */
    PENDING,
    /** 已达标完成：任务主题色实心圆角方块。 */
    DONE,
    /** 已请假：任务主题色空心圆圈。 */
    SKIPPED
}

/** 一格数据：day 为 null 表示留白占位。 */
data class MonthCell(
    val day: Int?,
    val state: MonthCellState,
    val isToday: Boolean = false
)

/**
 * 月度格子矩阵的纯逻辑计算（供桌面小组件绘制与单元测试直接使用）。
 * 列固定 7 列（周一 ～ 周日），行数为 5 或 6 行（按当月天数与月初偏移量向上取整）。
 */
object MonthGridCalculator {

    const val COLUMNS = 7

    fun buildMonthCells(task: HabitTask, month: YearMonth, today: LocalDate): List<MonthCell> {
        val first = month.atDay(1)
        // DayOfWeek: MONDAY=1 ... SUNDAY=7 → 列偏移 0..6
        val leading = first.dayOfWeek.value - 1
        val daysInMonth = month.lengthOfMonth()
        val total = leading + daysInMonth
        val rows = if (total <= 5 * COLUMNS) 5 else 6
        val cells = ArrayList<MonthCell>(rows * COLUMNS)
        repeat(leading) { cells += MonthCell(day = null, state = MonthCellState.LEADING_EMPTY) }

        val created = DateText.parse(task.createdDate)
        val end = TaskExpiry.endDateOf(task)
        for (day in 1..daysInMonth) {
            val date = month.atDay(day)
            val key = DateText.key(date)
            val state = when {
                (created != null && date.isBefore(created)) ||
                    (end != null && date.isAfter(end)) -> MonthCellState.OUT_OF_RANGE
                date.isAfter(today) -> MonthCellState.FUTURE
                task.doneOn(key) -> MonthCellState.DONE
                task.skippedOn(key) -> MonthCellState.SKIPPED
                else -> MonthCellState.PENDING
            }
            cells += MonthCell(day = day, state = state, isToday = date == today)
        }
        while (cells.size < rows * COLUMNS) {
            cells += MonthCell(day = null, state = MonthCellState.LEADING_EMPTY)
        }
        return cells
    }

    /** 当月矩阵行数（5 或 6）。 */
    fun rowCount(cells: List<MonthCell>): Int = (cells.size + COLUMNS - 1) / COLUMNS
}