package com.rioagent.memory

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [FieldEntity::class, TaskHistoryEntity::class, CropStateEntity::class], version = 1)
abstract class AgriculturalDatabase : RoomDatabase() {

    abstract fun fieldDao(): FieldDao
    abstract fun taskHistoryDao(): TaskHistoryDao
    abstract fun cropStateDao(): CropStateDao

    companion object {
        @Volatile private var instance: AgriculturalDatabase? = null

        fun getInstance(context: Context): AgriculturalDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AgriculturalDatabase::class.java,
                    "rio_agent_agriculture.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
        }
    }
}
