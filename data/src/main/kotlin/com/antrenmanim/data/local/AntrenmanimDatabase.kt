package com.antrenmanim.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.antrenmanim.data.local.entity.ExerciseEntity
import com.antrenmanim.data.local.entity.ProgramEntity
import com.antrenmanim.data.local.entity.SetLogEntity
import com.antrenmanim.data.local.entity.WorkoutDayEntity
import com.antrenmanim.data.local.entity.WorkoutSessionEntity

@Database(
    entities = [
        ProgramEntity::class,
        WorkoutDayEntity::class,
        ExerciseEntity::class,
        WorkoutSessionEntity::class,
        SetLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AntrenmanimDatabase : RoomDatabase() {
    abstract fun dao(): AntrenmanimDao

    companion object {
        @Volatile
        private var instance: AntrenmanimDatabase? = null

        fun getInstance(context: Context): AntrenmanimDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AntrenmanimDatabase::class.java,
                    "antrenmanim.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { instance = it }
            }
        }
    }
}
