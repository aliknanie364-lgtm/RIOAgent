package com.rioagent.memory

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface CropStateDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(crop: CropStateEntity)

    @Query("SELECT * FROM crop_states WHERE field_id = :fieldId")
    suspend fun getByField(fieldId: String): List<CropStateEntity>

    @Query("DELETE FROM crop_states")
    suspend fun deleteAll()
}
