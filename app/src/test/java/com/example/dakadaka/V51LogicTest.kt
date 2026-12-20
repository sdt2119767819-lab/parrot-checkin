package com.example.dakadaka

import com.example.dakadaka.pomodoro.POMODORO_DEFAULT_MINUTES
import com.example.dakadaka.pomodoro.POMODORO_MAX_MINUTES
import com.example.dakadaka.pomodoro.POMODORO_MIN_MINUTES
import com.example.dakadaka.pomodoro.POMODORO_PRESET_MINUTES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V51LogicTest {

    @Test
    fun pomodoroPresets_areFiveFixedOptionsPlusCustom() {
        // 0.5.1：固定档位 15 / 30 / 60 / 90 / 120，加上自定义共 6 个选项
        assertEquals(listOf(15, 30, 60, 90, 120), POMODORO_PRESET_MINUTES)
        assertEquals(POMODORO_PRESET_MINUTES.size, POMODORO_PRESET_MINUTES.distinct().size)
        assertTrue(POMODORO_PRESET_MINUTES.all { it in POMODORO_MIN_MINUTES..POMODORO_MAX_MINUTES })
        assertEquals(15, POMODORO_DEFAULT_MINUTES)
        assertTrue(POMODORO_DEFAULT_MINUTES in POMODORO_PRESET_MINUTES)
    }
}