package com.example.dakadaka.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class TaskDao {

    @Transaction
    @Query("SELECT * FROM tasks WHERE deletedAt IS NULL ORDER BY sortOrder ASC, createdDate ASC, id ASC")
    abstract fun observeTasks(): Flow<List<TaskWithCheckIns>>

    @Transaction
    @Query("SELECT * FROM tasks WHERE deletedAt IS NULL ORDER BY sortOrder ASC, createdDate ASC, id ASC")
    abstract suspend fun getAllTasksWithCheckIns(): List<TaskWithCheckIns>

    @Query("SELECT * FROM tasks WHERE deletedAt IS NULL ORDER BY sortOrder ASC, createdDate ASC, id ASC")
    abstract suspend fun getAllTasks(): List<TaskEntity>

    @Transaction
    @Query("SELECT * FROM tasks WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC, id ASC")
    abstract fun observeTrashedTasks(): Flow<List<TaskWithCheckIns>>

    @Transaction
    @Query("SELECT * FROM tasks WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC, id ASC")
    abstract suspend fun getTrashedTasksWithCheckIns(): List<TaskWithCheckIns>

    @Query("DELETE FROM tasks")
    abstract suspend fun deleteAllTasks()

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    abstract suspend fun getTask(id: String): TaskEntity?

    /** 只查正常任务：后台提醒、通知打卡与小组件打卡用它，避免旧入口误操作回收站任务。 */
    @Query("SELECT * FROM tasks WHERE id = :id AND deletedAt IS NULL LIMIT 1")
    abstract suspend fun getActiveTask(id: String): TaskEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM tasks WHERE deletedAt IS NULL")
    abstract suspend fun maxSortOrder(): Int

    @Query("SELECT COUNT(*) FROM tasks WHERE deletedAt IS NULL")
    abstract suspend fun countTasks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertTask(task: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertCheckIns(checkIns: List<CheckInEntity>)

    @Query(
        "UPDATE tasks SET name = :name, emoji = :emoji, colorIndex = :colorIndex, " +
            "reminderTime = :reminderTime, reminderMessage = :reminderMessage, paused = :paused, " +
            "endDate = :endDate, expireAction = :expireAction, " +
            "frequencyType = :frequencyType, frequencyValue = :frequencyValue, dailyTarget = :dailyTarget, " +
            "timeSlot = :timeSlot " +
            "WHERE id = :id AND deletedAt IS NULL"
    )
    abstract suspend fun updateTask(
        id: String,
        name: String,
        emoji: String,
        colorIndex: Int,
        reminderTime: String?,
        reminderMessage: String?,
        paused: Boolean,
        endDate: String? = null,
        expireAction: String = "ARCHIVE",
        frequencyType: String = "DAILY",
        frequencyValue: Int = 127,
        dailyTarget: Int = 1,
        timeSlot: String = "ANYTIME"
    )

    @Query("UPDATE tasks SET paused = :paused WHERE id = :id AND deletedAt IS NULL")
    abstract suspend fun updatePaused(id: String, paused: Boolean)

    /** 移入回收站：只写删除时间戳，打卡记录与专注记录原样保留。 */
    @Query("UPDATE tasks SET deletedAt = :deletedAt WHERE id = :id")
    abstract suspend fun softDeleteTask(id: String, deletedAt: Long)

    @Query("UPDATE tasks SET deletedAt = :deletedAt WHERE id IN (:ids)")
    abstract suspend fun softDeleteTasks(ids: List<String>, deletedAt: Long)

    /** 从回收站恢复为正常任务。 */
    @Query("UPDATE tasks SET deletedAt = NULL WHERE id = :id")
    abstract suspend fun restoreFromTrash(id: String)

    @Query("UPDATE tasks SET deletedAt = NULL WHERE id IN (:ids)")
    abstract suspend fun restoreFromTrash(ids: List<String>)

    /** 恢复时同步修正已过期 DELETE 任务的有效期与到期动作（清空 endDate、改 ARCHIVE）。 */
    @Query("UPDATE tasks SET endDate = :endDate, expireAction = :expireAction WHERE id = :id")
    abstract suspend fun updateExpiryFields(id: String, endDate: String?, expireAction: String)

    /** 单独永久删除：带 deletedAt IS NOT NULL 防误删，外键级联清理打卡与专注记录。 */
    @Query("DELETE FROM tasks WHERE id = :id AND deletedAt IS NOT NULL")
    abstract suspend fun permanentlyDeleteTrashedTask(id: String)

    @Query("DELETE FROM tasks WHERE id IN (:ids) AND deletedAt IS NOT NULL")
    abstract suspend fun permanentlyDeleteTrashedTasks(ids: List<String>)

    @Query("DELETE FROM tasks WHERE deletedAt IS NOT NULL")
    abstract suspend fun permanentlyDeleteAllTrashed()

    @Query("SELECT * FROM check_ins WHERE taskId = :taskId")
    abstract suspend fun getCheckInsForTask(taskId: String): List<CheckInEntity>

    @Query("SELECT * FROM check_ins WHERE taskId = :taskId AND date = :date LIMIT 1")
    abstract suspend fun getCheckIn(taskId: String, date: String): CheckInEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM check_ins WHERE taskId = :taskId AND date = :date)")
    abstract suspend fun hasCheckIn(taskId: String, date: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertCheckIn(checkIn: CheckInEntity)

    @Query("DELETE FROM check_ins WHERE taskId = :taskId AND date = :date")
    abstract suspend fun deleteCheckIn(taskId: String, date: String)

    @Query("UPDATE tasks SET sortOrder = :sortOrder WHERE id = :id")
    abstract suspend fun updateSortOrder(id: String, sortOrder: Int)

    /** 兼容旧调用的基本切换（新逻辑请使用仓库的 advanceCheckIn / toggleCheckIn）。 */
    @Transaction
    open suspend fun toggleCheckIn(taskId: String, date: String) {
        if (hasCheckIn(taskId, date)) {
            deleteCheckIn(taskId, date)
        } else {
            upsertCheckIn(CheckInEntity(taskId = taskId, date = date))
        }
    }

    /** 恢复被删除的任务时，连同打卡记录一起写回。 */
    @Transaction
    open suspend fun insertTaskWithCheckIns(task: TaskEntity, checkIns: List<CheckInEntity>) {
        upsertTask(task)
        if (checkIns.isNotEmpty()) insertCheckIns(checkIns)
    }

    /** 按传入的 id 顺序把 sortOrder 重排为 0、1、2…，避免出现并列顺序。 */
    @Transaction
    open suspend fun applyOrder(ids: List<String>) {
        ids.forEachIndexed { index, id ->
            updateSortOrder(id, index)
        }
    }

    /** 用一份完整快照替换当前所有任务（含回收站任务）和打卡记录（导入恢复用）。 */
    @Transaction
    open suspend fun replaceAll(
        tasks: List<TaskEntity>,
        checkIns: List<CheckInEntity>,
        trashedTasks: List<TaskEntity> = emptyList()
    ) {
        deleteAllTasks()
        tasks.forEachIndexed { index, task ->
            upsertTask(task.copy(sortOrder = index, deletedAt = null))
        }
        // 回收站任务保留原 sortOrder，恢复后可回到原来的排序位置
        trashedTasks.forEach { task ->
            upsertTask(task)
        }
        checkIns.chunked(400).forEach { batch ->
            insertCheckIns(batch)
        }
    }
}