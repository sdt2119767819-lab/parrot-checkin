package com.example.dakadaka.data.backup

import com.example.dakadaka.data.CheckInNote
import com.example.dakadaka.data.CheckInRecord
import com.example.dakadaka.data.CountdownEvent
import com.example.dakadaka.data.CountdownRepeat
import com.example.dakadaka.data.DateText
import com.example.dakadaka.data.ExpireAction
import com.example.dakadaka.data.FocusSession
import com.example.dakadaka.data.FrequencyType
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.QuickTemplate
import com.example.dakadaka.data.QuickTemplateCodec
import com.example.dakadaka.data.ReminderTime
import com.example.dakadaka.data.ScheduleItem
import com.example.dakadaka.data.SchedulePlan
import com.example.dakadaka.data.ScheduleRules
import com.example.dakadaka.data.TaskFrequency
import com.example.dakadaka.data.TaskIconCatalog
import com.example.dakadaka.data.TempTodo
import com.example.dakadaka.data.TempTodoRules
import com.example.dakadaka.data.TimeSlot
import com.example.dakadaka.data.TrashRules
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

class BackupFormatException(message: String) : Exception(message)

data class BackupPayload(
    val schemaVersion: Int,
    val appVersion: String,
    val exportedAt: String,
    val tasks: List<HabitTask>,
    val countdowns: List<CountdownEvent> = emptyList(),
    val focusSessions: List<FocusSession> = emptyList(),
    /** 自定义快捷方式；旧备份没有该字段时为 null，恢复时保持手机上现有快捷方式不变。 */
    val quickTemplates: List<QuickTemplate>? = null,
    /** 临时待办；旧备份没有该字段时为空列表（覆盖恢复会清空手机当前临时待办，可用回滚撤销）。 */
    val tempTodos: List<TempTodo> = emptyList(),
    /** v0.9.1 日程表（含条目）；旧备份没有该字段时为空列表（覆盖恢复会清空当前日程表，可用回滚撤销）。 */
    val schedulePlans: List<SchedulePlan> = emptyList(),
    /** v0.9.2 回收站任务（带 deletedAt 毫秒时间戳）；旧备份与 v0.9.1 备份没有该字段时为空列表。 */
    val trashedTasks: List<HabitTask> = emptyList()
) {
    val checkInCount: Int get() = tasks.sumOf { it.checkIns.size } + trashedTasks.sumOf { it.checkIns.size }
    val countdownCount: Int get() = countdowns.size
    val focusSessionCount: Int get() = focusSessions.size
    val quickTemplateCount: Int get() = quickTemplates?.size ?: 0
    val tempTodoCount: Int get() = tempTodos.size
    val schedulePlanCount: Int get() = schedulePlans.size
    val trashedTaskCount: Int get() = trashedTasks.size
}

/** 本地导出和导入共用的备份 JSON 格式。 */
object BackupCodec {

    /**
     * 4 新增打卡频率 / 每日目标 / 单日计次与随笔（checkInRecords）、番茄钟专注记录（focusSessions）；
     * 仍兼容读取 schemaVersion 1、2、3 的旧备份：
     * - 旧任务缺少频率字段时默认为每天、每日 1 次；
     * - 缺少 checkInRecords 时从 checkIns 自动构造 count=1、done=true 的记录；
     * - 缺少 focusSessions 时视为空列表。
     * schemaVersion 4 起在根对象新增可选的 quickTemplates（自定义快捷方式），旧版本 App 会忽略该字段。
     * schemaVersion 5 起任务新增 timeSlot（所属时段），打卡记录新增 skipped（请假标记）；
     * 读取 schemaVersion 1..4 的旧备份时缺省 timeSlot=ANYTIME、skipped=false。
     * schemaVersion 6 起根对象新增 tempTodos（临时待办）；读取旧备份时该字段缺省为空列表。
     * schemaVersion 7 起根对象新增 schedulePlans（日程表与条目）；读取 schemaVersion 1..6 旧备份时缺省为空列表。
     * schemaVersion 8 起根对象新增 trashedTasks（回收站任务，独立于 tasks）；读取 schemaVersion 1..7 旧备份时缺省为空列表。
     */
    const val SCHEMA_VERSION = 8
    const val MAX_COLOR_INDEX = 11
    const val MAX_BACKUP_CHARS = 2_000_000

    fun encode(tasks: List<HabitTask>, appVersion: String, exportedAt: Instant = Instant.now()): String =
        encode(tasks, emptyList(), emptyList(), appVersion, exportedAt)

    fun encode(
        tasks: List<HabitTask>,
        countdowns: List<CountdownEvent>,
        appVersion: String,
        exportedAt: Instant = Instant.now()
    ): String = encode(tasks, countdowns, emptyList(), appVersion, exportedAt)

    fun encode(
        tasks: List<HabitTask>,
        countdowns: List<CountdownEvent>,
        focusSessions: List<FocusSession>,
        appVersion: String,
        exportedAt: Instant = Instant.now(),
        quickTemplates: List<QuickTemplate> = emptyList(),
        tempTodos: List<TempTodo> = emptyList(),
        schedulePlans: List<SchedulePlan> = emptyList(),
        trashedTasks: List<HabitTask> = emptyList()
    ): String {
        val root = JSONObject()
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("appVersion", appVersion)
        root.put("exportedAt", exportedAt.toString())

        // 正常任务数组绝不混入回收站任务，也不写 deletedAt 字段
        root.put("tasks", encodeTaskArray(tasks, includeDeletedAt = false))
        // v8 新增：回收站任务独立成数组，复用任务序列化并附带 deletedAt 毫秒时间戳
        root.put("trashedTasks", encodeTaskArray(trashedTasks, includeDeletedAt = true))

        val countdownArray = JSONArray()
        countdowns.forEach { event ->
            val obj = JSONObject()
            obj.put("id", event.id)
            obj.put("title", event.title)
            obj.put("anchorDate", event.anchorDate)
            obj.put("repeat", event.repeat.name)
            obj.put("colorIndex", event.colorIndex)
            obj.put("sortOrder", event.sortOrder)
            countdownArray.put(obj)
        }
        root.put("countdowns", countdownArray)

        val focusArray = JSONArray()
        focusSessions.forEach { session ->
            val obj = JSONObject()
            obj.put("id", session.id)
            obj.put("taskId", session.taskId)
            obj.put("date", session.date)
            obj.put("minutes", session.minutes)
            obj.put("completedAt", session.completedAt)
            focusArray.put(obj)
        }
        root.put("focusSessions", focusArray)

        val templateArray = JSONArray()
        QuickTemplateCodec.sanitizeAll(quickTemplates).forEach { template ->
            val obj = JSONObject()
            obj.put("id", template.id)
            obj.put("name", template.name)
            obj.put("emoji", template.emoji)
            obj.put("colorIndex", template.colorIndex)
            templateArray.put(obj)
        }
        root.put("quickTemplates", templateArray)

        val tempTodoArray = JSONArray()
        TempTodoRules.sanitizeAll(tempTodos).forEach { todo ->
            val obj = JSONObject()
            obj.put("id", todo.id)
            obj.put("content", todo.content)
            obj.put("createdDate", todo.createdDate)
            obj.put("reminderTime", todo.reminderTime ?: JSONObject.NULL)
            obj.put("note", todo.note ?: JSONObject.NULL)
            obj.put("done", todo.done)
            obj.put("sortOrder", todo.sortOrder)
            tempTodoArray.put(obj)
        }
        root.put("tempTodos", tempTodoArray)

        // v7 新增 schedulePlans：每张表内嵌 items 数组，导出前统一清洗一次
        val schedulePlanArray = JSONArray()
        ScheduleRules.sanitizePlans(schedulePlans).forEach { plan ->
            val planObj = JSONObject()
            planObj.put("id", plan.id)
            planObj.put("name", plan.name)
            planObj.put("sortOrder", plan.sortOrder)
            planObj.put("isActive", plan.isActive)
            val itemArray = JSONArray()
            ScheduleRules.sortItems(plan.items).forEach { item ->
                val itemObj = JSONObject()
                itemObj.put("id", item.id)
                itemObj.put("planId", item.planId)
                itemObj.put("title", item.title)
                itemObj.put("startTime", item.startTime)
                itemObj.put("endTime", item.endTime ?: JSONObject.NULL)
                itemObj.put("note", item.note ?: JSONObject.NULL)
                itemObj.put("colorIndex", item.colorIndex)
                itemObj.put("remindEnabled", item.remindEnabled)
                itemArray.put(itemObj)
            }
            planObj.put("items", itemArray)
            schedulePlanArray.put(planObj)
        }
        root.put("schedulePlans", schedulePlanArray)
        return root.toString(2)
    }

    /** 正常任务与回收站任务共用同一套序列化逻辑；仅回收站数组附带 deletedAt。 */
    private fun encodeTaskArray(tasks: List<HabitTask>, includeDeletedAt: Boolean): JSONArray {
        val taskArray = JSONArray()
        tasks.forEach { task ->
            val obj = JSONObject()
            obj.put("id", task.id)
            obj.put("name", task.name)
            obj.put("emoji", task.emoji)
            obj.put("colorIndex", task.colorIndex)
            obj.put("createdDate", task.createdDate)
            obj.put("sortOrder", task.sortOrder)
            obj.put("reminderTime", task.reminderTime ?: JSONObject.NULL)
            obj.put("reminderMessage", task.reminderMessage ?: JSONObject.NULL)
            obj.put("paused", task.paused)
            obj.put("endDate", task.endDate ?: JSONObject.NULL)
            obj.put("expireAction", task.expireAction.name)
            obj.put("frequencyType", task.frequencyType.name)
            obj.put("frequencyValue", TaskFrequency.sanitizeValue(task.frequencyType, task.frequencyValue))
            obj.put("dailyTarget", task.dailyTarget.coerceIn(1, TaskFrequency.MAX_DAILY_TARGET))
            obj.put("timeSlot", task.timeSlot.name)
            if (includeDeletedAt) {
                obj.put("deletedAt", task.deletedAt ?: JSONObject.NULL)
            }
            val dates = JSONArray()
            task.checkIns.sorted().forEach { dates.put(it) }
            obj.put("checkIns", dates)
            val records = JSONArray()
            // 直接遍历 allRecords()，兼容只有 checkIns 的旧任务，也保证 checkIns 与记录始终一致；
            // 注意保留 done == false && skipped == true 的请假记录
            task.allRecords().sortedBy { it.date }.forEach { record ->
                val rec = JSONObject()
                rec.put("date", record.date)
                rec.put("count", record.count.coerceAtLeast(0))
                rec.put("done", record.done)
                rec.put("note", record.note ?: JSONObject.NULL)
                rec.put("skipped", record.skipped && !record.done)
                records.put(rec)
            }
            obj.put("checkInRecords", records)
            taskArray.put(obj)
        }
        return taskArray
    }

    /** 解析并校验备份文件；格式不对或版本过新会抛出 [BackupFormatException]。 */
    fun decode(raw: String): BackupPayload {
        if (raw.isBlank()) throw BackupFormatException("备份文件是空的")
        if (raw.length > MAX_BACKUP_CHARS) throw BackupFormatException("备份文件过大，无法识别")

        val root = try {
            JSONObject(raw)
        } catch (_: Exception) {
            throw BackupFormatException("备份文件格式不正确")
        }

        val schemaVersion = root.optInt("schemaVersion", -1)
        if (schemaVersion <= 0) throw BackupFormatException("缺少备份格式版本号")
        if (schemaVersion > SCHEMA_VERSION) {
            throw BackupFormatException("备份文件来自更新版本的 App，请先升级")
        }

        val taskArray = root.optJSONArray("tasks")
            ?: throw BackupFormatException("备份文件里没有任务数据")

        val fallbackCreated = DateText.key(DateText.today())
        val result = mutableListOf<HabitTask>()
        val seenIds = mutableSetOf<String>()
        for (i in 0 until taskArray.length()) {
            val obj = taskArray.optJSONObject(i) ?: continue
            val task = decodeTaskObject(
                obj = obj,
                seenIds = seenIds,
                fallbackCreated = fallbackCreated,
                fallbackSortOrder = result.size,
                isTrash = false
            ) ?: continue
            result += task
        }

        // v8 回收站任务：与正常 tasks 共用去重集合，同一 id 以正常任务为准
        val trashedResult = mutableListOf<HabitTask>()
        val trashedArray = root.optJSONArray("trashedTasks")
        if (trashedArray != null) {
            for (i in 0 until trashedArray.length()) {
                val obj = trashedArray.optJSONObject(i) ?: continue
                val task = decodeTaskObject(
                    obj = obj,
                    seenIds = seenIds,
                    fallbackCreated = fallbackCreated,
                    fallbackSortOrder = trashedResult.size,
                    isTrash = true
                ) ?: continue
                trashedResult += task
            }
        }
        val trashedTasks = TrashRules.sortByDeletedAtDesc(trashedResult)

        val countdowns = mutableListOf<CountdownEvent>()
        val countdownArray = root.optJSONArray("countdowns")
        val seenCountdownIds = mutableSetOf<String>()
        if (countdownArray != null) {
            for (i in 0 until countdownArray.length()) {
                val obj = countdownArray.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val title = obj.optString("title").trim()
                val anchor = obj.optString("anchorDate")
                if (id.isEmpty() || title.isEmpty() || !seenCountdownIds.add(id)) continue
                if (DateText.parse(anchor) == null) continue
                countdowns += CountdownEvent(
                    id = id,
                    title = title.take(40),
                    anchorDate = anchor,
                    repeat = CountdownRepeat.fromStorage(obj.optString("repeat")),
                    colorIndex = obj.optInt("colorIndex", 0).coerceIn(0, MAX_COLOR_INDEX),
                    sortOrder = obj.optInt("sortOrder", countdowns.size)
                )
            }
        }

        val focusSessions = mutableListOf<FocusSession>()
        val focusArray = root.optJSONArray("focusSessions")
        val seenFocusIds = mutableSetOf<String>()
        if (focusArray != null) {
            for (i in 0 until focusArray.length()) {
                val obj = focusArray.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val taskId = obj.optString("taskId").trim()
                val date = obj.optString("date")
                val minutes = obj.optInt("minutes", 0)
                if (id.isEmpty() || !seenFocusIds.add(id)) continue
                if (taskId.isEmpty() || taskId !in seenIds) continue
                if (DateText.parse(date) == null) continue
                if (minutes <= 0) continue
                focusSessions += FocusSession(
                    id = id,
                    taskId = taskId,
                    date = date,
                    minutes = minutes,
                    completedAt = obj.optLong("completedAt", 0L)
                )
            }
        }

        val exportedAt = root.optString("exportedAt").takeIf { it.isNotBlank() } ?: ""
        val appVersion = root.optString("appVersion").takeIf { it.isNotBlank() } ?: "未知"
        // 没有 quickTemplates 字段说明是旧备份：返回 null，恢复时不动手机上已有的快捷方式
        val quickTemplates = root.optJSONArray("quickTemplates")?.let { QuickTemplateCodec.decodeArray(it) }

        // v6 新增临时待办；旧备份没有该字段时按空列表处理
        val tempTodos = mutableListOf<TempTodo>()
        val seenTempTodoIds = mutableSetOf<String>()
        val tempTodoArray = root.optJSONArray("tempTodos")
        if (tempTodoArray != null) {
            for (i in 0 until tempTodoArray.length()) {
                val obj = tempTodoArray.optJSONObject(i) ?: continue
                val reminderRaw = if (obj.isNull("reminderTime")) null else obj.optString("reminderTime")
                val noteRaw = if (obj.isNull("note")) null else obj.optString("note")
                val clean = TempTodoRules.sanitize(
                    TempTodo(
                        id = obj.optString("id"),
                        content = obj.optString("content"),
                        createdDate = obj.optString("createdDate"),
                        reminderTime = reminderRaw,
                        note = noteRaw,
                        done = obj.optBoolean("done", false),
                        sortOrder = obj.optInt("sortOrder", tempTodos.size)
                    )
                ) ?: continue
                if (seenTempTodoIds.add(clean.id)) tempTodos += clean
            }
        }

        // v7 新增日程表；旧备份没有该字段时按空列表处理
        val rawSchedulePlans = mutableListOf<SchedulePlan>()
        val schedulePlanArray = root.optJSONArray("schedulePlans")
        if (schedulePlanArray != null) {
            for (i in 0 until schedulePlanArray.length()) {
                val planObj = schedulePlanArray.optJSONObject(i) ?: continue
                val planId = planObj.optString("id").trim()
                val rawItems = mutableListOf<ScheduleItem>()
                val itemsArray = planObj.optJSONArray("items")
                if (itemsArray != null) {
                    for (j in 0 until itemsArray.length()) {
                        val itemObj = itemsArray.optJSONObject(j) ?: continue
                        val endRaw = if (itemObj.isNull("endTime")) null else itemObj.optString("endTime")
                        val noteRaw = if (itemObj.isNull("note")) null else itemObj.optString("note")
                        rawItems += ScheduleItem(
                            id = itemObj.optString("id"),
                            // 条目归属始终以所在表为准，忽略被改脏的 planId
                            planId = planId,
                            title = itemObj.optString("title"),
                            startTime = itemObj.optString("startTime"),
                            endTime = endRaw,
                            note = noteRaw,
                            colorIndex = itemObj.optInt("colorIndex", 0),
                            remindEnabled = itemObj.optBoolean("remindEnabled", false)
                        )
                    }
                }
                rawSchedulePlans += SchedulePlan(
                    id = planId,
                    name = planObj.optString("name"),
                    sortOrder = planObj.optInt("sortOrder", rawSchedulePlans.size),
                    isActive = planObj.optBoolean("isActive", false),
                    items = rawItems
                )
            }
        }
        val schedulePlans = ScheduleRules.sanitizePlans(rawSchedulePlans)

        return BackupPayload(
            schemaVersion = schemaVersion,
            appVersion = appVersion,
            exportedAt = exportedAt,
            tasks = result,
            countdowns = countdowns,
            focusSessions = focusSessions,
            quickTemplates = quickTemplates,
            tempTodos = tempTodos,
            schedulePlans = schedulePlans,
            trashedTasks = trashedTasks
        )
    }

    /**
     * 单个任务的 JSON 解析与清洗，正常任务与回收站任务共用：
     * - isTrash=false 时忽略 deletedAt，强制当作正常任务；
     * - isTrash=true 时要求 deletedAt 为正毫秒时间戳，缺失或非法直接丢弃，避免脏数据混入正常区。
     */
    private fun decodeTaskObject(
        obj: JSONObject,
        seenIds: MutableSet<String>,
        fallbackCreated: String,
        fallbackSortOrder: Int,
        isTrash: Boolean
    ): HabitTask? {
        val id = obj.optString("id").trim()
        val name = obj.optString("name").trim()
        if (id.isEmpty() || name.isEmpty() || !seenIds.add(id)) return null

        val deletedAt = if (isTrash) {
            if (!obj.has("deletedAt") || obj.isNull("deletedAt")) return null
            val raw = obj.optLong("deletedAt", -1L)
            if (raw <= 0L) return null
            raw
        } else {
            null
        }

        val dates = mutableSetOf<String>()
        val dateArray = obj.optJSONArray("checkIns")
        if (dateArray != null) {
            for (j in 0 until dateArray.length()) {
                val date = dateArray.optString(j)
                if (DateText.parse(date) != null) dates.add(date)
            }
        }

        val recordsMap = LinkedHashMap<String, CheckInRecord>()
        val recordsArray = obj.optJSONArray("checkInRecords")
        if (recordsArray != null) {
            for (j in 0 until recordsArray.length()) {
                val rec = recordsArray.optJSONObject(j) ?: continue
                val date = rec.optString("date")
                if (DateText.parse(date) == null) continue
                val count = rec.optInt("count", 1).coerceAtLeast(0)
                val done = rec.optBoolean("done", count > 0)
                val noteRaw = if (rec.isNull("note")) null else rec.optString("note")
                // done 与 skipped 互斥：已达标时忽略 skipped
                val skipped = !done && rec.optBoolean("skipped", false)
                recordsMap[date] = CheckInRecord(
                    date = date,
                    count = count,
                    done = done,
                    note = CheckInNote.normalize(noteRaw),
                    skipped = skipped
                )
            }
            // 以记录里的 done 为准同步 checkIns，兼容只写 checkIns 的旧格式
            recordsMap.values.forEach { record ->
                if (record.done) dates.add(record.date) else dates.remove(record.date)
            }
        } else {
            // 旧版本备份：没有 checkInRecords，按 checkIns 自动构造 count=1、done=true
            dates.forEach { date ->
                recordsMap[date] = CheckInRecord(date = date, count = 1, done = true, note = null)
            }
        }

        val created = obj.optString("createdDate")
            .takeIf { DateText.parse(it) != null }
            ?: fallbackCreated
        val rawEmoji = obj.optString("emoji").ifBlank { "✅" }
        val colorIndex = obj.optInt("colorIndex", 0).coerceIn(0, MAX_COLOR_INDEX)
        val reminderRaw = if (obj.isNull("reminderTime")) null else obj.optString("reminderTime")
        val reminderTime = ReminderTime.normalize(reminderRaw)
        val reminderMessageRaw = if (obj.isNull("reminderMessage")) null else obj.optString("reminderMessage")
        val paused = obj.optBoolean("paused", false)
        val sortOrder = obj.optInt("sortOrder", fallbackSortOrder)
        val endDate = if (obj.isNull("endDate")) {
            null
        } else {
            obj.optString("endDate").takeIf { DateText.parse(it) != null }
        }
        val expireAction = if (endDate == null) {
            ExpireAction.ARCHIVE
        } else {
            ExpireAction.fromStorage(obj.optString("expireAction"))
        }
        val frequencyType = FrequencyType.fromStorage(obj.optString("frequencyType"))
        val defaultFrequencyValue =
            if (frequencyType == FrequencyType.WEEKLY_QUOTA) 3 else TaskFrequency.ALL_DAYS_MASK
        val frequencyValue = TaskFrequency.sanitizeValue(
            frequencyType,
            obj.optInt("frequencyValue", defaultFrequencyValue)
        )
        val dailyTarget = obj.optInt("dailyTarget", 1).coerceIn(1, TaskFrequency.MAX_DAILY_TARGET)

        return HabitTask(
            id = id,
            name = name.take(40),
            // v0.9.0：合法 `"icon:<key>"` 图标 ID 原样放行，绝不被 16 字符上限截断；老 Emoji 继续原样保留
            emoji = if (TaskIconCatalog.isPresetIcon(rawEmoji)) rawEmoji.trim() else rawEmoji.take(16),
            colorIndex = colorIndex,
            createdDate = created,
            checkIns = dates,
            sortOrder = sortOrder,
            reminderTime = reminderTime,
            reminderMessage = if (reminderTime == null) null else ReminderTime.normalizeMessage(reminderMessageRaw),
            paused = paused,
            endDate = endDate,
            expireAction = expireAction,
            frequencyType = frequencyType,
            frequencyValue = frequencyValue,
            dailyTarget = dailyTarget,
            checkInRecords = recordsMap,
            timeSlot = TimeSlot.fromStorage(obj.optString("timeSlot")),
            deletedAt = deletedAt
        )
    }
}