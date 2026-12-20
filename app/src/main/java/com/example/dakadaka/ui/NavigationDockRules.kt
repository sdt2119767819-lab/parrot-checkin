package com.example.dakadaka.ui

import com.example.dakadaka.Screen
import com.example.dakadaka.data.TimeSlot

/**
 * v0.9.1 导航与筛选纯逻辑：
 * 6-Tab 一级页面判定、番茄钟沉浸隐藏判定、首页时段筛选兜底。
 * MainActivity / HomeScreen 与单测共用同一套规则。
 */
object NavigationDockRules {

    /** 六个一级 Tab：今天 / 日程 / 专注（未指定任务）/ 倒数日 / 回顾 / 设置。 */
    fun isRootTab(screen: Screen): Boolean = when (screen) {
        Screen.Home, Screen.Schedule, Screen.Countdowns, Screen.Stats, Screen.Settings -> true
        is Screen.Pomodoro -> screen.taskId == null
        else -> false
    }

    /** 仅当前停留在番茄钟页面且正在倒计时运行时才沉浸隐藏导航；其它页面不受后台番茄钟影响。 */
    fun isPomodoroImmersive(screen: Screen, pomodoroRunning: Boolean): Boolean =
        screen is Screen.Pomodoro && pomodoroRunning

    /** 导航触发钮 / 胶囊是否可见：位于一级 Tab 栈根且不处于番茄钟沉浸态。 */
    fun isDockVisible(screen: Screen, atRootTab: Boolean, pomodoroRunning: Boolean): Boolean =
        atRootTab && !isPomodoroImmersive(screen, pomodoroRunning)

    /**
     * v0.8.2：当前页面是否允许挂载 / 召唤导航。
     * - 栈根的一级 Tab 照旧允许；
     * - 从首页概览卡进入的「数据回顾」二级页（返回栈深度 > 1）也允许临时召唤鹦鹉圆钮，
     *   进入时自动显示 10 秒，收回后仍可三连击左上角标题再次召唤。
     * - 其余二级页（任务详情 / 指定任务的专注页 / 暂停任务 / 设置子页等）仍然不显示导航。
     */
    fun isDockCapable(screen: Screen, stackDepth: Int): Boolean =
        if (stackDepth <= 1) isRootTab(screen) else screen == Screen.Stats

    /**
     * v0.9.5：是否提示「专注计时中，暂停或结束后可切换页面」。
     * 仅在确实停留在番茄钟页且正在倒计时运行时才提示；
     * 选任务 / 设时长 / 暂停 / 完成等未计时状态绝不误报。
     */
    fun shouldShowImmersiveHint(screen: Screen, pomodoroRunning: Boolean): Boolean =
        isPomodoroImmersive(screen, pomodoroRunning)

    /**
     * v0.9.5：统一返回栈兜底规则。
     * - 栈深 > 1：弹栈；
     * - 栈深 <= 1 且当前不是首页：兜底回到首页；
     * - 已在首页：保持不变。
     */
    fun resolveBackStackAfterBack(backStack: List<Screen>): List<Screen> {
        if (backStack.size > 1) return backStack.dropLast(1)
        return if (backStack.singleOrNull() == Screen.Home) backStack else listOf(Screen.Home)
    }

    /**
     * v0.9.5：番茄钟页选中任务后压栈，保留底层任务选择 / 来源页面，
     * 避免替换唯一根页面造成返回箭头无效的导航死锁。
     */
    fun resolvePomodoroSelectTask(backStack: List<Screen>, taskId: String): List<Screen> {
        val target = Screen.Pomodoro(taskId)
        if (backStack.lastOrNull() == target) return backStack
        if (backStack.isEmpty()) return listOf(Screen.Home, target)
        return backStack + target
    }

    /** v0.9.5：番茄钟页「去打卡」进入任务详情，返回键固定回到「今天」首页。 */
    fun resolvePomodoroOpenTask(taskId: String): List<Screen> =
        listOf(Screen.Home, Screen.TaskDetail(taskId))

    /** 首页时段筛选兜底：排序态或没有任何晨间 / 晚间任务时一律回到「全部」（null）。 */
    fun resolveEffectiveSlotFilter(
        isSorting: Boolean,
        hasSlotTasks: Boolean,
        selected: TimeSlot?
    ): TimeSlot? = if (isSorting || !hasSlotTasks) null else selected

    /** v0.9.0 页面转场类型：一级 Tab 之间淡入淡出；二级页推入 / 弹出使用横向平滑滑动。 */
    enum class ScreenTransitionStyle { TAB_FADE, PUSH, POP }

    /**
     * 结合「返回栈深度」判断转场：
     * - 一级根页面之间（不含从首页概览卡推入的二级回顾页）淡入淡出；
     * - 首页 → 二级回顾（目标 Screen.Stats 且 targetDepth > 1）判定为 PUSH，横向推入；
     * - 二级回顾 → 首页判定为 POP，横向弹出；
     * - 其它情况按栈深度增减判定 PUSH / POP。
     */
    fun transitionStyle(
        initial: Screen,
        target: Screen,
        initialDepth: Int,
        targetDepth: Int
    ): ScreenTransitionStyle {
        val initialRoot = isRootTab(initial)
        val targetRoot = isRootTab(target)
        val initialSecondaryStats = initial == Screen.Stats && initialDepth > 1
        val targetSecondaryStats = target == Screen.Stats && targetDepth > 1
        if (initialRoot && targetRoot) {
            if (targetSecondaryStats) return ScreenTransitionStyle.PUSH
            if (initialSecondaryStats) {
                return if (target == Screen.Home) ScreenTransitionStyle.POP else ScreenTransitionStyle.TAB_FADE
            }
            return ScreenTransitionStyle.TAB_FADE
        }
        if (targetDepth > initialDepth) return ScreenTransitionStyle.PUSH
        if (targetDepth < initialDepth) return ScreenTransitionStyle.POP
        return if (targetRoot) ScreenTransitionStyle.POP else ScreenTransitionStyle.PUSH
    }
}