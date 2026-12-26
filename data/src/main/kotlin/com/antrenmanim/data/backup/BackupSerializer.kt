package com.antrenmanim.data.backup

import com.antrenmanim.data.local.entity.ExerciseEntity
import com.antrenmanim.data.local.entity.ProgramEntity
import com.antrenmanim.data.local.entity.SetLogEntity
import com.antrenmanim.data.local.entity.WorkoutDayEntity
import com.antrenmanim.data.local.entity.WorkoutSessionEntity
import com.antrenmanim.data.settings.AppSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class AntrenmanimBackupV1(
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val programs: List<ProgramEntity> = emptyList(),
    val days: List<WorkoutDayEntity> = emptyList(),
    val exercises: List<ExerciseEntity> = emptyList(),
    val sessions: List<WorkoutSessionEntity> = emptyList(),
    val setLogs: List<SetLogEntity> = emptyList(),
    val settings: AppSettings = AppSettings()
)

object BackupSerializer {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(backup: AntrenmanimBackupV1): String = json.encodeToString(backup)

    fun decode(rawJson: String): AntrenmanimBackupV1 = json.decodeFromString(rawJson)
}
