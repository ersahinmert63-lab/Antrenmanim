package com.antrenmanim.ui

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.antrenmanim.data.engine.ProgressionSuggestion
import com.antrenmanim.data.engine.StreakSummary
import com.antrenmanim.data.local.entity.ProgramEntity
import com.antrenmanim.data.local.entity.WorkoutSessionEntity
import com.antrenmanim.data.repository.CompletedSetInput
import com.antrenmanim.data.repository.DayWithExercises
import com.antrenmanim.data.repository.ExercisePerformanceSummary
import com.antrenmanim.data.repository.ExerciseProgressPoint
import com.antrenmanim.data.repository.TodayWorkoutInfo
import com.antrenmanim.data.settings.AppSettings
import com.antrenmanim.parser.ai.AnalysisDiscrepancy
import com.antrenmanim.parser.ai.AnalysisSourceLabel
import com.antrenmanim.parser.ai.DiscrepancyResolution
import com.antrenmanim.parser.model.ParsedProgram
import com.antrenmanim.timer.TimerUiState
import com.antrenmanim.ui.animation.AgslNeonBackground
import com.antrenmanim.ui.screens.HomeScreen
import com.antrenmanim.ui.screens.PdfImportReviewScreen
import com.antrenmanim.ui.screens.ProgramDetailScreen
import com.antrenmanim.ui.screens.SettingsScreen
import com.antrenmanim.ui.screens.StatsScreen
import com.antrenmanim.ui.screens.WorkoutPlayerScreen
import com.antrenmanim.ui.screens.WorkoutSummaryData
import com.antrenmanim.ui.screens.WorkoutSummaryScreen

object Routes {
    const val HOME = "home"
    const val IMPORT_REVIEW = "import_review"
    const val PROGRAM_DETAIL = "program/{programId}?dayId={dayId}"
    const val WORKOUT_PLAYER = "workout/{programId}/{dayId}?exerciseId={exerciseId}"
    const val SUMMARY = "summary"
    const val STATS = "stats"
    const val SETTINGS = "settings"

    fun programDetail(programId: Long, dayId: Long? = null): String =
        if (dayId != null && dayId > 0L) "program/$programId?dayId=$dayId" else "program/$programId"
    fun workoutPlayer(programId: Long, dayId: Long, exerciseId: Long? = null): String =
        if (exerciseId != null && exerciseId > 0L) "workout/$programId/$dayId?exerciseId=$exerciseId"
        else "workout/$programId/$dayId"
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AntrenmanimRootApp(
    programs: List<ProgramEntity>,
    todayWorkout: TodayWorkoutInfo?,
    streakSummary: StreakSummary,
    completedWeekdays: Set<Int>,
    sessions: List<WorkoutSessionEntity>,
    loggedExerciseNames: List<String>,
    selectedExerciseSeries: List<ExerciseProgressPoint>,
    settings: AppSettings,
    timerState: TimerUiState,
    draftProgram: ParsedProgram?,
    duplicateProgramName: String?,
    isManualDraft: Boolean,
    isEditExistingDraft: Boolean = false,
    draftInitialDayIndex: Int = 0,
    draftAnalysisSource: AnalysisSourceLabel = AnalysisSourceLabel.RULE_BASED,
    draftStatusNotice: String? = null,
    draftDiscrepancies: List<AnalysisDiscrepancy> = emptyList(),
    nanoStatusText: String = "Kontrol ediliyor...",
    hasCloudApiKey: Boolean = false,
    maskedApiKey: String = "",
    mineruTestStatus: String? = null,
    onTestMinerUServer: (String) -> Unit = {},
    onSaveCloudApiKey: (String) -> Unit = {},
    onClearCloudApiKey: () -> Unit = {},
    onResolveDiscrepancy: (AnalysisDiscrepancy, DiscrepancyResolution) -> Unit = { _, _ -> },
    lastSummary: WorkoutSummaryData?,
    selectedProgramDays: List<DayWithExercises>,
    lastPerformances: Map<String, ExercisePerformanceSummary>,
    daySuggestions: Map<Long, ProgressionSuggestion>,
    autoNavigateToImportToken: Int,
    onPickPdf: () -> Unit,
    onImportMinerU: () -> Unit = {},
    onCreateManualDraft: () -> Unit,
    onUpdateDraft: (ParsedProgram) -> Unit,
    onSaveDraft: (ParsedProgram, () -> Unit) -> Unit,
    onLoadProgramDetail: (Long) -> Unit,
    onEditProgram: (programId: Long, initialDayIndex: Int) -> Unit = { _, _ -> },
    onSelectTodayDay: (Long) -> Unit = {},
    onSetActiveProgram: (Long) -> Unit,
    onDeleteProgram: (Long) -> Unit,
    onSelectStatsExercise: (String) -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onApplyProgression: (ProgressionSuggestion) -> Unit,
    onFinishWorkout: (
        programId: Long,
        programName: String,
        dayId: Long,
        dayTitle: String,
        startedAt: Long,
        finishedAt: Long,
        sets: List<CompletedSetInput>,
        onReady: () -> Unit
    ) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit
) {
    val navController = rememberNavController()
    var lastHandledImportToken by remember { mutableStateOf(0) }

    LaunchedEffect(autoNavigateToImportToken, draftProgram) {
        if (autoNavigateToImportToken > lastHandledImportToken && draftProgram != null) {
            lastHandledImportToken = autoNavigateToImportToken
            navController.navigate(Routes.IMPORT_REVIEW)
        }
    }

    AgslNeonBackground(
        shaderEnabled = settings.shaderEnabled,
        reduceMotion = settings.reduceMotion
    ) {
        SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                enterTransition = {
                    if (settings.reduceMotion) fadeIn(tween(80))
                    else fadeIn(tween(240)) + slideInHorizontally(tween(260)) { it / 12 }
                },
                exitTransition = {
                    if (settings.reduceMotion) fadeOut(tween(80))
                    else fadeOut(tween(200)) + slideOutHorizontally(tween(220)) { -it / 16 }
                },
                popEnterTransition = {
                    if (settings.reduceMotion) fadeIn(tween(80))
                    else fadeIn(tween(220)) + slideInHorizontally(tween(240)) { -it / 14 }
                },
                popExitTransition = {
                    if (settings.reduceMotion) fadeOut(tween(80))
                    else fadeOut(tween(200)) + slideOutHorizontally(tween(220)) { it / 12 }
                }
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        programs = programs,
                        todayWorkout = todayWorkout,
                        streakSummary = streakSummary,
                        completedWeekdays = completedWeekdays,
                        reduceMotion = settings.reduceMotion,
                        onPickPdf = onPickPdf,
                        onImportMinerU = onImportMinerU,
                        onCreateManual = onCreateManualDraft,
                        onOpenProgram = { id ->
                            onLoadProgramDetail(id)
                            navController.navigate(Routes.programDetail(id))
                        },
                        onStartTodayWorkout = { progId, dayId ->
                            onLoadProgramDetail(progId)
                            navController.navigate(Routes.workoutPlayer(progId, dayId))
                        },
                        onSelectTodayDay = onSelectTodayDay,
                        onOpenProgramDay = { progId, dayId ->
                            onLoadProgramDetail(progId)
                            navController.navigate(Routes.programDetail(progId, dayId))
                        },
                        onEditProgram = { progId -> onEditProgram(progId, 0) },
                        onSetActiveProgram = onSetActiveProgram,
                        onDeleteProgram = onDeleteProgram,
                        onOpenStats = { navController.navigate(Routes.STATS) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedContentScope = this@composable
                    )
                }

                composable(Routes.IMPORT_REVIEW) {
                    val draft = draftProgram
                    if (draft != null) {
                        PdfImportReviewScreen(
                            draft = draft,
                            duplicateProgramName = duplicateProgramName,
                            isManualMode = isManualDraft,
                            isEditExistingMode = isEditExistingDraft,
                            initialDayIndex = draftInitialDayIndex,
                            reduceMotion = settings.reduceMotion,
                            analysisSource = draftAnalysisSource,
                            statusNotice = draftStatusNotice,
                            discrepancies = draftDiscrepancies,
                            onResolveDiscrepancy = onResolveDiscrepancy,
                            onBack = { navController.popBackStack() },
                            onUpdateDraft = onUpdateDraft,
                            onSaveProgram = { finalized ->
                                onSaveDraft(finalized) {
                                    if (isEditExistingDraft) {
                                        navController.popBackStack()
                                    } else {
                                        navController.popBackStack(Routes.HOME, inclusive = false)
                                    }
                                }
                            }
                        )
                    } else {
                        Box(Modifier.fillMaxSize())
                    }
                }

                composable(
                    route = Routes.PROGRAM_DETAIL,
                    arguments = listOf(
                        navArgument("programId") { type = NavType.LongType },
                        navArgument("dayId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        }
                    )
                ) { entry ->
                    val programId = entry.arguments?.getLong("programId") ?: 0L
                    val initialDayId = entry.arguments?.getLong("dayId")?.takeIf { it > 0L }
                    LaunchedEffect(programId) { onLoadProgramDetail(programId) }
                    val program = programs.firstOrNull { it.id == programId }
                    ProgramDetailScreen(
                        program = program,
                        days = selectedProgramDays,
                        lastPerformances = lastPerformances,
                        suggestions = daySuggestions,
                        reduceMotion = settings.reduceMotion,
                        initialDayId = initialDayId,
                        onSelectActiveDay = onSelectTodayDay,
                        onEditProgram = onEditProgram,
                        onBack = { navController.popBackStack() },
                        onStartWorkout = { dayId ->
                            navController.navigate(Routes.workoutPlayer(programId, dayId))
                        },
                        onStartWorkoutAt = { dayId, exId ->
                            navController.navigate(Routes.workoutPlayer(programId, dayId, exId))
                        },
                        onApplyProgression = onApplyProgression,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedContentScope = this@composable
                    )
                }

                composable(
                    route = Routes.WORKOUT_PLAYER,
                    arguments = listOf(
                        navArgument("programId") { type = NavType.LongType },
                        navArgument("dayId") { type = NavType.LongType },
                        navArgument("exerciseId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        }
                    )
                ) { entry ->
                    val programId = entry.arguments?.getLong("programId") ?: 0L
                    val dayId = entry.arguments?.getLong("dayId") ?: 0L
                    val initialExerciseId = entry.arguments?.getLong("exerciseId")?.takeIf { it > 0L }
                    LaunchedEffect(programId) { onLoadProgramDetail(programId) }
                    val program = programs.firstOrNull { it.id == programId }
                    val dayWithEx = selectedProgramDays.firstOrNull { it.day.id == dayId }
                    WorkoutPlayerScreen(
                        programId = programId,
                        programName = program?.name ?: "Program",
                        dayId = dayId,
                        dayTitle = dayWithEx?.day?.title ?: "Antrenman",
                        exercises = dayWithEx?.exercises.orEmpty(),
                        timerState = timerState,
                        settings = settings,
                        initialExerciseId = initialExerciseId,
                        onExitWithoutSaving = { navController.popBackStack() },
                        onFinishWorkout = { started, finished, completedSets ->
                            onFinishWorkout(
                                programId,
                                program?.name ?: "Program",
                                dayId,
                                dayWithEx?.day?.title ?: "Antrenman",
                                started,
                                finished,
                                completedSets
                            ) {
                                navController.navigate(Routes.SUMMARY) {
                                    popUpTo(Routes.HOME) { inclusive = false }
                                }
                            }
                        },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedContentScope = this@composable
                    )
                }

                composable(Routes.SUMMARY) {
                    val summary = lastSummary
                    if (summary != null) {
                        WorkoutSummaryScreen(
                            summary = summary,
                            reduceMotion = settings.reduceMotion,
                            onApplyProgression = onApplyProgression,
                            onDone = { navController.popBackStack(Routes.HOME, inclusive = false) }
                        )
                    } else {
                        Box(Modifier.fillMaxSize())
                    }
                }

                composable(Routes.STATS) {
                    StatsScreen(
                        streakSummary = streakSummary,
                        sessions = sessions,
                        loggedExerciseNames = loggedExerciseNames,
                        selectedExerciseSeries = selectedExerciseSeries,
                        onSelectExercise = onSelectStatsExercise,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        settings = settings,
                        nanoStatusText = nanoStatusText,
                        hasCloudApiKey = hasCloudApiKey,
                        maskedApiKey = maskedApiKey,
                        mineruTestStatus = mineruTestStatus,
                        onTestMinerUServer = onTestMinerUServer,
                        onSaveCloudApiKey = onSaveCloudApiKey,
                        onClearCloudApiKey = onClearCloudApiKey,
                        onUpdateSettings = onUpdateSettings,
                        onExportJson = onExportJson,
                        onImportJson = onImportJson,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
