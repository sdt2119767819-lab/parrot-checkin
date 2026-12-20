package com.example.dakadaka.reminder

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.app.NotificationCompat
import com.example.dakadaka.R
import com.example.dakadaka.system.OemBrand
import com.example.dakadaka.system.OemKeepAlive

/** 通知统一品牌元素：品牌绿、通知大图（带缓存的解码结果）与厂商图标适配。 */
object NotificationBrand {
    /** 品牌绿色：与 App 主按钮 / 主题绿保持一致。 */
    const val COLOR = 0xFF2E7D5B.toInt()

    @Volatile
    private var cachedLargeIcon: Bitmap? = null

    /**
     * v0.9.6：vivo / 小米会把通知左侧图标统一替换为应用桌面图标，
     * 此时右侧再挂大图会形成重复图标，因此仅这两家不挂 largeIcon。
     */
    fun shouldAttachLargeIcon(brand: OemBrand): Boolean = when (brand) {
        OemBrand.VIVO,
        OemBrand.XIAOMI -> false
        else -> true
    }

    /** 统一设置通知小图标、品牌色，并按厂商策略决定是否附加通知大图。 */
    fun applyBrand(
        builder: NotificationCompat.Builder,
        context: Context
    ): NotificationCompat.Builder {
        val appContext = context.applicationContext
        builder
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(COLOR)
        if (shouldAttachLargeIcon(OemKeepAlive.currentBrand())) {
            builder.setLargeIcon(largeIcon(appContext))
        }
        return builder
    }

    /** 解码通知大图并缓存，避免每次发通知都重新解码。 */
    fun largeIcon(context: Context): Bitmap? {
        cachedLargeIcon?.let { return it }
        synchronized(this) {
            cachedLargeIcon?.let { return it }
            val bitmap = runCatching {
                BitmapFactory.decodeResource(context.applicationContext.resources, R.drawable.ic_notification_large)
            }.getOrNull()
            cachedLargeIcon = bitmap
            return bitmap
        }
    }
}