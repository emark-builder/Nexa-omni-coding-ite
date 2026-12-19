package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.BuildRecordEntity
import com.example.data.model.ProjectEntity
import com.example.data.model.ProjectNodeEntity

@Database(
    entities = [
        ProjectEntity::class,
        ProjectNodeEntity::class,
        BuildRecordEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NexaDatabase : RoomDatabase() {
    abstract fun nexaDao(): NexaDao

    companion object {
        @Volatile
        private var INSTANCE: NexaDatabase? = null

        fun getInstance(context: Context): NexaDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NexaDatabase::class.java,
                    "nexa_omni_studio.db"
                ).build().also { INSTANCE = it }
            }
    }
}
