package com.example.dakadaka.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
abstract class TempTodoDao {

    /** 新建的临时待办 sortOrder 更大，排在最上方。 */
    @Query("SELECT * FROM temp_todos ORDER BY sortOrder DESC, id ASC")
    abstract fun observeTodos(): Flow<List<TempTodoEntity>>

    @Query("SELECT * FROM temp_todos ORDER BY sortOrder ASC, createdDate ASC, id ASC")
    abstract suspend fun getAllTodos(): List<TempTodoEntity>

    @Query("SELECT * FROM temp_todos WHERE id = :id LIMIT 1")
    abstract suspend fun getTodo(id: String): TempTodoEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM temp_todos")
    abstract suspend fun maxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertTodo(todo: TempTodoEntity)

    @Query("DELETE FROM temp_todos WHERE id = :id")
    abstract suspend fun deleteTodo(id: String)

    @Query("DELETE FROM temp_todos")
    abstract suspend fun deleteAllTodos()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertTodos(todos: List<TempTodoEntity>)
}