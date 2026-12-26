package com.antrenmanim.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.antrenmanim.data.engine.ProgressionEngine
import com.antrenmanim.data.local.entity.ExerciseEntity
import com.antrenmanim.data.repository.CompletedSetInput
import com.antrenmanim.data.settings.AppSettings
import com.antrenmanim.timer.TimerPhase
import com.antrenmanim.timer.TimerUiState
import com.antrenmanim.timer.WorkoutTimerService
import com.antrenmanim.ui.animation.MascotState
import com.antrenmanim.ui.animation.PressScaleButton
import com.antrenmanim.ui.animation.PressScaleOutlinedButton
import com.antrenmanim.ui.animation.RestRingCanvas
import com.antrenmanim.ui.animation.WorkoutMascotCanvas
import com.antrenmanim.ui.components.BlockTypeBadge
import com.antrenmanim.ui.components.CalisthenicsMetaBadges
import com.antrenmanim.ui.components.NeonBadge
import com.antrenmanim.ui.components.formatDurationMmSs
import com.antrenmanim.ui.components.formatTargetMetric
import com.antrenmanim.ui.theme.GymColors
import com.antrenmanim.ui.theme.GymRadii
import kotlinx.coroutines.delay

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun WorkoutPlayerScreen(
    programId: Long,
    programName: String,
    dayId: Long,
    dayTitle: String,
    exercises: List<ExerciseEntity>,
    timerState: TimerUiState,
    settings: AppSettings,
    initialExerciseId: Long? = null,
    onExitWithoutSaving: () -> Unit,
    onFinishWorkout: (startedAt: Long, finishedAt: Long, completedSets: List<CompletedSetInput>) -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedContentScope: AnimatedContentScope? = null
) {
    val context = LocalContext.current
    val view = LocalView.current

    // Ekranı açık tut ayarı
    DisposableEffect(settings.keepScreenOn) {
        val window = (view.context as? Activity)?.window
        if (settings.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val startedAt = remember { System.currentTimeMillis() }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            elapsedSeconds = ((System.currentTimeMillis() - startedAt) / 1000L).toInt()
            delay(1000L)
        }
    }

    var currentExerciseIdx by remember { mutableIntStateOf(0) }
    var currentSetNumber by remember { mutableIntStateOf(1) }
    var appliedInitialExercise by remember(dayId, initialExerciseId) { mutableStateOf(false) }
    var celebrationPulseKey by remember { mutableIntStateOf(0) }
    var showExitConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(exercises, initialExerciseId) {
        if (!appliedInitialExercise && initialExerciseId != null && initialExerciseId > 0L && exercises.isNotEmpty()) {
            val foundIdx = exercises.indexOfFirst { it.id == initialExerciseId }
            if (foundIdx >= 0) {
                currentExerciseIdx = foundIdx
                currentSetNumber = 1
                appliedInitialExercise = true
            }
        }
    }

    val completedSets = remember { mutableStateListOf<CompletedSetInput>() }

    val currentExercise = exercises.getOrNull(currentExerciseIdx)
    if (currentExercise == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Bu günde hareket bulunamadı.", color = GymColors.TextSecondary)
        }
        return
    }

    val isHoldExercise = (currentExercise.holdSeconds ?: 0) > 0
    val defaultReps = ProgressionEngine.parseTargetMinReps(currentExercise.reps) ?: 10
    val defaultWeight = ProgressionEngine.parseNumericKg(currentExercise.targetWeight) ?: 0f

    var loggedReps by remember(currentExercise.id, currentSetNumber) { mutableIntStateOf(defaultReps) }
    var loggedWeight by remember(currentExercise.id, currentSetNumber) { mutableFloatStateOf(defaultWeight) }
    var loggedRpe by remember(currentExercise.id, currentSetNumber) { mutableFloatStateOf(8f) }

    val totalTargetSets = exercises.sumOf { it.sets.coerceAtLeast(1) }.coerceAtLeast(1)
    val completedFraction = (completedSets.size.toFloat() / totalTargetSets.toFloat()).coerceIn(0f, 1f)

    // Sıradaki tamamlanmamış hareket/set hedefi (gün içi serbest seçimle uyumlu)
    fun findNextIncompleteTarget(extraDoneForCurrentId: Long? = null): Pair<Int, Int>? {
        val currentEx = exercises.getOrNull(currentExerciseIdx) ?: return null
        val currentDone = completedSets.count { it.exerciseId == currentEx.id } +
            (if (extraDoneForCurrentId == currentEx.id) 1 else 0)
        if (currentDone < currentEx.sets.coerceAtLeast(1)) {
            return currentExerciseIdx to (currentDone + 1)
        }
        if (exercises.isNotEmpty()) {
            for (offset in 1 until exercises.size) {
                val idx = (currentExerciseIdx + offset) % exercises.size
                val ex = exercises[idx]
                val done = completedSets.count { it.exerciseId == ex.id } +
                    (if (extraDoneForCurrentId == ex.id) 1 else 0)
                if (done < ex.sets.coerceAtLeast(1)) {
                    return idx to (done + 1)
                }
            }
        }
        return null
    }

    // Sıradaki set / hareket önizlemesi
    val nextSetLabel = remember(currentExerciseIdx, currentSetNumber, completedSets.size, exercises) {
        val ex = exercises[currentExerciseIdx]
        if (currentSetNumber < ex.sets) {
            ex.name to (currentSetNumber + 1)
        } else {
            val nextTarget = findNextIncompleteTarget(extraDoneForCurrentId = ex.id)
            if (nextTarget != null) {
                exercises[nextTarget.first].name to nextTarget.second
            } else {
                "Antrenman Bitişi" to 0
            }
        }
    }

    val isRestActive = timerState.phase == TimerPhase.REST
    val isHoldActive = timerState.phase == TimerPhase.WORK_HOLD

    val mascotState = when {
        timerState.phase == TimerPhase.COMPLETED -> MascotState.SET_COMPLETE
        isRestActive && timerState.isUrgentLast10Seconds -> MascotState.REST_URGENT_10S
        isRestActive -> MascotState.REST_CALM
        celebrationPulseKey > 0 && timerState.phase == TimerPhase.IDLE -> MascotState.SET_COMPLETE
        else -> MascotState.WORKING
    }

    fun advanceOrFinish(restSeconds: Int) {
        // Seti kaydet
        completedSets.add(
            CompletedSetInput(
                exerciseId = currentExercise.id,
                exerciseName = currentExercise.name,
                setNumber = currentSetNumber,
                repsCompleted = if (isHoldExercise) 1 else loggedReps,
                holdSecondsCompleted = currentExercise.holdSeconds,
                weightKg = if (loggedWeight > 0f) loggedWeight else null,
                rpeActual = loggedRpe
            )
        )
        celebrationPulseKey++

        // Sonraki set veya sıradaki tamamlanmamış harekete ilerle
        val nextTarget = findNextIncompleteTarget()
        if (nextTarget == null) {
            WorkoutTimerService.stop(context)
            onFinishWorkout(startedAt, System.currentTimeMillis(), completedSets.toList())
            return
        }

        val (nextExIdx, nextSetNo) = nextTarget
        val nextExName = exercises[nextExIdx].name
        val nextExTotalSets = exercises[nextExIdx].sets.coerceAtLeast(1)
        currentExerciseIdx = nextExIdx
        currentSetNumber = nextSetNo

        val effectiveRest = (if (restSeconds > 0) restSeconds else settings.defaultRestSeconds).coerceAtLeast(5)
        WorkoutTimerService.startRest(
            context = context,
            seconds = effectiveRest,
            exerciseName = currentExercise.name,
            nextExerciseName = nextExName,
            nextSetNumber = nextSetNo,
            totalSets = nextExTotalSets,
            soundEnabled = settings.soundEnabled,
            vibrationEnabled = settings.vibrationEnabled,
            ttsEnabled = settings.ttsEnabled
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Üst durum çubuğu
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { showExitConfirm = true }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Çık", tint = GymColors.TextSecondary)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = dayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = GymColors.TextPrimary
                        )
                        Text(
                            text = "Süre: ${formatDurationMmSs(elapsedSeconds)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = GymColors.ElectricCyan
                        )
                    }
                    TextButton(
                        onClick = {
                            WorkoutTimerService.stop(context)
                            onFinishWorkout(startedAt, System.currentTimeMillis(), completedSets.toList())
                        }
                    ) {
                        Text("Bitir", color = GymColors.NeonLime, fontWeight = FontWeight.Bold)
                    }
                }

                LinearProgressIndicator(
                    progress = { completedFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = GymColors.NeonLime,
                    trackColor = GymColors.SurfaceHighlight,
                    gapSize = 0.dp,
                    drawStopIndicator = {}
                )

                // Gün içi serbest hareket seçici chip şeridi
                if (exercises.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hareket Seç (${currentExerciseIdx + 1}/${exercises.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = GymColors.TextSecondary
                        )
                        Text(
                            text = "${completedSets.size}/$totalTargetSets set",
                            style = MaterialTheme.typography.labelSmall,
                            color = GymColors.NeonLime
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        exercises.forEachIndexed { idx, ex ->
                            val doneCount = completedSets.count { it.exerciseId == ex.id }
                            val isDone = doneCount >= ex.sets.coerceAtLeast(1)
                            val shortName = if (ex.name.length > 18) ex.name.take(17).trimEnd() + "…" else ex.name
                            FilterChip(
                                selected = idx == currentExerciseIdx,
                                onClick = {
                                    if (isRestActive || isHoldActive) {
                                        WorkoutTimerService.stop(context)
                                    }
                                    currentExerciseIdx = idx
                                    currentSetNumber = (doneCount + 1).coerceIn(1, ex.sets.coerceAtLeast(1))
                                },
                                leadingIcon = if (isDone) {
                                    {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Tamamlandı",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else {
                                    null
                                },
                                label = {
                                    Text(
                                        text = "${idx + 1}. $shortName",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                },
                                shape = RoundedCornerShape(GymRadii.Chip),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GymColors.NeonLime,
                                    selectedLabelColor = GymColors.OnNeon,
                                    selectedLeadingIconColor = GymColors.OnNeon,
                                    containerColor = if (isDone) GymColors.NeonLimeContainer else GymColors.SurfaceElevated,
                                    labelColor = if (isDone) GymColors.NeonLime else GymColors.TextSecondary,
                                    iconColor = GymColors.NeonLime
                                )
                            )
                        }
                    }
                }
            }

            // Hareket başlığı + set göstergesi
            val sharedExModifier = if (sharedTransitionScope != null && animatedContentScope != null) {
                with(sharedTransitionScope) {
                    Modifier.sharedBounds(
                        sharedContentState = rememberSharedContentState(key = "exercise-${currentExercise.id}"),
                        animatedVisibilityScope = animatedContentScope
                    )
                }
            } else {
                Modifier
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .then(sharedExModifier),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NeonBadge(
                        text = "SET $currentSetNumber / ${currentExercise.sets}",
                        color = GymColors.NeonLime
                    )
                    BlockTypeBadge(
                        blockType = currentExercise.blockType,
                        blockGroup = currentExercise.blockGroup,
                        durationMinutes = currentExercise.blockDurationMinutes
                    )
                }

                Text(
                    text = currentExercise.name,
                    style = MaterialTheme.typography.displayMedium,
                    color = GymColors.TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Hedef: ${formatTargetMetric(currentExercise.sets, currentExercise.reps, currentExercise.holdSeconds)}" +
                        (currentExercise.targetWeight?.let { " • $it" } ?: ""),
                    style = MaterialTheme.typography.titleMedium,
                    color = GymColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
                CalisthenicsMetaBadges(
                    section = currentExercise.section,
                    category = currentExercise.category,
                    equipment = currentExercise.equipment,
                    progressionLevel = currentExercise.progressionLevel,
                    laterality = currentExercise.laterality,
                    trainingFormat = currentExercise.trainingFormat
                )
            }

            // Merkez animasyonlu halka + etkileşimli Canvas maskot
            AnimatedContent(
                targetState = isRestActive || isHoldActive,
                transitionSpec = {
                    (fadeIn() + scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)))
                        .togetherWith(fadeOut() + scaleOut(targetScale = 0.92f))
                },
                label = "player_center_phase"
            ) { timerActive ->
                val ringProgress = if (timerActive) timerState.progress else completedFraction
                val centerDisplay = if (timerActive) {
                    formatDurationMmSs(timerState.remainingSeconds)
                } else if (isHoldExercise) {
                    "${currentExercise.holdSeconds ?: 30} sn"
                } else {
                    "$currentSetNumber/${currentExercise.sets}"
                }
                val centerLabel = when {
                    isRestActive && timerState.isPaused -> "DURAKLATILDI"
                    isRestActive -> "DİNLENME"
                    isHoldActive -> "TUTUŞ"
                    isHoldExercise -> "HOLD SETİ"
                    else -> "SET HAZIR"
                }

                RestRingCanvas(
                    progress = ringProgress,
                    remainingSeconds = timerState.remainingSeconds,
                    isUrgentLast10 = timerActive && timerState.isUrgentLast10Seconds,
                    isHoldMode = isHoldActive || (isHoldExercise && !isRestActive),
                    isPaused = timerState.isPaused,
                    reduceMotion = settings.reduceMotion,
                    enableSecondHaptic = settings.vibrationEnabled,
                    celebrationPulseKey = celebrationPulseKey,
                    size = 230.dp
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        WorkoutMascotCanvas(
                            state = mascotState,
                            reduceMotion = settings.reduceMotion,
                            size = 64.dp
                        )
                        Text(
                            text = centerDisplay,
                            style = MaterialTheme.typography.displayLarge,
                            color = when {
                                timerActive && timerState.isUrgentLast10Seconds && timerState.remainingSeconds <= 5 -> GymColors.NeonRed
                                timerActive && timerState.isUrgentLast10Seconds -> GymColors.AmberWarning
                                isHoldActive -> GymColors.ElectricCyan
                                else -> GymColors.TextPrimary
                            }
                        )
                        Text(
                            text = centerLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = GymColors.TextSecondary
                        )
                    }
                }
            }

            // Dinlenme sırasında -10 / +10 sn ayar çubuğu
            if (isRestActive || isHoldActive) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PressScaleOutlinedButton(
                        onClick = { WorkoutTimerService.adjustSeconds(context, -10) },
                        reduceMotion = settings.reduceMotion,
                        borderColor = GymColors.Outline
                    ) {
                        Text("-10 sn", style = MaterialTheme.typography.labelLarge)
                    }
                    PressScaleOutlinedButton(
                        onClick = { WorkoutTimerService.adjustSeconds(context, 10) },
                        reduceMotion = settings.reduceMotion,
                        borderColor = GymColors.ElectricCyan,
                        contentColor = GymColors.ElectricCyan
                    ) {
                        Text("+10 sn", style = MaterialTheme.typography.labelLarge)
                    }
                }
            } else {
                // Tekrar / Ağırlık / RPE hızlı kayıt paneli
                Surface(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(GymRadii.Card),
                    color = GymColors.Surface,
                    border = BorderStroke(1.dp, GymColors.Outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        if (!isHoldExercise) {
                            MetricStepper(
                                label = "Tekrar",
                                value = "$loggedReps",
                                onMinus = { if (loggedReps > 1) loggedReps-- },
                                onPlus = { loggedReps++ }
                            )
                        }
                        MetricStepper(
                            label = "Ağırlık (kg)",
                            value = ProgressionEngine.formatKg(loggedWeight),
                            onMinus = { loggedWeight = (loggedWeight - 2.5f).coerceAtLeast(0f) },
                            onPlus = { loggedWeight += 2.5f }
                        )
                        MetricStepper(
                            label = "RPE",
                            value = ProgressionEngine.formatKg(loggedRpe),
                            onMinus = { loggedRpe = (loggedRpe - 0.5f).coerceAtLeast(5f) },
                            onPlus = { loggedRpe = (loggedRpe + 0.5f).coerceAtMost(10f) }
                        )
                    }
                }
            }

            // Sıradaki hareket önizleme kartı
            Surface(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(GymRadii.Card),
                color = GymColors.SurfaceElevated.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, GymColors.Outline.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SIRADAKİ",
                            style = MaterialTheme.typography.labelSmall,
                            color = GymColors.ElectricCyan
                        )
                        Text(
                            text = if (nextSetLabel.second > 0) {
                                "${nextSetLabel.first} • ${nextSetLabel.second}. set"
                            } else {
                                nextSetLabel.first
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = GymColors.TextPrimary
                        )
                    }
                    Text(
                        text = "${completedSets.size} / $totalTargetSets set",
                        style = MaterialTheme.typography.labelMedium,
                        color = GymColors.NeonLime
                    )
                }
            }
        }

        // Alt tek elle büyük aksiyon butonları (karşı köşe kuralı, kaydırılabilir alanın ALTINDA — asla örtmez!)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = GymColors.Background.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, GymColors.Outline.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isRestActive || isHoldActive) {
                    PressScaleOutlinedButton(
                        onClick = { WorkoutTimerService.togglePause(context) },
                        reduceMotion = settings.reduceMotion,
                        borderColor = GymColors.ElectricCyan,
                        contentColor = GymColors.ElectricCyan,
                        modifier = Modifier.weight(1f).height(56.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp)
                    ) {
                        Icon(
                            if (timerState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (timerState.isPaused) "DEVAM" else "DURAKLAT", maxLines = 1)
                    }
                    Spacer(Modifier.width(12.dp))
                    PressScaleButton(
                        onClick = { WorkoutTimerService.skip(context) },
                        reduceMotion = settings.reduceMotion,
                        modifier = Modifier.weight(1f).height(56.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp)
                    ) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isHoldActive) "SÜREYİ BİTİR" else "ATLA", maxLines = 1)
                    }
                } else {
                    PressScaleOutlinedButton(
                        onClick = {
                            if (isHoldExercise) {
                                WorkoutTimerService.startHold(
                                    context = context,
                                    seconds = currentExercise.holdSeconds ?: 30,
                                    exerciseName = currentExercise.name,
                                    setNumber = currentSetNumber,
                                    totalSets = currentExercise.sets,
                                    soundEnabled = settings.soundEnabled,
                                    vibrationEnabled = settings.vibrationEnabled,
                                    ttsEnabled = settings.ttsEnabled
                                )
                            } else {
                                if (currentExerciseIdx < exercises.lastIndex) {
                                    currentExerciseIdx++
                                    currentSetNumber = 1
                                }
                            }
                        },
                        reduceMotion = settings.reduceMotion,
                        borderColor = GymColors.ElectricCyan,
                        contentColor = GymColors.ElectricCyan,
                        modifier = Modifier.weight(1f).height(56.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp)
                    ) {
                        Icon(
                            if (isHoldExercise) Icons.Rounded.Timer else Icons.Rounded.SkipNext,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (isHoldExercise) "SÜRE BAŞLAT" else "ATLA", maxLines = 1)
                    }
                    Spacer(Modifier.width(12.dp))
                    PressScaleButton(
                        onClick = {
                            val rest = currentExercise.restSeconds ?: settings.defaultRestSeconds
                            advanceOrFinish(rest)
                        },
                        reduceMotion = settings.reduceMotion,
                        modifier = Modifier.weight(1.25f).height(56.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("SETİ BİTİR", maxLines = 1)
                    }
                }
            }
        }
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            containerColor = GymColors.SurfaceElevated,
            title = { Text("Antrenmandan çıkılsın mı?") },
            text = { Text("Kaydedilmemiş setler kaybolacak.") },
            confirmButton = {
                TextButton(onClick = {
                    showExitConfirm = false
                    WorkoutTimerService.stop(context)
                    onExitWithoutSaving()
                }) {
                    Text("Çık", color = GymColors.NeonRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("Devam Et", color = GymColors.NeonLime)
                }
            }
        )
    }
}

@Composable
private fun MetricStepper(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = GymColors.TextSecondary)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(onClick = onMinus, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Remove, contentDescription = "Azalt", tint = GymColors.TextSecondary, modifier = Modifier.size(18.dp))
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = GymColors.TextPrimary
            )
            IconButton(onClick = onPlus, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = "Artır", tint = GymColors.NeonLime, modifier = Modifier.size(18.dp))
            }
        }
    }
}
