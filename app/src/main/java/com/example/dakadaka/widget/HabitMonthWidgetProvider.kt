package com.example.dakadaka.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 桌面小组件 ③：单任务月度格子（2×2），顶部 Emoji + 任务名 + 连续天数，下方离屏 Canvas 绘制的高清月历格子。 */
class HabitMonthWidgetProvider : AppWidgetProvider() {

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

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = WidgetBindingStore(context)
        appWidgetIds.forEach { store.remove(it) }
    }

    override fun onDisabled(context: Context) {
        WidgetUpdater.refreshAll(context)
    }
}