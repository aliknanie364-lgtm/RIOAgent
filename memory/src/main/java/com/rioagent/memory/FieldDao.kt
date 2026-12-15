package com.rioagent.memory

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface FieldDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(field: FieldEntity)

    @Query("SELECT * FROM fields")
    suspend fun getAll(): List<FieldEntity>

    @Query("SELECT * FROM fields WHERE id = :id")
    suspend fun getById(id: String): FieldEntity?

    @Query("SELECT * FROM fields WHERE is_harvest_ready = 1")
    suspend fun getHarvestReady(): List<FieldEntity>

    @Query("DELETE FROM fields")
    suspend fun deleteAll()
}
