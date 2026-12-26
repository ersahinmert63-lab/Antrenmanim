package com.antrenmanim.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.antrenmanim.data.engine.ProgressionEngine
import com.antrenmanim.data.engine.ProgressionSuggestion
import com.antrenmanim.ui.animation.LottieCelebrationOverlay
import com.antrenmanim.ui.animation.MascotState
import com.antrenmanim.ui.animation.PressScaleButton
import com.antrenmanim.ui.animation.WorkoutMascotCanvas
import com.antrenmanim.ui.components.NeonBadge
import com.antrenmanim.ui.components.StatPillCard
import com.antrenmanim.ui.components.formatDurationMmSs
import com.antrenmanim.ui.theme.GymColors
import com.antrenmanim.ui.theme.GymRadii

data class WorkoutSummaryData(
    val dayTitle: String,
    val durationSeconds: Int,
    val totalSets: Int,
    val totalReps: Int,
    val totalVolumeKg: Float,
    val prExerciseNames: List<String>,
    val suggestions: List<ProgressionSuggestion>
)

@Composable
fun WorkoutSummaryScreen(
    summary: WorkoutSummaryData,
    reduceMotion: Boolean,
    onApplyProgression: (ProgressionSuggestion) -> Unit,
    onDone: () -> Unit
) {
    val appliedIds = remember { mutableStateListOf<Long>() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LottieCelebrationOverlay(reduceMotion = reduceMotion, size = 160.dp)

            WorkoutMascotCanvas(
                state = MascotState.WORKOUT_COMPLETE,
                reduceMotion = reduceMotion,
                size = 76.dp
            )

            Text(
                text = "HARİKA ANTRENMAN!",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Black,
                color = GymColors.NeonLime,
                textAlign = TextAlign.Center
            )
            Text(
                text = summary.dayTitle,
                style = MaterialTheme.typography.titleMedium,
                color = GymColors.TextSecondary
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatPillCard(
                    label = "Toplam Süre",
                    value = formatDurationMmSs(summary.durationSeconds),
                    accent = GymColors.ElectricCyan,
                    modifier = Modifier.weight(1f)
                )
                StatPillCard(
                    label = "Tamamlanan Set",
                    value = "${summary.totalSets}",
                    accent = GymColors.NeonLime,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatPillCard(
                    label = "Toplam Tekrar",
                    value = "${summary.totalReps}",
                    accent = GymColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                StatPillCard(
                    label = "Hacim (kg)",
                    value = ProgressionEngine.formatKg(summary.totalVolumeKg),
                    accent = GymColors.AmberWarning,
                    modifier = Modifier.weight(1f)
                )
            }

            if (summary.prExerciseNames.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(GymRadii.Card),
                    color = GymColors.AmberContainer,
                    border = BorderStroke(1.2.dp, GymColors.AmberWarning.copy(alpha = 0.7f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = GymColors.AmberWarning)
                            Text(
                                text = "Yeni Kişisel Rekorlar (PR)!",
                                style = MaterialTheme.typography.titleMedium,
                                color = GymColors.AmberWarning
                            )
                        }
                        summary.prExerciseNames.forEach { name ->
                            NeonBadge(text = "★ $name", color = GymColors.AmberWarning)
                        }
                    }
                }
            }

            if (summary.suggestions.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(GymRadii.Card),
                    color = GymColors.Surface,
                    border = BorderStroke(1.dp, GymColors.NeonLime.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = GymColors.NeonLime)
                            Text(
                                text = "Bir Sonraki Antrenman Önerileri",
                                style = MaterialTheme.typography.titleMedium,
                                color = GymColors.NeonLime
                            )
                        }
                        summary.suggestions.forEach { suggestion ->
                            val isApplied = appliedIds.contains(suggestion.exerciseId)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = suggestion.exerciseName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = GymColors.TextPrimary
                                    )
                                    Text(
                                        text = "${suggestion.currentDisplay} → ${suggestion.suggestedDisplay}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = GymColors.ElectricCyan
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                if (isApplied) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Uygulandı", tint = GymColors.SuccessGreen)
                                } else {
                                    PressScaleButton(
                                        onClick = {
                                            appliedIds.add(suggestion.exerciseId)
                                            onApplyProgression(suggestion)
                                        },
                                        reduceMotion = reduceMotion,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Text("Uygula", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            PressScaleButton(
                onClick = onDone,
                reduceMotion = reduceMotion,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                Text("Ana Ekrana Dön", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
