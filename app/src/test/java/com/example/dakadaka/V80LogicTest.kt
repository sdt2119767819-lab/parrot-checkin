package com.example.dakadaka

import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.RestoreOrdering
import com.example.dakadaka.data.TempTodo
import com.example.dakadaka.data.TempTodoInput
import com.example.dakadaka.data.TempTodoRules
import com.example.dakadaka.data.backup.BackupCodec
import com.example.dakadaka.ui.DakaUiState
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** v0.8.0 纯逻辑测试：临时待办规则、排序、备份 schema 6 与旧备份兼容。 */
class V80LogicTest {

    @Test
    fun tempTodoRules_normalizeContentAndNote() {
        assertNull(TempTodoRules.normalizeContent("   \n "))
        assertNull(TempTodoRules.normalizeContent(null))
        assertEquals("取快递", TempTodoRules.normalizeContent("  取快递  "))
        val longContent = "长".repeat(100)
        assertEquals(TempTodoRules.MAX_CONTENT_LENGTH, TempTodoRules.normalizeContent(longContent)!!.length)
        assertEquals(80, TempTodoRules.MAX_CONTENT_LENGTH)

        assertNull(TempTodoRules.normalizeNote("   "))
        assertEquals("带取件码", TempTodoRules.normalizeNote("  带取件码 "))
        val longNote = "备".repeat(260)
        assertEquals(TempTodoRules.MAX_NOTE_LENGTH, TempTodoRules.normalizeNote(longNote)!!.length)
        assertEquals(200, TempTodoRules.MAX_NOTE_LENGTH)
    }

    @Test
    fun tempTodoRules_normalizeReminderTime() {
        assertNull(TempTodoRules.normalizeReminderTime(null))
        assertNull(TempTodoRules.normalizeReminderTime(""))
        assertNull(TempTodoRules.normalizeReminderTime("25:99"))
        assertNull(TempTodoRules.normalizeReminderTime("明天早上"))
        assertEquals("07:05", TempTodoRules.normalizeReminderTime("7:05"))
        assertEquals("23:59", TempTodoRules.normalizeReminderTime(" 23:59 "))
    }

    @Test
    fun tempTodoRules_sanitizeAll_filtersInvalidAndDedupesById() {
        val raw = listOf(
            TempTodo(id = " a ", content = " 取快递 ", createdDate = "2026-12-19", reminderTime = "7:05", note = " 带取件码 ", done = true, sortOrder = 3),
            TempTodo(id = "a", content = "重复ID", createdDate = "2026-12-19"),
            TempTodo(id = "b", content = "   ", createdDate = "2026-12-19"),
            TempTodo(id = "c", content = "坏日期", createdDate = "bad-date"),
            TempTodo(id = "", content = "无ID", createdDate = "2026-12-19"),
            TempTodo(id = "d", content = "喝  水", createdDate = "2026-12-20", reminderTime = "24:00", note = "   ", done = false, sortOrder = 1)
        )
        val clean = TempTodoRules.sanitizeAll(raw)
        assertEquals(2, clean.size)
        val first = clean[0]
        assertEquals("a", first.id)
        assertEquals("取快递", first.content)
        assertEquals("2026-12-19", first.createdDate)
        assertEquals("07:05", first.reminderTime)
        assertEquals("带取件码", first.note)
        assertTrue(first.done)
        assertEquals(3, first.sortOrder)

        val second = clean[1]
        assertEquals("d", second.id)
        assertEquals("喝  水", second.content)
        assertNull(second.reminderTime)
        assertNull(second.note)
        assertFalse(second.done)
        assertEquals(1, second.sortOrder)
    }

    @Test
    fun tempTodoRules_creationLabel_sameYearAndCrossYear() {
        val today = LocalDate.of(2026, 12, 19)
        assertEquals("12月19日创建", TempTodoRules.creationLabel("2026-12-19", today))
        assertEquals("2025年12月19日创建", TempTodoRules.creationLabel("2025-12-19", today))
        assertEquals("", TempTodoRules.creationLabel("bad-date", today))
    }

    @Test
    fun tempTodoRules_shortLabel_collapsesSpacesAndTruncates() {
        assertEquals("取快递", TempTodoRules.shortLabel("  取快递  "))
        assertEquals("取 快递…", TempTodoRules.shortLabel("取\n快递  带钥匙", maxLength = 4))
        assertEquals("短内容", TempTodoRules.shortLabel("短内容", maxLength = 14))
    }

    @Test
    fun restoreOrdering_sortTempTodos_isStable() {
        val list = listOf(
            TempTodo(id = "b", content = "B", createdDate = "2026-12-19", sortOrder = 2),
            TempTodo(id = "c", content = "C", createdDate = "2026-12-18", sortOrder = 1),
            TempTodo(id = "a", content = "A", createdDate = "2026-12-18", sortOrder = 1)
        )
        assertEquals(listOf("a", "c", "b"), RestoreOrdering.sortTempTodos(list).map { it.id })
    }

    @Test
    fun tempTodoInput_defaultsOptionalFieldsToNull() {
        val input = TempTodoInput(content = "交电费")
        assertNull(input.reminderTime)
        assertNull(input.note)
    }

    @Test
    fun uiState_tempTodosStayOutsideHabitTaskLists() {
        val task = HabitTask(
            id = "task-1",
            name = "喝水",
            emoji = "💧",
            colorIndex = 0,
            createdDate = "2026-12-01"
        )
        val state = DakaUiState(
            tasks = listOf(task),
            tempTodos = listOf(
                TempTodo(id = "tt1", content = "取快递", createdDate = "2026-12-19"),
                TempTodo(id = "tt2", content = "交电费", createdDate = "2026-12-19", done = true)
            ),
            today = LocalDate.of(2026, 12, 19),
            isLoading = false
        )
        assertEquals(listOf("喝水"), state.activeTasks.map { it.name })
        assertTrue(state.pausedTasks.isEmpty())
        assertTrue(state.archivedTasks.isEmpty())
        assertEquals(2, state.tempTodos.size)
        assertTrue(state.tempTodos[1].done)
    }

    @Test
    fun backupCodec_schema6_roundTripsTempTodos() {
        assertEquals(8, BackupCodec.SCHEMA_VERSION)
        val pending = TempTodo(
            id = "tt1",
            content = "取快递",
            createdDate = "2026-12-19",
            reminderTime = "09:30",
            note = "带取件码",
            done = false,
            sortOrder = 1
        )
        val finished = TempTodo(
            id = "tt2",
            content = "交电费",
            createdDate = "2026-12-18",
            reminderTime = null,
            note = null,
            done = true,
            sortOrder = 0
        )
        val raw = BackupCodec.encode(
            tasks = emptyList(),
            countdowns = emptyList(),
            focusSessions = emptyList(),
            appVersion = "0.8.0",
            exportedAt = Instant.parse("2026-12-19T02:00:00Z"),
            tempTodos = listOf(pending, finished)
        )
        val root = JSONObject(raw)
        assertEquals(8, root.getInt("schemaVersion"))
        val array = root.getJSONArray("tempTodos")
        assertEquals(2, array.length())
        val firstJson = array.getJSONObject(0)
        assertEquals("tt1", firstJson.getString("id"))
        assertEquals("取快递", firstJson.getString("content"))
        assertEquals("2026-12-19", firstJson.getString("createdDate"))
        assertEquals("09:30", firstJson.getString("reminderTime"))
        assertEquals("带取件码", firstJson.getString("note"))
        assertFalse(firstJson.getBoolean("done"))
        assertEquals(1, firstJson.getInt("sortOrder"))
        assertTrue(array.getJSONObject(1).isNull("reminderTime"))
        assertTrue(array.getJSONObject(1).isNull("note"))
        assertTrue(array.getJSONObject(1).getBoolean("done"))

        val decoded = BackupCodec.decode(raw)
        assertEquals(8, decoded.schemaVersion)
        assertEquals(listOf(pending, finished), decoded.tempTodos)
        assertEquals(2, decoded.tempTodoCount)
    }

    @Test
    fun backupCodec_schema6_decodeSanitizesTempTodos() {
        val raw = """
            {
              "schemaVersion": 6,
              "tasks": [],
              "tempTodos": [
                {"id": " a ", "content": " 取快递 ", "createdDate": "2026-12-19", "reminderTime": "7:05", "note": " 带取件码 ", "done": true, "sortOrder": 2},
                {"id": "a", "content": "重复ID", "createdDate": "2026-12-19"},
                {"id": "b", "content": "   ", "createdDate": "2026-12-19"},
                {"id": "c", "content": "坏日期", "createdDate": "bad-date"},
                {"id": "", "content": "无ID", "createdDate": "2026-12-19"},
                {"id": "d", "content": "喝  水", "createdDate": "2026-12-20", "reminderTime": "25:99", "note": "   ", "done": false, "sortOrder": 1}
              ]
            }
        """.trimIndent()
        val decoded = BackupCodec.decode(raw)
        assertEquals(2, decoded.tempTodos.size)
        val first = decoded.tempTodos[0]
        assertEquals("a", first.id)
        assertEquals("取快递", first.content)
        assertEquals("07:05", first.reminderTime)
        assertEquals("带取件码", first.note)
        assertTrue(first.done)
        assertEquals(2, first.sortOrder)

        val second = decoded.tempTodos[1]
        assertEquals("d", second.id)
        assertEquals("喝  水", second.content)
        assertNull(second.reminderTime)
        assertNull(second.note)
        assertFalse(second.done)
    }

    @Test
    fun backupCodec_legacySchema5WithoutTempTodosDefaultsToEmpty() {
        val legacy = BackupCodec.decode(
            """{"schemaVersion":5,"appVersion":"0.7.3","tasks":[],"countdowns":[],"focusSessions":[]}"""
        )
        assertEquals(5, legacy.schemaVersion)
        assertTrue(legacy.tempTodos.isEmpty())
        assertEquals(0, legacy.tempTodoCount)
    }
}