package com.example.dakadaka

import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.dakadaka.data.local.DakaDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.sql.Connection
import java.sql.DriverManager

/**
 * 数据库迁移校验：用内存 SQLite 执行真实迁移 SQL，确认从旧表结构升级后
 * 新列存在、默认值正确、旧数据不丢。
 */
class MigrationTest {

    private fun connect(): Connection = DriverManager.getConnection("jdbc:sqlite::memory:")

    /** 把 MIGRATION 收到的 execSQL 转发给 JDBC 连接；其余不用的接口方法不触发。 */
    private fun Connection.asSupportDb(): SupportSQLiteDatabase {
        val connection = this
        return Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            when (method.name) {
                "execSQL" -> {
                    val sql = args?.firstOrNull() as? String
                        ?: error("unsupported execSQL args: ${args?.toList()}")
                    require(args.size == 1) { "bind args not expected in migration SQL" }
                    connection.createStatement().use { it.execute(sql) }
                    null
                }
                "toString" -> "JdbcSupportSqliteDatabase"
                "hashCode" -> System.identityHashCode(connection)
                "equals" -> args?.firstOrNull() === connection
                else -> error("unexpected database call: ${method.name}")
            }
        } as SupportSQLiteDatabase
    }

    private fun Connection.columnsOf(table: String): Map<String, Pair<Boolean, String?>> {
        val columns = mutableMapOf<String, Pair<Boolean, String?>>()
        createStatement().use { st ->
            st.executeQuery("PRAGMA table_info($table)").use { rs ->
                while (rs.next()) {
                    val name = rs.getString("name")
                    val notNull = rs.getInt("notnull") == 1
                    val defaultValue = rs.getString("dflt_value")
                    columns[name] = notNull to defaultValue
                }
            }
        }
        return columns
    }

    @Test
    fun migrations_v1ToV9_preserveDataAndAddColumnsWithDefaults() {
        connect().use { conn ->
            conn.createStatement().use { st ->
                // v1 表结构：没有 reminderTime / reminderMessage / paused / endDate / expireAction / 频率字段
                st.execute(
                    """
                    CREATE TABLE tasks (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        emoji TEXT NOT NULL,
                        colorIndex INTEGER NOT NULL,
                        createdDate TEXT NOT NULL,
                        sortOrder INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                // v1 的 check_ins 只有 taskId + date
                st.execute(
                    """
                    CREATE TABLE check_ins (
                        taskId TEXT NOT NULL,
                        date TEXT NOT NULL,
                        PRIMARY KEY(taskId, date),
                        FOREIGN KEY(taskId) REFERENCES tasks(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                st.execute(
                    "INSERT INTO tasks (id, name, emoji, colorIndex, createdDate, sortOrder) " +
                        "VALUES ('t1', '喝水', '💧', 1, '2026-12-01', 0)"
                )
                st.execute("INSERT INTO check_ins (taskId, date) VALUES ('t1', '2026-12-01')")
            }

            val migrations = DakaDatabase.migrations().sortedBy { it.endVersion }
            assertEquals(listOf(1, 2, 3, 4, 5, 6, 7, 8), migrations.map { it.startVersion })
            assertEquals(listOf(2, 3, 4, 5, 6, 7, 8, 9), migrations.map { it.endVersion })
            val db = conn.asSupportDb()
            migrations.forEach { it.migrate(db) }

            val columns = conn.columnsOf("tasks")
            assertEquals(false to null, columns["reminderTime"])
            assertEquals(false to null, columns["reminderMessage"])
            assertEquals(true to "0", columns["paused"])
            assertEquals(false to null, columns["endDate"])
            assertEquals(true to "'ARCHIVE'", columns["expireAction"])
            assertEquals(true to "'DAILY'", columns["frequencyType"])
            assertEquals(true to "127", columns["frequencyValue"])
            assertEquals(true to "1", columns["dailyTarget"])
            // v6 任务新增所属时段，旧任务默认「随时」（ANYTIME）
            assertEquals(true to "'ANYTIME'", columns["timeSlot"])
            // v9 任务新增软删除时间戳：可空，老任务默认 NULL（即正常任务）
            assertEquals(false to null, columns["deletedAt"])

            conn.createStatement().use { st ->
                st.executeQuery(
                    "SELECT name, reminderTime, reminderMessage, paused, endDate, expireAction, " +
                        "frequencyType, frequencyValue, dailyTarget, timeSlot, deletedAt FROM tasks WHERE id = 't1'"
                ).use { rs ->
                    assertTrue(rs.next())
                    assertEquals("喝水", rs.getString("name"))
                    assertNull(rs.getString("reminderTime"))
                    assertNull(rs.getString("reminderMessage"))
                    assertEquals(0, rs.getInt("paused"))
                    assertNull(rs.getString("endDate"))
                    assertEquals("ARCHIVE", rs.getString("expireAction"))
                    assertEquals("DAILY", rs.getString("frequencyType"))
                    assertEquals(127, rs.getInt("frequencyValue"))
                    assertEquals(1, rs.getInt("dailyTarget"))
                    assertEquals("ANYTIME", rs.getString("timeSlot"))
                    assertNull(rs.getString("deletedAt"))
                }
            }

            // v5 打卡记录新增 count / done / note，v6 再新增 skipped（请假标记），旧记录默认 0
            val checkInColumns = conn.columnsOf("check_ins")
            assertEquals(true to "1", checkInColumns["count"])
            assertEquals(true to "1", checkInColumns["done"])
            assertEquals(false to null, checkInColumns["note"])
            assertEquals(true to "0", checkInColumns["skipped"])
            conn.createStatement().use { st ->
                st.executeQuery("SELECT date, count, done, note, skipped FROM check_ins WHERE taskId = 't1'").use { rs ->
                    assertTrue(rs.next())
                    assertEquals("2026-12-01", rs.getString("date"))
                    assertEquals(1, rs.getInt("count"))
                    assertEquals(1, rs.getInt("done"))
                    assertNull(rs.getString("note"))
                    assertEquals(0, rs.getInt("skipped"))
                }
            }

            // v4 新建的倒数日表可用
            val countdownColumns = conn.columnsOf("countdowns").keys
            assertEquals(
                setOf("id", "title", "anchorDate", "repeat", "colorIndex", "sortOrder"),
                countdownColumns
            )
            conn.createStatement().use { st ->
                st.execute(
                    "INSERT INTO countdowns (id, title, anchorDate, repeat, colorIndex, sortOrder) " +
                        "VALUES ('c1', '考研', '2026-12-21', 'NONE', 0, 0)"
                )
                st.executeQuery("SELECT title FROM countdowns WHERE id = 'c1'").use { rs ->
                    assertTrue(rs.next())
                    assertEquals("考研", rs.getString("title"))
                }
            }

            // v5 番茄钟专注记录表可用，且外键引用任务
            val focusColumns = conn.columnsOf("focus_sessions").keys
            assertEquals(
                setOf("id", "taskId", "date", "minutes", "completedAt"),
                focusColumns
            )
            conn.createStatement().use { st ->
                st.execute(
                    "INSERT INTO focus_sessions (id, taskId, date, minutes, completedAt) " +
                        "VALUES ('f1', 't1', '2026-12-18', 25, 1797579900000)"
                )
                st.executeQuery("SELECT taskId, minutes FROM focus_sessions WHERE id = 'f1'").use { rs ->
                    assertTrue(rs.next())
                    assertEquals("t1", rs.getString("taskId"))
                    assertEquals(25, rs.getInt("minutes"))
                }
            }

            // v7 新增独立临时待办表：可选提醒时间与备注可空，其余字段非空
            val tempTodoColumns = conn.columnsOf("temp_todos")
            assertEquals(
                setOf("id", "content", "createdDate", "reminderTime", "note", "done", "sortOrder"),
                tempTodoColumns.keys
            )
            assertEquals(true to null, tempTodoColumns["id"])
            assertEquals(true to null, tempTodoColumns["content"])
            assertEquals(true to null, tempTodoColumns["createdDate"])
            assertEquals(false to null, tempTodoColumns["reminderTime"])
            assertEquals(false to null, tempTodoColumns["note"])
            assertEquals(true to null, tempTodoColumns["done"])
            assertEquals(true to null, tempTodoColumns["sortOrder"])
            conn.createStatement().use { st ->
                st.execute(
                    "INSERT INTO temp_todos (id, content, createdDate, reminderTime, note, done, sortOrder) " +
                        "VALUES ('tt1', '取快递', '2026-12-19', '09:30', '带取件码', 0, 0)"
                )
                st.executeQuery(
                    "SELECT content, createdDate, reminderTime, note, done, sortOrder " +
                        "FROM temp_todos WHERE id = 'tt1'"
                ).use { rs ->
                    assertTrue(rs.next())
                    assertEquals("取快递", rs.getString("content"))
                    assertEquals("2026-12-19", rs.getString("createdDate"))
                    assertEquals("09:30", rs.getString("reminderTime"))
                    assertEquals("带取件码", rs.getString("note"))
                    assertEquals(0, rs.getInt("done"))
                    assertEquals(0, rs.getInt("sortOrder"))
                }
            }

            // v8 新增日程表与日程条目两张表：字段非空约束、外键级联删除与 planId 索引
            val planColumns = conn.columnsOf("schedule_plans")
            assertEquals(setOf("id", "name", "sortOrder", "isActive"), planColumns.keys)
            assertEquals(true to null, planColumns["id"])
            assertEquals(true to null, planColumns["name"])
            assertEquals(true to null, planColumns["sortOrder"])
            assertEquals(true to null, planColumns["isActive"])
            assertEquals(4, planColumns.values.count { it.first })

            val itemColumns = conn.columnsOf("schedule_items")
            assertEquals(
                setOf(
                    "id", "planId", "title", "startTime", "endTime", "note",
                    "colorIndex", "remindEnabled"
                ),
                itemColumns.keys
            )
            assertEquals(true to null, itemColumns["id"])
            assertEquals(true to null, itemColumns["planId"])
            assertEquals(true to null, itemColumns["title"])
            assertEquals(true to null, itemColumns["startTime"])
            assertEquals(false to null, itemColumns["endTime"])
            assertEquals(false to null, itemColumns["note"])
            assertEquals(true to null, itemColumns["colorIndex"])
            assertEquals(true to null, itemColumns["remindEnabled"])

            conn.createStatement().use { st ->
                st.executeQuery(
                    "SELECT name FROM sqlite_master WHERE type = 'index' AND name = 'index_schedule_items_planId'"
                ).use { rs ->
                    assertTrue("planId 索引应随迁移创建", rs.next())
                    assertEquals("index_schedule_items_planId", rs.getString("name"))
                }
                st.executeQuery("PRAGMA foreign_key_list(schedule_items)").use { rs ->
                    assertTrue("schedule_items 应有外键引用 schedule_plans", rs.next())
                    assertEquals("schedule_plans", rs.getString("table"))
                    assertEquals("planId", rs.getString("from"))
                    assertEquals("id", rs.getString("to"))
                    assertEquals("CASCADE", rs.getString("on_delete"))
                }
            }

            conn.createStatement().use { st ->
                st.execute("PRAGMA foreign_keys = ON")
                st.execute(
                    "INSERT INTO schedule_plans (id, name, sortOrder, isActive) " +
                        "VALUES ('p1', '工作日', 0, 1)"
                )
                st.execute(
                    "INSERT INTO schedule_items (id, planId, title, startTime, endTime, note, colorIndex, remindEnabled) " +
                        "VALUES ('si1', 'p1', '晨间学习', '09:00', '10:00', '背单词', 2, 1)"
                )
                st.executeQuery(
                    "SELECT planId, title, startTime, endTime, note, colorIndex, remindEnabled " +
                        "FROM schedule_items WHERE id = 'si1'"
                ).use { rs ->
                    assertTrue(rs.next())
                    assertEquals("p1", rs.getString("planId"))
                    assertEquals("晨间学习", rs.getString("title"))
                    assertEquals("09:00", rs.getString("startTime"))
                    assertEquals("10:00", rs.getString("endTime"))
                    assertEquals("背单词", rs.getString("note"))
                    assertEquals(2, rs.getInt("colorIndex"))
                    assertEquals(1, rs.getInt("remindEnabled"))
                }
                // 删除日程表应级联删除表内条目
                st.execute("DELETE FROM schedule_plans WHERE id = 'p1'")
                st.executeQuery("SELECT COUNT(*) FROM schedule_items WHERE planId = 'p1'").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(0, rs.getInt(1))
                }
                // 重新开启外键校验后，插入不存在的 planId 应失败
                var rejected = false
                try {
                    st.execute(
                        "INSERT INTO schedule_items (id, planId, title, startTime, colorIndex, remindEnabled) " +
                            "VALUES ('si2', 'missing', '孤儿条', '08:00', 0, 0)"
                    )
                } catch (_: Exception) {
                    rejected = true
                }
                assertTrue("不存在的 planId 应被外键拒绝", rejected)
            }
        }
    }
}