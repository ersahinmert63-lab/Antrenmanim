package com.antrenmanim.data.repository

import androidx.room.withTransaction
import com.antrenmanim.data.backup.AntrenmanimBackupV1
import com.antrenmanim.data.backup.BackupSerializer
import com.antrenmanim.data.engine.ProgressionEngine
import com.antrenmanim.data.engine.ProgressionSuggestion
import com.antrenmanim.data.engine.StreakCalculator
import com.antrenmanim.data.engine.StreakSummary
import com.antrenmanim.data.local.AntrenmanimDatabase
import com.antrenmanim.data.local.entity.ExerciseEntity
import com.antrenmanim.data.local.entity.ProgramEntity
import com.antrenmanim.data.local.entity.SetLogEntity
import com.antrenmanim.data.local.entity.WorkoutDayEntity
import com.antrenmanim.data.local.entity.WorkoutSessionEntity
import com.antrenmanim.data.settings.AppSettings
import com.antrenmanim.parser.model.BlockType
import com.antrenmanim.parser.model.CalisthenicsFormat
import com.antrenmanim.parser.model.ConfidenceLevel
import com.antrenmanim.parser.model.Equipment
import com.antrenmanim.parser.model.ExerciseCategory
import com.antrenmanim.parser.model.Laterality
import com.antrenmanim.parser.model.ParsedDay
import com.antrenmanim.parser.model.ParsedExercise
import com.antrenmanim.parser.model.ParsedProgram
import com.antrenmanim.parser.model.ProgressionLevel
import com.antrenmanim.parser.model.WorkoutSection
import com.antrenmanim.parser.model.confidenceLevelFor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.Locale

data class ProgramWithDetails(
    val program: ProgramEntity,
    val days: List<DayWithExercises>
)

data class DayWithExercises(
    val day: WorkoutDayEntity,
    val exercises: List<ExerciseEntity>
)

data class ProgramDayOption(
    val dayId: Long,
    val orderIndex: Int,
    val title: String,
    val shortLabel: String,
    val exerciseCount: Int,
    val totalSets: Int
)

data class TodayWorkoutInfo(
    val programId: Long,
    val programName: String,
    val dayId: Long,
    val dayTitle: String,
    val exerciseCount: Int,
    val totalSets: Int,
    val availableDays: List<ProgramDayOption> = emptyList(),
    val isManuallySelected: Boolean = false
)

data class ExercisePerformanceSummary(
    val exerciseName: String,
    val dateMillis: Long,
    val summaryText: String,
    val bestWeightKg: Float?,
    val bestReps: Int
)

data class ExerciseProgressPoint(
    val timestamp: Long,
    val value: Float,
    val label: String
)

data class CompletedSetInput(
    val exerciseId: Long,
    val exerciseName: String,
    val setNumber: Int,
    val repsCompleted: Int,
    val holdSecondsCompleted: Int?,
    val weightKg: Float?,
    val rpeActual: Float?
)

data class WorkoutSaveResult(
    val sessionId: Long,
    val prExerciseNames: List<String>,
    val suggestions: List<ProgressionSuggestion>,
    val totalSets: Int,
    val totalReps: Int,
    val totalVolumeKg: Float
)

private val ACCENT_PALETTE = listOf(0xFFC8FF00, 0xFF00E5FF, 0xFF7BFF7A, 0xFFFFB800)

class WorkoutRepository(
    private val database: AntrenmanimDatabase
) {
    private val dao = database.dao()

    fun observePrograms(): Flow<List<ProgramEntity>> = dao.observeAllPrograms()

    fun observeAllSessions(): Flow<List<WorkoutSessionEntity>> = dao.observeAllSessions()

    fun observeStreakSummary(): Flow<StreakSummary> =
        dao.observeAllSessions().map { StreakCalculator.calculate(it) }

    fun observeCompletedWeekdays(): Flow<Set<Int>> =
        dao.observeAllSessions().map { StreakCalculator.completedWeekdaysThisWeek(it) }

    fun observeLoggedExerciseNames(): Flow<List<String>> = dao.observeLoggedExerciseNames()

    fun observeDaysWithExercises(programId: Long): Flow<List<DayWithExercises>> =
        combine(
            dao.observeDaysForProgram(programId),
            dao.observeAllSetLogs()
        ) { days, _ ->
            days.map { day ->
                DayWithExercises(
                    day = day,
                    exercises = dao.getExercisesForDay(day.id)
                )
            }
        }

    fun observeTodayWorkout(selectedDayIdFlow: Flow<Long?> = flowOf(null)): Flow<TodayWorkoutInfo?> =
        combine(
            dao.observeAllPrograms(),
            dao.observeAllSessions(),
            selectedDayIdFlow
        ) { programs, sessions, selectedDayId ->
            val active = programs.firstOrNull { it.isActive } ?: programs.firstOrNull() ?: return@combine null
            val days = dao.getDaysForProgram(active.id)
            if (days.isEmpty()) return@combine null

            val dayOptions = days.map { day ->
                val exList = dao.getExercisesForDay(day.id)
                ProgramDayOption(
                    dayId = day.id,
                    orderIndex = day.orderIndex,
                    title = day.title,
                    shortLabel = buildShortDayLabel(day.orderIndex, day.title),
                    exerciseCount = exList.size,
                    totalSets = exList.sumOf { it.sets }
                )
            }

            val manuallyPickedDay = if (selectedDayId != null) {
                days.firstOrNull { it.id == selectedDayId }
            } else {
                null
            }

            val todayWeekday = LocalDate.now().dayOfWeek.value
            val byWeekday = days.firstOrNull { it.weekdayIndex == todayWeekday }
            val chosenDay = when {
                manuallyPickedDay != null -> manuallyPickedDay
                byWeekday != null -> byWeekday
                else -> {
                    val lastSessionForProg = sessions.firstOrNull { it.programId == active.id }
                    if (lastSessionForProg == null) {
                        days.first()
                    } else {
                        val lastIdx = days.indexOfFirst { it.id == lastSessionForProg.dayId }
                        days[(lastIdx + 1) % days.size]
                    }
                }
            }
            val chosenOption = dayOptions.firstOrNull { it.dayId == chosenDay.id }
            TodayWorkoutInfo(
                programId = active.id,
                programName = active.name,
                dayId = chosenDay.id,
                dayTitle = chosenDay.title,
                exerciseCount = chosenOption?.exerciseCount ?: 0,
                totalSets = chosenOption?.totalSets ?: 0,
                availableDays = dayOptions,
                isManuallySelected = manuallyPickedDay != null
            )
        }

    private fun buildShortDayLabel(orderIndex: Int, title: String): String {
        val dayPrefix = "Gün ${orderIndex + 1}"
        val focusPart = when {
            title.contains("—") -> title.substringAfter("—")
            title.contains(" - ") -> title.substringAfter(" - ")
            else -> ""
        }.trim()
            .substringBefore(" - ")
            .substringBefore(" — ")
            .trim()
        return if (focusPart.isNotEmpty() && !focusPart.equals(dayPrefix, ignoreCase = true)) {
            val shortened = if (focusPart.length > 16) focusPart.take(15).trimEnd() + "…" else focusPart
            "$dayPrefix · $shortened"
        } else {
            dayPrefix
        }
    }

    suspend fun findProgramByHash(hash: String): ProgramEntity? =
        if (hash.isBlank()) null else dao.findProgramByHash(hash)

    suspend fun getProgramWithDetails(programId: Long): ProgramWithDetails? {
        val program = dao.getProgramById(programId) ?: return null
        val days = dao.getDaysForProgram(programId).map { day ->
            DayWithExercises(day = day, exercises = dao.getExercisesForDay(day.id))
        }
        return ProgramWithDetails(program = program, days = days)
    }

    suspend fun saveParsedProgram(
        parsed: ParsedProgram,
        fileName: String?,
        makeActive: Boolean = true
    ): Long = database.withTransaction {
        val existingCount = dao.getAllPrograms().size
        val accent = ACCENT_PALETTE[existingCount % ACCENT_PALETTE.size]
        val programId = dao.insertProgram(
            ProgramEntity(
                name = parsed.suggestedName.trim().ifEmpty { "Yeni Program" },
                sourceFileName = fileName,
                sourceHash = parsed.sourceHash.takeIf { it.isNotBlank() },
                createdAt = System.currentTimeMillis(),
                isActive = makeActive,
                colorAccentHex = accent
            )
        )
        if (makeActive) {
            dao.setActiveProgram(programId)
        }

        insertDaysAndExercises(programId, parsed.days)
        programId
    }

    suspend fun loadProgramAsDraft(programId: Long): ParsedProgram? {
        val details = getProgramWithDetails(programId) ?: return null
        val days = details.days.mapIndexed { dayIndex, dwe ->
            ParsedDay(
                title = dwe.day.title,
                dayIndex = dayIndex,
                exercises = dwe.exercises.map { ex ->
                    ParsedExercise(
                        name = ex.name,
                        sets = ex.sets,
                        reps = ex.reps,
                        holdSeconds = ex.holdSeconds,
                        restSeconds = ex.restSeconds,
                        tempo = ex.tempo,
                        rpe = ex.rpe,
                        weight = ex.targetWeight,
                        notes = ex.notes,
                        blockType = safeEnumValue(ex.blockType, BlockType.NORMAL),
                        blockGroup = ex.blockGroup,
                        blockDurationMinutes = ex.blockDurationMinutes,
                        confidence = ex.confidence,
                        confidenceLevel = confidenceLevelFor(ex.confidence),
                        rawLine = ex.sourceQuote ?: ex.name,
                        category = safeEnumValue(ex.category, ExerciseCategory.DYNAMIC_PUSH),
                        equipment = safeEnumValue(ex.equipment, Equipment.FLOOR),
                        progressionLevel = safeEnumValue(ex.progressionLevel, ProgressionLevel.UNSPECIFIED),
                        targetMuscleOrSkill = ex.targetMuscleOrSkill,
                        laterality = safeEnumValue(ex.laterality, Laterality.BILATERAL),
                        section = safeEnumValue(ex.section, WorkoutSection.MAIN),
                        trainingFormat = safeEnumValue(ex.trainingFormat, CalisthenicsFormat.STANDARD),
                        canonicalName = ex.canonicalName,
                        sourcePage = ex.sourcePage,
                        sourceQuote = ex.sourceQuote
                    )
                }
            )
        }
        return ParsedProgram(
            suggestedName = details.program.name,
            days = days,
            unparsedLines = emptyList(),
            sourceHash = details.program.sourceHash.orEmpty(),
            usedOcr = false
        )
    }

    suspend fun updateExistingProgram(
        programId: Long,
        updated: ParsedProgram
    ) = database.withTransaction {
        val existing = dao.getProgramById(programId) ?: return@withTransaction
        dao.updateProgram(
            existing.copy(
                name = updated.suggestedName.trim().ifEmpty { existing.name }
            )
        )
        dao.deleteDaysForProgram(programId)
        insertDaysAndExercises(programId, updated.days)
    }

    private suspend fun insertDaysAndExercises(
        programId: Long,
        days: List<ParsedDay>
    ) {
        days.forEachIndexed { dayIndex, parsedDay ->
            val dayId = dao.insertDay(
                WorkoutDayEntity(
                    programId = programId,
                    orderIndex = dayIndex,
                    title = parsedDay.title.trim().ifEmpty { "Gün ${dayIndex + 1}" },
                    weekdayIndex = inferWeekdayIndex(parsedDay.title)
                )
            )
            val entities = parsedDay.exercises.mapIndexed { exIndex, ex ->
                ExerciseEntity(
                    dayId = dayId,
                    orderIndex = exIndex,
                    name = ex.name.trim(),
                    sets = ex.sets.coerceAtLeast(1),
                    reps = ex.reps,
                    holdSeconds = ex.holdSeconds,
                    restSeconds = ex.restSeconds,
                    tempo = ex.tempo,
                    rpe = ex.rpe,
                    targetWeight = ex.weight,
                    notes = ex.notes,
                    blockType = ex.blockType.name,
                    blockGroup = ex.blockGroup,
                    blockDurationMinutes = ex.blockDurationMinutes,
                    confidence = ex.confidence,
                    category = ex.category.name,
                    equipment = ex.equipment.name,
                    progressionLevel = ex.progressionLevel.name,
                    targetMuscleOrSkill = ex.targetMuscleOrSkill,
                    laterality = ex.laterality.name,
                    section = ex.section.name,
                    trainingFormat = ex.trainingFormat.name,
                    canonicalName = ex.canonicalName,
                    sourcePage = ex.sourcePage,
                    sourceQuote = ex.sourceQuote
                )
            }
            if (entities.isNotEmpty()) {
                dao.insertExercises(entities)
            }
        }
    }

    private inline fun <reified T : Enum<T>> safeEnumValue(raw: String, default: T): T =
        runCatching { enumValueOf<T>(raw) }.getOrDefault(default)

    suspend fun setActiveProgram(programId: Long) {
        dao.setActiveProgram(programId)
    }

    suspend fun deleteProgram(programId: Long) {
        dao.deleteProgramById(programId)
    }

    suspend fun getLastExercisePerformance(exerciseName: String): ExercisePerformanceSummary? {
        val logs = dao.getSetLogsForExerciseName(exerciseName)
        if (logs.isEmpty()) return null
        val latestSessionId = logs.first().sessionId
        val latestLogs = logs.filter { it.sessionId == latestSessionId }.sortedBy { it.setNumber }
        val first = latestLogs.first()
        val bestWeight = latestLogs.mapNotNull { it.weightKg }.maxOrNull()
        val bestReps = latestLogs.maxOfOrNull { it.repsCompleted } ?: 0
        val holdAvg = latestLogs.mapNotNull { it.holdSecondsCompleted }.takeIf { it.isNotEmpty() }?.maxOrNull()

        val summaryText = when {
            holdAvg != null && holdAvg > 0 -> "${latestLogs.size}x${holdAvg}sn"
            bestWeight != null && bestWeight > 0f -> {
                val wText = ProgressionEngine.formatKg(bestWeight)
                "${latestLogs.size}x$bestReps @ ${wText}kg"
            }
            else -> "${latestLogs.size}x$bestReps tekrar"
        }

        return ExercisePerformanceSummary(
            exerciseName = exerciseName,
            dateMillis = first.loggedAt,
            summaryText = summaryText,
            bestWeightKg = bestWeight,
            bestReps = bestReps
        )
    }

    suspend fun getProgressionSuggestionsForDay(dayId: Long): List<ProgressionSuggestion> {
        val exercises = dao.getExercisesForDay(dayId)
        val result = mutableListOf<ProgressionSuggestion>()
        for (ex in exercises) {
            val allLogs = dao.getSetLogsForExerciseName(ex.name)
            if (allLogs.isEmpty()) continue
            val lastSessionId = allLogs.first().sessionId
            val lastSessionLogs = allLogs.filter { it.sessionId == lastSessionId }
            ProgressionEngine.evaluate(ex, lastSessionLogs)?.let { result.add(it) }
        }
        return result
    }

    suspend fun applyProgression(suggestion: ProgressionSuggestion) {
        dao.applyExerciseProgression(
            exerciseId = suggestion.exerciseId,
            reps = suggestion.newReps,
            targetWeight = suggestion.newTargetWeight,
            holdSeconds = suggestion.newHoldSeconds
        )
    }

    suspend fun saveCompletedWorkout(
        programId: Long,
        dayId: Long,
        programName: String,
        dayTitle: String,
        startedAt: Long,
        finishedAt: Long,
        completedSets: List<CompletedSetInput>
    ): WorkoutSaveResult = database.withTransaction {
        val durationSeconds = ((finishedAt - startedAt) / 1000L).toInt().coerceAtLeast(1)
        val totalSets = completedSets.size
        val totalReps = completedSets.sumOf { it.repsCompleted }
        val totalVolume = completedSets.sumOf { set ->
            val w = set.weightKg ?: 0f
            (w * set.repsCompleted).toDouble()
        }.toFloat()

        // Kişisel rekor (PR) tespiti — önceki tüm kayıtlarla karşılaştır
        val prExercises = mutableSetOf<String>()
        val enrichedLogs = mutableListOf<SetLogEntity>()

        for (set in completedSets) {
            val prevLogs = dao.getSetLogsForExerciseName(set.exerciseName)
            val prevBestScore = prevLogs.maxOfOrNull { scoreForPr(it.weightKg, it.repsCompleted, it.holdSecondsCompleted) } ?: 0f
            val currentScore = scoreForPr(set.weightKg, set.repsCompleted, set.holdSecondsCompleted)
            val isPr = prevLogs.isNotEmpty() && currentScore > prevBestScore && currentScore > 0f
            if (isPr) prExercises.add(set.exerciseName)

            enrichedLogs.add(
                SetLogEntity(
                    sessionId = 0L, // doldurulacak
                    exerciseId = set.exerciseId,
                    exerciseName = set.exerciseName,
                    setNumber = set.setNumber,
                    repsCompleted = set.repsCompleted,
                    holdSecondsCompleted = set.holdSecondsCompleted,
                    weightKg = set.weightKg,
                    rpeActual = set.rpeActual,
                    isPr = isPr,
                    loggedAt = finishedAt
                )
            )
        }

        val sessionId = dao.insertSession(
            WorkoutSessionEntity(
                programId = programId,
                dayId = dayId,
                programName = programName,
                dayTitle = dayTitle,
                startedAt = startedAt,
                finishedAt = finishedAt,
                durationSeconds = durationSeconds,
                totalSetsCompleted = totalSets,
                totalRepsCompleted = totalReps,
                totalVolumeKg = totalVolume,
                prCount = prExercises.size
            )
        )

        if (enrichedLogs.isNotEmpty()) {
            dao.insertSetLogs(enrichedLogs.map { it.copy(sessionId = sessionId) })
        }

        // İlerleme önerileri
        val dayExercises = dao.getExercisesForDay(dayId)
        val suggestions = mutableListOf<ProgressionSuggestion>()
        for (ex in dayExercises) {
            val exLogs = enrichedLogs.filter { it.exerciseId == ex.id }
            ProgressionEngine.evaluate(ex, exLogs)?.let { suggestions.add(it) }
        }

        WorkoutSaveResult(
            sessionId = sessionId,
            prExerciseNames = prExercises.toList(),
            suggestions = suggestions,
            totalSets = totalSets,
            totalReps = totalReps,
            totalVolumeKg = totalVolume
        )
    }

    suspend fun getExerciseProgressSeries(exerciseName: String): List<ExerciseProgressPoint> {
        val logs = dao.getSetLogsForExerciseName(exerciseName).sortedBy { it.loggedAt }
        if (logs.isEmpty()) return emptyList()
        return logs.groupBy { it.sessionId }.values.map { sessionLogs ->
            val ts = sessionLogs.maxOf { it.loggedAt }
            val maxWeight = sessionLogs.mapNotNull { it.weightKg }.maxOrNull() ?: 0f
            val maxHold = sessionLogs.mapNotNull { it.holdSecondsCompleted }.maxOrNull() ?: 0
            val maxReps = sessionLogs.maxOf { it.repsCompleted }
            when {
                maxWeight > 0f -> ExerciseProgressPoint(ts, maxWeight, "${ProgressionEngine.formatKg(maxWeight)} kg")
                maxHold > 0 -> ExerciseProgressPoint(ts, maxHold.toFloat(), "${maxHold} sn")
                else -> ExerciseProgressPoint(ts, maxReps.toFloat(), "$maxReps tek.")
            }
        }
    }

    suspend fun exportBackupJson(settings: AppSettings): String {
        val backup = AntrenmanimBackupV1(
            programs = dao.getAllPrograms(),
            days = dao.getAllDays(),
            exercises = dao.getAllExercises(),
            sessions = dao.getAllSessions(),
            setLogs = dao.getAllSetLogs(),
            settings = settings
        )
        return BackupSerializer.encode(backup)
    }

    suspend fun importBackupJson(rawJson: String): AppSettings {
        val backup = BackupSerializer.decode(rawJson)
        database.withTransaction {
            dao.clearSetLogs()
            dao.clearSessions()
            dao.clearExercises()
            dao.clearDays()
            dao.clearPrograms()

            backup.programs.forEach { dao.insertProgram(it) }
            if (backup.days.isNotEmpty()) dao.insertDays(backup.days)
            if (backup.exercises.isNotEmpty()) dao.insertExercises(backup.exercises)
            backup.sessions.forEach { dao.insertSession(it) }
            if (backup.setLogs.isNotEmpty()) dao.insertSetLogs(backup.setLogs)
        }
        return backup.settings
    }

    private fun scoreForPr(weightKg: Float?, reps: Int, holdSeconds: Int?): Float {
        return when {
            holdSeconds != null && holdSeconds > 0 -> holdSeconds.toFloat()
            weightKg != null && weightKg > 0f -> weightKg * (1f + reps / 30f) // Epley 1RM yaklaşımı
            else -> reps.toFloat()
        }
    }

    private fun inferWeekdayIndex(title: String): Int? {
        val l = title.lowercase(Locale("tr", "TR"))
        return when {
            l.contains("pazartesi") || l.contains("monday") -> 1
            l.contains("salı") || l.contains("sali") || l.contains("tuesday") -> 2
            l.contains("çarşamba") || l.contains("carsamba") || l.contains("wednesday") -> 3
            l.contains("perşembe") || l.contains("persembe") || l.contains("thursday") -> 4
            l.contains("cuma") && !l.contains("cumartesi") || l.contains("friday") -> 5
            l.contains("cumartesi") || l.contains("saturday") -> 6
            l.contains("pazar") || l.contains("sunday") -> 7
            else -> null
        }
    }
}
