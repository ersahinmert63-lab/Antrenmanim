package com.antrenmanim.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "programs",
    indices = [Index(value = ["sourceHash"])]
)
data class ProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sourceFileName: String? = null,
    val sourceHash: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val isActive: Boolean = false,
    val colorAccentHex: Long = 0xFFC8FF00
)

@Serializable
@Entity(
    tableName = "workout_days",
    foreignKeys = [
        ForeignKey(
            entity = ProgramEntity::class,
            parentColumns = ["id"],
            childColumns = ["programId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["programId"])]
)
data class WorkoutDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val programId: Long,
    val orderIndex: Int,
    val title: String,
    val weekdayIndex: Int? = null // 1=Pazartesi .. 7=Pazar
)

@Serializable
@Entity(
    tableName = "exercises",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutDayEntity::class,
            parentColumns = ["id"],
            childColumns = ["dayId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["dayId"])]
)
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayId: Long,
    val orderIndex: Int,
    val name: String,
    val sets: Int,
    val reps: String? = null,
    val holdSeconds: Int? = null,
    val restSeconds: Int? = null,
    val tempo: String? = null,
    val rpe: String? = null,
    val targetWeight: String? = null,
    val notes: String? = null,
    val blockType: String = "NORMAL",
    val blockGroup: String? = null,
    val blockDurationMinutes: Int? = null,
    val confidence: Float = 1.0f,
    // Calisthenics alanları (v2)
    val category: String = "DYNAMIC_PUSH",
    val equipment: String = "FLOOR",
    val progressionLevel: String = "UNSPECIFIED",
    val targetMuscleOrSkill: String? = null,
    val laterality: String = "BILATERAL",
    val section: String = "MAIN",
    val trainingFormat: String = "STANDARD",
    val canonicalName: String? = null,
    val sourcePage: Int? = null,
    val sourceQuote: String? = null
)

@Serializable
@Entity(
    tableName = "workout_sessions",
    indices = [Index(value = ["programId"]), Index(value = ["dayId"]), Index(value = ["startedAt"])]
)
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val programId: Long,
    val dayId: Long,
    val programName: String,
    val dayTitle: String,
    val startedAt: Long,
    val finishedAt: Long,
    val durationSeconds: Int,
    val totalSetsCompleted: Int,
    val totalRepsCompleted: Int,
    val totalVolumeKg: Float,
    val prCount: Int
)

@Serializable
@Entity(
    tableName = "set_logs",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"]), Index(value = ["exerciseName"]), Index(value = ["exerciseId"])]
)
data class SetLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long,
    val exerciseName: String,
    val setNumber: Int,
    val repsCompleted: Int,
    val holdSecondsCompleted: Int? = null,
    val weightKg: Float? = null,
    val rpeActual: Float? = null,
    val isPr: Boolean = false,
    val loggedAt: Long = System.currentTimeMillis()
)
