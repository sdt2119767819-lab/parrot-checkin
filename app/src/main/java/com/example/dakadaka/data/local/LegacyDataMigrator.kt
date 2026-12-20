package com.example.dakadaka.data.local

import android.content.Context
import androidx.core.content.edit
import com.example.dakadaka.data.DateText
import com.example.dakadaka.data.HabitTask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** 解析 v1.0 存在 SharedPreferences 里的 JSON 任务数据。 */
object LegacyDataCodec {
    const val PREFS_NAME = "checkin_data"
    const val KEY_TASKS = "tasks_json"

    fun parse(raw: String?): List<HabitTask> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<HabitTask>()
            val seenIds = mutableSetOf<String>()
            for (i in 0 until array.length()) {
                val obj: JSONObject = array.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val name = obj.optString("name")
                if (id.isBlank() || name.isBlank() || !seenIds.add(id)) continue

                val dates = mutableSetOf<String>()
                val dateArray = obj.optJSONArray("checkIns")
                if (dateArray != null) {
                    for (j in 0 until dateArray.length()) {
                        val date = dateArray.optString(j)
                        if (DateText.parse(date) != null) dates.add(date)
                    }
                }

                val created = obj.optString("createdDate")
                    .takeIf { DateText.parse(it) != null }
                    ?: DateText.key(DateText.today())

                result += HabitTask(
                    id = id,
                    name = name,
                    emoji = obj.optString("emoji").ifBlank { "✅" },
                    colorIndex = obj.optInt("colorIndex", 0).coerceAtLeast(0),
                    createdDate = created,
                    checkIns = dates,
                    sortOrder = result.size
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }
}

/**
 * 把 v1.0 的旧数据一次性搬进 Room。
 * 只有旧数据解析/写入成功后才清除旧键；写入失败会保留旧数据，下次启动再试。
 */
class LegacyDataMigrator(
    context: Context,
    private val dao: TaskDao
) {
    private val appContext = context.applicationContext

    suspend fun migrateIfNeeded() = withContext(Dispatchers.IO) {
        val prefs = appContext.getSharedPreferences(LegacyDataCodec.PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(LegacyDataCodec.KEY_TASKS, null) ?: return@withContext

        val ok = runCatching {
            // 只有数据库为空时才导入，避免覆盖新版本里已经产生的数据
            if (dao.countTasks() == 0) {
                LegacyDataCodec.parse(raw).forEach { task ->
                    dao.insertTaskWithCheckIns(
                        task = TaskEntity(
                            id = task.id,
                            name = task.name,
                            emoji = task.emoji,
                            colorIndex = task.colorIndex,
                            createdDate = task.createdDate,
                            sortOrder = task.sortOrder
                        ),
                        checkIns = task.checkIns.sorted().map { CheckInEntity(task.id, it) }
                    )
                }
            }
        }.isSuccess

        if (ok) {
            prefs.edit { remove(LegacyDataCodec.KEY_TASKS) }
        }
    }
}