package com.example.dakadaka.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {

    @Transaction
    @Query("SELECT * FROM schedule_plans ORDER BY sortOrder ASC, id ASC")
    fun observePlansWithItems(): Flow<List<SchedulePlanWithItems>>

    @Transaction
    @Query("SELECT * FROM schedule_plans ORDER BY sortOrder ASC, id ASC")
    suspend fun getPlansWithItems(): List<SchedulePlanWithItems>

    @Query("SELECT * FROM schedule_plans WHERE id = :id LIMIT 1")
    suspend fun getPlan(id: String): SchedulePlanEntity?

    @Query("SELECT * FROM schedule_items WHERE id = :id LIMIT 1")
    suspend fun getItem(id: String): ScheduleItemEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM schedule_plans")
    suspend fun maxPlanSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: SchedulePlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlans(plans: List<SchedulePlanEntity>)

    @Update
    suspend fun updatePlan(plan: SchedulePlanEntity)

    @Query("DELETE FROM schedule_plans WHERE id = :id")
    suspend fun deletePlan(id: String)

    @Query("DELETE FROM schedule_plans")
    suspend fun deleteAllPlans()

    @Query("UPDATE schedule_plans SET isActive = CASE WHEN id = :activeId THEN 1 ELSE 0 END")
    suspend fun setActivePlan(activeId: String)

    @Query("UPDATE schedule_plans SET isActive = 0")
    suspend fun clearActivePlan()

    @Query("UPDATE schedule_plans SET name = :name WHERE id = :id")
    suspend fun renamePlan(id: String, name: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: ScheduleItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ScheduleItemEntity>)

    @Update
    suspend fun updateItem(item: ScheduleItemEntity)

    @Query("DELETE FROM schedule_items WHERE id = :id")
    suspend fun deleteItem(id: String)

    @Query("DELETE FROM schedule_items WHERE planId = :planId")
    suspend fun deleteItemsForPlan(planId: String)
}