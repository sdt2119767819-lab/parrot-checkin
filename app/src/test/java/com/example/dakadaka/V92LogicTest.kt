package com.example.dakadaka

import com.example.dakadaka.data.CheckInRecord
import com.example.dakadaka.data.ExpireAction
import com.example.dakadaka.data.FocusSession
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.TrashRules
import com.example.dakadaka.data.backup.BackupCodec
import com.example.dakadaka.reminder.ScheduleReminderRules
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.Connection
import java.sql.DriverManager
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** v0.9.2 纯逻辑单测：回收站规则、软删除隔离、备份 schema 8 与重启日程闹钟注册。 */
class V92LogicTest {

    private fun task(
        id: String,
        name: String = "任务-$id",
        deletedAt: Long? = null,
        endDate: String? = null,
        expireAction: ExpireAction = ExpireAction.ARCHIVE,
        checkIns: Set<String> = emptySet(),
        checkInRecords: Map<String, CheckInRecord> = emptyMap()
    ): HabitTask = HabitTask(
        id = id,
        name = name,
        emoji = "icon:droplet",
        colorIndex = 1,
        createdDate = "2026-12-01",
        checkIns = checkIns,
        reminderTime = "08:00",
        endDate = endDate,
        expireAction = expireAction,
        checkInRecords = checkInRecords,
        deletedAt = deletedAt
    )

    // ---------- 1. TrashRules：排序、时间格式与多选集合 ----------

    @Test
    fun trashRules_sortsByDeletedAtDescending() {
        val a = task("a", deletedAt = 1_000L)
        val b = task("b", deletedAt = 3_000L)
        val c = task("c", deletedAt = 2_000L)
        val d = task("d", deletedAt = 3_000L)
        val sorted = TrashRules.sortByDeletedAtDesc(listOf(a, c, d, b))
        // deletedAt 相同按 id 升序稳定排列；正常任务（null）排在最后
        assertEquals(listOf("b", "d", "c", "a"), sorted.map { it.id })
        val withNormal = TrashRules.sortByDeletedAtDesc(listOf(task("n"), b))
        assertEquals(listOf("b", "n"), withNormal.map { it.id })
    }

    @Test
    fun trashRules_formatsDeletedTimeAndStatusLine() {
        val zone = ZoneOffset.ofHours(8)
        val deletedAt = Instant.parse("2026-12-19T06:50:00Z").toEpochMilli()
        assertEquals("删除于 12月19日 14:50", TrashRules.formatDeletedAt(deletedAt, zone))
        val trashed = task(
            id = "t1",
            deletedAt = deletedAt,
            checkIns = setOf("2026-12-18", "2026-12-19")
        )
        assertEquals("删除于 12月19日 14:50 · 累计 2 天", TrashRules.statusLine(trashed, zone))
        // 数据异常缺少 deletedAt 时温和兜底，而不是崩溃
        assertEquals("已删除 · 累计 0 天", TrashRules.statusLine(task("t2", deletedAt = null), zone))
    }

    @Test
    fun trashRules_selectionHelpers() {
        var selected = TrashRules.deselectAll()
        assertTrue(selected.isEmpty())
        selected = TrashRules.toggleSelection(selected, "a")
        assertEquals(setOf("a"), selected)
        selected = TrashRules.toggleSelection(selected, "b")
        assertEquals(setOf("a", "b"), selected)
        selected = TrashRules.toggleSelection(selected, "a")
        assertEquals(setOf("b"), selected)

        val all = TrashRules.selectAll(listOf("a", "b", " ", "c"))
        assertEquals(setOf("a", "b", "c"), all)
        assertTrue(TrashRules.isAllSelected(all, listOf("a", "b", "c")))
        assertFalse(TrashRules.isAllSelected(setOf("a"), listOf("a", "b")))
        assertFalse(TrashRules.isAllSelected(emptySet(), emptyList()))

        // 恢复 / 永久删除后，已不存在的 id 自动从选中集合中剔除
        assertEquals(setOf("a", "b"), TrashRules.sanitizeSelection(setOf("a", "b", "x"), listOf("a", "b")))
        assertEquals(setOf("b"), TrashRules.sanitizeSelection(setOf("a", "b", "x"), listOf("b")))
        assertTrue(TrashRules.sanitizeSelection(setOf("x"), emptyList()).isEmpty())
    }

    // ---------- 2. 过期 DELETE 任务从回收站恢复时防回弹 ----------

    @Test
    fun trashRules_restoreExpiredDeleteTaskClearsEndDateAndSwitchesToArchive() {
        val today = LocalDate.of(2026, 12, 19)
        val expiredDelete = task(
            id = "d1",
            deletedAt = 5_000L,
            endDate = "2026-12-18",
            expireAction = ExpireAction.DELETE
        )
        val restored = TrashRules.prepareForRestore(expiredDelete, today)
        assertNull(restored.deletedAt)
        assertNull("过期 DELETE 任务恢复时必须清空已过期的 endDate", restored.endDate)
        assertEquals(ExpireAction.ARCHIVE, restored.expireAction)
        // 其它业务字段原样保留
        assertEquals(expiredDelete.name, restored.name)
        assertEquals(expiredDelete.checkIns, restored.checkIns)
    }

    @Test
    fun trashRules_restoreKeepsUnexpiredOrArchiveEndDate() {
        val today = LocalDate.of(2026, 12, 19)
        // 结束日仍是今天：仍有效，保留 DELETE 与 endDate
        val stillValid = task(
            id = "d2",
            deletedAt = 5_000L,
            endDate = "2026-12-19",
            expireAction = ExpireAction.DELETE
        )
        val restoredValid = TrashRules.prepareForRestore(stillValid, today)
        assertNull(restoredValid.deletedAt)
        assertEquals("2026-12-19", restoredValid.endDate)
        assertEquals(ExpireAction.DELETE, restoredValid.expireAction)

        // 已过期但本来就是归档：保留 endDate 与 ARCHIVE，仅清空 deletedAt
        val expiredArchive = task(
            id = "d3",
            deletedAt = 5_000L,
            endDate = "2026-12-10",
            expireAction = ExpireAction.ARCHIVE
        )
        val restoredArchive = TrashRules.prepareForRestore(expiredArchive, today)
        assertNull(restoredArchive.deletedAt)
        assertEquals("2026-12-10", restoredArchive.endDate)
        assertEquals(ExpireAction.ARCHIVE, restoredArchive.expireAction)

        // 没有有效期的普通任务原样恢复
        val permanent = task(id = "d4", deletedAt = 5_000L)
        val restoredPermanent = TrashRules.prepareForRestore(permanent, today)
        assertNull(restoredPermanent.deletedAt)
        assertNull(restoredPermanent.endDate)
    }

    // ---------- 3. 软删除 / 恢复 / 三种永久删除的数据库隔离语义（真实 SQLite） ----------

    private fun openIsolationDb(): Connection {
        val conn = DriverManager.getConnection("jdbc:sqlite::memory:")
        conn.createStatement().use { st ->
            st.execute("PRAGMA foreign_keys = ON")
            st.execute(
                "CREATE TABLE tasks (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, deletedAt INTEGER)"
            )
            st.execute(
                "CREATE TABLE check_ins (taskId TEXT NOT NULL, date TEXT NOT NULL, PRIMARY KEY(taskId, date), " +
                    "FOREIGN KEY(taskId) REFERENCES tasks(id) ON DELETE CASCADE)"
            )
            st.execute(
                "CREATE TABLE focus_sessions (id TEXT NOT NULL PRIMARY KEY, taskId TEXT NOT NULL, minutes INTEGER NOT NULL, " +
                    "FOREIGN KEY(taskId) REFERENCES tasks(id) ON DELETE CASCADE)"
            )
            st.execute("INSERT INTO tasks (id, name, deletedAt) VALUES ('active', '正常任务', NULL)")
            st.execute("INSERT INTO check_ins (taskId, date) VALUES ('active', '2026-12-18')")
            st.execute("INSERT INTO focus_sessions (id, taskId, minutes) VALUES ('fa', 'active', 25)")
        }
        return conn
    }

    private fun Connection.scalar(sql: String, vararg args: Any?): Int {
        prepareStatement(sql).use { ps ->
            args.forEachIndexed { index, value -> ps.setObject(index + 1, value) }
            ps.executeQuery().use { rs ->
                assertTrue(rs.next())
                return rs.getInt(1)
            }
        }
    }

    private fun Connection.strings(sql: String, vararg args: Any?): List<String> {
        val out = mutableListOf<String>()
        prepareStatement(sql).use { ps ->
            args.forEachIndexed { index, value -> ps.setObject(index + 1, value) }
            ps.executeQuery().use { rs ->
                while (rs.next()) out += rs.getString(1)
            }
        }
        return out
    }

    @Test
    fun softDeleteAndPermanentDeleteIsolation_usingRealSqlite() {
        openIsolationDb().use { conn ->
            val t1 = task("t1", checkIns = setOf("2026-12-18"))
            conn.createStatement().use { st ->
                st.execute("INSERT INTO tasks (id, name, deletedAt) VALUES ('t1', '任务一', NULL)")
            }
            // 软删除：UPDATE deletedAt，记录保留
            conn.prepareStatement("UPDATE tasks SET deletedAt = ? WHERE id = ?").use { ps ->
                ps.setLong(1, 1_000L)
                ps.setString(2, t1.id)
                ps.executeUpdate()
            }
            conn.createStatement().use { st ->
                st.execute("INSERT INTO check_ins (taskId, date) VALUES ('t1', '2026-12-18')")
                st.execute("INSERT INTO focus_sessions (id, taskId, minutes) VALUES ('f1', 't1', 30)")
            }
            // 正常列表只看到 active；回收站列表只看到 t1
            assertEquals(listOf("active"), conn.strings("SELECT id FROM tasks WHERE deletedAt IS NULL ORDER BY id ASC"))
            assertEquals(listOf("t1"), conn.strings("SELECT id FROM tasks WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC, id ASC"))
            // 正常专注记录只统计正常任务
            assertEquals(
                1,
                conn.scalar(
                    "SELECT COUNT(*) FROM focus_sessions fs INNER JOIN tasks t ON fs.taskId = t.id WHERE t.deletedAt IS NULL"
                )
            )
            // 恢复：deletedAt 置 NULL，打卡与专注记录完整保留
            conn.createStatement().use { st ->
                st.execute("UPDATE tasks SET deletedAt = NULL WHERE id = 't1'")
            }
            assertEquals(2, conn.scalar("SELECT COUNT(*) FROM tasks WHERE deletedAt IS NULL"))
            assertEquals(1, conn.scalar("SELECT COUNT(*) FROM check_ins WHERE taskId = 't1'"))
            assertEquals(1, conn.scalar("SELECT COUNT(*) FROM focus_sessions WHERE taskId = 't1'"))

            // 再次软删除 t1 与 t2；t2 也带上打卡与专注记录
            conn.createStatement().use { st ->
                st.execute("UPDATE tasks SET deletedAt = 2000 WHERE id = 't1'")
                st.execute("INSERT INTO tasks (id, name, deletedAt) VALUES ('t2', '任务二', 3000)")
                st.execute("INSERT INTO tasks (id, name, deletedAt) VALUES ('t3', '任务三', 1000)")
                st.execute("INSERT INTO check_ins (taskId, date) VALUES ('t2', '2026-12-19')")
                st.execute("INSERT INTO focus_sessions (id, taskId, minutes) VALUES ('f2', 't2', 40)")
            }

            // 单独永久删除带 deletedAt IS NOT NULL 保护：误传正常任务 id 不会删掉正常任务
            conn.prepareStatement("DELETE FROM tasks WHERE id = ? AND deletedAt IS NOT NULL").use { ps ->
                ps.setString(1, "active")
                assertEquals(0, ps.executeUpdate())
            }
            conn.prepareStatement("DELETE FROM tasks WHERE id = ? AND deletedAt IS NOT NULL").use { ps ->
                ps.setString(1, "t2")
                assertEquals(1, ps.executeUpdate())
            }
            // t2 的打卡与专注记录依赖外键自动级联清理
            assertEquals(0, conn.scalar("SELECT COUNT(*) FROM tasks WHERE id = 't2'"))
            assertEquals(0, conn.scalar("SELECT COUNT(*) FROM check_ins WHERE taskId = 't2'"))
            assertEquals(0, conn.scalar("SELECT COUNT(*) FROM focus_sessions WHERE taskId = 't2'"))
            // active 与 t1、t3 不受影响
            assertEquals(3, conn.scalar("SELECT COUNT(*) FROM tasks"))

            // 选择永久删除：只删选中的回收站任务，同样不碰正常任务
            conn.prepareStatement("DELETE FROM tasks WHERE id IN (?, ?) AND deletedAt IS NOT NULL").use { ps ->
                ps.setString(1, "active")
                ps.setString(2, "t1")
                assertEquals(1, ps.executeUpdate())
            }
            assertEquals(listOf("active", "t3"), conn.strings("SELECT id FROM tasks ORDER BY id ASC"))

            // 全部永久删除：仅清空回收站，正常任务保留
            conn.createStatement().use { st ->
                assertEquals(1, st.executeUpdate("DELETE FROM tasks WHERE deletedAt IS NOT NULL"))
            }
            assertEquals(listOf("active"), conn.strings("SELECT id FROM tasks"))
            assertEquals(0, conn.scalar("SELECT COUNT(*) FROM tasks WHERE deletedAt IS NOT NULL"))
            assertEquals(1, conn.scalar("SELECT COUNT(*) FROM check_ins WHERE taskId = 'active'"))
        }
    }

    // ---------- 4. BackupCodec schema 8：回收站任务往返、冲突去重与旧备份兼容 ----------

    @Test
    fun backupCodec_schema8_roundTripsTrashedTasksSeparately() {
        assertEquals(8, BackupCodec.SCHEMA_VERSION)
        val active = task(
            id = "active",
            name = "晨读",
            checkIns = setOf("2026-12-18")
        )
        val trashed = task(
            id = "trash1",
            name = "已删除任务",
            deletedAt = 1_797_718_200_000L,
            endDate = "2026-12-31",
            expireAction = ExpireAction.DELETE,
            checkIns = setOf("2026-12-17", "2026-12-18"),
            checkInRecords = mapOf(
                "2026-12-17" to CheckInRecord(date = "2026-12-17", count = 2, done = true, note = "状态不错"),
                "2026-12-18" to CheckInRecord(date = "2026-12-18", count = 1, done = true, note = null)
            )
        )
        // 回收站任务的专注记录也随备份保留（focusSessions 允许引用回收站 taskId）
        val focus = FocusSession(
            id = "f1",
            taskId = "trash1",
            date = "2026-12-17",
            minutes = 45,
            completedAt = 1_797_700_000_000L
        )
        val raw = BackupCodec.encode(
            tasks = listOf(active),
            countdowns = emptyList(),
            focusSessions = listOf(focus),
            appVersion = "0.9.2",
            exportedAt = Instant.parse("2026-12-19T06:00:00Z"),
            trashedTasks = listOf(trashed)
        )
        val root = JSONObject(raw)
        assertEquals(8, root.getInt("schemaVersion"))
        assertEquals("0.9.2", root.getString("appVersion"))

        val normalArray = root.getJSONArray("tasks")
        assertEquals(1, normalArray.length())
        assertEquals("active", normalArray.getJSONObject(0).getString("id"))
        assertFalse("正常任务数组不写 deletedAt", normalArray.getJSONObject(0).has("deletedAt"))

        val trashArray = root.getJSONArray("trashedTasks")
        assertEquals(1, trashArray.length())
        val trashJson = trashArray.getJSONObject(0)
        assertEquals("trash1", trashJson.getString("id"))
        assertEquals(1_797_718_200_000L, trashJson.getLong("deletedAt"))
        assertEquals(2, trashJson.getJSONArray("checkIns").length())
        assertEquals(2, trashJson.getJSONArray("checkInRecords").length())

        val decoded = BackupCodec.decode(raw)
        assertEquals(8, decoded.schemaVersion)
        assertEquals(listOf("active"), decoded.tasks.map { it.id })
        assertNull(decoded.tasks.single().deletedAt)
        val restoredTrash = decoded.trashedTasks.single()
        assertEquals("trash1", restoredTrash.id)
        assertEquals("已删除任务", restoredTrash.name)
        assertEquals(1_797_718_200_000L, restoredTrash.deletedAt)
        assertEquals("2026-12-31", restoredTrash.endDate)
        assertEquals(ExpireAction.DELETE, restoredTrash.expireAction)
        assertEquals(setOf("2026-12-17", "2026-12-18"), restoredTrash.checkIns)
        assertEquals("状态不错", restoredTrash.noteOn("2026-12-17"))
        assertEquals(2, restoredTrash.countOn("2026-12-17"))
        assertEquals(1, decoded.trashedTaskCount)
        assertEquals(3, decoded.checkInCount)
        assertEquals(listOf("trash1"), decoded.focusSessions.map { it.taskId })
    }

    @Test
    fun backupCodec_schema8_dedupesIdsAndSanitizesTrashedTasks() {
        val raw = """
            {
              "schemaVersion": 8,
              "appVersion": "0.9.2",
              "tasks": [
                {"id": "dup", "name": "正常优先", "createdDate": "2026-12-01"}
              ],
              "trashedTasks": [
                {"id": "dup", "name": "回收站重复", "createdDate": "2026-12-01", "deletedAt": 9999},
                {"id": "ok1", "name": " 合法一 ", "createdDate": "2026-12-01", "deletedAt": 2000},
                {"id": "ok2", "name": "合法二", "createdDate": "2026-12-01", "deletedAt": 5000},
                {"id": "missing", "name": "缺少删除时间", "createdDate": "2026-12-01"},
                {"id": "zero", "name": "非法时间", "createdDate": "2026-12-01", "deletedAt": 0},
                {"id": "blank", "name": "   ", "createdDate": "2026-12-01", "deletedAt": 3000}
              ]
            }
        """.trimIndent()
        val decoded = BackupCodec.decode(raw)
        assertEquals(listOf("dup"), decoded.tasks.map { it.id })
        assertEquals("正常优先", decoded.tasks.single().name)
        // 同 ID 以正常任务为准；缺 deletedAt / deletedAt<=0 / 名称为空全部丢弃；按删除时间降序
        assertEquals(listOf("ok2", "ok1"), decoded.trashedTasks.map { it.id })
        assertEquals("合法一", decoded.trashedTasks[1].name)
        assertEquals(2000L, decoded.trashedTasks[1].deletedAt)
        assertEquals(2, decoded.trashedTaskCount)
    }

    @Test
    fun backupCodec_schema1To7_defaultTrashedTasksToEmpty() {
        for (version in 1..7) {
            val raw = """{"schemaVersion":$version,"appVersion":"0.9.1","tasks":[],"countdowns":[]}"""
            val decoded = BackupCodec.decode(raw)
            assertEquals(version, decoded.schemaVersion)
            assertTrue("schema $version 旧备份应默认没有回收站任务", decoded.trashedTasks.isEmpty())
            assertEquals(0, decoded.trashedTaskCount)
        }
    }

    // ---------- 5. 重启后日程闹钟必须无条件重新注册 ----------

    @Test
    fun scheduleAlarms_restartWithSameTimestamp_stillRegistersAllDesired() {
        val previous = mapOf("a" to 1_000L, "b" to 2_000L, "old" to 9_000L)
        val desired = mapOf("a" to 1_000L, "b" to 2_000L, "c" to 3_000L)
        val toSchedule = ScheduleReminderRules.alarmsToSchedule(previous, desired)
        // 手机重启后 SharedPreferences 里时间戳没变，但系统闹钟已清空：所有 desired 条目都必须重新注册
        assertEquals(setOf("a" to 1_000L, "b" to 2_000L, "c" to 3_000L), toSchedule.toSet())
        assertEquals(3, toSchedule.size)
        // 只有失效的旧 id 才需要取消
        assertEquals(setOf("old"), ScheduleReminderRules.staleIds(previous.keys, desired.keys))
        // 无 desired 时不注册任何闹钟
        assertTrue(ScheduleReminderRules.alarmsToSchedule(previous, emptyMap()).isEmpty())
    }
}