package com.example.dakadaka.data

import android.content.Context
import androidx.room.withTransaction
import com.example.dakadaka.data.local.CheckInEntity
import com.example.dakadaka.data.local.CountdownDao
import com.example.dakadaka.data.local.CountdownEntity
import com.example.dakadaka.data.local.DakaDatabase
import com.example.dakadaka.data.local.FocusDao
import com.example.dakadaka.data.local.FocusSessionEntity
import com.example.dakadaka.data.local.LegacyDataMigrator
import com.example.dakadaka.data.local.ScheduleDao
import com.example.dakadaka.data.local.ScheduleItemEntity
import com.example.dakadaka.data.local.SchedulePlanEntity
import com.example.dakadaka.data.local.SchedulePlanWithItems
import com.example.dakadaka.data.local.TaskDao
import com.example.dakadaka.data.local.TaskEntity
import com.example.dakadaka.data.local.TaskWithCheckIns
import com.example.dakadaka.data.local.TempTodoDao
import com.example.dakadaka.data.local.TempTodoEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.util.UUID

/**
 * 数据仓库接口：UI / ViewModel 只依赖这个接口，不关心底层是 Room 还是别的实现。
 */
interface CheckInRepository {
    /** 按用户排序后的正常任务列表（已排除回收站），数据变化时自动推送新值。 */
    val tasks: Flow<List<HabitTask>>

    /** v0.9.2 回收站任务（按删除时间降序，最近删除的最前）。 */
    val trashedTasks: Flow<List<HabitTask>>

    /** 倒数日列表（按创建顺序）。 */
    val countdowns: Flow<List<CountdownEvent>>

    /** 番茄钟专注记录（按完成时间顺序）。 */
    val focusSessions: Flow<List<FocusSession>>

    /** 临时待办（新建的排在最上方）；独立于打卡任务，不参与每日重置与统计。 */
    val tempTodos: Flow<List<TempTodo>>

    /** v0.9.1 日程表列表（按 sortOrder 排序，每张表内含按时间排序的条目）。 */
    val schedulePlans: Flow<List<SchedulePlan>>

    suspend fun addTask(input: TaskEditInput): HabitTask?

    suspend fun updateTask(id: String, input: TaskEditInput)

    /** 暂停或恢复任务：暂停后首页不显示、不响提醒，记录保留。 */
    suspend fun setPaused(id: String, paused: Boolean)

    /** v0.9.2 移入回收站（软删除）：保留全部打卡与专注记录，可恢复或永久删除。 */
    suspend fun deleteTask(id: String)

    /** 撤销移入回收站（兼容旧调用，按原 id 恢复并保留记录）。 */
    suspend fun restoreTask(task: HabitTask)

    /** 从回收站恢复单个任务；已过期的 DELETE 任务会自动转为永久避免再次被清理。 */
    suspend fun restoreFromTrash(id: String)

    /** 批量从回收站恢复；同样执行过期 DELETE 自动转永久规则。 */
    suspend fun restoreFromTrash(ids: List<String>)

    suspend fun permanentlyDeleteTrashedTask(id: String)
    suspend fun permanentlyDeleteTrashedTasks(ids: List<String>)
    suspend fun permanentlyDeleteAllTrashed()

    /**
     * 首页与详情页顶部圆圈共用：点击打卡行为。
     * 每日目标 1 次时等价于切换完成 / 取消；目标大于 1 时每次 +1，刚好打满时 done=true，
     * 已达标后再次点击重置为 0 次。
     */
    suspend fun advanceCheckIn(id: String, date: LocalDate)

    /**
     * 月历单击行为：未达标时单击直接记为 full target 达标；已达标时单击取消打卡，
     * 若当天有随笔则保留随笔（count=0, done=false）。
     */
    suspend fun toggleCheckIn(id: String, date: LocalDate)

    /** 幂等标记某天已打卡（通知栏「立即打卡」、小组件使用，已达标时不会取消）。 */
    suspend fun markCheckedIn(id: String, date: LocalDate)

    /**
     * 请假 / 取消请假（跳过今天）：与打卡互斥。
     * - skipped = true：写入 count=0、done=false、skipped=true，保留当天已有随笔；
     * - skipped = false：无随笔且无次数时删除整行，有随笔则保留随笔回到未打卡状态。
     */
    suspend fun setSkipped(id: String, date: LocalDate, skipped: Boolean)

    /** 更新 / 清空某天的一句话随笔（最多 80 字）。 */
    suspend fun updateCheckInNote(id: String, date: LocalDate, note: String?)

    /** 微调某天完成次数；count <= 0 且没有随笔时删除该记录。 */
    suspend fun setCheckInCount(id: String, date: LocalDate, count: Int)

    suspend fun moveTask(id: String, direction: Int)

    /** 把已过期的「到期删除」任务移入回收站；归档任务保留记录，由界面按日期隐藏。 */
    suspend fun cleanupExpired(today: LocalDate = DateText.today())

    /** 导出当前全部正常任务和打卡记录（不含回收站）。 */
    suspend fun snapshotTasks(): List<HabitTask>

    /** 导出当前回收站里的任务和打卡记录。 */
    suspend fun snapshotTrashedTasks(): List<HabitTask>
    /** 导出当前全部倒数日。 */
    suspend fun snapshotCountdowns(): List<CountdownEvent>
    /** 导出当前全部番茄钟专注记录（包含回收站任务的记录）。 */
    suspend fun snapshotFocusSessions(): List<FocusSession>
    /** 导出当前全部临时待办。 */
    suspend fun snapshotTempTodos(): List<TempTodo>
    /** v0.9.1 导出当前全部日程表（含条目）。 */
    suspend fun snapshotSchedulePlans(): List<SchedulePlan>

    /** 用备份快照整体替换当前数据。 */
    suspend fun restoreAll(
        tasks: List<HabitTask>,
        countdowns: List<CountdownEvent> = emptyList(),
        focusSessions: List<FocusSession> = emptyList(),
        tempTodos: List<TempTodo> = emptyList(),
        schedulePlans: List<SchedulePlan> = emptyList(),
        trashedTasks: List<HabitTask> = emptyList()
    )

    /** v0.9.1 新建日程表；第一张表自动生效。 */
    suspend fun addSchedulePlan(name: String): SchedulePlan?

    suspend fun renameSchedulePlan(id: String, name: String)

    /** 复制一份日程表及其全部条目（新表不抢当前生效态）。 */
    suspend fun duplicateSchedulePlan(id: String): SchedulePlan?

    suspend fun deleteSchedulePlan(id: String)

    suspend fun setActiveSchedulePlan(id: String)

    suspend fun addScheduleItem(planId: String, input: ScheduleItemInput): ScheduleItem?

    suspend fun updateScheduleItem(id: String, input: ScheduleItemInput): ScheduleItem?

    suspend fun deleteScheduleItem(id: String)

    /** 撤销删除：按原 id / 顺序恢复已删除的日程条目。 */
    suspend fun restoreScheduleItem(item: ScheduleItem)

    /** 新建临时待办：内容必填，创建日期自动记录为当天，可选提醒时间接入一次性提醒。 */
    suspend fun addTempTodo(input: TempTodoInput): TempTodo?

    /** v0.9.0 编辑临时待办：保留原 id / 创建日期 / 完成状态 / 排序，仅更新内容、提醒时间与备注。 */
    suspend fun updateTempTodo(id: String, input: TempTodoInput): TempTodo?

    /** 标记临时待办完成 / 取消完成（完成后留在原栏，可随时取消）。 */
    suspend fun setTempTodoDone(id: String, done: Boolean)

    /** 永久删除一条临时待办（界面左滑删除；撤销时通过 restoreTempTodo 原样恢复）。 */
    suspend fun deleteTempTodo(id: String)

    /** v0.9.0 批量删除（例如「清理已完成」），单次事务内完成。 */
    suspend fun deleteTempTodos(ids: List<String>)

    /** 撤销删除：按原 id / 创建日期 / 完成状态与位置恢复。 */
    suspend fun restoreTempTodo(todo: TempTodo)

    suspend fun addCountdown(
        title: String,
        anchorDate: LocalDate,
        repeat: CountdownRepeat,
        colorIndex: Int = 0
    ): CountdownEvent?

    suspend fun updateCountdown(
        id: String,
        title: String,
        anchorDate: LocalDate,
        repeat: CountdownRepeat,
        colorIndex: Int
    )

    suspend fun deleteCountdown(id: String)
}

/**
 * Room 实现：
 * - 所有写操作用 Mutex 串行化，避免快速连点造成乱序；
 * - 首次读取/写入前自动把 v1.0 的 SharedPreferences 数据迁移进数据库。
 */
class RoomCheckInRepository(
    context: Context,
    private val dao: TaskDao,
    private val countdownDao: CountdownDao,
    private val focusDao: FocusDao,
    private val tempTodoDao: TempTodoDao,
    private val scheduleDao: ScheduleDao,
    private val database: DakaDatabase,
    private val todayProvider: () -> LocalDate = { DateText.today() },
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) : CheckInRepository {

    private val migrator = LegacyDataMigrator(context.applicationContext, dao)
    private val migrationMutex = Mutex()
    private val writeMutex = Mutex()

    @Volatile
    private var migrated = false

    private suspend fun ensureMigrated() {
        if (migrated) return
        migrationMutex.withLock {
            if (!migrated) {
                migrator.migrateIfNeeded()
                migrated = true
            }
        }
    }

    override val tasks: Flow<List<HabitTask>> = flow {
        ensureMigrated()
        emitAll(
            dao.observeTasks().map { rows -> rows.map { it.toDomain() } }
        )
    }

    override val trashedTasks: Flow<List<HabitTask>> = flow {
        ensureMigrated()
        emitAll(
            dao.observeTrashedTasks().map { rows ->
                TrashRules.sortByDeletedAtDesc(rows.map { it.toDomain() })
            }
        )
    }

    override val countdowns: Flow<List<CountdownEvent>> = flow {
        ensureMigrated()
        emitAll(
            countdownDao.observeCountdowns().map { rows -> rows.map { it.toDomain() } }
        )
    }

    override val focusSessions: Flow<List<FocusSession>> = flow {
        ensureMigrated()
        emitAll(
            focusDao.observeAll().map { rows -> rows.map { it.toDomain() } }
        )
    }

    override val tempTodos: Flow<List<TempTodo>> = flow {
        ensureMigrated()
        emitAll(
            tempTodoDao.observeTodos().map { rows -> rows.map { it.toDomain() } }
        )
    }

    override val schedulePlans: Flow<List<SchedulePlan>> = flow {
        ensureMigrated()
        emitAll(
            scheduleDao.observePlansWithItems().map { rows -> rows.map { it.toDomain() } }
        )
    }

    override suspend fun addTask(input: TaskEditInput): HabitTask? {
        return writeMutex.withLock {
            ensureMigrated()
            val cleanName = input.name.trim()
            if (cleanName.isEmpty()) return@withLock null
            val time = ReminderTime.normalize(input.reminderTime)
            val created = todayProvider()
            val days = input.durationDays?.coerceIn(TaskExpiry.MIN_DAYS, TaskExpiry.MAX_DAYS)
            val endDate = days?.let { DateText.key(TaskExpiry.endDateFor(created, it)) }
            val frequencyType = input.frequencyType
            val frequencyValue = TaskFrequency.sanitizeValue(frequencyType, input.frequencyValue)
            val dailyTarget = input.dailyTarget.coerceIn(1, TaskFrequency.MAX_DAILY_TARGET)

            val task = HabitTask(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                emoji = input.emoji,
                colorIndex = input.colorIndex,
                createdDate = DateText.key(created),
                sortOrder = dao.maxSortOrder() + 1,
                reminderTime = time,
                reminderMessage = if (time == null) null else ReminderTime.normalizeMessage(input.reminderMessage),
                paused = false,
                endDate = endDate,
                expireAction = if (endDate == null) ExpireAction.ARCHIVE else input.expireAction,
                frequencyType = frequencyType,
                frequencyValue = frequencyValue,
                dailyTarget = dailyTarget,
                timeSlot = input.timeSlot
            )
            dao.upsertTask(task.toEntity())
            task
        }
    }

    override suspend fun updateTask(id: String, input: TaskEditInput) {
        writeMutex.withLock {
            ensureMigrated()
            val cleanName = input.name.trim()
            if (cleanName.isEmpty()) return@withLock
            val existing = dao.getActiveTask(id) ?: return@withLock
            val time = ReminderTime.normalize(input.reminderTime)
            val created = DateText.parse(existing.createdDate) ?: todayProvider()
            val days = input.durationDays?.coerceIn(TaskExpiry.MIN_DAYS, TaskExpiry.MAX_DAYS)
            val endDate = days?.let { DateText.key(TaskExpiry.endDateFor(created, it)) }
            val frequencyType = input.frequencyType
            val frequencyValue = TaskFrequency.sanitizeValue(frequencyType, input.frequencyValue)
            val dailyTarget = input.dailyTarget.coerceIn(1, TaskFrequency.MAX_DAILY_TARGET)
            dao.updateTask(
                id = id,
                name = cleanName,
                emoji = input.emoji,
                colorIndex = input.colorIndex,
                reminderTime = time,
                reminderMessage = if (time == null) null else ReminderTime.normalizeMessage(input.reminderMessage),
                paused = input.paused,
                endDate = endDate,
                expireAction = if (endDate == null) ExpireAction.ARCHIVE.name else input.expireAction.name,
                frequencyType = frequencyType.name,
                frequencyValue = frequencyValue,
                dailyTarget = dailyTarget,
                timeSlot = input.timeSlot.name
            )
            // 修改每日目标后，只重算今天已有次数记录的达标状态；历史日期保持不变
            val todayKey = DateText.key(todayProvider())
            val todayRecord = dao.getCheckIn(id, todayKey)
            if (todayRecord != null && todayRecord.count > 0) {
                val newDone = CheckInCounter.recalculateDone(todayRecord.count, dailyTarget)
                if (todayRecord.done != newDone) {
                    dao.upsertCheckIn(todayRecord.copy(done = newDone))
                }
            }
        }
    }

    override suspend fun setPaused(id: String, paused: Boolean) {
        writeMutex.withLock {
            ensureMigrated()
            dao.updatePaused(id, paused)
        }
    }

    override suspend fun deleteTask(id: String) {
        writeMutex.withLock {
            ensureMigrated()
            dao.softDeleteTask(id, nowProvider())
        }
    }

    override suspend fun restoreTask(task: HabitTask) {
        writeMutex.withLock {
            ensureMigrated()
            val existing = dao.getTask(task.id)
            if (existing != null) {
                if (existing.deletedAt != null) restoreFromTrashLocked(task.id)
                return@withLock
            }
            val adjusted = TrashRules.prepareForRestore(task, todayProvider())
            dao.insertTaskWithCheckIns(
                task = adjusted.toEntity(),
                checkIns = adjusted.toCheckInEntities()
            )
        }
    }

    override suspend fun restoreFromTrash(id: String) {
        writeMutex.withLock {
            ensureMigrated()
            database.withTransaction { restoreFromTrashLocked(id) }
        }
    }

    override suspend fun restoreFromTrash(ids: List<String>) {
        val targets = ids.distinct().filter { it.isNotBlank() }
        if (targets.isEmpty()) return
        writeMutex.withLock {
            ensureMigrated()
            database.withTransaction {
                val targetSet = targets.toSet()
                val rows = dao.getTrashedTasksWithCheckIns().filter { it.task.id in targetSet }
                if (rows.isEmpty()) return@withTransaction
                // 先一次性把 deletedAt 置空，再逐条修正已过期的「到期删除」设置
                dao.restoreFromTrash(rows.map { it.task.id })
                val today = todayProvider()
                rows.forEach { row ->
                    val raw = row.toDomain()
                    val adjusted = TrashRules.prepareForRestore(raw, today)
                    if (adjusted.endDate != raw.endDate || adjusted.expireAction != raw.expireAction) {
                        dao.updateExpiryFields(row.task.id, adjusted.endDate, adjusted.expireAction.name)
                    }
                }
            }
        }
    }

    /** 调用方需持有 writeMutex 且处于事务内。 */
    private suspend fun restoreFromTrashLocked(id: String) {
        val row = dao.getTrashedTasksWithCheckIns().firstOrNull { it.task.id == id } ?: return
        val raw = row.toDomain()
        val adjusted = TrashRules.prepareForRestore(raw, todayProvider())
        dao.restoreFromTrash(id)
        if (adjusted.endDate != raw.endDate || adjusted.expireAction != raw.expireAction) {
            dao.updateExpiryFields(id, adjusted.endDate, adjusted.expireAction.name)
        }
    }

    override suspend fun permanentlyDeleteTrashedTask(id: String) {
        writeMutex.withLock {
            ensureMigrated()
            dao.permanentlyDeleteTrashedTask(id)
        }
    }

    override suspend fun permanentlyDeleteTrashedTasks(ids: List<String>) {
        val targets = ids.distinct().filter { it.isNotBlank() }
        if (targets.isEmpty()) return
        writeMutex.withLock {
            ensureMigrated()
            targets.chunked(400).forEach { batch ->
                dao.permanentlyDeleteTrashedTasks(batch)
            }
        }
    }

    override suspend fun permanentlyDeleteAllTrashed() {
        writeMutex.withLock {
            ensureMigrated()
            dao.permanentlyDeleteAllTrashed()
        }
    }

    /** 首页与详情页顶部圆圈共用：未满 +1，刚好满 done=true，已达标重置为 0；已请假时单击取消请假回到待打卡。 */
    override suspend fun advanceCheckIn(id: String, date: LocalDate) {
        writeMutex.withLock {
            ensureMigrated()
            val task = dao.getActiveTask(id) ?: return@withLock
            if (!isValidCheckDate(task, date)) return@withLock
            val key = DateText.key(date)
            val target = task.dailyTarget.coerceIn(1, TaskFrequency.MAX_DAILY_TARGET)
            val existing = dao.getCheckIn(id, key)
            // 已请假：单击圆圈 = 取消请假、回到待打卡（0/target），保留随笔
            if (existing != null) {
                val skipMutation = CheckInSkipRules.cancelSkipOnAdvance(
                    skipped = existing.skipped,
                    done = existing.done,
                    count = existing.count,
                    note = CheckInNote.normalize(existing.note)
                )
                if (skipMutation != null) {
                    when (skipMutation) {
                        CheckInSkipMutation.Delete -> dao.deleteCheckIn(id, key)
                        is CheckInSkipMutation.Upsert -> dao.upsertCheckIn(
                            existing.copy(
                                count = skipMutation.count,
                                done = skipMutation.done,
                                note = skipMutation.note,
                                skipped = skipMutation.skipped
                            )
                        )
                    }
                    return@withLock
                }
            }
            val step = CheckInCounter.advance(existing?.count ?: 0, existing?.done == true, target)
            if (step.reset) {
                if (existing != null) resetCheckIn(existing)
                return@withLock
            }
            dao.upsertCheckIn(
                CheckInEntity(
                    taskId = id,
                    date = key,
                    count = step.count,
                    done = step.done,
                    note = CheckInNote.normalize(existing?.note),
                    skipped = CheckInSkipRules.skippedAfterCheckIn()
                )
            )
        }
    }

    /** 月历单击：未达标直接记为达标（count = dailyTarget），已达标取消并保留随笔；有效打卡自动清除请假标记。 */
    override suspend fun toggleCheckIn(id: String, date: LocalDate) {
        writeMutex.withLock {
            ensureMigrated()
            val task = dao.getActiveTask(id) ?: return@withLock
            if (!isValidCheckDate(task, date)) return@withLock
            val key = DateText.key(date)
            val existing = dao.getCheckIn(id, key)
            val step = CheckInCounter.toggle(existing?.done == true, task.dailyTarget)
            if (step.reset) {
                if (existing != null) resetCheckIn(existing)
            } else {
                dao.upsertCheckIn(
                    CheckInEntity(
                        taskId = id,
                        date = key,
                        count = step.count,
                        done = step.done,
                        note = CheckInNote.normalize(existing?.note),
                        skipped = false
                    )
                )
            }
        }
    }

    /** 幂等标记写一条打卡记录；计次任务只 +1，刚好达标时 done=true。 */
    override suspend fun markCheckedIn(id: String, date: LocalDate) {
        writeMutex.withLock {
            ensureMigrated()
            val task = dao.getActiveTask(id) ?: return@withLock
            if (!isValidCheckDate(task, date)) return@withLock
            val key = DateText.key(date)
            val existing = dao.getCheckIn(id, key)
            val step = CheckInCounter.mark(existing?.count ?: 0, existing?.done == true, task.dailyTarget)
            if (existing?.done == true) return@withLock
            dao.upsertCheckIn(
                CheckInEntity(
                    taskId = id,
                    date = key,
                    count = step.count,
                    done = step.done,
                    note = CheckInNote.normalize(existing?.note),
                    skipped = CheckInSkipRules.skippedAfterCheckIn()
                )
            )
        }
    }

    /** 请假 / 取消请假：保留当天已有随笔，done 与 skipped 严格互斥。 */
    override suspend fun setSkipped(id: String, date: LocalDate, skipped: Boolean) {
        writeMutex.withLock {
            ensureMigrated()
            val task = dao.getActiveTask(id) ?: return@withLock
            if (!isValidCheckDate(task, date)) return@withLock
            val key = DateText.key(date)
            val existing = dao.getCheckIn(id, key)
            val note = CheckInNote.normalize(existing?.note)
            if (skipped) {
                val mutation = CheckInSkipRules.toSkipped(note) as CheckInSkipMutation.Upsert
                dao.upsertCheckIn(
                    CheckInEntity(
                        taskId = id,
                        date = key,
                        count = mutation.count,
                        done = mutation.done,
                        note = mutation.note,
                        skipped = mutation.skipped
                    )
                )
            } else {
                if (existing == null) return@withLock
                when (val mutation = CheckInSkipRules.fromSkipped(existing.count, note)) {
                    CheckInSkipMutation.Delete -> dao.deleteCheckIn(id, key)
                    is CheckInSkipMutation.Upsert -> dao.upsertCheckIn(
                        existing.copy(
                            count = mutation.count,
                            done = mutation.done,
                            note = mutation.note,
                            skipped = mutation.skipped
                        )
                    )
                }
            }
        }
    }

    override suspend fun updateCheckInNote(id: String, date: LocalDate, note: String?) {
        writeMutex.withLock {
            ensureMigrated()
            val task = dao.getActiveTask(id) ?: return@withLock
            if (!isValidCheckDate(task, date)) return@withLock
            val key = DateText.key(date)
            val cleanNote = CheckInNote.normalize(note)
            val existing = dao.getCheckIn(id, key)
            if (cleanNote == null) {
                if (existing == null) return@withLock
                if (existing.count <= 0 && !existing.skipped) {
                    dao.deleteCheckIn(id, key)
                } else {
                    dao.upsertCheckIn(existing.copy(note = null))
                }
            } else {
                if (existing == null) {
                    dao.upsertCheckIn(
                        CheckInEntity(taskId = id, date = key, count = 0, done = false, note = cleanNote)
                    )
                } else {
                    dao.upsertCheckIn(existing.copy(note = cleanNote))
                }
            }
        }
    }

    override suspend fun setCheckInCount(id: String, date: LocalDate, count: Int) {
        writeMutex.withLock {
            ensureMigrated()
            val task = dao.getActiveTask(id) ?: return@withLock
            if (!isValidCheckDate(task, date)) return@withLock
            val key = DateText.key(date)
            val step = CheckInCounter.set(count, task.dailyTarget)
            val existing = dao.getCheckIn(id, key)
            val note = CheckInNote.normalize(existing?.note)
            if (step.count <= 0) {
                if (note == null) {
                    if (existing != null) dao.deleteCheckIn(id, key)
                } else {
                    dao.upsertCheckIn(
                        CheckInEntity(
                            taskId = id,
                            date = key,
                            count = 0,
                            done = false,
                            note = note,
                            skipped = existing?.skipped == true
                        )
                    )
                }
            } else {
                // 只要产生有效打卡（count > 0），自动清除请假标记
                dao.upsertCheckIn(
                    CheckInEntity(
                        taskId = id,
                        date = key,
                        count = step.count,
                        done = step.done,
                        note = note,
                        skipped = CheckInSkipRules.skippedAfterCheckIn()
                    )
                )
            }
        }
    }

    override suspend fun cleanupExpired(today: LocalDate) {
        writeMutex.withLock {
            ensureMigrated()
            val expiredDeleteIds = dao.getAllTasks().filter { entity ->
                TaskOrdering.shouldAutoDelete(
                    paused = entity.paused,
                    expireAction = ExpireAction.fromStorage(entity.expireAction),
                    endDate = entity.endDate,
                    today = today
                )
            }.map { it.id }
            if (expiredDeleteIds.isNotEmpty()) {
                dao.softDeleteTasks(expiredDeleteIds, nowProvider())
            }
        }
    }

    override suspend fun snapshotTasks(): List<HabitTask> {
        ensureMigrated()
        return dao.getAllTasksWithCheckIns().map { it.toDomain() }
    }

    override suspend fun snapshotTrashedTasks(): List<HabitTask> {
        ensureMigrated()
        return TrashRules.sortByDeletedAtDesc(dao.getTrashedTasksWithCheckIns().map { it.toDomain() })
    }

    override suspend fun snapshotCountdowns(): List<CountdownEvent> {
        ensureMigrated()
        return countdownDao.getAllCountdowns().map { it.toDomain() }
    }

    override suspend fun snapshotFocusSessions(): List<FocusSession> {
        ensureMigrated()
        // 备份包含回收站任务的专注记录，之后永久删除任务时仍需保留完整可回滚快照
        return focusDao.getAllIncludingTrashed().map { it.toDomain() }
    }

    override suspend fun snapshotTempTodos(): List<TempTodo> {
        ensureMigrated()
        return tempTodoDao.getAllTodos().map { it.toDomain() }
    }

    override suspend fun snapshotSchedulePlans(): List<SchedulePlan> {
        ensureMigrated()
        return scheduleDao.getPlansWithItems().map { it.toDomain() }
    }

    override suspend fun restoreAll(
        tasks: List<HabitTask>,
        countdowns: List<CountdownEvent>,
        focusSessions: List<FocusSession>,
        tempTodos: List<TempTodo>,
        schedulePlans: List<SchedulePlan>,
        trashedTasks: List<HabitTask>
    ) {
        writeMutex.withLock {
            ensureMigrated()
            val cleanTasks = RestoreOrdering.sortTasks(
                tasks
                    .distinctBy { it.id }
                    .filter { it.id.isNotBlank() && it.name.isNotBlank() }
                    .map { it.copy(deletedAt = null) }
            )
            val activeTaskIds = cleanTasks.map { it.id }.toSet()
            // 回收站任务按删除时间倒序清洗；与正常任务或彼此重复的 id 以正常任务为准
            val cleanTrashedTasks = TrashRules.sortByDeletedAtDesc(
                trashedTasks
                    .distinctBy { it.id }
                    .filter {
                        it.id.isNotBlank() &&
                            it.name.isNotBlank() &&
                            it.id !in activeTaskIds &&
                            it.deletedAt != null
                    }
            )
            val cleanTaskIds = activeTaskIds + cleanTrashedTasks.map { it.id }
            val checkIns = (cleanTasks + cleanTrashedTasks).flatMap { task -> task.toCheckInEntities() }
            val cleanFocusSessions = focusSessions
                .distinctBy { it.id }
                .filter {
                    it.id.isNotBlank() &&
                        it.taskId in cleanTaskIds &&
                        it.minutes > 0 &&
                        DateText.parse(it.date) != null
                }
                .sortedWith(compareBy<FocusSession> { it.completedAt }.thenBy { it.id })
                .map { it.toEntity() }
            val cleanCountdowns = RestoreOrdering.sortCountdowns(
                countdowns
                    .distinctBy { it.id }
                    .filter { it.id.isNotBlank() && it.title.isNotBlank() && DateText.parse(it.anchorDate) != null }
            )
            val cleanTempTodos = RestoreOrdering.sortTempTodos(
                TempTodoRules.sanitizeAll(tempTodos)
            )
            val cleanSchedulePlans = ScheduleRules.sanitizePlans(schedulePlans)
            // 正常任务、回收站任务、打卡记录、倒数日、专注记录、临时待办与日程表必须一起成功或一起回滚
            database.withTransaction {
                dao.replaceAll(
                    tasks = cleanTasks.map { it.toEntity() },
                    checkIns = checkIns,
                    trashedTasks = cleanTrashedTasks.map { it.toEntity() }
                )
                countdownDao.deleteAllCountdowns()
                if (cleanCountdowns.isNotEmpty()) {
                    countdownDao.insertCountdowns(
                        cleanCountdowns.mapIndexed { index, event ->
                            event.copy(sortOrder = index).toEntity()
                        }
                    )
                }
                focusDao.replaceAll(cleanFocusSessions)
                tempTodoDao.deleteAllTodos()
                if (cleanTempTodos.isNotEmpty()) {
                    tempTodoDao.insertTodos(
                        cleanTempTodos.mapIndexed { index, todo ->
                            todo.copy(sortOrder = index).toEntity()
                        }
                    )
                }
                scheduleDao.deleteAllPlans()
                if (cleanSchedulePlans.isNotEmpty()) {
                    scheduleDao.insertPlans(
                        cleanSchedulePlans.mapIndexed { index, plan ->
                            SchedulePlanEntity(
                                id = plan.id,
                                name = plan.name,
                                sortOrder = index,
                                isActive = plan.isActive
                            )
                        }
                    )
                    scheduleDao.insertItems(
                        cleanSchedulePlans.flatMap { plan ->
                            plan.items.map { item -> item.toEntity() }
                        }
                    )
                }
            }
        }
    }

    /** direction：-1 上移一位，+1 下移一位；只在首页活跃任务之间移动，暂停/归档任务不阻塞排序。 */
    override suspend fun moveTask(id: String, direction: Int) {
        writeMutex.withLock {
            ensureMigrated()
            if (direction == 0) return@withLock
            val current = dao.getAllTasks().toMutableList()
            val today = todayProvider()
            val activeIds = current
                .filter { TaskOrdering.isActive(it.paused, it.endDate, today) }
                .map { it.id }
            val orderedIds = TaskOrdering.move(
                orderedIds = current.map { it.id },
                activeIds = activeIds,
                id = id,
                direction = direction
            ) ?: return@withLock
            dao.applyOrder(orderedIds)
        }
    }

    override suspend fun addCountdown(
        title: String,
        anchorDate: LocalDate,
        repeat: CountdownRepeat,
        colorIndex: Int
    ): CountdownEvent? {
        return writeMutex.withLock {
            ensureMigrated()
            val cleanTitle = title.trim()
            if (cleanTitle.isEmpty()) return@withLock null
            val event = CountdownEvent(
                id = UUID.randomUUID().toString(),
                title = cleanTitle,
                anchorDate = DateText.key(anchorDate),
                repeat = repeat,
                colorIndex = colorIndex.coerceAtLeast(0),
                sortOrder = countdownDao.maxSortOrder() + 1
            )
            countdownDao.upsertCountdown(event.toEntity())
            event
        }
    }

    override suspend fun updateCountdown(
        id: String,
        title: String,
        anchorDate: LocalDate,
        repeat: CountdownRepeat,
        colorIndex: Int
    ) {
        writeMutex.withLock {
            ensureMigrated()
            val cleanTitle = title.trim()
            if (cleanTitle.isEmpty()) return@withLock
            val existing = countdownDao.getAllCountdowns().firstOrNull { it.id == id } ?: return@withLock
            countdownDao.upsertCountdown(
                existing.copy(
                    title = cleanTitle,
                    anchorDate = DateText.key(anchorDate),
                    repeat = repeat.name,
                    colorIndex = colorIndex.coerceAtLeast(0)
                )
            )
        }
    }

    override suspend fun deleteCountdown(id: String) {
        writeMutex.withLock {
            ensureMigrated()
            countdownDao.deleteCountdown(id)
        }
    }

    // ---------- 临时待办 ----------

    override suspend fun addTempTodo(input: TempTodoInput): TempTodo? {
        return writeMutex.withLock {
            ensureMigrated()
            val cleanContent = TempTodoRules.normalizeContent(input.content) ?: return@withLock null
            val todo = TempTodo(
                id = UUID.randomUUID().toString(),
                content = cleanContent,
                createdDate = DateText.key(todayProvider()),
                reminderTime = TempTodoRules.normalizeReminderTime(input.reminderTime),
                note = TempTodoRules.normalizeNote(input.note),
                done = false,
                sortOrder = tempTodoDao.maxSortOrder() + 1
            )
            tempTodoDao.upsertTodo(todo.toEntity())
            todo
        }
    }

    override suspend fun updateTempTodo(id: String, input: TempTodoInput): TempTodo? {
        return writeMutex.withLock {
            ensureMigrated()
            val existing = tempTodoDao.getTodo(id) ?: return@withLock null
            val updated = TempTodoRules.applyEdit(existing.toDomain(), input) ?: return@withLock null
            tempTodoDao.upsertTodo(updated.toEntity())
            updated
        }
    }

    override suspend fun setTempTodoDone(id: String, done: Boolean) {
        writeMutex.withLock {
            ensureMigrated()
            val existing = tempTodoDao.getTodo(id) ?: return@withLock
            if (existing.done == done) return@withLock
            tempTodoDao.upsertTodo(existing.copy(done = done))
        }
    }

    override suspend fun deleteTempTodo(id: String) {
        writeMutex.withLock {
            ensureMigrated()
            tempTodoDao.deleteTodo(id)
        }
    }

    override suspend fun deleteTempTodos(ids: List<String>) {
        if (ids.isEmpty()) return
        writeMutex.withLock {
            ensureMigrated()
            ids.forEach { id -> tempTodoDao.deleteTodo(id) }
        }
    }

    override suspend fun restoreTempTodo(todo: TempTodo) {
        writeMutex.withLock {
            ensureMigrated()
            val clean = TempTodoRules.sanitize(todo) ?: return@withLock
            if (tempTodoDao.getTodo(clean.id) != null) return@withLock
            tempTodoDao.upsertTodo(clean.toEntity())
        }
    }

    // ---------- 日程表（v0.9.1） ----------

    override suspend fun addSchedulePlan(name: String): SchedulePlan? {
        return writeMutex.withLock {
            ensureMigrated()
            val cleanName = ScheduleRules.normalizePlanName(name) ?: return@withLock null
            var created: SchedulePlan? = null
            database.withTransaction {
                val isFirst = scheduleDao.getPlansWithItems().isEmpty()
                val plan = SchedulePlan(
                    id = UUID.randomUUID().toString(),
                    name = cleanName,
                    sortOrder = scheduleDao.maxPlanSortOrder() + 1,
                    isActive = isFirst,
                    items = emptyList()
                )
                scheduleDao.insertPlan(
                    SchedulePlanEntity(
                        id = plan.id,
                        name = plan.name,
                        sortOrder = plan.sortOrder,
                        isActive = plan.isActive
                    )
                )
                created = plan
            }
            created
        }
    }

    override suspend fun renameSchedulePlan(id: String, name: String) {
        writeMutex.withLock {
            ensureMigrated()
            val cleanName = ScheduleRules.normalizePlanName(name) ?: return@withLock
            database.withTransaction {
                val existing = scheduleDao.getPlan(id) ?: return@withTransaction
                scheduleDao.updatePlan(existing.copy(name = cleanName))
            }
        }
    }

    override suspend fun duplicateSchedulePlan(id: String): SchedulePlan? {
        return writeMutex.withLock {
            ensureMigrated()
            var created: SchedulePlan? = null
            database.withTransaction {
                val all = scheduleDao.getPlansWithItems()
                val source = all.firstOrNull { it.plan.id == id } ?: return@withTransaction
                val newPlanId = UUID.randomUUID().toString()
                val sortOrder = scheduleDao.maxPlanSortOrder() + 1
                val newName = ScheduleRules.duplicateName(source.plan.name)
                scheduleDao.insertPlan(
                    SchedulePlanEntity(
                        id = newPlanId,
                        name = newName,
                        sortOrder = sortOrder,
                        isActive = false
                    )
                )
                val newItems = source.items.map { item ->
                    item.copy(id = UUID.randomUUID().toString(), planId = newPlanId)
                }
                if (newItems.isNotEmpty()) scheduleDao.insertItems(newItems)
                created = SchedulePlan(
                    id = newPlanId,
                    name = newName,
                    sortOrder = sortOrder,
                    isActive = false,
                    items = ScheduleRules.sortItems(newItems.map { it.toDomain() })
                )
            }
            created
        }
    }

    override suspend fun deleteSchedulePlan(id: String) {
        writeMutex.withLock {
            ensureMigrated()
            database.withTransaction {
                scheduleDao.deletePlan(id)
                val remaining = scheduleDao.getPlansWithItems()
                if (remaining.isNotEmpty() && remaining.none { it.plan.isActive }) {
                    // 删除的是当前生效表：自动把剩余排在最前的表设为生效
                    scheduleDao.clearActivePlan()
                    scheduleDao.setActivePlan(remaining.first().plan.id)
                }
            }
        }
    }

    override suspend fun setActiveSchedulePlan(id: String) {
        writeMutex.withLock {
            ensureMigrated()
            database.withTransaction {
                val target = scheduleDao.getPlan(id) ?: return@withTransaction
                if (target.isActive) return@withTransaction
                scheduleDao.clearActivePlan()
                scheduleDao.setActivePlan(id)
            }
        }
    }

    override suspend fun addScheduleItem(planId: String, input: ScheduleItemInput): ScheduleItem? {
        return writeMutex.withLock {
            ensureMigrated()
            val item = ScheduleRules.buildItem(UUID.randomUUID().toString(), planId, input)
                ?: return@withLock null
            var created: ScheduleItem? = null
            database.withTransaction {
                if (scheduleDao.getPlan(planId) == null) return@withTransaction
                scheduleDao.insertItem(item.toEntity())
                created = item
            }
            created
        }
    }

    override suspend fun updateScheduleItem(id: String, input: ScheduleItemInput): ScheduleItem? {
        return writeMutex.withLock {
            ensureMigrated()
            val existing = scheduleDao.getItem(id) ?: return@withLock null
            val updated = ScheduleRules.buildItem(id, existing.planId, input) ?: return@withLock null
            scheduleDao.updateItem(updated.toEntity())
            updated
        }
    }

    override suspend fun deleteScheduleItem(id: String) {
        writeMutex.withLock {
            ensureMigrated()
            scheduleDao.deleteItem(id)
        }
    }

    override suspend fun restoreScheduleItem(item: ScheduleItem) {
        writeMutex.withLock {
            ensureMigrated()
            val clean = ScheduleRules.sanitizeStoredItem(item) ?: return@withLock
            if (clean.id.isEmpty()) return@withLock
            database.withTransaction {
                if (scheduleDao.getPlan(clean.planId) == null) return@withTransaction
                if (scheduleDao.getItem(clean.id) != null) return@withTransaction
                scheduleDao.insertItem(clean.toEntity())
            }
        }
    }

    // ---------- 内部辅助 ----------

    /** 只能操作「创建日期 ～ 今天」且在有效期内的日期；暂停任务不可打卡。 */
    private fun isValidCheckDate(task: TaskEntity, date: LocalDate): Boolean {
        if (task.paused) return false
        if (date > todayProvider()) return false
        val created = DateText.parse(task.createdDate)
        val end = task.endDate?.let { DateText.parse(it) }
        if (created != null && date < created) return false
        if (end != null && date > end) return false
        return true
    }

    /** 取消达标：有随笔保留（count=0, done=false, skipped=false），没有随笔则删除整行。 */
    private suspend fun resetCheckIn(existing: CheckInEntity) {
        val note = CheckInNote.normalize(existing.note)
        if (note == null) {
            dao.deleteCheckIn(existing.taskId, existing.date)
        } else {
            dao.upsertCheckIn(existing.copy(count = 0, done = false, note = note, skipped = false))
        }
    }

    private fun TaskWithCheckIns.toDomain(): HabitTask {
        val records = checkIns
            .filter { DateText.parse(it.date) != null }
            .associate { row ->
                row.date to CheckInRecord(
                    date = row.date,
                    count = row.count.coerceAtLeast(0),
                    done = row.done,
                    note = CheckInNote.normalize(row.note),
                    skipped = row.skipped && !row.done
                )
            }
        val frequencyType = FrequencyType.fromStorage(task.frequencyType)
        return HabitTask(
            id = task.id,
            name = task.name,
            emoji = task.emoji,
            colorIndex = task.colorIndex,
            createdDate = task.createdDate,
            checkIns = records.values.filter { it.done }.map { it.date }.toSet(),
            sortOrder = task.sortOrder,
            reminderTime = task.reminderTime,
            reminderMessage = task.reminderMessage,
            paused = task.paused,
            endDate = task.endDate,
            expireAction = ExpireAction.fromStorage(task.expireAction),
            frequencyType = frequencyType,
            frequencyValue = TaskFrequency.sanitizeValue(frequencyType, task.frequencyValue),
            dailyTarget = task.dailyTarget.coerceIn(1, TaskFrequency.MAX_DAILY_TARGET),
            checkInRecords = records,
            timeSlot = TimeSlot.fromStorage(task.timeSlot),
            deletedAt = task.deletedAt
        )
    }

    private fun HabitTask.toEntity(): TaskEntity {
        val frequency = TaskFrequency.sanitizeValue(frequencyType, frequencyValue)
        return TaskEntity(
            id = id,
            name = name,
            emoji = emoji,
            colorIndex = colorIndex,
            createdDate = createdDate,
            sortOrder = sortOrder,
            reminderTime = reminderTime,
            reminderMessage = reminderMessage,
            paused = paused,
            endDate = endDate,
            expireAction = expireAction.name,
            frequencyType = frequencyType.name,
            frequencyValue = frequency,
            dailyTarget = dailyTarget.coerceIn(1, TaskFrequency.MAX_DAILY_TARGET),
            timeSlot = timeSlot.name,
            deletedAt = deletedAt
        )
    }

    private fun HabitTask.toCheckInEntities(): List<CheckInEntity> =
        allRecords()
            .sortedBy { it.date }
            .map { record ->
                CheckInEntity(
                    taskId = id,
                    date = record.date,
                    count = record.count.coerceAtLeast(0),
                    done = record.done,
                    note = CheckInNote.normalize(record.note),
                    skipped = record.skipped && !record.done
                )
            }

    private fun FocusSessionEntity.toDomain(): FocusSession = FocusSession(
        id = id,
        taskId = taskId,
        date = date,
        minutes = minutes,
        completedAt = completedAt
    )

    private fun FocusSession.toEntity(): FocusSessionEntity = FocusSessionEntity(
        id = id,
        taskId = taskId,
        date = date,
        minutes = minutes,
        completedAt = completedAt
    )

    private fun CountdownEntity.toDomain(): CountdownEvent = CountdownEvent(
        id = id,
        title = title,
        anchorDate = anchorDate,
        repeat = CountdownRepeat.fromStorage(repeat),
        colorIndex = colorIndex,
        sortOrder = sortOrder
    )

    private fun CountdownEvent.toEntity(): CountdownEntity = CountdownEntity(
        id = id,
        title = title,
        anchorDate = anchorDate,
        repeat = repeat.name,
        colorIndex = colorIndex,
        sortOrder = sortOrder
    )

    private fun TempTodoEntity.toDomain(): TempTodo = TempTodo(
        id = id,
        content = content,
        createdDate = createdDate,
        reminderTime = TempTodoRules.normalizeReminderTime(reminderTime),
        note = TempTodoRules.normalizeNote(note),
        done = done,
        sortOrder = sortOrder
    )

    private fun TempTodo.toEntity(): TempTodoEntity = TempTodoEntity(
        id = id,
        content = content,
        createdDate = createdDate,
        reminderTime = reminderTime,
        note = note,
        done = done,
        sortOrder = sortOrder
    )

    private fun SchedulePlanWithItems.toDomain(): SchedulePlan = SchedulePlan(
        id = plan.id,
        name = plan.name,
        sortOrder = plan.sortOrder,
        isActive = plan.isActive,
        items = ScheduleRules.sortItems(items.map { it.toDomain() })
    )

    private fun ScheduleItemEntity.toDomain(): ScheduleItem = ScheduleItem(
        id = id,
        planId = planId,
        title = title,
        startTime = startTime,
        endTime = endTime,
        note = note,
        colorIndex = colorIndex,
        remindEnabled = remindEnabled
    )

    private fun ScheduleItem.toEntity(): ScheduleItemEntity = ScheduleItemEntity(
        id = id,
        planId = planId,
        title = title,
        startTime = startTime,
        endTime = endTime,
        note = note,
        colorIndex = colorIndex,
        remindEnabled = remindEnabled
    )
}