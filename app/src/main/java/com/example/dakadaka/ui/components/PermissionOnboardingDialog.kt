package com.example.dakadaka.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.dakadaka.system.OemKeepAlive
import com.example.dakadaka.system.PermissionOnboardingRules
import com.example.dakadaka.ui.theme.DakaCard
import com.example.dakadaka.ui.theme.DakaGreen
import com.example.dakadaka.ui.theme.DakaGreenDark
import com.example.dakadaka.ui.theme.DakaLine
import com.example.dakadaka.ui.theme.DakaOnGreen
import com.example.dakadaka.ui.theme.DakaSubText
import com.example.dakadaka.ui.theme.DakaText

/**
 * v0.9.8：方案 B 极简权限引导弹窗 —— 干净的 4/5 行紧凑列表。
 * 每行：左侧标题 + 一行短说明/状态，右侧仅 1 个按钮；能弹系统原生窗的优先直接弹原生窗。
 * 每次从系统设置返回 ON_RESUME 自动刷新实时状态；完成 / 稍后再说都会写入已完成，不再反复打扰。
 */
@Composable
fun PermissionOnboardingDialog(
    oemKeepAliveConfirmed: Boolean,
    onOemKeepAliveConfirmedChange: (Boolean) -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val haptic = rememberDakaHaptic()
    val lifecycleOwner = LocalLifecycleOwner.current
    val brand = remember { OemKeepAlive.currentBrand() }
    val powerShortHint = remember(brand) { PermissionOnboardingRules.brandPowerShortHint(brand) }

    var notificationAllowed by remember { mutableStateOf(OemKeepAlive.isNotificationAllowed(context)) }
    var soundVibrationReady by remember { mutableStateOf(OemKeepAlive.isNotificationSoundVibrationReady(context)) }
    var batteryUnrestricted by remember { mutableStateOf(OemKeepAlive.isIgnoringBatteryOptimizations(context)) }
    var dndAccessAllowed by remember { mutableStateOf(OemKeepAlive.isDndAccessAllowed(context)) }
    var exactAlarmAllowed by remember { mutableStateOf(OemKeepAlive.isExactAlarmAllowed(context)) }

    fun refreshPermissions() {
        notificationAllowed = OemKeepAlive.isNotificationAllowed(context)
        soundVibrationReady = OemKeepAlive.isNotificationSoundVibrationReady(context)
        batteryUnrestricted = OemKeepAlive.isIgnoringBatteryOptimizations(context)
        dndAccessAllowed = OemKeepAlive.isDndAccessAllowed(context)
        exactAlarmAllowed = OemKeepAlive.isExactAlarmAllowed(context)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        refreshPermissions()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val needsRuntimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_GRANTED

    AlertDialog(
        onDismissRequest = onDone,
        shape = RoundedCornerShape(20.dp),
        containerColor = DakaCard,
        title = {
            Text(
                text = "开启核心权限",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = DakaText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "完成以下权限设置，确保提醒响铃与番茄钟后台准时结束",
                    fontSize = 12.5.sp,
                    color = DakaSubText,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(8.dp))

                // 1. 通知提醒：Android 13+ 未授运行时权限时直接弹系统原生请求窗
                OnboardingCompactRow(
                    title = "通知提醒",
                    statusText = if (notificationAllowed) "已开启" else "接收打卡与专注结束提醒",
                    statusOk = notificationAllowed,
                    actionLabel = if (needsRuntimePermission) "允许" else "设置",
                    actionEnabled = true,
                    onAction = {
                        haptic.tick()
                        if (needsRuntimePermission) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            OemKeepAlive.openAppNotificationSettings(context)
                        }
                    }
                )
                OnboardingHairline()

                // 2. 声音与震动：直达「番茄钟完成」渠道设置
                OnboardingCompactRow(
                    title = "声音与震动",
                    statusText = if (soundVibrationReady) "已开启" else "打开响铃、震动与横幅，避免通知静音",
                    statusOk = soundVibrationReady,
                    actionLabel = "去开启",
                    actionEnabled = true,
                    onAction = {
                        haptic.tick()
                        OemKeepAlive.openNotificationSoundSettings(context)
                    }
                )
                OnboardingHairline()

                // 3. 后台耗电：未忽略电池优化 → 系统原生弹窗；已允许 → 厂商后台耗电页并自动确认
                OnboardingCompactRow(
                    title = "后台耗电",
                    statusText = powerShortHint,
                    statusOk = false,
                    actionLabel = "去开启",
                    actionEnabled = true,
                    onAction = {
                        haptic.tick()
                        if (!batteryUnrestricted) {
                            OemKeepAlive.openBatteryOptimization(context)
                        } else {
                            OemKeepAlive.openOemBackgroundPowerSettings(context)
                            if (!oemKeepAliveConfirmed) onOemKeepAliveConfirmedChange(true)
                        }
                    }
                )
                OnboardingHairline()

                // 4. 番茄钟免打扰（可选）
                OnboardingCompactRow(
                    title = "番茄钟免打扰 · 可选",
                    statusText = if (dndAccessAllowed) "已授权" else "专注时自动免打扰，结束后恢复",
                    statusOk = dndAccessAllowed,
                    actionLabel = "去授权",
                    actionEnabled = true,
                    onAction = {
                        haptic.tick()
                        runCatching {
                            context.startActivity(
                                Intent(AndroidSettings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                )

                // 5. 精确闹钟：仅极少数系统受限时显示，不占常规篇幅
                if (!exactAlarmAllowed) {
                    OnboardingHairline()
                    OnboardingCompactRow(
                        title = "精确闹钟",
                        statusText = "未允许时到点提醒可能被系统延迟",
                        statusOk = false,
                        actionLabel = "去开启",
                        actionEnabled = true,
                        onAction = {
                            haptic.tick()
                            OemKeepAlive.openExactAlarmSettings(context)
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptic.confirm()
                    onDone()
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DakaGreen,
                    contentColor = DakaOnGreen
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "完成",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptic.tick()
                    onDone()
                }
            ) {
                Text(
                    text = "稍后再说",
                    fontSize = 14.sp,
                    color = DakaSubText
                )
            }
        }
    )
}

/** 极简权限行：左侧标题 + 1 行短说明/状态，右侧仅 1 个轻量操作按钮。 */
@Composable
private fun OnboardingCompactRow(
    title: String,
    statusText: String,
    statusOk: Boolean,
    actionLabel: String,
    actionEnabled: Boolean,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = DakaText
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = statusText,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = if (statusOk) DakaGreenDark else DakaSubText
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 58.dp, minHeight = 38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(DakaCard)
                .clickable(enabled = actionEnabled, onClick = onAction)
                .padding(horizontal = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = actionLabel,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (actionEnabled) DakaGreenDark else DakaLine,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun OnboardingHairline() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(DakaLine)
    )
}