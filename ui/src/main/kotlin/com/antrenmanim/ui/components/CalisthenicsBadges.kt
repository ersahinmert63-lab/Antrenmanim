package com.antrenmanim.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.antrenmanim.parser.model.CalisthenicsFormat
import com.antrenmanim.parser.model.Equipment
import com.antrenmanim.parser.model.ExerciseCategory
import com.antrenmanim.parser.model.Laterality
import com.antrenmanim.parser.model.ProgressionLevel
import com.antrenmanim.parser.model.WorkoutSection
import com.antrenmanim.ui.theme.GymColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalisthenicsMetaBadges(
    section: String,
    category: String,
    equipment: String,
    progressionLevel: String,
    laterality: String,
    trainingFormat: String = "STANDARD",
    modifier: Modifier = Modifier
) {
    val sec = runCatching { WorkoutSection.valueOf(section) }.getOrDefault(WorkoutSection.MAIN)
    val cat = runCatching { ExerciseCategory.valueOf(category) }.getOrDefault(ExerciseCategory.DYNAMIC_PUSH)
    val eq = runCatching { Equipment.valueOf(equipment) }.getOrDefault(Equipment.FLOOR)
    val prog = runCatching { ProgressionLevel.valueOf(progressionLevel) }.getOrDefault(ProgressionLevel.UNSPECIFIED)
    val lat = runCatching { Laterality.valueOf(laterality) }.getOrDefault(Laterality.BILATERAL)
    val fmt = runCatching { CalisthenicsFormat.valueOf(trainingFormat) }.getOrDefault(CalisthenicsFormat.STANDARD)

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (sec != WorkoutSection.MAIN) {
            val secColor = when (sec) {
                WorkoutSection.WARMUP -> GymColors.AmberWarning
                WorkoutSection.SKILL -> GymColors.ElectricCyan
                WorkoutSection.COOLDOWN -> GymColors.SuccessGreen
                WorkoutSection.MAIN -> GymColors.NeonLime
            }
            NeonBadge(text = sec.labelTr.uppercase(), color = secColor)
        }
        NeonBadge(
            text = cat.labelTr,
            color = when (cat) {
                ExerciseCategory.STATIC -> GymColors.ElectricCyan
                ExerciseCategory.DYNAMIC_PUSH -> GymColors.NeonLime
                ExerciseCategory.DYNAMIC_PULL -> GymColors.SuccessGreen
                ExerciseCategory.CORE -> GymColors.AmberWarning
                ExerciseCategory.MOBILITY -> GymColors.TextSecondary
                ExerciseCategory.LEGS -> GymColors.NeonRed
            }
        )
        if (prog != ProgressionLevel.UNSPECIFIED) {
            NeonBadge(text = prog.labelTr, color = GymColors.AmberWarning)
        }
        if (eq != Equipment.FLOOR && eq != Equipment.OTHER) {
            NeonBadge(text = eq.labelTr, color = GymColors.TextSecondary)
        }
        if (lat == Laterality.UNILATERAL) {
            NeonBadge(text = "Tek Taraf", color = GymColors.ElectricCyan)
        }
        if (fmt != CalisthenicsFormat.STANDARD && fmt != CalisthenicsFormat.STATIC_HOLD) {
            NeonBadge(text = fmt.labelTr, color = GymColors.NeonLime)
        }
    }
}
