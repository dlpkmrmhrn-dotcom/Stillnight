package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SleepSessionEntity::class, InterruptionEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class StillnightDatabase : RoomDatabase() {
    abstract fun sleepDao(): SleepDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sleep_sessions ADD COLUMN sleepScore INTEGER")
                db.execSQL("ALTER TABLE sleep_sessions ADD COLUMN moodRating TEXT")
                db.execSQL("ALTER TABLE sleep_sessions ADD COLUMN tagsCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sleep_sessions ADD COLUMN noteText TEXT NOT NULL DEFAULT ''")
            }
        }

        @Volatile
        private var instance: StillnightDatabase? = null

        fun getInstance(context: Context): StillnightDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    StillnightDatabase::class.java,
                    "stillnight_sleep.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
