package com.example.dakadaka.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import com.example.dakadaka.DakaApplication
import com.example.dakadaka.MainActivity
import com.example.dakadaka.R
import com.example.dakadaka.data.CountdownDisplay
import com.example.dakadaka.data.CountdownEvent
import com.example.dakadaka.data.CountdownMath
import com.example.dakadaka.data.CountdownOrdering
import com.example.dakadaka.data.CountdownRepeat
import com.example.dakadaka.data.DateText
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.TaskExpiry
import com.example.dakadaka.data.TaskFrequency
import com.example.dakadaka.data.TaskIconCatalog
import com.example.dakadaka.ui.components.TaskIconResources
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

/** 桌面小组件 ①（旧）：显示今日进度与最多两条待打卡任务，点右侧圆圈可直接打卡。 */
class DakaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                runCatching { WidgetUpdater.update(appContext) }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onEnabled(context: Context) {
        WidgetUpdater.refreshAll(context)
    }

    companion object {
        fun refresh(context: Context) {
            WidgetUpdater.refreshAll(context)
        }
    }
}

/** 三个桌面小组件的统一刷新入口：今日待办 + 倒数日 + 单任务月度格子。 */
object WidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        scope.launch { runCatching { update(appContext) } }
    }

    /** 兼容旧调用：等价于 refreshAll。 */
    fun refresh(context: Context) = refreshAll(context)

    suspend fun update(context: Context) {
        val app = context.applicationContext as? DakaApplication ?: return
        val tasks = runCatching { app.repository.snapshotTasks() }.getOrNull() ?: return
        val countdowns = runCatching { app.repository.snapshotCountdowns() }.getOrNull() ?: emptyList()
        val today = DateText.today()
        withContext(Dispatchers.Main.immediate) {
            val manager = AppWidgetManager.getInstance(context)
            runCatching { updateTodayWidget(context, manager, tasks, today) }
            runCatching { updateCountdownWidgets(context, manager, countdowns, today) }
            runCatching { updateHabitMonthWidgets(context, manager, tasks, today) }
        }
    }

    // ---------- 今日待办小组件 ----------

    private fun updateTodayWidget(
        context: Context,
        manager: AppWidgetManager,
        tasks: List<HabitTask>,
        today: LocalDate
    ) {
        val active = tasks.filter { TaskExpiry.isActive(it, today) }
        val todayKey = DateText.key(today)
        // 今日待打卡：未暂停、在有效期内、按频率今天需要打卡（已请假自动豁免）、且尚未达标
        val dueTasks = active.filter { TaskFrequency.isDueOn(it, today) }
        val done = dueTasks.count { it.doneOn(todayKey) }
        val pending = dueTasks.filter { !it.doneOn(todayKey) }
        val views = buildTodayViews(context, done, dueTasks.size, pending, todayKey, active.isNotEmpty())
        val ids = manager.getAppWidgetIds(ComponentName(context, DakaWidgetProvider::class.java))
        ids.forEach { id -> manager.updateAppWidget(id, views) }
    }

    private fun buildTodayViews(
        context: Context,
        done: Int,
        total: Int,
        pending: List<HabitTask>,
        todayKey: String,
        hasAnyActiveTask: Boolean
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_daka)
        views.setTextViewText(R.id.widget_progress, "$done / $total")

        val openPending = PendingIntent.getActivity(
            context,
            TODAY_OPEN_REQUEST_CODE,
            mainIntent(context, "daka://widget/today"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, openPending)

        val dark = WidgetPalette.isNight(context)
        val slots = listOf(
            WidgetSlot(R.id.widget_task_1, R.id.widget_task_1_icon, R.id.widget_task_1_emoji, R.id.widget_task_1_name, R.id.widget_task_1_check),
            WidgetSlot(R.id.widget_task_2, R.id.widget_task_2_icon, R.id.widget_task_2_emoji, R.id.widget_task_2_name, R.id.widget_task_2_check)
        )
        slots.forEachIndexed { index, slot ->
            val task = pending.getOrNull(index)
            if (task == null) {
                views.setViewVisibility(slot.rowId, View.GONE)
            } else {
                views.setViewVisibility(slot.rowId, View.VISIBLE)
                // v0.9.0 双轨渲染：新版预设线条图标 → ImageView 离屏 Bitmap；老/自定义 Emoji → TextView
                val iconBitmap = renderTaskIcon(
                    context = context,
                    icon = task.emoji,
                    tintColor = WidgetPalette.accent(task.colorIndex, dark)
                )
                if (iconBitmap != null) {
                    views.setViewVisibility(slot.iconId, View.VISIBLE)
                    views.setViewVisibility(slot.emojiId, View.GONE)
                    views.setImageViewBitmap(slot.iconId, iconBitmap)
                } else {
                    views.setViewVisibility(slot.iconId, View.GONE)
                    views.setViewVisibility(slot.emojiId, View.VISIBLE)
                    // plainPrefix 对非法 "icon:" 脏值返回空串，保证小组件绝不出现 icon: 文本
                    views.setTextViewText(slot.emojiId, TaskIconCatalog.plainPrefix(task.emoji))
                }
                val displayName = if (task.dailyTarget > 1) {
                    "${task.name} (${task.countOn(todayKey)}/${task.dailyTarget})"
                } else {
                    task.name
                }
                views.setTextViewText(slot.nameId, displayName)
                views.setOnClickPendingIntent(slot.rowId, openPending)
                views.setContentDescription(slot.checkId, "完成打卡：$displayName")

                val checkIntent = Intent(context, WidgetCheckInReceiver::class.java).apply {
                    action = WidgetCheckInReceiver.ACTION_WIDGET_CHECK_IN
                    data = "daka://widget-check/${android.net.Uri.encode(task.id)}".toUri()
                    putExtra(WidgetCheckInReceiver.EXTRA_TASK_ID, task.id)
                }
                val checkPending = PendingIntent.getBroadcast(
                    context,
                    task.id.hashCode() xor CHECK_REQUEST_SALT,
                    checkIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(slot.checkId, checkPending)
            }
        }

        if (pending.isEmpty()) {
            views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
            views.setTextViewText(
                R.id.widget_empty,
                when {
                    !hasAnyActiveTask -> "还没有任务，点这里打开 App"
                    total == 0 -> "今日无待办"
                    else -> "今天全部完成"
                }
            )
        } else {
            views.setViewVisibility(R.id.widget_empty, View.GONE)
        }

        if (pending.size > slots.size) {
            views.setViewVisibility(R.id.widget_more, View.VISIBLE)
            views.setTextViewText(R.id.widget_more, "还有 ${pending.size - slots.size} 项待打卡")
        } else {
            views.setViewVisibility(R.id.widget_more, View.GONE)
        }
        return views
    }

    // ---------- 倒数日小组件（2×2） ----------

    private fun updateCountdownWidgets(
        context: Context,
        manager: AppWidgetManager,
        countdowns: List<CountdownEvent>,
        today: LocalDate
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, CountdownWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val store = WidgetBindingStore(context)
        val dark = WidgetPalette.isNight(context)
        val fallback = CountdownOrdering.sorted(countdowns, today).firstOrNull()?.first
        ids.forEach { widgetId ->
            val boundId = store.countdownTarget(widgetId)
            // 未绑定或绑定目标已删除：自动回退到排序最靠前的倒数日
            val event = countdowns.firstOrNull { it.id == boundId } ?: fallback
            val views = if (event == null) {
                buildCountdownEmpty(
                    context = context,
                    widgetId = widgetId
                )
            } else {
                buildCountdownViews(
                    context = context,
                    widgetId = widgetId,
                    event = event,
                    display = CountdownMath.compute(event, today),
                    dark = dark
                )
            }
            manager.updateAppWidget(widgetId, views)
        }
    }

    private fun buildCountdownEmpty(context: Context, widgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_countdown)
        views.setViewVisibility(R.id.widget_countdown_content, View.GONE)
        views.setViewVisibility(R.id.widget_countdown_empty, View.VISIBLE)
        views.setOnClickPendingIntent(
            R.id.widget_countdown_root,
            openMainPending(
                context = context,
                requestCode = widgetId,
                data = "daka://widget/countdown-open/$widgetId",
                countdowns = true
            )
        )
        return views
    }

    private fun buildCountdownViews(
        context: Context,
        widgetId: Int,
        event: CountdownEvent,
        display: CountdownDisplay,
        dark: Boolean
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_countdown)
        views.setViewVisibility(R.id.widget_countdown_content, View.VISIBLE)
        views.setViewVisibility(R.id.widget_countdown_empty, View.GONE)

        val accent = WidgetPalette.accent(event.colorIndex, dark)
        val sub = WidgetPalette.sub(dark)
        val badgeBg = WidgetPalette.withAlpha(accent, 0x24)

        views.setTextViewText(R.id.widget_countdown_badge, countdownRepeatLabel(event.repeat))
        views.setTextColor(R.id.widget_countdown_badge, accent)
        // 徽章保持真圆角胶囊：Android 12+ 只动态着色背景（不覆盖圆角 drawable）；
        // Android 8～11 的 RemoteViews 不支持 setColorStateList，沿用 @drawable/widget_badge_bg 柔和圆角底色 + accent 文字色
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setColorStateList(
                R.id.widget_countdown_badge,
                "setBackgroundTintList",
                ColorStateList.valueOf(badgeBg)
            )
        }
        views.setTextViewText(R.id.widget_countdown_title, event.title)
        views.setTextViewText(R.id.widget_countdown_date, formatDotDate(display.primaryDate))
        views.setTextColor(R.id.widget_countdown_label, sub)
        views.setTextColor(R.id.widget_countdown_unit, sub)
        views.setTextColor(R.id.widget_countdown_date, sub)

        if (display.primaryDays == 0L) {
            views.setViewVisibility(R.id.widget_countdown_days_row, View.GONE)
            views.setViewVisibility(R.id.widget_countdown_today, View.VISIBLE)
            views.setTextViewText(R.id.widget_countdown_today, "就是今天")
            views.setTextColor(R.id.widget_countdown_today, accent)
        } else {
            views.setViewVisibility(R.id.widget_countdown_days_row, View.VISIBLE)
            views.setViewVisibility(R.id.widget_countdown_today, View.GONE)
            views.setTextViewText(
                R.id.widget_countdown_label,
                if (display.primaryDays > 0) "还有" else "已过"
            )
            views.setTextViewText(R.id.widget_countdown_days, kotlin.math.abs(display.primaryDays).toString())
            views.setTextColor(R.id.widget_countdown_days, accent)
        }

        views.setOnClickPendingIntent(
            R.id.widget_countdown_root,
            openMainPending(
                context = context,
                requestCode = widgetId,
                data = "daka://widget/countdown-open/$widgetId",
                countdowns = true
            )
        )
        return views
    }

    private fun countdownRepeatLabel(repeat: CountdownRepeat): String = when (repeat) {
        CountdownRepeat.NONE -> "不重复"
        CountdownRepeat.WEEKLY -> "每周"
        CountdownRepeat.MONTHLY -> "每月"
        CountdownRepeat.YEARLY -> "每年"
    }

    private fun formatDotDate(date: LocalDate): String =
        String.format(java.util.Locale.US, "%04d.%02d.%02d", date.year, date.monthValue, date.dayOfMonth)

    // ---------- 单任务月度格子小组件（2×2） ----------

    private fun updateHabitMonthWidgets(
        context: Context,
        manager: AppWidgetManager,
        tasks: List<HabitTask>,
        today: LocalDate
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, HabitMonthWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val store = WidgetBindingStore(context)
        val active = tasks.filter { TaskExpiry.isActive(it, today) }
        val fallback = active.firstOrNull()
        val month = YearMonth.from(today)
        ids.forEach { widgetId ->
            val boundId = store.habitTarget(widgetId)
            // 未绑定或绑定目标已删除 / 不再活跃：回退到第一个活跃任务
            val task = active.firstOrNull { it.id == boundId } ?: fallback
            val views = if (task == null) {
                buildHabitMonthEmpty(context, widgetId)
            } else {
                buildHabitMonthViews(context, widgetId, task, month, today)
            }
            manager.updateAppWidget(widgetId, views)
        }
    }

    private fun buildHabitMonthEmpty(context: Context, widgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_habit_month)
        views.setViewVisibility(R.id.widget_habit_header, View.GONE)
        views.setViewVisibility(R.id.widget_habit_icon, View.GONE)
        views.setViewVisibility(R.id.widget_habit_grid, View.GONE)
        views.setViewVisibility(R.id.widget_habit_empty, View.VISIBLE)
        views.setOnClickPendingIntent(
            R.id.widget_habit_root,
            openMainPending(
                context = context,
                requestCode = widgetId xor HABIT_OPEN_SALT,
                data = "daka://widget/habit-open/$widgetId",
                countdowns = false
            )
        )
        return views
    }

    private fun buildHabitMonthViews(
        context: Context,
        widgetId: Int,
        task: HabitTask,
        month: YearMonth,
        today: LocalDate
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_habit_month)
        views.setViewVisibility(R.id.widget_habit_header, View.VISIBLE)
        views.setViewVisibility(R.id.widget_habit_grid, View.VISIBLE)
        views.setViewVisibility(R.id.widget_habit_empty, View.GONE)
        val dark = WidgetPalette.isNight(context)
        val iconBitmap = renderTaskIcon(
            context = context,
            icon = task.emoji,
            tintColor = WidgetPalette.accent(task.colorIndex, dark)
        )
        if (iconBitmap != null) {
            views.setViewVisibility(R.id.widget_habit_icon, View.VISIBLE)
            views.setImageViewBitmap(R.id.widget_habit_icon, iconBitmap)
            views.setTextViewText(R.id.widget_habit_title, task.name)
        } else {
            views.setViewVisibility(R.id.widget_habit_icon, View.GONE)
            views.setTextViewText(
                R.id.widget_habit_title,
                TaskIconCatalog.formatTaskTitle(task.emoji, task.name)
            )
        }
        views.setTextViewText(
            R.id.widget_habit_streak,
            "连续 ${com.example.dakadaka.data.CheckInStats.currentStreak(task, today)} 天"
        )
        val bitmap = HabitMonthRenderer.render(context, task, month, today)
        views.setImageViewBitmap(R.id.widget_habit_grid, bitmap)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            data = "daka://widget/habit-open/$widgetId".toUri()
            putExtra(MainActivity.EXTRA_OPEN_TASK, task.id)
        }
        val pending = PendingIntent.getActivity(
            context,
            widgetId xor HABIT_OPEN_SALT,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_habit_root, pending)
        return views
    }

    // ---------- 公共 ----------

    private fun mainIntent(context: Context, data: String): Intent =
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            this.data = data.toUri()
        }

    private fun openMainPending(
        context: Context,
        requestCode: Int,
        data: String,
        countdowns: Boolean
    ): PendingIntent {
        val intent = mainIntent(context, data).apply {
            if (countdowns) putExtra(MainActivity.EXTRA_OPEN_COUNTDOWNS, true)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * 将 24 个预设线条 VectorDrawable 按任务色板着色后离屏绘制成清晰 Bitmap。
     * 老版本 Emoji / 自定义 Emoji 返回 null，由调用方切回 TextView 双轨兜底。
     */
    private fun renderTaskIcon(
        context: Context,
        icon: String,
        tintColor: Int
    ): Bitmap? {
        val resId = TaskIconResources.resolvedDrawableResOf(icon) ?: return null
        val drawable = ContextCompat.getDrawable(context, resId)?.mutate() ?: return null
        drawable.setTint(tintColor)
        val sizePx = (26f * context.resources.displayMetrics.density).toInt().coerceAtLeast(26)
        val bitmap = createBitmap(sizePx, sizePx)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bitmap
    }

    private data class WidgetSlot(
        val rowId: Int,
        val iconId: Int,
        val emojiId: Int,
        val nameId: Int,
        val checkId: Int
    )

    private const val TODAY_OPEN_REQUEST_CODE = 0x77A1
    private const val CHECK_REQUEST_SALT = 0x77A2
    private const val HABIT_OPEN_SALT = 0x77B1
}