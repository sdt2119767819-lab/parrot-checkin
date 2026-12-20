package com.example.dakadaka.ui

/**
 * 三连击左上角标题打开底部 6-Tab 悬浮胶囊导航的纯逻辑（v0.9.1 起不再有圆钮与两段展开）：
 * - 相邻两次点击间隔不超过 [TAP_WINDOW_MS] 毫秒才累计，超时从第 1 下重新算；
 * - 第 1 / 2 下返回剩余次数与底部纯文字提示，第 3 下直接返回 [DockSummonTapOutcome.Summoned]（无文字提示）；
 * - 召唤后 [AUTO_HIDE_MS] 毫秒无操作自动收回；通过导航切换页面后停留 [SWITCH_LINGER_MS] 毫秒收回。
 */
data class DockSummonTapState(
    val taps: Int = 0,
    val lastTapAtMs: Long = 0L
)

sealed interface DockSummonTapOutcome {
    /** 还没点够 3 下：remaining 为还差几下，hint 为底部提示文案。 */
    data class Counting(val remaining: Int, val hint: String) : DockSummonTapOutcome

    /** 本次点击凑满 3 下，直接弹出 6-Tab 胶囊（不再弹「鹦鹉来啦」之类的文字）。 */
    data object Summoned : DockSummonTapOutcome
}

object DockSummonRules {

    const val REQUIRED_TAPS = 3
    const val TAP_WINDOW_MS = 1_500L
    const val AUTO_HIDE_MS = 10_000L
    /** 通过悬浮胶囊切换一级页面后，导航继续停留 5 秒再自动消失。 */
    const val SWITCH_LINGER_MS = 5_000L
    const val HINT_VISIBLE_MS = 1_400L
    /** 首次进入首页的新手柔和引导提示停留时长。 */
    const val GUIDE_VISIBLE_MS = 3_200L
    /** daka_ui_hints 中「打开导航引导已展示」的一次性标记键名。 */
    const val SUMMON_HINT_SHOWN_KEY = "summon_hint_shown"

    /** 单点胶囊 84dp 底部安全留白（LocalBottomDockInset 使用）。 */
    const val DOCK_INSET_DP = 84

    /** 召唤 / 胶囊操作阶段 10 秒无操作收回；刚切换过页面则 5 秒后收回。 */
    fun autoHideDelayMs(afterTabSwitch: Boolean): Long =
        if (afterTabSwitch) SWITCH_LINGER_MS else AUTO_HIDE_MS

    fun onTap(
        state: DockSummonTapState,
        nowMs: Long
    ): Pair<DockSummonTapState, DockSummonTapOutcome> {
        val elapsed = nowMs - state.lastTapAtMs
        val withinWindow = state.taps > 0 && elapsed in 0..TAP_WINDOW_MS
        val nextTaps = if (withinWindow) state.taps + 1 else 1
        return if (nextTaps >= REQUIRED_TAPS) {
            DockSummonTapState() to DockSummonTapOutcome.Summoned
        } else {
            val remaining = REQUIRED_TAPS - nextTaps
            DockSummonTapState(taps = nextTaps, lastTapAtMs = nowMs) to
                DockSummonTapOutcome.Counting(remaining = remaining, hint = countingHint(remaining))
        }
    }

    /** 第 1 下后显示「再点 2 次打开导航」，第 2 下后显示「再点 1 次打开导航」。 */
    fun countingHint(remaining: Int): String = "再点 $remaining 次打开导航"

    /** 番茄钟倒计时运行中点击左上角标题的提示。 */
    fun immersiveHint(): String = "专注计时中，暂停或结束后可切换页面"

    /** 首次进入首页的新手轻提示：不借助任何 emoji。 */
    fun guideHint(): String = "连点左上角标题 3 次可打开底部导航"

    /**
     * 胶囊最终是否可见：默认隐藏，必须已被三连击召唤（[summoned]）或开启常驻（[alwaysVisible]），
     * 且当前路由允许显示导航（一级 Tab 且非番茄钟运行沉浸态，[allowedByNavigation]）。
     */
    fun isDockVisible(
        allowedByNavigation: Boolean,
        summoned: Boolean,
        alwaysVisible: Boolean = false
    ): Boolean = allowedByNavigation && (summoned || alwaysVisible)

    /** 常驻模式不参与 10 秒 / 5 秒自动收回；仅临时三连击打开出来的胶囊才倒计时收回。 */
    fun shouldAutoHide(
        alwaysVisible: Boolean,
        dockVisible: Boolean,
        summoned: Boolean
    ): Boolean = !alwaysVisible && dockVisible && summoned
}