package com.example.dakadaka

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.dakadaka.data.backup.BackupReminderRules
import com.example.dakadaka.data.settings.AppSettings
import com.example.dakadaka.data.settings.ThemeMode
import com.example.dakadaka.pomodoro.PomodoroManager
import com.example.dakadaka.pomodoro.PomodoroNotifier
import com.example.dakadaka.system.OemKeepAlive
import com.example.dakadaka.system.PermissionOnboardingRules
import com.example.dakadaka.ui.DakaViewModel
import com.example.dakadaka.ui.DockSummonRules
import com.example.dakadaka.ui.DockSummonTapOutcome
import com.example.dakadaka.ui.DockSummonTapState
import com.example.dakadaka.ui.NavigationDockRules
import com.example.dakadaka.ui.components.CountdownIcon
import com.example.dakadaka.ui.components.LocalBottomDockInset
import com.example.dakadaka.ui.components.LocalDakaHapticsEnabled
import com.example.dakadaka.ui.components.LocalMinimalMode
import com.example.dakadaka.ui.components.PermissionOnboardingDialog
import com.example.dakadaka.ui.components.PomodoroIcon
import com.example.dakadaka.ui.components.ScheduleTabIcon
import com.example.dakadaka.ui.components.SettingsIcon
import com.example.dakadaka.ui.components.StatsTabIcon
import com.example.dakadaka.ui.components.TodayTabIcon
import com.example.dakadaka.ui.components.rememberDakaHaptic
import kotlinx.coroutines.delay
import com.example.dakadaka.ui.countdown.CountdownScreen
import com.example.dakadaka.ui.detail.TaskDetailScreen
import com.example.dakadaka.ui.home.HomeScreen
import com.example.dakadaka.ui.pomodoro.PomodoroScreen
import com.example.dakadaka.ui.schedule.ScheduleScreen
import com.example.dakadaka.ui.settings.PausedTasksScreen
import com.example.dakadaka.ui.settings.TrashScreen
import com.example.dakadaka.ui.settings.SettingsScreen
import com.example.dakadaka.ui.stats.StatsScreen
import com.example.dakadaka.ui.theme.DakaAmberDark
import com.example.dakadaka.ui.theme.DakaAmberSoft
import com.example.dakadaka.ui.theme.DakaBg
import com.example.dakadaka.ui.theme.DakaBlueDark
import com.example.dakadaka.ui.theme.DakaBlueSoft
import com.example.dakadaka.ui.theme.DakaCard
import com.example.dakadaka.ui.theme.DakaGreenDark
import com.example.dakadaka.ui.theme.DakaGreenSoft
import com.example.dakadaka.ui.theme.DakaLine
import com.example.dakadaka.ui.theme.DakaPurpleDark
import com.example.dakadaka.ui.theme.DakaPurpleSoft
import com.example.dakadaka.ui.theme.DakaSkyDark
import com.example.dakadaka.ui.theme.DakaSkySoft
import com.example.dakadaka.ui.theme.DakaSubText
import com.example.dakadaka.ui.theme.DakaText
import com.example.dakadaka.ui.theme.DakaTheme
import com.example.dakadaka.ui.theme.DakaTomatoDark
import com.example.dakadaka.ui.theme.DakaTomatoSoft

class MainActivity : ComponentActivity() {

    /** 桌面快捷方式「新建任务」：Activity 已存在时由 onNewIntent 置为 true。 */
    private val newTaskRequest = mutableStateOf(false)

    /** 完成通知「去打卡」/ 月度格子小组件：打开对应任务详情页。 */
    private val openTaskRequest = mutableStateOf<String?>(null)

    /** 点击番茄钟常驻通知：打开番茄钟页面。 */
    private val openPomodoroRequest = mutableStateOf<String?>(null)

    /** 点击倒数日桌面小组件：直接切到「倒数日」一级页。 */
    private val openCountdownsRequest = mutableStateOf(false)

    /** 点击日程到点通知：直接切到「日程」一级 Tab。 */
    private val openScheduleRequest = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        enableEdgeToEdge()
        setContent {
            val app = LocalContext.current.applicationContext as DakaApplication
            val settings by app.settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )
            val viewModel: DakaViewModel = viewModel(factory = DakaViewModel.factory(app))

            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }

            val requestNewTask by newTaskRequest
            val requestOpenTask by openTaskRequest
            val requestOpenPomodoro by openPomodoroRequest
            val requestOpenCountdowns by openCountdownsRequest
            val requestOpenSchedule by openScheduleRequest
            DakaTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(
                    LocalDakaHapticsEnabled provides settings.hapticEnabled,
                    LocalMinimalMode provides settings.minimalMode
                ) {
                    DakaApp(
                        viewModel = viewModel,
                        requestNewTask = requestNewTask,
                        onNewTaskRequestHandled = { newTaskRequest.value = false },
                        requestOpenTask = requestOpenTask,
                        onOpenTaskRequestHandled = { openTaskRequest.value = null },
                        requestOpenPomodoro = requestOpenPomodoro,
                        onOpenPomodoroRequestHandled = { openPomodoroRequest.value = null },
                        requestOpenCountdowns = requestOpenCountdowns,
                        onOpenCountdownsRequestHandled = { openCountdownsRequest.value = false },
                        requestOpenSchedule = requestOpenSchedule,
                        onOpenScheduleRequestHandled = { openScheduleRequest.value = false }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        PomodoroManager.onHostResume(this)
    }

    override fun onPause() {
        // v0.9.3：退到后台停止番茄钟 UI 刷新协程，计时由闹钟与原生倒计时通知负责
        PomodoroManager.onHostPause()
        super.onPause()
    }

    private fun handleIntent(intent: Intent?) {
        val safeIntent = intent ?: return
        if (safeIntent.action == ACTION_NEW_TASK) newTaskRequest.value = true
        if (safeIntent.getBooleanExtra(EXTRA_OPEN_COUNTDOWNS, false)) {
            openCountdownsRequest.value = true
        }
        if (safeIntent.getBooleanExtra(EXTRA_OPEN_SCHEDULE, false)) {
            openScheduleRequest.value = true
        }
        safeIntent.getStringExtra(PomodoroNotifier.EXTRA_OPEN_TASK)?.takeIf { it.isNotBlank() }?.let { taskId ->
            openTaskRequest.value = taskId
            PomodoroNotifier.cancelFinished(this)
        }
        safeIntent.getStringExtra(PomodoroNotifier.EXTRA_OPEN_POMODORO)?.takeIf { it.isNotBlank() }?.let { taskId ->
            openPomodoroRequest.value = taskId
        }
        safeIntent.removeExtra(PomodoroNotifier.EXTRA_OPEN_TASK)
        safeIntent.removeExtra(PomodoroNotifier.EXTRA_OPEN_POMODORO)
        safeIntent.removeExtra(EXTRA_OPEN_COUNTDOWNS)
        safeIntent.removeExtra(EXTRA_OPEN_SCHEDULE)
    }

    companion object {
        const val ACTION_NEW_TASK = "com.example.dakadaka.action.NEW_TASK"
        const val EXTRA_OPEN_TASK = PomodoroNotifier.EXTRA_OPEN_TASK
        const val EXTRA_OPEN_COUNTDOWNS = "open_countdowns"
        const val EXTRA_OPEN_SCHEDULE = "open_schedule"
    }
}

/** 轻量页面路由：一个页面入栈，系统返回逐级出栈。 */
sealed interface Screen {
    data object Home : Screen
    data object Schedule : Screen
    data class TaskDetail(val taskId: String) : Screen
    data class Pomodoro(val taskId: String?) : Screen
    data object Countdowns : Screen
    data object Stats : Screen
    data object Settings : Screen
    data object PausedTasks : Screen
    data object Trash : Screen
}

private fun encodeScreen(screen: Screen): String = when (screen) {
    Screen.Home -> "home"
    Screen.Schedule -> "schedule"
    is Screen.TaskDetail -> "detail:${Uri.encode(screen.taskId)}"
    is Screen.Pomodoro -> "pomodoro:${screen.taskId?.let { Uri.encode(it) }.orEmpty()}"
    Screen.Countdowns -> "countdowns"
    Screen.Stats -> "stats"
    Screen.Settings -> "settings"
    Screen.PausedTasks -> "paused"
    Screen.Trash -> "trash"
}

private fun decodeScreen(raw: String): Screen? = when {
    raw == "home" -> Screen.Home
    raw == "schedule" -> Screen.Schedule
    raw.startsWith("detail:") -> Screen.TaskDetail(Uri.decode(raw.removePrefix("detail:")))
    raw.startsWith("pomodoro:") -> {
        val encoded = raw.removePrefix("pomodoro:")
        Screen.Pomodoro(encoded.takeIf { it.isNotEmpty() }?.let { Uri.decode(it) })
    }
    raw == "countdowns" -> Screen.Countdowns
    raw == "stats" -> Screen.Stats
    raw == "settings" -> Screen.Settings
    raw == "paused" -> Screen.PausedTasks
    raw == "trash" -> Screen.Trash
    else -> null
}

/** 用字符串列表保存路由栈，不引入额外序列化依赖。 */
private val ScreenStackSaver: Saver<List<Screen>, Any> = listSaver(
    save = { stack -> stack.map(::encodeScreen) },
    restore = { saved ->
        saved.mapNotNull(::decodeScreen).ifEmpty { listOf(Screen.Home) }
    }
)

@Composable
private fun DakaApp(
    viewModel: DakaViewModel,
    requestNewTask: Boolean,
    onNewTaskRequestHandled: () -> Unit,
    requestOpenTask: String?,
    onOpenTaskRequestHandled: () -> Unit,
    requestOpenPomodoro: String?,
    onOpenPomodoroRequestHandled: () -> Unit,
    requestOpenCountdowns: Boolean,
    onOpenCountdownsRequestHandled: () -> Unit,
    requestOpenSchedule: Boolean,
    onOpenScheduleRequestHandled: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val backupState by viewModel.backupState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val summonHintPrefs = remember(context) {
        context.getSharedPreferences("daka_ui_hints", Context.MODE_PRIVATE)
    }
    // v0.9.0：首次轻引导是否已经展示 / 用户已掌握召唤手势
    var summonGuideShown by remember {
        mutableStateOf(summonHintPrefs.getBoolean(DockSummonRules.SUMMON_HINT_SHOWN_KEY, false))
    }
    // v0.9.7：底部导航默认常驻显示；仅当用户开启「隐藏底部导航栏」时才隐藏，可三连击标题临时打开（番茄钟沉浸仍自动隐藏）
    val dockAlwaysVisible = !state.settings.hideBottomDock

    var backStack by rememberSaveable(stateSaver = ScreenStackSaver) {
        mutableStateOf(listOf<Screen>(Screen.Home))
    }
    // v0.9.1：彻底去掉中间圆钮与两段展开，底部导航只有两种状态：完全隐藏 ↔ 6-Tab 胶囊直接显示。
    // 左上角标题连点 3 下（1.5 秒窗口）直接弹出；非「常驻」时 10 秒无操作收回、切 Tab 后停留 5 秒收回。
    var dockSummoned by rememberSaveable { mutableStateOf(false) }
    // 用于转场方向判断：组合时保留上一次的返回栈深度，SideEffect 在组合结束后再更新
    var stackDepthBefore by remember { mutableIntStateOf(backStack.size) }
    // 是否刚通过导航切换过一级页面：true 时自动收回延迟为 5 秒，其余阶段为 10 秒
    var dockAfterTabSwitch by remember { mutableStateOf(false) }
    var summonTapState by remember { mutableStateOf(DockSummonTapState()) }
    // 任意触摸 / 导航操作都会刷新此计数，用于重置自动收回计时
    var dockTouchTick by remember { mutableIntStateOf(0) }
    var hintText by remember { mutableStateOf<String?>(null) }
    var lastHintText by remember { mutableStateOf("") }
    var hintDurationMs by remember { mutableLongStateOf(DockSummonRules.HINT_VISIBLE_MS) }
    var hintTick by remember { mutableIntStateOf(0) }
    val dockHaptic = rememberDakaHaptic()

    // v0.9.5：把 DataStore 的「实时跳秒」设置同步到同步缓存，供后台冷启动的 Service 无阻塞读取；
    // 若番茄钟正在运行则手动刷新一次常驻通知，保证启动后立即与设置一致。
    // v0.9.6：冷启动设置尚未加载时不得先把默认值 true 写入镜像，避免覆盖用户已关闭的偏好。
    LaunchedEffect(state.isLoading, state.settings.pomodoroLiveChronometer, state.pomodoro?.running) {
        if (state.isLoading) return@LaunchedEffect
        PomodoroNotifier.syncLiveChronometer(context, state.settings.pomodoroLiveChronometer)
        if (state.pomodoro?.running == true) {
            PomodoroManager.refreshOngoingNotification(context)
        }
    }

    fun showHint(text: String, durationMs: Long = DockSummonRules.HINT_VISIBLE_MS) {
        lastHintText = text
        hintText = text
        hintDurationMs = durationMs
        hintTick += 1
    }

    /** 用户成功召唤过一次鹦鹉后永久标记已掌握，新手引导不再出现。 */
    fun markSummonGuideLearned() {
        if (summonGuideShown) return
        summonGuideShown = true
        summonHintPrefs.edit { putBoolean(DockSummonRules.SUMMON_HINT_SHOWN_KEY, true) }
    }

    fun push(screen: Screen) {
        if (backStack.lastOrNull() == screen) return
        backStack = backStack + screen
    }

    /** 出栈；若已在单层非首页栈（如外部 Intent 恢复的二级页），兜底回到首页，保证返回键永远有效。 */
    fun handleBack() {
        backStack = NavigationDockRules.resolveBackStackAfterBack(backStack)
    }

    fun pop() {
        handleBack()
    }

    
    /**
     * 一级 Tab 切换：直接替换整个路由栈的根页面。
     * v0.9.1：胶囊已显示时切换页面后不立刻消失——常驻模式继续常驻；非「常驻」模式停留 5 秒后收回。
     * 如果导航本来就没打开（dockSummoned = false），切换页面不会凭空把它打开。
     */
    fun selectTab(tab: Screen) {
        if (backStack.size != 1 || backStack.firstOrNull() != tab) {
            backStack = listOf(tab)
        }
        summonTapState = DockSummonTapState()
        if (dockAlwaysVisible) {
            // 常驻模式：胶囊始终在场，不进入自动收回倒计时
            dockAfterTabSwitch = false
            dockTouchTick += 1
        } else if (dockSummoned) {
            dockAfterTabSwitch = true
            dockTouchTick += 1
        }
    }

    // 快捷方式「新建任务」：先回到首页，再由 HomeScreen 打开新建面板
    LaunchedEffect(requestNewTask) {
        if (requestNewTask) backStack = listOf(Screen.Home)
    }

    // 完成通知「去打卡」/ 月度格子小组件：首页之上打开对应任务详情页
    LaunchedEffect(requestOpenTask) {
        val taskId = requestOpenTask
        if (taskId != null) {
            backStack = listOf(Screen.Home, Screen.TaskDetail(taskId))
            onOpenTaskRequestHandled()
        }
    }

    // 番茄钟常驻通知：首页之上打开番茄钟页面
    LaunchedEffect(requestOpenPomodoro) {
        val taskId = requestOpenPomodoro
        if (taskId != null) {
            backStack = listOf(Screen.Home, Screen.Pomodoro(taskId))
            onOpenPomodoroRequestHandled()
        }
    }

    // 倒数日小组件：直接切到「倒数日」一级 Tab
    LaunchedEffect(requestOpenCountdowns) {
        if (requestOpenCountdowns) {
            backStack = listOf(Screen.Countdowns)
            onOpenCountdownsRequestHandled()
        }
    }

    // v0.9.1 日程到点通知：直接切到「日程」一级 Tab
    LaunchedEffect(requestOpenSchedule) {
        if (requestOpenSchedule) {
            backStack = listOf(Screen.Schedule)
            onOpenScheduleRequestHandled()
        }
    }

    // 数据加载完成后：清理路由栈里已不存在的 TaskDetail，避免停留在空页面
    LaunchedEffect(state.isLoading, state.tasks, backStack) {
        if (!state.isLoading) {
            val existingIds = state.tasks.mapTo(HashSet()) { it.id }
            val cleaned = backStack.filter { screen ->
                screen !is Screen.TaskDetail || screen.taskId in existingIds
            }
            if (cleaned != backStack) {
                backStack = cleaned.ifEmpty { listOf(Screen.Home) }
            }
        }
    }

    val currentScreen = backStack.lastOrNull() ?: Screen.Home
    val atRootTab = backStack.size == 1 && NavigationDockRules.isRootTab(currentScreen)

    // v0.9.7：首次进入首页的一站式核心权限引导。等 DataStore 设置加载完成后只判定一次，
    // 已经全部就绪或已完成过引导的不打扰；引导期间授予权限不会让弹窗中途消失。
    var onboardingChecked by remember { mutableStateOf(false) }
    var onboardingAllReadyAtStart by remember { mutableStateOf(false) }
    LaunchedEffect(state.isLoading) {
        if (!state.isLoading && !onboardingChecked) {
            onboardingAllReadyAtStart = OemKeepAlive.isKeepAliveReady(
                brand = OemKeepAlive.currentBrand(),
                batteryUnrestricted = OemKeepAlive.isIgnoringBatteryOptimizations(context),
                notificationAllowed = OemKeepAlive.isNotificationAllowed(context),
                exactAlarmAllowed = OemKeepAlive.isExactAlarmAllowed(context),
                dndAccessAllowed = OemKeepAlive.isDndAccessAllowed(context),
                oemManualConfirmed = state.settings.oemKeepAliveConfirmed
            )
            onboardingChecked = true
        }
    }
    val showPermissionOnboarding = onboardingChecked &&
        currentScreen == Screen.Home && backStack.size == 1 &&
        PermissionOnboardingRules.shouldShowOnboarding(
            isLoading = state.isLoading,
            onboardingDone = state.settings.permissionOnboardingDone,
            allReady = onboardingAllReadyAtStart
        )
    // 仅当前停留在番茄钟页面且正在倒计时运行时才沉浸隐藏导航；
    // 其他一级页面与二级数据回顾页即使后台挂着番茄钟，依然能三连击打开导航
    val pomodoroRunning = state.pomodoro?.running == true
    // 栈根一级 Tab 之外，从首页概览卡进入的数据回顾二级页也允许三连击临时打开导航（进入时不自动弹出）
    val dockAllowed = NavigationDockRules.isDockVisible(
        currentScreen,
        atRootTab = NavigationDockRules.isDockCapable(currentScreen, backStack.size),
        pomodoroRunning = pomodoroRunning
    )
    val dockVisible = DockSummonRules.isDockVisible(dockAllowed, dockSummoned, dockAlwaysVisible)
    // v0.9.1：6-Tab 胶囊单态显示时统一留出 84dp 底部安全高度
    val dockInset = if (dockVisible) DockSummonRules.DOCK_INSET_DP.dp else 0.dp
    val slidePx = with(LocalDensity.current) { 18.dp.roundToPx() }
    // 底部提示位置：胶囊隐藏时贴近底部；胶囊显示时自动抬到其上方，避免遮挡
    val hintBottom by animateDpAsState(
        targetValue = 24.dp + dockInset,
        animationSpec = tween(160),
        label = "summon_hint_bottom"
    )

    /**
     * 首页概览卡 → 数据回顾：作为二级页压栈保留首页，返回键 / 返回箭头一步回首页；
     * v0.9.1 起进入时不再自动弹出底部导航，需要时仍可连点左上角标题 3 下临时打开。
     */
    fun openStatsFromOverview() {
        if (backStack.lastOrNull() == Screen.Stats) return
        backStack = backStack + Screen.Stats
    }

    /** 左上角标题点击：累计 3 下直出 6-Tab 胶囊；前两下提示剩余次数，第 3 下无文字提示。 */
    fun onSummonTitleTap() {
        if (!dockAllowed) {
            // v0.9.5：仅在番茄钟页且确实正在倒计时运行时提示沉浸不可切换；
            // 未计时的选任务 / 设时长 / 暂停 / 完成态绝不误报「专注计时中」。
            if (NavigationDockRules.shouldShowImmersiveHint(currentScreen, pomodoroRunning)) {
                dockHaptic.tick()
                showHint(DockSummonRules.immersiveHint())
            }
            return
        }
        if (dockSummoned || dockAlwaysVisible) {
            // 导航已显示（或常驻）：点标题仅刷新 10 秒倒计时，不弹文字提示
            dockHaptic.tick()
            dockAfterTabSwitch = false
            dockTouchTick += 1
            hintText = null
            return
        }
        val (newState, outcome) = DockSummonRules.onTap(summonTapState, SystemClock.uptimeMillis())
        summonTapState = newState
        when (outcome) {
            is DockSummonTapOutcome.Counting -> {
                dockHaptic.tick()
                showHint(outcome.hint)
            }
            DockSummonTapOutcome.Summoned -> {
                dockHaptic.confirm()
                hintText = null
                dockSummoned = true
                dockAfterTabSwitch = false
                dockTouchTick += 1
                markSummonGuideLearned()
            }
        }
    }

    // 新手首次轻引导：未开启常驻导航且尚未看过引导时，首次进入首页短暂提示一次
    LaunchedEffect(state.isLoading, currentScreen, backStack.size, dockAlwaysVisible, summonGuideShown) {
        if (state.isLoading || summonGuideShown || dockAlwaysVisible) return@LaunchedEffect
        if (currentScreen == Screen.Home && backStack.size == 1) {
            delay(500)
            showHint(DockSummonRules.guideHint(), DockSummonRules.GUIDE_VISIBLE_MS)
            markSummonGuideLearned()
        }
    }

    // 底部提示按各自时长淡出（普通提示 1.4 秒，新手引导 3.2 秒）
    LaunchedEffect(hintTick) {
        if (hintText != null) {
            delay(hintDurationMs)
            hintText = null
        }
    }

    // 进入不允许显示导航的页面 / 番茄钟运行沉浸态时立刻收回；一级 Tab 之间切换保持显示，交给 5 秒自动收回计时
    LaunchedEffect(currentScreen, dockAllowed) {
        if (!dockAllowed) {
            dockSummoned = false
            dockAfterTabSwitch = false
            summonTapState = DockSummonTapState()
        }
    }

    // 常驻模式切换（开 / 关）时清空未完成的连击进度与旧提示；关闭时常驻胶囊收起并回到稳定隐藏态
    LaunchedEffect(dockAlwaysVisible) {
        summonTapState = DockSummonTapState()
        hintText = null
        if (!dockAlwaysVisible) {
            dockSummoned = false
            dockAfterTabSwitch = false
        }
    }

    // 自动收回：三连击打开后 10 秒无操作收回；刚切换过页面则 5 秒后收回；常驻模式不参与。
    // 任意触摸 / 操作都会通过 dockTouchTick 重置当前阶段的倒计时
    val dockAutoHideDelayMs = DockSummonRules.autoHideDelayMs(dockAfterTabSwitch)
    LaunchedEffect(dockVisible, dockSummoned, dockTouchTick, dockAutoHideDelayMs, dockAlwaysVisible) {
        if (DockSummonRules.shouldAutoHide(dockAlwaysVisible, dockVisible, dockSummoned)) {
            delay(dockAutoHideDelayMs)
            dockSummoned = false
            dockAfterTabSwitch = false
            summonTapState = DockSummonTapState()
        }
    }

    // 系统返回键优先收起悬浮胶囊（仅非「常驻」的临时胶囊），否则按统一兜底规则返回上一页：
    // 栈深 > 1 弹栈；单层非一级根页面（外部 Intent 恢复等）兜底回首页；一级根页面交给系统退到桌面。
    val handleSystemBack = backStack.size > 1 || !NavigationDockRules.isRootTab(currentScreen)
    BackHandler(enabled = handleSystemBack) {
        handleBack()
    }
    BackHandler(enabled = dockVisible && !dockAlwaysVisible) {
        dockSummoned = false
        dockAfterTabSwitch = false
        summonTapState = DockSummonTapState()
        dockTouchTick += 1
    }

    // 返回栈深度在组合结束后更新，下一次转场时 stackDepthBefore 即为旧深度
    SideEffect {
        stackDepthBefore = backStack.size
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(dockSummoned, dockAllowed, dockAlwaysVisible) {
                if (!dockAllowed || (!dockSummoned && !dockAlwaysVisible)) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Press) {
                            dockTouchTick += 1
                        }
                    }
                }
            }
    ) {
        CompositionLocalProvider(
            LocalBottomDockInset provides dockInset
        ) {
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = {
                    // v0.9.0：结合返回栈深度区分「首页 → 二级回顾」的横向推入 / 返回弹出与一级 Tab 淡入淡出
                    val style = NavigationDockRules.transitionStyle(
                        initial = initialState,
                        target = targetState,
                        initialDepth = stackDepthBefore,
                        targetDepth = backStack.size
                    )
                    when (style) {
                        NavigationDockRules.ScreenTransitionStyle.TAB_FADE ->
                            fadeIn(animationSpec = tween(160)) togetherWith fadeOut(animationSpec = tween(160))
                        NavigationDockRules.ScreenTransitionStyle.POP ->
                            fadeIn(animationSpec = tween(180)) togetherWith
                                (slideOutHorizontally(animationSpec = tween(200)) { slidePx } +
                                    fadeOut(animationSpec = tween(160)))
                        NavigationDockRules.ScreenTransitionStyle.PUSH ->
                            (slideInHorizontally(animationSpec = tween(200)) { slidePx } +
                                fadeIn(animationSpec = tween(180))) togetherWith
                                fadeOut(animationSpec = tween(140))
                    }
                },
                label = "screen_transition"
            ) { screen ->
                when (screen) {
                    Screen.Home -> HomeScreen(
                        state = state,
                        onToggleToday = viewModel::advanceToday,
                        onSetSkipped = viewModel::setSkippedToday,
                        onOpenTask = { id -> push(Screen.TaskDetail(id)) },
                        onOpenStats = { openStatsFromOverview() },
                        onOpenPomodoro = {
                            val sessionTaskId = state.pomodoro?.taskId
                            if (sessionTaskId != null) push(Screen.Pomodoro(sessionTaskId))
                            else selectTab(Screen.Pomodoro(null))
                        },
                        onStartPomodoro = { task -> push(Screen.Pomodoro(task.id)) },
                        onCreateTask = viewModel::addTask,
                        onUpdateTask = viewModel::updateTask,
                        onDeleteTask = viewModel::deleteTask,
                        onRestoreTask = viewModel::restoreTask,
                        onMoveTask = viewModel::moveTask,
                        onAddTempTodo = viewModel::addTempTodo,
                        onUpdateTempTodo = viewModel::updateTempTodo,
                        onSetTempTodoDone = viewModel::setTempTodoDone,
                        onDeleteTempTodo = viewModel::deleteTempTodo,
                        onRestoreTempTodo = viewModel::restoreTempTodo,
                        onDeleteTempTodos = viewModel::deleteTempTodos,
                        onRestoreTempTodos = viewModel::restoreTempTodos,
                        onTempTodosExpandedChange = viewModel::setHomeTempTodosExpanded,
                        onDoneGroupExpandedChange = viewModel::setHomeDoneGroupExpanded,
                        openNewTaskRequest = requestNewTask,
                        onNewTaskRequestHandled = onNewTaskRequestHandled,
                        onSummonDock = { onSummonTitleTap() }
                    )

                    Screen.Schedule -> ScheduleScreen(
                        plans = state.schedulePlans,
                        onAddPlan = viewModel::addSchedulePlan,
                        onCreateSamplePlan = viewModel::createSampleWorkdayPlan,
                        onRenamePlan = viewModel::renameSchedulePlan,
                        onDuplicatePlan = viewModel::duplicateSchedulePlan,
                        onDeletePlan = viewModel::deleteSchedulePlan,
                        onSetActivePlan = viewModel::setActiveSchedulePlan,
                        onAddItem = viewModel::addScheduleItem,
                        onUpdateItem = viewModel::updateScheduleItem,
                        onDeleteItem = viewModel::deleteScheduleItem,
                        onRestoreItem = viewModel::restoreScheduleItem,
                        onSummonDock = { onSummonTitleTap() }
                    )

                    is Screen.TaskDetail -> {
                        val task = state.tasks.firstOrNull { it.id == screen.taskId }
                        if (task != null) {
                            TaskDetailScreen(
                                task = task,
                                today = state.today,
                                pomodoro = state.pomodoro,
                                focusSessions = state.focusSessions,
                                onBack = { handleBack() },
                                onAdvanceToday = { viewModel.advanceToday(task.id) },
                                onSetSkipped = { skipped -> viewModel.setSkippedToday(task.id, skipped) },
                                onToggleDate = { date -> viewModel.toggleDate(task.id, date) },
                                onSetSkippedDate = { date, skipped ->
                                    viewModel.setSkippedOnDate(task.id, date, skipped)
                                },
                                onUpdateNote = { date, note -> viewModel.updateCheckInNote(task.id, date, note) },
                                onSetCheckInCount = { date, count -> viewModel.setCheckInCount(task.id, date, count) },
                                onOpenPomodoro = { push(Screen.Pomodoro(task.id)) },
                                onEdit = { input -> viewModel.updateTask(task.id, input) },
                                onDelete = {
                                    viewModel.deleteTask(task)
                                    pop()
                                }
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(DakaBg)
                            )
                        }
                    }

                    is Screen.Pomodoro -> {
                        val routeTaskId = screen.taskId
                        val pomodoro = state.pomodoro
                        val targetTask = state.tasks.firstOrNull { it.id == routeTaskId }
                            ?: pomodoro?.let { session -> state.tasks.firstOrNull { it.id == session.taskId } }
                        val pickerOnly = routeTaskId == null
                        if (!pickerOnly && targetTask == null && pomodoro == null) {
                            LaunchedEffect(routeTaskId, state.isLoading) {
                                if (!state.isLoading) {
                                    backStack = if (backStack.size > 1) backStack.dropLast(1) else listOf(Screen.Home)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(DakaBg)
                            )
                        } else {
                            PomodoroScreen(
                                task = if (pickerOnly) null else targetTask,
                                pomodoro = pomodoro,
                                activeTasks = state.activeTasks,
                                onBack = { handleBack() },
                                // 作为一级 Tab（未指定 taskId 且位于栈根）时隐藏返回箭头；
                                // 从详情页 / 首页 / 任务选择压入的二级专注页保留返回箭头
                                showBack = !(pickerOnly && backStack.size == 1),
                                onSelectTask = { selected ->
                                    // v0.9.5：压栈保留底层任务选择页，绝不 replaceTop 单层根页面
                                    backStack = NavigationDockRules.resolvePomodoroSelectTask(backStack, selected.id)
                                },
                                onOpenTask = { taskId ->
                                    // v0.9.5：去打卡进入详情页后返回键固定回到「今天」首页
                                    backStack = NavigationDockRules.resolvePomodoroOpenTask(taskId)
                                },
                                oemKeepAliveConfirmed = state.settings.oemKeepAliveConfirmed,
                                onOemKeepAliveConfirmedChange = viewModel::setOemKeepAliveConfirmed,
                                onStart = { task, minutes -> viewModel.startPomodoro(task, minutes) },
                                onPause = { viewModel.pausePomodoro() },
                                onResume = { viewModel.resumePomodoro() },
                                onAbandon = { viewModel.abandonPomodoro() },
                                onSummonDock = { onSummonTitleTap() }
                            )
                        }
                    }

                    Screen.Countdowns -> CountdownScreen(
                        countdowns = state.countdowns,
                        today = state.today,
                        onBack = { pop() },
                        showBack = backStack.size > 1,
                        onAdd = viewModel::addCountdown,
                        onUpdate = viewModel::updateCountdown,
                        onDelete = viewModel::deleteCountdown,
                        onSummonDock = { onSummonTitleTap() }
                    )

                    Screen.PausedTasks -> PausedTasksScreen(
                        tasks = state.inactiveTasks,
                        today = state.today,
                        onBack = { pop() },
                        onOpenTask = { id -> push(Screen.TaskDetail(id)) },
                        onResumeTask = { taskId -> viewModel.setTaskPaused(taskId, false) },
                        onRestoreArchivedTask = viewModel::restoreArchivedTask,
                        onDeleteTask = viewModel::deleteTask
                    )

                    Screen.Trash -> TrashScreen(
                        tasks = state.trashedTasks,
                        onBack = { pop() },
                        onRestoreTask = viewModel::restoreFromTrash,
                        onRestoreTasks = viewModel::restoreFromTrash,
                        onPermanentlyDeleteTask = viewModel::permanentlyDeleteTrashedTask,
                        onPermanentlyDeleteTasks = viewModel::permanentlyDeleteTrashedTasks,
                        onPermanentlyDeleteAll = viewModel::permanentlyDeleteAllTrashed
                    )

                    Screen.Stats -> StatsScreen(
                        tasks = state.tasks,
                        focusSessions = state.focusSessions,
                        today = state.today,
                        onBack = { pop() },
                        showBack = backStack.size > 1,
                        onOpenTask = { id -> push(Screen.TaskDetail(id)) },
                        onSummonDock = { onSummonTitleTap() }
                    )

                    Screen.Settings -> SettingsScreen(
                        settings = state.settings,
                        backupState = backupState,
                        pausedTaskCount = state.inactiveTasks.size,
                        trashedTaskCount = state.trashedTasks.size,
                        onBack = { pop() },
                        showBack = backStack.size > 1,
                        onThemeModeChange = viewModel::setThemeMode,
                        onHapticEnabledChange = viewModel::setHapticEnabled,
                        onRemindersEnabledChange = viewModel::setRemindersEnabled,
                        onDailySummaryEnabledChange = viewModel::setDailySummaryEnabled,
                        onDailySummaryTimeChange = viewModel::setDailySummaryTime,
                        onDndEnabledChange = viewModel::setDndEnabled,
                        onDndStartChange = viewModel::setDndStart,
                        onDndEndChange = viewModel::setDndEnd,
                        onHideBottomDockChange = viewModel::setHideBottomDock,
                        onMinimalModeChange = viewModel::setMinimalMode,
                        onOemKeepAliveConfirmedChange = viewModel::setOemKeepAliveConfirmed,
                        onPomodoroLiveChronometerChange = viewModel::setPomodoroLiveChronometer,
                        onPermissionOnboardingDone = { viewModel.setPermissionOnboardingDone(true) },
                        backupReminderEligible = BackupReminderRules.hasEnoughData(
                            taskCount = state.tasks.size,
                            checkInCount = state.tasks.sumOf { it.checkInRecords.size },
                            tempTodoCount = state.tempTodos.size,
                            countdownCount = state.countdowns.size,
                            schedulePlanCount = state.schedulePlans.size
                        ),
                        onSendTestReminder = viewModel::sendTestReminder,
                        onOpenPausedTasks = { push(Screen.PausedTasks) },
                        onOpenTrash = { push(Screen.Trash) },
                        onExportBackup = viewModel::exportBackup,
                        onImportBackup = viewModel::prepareImport,
                        onConfirmImport = viewModel::confirmImport,
                        onCancelImport = viewModel::cancelImport,
                        onRestoreRollback = viewModel::restoreRollback,
                        onBackupMessageShown = viewModel::clearBackupMessage,
                        onResume = viewModel::rescheduleReminders,
                        onSummonDock = { onSummonTitleTap() }
                    )
                }
            }
        }

        // v0.9.1：单态 6-Tab 悬浮胶囊导航栏（无中间圆钮、无全屏压暗点击层）
        AnimatedVisibility(
            visible = dockVisible,
            enter = fadeIn(tween(160)) + slideInVertically(tween(180)) { it / 3 },
            exit = fadeOut(tween(140)) + slideOutVertically(tween(140)) { it / 3 },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
                    .fillMaxWidth(),
                contentAlignment = Alignment.BottomCenter
            ) {
                // 外层水平留白 12dp，最大宽度 420dp，适配 360dp 窄屏
                FloatingPillDock(
                    current = currentScreen,
                    onSelect = { tab ->
                        // 选完 Tab 胶囊不立刻收起：常驻继续显示，非「常驻」停留 5 秒后自动消失
                        // （若切到番茄钟运行态则由沉浸规则立即收回）
                        selectTab(tab)
                    },
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                )
            }
        }

        // 底部轻提示：纯文字（不再渲染鹦鹉头），不拦截触摸，1.4 秒后淡出
        AnimatedVisibility(
            visible = hintText != null,
            enter = fadeIn(tween(120)) + slideInVertically(tween(140)) { it / 2 },
            exit = fadeOut(tween(160)) + slideOutVertically(tween(160)) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = hintBottom)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = DakaCard.copy(alpha = 0.96f),
                border = BorderStroke(0.8.dp, DakaLine),
                shadowElevation = 0.dp
            ) {
                Text(
                    text = lastHintText,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = DakaText
                )
            }
        }
    }

    // v0.9.8：极简 4/5 行权限引导弹窗
    if (showPermissionOnboarding) {
        PermissionOnboardingDialog(
            oemKeepAliveConfirmed = state.settings.oemKeepAliveConfirmed,
            onOemKeepAliveConfirmedChange = viewModel::setOemKeepAliveConfirmed,
            onDone = { viewModel.setPermissionOnboardingDone(true) }
        )
    }
}

/** 6-Tab 悬浮胶囊导航栏：今天 · 日程 · 专注 · 倒数日 · 回顾 · 设置。 */
@Composable
private fun FloatingPillDock(
    current: Screen,
    onSelect: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberDakaHaptic()
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        color = DakaCard.copy(alpha = 0.96f),
        border = BorderStroke(0.8.dp, DakaLine),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockItem(
                modifier = Modifier.weight(1f),
                label = "今天",
                selected = current == Screen.Home,
                selectedTint = DakaGreenDark,
                selectedBackground = DakaGreenSoft,
                onClick = {
                    haptic.tick()
                    onSelect(Screen.Home)
                }
            ) { color -> TodayTabIcon(modifier = Modifier.size(19.dp), color = color) }
            DockItem(
                modifier = Modifier.weight(1f),
                label = "日程",
                selected = current == Screen.Schedule,
                selectedTint = DakaBlueDark,
                selectedBackground = DakaBlueSoft,
                onClick = {
                    haptic.tick()
                    onSelect(Screen.Schedule)
                }
            ) { color -> ScheduleTabIcon(modifier = Modifier.size(19.dp), color = color) }
            DockItem(
                modifier = Modifier.weight(1f),
                label = "专注",
                selected = current is Screen.Pomodoro && current.taskId == null,
                // 番茄红语义贯通：专注 Tab 选中态使用番茄红高亮
                selectedTint = DakaTomatoDark,
                selectedBackground = DakaTomatoSoft,
                onClick = {
                    haptic.tick()
                    onSelect(Screen.Pomodoro(null))
                }
            ) { color -> PomodoroIcon(modifier = Modifier.size(19.dp), color = color) }
            DockItem(
                modifier = Modifier.weight(1f),
                label = "倒数日",
                selected = current == Screen.Countdowns,
                selectedTint = DakaAmberDark,
                selectedBackground = DakaAmberSoft,
                onClick = {
                    haptic.tick()
                    onSelect(Screen.Countdowns)
                }
            ) { color -> CountdownIcon(modifier = Modifier.size(19.dp), color = color) }
            DockItem(
                modifier = Modifier.weight(1f),
                label = "回顾",
                selected = current == Screen.Stats,
                selectedTint = DakaPurpleDark,
                selectedBackground = DakaPurpleSoft,
                onClick = {
                    haptic.tick()
                    onSelect(Screen.Stats)
                }
            ) { color -> StatsTabIcon(modifier = Modifier.size(19.dp), color = color) }
            DockItem(
                modifier = Modifier.weight(1f),
                label = "设置",
                selected = current == Screen.Settings,
                selectedTint = DakaSkyDark,
                selectedBackground = DakaSkySoft,
                onClick = {
                    haptic.tick()
                    onSelect(Screen.Settings)
                }
            ) { color -> SettingsIcon(modifier = Modifier.size(19.dp), color = color) }
        }
    }
}

@Composable
private fun DockItem(
    modifier: Modifier = Modifier,
    label: String,
    selected: Boolean,
    selectedTint: Color = DakaGreenDark,
    selectedBackground: Color = DakaGreenSoft,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit
) {
    val tint = if (selected) selectedTint else DakaSubText
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) selectedBackground else Color.Transparent)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        icon(tint)
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            maxLines = 1,
            softWrap = false,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = tint
        )
    }
}