package com.rioagent.memory

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface TaskHistoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: TaskHistoryEntity)

    @Query("SELECT * FROM task_history ORDER BY started_ns DESC")
    suspend fun getAll(): List<TaskHistoryEntity>

    @Query("DELETE FROM task_history")
    suspend fun deleteAll()
}
