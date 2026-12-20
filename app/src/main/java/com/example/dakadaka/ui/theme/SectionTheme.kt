package com.example.dakadaka.ui.theme

import com.example.dakadaka.Screen

/** v0.9.8：6 个一级页面及二级归属页面的专属色系标识（纯逻辑，便于单测验证互斥）。 */
enum class PageSectionTheme {
    HOME_GREEN,
    SCHEDULE_BLUE,
    POMODORO_RED,
    COUNTDOWN_AMBER,
    STATS_PURPLE,
    SETTINGS_SKY
}

/** 每个页面归属一个专属强调色系；二级页按业务归属映射。 */
fun sectionThemeOf(screen: Screen): PageSectionTheme = when (screen) {
    Screen.Home -> PageSectionTheme.HOME_GREEN
    Screen.Schedule -> PageSectionTheme.SCHEDULE_BLUE
    is Screen.Pomodoro -> PageSectionTheme.POMODORO_RED
    Screen.Countdowns -> PageSectionTheme.COUNTDOWN_AMBER
    Screen.Stats -> PageSectionTheme.STATS_PURPLE
    Screen.Settings -> PageSectionTheme.SETTINGS_SKY
    is Screen.TaskDetail -> PageSectionTheme.HOME_GREEN
    Screen.PausedTasks,
    Screen.Trash -> PageSectionTheme.SETTINGS_SKY
}