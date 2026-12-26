package com.antrenmanim.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.antrenmanim.data.local.entity.ExerciseEntity
import com.antrenmanim.data.local.entity.ProgramEntity
import com.antrenmanim.data.local.entity.SetLogEntity
import com.antrenmanim.data.local.entity.WorkoutDayEntity
import com.antrenmanim.data.local.entity.WorkoutSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AntrenmanimDao {

    // Programs
    @Query("SELECT * FROM programs ORDER BY isActive DESC, createdAt DESC")
    fun observeAllPrograms(): Flow<List<ProgramEntity>>

    @Query("SELECT * FROM programs ORDER BY isActive DESC, createdAt DESC")
    suspend fun getAllPrograms(): List<ProgramEntity>

    @Query("SELECT * FROM programs WHERE id = :id LIMIT 1")
    suspend fun getProgramById(id: Long): ProgramEntity?

    @Query("SELECT * FROM programs WHERE sourceHash = :hash LIMIT 1")
    suspend fun findProgramByHash(hash: String): ProgramEntity?

    @Query("SELECT * FROM programs WHERE isActive = 1 LIMIT 1")
    fun observeActiveProgram(): Flow<ProgramEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgram(program: ProgramEntity): Long

    @Update
    suspend fun updateProgram(program: ProgramEntity)

    @Delete
    suspend fun deleteProgram(program: ProgramEntity)

    @Query("DELETE FROM programs WHERE id = :programId")
    suspend fun deleteProgramById(programId: Long)

    @Query("UPDATE programs SET isActive = 0")
    suspend fun clearAllActiveFlags()

    @Query("UPDATE programs SET isActive = 1 WHERE id = :programId")
    suspend fun markProgramActive(programId: Long)

    @Transaction
    suspend fun setActiveProgram(programId: Long) {
        clearAllActiveFlags()
        markProgramActive(programId)
    }

    // Days
    @Query("SELECT * FROM workout_days WHERE programId = :programId ORDER BY orderIndex ASC")
    fun observeDaysForProgram(programId: Long): Flow<List<WorkoutDayEntity>>

    @Query("SELECT * FROM workout_days WHERE programId = :programId ORDER BY orderIndex ASC")
    suspend fun getDaysForProgram(programId: Long): List<WorkoutDayEntity>

    @Query("SELECT * FROM workout_days ORDER BY programId ASC, orderIndex ASC")
    suspend fun getAllDays(): List<WorkoutDayEntity>

    @Query("SELECT * FROM workout_days WHERE id = :dayId LIMIT 1")
    suspend fun getDayById(dayId: Long): WorkoutDayEntity?

    @Query("DELETE FROM workout_days WHERE programId = :programId")
    suspend fun deleteDaysForProgram(programId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDay(day: WorkoutDayEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDays(days: List<WorkoutDayEntity>): List<Long>

    // Exercises
    @Query("SELECT * FROM exercises WHERE dayId = :dayId ORDER BY orderIndex ASC")
    fun observeExercisesForDay(dayId: Long): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE dayId = :dayId ORDER BY orderIndex ASC")
    suspend fun getExercisesForDay(dayId: Long): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE id = :exerciseId LIMIT 1")
    suspend fun getExerciseById(exerciseId: Long): ExerciseEntity?

    @Query("SELECT * FROM exercises ORDER BY dayId ASC, orderIndex ASC")
    suspend fun getAllExercises(): List<ExerciseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercise(exercise: ExerciseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(exercises: List<ExerciseEntity>): List<Long>

    @Update
    suspend fun updateExercise(exercise: ExerciseEntity)

    @Query("UPDATE exercises SET reps = :reps, targetWeight = :targetWeight, holdSeconds = :holdSeconds WHERE id = :exerciseId")
    suspend fun applyExerciseProgression(
        exerciseId: Long,
        reps: String?,
        targetWeight: String?,
        holdSeconds: Int?
    )

    // Sessions
    @Query("SELECT * FROM workout_sessions ORDER BY finishedAt DESC")
    fun observeAllSessions(): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM workout_sessions ORDER BY finishedAt DESC")
    suspend fun getAllSessions(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM workout_sessions WHERE programId = :programId ORDER BY finishedAt DESC LIMIT 1")
    suspend fun getLastSessionForProgram(programId: Long): WorkoutSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    // Set Logs
    @Query("SELECT * FROM set_logs ORDER BY loggedAt ASC")
    fun observeAllSetLogs(): Flow<List<SetLogEntity>>

    @Query("SELECT * FROM set_logs ORDER BY loggedAt ASC")
    suspend fun getAllSetLogs(): List<SetLogEntity>

    @Query("SELECT * FROM set_logs WHERE sessionId = :sessionId ORDER BY loggedAt ASC")
    suspend fun getSetLogsForSession(sessionId: Long): List<SetLogEntity>

    @Query("SELECT * FROM set_logs WHERE LOWER(exerciseName) = LOWER(:name) ORDER BY loggedAt DESC")
    suspend fun getSetLogsForExerciseName(name: String): List<SetLogEntity>

    @Query("SELECT DISTINCT exerciseName FROM set_logs ORDER BY exerciseName ASC")
    fun observeLoggedExerciseNames(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSetLogs(logs: List<SetLogEntity>): List<Long>

    // Wipe for backup import
    @Query("DELETE FROM set_logs")
    suspend fun clearSetLogs()

    @Query("DELETE FROM workout_sessions")
    suspend fun clearSessions()

    @Query("DELETE FROM exercises")
    suspend fun clearExercises()

    @Query("DELETE FROM workout_days")
    suspend fun clearDays()

    @Query("DELETE FROM programs")
    suspend fun clearPrograms()
}
