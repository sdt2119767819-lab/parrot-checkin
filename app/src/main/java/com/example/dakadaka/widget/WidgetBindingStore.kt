package com.example.dakadaka.widget

import android.content.Context
import androidx.core.content.edit

/**
 * 桌面小组件绑定存储：保存 appWidgetId -> 目标 id（倒数日 id / 任务 id）。
 * 倒数日小组件与月度格子小组件各自独立键空间，互不干扰。
 */
class WidgetBindingStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun countdownTarget(widgetId: Int): String? =
        prefs.getString(key(COUNTDOWN_PREFIX, widgetId), null)?.takeIf { it.isNotBlank() }

    fun habitTarget(widgetId: Int): String? =
        prefs.getString(key(HABIT_PREFIX, widgetId), null)?.takeIf { it.isNotBlank() }

    fun setCountdownTarget(widgetId: Int, targetId: String?) {
        prefs.edit {
            if (targetId == null) remove(key(COUNTDOWN_PREFIX, widgetId))
            else putString(key(COUNTDOWN_PREFIX, widgetId), targetId)
        }
    }

    fun setHabitTarget(widgetId: Int, targetId: String?) {
        prefs.edit {
            if (targetId == null) remove(key(HABIT_PREFIX, widgetId))
            else putString(key(HABIT_PREFIX, widgetId), targetId)
        }
    }

    /** 小组件被移除时清理绑定。 */
    fun remove(widgetId: Int) {
        prefs.edit {
            remove(key(COUNTDOWN_PREFIX, widgetId))
            remove(key(HABIT_PREFIX, widgetId))
        }
    }

    companion object {
        const val PREFS_NAME = "daka_widget_bindings"
        private const val COUNTDOWN_PREFIX = "countdown"
        private const val HABIT_PREFIX = "habit"

        private fun key(prefix: String, widgetId: Int): String = "${prefix}_$widgetId"
    }
}