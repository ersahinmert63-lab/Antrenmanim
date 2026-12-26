package com.antrenmanim.parser.model

import kotlinx.serialization.Serializable

@Serializable
enum class BlockType {
    NORMAL,
    SUPERSET,
    CIRCUIT,
    EMOM,
    AMRAP
}

@Serializable
enum class ConfidenceLevel {
    HIGH,
    MEDIUM,
    LOW
}

@Serializable
enum class ExerciseCategory(val labelTr: String) {
    STATIC("Statik"),
    DYNAMIC_PUSH("İtiş"),
    DYNAMIC_PULL("Çekiş"),
    CORE("Core"),
    MOBILITY("Mobilite"),
    LEGS("Bacak")
}

@Serializable
enum class Equipment(val labelTr: String) {
    FLOOR("Zemin"),
    PULL_UP_BAR("Bar"),
    PARALLETTE("Paralette"),
    RINGS("Rings"),
    WALL("Duvar"),
    DIP_BARS("Dip Barı"),
    RESISTANCE_BAND("Bant"),
    OTHER("Diğer")
}

@Serializable
enum class ProgressionLevel(val labelTr: String) {
    BEGINNER("Başlangıç"),
    TUCK("Tuck"),
    ADV_TUCK("Adv. Tuck"),
    ONE_LEG("One Leg"),
    STRADDLE("Straddle"),
    FULL("Full"),
    WEIGHTED("Ağırlıklı"),
    ASSISTED("Destekli"),
    UNSPECIFIED("Belirtilmedi")
}

@Serializable
enum class Laterality(val labelTr: String) {
    BILATERAL("Çift Taraf"),
    UNILATERAL("Tek Taraf")
}

@Serializable
enum class WorkoutSection(val labelTr: String) {
    WARMUP("Isınma"),
    SKILL("Skill"),
    MAIN("Ana"),
    COOLDOWN("Soğuma")
}

@Serializable
enum class CalisthenicsFormat(val labelTr: String) {
    STANDARD("Standart"),
    STATIC_HOLD("Statik Hold"),
    MAX_HOLD("Max Hold"),
    PERCENT_MAX("% Max"),
    NEGATIVE("Negatif"),
    ISOMETRIC_PAUSE("İzometrik"),
    CLUSTER_SET("Cluster Set"),
    GREASE_THE_GROOVE("GTG"),
    SKILL_PRACTICE("Skill Pratiği")
}

@Serializable
data class ExtractedLine(
    val text: String,
    val pageNumber: Int = 1,
    val fontSize: Float = 12f,
    val isBold: Boolean = false,
    val isVisualHeading: Boolean = false
)

@Serializable
data class ExtractedPage(
    val pageNumber: Int,
    val lines: List<ExtractedLine>
)

@Serializable
data class ParsedExercise(
    val name: String,
    val sets: Int,
    val reps: String? = null,
    val holdSeconds: Int? = null,
    val restSeconds: Int? = null,
    val tempo: String? = null,
    val rpe: String? = null,
    val weight: String? = null,
    val notes: String? = null,
    val blockType: BlockType = BlockType.NORMAL,
    val blockGroup: String? = null,
    val blockDurationMinutes: Int? = null,
    val confidence: Float,
    val confidenceLevel: ConfidenceLevel,
    val rawLine: String,
    // Calisthenics alanları
    val category: ExerciseCategory = ExerciseCategory.DYNAMIC_PUSH,
    val equipment: Equipment = Equipment.FLOOR,
    val progressionLevel: ProgressionLevel = ProgressionLevel.UNSPECIFIED,
    val targetMuscleOrSkill: String? = null,
    val laterality: Laterality = Laterality.BILATERAL,
    val section: WorkoutSection = WorkoutSection.MAIN,
    val trainingFormat: CalisthenicsFormat = CalisthenicsFormat.STANDARD,
    val canonicalName: String? = null,
    val sourcePage: Int? = null,
    val sourceQuote: String? = null
)

@Serializable
data class ParsedDay(
    val title: String,
    val dayIndex: Int,
    val exercises: List<ParsedExercise> = emptyList()
)

@Serializable
data class UnparsedLine(
    val lineNumber: Int,
    val rawText: String,
    val suggestedDayIndex: Int,
    val sourcePage: Int = 1
)

@Serializable
data class ParsedProgram(
    val suggestedName: String,
    val days: List<ParsedDay>,
    val unparsedLines: List<UnparsedLine>,
    val sourceHash: String,
    val usedOcr: Boolean = false,
    val filteredNonWorkoutCount: Int = 0
)

fun confidenceLevelFor(score: Float): ConfidenceLevel = when {
    score >= 0.80f -> ConfidenceLevel.HIGH
    score >= 0.60f -> ConfidenceLevel.MEDIUM
    else -> ConfidenceLevel.LOW
}
