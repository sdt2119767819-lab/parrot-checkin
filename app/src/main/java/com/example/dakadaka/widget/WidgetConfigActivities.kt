package com.example.dakadaka.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.dakadaka.DakaApplication
import com.example.dakadaka.data.CheckInStats
import com.example.dakadaka.data.CountdownOrdering
import com.example.dakadaka.data.DateText
import com.example.dakadaka.data.TaskExpiry
import com.example.dakadaka.data.settings.AppSettings
import com.example.dakadaka.data.settings.ThemeMode
import com.example.dakadaka.ui.components.TaskGlyph
import com.example.dakadaka.ui.theme.habitColorAt
import java.time.LocalDate

/** 小组件配置页类型：倒数日 / 单任务月度格子。 */
enum class WidgetConfigKind { COUNTDOWN, HABIT_MONTH }

/** 倒数日小组件的极简配置页。 */
class CountdownWidgetConfigActivity : BaseWidgetConfigActivity() {
    override val kind: WidgetConfigKind = WidgetConfigKind.COUNTDOWN
}

/** 单任务月度格子小组件的极简配置页。 */
class HabitMonthWidgetConfigActivity : BaseWidgetConfigActivity() {
    override val kind: WidgetConfigKind = WidgetConfigKind.HABIT_MONTH
}

abstract class BaseWidgetConfigActivity : ComponentActivity() {

    abstract val kind: WidgetConfigKind

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 先默认取消，只有用户明确点选或选择「使用默认」才返回 RESULT_OK
        setResult(RESULT_CANCELED)
        val widgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val app = application as DakaApplication
        enableEdgeToEdge()
        setContent {
            val settings by app.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            val dark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // 跟随 App 内实际深浅色主题（而非仅系统）同步状态栏 / 导航栏图标深浅
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
            com.example.dakadaka.ui.theme.DakaTheme(darkTheme = dark) {
                WidgetConfigScreen(
                    kind = kind,
                    app = app,
                    widgetId = widgetId,
                    onDone = { finishWithOk(widgetId) },
                    onCancel = { finish() }
                )
            }
        }
    }

    private fun finishWithOk(widgetId: Int) {
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        setResult(RESULT_OK, result)
        finish()
    }
}

@Composable
private fun WidgetConfigScreen(
    kind: WidgetConfigKind,
    app: DakaApplication,
    widgetId: Int,
    onDone: () -> Unit,
    onCancel: () -> Unit
) {
    val colors = com.example.dakadaka.ui.theme.DakaTheme.colors
    val today: LocalDate = DateText.today()
    val tasks by app.repository.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val countdowns by app.repository.countdowns.collectAsStateWithLifecycle(initialValue = emptyList())
    val store = WidgetBindingStore(app)

    val title = when (kind) {
        WidgetConfigKind.COUNTDOWN -> "选择要显示的倒数日"
        WidgetConfigKind.HABIT_MONTH -> "选择要展示月度格子的任务"
    }
    val emptyHint = when (kind) {
        WidgetConfigKind.COUNTDOWN -> "还没有倒数日，可以先使用默认设置，创建倒数日后小组件会自动显示最近的一个。"
        WidgetConfigKind.HABIT_MONTH -> "还没有活跃任务，可以先使用默认设置，创建任务后小组件会自动展示第一个活跃任务。"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 20.dp)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Spacer(Modifier.height(18.dp))
        Text(text = title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = colors.text)
        Spacer(Modifier.height(4.dp))
        Text(text = "选好之后，桌面小组件会立即同步数据", fontSize = 13.sp, color = colors.subText)
        Spacer(Modifier.height(16.dp))

        when (kind) {
            WidgetConfigKind.COUNTDOWN -> {
                val sorted = CountdownOrdering.sorted(countdowns, today)
                if (sorted.isEmpty()) {
                    EmptyWithDefault(
                        hint = emptyHint,
                        onUseDefault = {
                            store.setCountdownTarget(widgetId, null)
                            WidgetUpdater.refreshAll(app)
                            onDone()
                        },
                        onCancel = onCancel
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sorted, key = { it.first.id }) { (event, display) ->
                            ConfigRow(
                                title = event.title,
                                subtitle = when {
                                    display.primaryDays == 0L -> "就是今天"
                                    display.primaryDays > 0 -> "还有 ${display.primaryDays} 天"
                                    else -> "已过 ${-display.primaryDays} 天"
                                },
                                onClick = {
                                    store.setCountdownTarget(widgetId, event.id)
                                    WidgetUpdater.refreshAll(app)
                                    onDone()
                                }
                            )
                        }
                        item { Spacer(Modifier.height(12.dp)) }
                    }
                    TextButton(onClick = onCancel, modifier = Modifier.padding(bottom = 12.dp)) {
                        Text("取消", color = colors.subText, fontSize = 14.sp)
                    }
                }
            }
            WidgetConfigKind.HABIT_MONTH -> {
                val active = tasks.filter { TaskExpiry.isActive(it, today) }
                if (active.isEmpty()) {
                    EmptyWithDefault(
                        hint = emptyHint,
                        onUseDefault = {
                            store.setHabitTarget(widgetId, null)
                            WidgetUpdater.refreshAll(app)
                            onDone()
                        },
                        onCancel = onCancel
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(active, key = { it.id }) { task ->
                            ConfigRow(
                                title = task.name,
                                icon = task.emoji,
                                iconTint = habitColorAt(task.colorIndex).accent,
                                subtitle = "连续 ${CheckInStats.currentStreak(task, today)} 天",
                                onClick = {
                                    store.setHabitTarget(widgetId, task.id)
                                    WidgetUpdater.refreshAll(app)
                                    onDone()
                                }
                            )
                        }
                        item { Spacer(Modifier.height(12.dp)) }
                    }
                    TextButton(onClick = onCancel, modifier = Modifier.padding(bottom = 12.dp)) {
                        Text("取消", color = colors.subText, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfigRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    icon: String? = null,
    iconTint: androidx.compose.ui.graphics.Color = com.example.dakadaka.ui.theme.DakaTheme.colors.text
) {
    val colors = com.example.dakadaka.ui.theme.DakaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            TaskGlyph(icon = icon, tint = iconTint, size = 20.dp)
            Spacer(Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = colors.text)
            Spacer(Modifier.height(2.dp))
            Text(text = subtitle, fontSize = 12.sp, color = colors.subText)
        }
        Text(text = "选择", fontSize = 13.sp, color = colors.greenDark, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun EmptyWithDefault(hint: String, onUseDefault: () -> Unit, onCancel: () -> Unit) {
    val colors = com.example.dakadaka.ui.theme.DakaTheme.colors
    Column(modifier = Modifier.fillMaxSize()) {
        Text(text = hint, fontSize = 14.sp, color = colors.subText, lineHeight = 22.sp)
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onUseDefault,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.green,
                contentColor = colors.onGreen
            )
        ) {
            Text("使用默认（创建后自动显示）", fontSize = 14.sp)
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onCancel) {
            Text("取消添加", fontSize = 13.sp, color = colors.subText)
        }
    }
}