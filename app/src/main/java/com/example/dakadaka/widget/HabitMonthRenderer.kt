package com.example.dakadaka.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.MonthCell
import com.example.dakadaka.data.MonthCellState
import com.example.dakadaka.data.MonthGridCalculator
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.min

/**
 * 单任务月度格子离屏绘制器：Android Canvas 按设备 density 生成高清 Bitmap，
 * 彻底避开国产桌面 RemoteViews 排版挤压与动态配色限制。
 */
object HabitMonthRenderer {

    private const val WIDTH_DP = 200f
    private const val HEIGHT_DP = 136f

    fun render(
        context: Context,
        task: HabitTask,
        month: YearMonth,
        today: LocalDate
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        val width = (WIDTH_DP * density).toInt().coerceAtLeast(1)
        val height = (HEIGHT_DP * density).toInt().coerceAtLeast(1)
        val bitmap = createBitmap(width, height)
        val canvas = Canvas(bitmap)
        val dark = WidgetPalette.isNight(context)

        val accent = WidgetPalette.accent(task.colorIndex, dark)
        val soft = WidgetPalette.soft(task.colorIndex, dark)
        val sub = WidgetPalette.sub(dark)
        val faint = WidgetPalette.withAlpha(WidgetPalette.line(dark), if (dark) 0x99 else 0xAA)

        // 顶部「一 二 三 四 五 六 日」七列微字表头
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sub
            textSize = 9f * density
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val colWidth = width / MonthGridCalculator.COLUMNS.toFloat()
        val headerHeight = 16f * density
        val weekdayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
        val headerBaseline = 10f * density
        weekdayLabels.forEachIndexed { index, label ->
            canvas.drawText(label, colWidth * (index + 0.5f), headerBaseline, headerPaint)
        }

        val cells = MonthGridCalculator.buildMonthCells(task, month, today)
        val rows = MonthGridCalculator.rowCount(cells).coerceAtLeast(1)
        val gridHeight = height - headerHeight
        val rowHeight = gridHeight / rows.toFloat()
        val gap = 3.4f * density
        val cellSize = min(colWidth - gap * 2f, rowHeight - gap * 1.6f).coerceAtLeast(2f)
        val corner = cellSize * 0.27f
        val stroke = 1.5f * density

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        cells.forEachIndexed { index, cell ->
            val row = index / MonthGridCalculator.COLUMNS
            val col = index % MonthGridCalculator.COLUMNS
            val centerX = colWidth * (col + 0.5f)
            val centerY = headerHeight + rowHeight * (row + 0.5f)
            val left = centerX - cellSize / 2f
            val top = centerY - cellSize / 2f
            val rect = RectF(left, top, left + cellSize, top + cellSize)

            when (cell.state) {
                MonthCellState.LEADING_EMPTY -> Unit // 留白不画
                MonthCellState.DONE -> {
                    fillPaint.color = accent
                    canvas.drawRoundRect(rect, corner, corner, fillPaint)
                }
                MonthCellState.SKIPPED -> {
                    strokePaint.color = accent
                    strokePaint.strokeWidth = stroke
                    val radius = cellSize / 2f - stroke / 2f
                    canvas.drawCircle(centerX, centerY, radius, strokePaint)
                }
                MonthCellState.PENDING -> {
                    fillPaint.color = soft
                    canvas.drawRoundRect(rect, corner, corner, fillPaint)
                    if (cell.isToday) {
                        strokePaint.color = accent
                        strokePaint.strokeWidth = 1f * density
                        canvas.drawRoundRect(rect, corner, corner, strokePaint)
                    }
                }
                MonthCellState.FUTURE, MonthCellState.OUT_OF_RANGE -> {
                    fillPaint.color = faint
                    canvas.drawRoundRect(rect, corner, corner, fillPaint)
                }
            }
        }
        return bitmap
    }

    /** 供调试 / 测试确认格子状态用：返回当月格子矩阵。 */
    fun cellsFor(task: HabitTask, month: YearMonth, today: LocalDate): List<MonthCell> =
        MonthGridCalculator.buildMonthCells(task, month, today)
}