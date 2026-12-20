package com.example.dakadaka.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 桌面小组件 ②：倒数日（2×2），卡片展示最近一个倒数日的重复徽章、标题、还有 / 已过天数与目标日期。 */
class CountdownWidgetProvider : AppWidgetProvider() {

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