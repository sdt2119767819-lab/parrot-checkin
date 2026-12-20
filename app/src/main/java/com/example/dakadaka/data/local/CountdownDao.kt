package com.example.dakadaka.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
abstract class CountdownDao {

    @Query("SELECT * FROM countdowns ORDER BY sortOrder ASC, anchorDate ASC, id ASC")
    abstract fun observeCountdowns(): Flow<List<CountdownEntity>>

    @Query("SELECT * FROM countdowns ORDER BY sortOrder ASC, anchorDate ASC, id ASC")
    abstract suspend fun getAllCountdowns(): List<CountdownEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM countdowns")
    abstract suspend fun maxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertCountdown(countdown: CountdownEntity)

    @Query("DELETE FROM countdowns WHERE id = :id")
    abstract suspend fun deleteCountdown(id: String)

    @Query("DELETE FROM countdowns")
    abstract suspend fun deleteAllCountdowns()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertCountdowns(countdowns: List<CountdownEntity>)
}