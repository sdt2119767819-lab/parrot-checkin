package com.example.dakadaka.ui.pomodoro

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.TaskIconCatalog
import com.example.dakadaka.pomodoro.POMODORO_PRESET_MINUTES
import com.example.dakadaka.pomodoro.PomodoroFinished
import com.example.dakadaka.pomodoro.PomodoroManager
import com.example.dakadaka.pomodoro.PomodoroNotifier
import com.example.dakadaka.pomodoro.PomodoroState
import com.example.dakadaka.system.OemKeepAlive
import com.example.dakadaka.ui.components.BackArrowIcon
import com.example.dakadaka.ui.components.ChevronIcon
import com.example.dakadaka.ui.components.DakaSurfaceCard
import com.example.dakadaka.ui.components.PomodoroIcon
import com.example.dakadaka.ui.components.TaskGlyph
import com.example.dakadaka.ui.components.RootTitleRowTopPadding
import com.example.dakadaka.ui.components.RootTitleStartPadding
import com.example.dakadaka.ui.components.LocalBottomDockInset
import com.example.dakadaka.ui.components.LocalMinimalMode
import com.example.dakadaka.ui.components.SummonTitle
import com.example.dakadaka.ui.components.rememberDakaHaptic
import com.example.dakadaka.ui.theme.DakaBg
import com.example.dakadaka.ui.theme.DakaCard
import com.example.dakadaka.ui.theme.DakaError
import com.example.dakadaka.ui.theme.DakaFaint
import com.example.dakadaka.ui.theme.DakaFieldBg
import com.example.dakadaka.ui.theme.DakaTomato
import com.example.dakadaka.ui.theme.DakaTomatoDark
import com.example.dakadaka.ui.theme.DakaTomatoSoft
import com.example.dakadaka.ui.theme.DakaTomatoTrack
import com.example.dakadaka.ui.theme.DakaLine
import com.example.dakadaka.ui.theme.DakaOnTomato
import com.example.dakadaka.ui.theme.DakaSubText
import com.example.dakadaka.ui.theme.DakaText
import com.example.dakadaka.ui.theme.habitColorAt

/** 番茄钟页面：无会话时选择任务并设置时长开始专注，进行中显示圆环倒计时与控制按钮。 */
@Composable
fun PomodoroScreen(
    task: HabitTask?,
    pomodoro: PomodoroState?,
    activeTasks: List<HabitTask>,
    onBack: () -> Unit,
    onSelectTask: (HabitTask) -> Unit,
    onOpenTask: (String) -> Unit,
    onStart: (HabitTask, Int) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onAbandon: () -> Unit,
    oemKeepAliveConfirmed: Boolean = false,
    onOemKeepAliveConfirmedChange: (Boolean) -> Unit = {},
    showBack: Boolean = true,
    onSummonDock: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = rememberDakaHaptic()
    val minimal = LocalMinimalMode.current
    val dockInset = LocalBottomDockInset.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasDndAccess by remember { mutableStateOf(PomodoroManager.canChangeDnd(context)) }
    var selectedMinutes by remember { mutableIntStateOf(PomodoroManager.preferredMinutes(context)) }
    var showCustomMinutes by remember { mutableStateOf(false) }
    var customMinutesText by remember { mutableStateOf("") }
    var customMinutesError by remember { mutableStateOf(false) }
    var showDndPrompt by remember { mutableStateOf(false) }
    var showAbandonConfirm by remember { mutableStateOf(false) }
    var waitingNotificationPermission by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf<PomodoroFinished?>(null) }
    // v0.9.3：准备态轻提示所需的系统适配状态
    var batteryUnrestricted by remember { mutableStateOf(OemKeepAlive.isIgnoringBatteryOptimizations(context)) }
    var notificationAllowed by remember { mutableStateOf(OemKeepAlive.isNotificationAllowed(context)) }
    var exactAlarmAllowed by remember { mutableStateOf(OemKeepAlive.isExactAlarmAllowed(context)) }
    var showKeepAliveGuide by remember { mutableStateOf(false) }
    // v0.9.5：国产 ROM 后台高耗电 / 自启动需要用户手动确认，未确认时继续保持轻量适配入口
    val brand = remember { OemKeepAlive.currentBrand() }
    val brandProfile = remember(brand) { OemKeepAlive.guideFor(brand) }
    val needsOemConfirm = OemKeepAlive.requiresOemManualConfirm(brand)
    val oemPending = needsOemConfirm && !oemKeepAliveConfirmed
    val keepAliveTipNeeded = !batteryUnrestricted || !notificationAllowed ||
        !exactAlarmAllowed || oemPending

    fun openDndSettings() {
        val intent = Intent(AndroidSettings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    val startTimerNow: () -> Unit = {
        val target = task
        if (target != null) onStart(target, selectedMinutes)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        if (waitingNotificationPermission) {
            waitingNotificationPermission = false
            startTimerNow()
        }
    }

    val beginStart: () -> Unit = {
        val needsNotification = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsNotification) {
            waitingNotificationPermission = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startTimerNow()
        }
    }

    val requestStart: () -> Unit = {
        haptic.tick()
        if (!PomodoroManager.canChangeDnd(context)) {
            hasDndAccess = false
            showDndPrompt = true
        } else {
            hasDndAccess = true
            beginStart()
        }
    }

    // 从系统免打扰授权页返回时刷新权限；如果会话仍在且已授权，自动补开免打扰
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasDndAccess = PomodoroManager.canChangeDnd(context)
                batteryUnrestricted = OemKeepAlive.isIgnoringBatteryOptimizations(context)
                notificationAllowed = OemKeepAlive.isNotificationAllowed(context)
                exactAlarmAllowed = OemKeepAlive.isExactAlarmAllowed(context)
                PomodoroManager.tryApplyDndIfGranted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 正在看这个页面时计时自然结束：显示「专注完成」面板（离开页面则由完成通知提醒）
    LaunchedEffect(Unit) {
        PomodoroManager.finishedEvents.collect { finished ->
            completed = finished
        }
    }

    LaunchedEffect(pomodoro != null) {
        if (pomodoro != null) completed = null
    }

    if (showDndPrompt) {
        AlertDialog(
            onDismissRequest = {
                showDndPrompt = false
                beginStart()
            },
            shape = RoundedCornerShape(20.dp),
            containerColor = DakaCard,
            title = {
                Text(
                    text = "开启免打扰？",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
            },
            text = {
                Text(
                    text = "番茄钟开始时会自动打开系统免打扰，减少专注时的通知打扰，结束或放弃后恢复。\n\n还没有授予免打扰权限：不会影响计时，你仍然可以正常开始专注。",
                    fontSize = 14.sp,
                    color = DakaSubText,
                    lineHeight = 21.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDndPrompt = false
                        beginStart()
                        openDndSettings()
                    }
                ) {
                    Text("去开启", color = DakaTomatoDark, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDndPrompt = false
                        beginStart()
                    }
                ) {
                    Text("暂不开启", color = DakaSubText)
                }
            }
        )
    }

    if (showAbandonConfirm) {
        AlertDialog(
            onDismissRequest = { showAbandonConfirm = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = DakaCard,
            title = {
                Text(
                    text = "结束本次专注？",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
            },
            text = {
                Text(
                    text = "当前计时进度不会保存，系统免打扰会恢复为专注前的状态。",
                    fontSize = 14.sp,
                    color = DakaSubText,
                    lineHeight = 21.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAbandonConfirm = false
                        haptic.confirm()
                        onAbandon()
                        onBack()
                    }
                ) {
                    Text("结束", color = DakaError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAbandonConfirm = false }) {
                    Text("继续专注", color = DakaSubText)
                }
            }
        )
    }

    if (showCustomMinutes) {
        AlertDialog(
            onDismissRequest = { showCustomMinutes = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = DakaCard,
            title = {
                Text(
                    text = "自定义专注时长",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
            },
            text = {
                Column {
                    Text(
                        text = "输入 ${PomodoroManager.MIN_MINUTES}～${PomodoroManager.MAX_MINUTES} 分钟",
                        fontSize = 13.sp,
                        color = DakaSubText
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customMinutesText,
                        onValueChange = { input ->
                            customMinutesText = input.filter { it.isDigit() }.take(3)
                            customMinutesError = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("例如 35", color = DakaFaint, fontSize = 14.sp) },
                        singleLine = true,
                        isError = customMinutesError,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DakaTomato,
                            unfocusedBorderColor = DakaLine,
                            cursorColor = DakaTomato,
                            focusedContainerColor = DakaCard,
                            unfocusedContainerColor = DakaCard,
                            errorBorderColor = DakaError,
                            errorCursorColor = DakaError
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        supportingText = if (customMinutesError) {
                            {
                                Text(
                                    text = "请输入 ${PomodoroManager.MIN_MINUTES}～${PomodoroManager.MAX_MINUTES} 之间的分钟数",
                                    color = DakaError,
                                    fontSize = 12.sp
                                )
                            }
                        } else {
                            null
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val minutes = customMinutesText.toIntOrNull()
                        if (minutes != null && minutes in PomodoroManager.MIN_MINUTES..PomodoroManager.MAX_MINUTES) {
                            selectedMinutes = minutes
                            PomodoroManager.setPreferredMinutes(context, minutes)
                            showCustomMinutes = false
                            haptic.confirm()
                        } else {
                            customMinutesError = true
                            haptic.reject()
                        }
                    }
                ) {
                    Text("确定", color = DakaTomatoDark, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomMinutes = false }) {
                    Text("取消", color = DakaSubText)
                }
            }
        )
    }

    if (showKeepAliveGuide) {
        AlertDialog(
            onDismissRequest = { showKeepAliveGuide = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = DakaCard,
            title = {
                Text(
                    text = "后台保活向导",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DakaText
                )
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = "当前系统：${brandProfile.systemName}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaText
                    )
                    Spacer(Modifier.height(8.dp))
                    KeepAliveGuideStatusRow("电池无限制", batteryUnrestricted, "已允许", "未设置")
                    KeepAliveGuideStatusRow("通知权限", notificationAllowed, "已开启", "未开启")
                    KeepAliveGuideStatusRow("精确闹钟", exactAlarmAllowed, "已允许", "受限")
                    KeepAliveGuideStatusRow("免打扰权限", hasDndAccess, "已授权", "未授权")
                    if (needsOemConfirm) {
                        KeepAliveGuideStatusRow(
                            "后台高耗电与自启动",
                            oemKeepAliveConfirmed,
                            "已确认",
                            "待确认"
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PomodoroGuideButton("电池无限制") {
                            haptic.tick()
                            OemKeepAlive.openBatteryOptimization(context)
                        }
                        PomodoroGuideButton("后台高耗电") {
                            haptic.tick()
                            OemKeepAlive.openOemBackgroundPowerSettings(context)
                        }
                        PomodoroGuideButton("自启动") {
                            haptic.tick()
                            OemKeepAlive.openAutoStartSettings(context)
                        }
                        PomodoroGuideButton("应用详情") {
                            haptic.tick()
                            OemKeepAlive.openAppDetails(context)
                        }
                        PomodoroGuideButton("通知与横幅") {
                            haptic.tick()
                            OemKeepAlive.openAppNotificationSettings(context)
                        }
                        PomodoroGuideButton("精确闹钟") {
                            haptic.tick()
                            OemKeepAlive.openExactAlarmSettings(context)
                        }
                    }
                    if (needsOemConfirm) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "已完成后台高耗电与自启动配置",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = DakaText
                                )
                                Text(
                                    text = "手动确认后才视为真正就绪",
                                    fontSize = 12.sp,
                                    color = DakaSubText
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = oemKeepAliveConfirmed,
                                onCheckedChange = { confirmed ->
                                    haptic.tick()
                                    onOemKeepAliveConfirmedChange(confirmed)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = DakaTomato,
                                    uncheckedThumbColor = DakaFaint,
                                    uncheckedTrackColor = DakaLine,
                                    uncheckedBorderColor = DakaLine
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "本机建议步骤",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaSubText
                    )
                    Spacer(Modifier.height(6.dp))
                    brandProfile.steps.forEachIndexed { index, step ->
                        Row(
                            modifier = Modifier.padding(bottom = 5.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "${index + 1}.",
                                fontSize = 12.5.sp,
                                color = DakaTomatoDark,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.width(6.dp))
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
            },
            confirmButton = {
                TextButton(onClick = { showKeepAliveGuide = false }) {
                    Text("知道了", color = DakaTomatoDark, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = DakaBg,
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
                    // 番茄钟计时中点击标题仍需给出沉浸提示（v0.9.1 规格），
                    // 因此保留可点击的 SummonTitle，仅缩到与返回页标题一致的 18sp 并去掉额外上下留白。
                    SummonTitle(
                        text = "番茄钟",
                        onClick = onSummonDock,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        contentPadding = PaddingValues(vertical = 0.dp)
                    )
                } else {
                    SummonTitle(
                        text = "番茄钟",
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
                .padding(top = 10.dp, bottom = 40.dp + dockInset),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when {
                completed != null && pomodoro == null -> {
                    val finished = completed
                    if (finished != null) {
                        Spacer(Modifier.height(38.dp))
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(CircleShape)
                                .background(DakaTomatoSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            PomodoroIcon(
                                modifier = Modifier.size(44.dp),
                                color = DakaTomato,
                                strokeWidth = 2.2.dp
                            )
                        }
                        Spacer(Modifier.height(22.dp))
                        Text(
                            text = "专注完成",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = DakaText
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "「${TaskIconCatalog.formatTaskTitle(finished.taskEmoji, finished.taskName)}」专注 ${finished.minutes} 分钟",
                            fontSize = 14.sp,
                            color = DakaSubText
                        )
                        if (!minimal) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "免打扰已恢复 · 没有自动帮你打卡",
                                fontSize = 12.5.sp,
                                color = DakaSubText
                            )
                        }
                        Spacer(Modifier.height(30.dp))
                        Button(
                            onClick = {
                                haptic.confirm()
                                completed = null
                                onOpenTask(finished.taskId)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DakaTomato,
                                contentColor = DakaOnTomato
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                        ) {
                            Text(text = "去打卡", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(10.dp))
                        TextButton(
                            onClick = {
                                completed = null
                                onBack()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(text = "返回", fontSize = 14.sp, color = DakaSubText)
                        }
                    }
                }

                pomodoro != null -> {
                    val session = pomodoro
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(DakaTomatoSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            TaskGlyph(icon = session.taskEmoji, tint = DakaTomatoDark, size = 18.dp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = session.taskName,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DakaText
                        )
                    }
                    Spacer(Modifier.height(28.dp))
                    TimerRing(
                        remainingSeconds = session.remainingSeconds,
                        totalSeconds = session.totalSeconds,
                        running = session.running
                    )
                    Spacer(Modifier.height(24.dp))

                    if (!minimal) {
                        if (!hasDndAccess) {
                            Surface(
                                onClick = {
                                    haptic.tick()
                                    openDndSettings()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = DakaFieldBg
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "免打扰未开启 · 专注时通知可能打扰",
                                        modifier = Modifier.weight(1f),
                                        fontSize = 12.5.sp,
                                        color = DakaSubText
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "去开启",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = DakaTomatoDark
                                    )
                                }
                            }
                        } else if (session.dndApplied) {
                            Text(
                                text = "已开启系统免打扰，结束或放弃后恢复",
                                fontSize = 12.sp,
                                color = DakaSubText
                            )
                        }
                    }

                    Spacer(Modifier.height(28.dp))
                    Button(
                        onClick = {
                            haptic.confirm()
                            if (session.running) onPause() else onResume()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DakaTomato,
                            contentColor = DakaOnTomato
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = if (session.running) "暂停" else "继续专注",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            haptic.tick()
                            showAbandonConfirm = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "结束本次专注",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = DakaError
                        )
                    }
                }

                task != null -> {
                    val palette = habitColorAt(task.colorIndex)
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.soft),
                        contentAlignment = Alignment.Center
                    ) {
                        TaskGlyph(icon = task.emoji, tint = palette.accent, size = 28.dp)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = task.name,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = DakaText
                    )
                    if (!minimal) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "选一个专注时长，开始番茄钟",
                            fontSize = 13.sp,
                            color = DakaSubText
                        )
                    }
                    Spacer(Modifier.height(26.dp))

                    // 准备态与计时态共用同一个带 60 枚极细刻度点的表盘圆环：
                    // 准备态圆环以主色完整显示，中心预览当前选定时长（mm:ss）
                    TimerRing(
                        remainingSeconds = selectedMinutes * 60,
                        totalSeconds = selectedMinutes * 60,
                        running = false,
                        preparing = true
                    )
                    Spacer(Modifier.height(24.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        POMODORO_PRESET_MINUTES.forEach { minutes ->
                            PomodoroOptionChip(
                                label = "$minutes 分钟",
                                selected = selectedMinutes == minutes,
                                onClick = {
                                    selectedMinutes = minutes
                                    PomodoroManager.setPreferredMinutes(context, minutes)
                                    haptic.tick()
                                }
                            )
                        }
                        val isCustom = selectedMinutes !in POMODORO_PRESET_MINUTES
                        PomodoroOptionChip(
                            label = if (isCustom) "自定义 · $selectedMinutes 分钟" else "自定义",
                            selected = isCustom,
                            onClick = {
                                haptic.tick()
                                customMinutesText = selectedMinutes.toString()
                                customMinutesError = false
                                showCustomMinutes = true
                            }
                        )
                    }

                    Spacer(Modifier.height(28.dp))
                    Button(
                        onClick = requestStart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DakaTomato,
                            contentColor = DakaOnTomato
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "开始专注",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (!minimal) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "开始时会自动开启系统免打扰，结束或放弃后恢复；未授权免打扰也能正常计时",
                            fontSize = 12.sp,
                            color = DakaSubText,
                            lineHeight = 18.sp
                        )
                        // v0.9.3：仅在电池 / 通知 / 精确闹钟任一未就绪，或国产 ROM 后台高耗电尚未手动确认时显示轻提示
                        if (keepAliveTipNeeded) {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                onClick = {
                                    haptic.tick()
                                    showKeepAliveGuide = true
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = DakaFieldBg
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (oemPending) "后台高耗电未确认，切出应用可能被冻结 · 去设置" else "切出应用计时可能被系统限制 · 去适配",
                                        modifier = Modifier.weight(1f),
                                        fontSize = 12.5.sp,
                                        color = DakaTomatoDark,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    PomodoroTaskPicker(
                        activeTasks = activeTasks,
                        onSelectTask = { item ->
                            haptic.tick()
                            onSelectTask(item)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PomodoroTaskPicker(
    activeTasks: List<HabitTask>,
    onSelectTask: (HabitTask) -> Unit
) {
    Spacer(Modifier.height(12.dp))
    Text(
        text = "选择要专注的任务",
        modifier = Modifier.fillMaxWidth(),
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = DakaText
    )
    if (!LocalMinimalMode.current) {
        Spacer(Modifier.height(6.dp))
        Text(
            text = "每个任务都可以开始番茄钟",
            modifier = Modifier.fillMaxWidth(),
            fontSize = 13.sp,
            color = DakaSubText
        )
    }
    Spacer(Modifier.height(20.dp))

    if (activeTasks.isEmpty()) {
        Spacer(Modifier.height(24.dp))
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(DakaTomatoSoft),
            contentAlignment = Alignment.Center
        ) {
            PomodoroIcon(
                modifier = Modifier.size(34.dp),
                color = DakaTomato,
                strokeWidth = 2.dp
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "还没有可专注的任务",
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = DakaText
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "先在首页新建一个任务，再回来开始番茄钟",
            modifier = Modifier.fillMaxWidth(),
            fontSize = 13.sp,
            color = DakaSubText,
            textAlign = TextAlign.Center
        )
    } else {
        activeTasks.forEach { item ->
            val palette = habitColorAt(item.colorIndex)
            // v0.9.0：任务选择卡统一改用 DakaSurfaceCard（0.7dp 极细边框，与其它页面一致）
            DakaSurfaceCard(
                onClick = { onSelectTask(item) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.soft),
                        contentAlignment = Alignment.Center
                    ) {
                        TaskGlyph(icon = item.emoji, tint = palette.accent, size = 19.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = item.name,
                        modifier = Modifier.weight(1f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = DakaText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                    ChevronIcon(
                        pointLeft = false,
                        modifier = Modifier.size(16.dp),
                        color = DakaSubText,
                        strokeWidth = 1.8.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun TimerRing(
    remainingSeconds: Int,
    totalSeconds: Int,
    running: Boolean,
    preparing: Boolean = false
) {
    val targetProgress = if (preparing) 1f else if (totalSeconds <= 0) 0f else {
        (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    }
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 280),
        label = "pomodoro_progress"
    )
    val trackColor = DakaTomatoTrack
    // 准备态 / 计时进行中用饱和番茄红；暂停时仍保持番茄色系，只降低饱和度
    val progressColor = if (preparing || running) DakaTomato else DakaTomato.copy(alpha = 0.52f)
    val tickColor = if (preparing || running) DakaTomato.copy(alpha = 0.38f) else DakaTomato.copy(alpha = 0.24f)
    val endDotColor = DakaTomato

    Box(
        modifier = Modifier.size(236.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 12.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)

            // 60 枚极细圆周刻度点：像钟表刻度一样安静地围绕表盘
            val center = Offset(size.width / 2f, size.height / 2f)
            val tickRadius = size.minDimension / 2f - strokeWidth - 9.dp.toPx()
            val tickDot = 1.1.dp.toPx()
            for (i in 0 until 60) {
                val angle = Math.toRadians((i * 6 - 90).toDouble())
                val x = center.x + (tickRadius * kotlin.math.cos(angle)).toFloat()
                val y = center.y + (tickRadius * kotlin.math.sin(angle)).toFloat()
                drawCircle(
                    color = tickColor,
                    radius = if (i % 5 == 0) tickDot * 1.25f else tickDot,
                    center = Offset(x, y)
                )
            }

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            if (progress > 0f) {
                drawArc(
                    color = progressColor,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                // 计时态：弧线末端点缀一颗圆点，跟随进度缓慢移动
                if (!preparing && progress < 0.999f) {
                    val endAngle = Math.toRadians((-90f + 360f * progress).toDouble())
                    val endRadius = size.minDimension / 2f - strokeWidth / 2f
                    drawCircle(
                        color = endDotColor,
                        radius = 4.dp.toPx(),
                        center = Offset(
                            center.x + (endRadius * kotlin.math.cos(endAngle)).toFloat(),
                            center.y + (endRadius * kotlin.math.sin(endAngle)).toFloat()
                        )
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = PomodoroNotifier.formatTime(remainingSeconds),
                fontSize = 46.sp,
                fontWeight = FontWeight.Bold,
                color = DakaText,
                style = androidx.compose.ui.text.TextStyle(
                    fontFeatureSettings = "tnum"
                )
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = when {
                    preparing -> "准备专注"
                    running -> "专注中"
                    else -> "已暂停"
                },
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = DakaTomatoDark
            )
        }
    }
}

/** 后台保活向导里的状态行（番茄钟红色系，克制简洁）。 */
@Composable
private fun KeepAliveGuideStatusRow(
    label: String,
    ok: Boolean,
    okText: String,
    badText: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (ok) DakaTomato else DakaLine)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            fontSize = 13.sp,
            color = DakaText
        )
        Text(
            text = if (ok) okText else badText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (ok) DakaTomatoDark else DakaSubText
        )
    }
}

@Composable
private fun PomodoroGuideButton(
    text: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(DakaFieldBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = DakaTomatoDark
        )
    }
}

@Composable
private fun PomodoroOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) DakaTomatoSoft else DakaCard,
        border = if (selected) {
            androidx.compose.foundation.BorderStroke(1.2.dp, DakaTomato)
        } else {
            androidx.compose.foundation.BorderStroke(1.dp, DakaLine)
        }
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) DakaTomatoDark else DakaText
            )
        }
    }
}