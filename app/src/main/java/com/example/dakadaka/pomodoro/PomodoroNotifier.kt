package com.example.dakadaka.pomodoro

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import com.example.dakadaka.MainActivity
import com.example.dakadaka.data.TaskIconCatalog
import com.example.dakadaka.reminder.NotificationBrand
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 番茄钟的常驻计时通知与「专注完成 · 去打卡」通知。 */
object PomodoroNotifier {

    private const val PREFS_NOTIFY = "pomodoro_notify_prefs"
    private const val KEY_LIVE_CHRONOMETER = "live_chronometer_enabled"

    // v0.9.3：旧渠道属性创建后不可修改，升级为新 ID 才能获得 DEFAULT 可见性与原生倒计时展示
    const val ONGOING_CHANNEL_ID = "pomodoro_ongoing_v2"
    private const val LEGACY_ONGOING_CHANNEL_ID = "pomodoro_ongoing"
    /** v0.9.7：完成渠道升级到 v4 —— 高优先级 + 允许绕过勿扰 + 公共锁屏可见 + 系统默认通知音（USAGE_NOTIFICATION，跟随通知音量）。 */
    const val DONE_CHANNEL_ID = "pomodoro_done_v4"
    /** 旧版完成渠道（创建后音频属性不可变，升级 ID 后统一删除清理）。 */
    val LEGACY_DONE_CHANNEL_IDS = listOf("pomodoro_done", "pomodoro_done_v2", "pomodoro_done_v3")
    const val ONGOING_NOTIFICATION_ID = 0x9050
    const val DONE_NOTIFICATION_ID = 0x9051

    /** MainActivity 启动参数：打开对应任务的番茄钟页面。 */
    const val EXTRA_OPEN_POMODORO = "open_pomodoro_task_id"

    /** MainActivity 启动参数：打开对应任务详情页（完成通知「去打卡」）。 */
    const val EXTRA_OPEN_TASK = "open_task_id"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        // 常驻计时渠道：IMPORTANCE_DEFAULT 避免被国产系统折进静默通知，同时完全静音不震动、锁屏与状态栏可见
        val ongoing = NotificationChannel(
            ONGOING_CHANNEL_ID,
            "番茄钟计时",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "番茄钟运行时在通知栏与锁屏显示实时倒计时，可暂停或结束"
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val done = NotificationChannel(
            DONE_CHANNEL_ID,
            "番茄钟完成",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "专注时间结束时通过横幅、声音与震动提醒你，并提供「去打卡」入口"
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 260L, 130L, 260L)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            // 专注结束这一条必须穿透免打扰：用户此刻需要立刻知道时间到了
            setBypassDnd(true)
            // v0.9.7：严格绑定系统通知音量，使用默认通知铃声与 USAGE_NOTIFICATION 音轨
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }
        manager.createNotificationChannel(ongoing)
        manager.createNotificationChannel(done)
        // 清理旧渠道，避免系统设置里残留永远不会再使用的旧计时 / 旧完成渠道
        runCatching { manager.deleteNotificationChannel(LEGACY_ONGOING_CHANNEL_ID) }
        LEGACY_DONE_CHANNEL_IDS.forEach { legacy ->
            runCatching { manager.deleteNotificationChannel(legacy) }
        }
    }

    fun formatTime(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val minutes = safe / 60
        val seconds = safe % 60
        return "%02d:%02d".format(minutes, seconds)
    }

    /** 同步写入轻量缓存，供后台冷启动的 PomodoroService 无阻塞读取。 */
    fun syncLiveChronometer(context: Context, enabled: Boolean) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NOTIFY, Context.MODE_PRIVATE)
                .edit { putBoolean(KEY_LIVE_CHRONOMETER, enabled) }
        }
    }

    /** 默认开启；DataStore 写入时会同步镜像到 SharedPreferences。 */
    fun isLiveChronometerEnabled(context: Context): Boolean = runCatching {
        context.applicationContext
            .getSharedPreferences(PREFS_NOTIFY, Context.MODE_PRIVATE)
            .getBoolean(KEY_LIVE_CHRONOMETER, true)
    }.getOrDefault(true)

    /**
     * v0.9.5 常驻通知正文纯逻辑：
     * - 运行态 + 实时跳秒：明确展示预计结束钟点；
     * - 运行态 + 关闭实时跳秒：不启用 Chronometer，彻底避免系统冻结时出现负倒计时；
     * - 暂停态：保持显示暂停瞬间的剩余时间。
     */
    fun buildOngoingContentText(
        running: Boolean,
        endAtMillis: Long,
        remainingSeconds: Int,
        liveChronometer: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        if (!running) {
            return "${formatTime(remainingSeconds)} · 已暂停，点「继续」接着专注"
        }
        val endText = if (endAtMillis > 0L) {
            Instant.ofEpochMilli(endAtMillis)
                .atZone(zoneId)
                .format(DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA))
        } else {
            "--:--"
        }
        return if (liveChronometer) {
            "预计 $endText 结束 · 保持专注"
        } else {
            "预计 $endText 结束 · 专注中"
        }
    }

    /** 设置页切换「实时跳秒」时立即刷新当前运行中的常驻通知。 */
    @SuppressLint("MissingPermission")
    fun refreshOngoing(context: Context, state: PomodoroState) {
        runCatching {
            ensureChannels(context)
            NotificationManagerCompat.from(context)
                .notify(ONGOING_NOTIFICATION_ID, ongoingNotification(context, state))
        }
    }

    /**
     * v0.9.4：到点前台服务冷启动时，若会话已经在恢复阶段结算完成，用这枚极简静默通知
     * 先满足 Android 12+ 的 startForeground 契约，随后服务会立即移除它并延迟退场。
     */
    fun settlingNotification(context: Context): Notification {
        ensureChannels(context)
        val builder = NotificationCompat.Builder(context, ONGOING_CHANNEL_ID)
        return NotificationBrand.applyBrand(builder, context)
            .setContentTitle("专注结算中")
            .setContentText("正在整理本次专注结果")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setUsesChronometer(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    fun ongoingNotification(
        context: Context,
        state: PomodoroState,
        liveChronometer: Boolean = isLiveChronometerEnabled(context)
    ): Notification {
        ensureChannels(context)
        val status = if (state.running) "专注中" else "已暂停"
        val title = "$status · ${TaskIconCatalog.formatTaskTitle(state.taskEmoji, state.taskName)}"
        val contentText = buildOngoingContentText(
            running = state.running,
            endAtMillis = state.endAtMillis,
            remainingSeconds = state.remainingSeconds,
            liveChronometer = liveChronometer
        )

        val contentIntent = openAppPendingIntent(
            context = context,
            requestCode = ONGOING_NOTIFICATION_ID,
            extraKey = EXTRA_OPEN_POMODORO,
            taskId = state.taskId
        )

        val toggleAction = if (state.running) {
            PomodoroActionReceiver.ACTION_PAUSE
        } else {
            PomodoroActionReceiver.ACTION_RESUME
        }
        val toggleLabel = if (state.running) "暂停" else "继续"
        val togglePending = actionPendingIntent(
            context = context,
            action = toggleAction,
            requestCode = ONGOING_NOTIFICATION_ID xor 0x1A1
        )
        val endPending = actionPendingIntent(
            context = context,
            action = PomodoroActionReceiver.ACTION_ABANDON,
            requestCode = ONGOING_NOTIFICATION_ID xor 0x2B2
        )

        val builder = NotificationBrand.applyBrand(
            NotificationCompat.Builder(context, ONGOING_CHANNEL_ID),
            context
        )
            .setContentTitle(title)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(contentIntent)
            .addAction(0, toggleLabel, togglePending)
            .addAction(0, "结束", endPending)

        if (state.running) {
            // v0.9.5：实时跳秒可关闭；关闭后完全停用系统 Chronometer 与时间戳，
            // 即使进程被严格冻结也不会出现 -00:25 的负倒计时观感，正文改为预计结束钟点。
            builder.setContentText(contentText)
            if (liveChronometer) {
                builder
                    .setWhen(state.endAtMillis)
                    .setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
            } else {
                builder
                    .setWhen(0L)
                    .setShowWhen(false)
                    .setUsesChronometer(false)
            }
        } else {
            // 暂停态停止倒计时，展示暂停瞬间的剩余时间
            builder
                .setShowWhen(false)
                .setUsesChronometer(false)
                .setContentText(contentText)
        }
        return builder.build()
    }

    @SuppressLint("MissingPermission")
    fun showFinished(context: Context, finished: PomodoroFinished) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val openTask = openAppPendingIntent(
            context = context,
            requestCode = DONE_NOTIFICATION_ID,
            extraKey = EXTRA_OPEN_TASK,
            taskId = finished.taskId
        )
        val text = "「${TaskIconCatalog.formatTaskTitle(finished.taskEmoji, finished.taskName)}」专注 ${finished.minutes} 分钟完成，记得去打卡"
        val notification = NotificationBrand.applyBrand(
            NotificationCompat.Builder(context, DONE_CHANNEL_ID),
            context
        )
            .setContentTitle("专注完成")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openTask)
            .addAction(0, "去打卡", openTask)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(DONE_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // 通知权限被收回时静默跳过，不影响计时与免打扰恢复
        }
    }

    fun cancelOngoing(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(ONGOING_NOTIFICATION_ID) }
    }

    fun cancelFinished(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(DONE_NOTIFICATION_ID) }
    }

    private fun actionPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, PomodoroActionReceiver::class.java).apply {
            this.action = action
            data = "daka://pomodoro/${action.hashCode()}".toUri()
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openAppPendingIntent(
        context: Context,
        requestCode: Int,
        extraKey: String,
        taskId: String
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(extraKey, taskId)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }
}