package com.example.dakadaka.reminder

import android.annotation.SuppressLint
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
import com.example.dakadaka.MainActivity
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.ScheduleItem
import com.example.dakadaka.data.ScheduleRules
import com.example.dakadaka.data.TaskIconCatalog
import com.example.dakadaka.data.TempTodo

object ReminderNotifier {

    const val CHANNEL_ID = "daka_reminders"
    const val SUMMARY_NOTIFICATION_ID = 0x5A11
    const val TEST_NOTIFICATION_ID = 0x7E57

    /** 临时待办通知 ID 独立命名空间，避免与普通任务 id.hashCode() 撞号。 */
    fun tempTodoNotificationId(todoId: String): Int = "temp_todo:$todoId".hashCode()

    /** 日程提醒通知 ID 独立命名空间，避免与任务 / 临时待办通知撞号。 */
    fun scheduleNotificationId(itemId: String): Int = "schedule:$itemId".hashCode()

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "打卡提醒",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "到点提醒你完成每日打卡，以及每日未完成汇总"
            // v0.9.7：明确跟随系统通知音量（USAGE_NOTIFICATION），不使用闹钟 / 媒体音轨
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }
        manager.createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission")
    fun show(
        context: Context,
        taskId: String,
        name: String,
        emoji: String,
        reminderTime: String?,
        reminderMessage: String? = null
    ) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)

        val notificationId = taskId.hashCode()
        val contentIntent = openAppPendingIntent(context, notificationId)

        val checkInIntent = Intent(context, CheckInActionReceiver::class.java).apply {
            action = CheckInActionReceiver.ACTION_CHECK_IN
            putExtra(CheckInActionReceiver.EXTRA_TASK_ID, taskId)
        }
        val checkInPending = PendingIntent.getBroadcast(
            context,
            notificationId,
            checkInIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, SnoozeActionReceiver::class.java).apply {
            action = SnoozeActionReceiver.ACTION_SNOOZE
            putExtra(SnoozeActionReceiver.EXTRA_TASK_ID, taskId)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            notificationId xor 0x51A2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = reminderMessage?.takeIf { it.isNotBlank() }
            ?: if (reminderTime.isNullOrBlank()) {
                "该完成今天的打卡啦，点这里开始"
            } else {
                "每天 $reminderTime 提醒 · 点这里完成今天的打卡"
            }
        val notification = NotificationBrand.applyBrand(
            NotificationCompat.Builder(context, CHANNEL_ID),
            context
        )
            // v0.9.0：预设线条图标只显示任务名，绝不把 "icon:xxx" 前缀泄露到通知文案
            .setContentTitle(TaskIconCatalog.formatTaskTitle(emoji, name))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .addAction(0, "立即打卡", checkInPending)
            .addAction(0, "稍后 ${ReminderScheduler.SNOOZE_MINUTES} 分钟", snoozePending)
            .build()

        notifySafely(context, notificationId, notification)
    }

    /** 每日未完成汇总提醒：把今天还没打卡的任务列出来。 */
    @SuppressLint("MissingPermission")
    fun showSummary(context: Context, pendingTasks: List<HabitTask>) {
        if (pendingTasks.isEmpty() || !canPostNotifications(context)) return
        ensureChannel(context)

        val contentIntent = openAppPendingIntent(context, SUMMARY_NOTIFICATION_ID)
        val snoozeIntent = Intent(context, SnoozeActionReceiver::class.java).apply {
            action = SnoozeActionReceiver.ACTION_SNOOZE
            putExtra(SnoozeActionReceiver.EXTRA_IS_SUMMARY, true)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            SUMMARY_NOTIFICATION_ID xor 0x51A2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val names = pendingTasks.take(3).joinToString("、") {
            TaskIconCatalog.formatTaskTitle(it.emoji, it.name)
        }
        val suffix = if (pendingTasks.size > 3) " 等 ${pendingTasks.size} 项" else ""
        val text = "还没完成：$names$suffix"

        val notification = NotificationBrand.applyBrand(
            NotificationCompat.Builder(context, CHANNEL_ID),
            context
        )
            .setContentTitle("今天还有 ${pendingTasks.size} 项待打卡")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .addAction(0, "稍后 ${ReminderScheduler.SNOOZE_MINUTES} 分钟", snoozePending)
            .build()

        notifySafely(context, SUMMARY_NOTIFICATION_ID, notification)
    }

    /** 设置页「发送测试提醒」：不经过闹钟与免打扰，直接发一条通知验证权限和渠道。 */
    @SuppressLint("MissingPermission")
    fun showTest(context: Context) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)

        val contentIntent = openAppPendingIntent(context, TEST_NOTIFICATION_ID)
        val notification = NotificationBrand.applyBrand(
            NotificationCompat.Builder(context, CHANNEL_ID),
            context
        )
            .setContentTitle("测试提醒")
            .setContentText("通知正常，到点会这样提醒你打卡")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        notifySafely(context, TEST_NOTIFICATION_ID, notification)
    }

    /**
     * v0.9.0 临时待办一次性到点通知：
     * - 标题为待办内容（不带任何图标前缀），正文优先展示备注预览；
     * - 提供「标记完成」操作按钮，点主体打开 App。
     */
    @SuppressLint("MissingPermission")
    fun showTempTodo(context: Context, todo: TempTodo) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)
        val notificationId = tempTodoNotificationId(todo.id)
        val contentIntent = openAppPendingIntent(context, notificationId)

        val doneIntent = Intent(context, TempTodoDoneActionReceiver::class.java).apply {
            action = TempTodoDoneActionReceiver.ACTION_MARK_DONE
            putExtra(TempTodoDoneActionReceiver.EXTRA_TEMP_TODO_ID, todo.id)
        }
        val donePending = PendingIntent.getBroadcast(
            context,
            notificationId,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notePreview = todo.note?.takeIf { it.isNotBlank() }
        val text = if (notePreview != null) "备注：$notePreview" else "临时待办到点提醒，记得处理"
        val notification = NotificationBrand.applyBrand(
            NotificationCompat.Builder(context, CHANNEL_ID),
            context
        )
            .setContentTitle(todo.content)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .addAction(0, "标记完成", donePending)
            .build()
        notifySafely(context, notificationId, notification)
    }

    fun cancelTempTodo(context: Context, todoId: String) {
        NotificationManagerCompat.from(context).cancel(tempTodoNotificationId(todoId))
    }

    /**
     * v0.9.1 日程到点通知：
     * - 标题形如「09:00 · 学习」；
     * - 正文优先展示时间段（有结束时间时）或备注，都没有则用默认提示；
     * - 点击通知直达「日程」一级 Tab。
     */
    @SuppressLint("MissingPermission")
    fun showSchedule(context: Context, item: ScheduleItem) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)
        val notificationId = scheduleNotificationId(item.id)
        val contentIntent = openSchedulePendingIntent(context, notificationId)
        val title = "${item.startTime} · ${item.title}"
        val text = scheduleBodyText(item)
        val notification = NotificationBrand.applyBrand(
            NotificationCompat.Builder(context, CHANNEL_ID),
            context
        )
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        notifySafely(context, notificationId, notification)
    }

    /** 日程通知正文：时间段 > 备注 > 默认提示。 */
    fun scheduleBodyText(item: ScheduleItem): String {
        val range = item.endTime?.takeIf { it.isNotBlank() }?.let { "${item.startTime} – $it" }
        val note = item.note?.trim()?.takeIf { it.isNotEmpty() }
        return when {
            range != null -> if (note != null) "$range · $note" else "时间段 $range"
            note != null -> note
            else -> "日程到点提醒"
        }
    }

    fun cancelSchedule(context: Context, itemId: String) {
        NotificationManagerCompat.from(context).cancel(scheduleNotificationId(itemId))
    }

    fun cancel(context: Context, taskId: String) {
        NotificationManagerCompat.from(context).cancel(taskId.hashCode())
    }

    fun cancelSummary(context: Context) {
        NotificationManagerCompat.from(context).cancel(SUMMARY_NOTIFICATION_ID)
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

    private fun openAppPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openSchedulePendingIntent(context: Context, requestCode: Int): PendingIntent {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_SCHEDULE, true)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun notifySafely(context: Context, id: Int, notification: android.app.Notification) {
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // 通知权限被系统收回时静默跳过，不影响后续排程
        }
    }
}