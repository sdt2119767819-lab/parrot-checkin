package com.example.dakadaka.ui.settings

import android.Manifest
import android.app.AlarmManager
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.dakadaka.data.ReminderTime
import com.example.dakadaka.data.backup.BackupReminderRules
import com.example.dakadaka.data.settings.AppSettings
import com.example.dakadaka.data.settings.ThemeMode
import com.example.dakadaka.system.OemKeepAlive
import com.example.dakadaka.ui.BackupUiState
import com.example.dakadaka.ui.SettingsSectionRules
import com.example.dakadaka.ui.components.BackArrowIcon
import com.example.dakadaka.ui.components.ChevronIcon
import com.example.dakadaka.ui.components.DakaSurfaceCard
import com.example.dakadaka.ui.components.PermissionOnboardingDialog
import com.example.dakadaka.ui.components.RootTitleRowTopPadding
import com.example.dakadaka.ui.components.RootTitleStartPadding
import com.example.dakadaka.ui.components.LocalBottomDockInset
import com.example.dakadaka.ui.components.LocalMinimalMode
import com.example.dakadaka.ui.components.SummonTitle
import com.example.dakadaka.ui.components.rememberDakaHaptic
import com.example.dakadaka.ui.theme.DakaBg
import com.example.dakadaka.ui.theme.DakaCard
import com.example.dakadaka.ui.theme.DakaFaint
import com.example.dakadaka.ui.theme.DakaFieldBg
import com.example.dakadaka.ui.theme.DakaSky
import com.example.dakadaka.ui.theme.DakaSkyDark
import com.example.dakadaka.ui.theme.DakaSkySoft
import com.example.dakadaka.ui.theme.DakaLine
import com.example.dakadaka.ui.theme.DakaSubText
import com.example.dakadaka.ui.theme.DakaText
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(
    settings: AppSettings,
    backupState: BackupUiState,
    pausedTaskCount: Int = 0,
    trashedTaskCount: Int = 0,
    onBack: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onHapticEnabledChange: (Boolean) -> Unit,
    onRemindersEnabledChange: (Boolean) -> Unit,
    onDailySummaryEnabledChange: (Boolean) -> Unit,
    onDailySummaryTimeChange: (String) -> Unit,
    onDndEnabledChange: (Boolean) -> Unit,
    onDndStartChange: (String) -> Unit,
    onDndEndChange: (String) -> Unit,
    onHideBottomDockChange: (Boolean) -> Unit = {},
    onMinimalModeChange: (Boolean) -> Unit = {},
    onOemKeepAliveConfirmedChange: (Boolean) -> Unit = {},
    onPomodoroLiveChronometerChange: (Boolean) -> Unit = {},
    onPermissionOnboardingDone: () -> Unit = {},
    onSendTestReminder: () -> Unit,
    onOpenPausedTasks: () -> Unit,
    onOpenTrash: () -> Unit = {},
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri, String?) -> Unit,
    onConfirmImport: () -> Unit,
    onCancelImport: () -> Unit,
    onRestoreRollback: () -> Unit,
    onBackupMessageShown: () -> Unit,
    onResume: () -> Unit,
    showBack: Boolean = false,
    /** v0.9.0：已有 ≥3 条任务/记录时为 true，用于「从未备份」时的温和提醒。 */
    backupReminderEligible: Boolean = false,
    onSummonDock: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = rememberDakaHaptic()
    val minimal = LocalMinimalMode.current
    val dockInset = LocalBottomDockInset.current
    val snackbarHostState = remember { SnackbarHostState() }

    var notificationAllowed by remember { mutableStateOf(hasNotificationPermission(context)) }
    var exactAlarmAllowed by remember { mutableStateOf(canScheduleExactAlarms(context)) }
    var batteryUnrestricted by remember { mutableStateOf(OemKeepAlive.isIgnoringBatteryOptimizations(context)) }
    var dndAccessAllowed by remember { mutableStateOf(OemKeepAlive.isDndAccessAllowed(context)) }
    var soundVibrationReady by remember { mutableStateOf(OemKeepAlive.isNotificationSoundVibrationReady(context)) }
    var showRollbackConfirm by remember { mutableStateOf(false) }
    var showPermissionOnboarding by rememberSaveable { mutableStateOf(false) }
    // v0.9.3：5 大主分组默认全部折叠，每个分组独立开关
    var expandedSections by rememberSaveable { mutableStateOf(SettingsSectionRules.DEFAULT_EXPANDED) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationAllowed = granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
        soundVibrationReady = OemKeepAlive.isNotificationSoundVibrationReady(context)
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportBackup(uri, queryDisplayName(context, uri))
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationAllowed = OemKeepAlive.isNotificationAllowed(context)
                exactAlarmAllowed = OemKeepAlive.isExactAlarmAllowed(context)
                batteryUnrestricted = OemKeepAlive.isIgnoringBatteryOptimizations(context)
                dndAccessAllowed = OemKeepAlive.isDndAccessAllowed(context)
                soundVibrationReady = OemKeepAlive.isNotificationSoundVibrationReady(context)
                onResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(backupState.message) {
        val message = backupState.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        onBackupMessageShown()
    }

    val versionName = remember {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0.0"
    }

    val pendingImport = backupState.pendingImport
    if (showRollbackConfirm) {
        AlertDialog(
            onDismissRequest = { if (!backupState.isBusy) showRollbackConfirm = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = DakaCard,
            title = {
                Text(
                    text = "撤销上次覆盖恢复？",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
            },
            text = {
                Text(
                    text = "将用覆盖恢复前的数据替换手机当前的全部任务、临时待办和打卡记录。",
                    fontSize = 14.sp,
                    color = DakaSubText,
                    lineHeight = 21.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRollbackConfirm = false
                        onRestoreRollback()
                    },
                    enabled = !backupState.isBusy
                ) {
                    Text("确认撤销", color = DakaSkyDark, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRollbackConfirm = false },
                    enabled = !backupState.isBusy
                ) {
                    Text("取消", color = DakaSubText)
                }
            }
        )
    }

    if (pendingImport != null) {
        AlertDialog(
            onDismissRequest = { if (!backupState.isBusy) onCancelImport() },
            shape = RoundedCornerShape(20.dp),
            containerColor = DakaCard,
            title = {
                Text(
                    text = "从备份恢复？",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
            },
            text = {
                Column {
                    Text(
                        text = "将用这份备份覆盖手机当前的全部任务、临时待办和打卡记录。",
                        fontSize = 14.sp,
                        color = DakaSubText,
                        lineHeight = 21.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = DakaFieldBg
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pendingImport.fileName?.takeIf { it.isNotBlank() }?.let {
                                InfoRow("备份文件", it)
                            }
                            InfoRow("备份时间", formatBackupTime(pendingImport.exportedAt))
                            InfoRow("备份版本", pendingImport.appVersion ?: "未知")
                            InfoRow(
                                "包含内容",
                                buildString {
                                    append("${pendingImport.taskCount} 个任务 · ${pendingImport.checkInCount} 条打卡记录 · ${pendingImport.countdownCount} 个倒数日")
                                    if (pendingImport.focusCount > 0) {
                                        append(" · ${pendingImport.focusCount} 条专注记录")
                                    }
                                    if (pendingImport.quickCount > 0) {
                                        append(" · ${pendingImport.quickCount} 个快捷方式")
                                    }
                                    if (pendingImport.tempTodoCount > 0) {
                                        append(" · ${pendingImport.tempTodoCount} 条临时待办")
                                    }
                                    if (pendingImport.schedulePlanCount > 0) {
                                        append(" · ${pendingImport.schedulePlanCount} 张日程表")
                                    }
                                    if (pendingImport.trashedTaskCount > 0) {
                                        append(" · ${pendingImport.trashedTaskCount} 个回收站任务")
                                    }
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "恢复前会自动保存回滚快照，可在设置里撤销上次恢复。",
                        fontSize = 12.sp,
                        color = DakaSubText,
                        lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = onConfirmImport,
                    enabled = !backupState.isBusy
                ) {
                    Text(
                        text = if (backupState.isBusy) "正在恢复…" else "覆盖并恢复",
                        color = DakaSkyDark,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onCancelImport,
                    enabled = !backupState.isBusy
                ) {
                    Text("取消", color = DakaSubText)
                }
            }
        )
    }

    if (showPermissionOnboarding) {
        PermissionOnboardingDialog(
            oemKeepAliveConfirmed = settings.oemKeepAliveConfirmed,
            onOemKeepAliveConfirmedChange = onOemKeepAliveConfirmedChange,
            onDone = {
                showPermissionOnboarding = false
                onPermissionOnboardingDone()
            }
        )
    }

    val permissionNotice = when {
        !settings.remindersEnabled -> null
        !notificationAllowed -> "通知权限未开启，提醒无法送达"
        !exactAlarmAllowed -> "精确提醒未开启，通知可能延迟"
        else -> null
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = DakaBg,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = dockInset)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(14.dp),
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface
                )
            }
        },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(
                        start = if (showBack) 14.dp else RootTitleStartPadding,
                        end = 14.dp,
                        top = if (showBack) 8.dp else RootTitleRowTopPadding,
                        bottom = if (showBack) 8.dp else 0.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 作为一级 Tab 展示时隐藏返回箭头，标题自然对齐；二级推入时保留返回箭头
                if (showBack) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.tick()
                                onBack()
                            }
                            .semantics { contentDescription = "返回" },
                        contentAlignment = Alignment.Center
                    ) {
                        BackArrowIcon(modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(2.dp))
                }
                if (showBack) {
                    Text(
                        text = "设置",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DakaText
                    )
                } else {
                    SummonTitle(
                        text = "设置",
                        onClick = onSummonDock
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 10.dp, bottom = 40.dp + dockInset)
        ) {
            val brand = remember { OemKeepAlive.currentBrand() }
            val brandProfile = remember(brand) { OemKeepAlive.guideFor(brand) }
            val needsOemConfirm = OemKeepAlive.requiresOemManualConfirm(brand)
            // v0.9.5：国产 ROM 必须用户手动确认后台高耗电 / 自启动后才算真正就绪，绝不给假绿灯
            val keepAliveReady = OemKeepAlive.isKeepAliveReady(
                brand = brand,
                batteryUnrestricted = batteryUnrestricted,
                notificationAllowed = notificationAllowed,
                exactAlarmAllowed = exactAlarmAllowed,
                dndAccessAllowed = dndAccessAllowed,
                oemManualConfirmed = settings.oemKeepAliveConfirmed
            )
            val appearanceSummary = when (settings.themeMode) {
                ThemeMode.SYSTEM -> "跟随系统"
                ThemeMode.LIGHT -> "浅色"
                ThemeMode.DARK -> "深色"
            }
            val remindersSummary = if (settings.remindersEnabled) "每日提醒已开" else "每日提醒已关"
            val keepAliveSummary = when {
                needsOemConfirm && !settings.oemKeepAliveConfirmed -> "待确认 · ${brandProfile.systemName}"
                keepAliveReady -> "已就绪"
                else -> brandProfile.systemName
            }
            val tasksSummary = if (pausedTaskCount == 0 && trashedTaskCount == 0) {
                "管理"
            } else {
                buildString {
                    if (pausedTaskCount > 0) append("暂停 $pausedTaskCount")
                    if (pausedTaskCount > 0 && trashedTaskCount > 0) append(" · ")
                    if (trashedTaskCount > 0) append("回收站 $trashedTaskCount")
                }
            }
            val dataSummary = formatBackupSummary(settings.lastBackupAtMillis)
            val hapticToggle: (String) -> Unit = { sectionId ->
                haptic.tick()
                expandedSections = SettingsSectionRules.toggle(expandedSections, sectionId)
            }

            // 1. 外观（默认折叠）
            CollapsibleSettingsSection(
                title = "外观",
                summary = appearanceSummary,
                expanded = SettingsSectionRules.isExpanded(expandedSections, SettingsSectionRules.APPEARANCE),
                onToggle = { hapticToggle(SettingsSectionRules.APPEARANCE) }
            ) {
                ThemeSegmented(
                    mode = settings.themeMode,
                    onSelect = { mode ->
                        haptic.tick()
                        onThemeModeChange(mode)
                    }
                )
                Spacer(Modifier.height(8.dp))
                // v0.9.7：默认常驻显示底部导航；开启后隐藏，三连击标题可临时打开（番茄钟沉浸计时期间仍自动隐藏）
                FlatSwitchRow(
                    title = "隐藏底部导航栏",
                    subtitle = "默认常驻显示底部导航；开启后隐藏，连点左上角标题 3 次可临时打开（番茄钟计时期间仍自动沉浸隐藏）",
                    checked = settings.hideBottomDock,
                    onCheckedChange = { hidden ->
                        haptic.tick()
                        onHideBottomDockChange(hidden)
                        if (hidden) {
                            Toast.makeText(
                                context,
                                "已隐藏，连点左上角标题 3 次可打开底部导航",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
                HairlineDivider()
                // v0.9.4：极简模式；开启后副标题由 FlatSwitchRow 统一隐藏
                FlatSwitchRow(
                    title = "极简模式",
                    subtitle = "隐藏副标题与辅助提示，仅保留核心标题、图标与必要数据",
                    checked = settings.minimalMode,
                    onCheckedChange = { checked ->
                        haptic.tick()
                        onMinimalModeChange(checked)
                    }
                )
            }

            Spacer(Modifier.height(12.dp))
            // 2. 提醒与反馈（默认折叠）
            CollapsibleSettingsSection(
                title = "提醒与反馈",
                summary = remindersSummary,
                expanded = SettingsSectionRules.isExpanded(expandedSections, SettingsSectionRules.REMINDERS),
                onToggle = { hapticToggle(SettingsSectionRules.REMINDERS) }
            ) {
                FlatSwitchRow(
                    title = "每日提醒",
                    checked = settings.remindersEnabled,
                    onCheckedChange = { checked ->
                        haptic.tick()
                        onRemindersEnabledChange(checked)
                    }
                )
                HairlineDivider()
                FlatSwitchRow(
                    title = "每日汇总",
                    checked = settings.dailySummaryEnabled,
                    enabled = settings.remindersEnabled,
                    onCheckedChange = { checked ->
                        haptic.tick()
                        if (checked) ensureNotificationPermission(
                            context = context,
                            onRequest = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            onOpenSettings = { openNotificationSettings(context) }
                        )
                        onDailySummaryEnabledChange(checked)
                    }
                )
                if (settings.dailySummaryEnabled && settings.remindersEnabled) {
                    TimeValueRow(
                        label = "汇总时间",
                        value = settings.dailySummaryTime,
                        description = "修改每日汇总时间",
                        onClick = {
                            haptic.tick()
                            openTimePicker(
                                context = context,
                                current = settings.dailySummaryTime,
                                fallbackHour = 21,
                                fallbackMinute = 0,
                                onPicked = onDailySummaryTimeChange
                            )
                        }
                    )
                }
                HairlineDivider()
                FlatSwitchRow(
                    title = "免打扰时段",
                    checked = settings.dndEnabled,
                    enabled = settings.remindersEnabled,
                    onCheckedChange = { checked ->
                        haptic.tick()
                        onDndEnabledChange(checked)
                    }
                )
                if (settings.dndEnabled && settings.remindersEnabled) {
                    DndRangeRow(
                        start = settings.dndStart,
                        end = settings.dndEnd,
                        onStartClick = {
                            haptic.tick()
                            openTimePicker(
                                context = context,
                                current = settings.dndStart,
                                fallbackHour = 22,
                                fallbackMinute = 0,
                                onPicked = onDndStartChange
                            )
                        },
                        onEndClick = {
                            haptic.tick()
                            openTimePicker(
                                context = context,
                                current = settings.dndEnd,
                                fallbackHour = 7,
                                fallbackMinute = 0,
                                onPicked = onDndEndChange
                            )
                        }
                    )
                }
                HairlineDivider()
                FlatActionRow(
                    title = "发送测试提醒",
                    actionLabel = "发送",
                    enabled = true,
                    onAction = {
                        haptic.tick()
                        if (!hasNotificationPermission(context)) {
                            ensureNotificationPermission(
                                context = context,
                                onRequest = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                onOpenSettings = { openNotificationSettings(context) }
                            )
                        } else {
                            onSendTestReminder()
                            Toast.makeText(context, "已发送测试提醒，请下拉通知栏查看", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                HairlineDivider()
                FlatSwitchRow(
                    title = "触觉反馈",
                    checked = settings.hapticEnabled,
                    onCheckedChange = { checked ->
                        onHapticEnabledChange(checked)
                        if (checked) haptic.enablePreview() else haptic.tick()
                    }
                )

                if (permissionNotice != null) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = DakaFieldBg
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = permissionNotice,
                                modifier = Modifier.weight(1f),
                                fontSize = 13.sp,
                                color = DakaText
                            )
                            TextButton(
                                onClick = {
                                    haptic.tick()
                                    if (!notificationAllowed) {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS
                                            ) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notificationPermissionLauncher.launch(
                                                Manifest.permission.POST_NOTIFICATIONS
                                            )
                                        } else {
                                            openNotificationSettings(context)
                                        }
                                    } else {
                                        openExactAlarmSettings(context)
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "去开启",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DakaSkyDark
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            // 3. 后台运行与系统适配（默认折叠）：识别品牌 + 4 项状态 + 一键跳转 + 3 行本机指引
            CollapsibleSettingsSection(
                title = "后台运行与系统适配",
                summary = keepAliveSummary,
                expanded = SettingsSectionRules.isExpanded(expandedSections, SettingsSectionRules.KEEP_ALIVE),
                onToggle = { hapticToggle(SettingsSectionRules.KEEP_ALIVE) }
            ) {
                Text(
                    text = "当前系统：${brandProfile.systemName}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = DakaText
                )
                Spacer(Modifier.height(8.dp))
                KeepAliveStatusRow("电池无限制", batteryUnrestricted, "已允许", "未设置")
                KeepAliveStatusRow("通知权限", notificationAllowed, "已开启", "未开启")
                KeepAliveStatusRow("声音与震动", soundVibrationReady, "已开启", "未开启")
                KeepAliveStatusRow("精确闹钟", exactAlarmAllowed, "已允许", "受限")
                KeepAliveStatusRow("免打扰权限", dndAccessAllowed, "已授权", "未授权")
                if (needsOemConfirm) {
                    Spacer(Modifier.height(4.dp))
                    FlatSwitchRow(
                        title = "后台高耗电与自启动",
                        subtitle = "按本机指引完成「后台高耗电」「自启动」「应用详情」「通知与横幅」配置后，手动勾选确认",
                        checked = settings.oemKeepAliveConfirmed,
                        onCheckedChange = { confirmed ->
                            haptic.tick()
                            onOemKeepAliveConfirmedChange(confirmed)
                        }
                    )
                }
                Spacer(Modifier.height(2.dp))
                HairlineDivider()
                // v0.9.7：随时重新打开一站式核心权限引导
                FlatActionRow(
                    title = "打开一键权限引导",
                    actionLabel = "打开",
                    enabled = true,
                    onAction = {
                        haptic.tick()
                        showPermissionOnboarding = true
                    }
                )
                HairlineDivider()
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KeepAliveActionButton(
                        text = "电池无限制",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptic.tick()
                            OemKeepAlive.openBatteryOptimization(context)
                        }
                    )
                    KeepAliveActionButton(
                        text = "后台高耗电",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptic.tick()
                            OemKeepAlive.openOemBackgroundPowerSettings(context)
                        }
                    )
                    KeepAliveActionButton(
                        text = "自启动",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptic.tick()
                            OemKeepAlive.openAutoStartSettings(context)
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KeepAliveActionButton(
                        text = "应用详情",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptic.tick()
                            OemKeepAlive.openAppDetails(context)
                        }
                    )
                    KeepAliveActionButton(
                        text = "通知与横幅",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptic.tick()
                            OemKeepAlive.openAppNotificationSettings(context)
                        }
                    )
                }
                if (!minimal) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "本机专属设置指引",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaSubText
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        brandProfile.steps.forEachIndexed { index, step ->
                            Row(verticalAlignment = Alignment.Top) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(DakaFieldBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = DakaSubText
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = step,
                                    modifier = Modifier.weight(1f),
                                    fontSize = 12.5.sp,
                                    color = DakaSubText,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                HairlineDivider()
                // v0.9.5：通知栏实时跳秒开关；关闭后用预计结束时间替代 Chronometer，避免负倒计时。
                FlatSwitchRow(
                    title = "番茄钟通知实时跳秒",
                    subtitle = "关闭后改为显示预计结束时间，未开启手机后台耗电时可避免出现负倒计时",
                    checked = settings.pomodoroLiveChronometer,
                    onCheckedChange = { enabled ->
                        haptic.tick()
                        onPomodoroLiveChronometerChange(enabled)
                    }
                )
            }

            Spacer(Modifier.height(12.dp))
            // 4. 任务（默认折叠）
            CollapsibleSettingsSection(
                title = "任务",
                summary = tasksSummary,
                expanded = SettingsSectionRules.isExpanded(expandedSections, SettingsSectionRules.TASKS),
                onToggle = { hapticToggle(SettingsSectionRules.TASKS) }
            ) {
                FlatActionRow(
                    title = if (pausedTaskCount > 0) "已暂停 / 已归档（$pausedTaskCount）" else "已暂停 / 已归档",
                    actionLabel = if (pausedTaskCount > 0) "管理" else "暂无",
                    enabled = pausedTaskCount > 0,
                    onAction = {
                        haptic.tick()
                        onOpenPausedTasks()
                    }
                )
                HairlineDivider()
                // v0.9.2：回收站入口（有任务显示数量与管理，无任务也允许点进看空状态）
                FlatActionRow(
                    title = if (trashedTaskCount > 0) "回收站（$trashedTaskCount）" else "回收站",
                    actionLabel = if (trashedTaskCount > 0) "管理" else "查看",
                    enabled = true,
                    onAction = {
                        haptic.tick()
                        onOpenTrash()
                    }
                )
            }

            Spacer(Modifier.height(12.dp))
            // 5. 数据（默认折叠）
            CollapsibleSettingsSection(
                title = "数据",
                summary = dataSummary,
                expanded = SettingsSectionRules.isExpanded(expandedSections, SettingsSectionRules.DATA),
                onToggle = { hapticToggle(SettingsSectionRules.DATA) }
            ) {
                FlatActionRow(
                    title = "导出备份",
                    actionLabel = "导出",
                    enabled = !backupState.isBusy,
                    onAction = {
                        haptic.tick()
                        exportLauncher.launch(defaultBackupFileName())
                    }
                )
                HairlineDivider()
                FlatActionRow(
                    title = "从备份恢复",
                    actionLabel = "选择文件",
                    enabled = !backupState.isBusy,
                    onAction = {
                        haptic.tick()
                        importLauncher.launch(arrayOf("*/*"))
                    }
                )
                if (backupState.rollbackAvailable) {
                    HairlineDivider()
                    FlatActionRow(
                        title = "撤销上次覆盖恢复",
                        actionLabel = "撤销",
                        enabled = !backupState.isBusy,
                        onAction = {
                            haptic.tick()
                            showRollbackConfirm = true
                        }
                    )
                }
                // v0.9.0 备份防丢：展示上次导出时间，过久未备份或从未备份时给一句温和文字提醒（不弹窗）
                // v0.9.4 极简模式隐藏备份摘要与提醒副文案
                if (!minimal) {
                    HairlineDivider()
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        Text(
                            text = BackupReminderRules.formatLastBackup(settings.lastBackupAtMillis),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = DakaSubText
                        )
                        val nowMillis = System.currentTimeMillis()
                        if (BackupReminderRules.shouldShowReminder(
                                lastBackupAtMillis = settings.lastBackupAtMillis,
                                nowMillis = nowMillis,
                                hasEnoughData = backupReminderEligible
                            )
                        ) {
                            Spacer(Modifier.height(4.dp))
                            val isNeverBackedUp = settings.lastBackupAtMillis == null || settings.lastBackupAtMillis <= 0L
                            Text(
                                text = if (isNeverBackedUp) {
                                    "还没导出过备份。换手机或重装前建议导出一次，数据更安心。"
                                } else {
                                    "距上次备份已超过 ${BackupReminderRules.REMINDER_THRESHOLD_DAYS} 天，建议再导出一份，避免数据丢失。"
                                },
                                fontSize = 12.sp,
                                color = DakaSubText
                            )
                        }
                    }
                }
                if (backupState.isBusy) {
                    Row(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = DakaSky,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "正在处理备份文件…",
                            fontSize = 12.5.sp,
                            color = DakaSubText
                        )
                    }
                }
            }

            Spacer(Modifier.height(36.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "鹦鹉打卡  v$versionName",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = DakaSubText
                )
                Spacer(Modifier.weight(1f))
                if (!minimal) {
                    Text(
                        text = "数据仅保存在本机",
                        fontSize = 12.sp,
                        color = DakaFaint
                    )
                }
            }
        }
    }
}

/**
 * v0.9.3：设置页统一可折叠分组卡片（18dp 圆角、0.7dp 发丝描边、0 阴影）。
 * 点击标题行平滑展开/收起内部设置项，最右侧 ChevronIcon 随状态旋转 0° → 90°。
 */
@Composable
private fun CollapsibleSettingsSection(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val minimal = LocalMinimalMode.current
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        label = "settings_chevron_$title"
    )
    DakaSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 18.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DakaText
                    )
                    if (!minimal && summary.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = summary,
                            fontSize = 12.sp,
                            color = DakaSubText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                ChevronIcon(
                    modifier = Modifier.size(18.dp),
                    rotation = rotation,
                    color = DakaSubText
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 14.dp)
                ) {
                    HairlineDivider()
                    Spacer(Modifier.height(8.dp))
                    content()
                }
            }
        }
    }
}

@Composable
private fun KeepAliveStatusRow(
    label: String,
    ok: Boolean,
    okText: String,
    badText: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (ok) DakaSky else DakaFaint)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            fontSize = 13.5.sp,
            color = DakaText
        )
        Text(
            text = if (ok) okText else badText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (ok) DakaSkyDark else DakaSubText
        )
    }
}

@Composable
private fun KeepAliveActionButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(DakaFieldBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = DakaSkyDark,
            maxLines = 1
        )
    }
}

@Composable
private fun ThemeSegmented(
    mode: ThemeMode,
    onSelect: (ThemeMode) -> Unit
) {
    val choices = listOf(
        ThemeMode.SYSTEM to "跟随系统",
        ThemeMode.LIGHT to "浅色",
        ThemeMode.DARK to "深色"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DakaFieldBg)
            .padding(3.dp)
    ) {
        choices.forEach { (choiceMode, label) ->
            val selected = mode == choiceMode
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) DakaSkySoft else Color.Transparent)
                    .clickable { onSelect(choiceMode) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) DakaSkyDark else DakaSubText
                )
            }
        }
    }
}

@Composable
private fun FlatSwitchRow(
    title: String,
    checked: Boolean,
    enabled: Boolean = true,
    subtitle: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    val minimal = LocalMinimalMode.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) DakaText else DakaSubText
            )
            if (!minimal && !subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = DakaSubText,
                    lineHeight = 17.sp
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = DakaSky,
                uncheckedThumbColor = DakaFaint,
                uncheckedTrackColor = DakaFieldBg,
                uncheckedBorderColor = DakaLine
            )
        )
    }
}

@Composable
private fun TimeValueRow(
    label: String,
    value: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            fontSize = 13.sp,
            color = DakaSubText
        )
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick)
                .semantics { contentDescription = description }
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = value,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = DakaSkyDark
            )
        }
    }
}

@Composable
private fun DndRangeRow(
    start: String,
    end: String,
    onStartClick: () -> Unit,
    onEndClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 2.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "此时段内不发提醒",
            modifier = Modifier.weight(1f),
            fontSize = 13.sp,
            color = DakaSubText
        )
        TimeChip(text = start, description = "修改免打扰开始时间", onClick = onStartClick)
        Text(
            text = "–",
            modifier = Modifier.padding(horizontal = 4.dp),
            fontSize = 13.sp,
            color = DakaSubText
        )
        TimeChip(text = end, description = "修改免打扰结束时间", onClick = onEndClick)
    }
}

@Composable
private fun TimeChip(text: String, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(DakaFieldBg)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = DakaSkyDark
        )
    }
}

@Composable
private fun FlatActionRow(
    title: String,
    actionLabel: String,
    enabled: Boolean,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onAction)
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = DakaText
        )
        Text(
            text = actionLabel,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = if (enabled) DakaSkyDark else DakaFaint
        )
    }
}

@Composable
private fun HairlineDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(DakaLine)
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            modifier = Modifier.width(72.dp),
            fontSize = 12.5.sp,
            color = DakaSubText
        )
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = DakaText
        )
    }
}

private fun defaultBackupFileName(): String =
    BackupReminderRules.defaultExportFileName()

/** 设置页「数据」分组折叠摘要：上次备份 MM-dd，从未备份时显示「未备份」。 */
private fun formatBackupSummary(lastBackupAtMillis: Long?): String {
    if (lastBackupAtMillis == null || lastBackupAtMillis <= 0L) return "未备份"
    return runCatching {
        DateTimeFormatter.ofPattern("MM-dd")
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(lastBackupAtMillis))
    }.getOrDefault("未备份")
}

private fun formatBackupTime(raw: String?): String {
    if (raw.isNullOrBlank()) return "未知"
    return runCatching {
        val instant = Instant.parse(raw)
        DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm")
            .withZone(ZoneId.systemDefault())
            .format(instant)
    }.getOrDefault(raw)
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else {
                null
            }
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
}

private fun openTimePicker(
    context: Context,
    current: String,
    fallbackHour: Int,
    fallbackMinute: Int,
    onPicked: (String) -> Unit
) {
    val parsed = ReminderTime.parse(current)
    TimePickerDialog(
        context,
        { _, hour, minute -> onPicked(ReminderTime.format(hour, minute)) },
        parsed?.hour ?: fallbackHour,
        parsed?.minute ?: fallbackMinute,
        true
    ).show()
}

private fun ensureNotificationPermission(
    context: Context,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
    ) {
        onRequest()
    } else {
        onOpenSettings()
    }
}

private fun hasNotificationPermission(context: Context): Boolean {
    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }
    return true
}

private fun canScheduleExactAlarms(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val manager = context.getSystemService(AlarmManager::class.java) ?: return false
    return manager.canScheduleExactAlarms()
}

private fun openNotificationSettings(context: Context) {
    OemKeepAlive.openAppNotificationSettings(context)
}

private fun openExactAlarmSettings(context: Context) {
    OemKeepAlive.openExactAlarmSettings(context)
}