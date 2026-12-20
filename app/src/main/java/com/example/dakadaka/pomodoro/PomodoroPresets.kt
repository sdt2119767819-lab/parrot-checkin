package com.example.dakadaka.pomodoro

/** 番茄钟固定时长档位（分钟），另有自定义输入；6 个选项 = 5 个固定档位 + 自定义。 */
val POMODORO_PRESET_MINUTES: List<Int> = listOf(15, 30, 60, 90, 120)

const val POMODORO_DEFAULT_MINUTES = 15
const val POMODORO_MIN_MINUTES = 1
const val POMODORO_MAX_MINUTES = 180