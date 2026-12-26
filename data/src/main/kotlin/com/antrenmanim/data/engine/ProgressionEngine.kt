package com.antrenmanim.data.engine

import com.antrenmanim.data.local.entity.ExerciseEntity
import com.antrenmanim.data.local.entity.SetLogEntity

data class ProgressionSuggestion(
    val exerciseId: Long,
    val exerciseName: String,
    val reason: String,
    val currentDisplay: String,
    val suggestedDisplay: String,
    val newReps: String?,
    val newTargetWeight: String?,
    val newHoldSeconds: Int?
)

object ProgressionEngine {

    private val weightKgRegex = Regex("([+]?\\d+(?:[.,]\\d+)?)\\s*kg", RegexOption.IGNORE_CASE)
    private val singleRepRegex = Regex("^(\\d{1,3})$")
    private val rangeRepRegex = Regex("^(\\d{1,3})\\s*-\\s*(\\d{1,3})$")

    /**
     * Bir hareketin son oturumdaki set kayıtlarına göre tüm hedef set ve tekrar/süre
     * tamamlandıysa küçük bir ilerleme önerisi üretir (+2.5 kg ağırlık, +1 tekrar veya +5 sn hold).
     */
    fun evaluate(exercise: ExerciseEntity, logs: List<SetLogEntity>): ProgressionSuggestion? {
        if (logs.size < exercise.sets) return null

        // Hold (süre) bazlı hareketler
        if (exercise.holdSeconds != null && exercise.holdSeconds > 0) {
            val allCompleted = logs.all { (it.holdSecondsCompleted ?: 0) >= exercise.holdSeconds }
            if (!allCompleted) return null
            val nextHold = exercise.holdSeconds + 5
            return ProgressionSuggestion(
                exerciseId = exercise.id,
                exerciseName = exercise.name,
                reason = "Tüm hold setlerinde hedef süre tamamlandı",
                currentDisplay = "${exercise.holdSeconds} sn",
                suggestedDisplay = "$nextHold sn",
                newReps = exercise.reps,
                newTargetWeight = exercise.targetWeight,
                newHoldSeconds = nextHold
            )
        }

        // Tekrar bazlı hareketler
        val targetMinReps = parseTargetMinReps(exercise.reps) ?: return null
        val allHitTarget = logs.all { it.repsCompleted >= targetMinReps }
        if (!allHitTarget) return null

        val numericWeight = parseNumericKg(exercise.targetWeight)
            ?: logs.mapNotNull { it.weightKg }.takeIf { it.isNotEmpty() }?.maxOrNull()

        return if (numericWeight != null && numericWeight > 0f && !isBodyweightOnly(exercise.targetWeight)) {
            val nextWeight = numericWeight + 2.5f
            val formattedOld = formatKg(numericWeight)
            val formattedNew = formatKg(nextWeight)
            ProgressionSuggestion(
                exerciseId = exercise.id,
                exerciseName = exercise.name,
                reason = "Hedef tekrarlar tüm setlerde tamamlandı",
                currentDisplay = "$formattedOld kg",
                suggestedDisplay = "$formattedNew kg",
                newReps = exercise.reps,
                newTargetWeight = "$formattedNew kg",
                newHoldSeconds = null
            )
        } else {
            val nextReps = when {
                exercise.reps != null && singleRepRegex.matches(exercise.reps.trim()) -> {
                    (exercise.reps.trim().toInt() + 1).toString()
                }
                exercise.reps != null && rangeRepRegex.matches(exercise.reps.trim()) -> {
                    val m = rangeRepRegex.matchEntire(exercise.reps.trim())!!
                    val low = m.groupValues[1].toInt() + 1
                    val high = m.groupValues[2].toInt() + 1
                    "$low-$high"
                }
                else -> (targetMinReps + 1).toString()
            }
            ProgressionSuggestion(
                exerciseId = exercise.id,
                exerciseName = exercise.name,
                reason = "Hedef tekrarlar tüm setlerde tamamlandı",
                currentDisplay = "${exercise.reps ?: targetMinReps} tekrar",
                suggestedDisplay = "$nextReps tekrar",
                newReps = nextReps,
                newTargetWeight = exercise.targetWeight,
                newHoldSeconds = null
            )
        }
    }

    fun parseTargetMinReps(reps: String?): Int? {
        if (reps.isNullOrBlank()) return null
        val cleaned = reps.trim()
        singleRepRegex.matchEntire(cleaned)?.let { return it.groupValues[1].toIntOrNull() }
        rangeRepRegex.matchEntire(cleaned)?.let { return it.groupValues[1].toIntOrNull() }
        return Regex("(\\d{1,3})").find(cleaned)?.groupValues?.get(1)?.toIntOrNull()
    }

    fun parseNumericKg(weight: String?): Float? {
        if (weight.isNullOrBlank()) return null
        return weightKgRegex.find(weight)?.groupValues?.get(1)?.replace(",", ".")?.toFloatOrNull()
    }

    private fun isBodyweightOnly(weight: String?): Boolean {
        if (weight.isNullOrBlank()) return false
        val l = weight.lowercase()
        return (l.contains("vücut") || l.contains("bodyweight") || l == "bw") && !l.contains("+")
    }

    fun formatKg(kg: Float): String =
        if (kg % 1f == 0f) kg.toInt().toString() else String.format("%.1f", kg)
}
