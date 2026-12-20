package com.example.dakadaka.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** 番茄钟专注记录读写。 */
@Dao
abstract class FocusDao {

    /** 界面 / 统计只读正常任务的专注记录，回收站任务不混入首页与数据回顾。 */
    @Query(
        "SELECT fs.* FROM focus_sessions fs " +
            "INNER JOIN tasks t ON fs.taskId = t.id " +
            "WHERE t.deletedAt IS NULL " +
            "ORDER BY fs.completedAt ASC, fs.id ASC"
    )
    abstract fun observeAll(): Flow<List<FocusSessionEntity>>

    @Query(
        "SELECT fs.* FROM focus_sessions fs " +
            "INNER JOIN tasks t ON fs.taskId = t.id " +
            "WHERE t.deletedAt IS NULL " +
            "ORDER BY fs.completedAt ASC, fs.id ASC"
    )
    abstract suspend fun getAll(): List<FocusSessionEntity>

    /** 备份导出使用：连同回收站任务的专注记录一起导出，覆盖恢复时可完整回滚。 */
    @Query("SELECT * FROM focus_sessions ORDER BY completedAt ASC, id ASC")
    abstract suspend fun getAllIncludingTrashed(): List<FocusSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(session: FocusSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(sessions: List<FocusSessionEntity>)

    @Query("DELETE FROM focus_sessions")
    abstract suspend fun deleteAll()

    /** 批量替换全部专注记录（备份恢复 / 回滚使用）。 */
    @Transaction
    open suspend fun replaceAll(sessions: List<FocusSessionEntity>) {
        deleteAll()
        sessions.chunked(400).forEach { batch -> insertAll(batch) }
    }
}