package com.antrenmanim.data

import com.antrenmanim.data.backup.AntrenmanimBackupV1
import com.antrenmanim.data.backup.BackupSerializer
import com.antrenmanim.data.engine.ProgressionEngine
import com.antrenmanim.data.engine.StreakCalculator
import com.antrenmanim.data.local.entity.ExerciseEntity
import com.antrenmanim.data.local.entity.ProgramEntity
import com.antrenmanim.data.local.entity.SetLogEntity
import com.antrenmanim.data.local.entity.WorkoutDayEntity
import com.antrenmanim.data.local.entity.WorkoutSessionEntity
import com.antrenmanim.data.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DataEnginesTest {

    @Test
    fun `progression engine agirlikli harekette 2_5kg onerir`() {
        val ex = ExerciseEntity(
            id = 1, dayId = 1, orderIndex = 0, name = "Bench Press",
            sets = 3, reps = "10", targetWeight = "60 kg"
        )
        val logs = (1..3).map {
            SetLogEntity(sessionId = 1, exerciseId = 1, exerciseName = "Bench Press", setNumber = it, repsCompleted = 10, weightKg = 60f)
        }
        val s = ProgressionEngine.evaluate(ex, logs)
        assertNotNull(s)
        assertEquals("62.5 kg", s?.newTargetWeight)
    }

    @Test
    fun `progression engine vucut agirliginda arti 1 tekrar onerir`() {
        val ex = ExerciseEntity(
            id = 2, dayId = 1, orderIndex = 1, name = "Pull-up",
            sets = 3, reps = "8", targetWeight = "Vücut ağırlığı"
        )
        val logs = (1..3).map {
            SetLogEntity(sessionId = 1, exerciseId = 2, exerciseName = "Pull-up", setNumber = it, repsCompleted = 8)
        }
        val s = ProgressionEngine.evaluate(ex, logs)
        assertNotNull(s)
        assertEquals("9", s?.newReps)
    }

    @Test
    fun `progression engine hedef altindaysa oneri vermez`() {
        val ex = ExerciseEntity(
            id = 3, dayId = 1, orderIndex = 2, name = "Squat",
            sets = 4, reps = "8", targetWeight = "80 kg"
        )
        val logs = listOf(
            SetLogEntity(sessionId = 1, exerciseId = 3, exerciseName = "Squat", setNumber = 1, repsCompleted = 8, weightKg = 80f),
            SetLogEntity(sessionId = 1, exerciseId = 3, exerciseName = "Squat", setNumber = 2, repsCompleted = 8, weightKg = 80f),
            SetLogEntity(sessionId = 1, exerciseId = 3, exerciseName = "Squat", setNumber = 3, repsCompleted = 7, weightKg = 80f),
            SetLogEntity(sessionId = 1, exerciseId = 3, exerciseName = "Squat", setNumber = 4, repsCompleted = 8, weightKg = 80f)
        )
        assertNull(ProgressionEngine.evaluate(ex, logs))
    }

    @Test
    fun `streak calculator ardisik gunleri dogru hesaplar`() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 12, 27)
        val sessions = listOf(0L, 1L, 2L, 5L).mapIndexed { i, daysAgo ->
            val ms = today.minusDays(daysAgo).atStartOfDay(zone).plusHours(10).toInstant().toEpochMilli()
            WorkoutSessionEntity(
                id = i + 1L, programId = 1, dayId = 1, programName = "PPL", dayTitle = "Push",
                startedAt = ms - 1800_000, finishedAt = ms, durationSeconds = 1800,
                totalSetsCompleted = 12, totalRepsCompleted = 120, totalVolumeKg = 3200f, prCount = 1
            )
        }
        val summary = StreakCalculator.calculate(sessions, today = today, zoneId = zone)
        assertEquals(3, summary.currentStreakDays)
        assertEquals(3, summary.longestStreakDays)
        assertEquals(4, summary.totalWorkouts)
    }

    @Test
    fun `backup json export ve import round trip calisir`() {
        val original = AntrenmanimBackupV1(
            programs = listOf(ProgramEntity(id = 1, name = "Güç Programı", isActive = true)),
            days = listOf(WorkoutDayEntity(id = 10, programId = 1, orderIndex = 0, title = "Gün 1")),
            exercises = listOf(ExerciseEntity(id = 100, dayId = 10, orderIndex = 0, name = "Squat", sets = 5, reps = "5", targetWeight = "100 kg")),
            settings = AppSettings(ttsEnabled = false, defaultRestSeconds = 120)
        )
        val encoded = BackupSerializer.encode(original)
        val decoded = BackupSerializer.decode(encoded)
        assertEquals(original.programs.first().name, decoded.programs.first().name)
        assertEquals(original.exercises.first().targetWeight, decoded.exercises.first().targetWeight)
        assertEquals(false, decoded.settings.ttsEnabled)
        assertEquals(120, decoded.settings.defaultRestSeconds)
    }
}
