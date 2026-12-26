package com.antrenmanim.ui.screens

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.antrenmanim.data.engine.ProgressionSuggestion
import com.antrenmanim.data.local.entity.ExerciseEntity
import com.antrenmanim.data.local.entity.ProgramEntity
import com.antrenmanim.data.repository.DayWithExercises
import com.antrenmanim.data.repository.ExercisePerformanceSummary
import com.antrenmanim.ui.animation.PressScaleButton
import com.antrenmanim.ui.animation.PressScaleCard
import com.antrenmanim.ui.animation.PressScaleOutlinedButton
import com.antrenmanim.ui.animation.StaggeredReveal
import com.antrenmanim.ui.components.BlockTypeBadge
import com.antrenmanim.ui.components.CalisthenicsMetaBadges
import com.antrenmanim.ui.components.NeonBadge
import com.antrenmanim.ui.components.formatRestTurkish
import com.antrenmanim.ui.components.formatTargetMetric
import com.antrenmanim.ui.theme.GymColors
import com.antrenmanim.ui.theme.GymRadii

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ProgramDetailScreen(
    program: ProgramEntity?,
    days: List<DayWithExercises>,
    lastPerformances: Map<String, ExercisePerformanceSummary>,
    suggestions: Map<Long, ProgressionSuggestion>,
    reduceMotion: Boolean,
    initialDayId: Long? = null,
    onSelectActiveDay: (Long) -> Unit = {},
    onEditProgram: (programId: Long, dayIndex: Int) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onStartWorkout: (Long) -> Unit,
    onStartWorkoutAt: (dayId: Long, startExerciseId: Long?) -> Unit = { d, _ -> onStartWorkout(d) },
    onApplyProgression: (ProgressionSuggestion) -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedContentScope: AnimatedContentScope? = null
) {
    var selectedDayIdx by rememberSaveable(program?.id) { mutableIntStateOf(0) }
    var appliedInitialDay by rememberSaveable(program?.id, initialDayId) { mutableStateOf(false) }

    LaunchedEffect(days, initialDayId) {
        if (!appliedInitialDay && initialDayId != null && initialDayId > 0L && days.isNotEmpty()) {
            val foundIdx = days.indexOfFirst { it.day.id == initialDayId }
            if (foundIdx >= 0) {
                selectedDayIdx = foundIdx
                appliedInitialDay = true
            }
        }
    }

    val safeIdx = selectedDayIdx.coerceIn(0, (days.size - 1).coerceAtLeast(0))
    val currentDay = days.getOrNull(safeIdx)
    var selectedExerciseId by rememberSaveable(currentDay?.day?.id) { mutableStateOf<Long?>(null) }
    val selectedExercise = currentDay?.exercises?.firstOrNull { it.id == selectedExerciseId }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item(key = "detail_top", contentType = "header") {
                val sharedHeaderModifier = if (program != null && sharedTransitionScope != null && animatedContentScope != null) {
                    with(sharedTransitionScope) {
                        Modifier.sharedBounds(
                            sharedContentState = rememberSharedContentState(key = "program-card-${program.id}"),
                            animatedVisibilityScope = animatedContentScope
                        )
                    }
                } else {
                    Modifier
                }

                Row(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .then(sharedHeaderModifier),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Geri",
                            tint = GymColors.TextPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = program?.name ?: "Program",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = GymColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${days.size} antrenman günü",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GymColors.TextSecondary
                        )
                    }
                    if (program != null) {
                        PressScaleOutlinedButton(
                            onClick = { onEditProgram(program.id, safeIdx) },
                            reduceMotion = reduceMotion,
                            borderColor = GymColors.ElectricCyan,
                            contentColor = GymColors.ElectricCyan,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Düzenle", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }
            }

            if (days.isNotEmpty()) {
                item(key = "day_tabs", contentType = "tabs") {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        days.forEachIndexed { idx, dwe ->
                            FilterChip(
                                selected = idx == safeIdx,
                                onClick = {
                                    selectedDayIdx = idx
                                    if (program?.isActive == true) {
                                        onSelectActiveDay(dwe.day.id)
                                    }
                                },
                                label = {
                                    Text(
                                        text = dwe.day.title,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                shape = RoundedCornerShape(GymRadii.Chip),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GymColors.NeonLime,
                                    selectedLabelColor = GymColors.OnNeon,
                                    containerColor = GymColors.SurfaceElevated,
                                    labelColor = GymColors.TextSecondary
                                )
                            )
                        }
                    }
                }
            }

            if (currentDay != null) {
                item(key = "day_summary_${currentDay.day.id}", contentType = "day_summary") {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currentDay.day.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = GymColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        NeonBadge(
                            text = "${currentDay.exercises.size} hareket • ${currentDay.exercises.sumOf { it.sets }} set",
                            color = GymColors.ElectricCyan
                        )
                    }
                }
            }

            if (currentDay != null) {
                itemsIndexed(
                    items = currentDay.exercises,
                    key = { _, ex -> "day_ex_${ex.id}" },
                    contentType = { _, _ -> "exercise_card" }
                ) { idx, exercise ->
                    val sharedExModifier = if (sharedTransitionScope != null && animatedContentScope != null) {
                        with(sharedTransitionScope) {
                            Modifier.sharedBounds(
                                sharedContentState = rememberSharedContentState(key = "exercise-${exercise.id}"),
                                animatedVisibilityScope = animatedContentScope
                            )
                        }
                    } else {
                        Modifier
                    }

                    StaggeredReveal(
                        index = idx,
                        reduceMotion = reduceMotion,
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                    ) {
                        ExerciseDetailCard(
                            orderNumber = idx + 1,
                            exercise = exercise,
                            isSelected = selectedExerciseId == exercise.id,
                            lastPerformance = lastPerformances[exercise.name.lowercase()],
                            suggestion = suggestions[exercise.id],
                            reduceMotion = reduceMotion,
                            modifier = sharedExModifier,
                            onSelectToggle = {
                                selectedExerciseId = if (selectedExerciseId == exercise.id) null else exercise.id
                            },
                            onStartFromHere = {
                                onStartWorkoutAt(currentDay.day.id, exercise.id)
                            },
                            onApplyProgression = onApplyProgression
                        )
                    }
                }
            }
        }

        if (currentDay != null && currentDay.exercises.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                color = GymColors.Background.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, GymColors.Outline.copy(alpha = 0.45f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PressScaleButton(
                        onClick = { onStartWorkoutAt(currentDay.day.id, selectedExercise?.id) },
                        reduceMotion = reduceMotion,
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (selectedExercise != null) {
                                "${selectedExercise.name} • BAŞLAT"
                            } else {
                                "${currentDay.day.title} • BAŞLAT"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseDetailCard(
    orderNumber: Int,
    exercise: ExerciseEntity,
    isSelected: Boolean,
    lastPerformance: ExercisePerformanceSummary?,
    suggestion: ProgressionSuggestion?,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    onSelectToggle: () -> Unit,
    onStartFromHere: () -> Unit,
    onApplyProgression: (ProgressionSuggestion) -> Unit
) {
    PressScaleCard(
        onClick = onSelectToggle,
        reduceMotion = reduceMotion,
        modifier = modifier.fillMaxWidth(),
        border = BorderStroke(
            width = if (isSelected) 1.6.dp else 1.dp,
            color = if (isSelected) GymColors.NeonLime else GymColors.Outline
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NeonBadge(
                        text = "#$orderNumber",
                        color = if (isSelected) GymColors.NeonLime else GymColors.ElectricCyan
                    )
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = GymColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.width(6.dp))
                BlockTypeBadge(
                    blockType = exercise.blockType,
                    blockGroup = exercise.blockGroup,
                    durationMinutes = exercise.blockDurationMinutes
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isSelected) {
                        NeonBadge(text = "SEÇİLİ", color = GymColors.NeonLime)
                    }
                    NeonBadge(
                        text = formatTargetMetric(exercise.sets, exercise.reps, exercise.holdSeconds),
                        color = GymColors.NeonLime
                    )
                    if (exercise.restSeconds != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = GymColors.ElectricCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = formatRestTurkish(exercise.restSeconds),
                                style = MaterialTheme.typography.labelMedium,
                                color = GymColors.ElectricCyan
                            )
                        }
                    }
                    if (!exercise.targetWeight.isNullOrBlank()) {
                        NeonBadge(text = exercise.targetWeight.orEmpty(), color = GymColors.TextSecondary)
                    }
                    if (!exercise.rpe.isNullOrBlank()) {
                        NeonBadge(text = exercise.rpe.orEmpty(), color = GymColors.AmberWarning)
                    }
                }
                Spacer(Modifier.width(8.dp))
                PressScaleOutlinedButton(
                    onClick = onStartFromHere,
                    reduceMotion = reduceMotion,
                    borderColor = GymColors.NeonLime.copy(alpha = 0.75f),
                    contentColor = GymColors.NeonLime,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Başlat", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }

            CalisthenicsMetaBadges(
                section = exercise.section,
                category = exercise.category,
                equipment = exercise.equipment,
                progressionLevel = exercise.progressionLevel,
                laterality = exercise.laterality,
                trainingFormat = exercise.trainingFormat
            )

            if (!exercise.tempo.isNullOrBlank()) {
                Text(
                    text = "Tempo: ${exercise.tempo}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GymColors.TextSecondary
                )
            }

            if (!exercise.notes.isNullOrBlank()) {
                Text(
                    text = "Not: ${exercise.notes}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GymColors.TextSecondary
                )
            }

            if (lastPerformance != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.History,
                        contentDescription = null,
                        tint = GymColors.ElectricCyan,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Geçen sefer: ${lastPerformance.summaryText}",
                        style = MaterialTheme.typography.labelMedium,
                        color = GymColors.ElectricCyan
                    )
                }
            }

            if (suggestion != null) {
                Surface(
                    shape = RoundedCornerShape(GymRadii.Badge),
                    color = GymColors.NeonLimeContainer,
                    border = BorderStroke(1.dp, GymColors.NeonLime.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = GymColors.NeonLime,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Öneri: ${suggestion.currentDisplay} → ${suggestion.suggestedDisplay}",
                                style = MaterialTheme.typography.labelMedium,
                                color = GymColors.NeonLime
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        PressScaleButton(
                            onClick = { onApplyProgression(suggestion) },
                            reduceMotion = reduceMotion,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Uygula", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
