package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SleepSessionEntity::class, InterruptionEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class StillnightDatabase : RoomDatabase() {
    abstract fun sleepDao(): SleepDao

    companion object {
        @Volatile
        private var instance: StillnightDatabase? = null

        fun getInstance(context: Context): StillnightDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    StillnightDatabase::class.java,
                    "stillnight_sleep.db",
                ).build().also { instance = it }
            }
        }
    }
}
