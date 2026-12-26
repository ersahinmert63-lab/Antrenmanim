package com.antrenmanim.parser.ai

import com.antrenmanim.parser.CalisthenicsDictionary
import com.antrenmanim.parser.NonWorkoutFilter
import com.antrenmanim.parser.WorkoutPdfParser
import com.antrenmanim.parser.model.CalisthenicsFormat
import com.antrenmanim.parser.model.ConfidenceLevel
import com.antrenmanim.parser.model.Equipment
import com.antrenmanim.parser.model.ExerciseCategory
import com.antrenmanim.parser.model.ExtractedPage
import com.antrenmanim.parser.model.Laterality
import com.antrenmanim.parser.model.ParsedDay
import com.antrenmanim.parser.model.ParsedExercise
import com.antrenmanim.parser.model.ParsedProgram
import com.antrenmanim.parser.model.ProgressionLevel
import com.antrenmanim.parser.model.WorkoutSection
import com.antrenmanim.parser.model.confidenceLevelFor
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class AiExerciseResponse(
    val name: String,
    val category: String = "DYNAMIC_PUSH",
    val equipment: String = "FLOOR",
    val progressionLevel: String = "UNSPECIFIED",
    val targetMuscleOrSkill: String? = null,
    val laterality: String = "BILATERAL",
    val section: String = "MAIN",
    val sets: Int? = null,
    val reps: String? = null,
    val holdSeconds: Int? = null,
    val restSeconds: Int? = null,
    val notes: String? = null,
    val sourcePage: Int? = null,
    val sourceQuote: String? = null,
    val confidence: Float = 0.5f
)

@Serializable
data class AiDayResponse(
    val title: String,
    val exercises: List<AiExerciseResponse> = emptyList()
)

@Serializable
data class AiProgramResponse(
    val programName: String? = null,
    val days: List<AiDayResponse> = emptyList()
)

sealed interface AiProviderOutcome {
    data class Success(val providerLabel: String, val response: AiProgramResponse) : AiProviderOutcome
    data class Skipped(val reason: String) : AiProviderOutcome
    data class Unavailable(val providerLabel: String, val reason: String) : AiProviderOutcome
}

interface AiAnalysisProvider {
    val label: String
    suspend fun analyze(
        pages: List<ExtractedPage>,
        preliminary: ParsedProgram,
        promptText: String
    ): AiProviderOutcome
}

@Serializable
enum class DiscrepancyResolution {
    USE_PARSER,
    USE_AI
}

@Serializable
data class AnalysisDiscrepancy(
    val id: String,
    val dayIndex: Int,
    val dayTitle: String,
    val exerciseIndex: Int?, // null ise AI'nın yeni bulduğu hareket
    val summary: String,
    val parserExercise: ParsedExercise?,
    val aiExercise: ParsedExercise,
    val resolution: DiscrepancyResolution = DiscrepancyResolution.USE_PARSER
)

enum class AnalysisSourceLabel(val labelTr: String) {
    RULE_BASED("Kural Tabanlı"),
    GEMINI_NANO("Gemini Nano (Cihaz İçi)"),
    GEMINI_CLOUD("Gemini Bulut"),
    MINERU_IMPORT("MinerU Çıktısı"),
    MINERU_SERVER("MinerU Yerel Sunucu")
}

data class HybridAnalysisResult(
    val program: ParsedProgram,
    val sourceLabel: AnalysisSourceLabel,
    val aiTriggered: Boolean,
    val discrepancies: List<AnalysisDiscrepancy>,
    val statusNotice: String? = null
)

object AiPromptBuilder {

    const val STRICT_JSON_SCHEMA = """
{
  "type": "object",
  "properties": {
    "programName": { "type": "string" },
    "days": {
      "type": "array",
      "items": {
        "type": "object",
        "properties": {
          "title": { "type": "string" },
          "exercises": {
            "type": "array",
            "items": {
              "type": "object",
              "properties": {
                "name": { "type": "string" },
                "category": { "type": "string", "enum": ["STATIC", "DYNAMIC_PUSH", "DYNAMIC_PULL", "CORE", "MOBILITY", "LEGS"] },
                "equipment": { "type": "string", "enum": ["FLOOR", "PULL_UP_BAR", "PARALLETTE", "RINGS", "WALL", "DIP_BARS", "RESISTANCE_BAND", "OTHER"] },
                "progressionLevel": { "type": "string", "enum": ["BEGINNER", "TUCK", "ADV_TUCK", "ONE_LEG", "STRADDLE", "FULL", "WEIGHTED", "ASSISTED", "UNSPECIFIED"] },
                "targetMuscleOrSkill": { "type": "string" },
                "laterality": { "type": "string", "enum": ["BILATERAL", "UNILATERAL"] },
                "section": { "type": "string", "enum": ["WARMUP", "SKILL", "MAIN", "COOLDOWN"] },
                "sets": { "type": "integer" },
                "reps": { "type": "string" },
                "holdSeconds": { "type": "integer" },
                "restSeconds": { "type": "integer" },
                "notes": { "type": "string" },
                "sourcePage": { "type": "integer" },
                "sourceQuote": { "type": "string" },
                "confidence": { "type": "number" }
              },
              "required": ["name", "category", "section", "confidence"]
            }
          }
        },
        "required": ["title", "exercises"]
      }
    }
  },
  "required": ["days"]
}
"""

    private val json = Json { prettyPrint = false; encodeDefaults = false }

    fun buildPrompt(
        pages: List<ExtractedPage>,
        preliminary: ParsedProgram,
        maxChars: Int = 14_000
    ): String {
        val lowConfidence = preliminary.days.flatMap { day ->
            day.exercises.filter { it.confidence < 0.70f }.map { "[${day.title} | s.${it.sourcePage ?: 1}] ${it.rawLine}" }
        }
        val unparsed = preliminary.unparsedLines.take(25).map { "[s.${it.sourcePage}] ${it.rawText}" }

        // Token tasarrufu ve yüksek hız için overview/reference/roadmap sayfalarını prompttan çıkar
        val workoutPages = pages.filter { pages.size == 1 || !NonWorkoutFilter.isNonWorkoutPage(it) }
            .ifEmpty { pages }

        val pagesText = buildString {
            for (page in workoutPages) {
                appendLine("=== SAYFA ${page.pageNumber} ===")
                for (line in page.lines) {
                    val headingTag = if (line.isVisualHeading) "[BAŞLIK] " else ""
                    appendLine("$headingTag${line.text}")
                }
            }
        }.take(maxChars)

        val prelimJson = runCatching {
            json.encodeToString(
                preliminary.days.map { d ->
                    mapOf(
                        "title" to d.title,
                        "exerciseCount" to d.exercises.size.toString(),
                        "exercises" to d.exercises.joinToString("; ") { "${it.name} ${it.sets}x${it.holdSeconds?.let { s -> "${s}sn" } ?: it.reps ?: "?"}" }
                    )
                }
            )
        }.getOrDefault("[]")

        return """
Sen uzman bir calisthenics antrenman programı ayrıştırıcısısın.
Aşağıdaki sayfa sayfa çıkarılmış PDF metnini ve kural tabanlı parser'ın ön sonucunu incele.

KESİN KURALLAR (ASLA İHLAL ETME):
1. SADECE metinde açıkça geçen gün ve hareketleri çıkar. ASLA hareket, set, tekrar, süre veya dinlenme UYDURMA.
2. Emin olmadığın alanları BOŞ (null) bırak ve confidence skorunu 0.55 altında ver.
3. Giriş yazıları, beslenme, makro/kalori, teori, anatomi, içindekiler, sayfa numaraları, iletişim/sosyal medya ve reklam metinlerini ASLA antrenman olarak ekleme.
4. Isınma ve mobilite/esneme bölümlerini section="WARMUP" veya section="COOLDOWN" olarak ana antrenmandan ("MAIN") veya beceri bloğundan ("SKILL") ayrı etiketle.
5. Her hareket için mümkünse sourcePage (sayfa no) ve sourceQuote (metindeki birebir alıntı) alanlarını doldur.
6. Kısaltmaları tanı: HSPU=Handstand Push-Up, FL=Front Lever, BL=Back Lever, OAP=One Arm Pull-Up, PPPU=Pseudo Planche Push-Up, MU=Muscle-Up, HS=Handstand.
7. Yalnızca geçerli JSON döndür.

ÖN SONUÇ ÖZETİ:
$prelimJson

DÜŞÜK GÜVENLİ SATIRLAR:
${if (lowConfidence.isEmpty()) "(yok)" else lowConfidence.joinToString("\n")}

AYRIŞTIRILAMAYAN SATIRLAR:
${if (unparsed.isEmpty()) "(yok)" else unparsed.joinToString("\n")}

PDF METNİ (SAYFA SAYFA):
$pagesText
""".trimIndent()
    }
}

class HybridWorkoutAnalyzer(
    private val ruleParser: WorkoutPdfParser = WorkoutPdfParser()
) {

    fun shouldTriggerAi(preliminary: ParsedProgram): Boolean {
        if (preliminary.days.isEmpty()) return true
        if (preliminary.usedOcr) return true
        if (preliminary.unparsedLines.isNotEmpty()) return true
        return preliminary.days.any { d -> d.exercises.any { it.confidence < 0.70f } }
    }

    suspend fun analyze(
        pages: List<ExtractedPage>,
        fileName: String,
        sourceHash: String,
        usedOcr: Boolean,
        nanoProvider: AiAnalysisProvider? = null,
        cloudProvider: AiAnalysisProvider? = null
    ): HybridAnalysisResult {
        val preliminary = ruleParser.parsePages(
            pages = pages,
            fileName = fileName,
            sourceHash = sourceHash,
            usedOcr = usedOcr
        )

        if (!shouldTriggerAi(preliminary) || (nanoProvider == null && cloudProvider == null)) {
            return HybridAnalysisResult(
                program = preliminary,
                sourceLabel = AnalysisSourceLabel.RULE_BASED,
                aiTriggered = false,
                discrepancies = emptyList(),
                statusNotice = if (!shouldTriggerAi(preliminary)) {
                    "Kural tabanlı analiz yüksek güvenle tamamlandı."
                } else {
                    null
                }
            )
        }

        val prompt = AiPromptBuilder.buildPrompt(pages, preliminary)
        val notices = mutableListOf<String>()

        // 1) Önce cihaz içi Gemini Nano
        if (nanoProvider != null) {
            when (val nanoOutcome = nanoProvider.analyze(pages, preliminary, prompt)) {
                is AiProviderOutcome.Success -> {
                    val discrepancies = compareResults(preliminary, nanoOutcome.response)
                    val aiProgram = convertAiResponseToProgram(nanoOutcome.response, preliminary)
                    val merged = if (aiProgram.days.any { it.exercises.isNotEmpty() } && preliminary.days.isEmpty()) aiProgram else applySuggestedNameIfBetter(preliminary, nanoOutcome.response)
                    return HybridAnalysisResult(
                        program = merged,
                        sourceLabel = AnalysisSourceLabel.GEMINI_NANO,
                        aiTriggered = true,
                        discrepancies = discrepancies,
                        statusNotice = if (discrepancies.isNotEmpty()) {
                            "Gemini Nano ${discrepancies.size} uyuşmazlık/ek hareket buldu."
                        } else {
                            "Gemini Nano doğruladı; parser sonucu ile uyumlu."
                        }
                    )
                }
                is AiProviderOutcome.Skipped -> {
                    // Cihazda Nano yoksa sessizce atla
                }
                is AiProviderOutcome.Unavailable -> {
                    notices.add("${nanoOutcome.providerLabel}: ${nanoOutcome.reason}")
                }
            }
        }

        // 2) İsteğe bağlı Bulut Gemini API
        if (cloudProvider != null) {
            when (val cloudOutcome = cloudProvider.analyze(pages, preliminary, prompt)) {
                is AiProviderOutcome.Success -> {
                    val discrepancies = compareResults(preliminary, cloudOutcome.response)
                    val aiProgram = convertAiResponseToProgram(cloudOutcome.response, preliminary)
                    val useAiPrimary = aiProgram.days.any { it.exercises.isNotEmpty() } &&
                        (preliminary.days.isEmpty() || preliminary.unparsedLines.size >= 4)
                    val merged = if (useAiPrimary) aiProgram else applySuggestedNameIfBetter(preliminary, cloudOutcome.response)
                    return HybridAnalysisResult(
                        program = merged,
                        sourceLabel = AnalysisSourceLabel.GEMINI_CLOUD,
                        aiTriggered = true,
                        discrepancies = discrepancies,
                        statusNotice = if (useAiPrimary) {
                            "Gemini Bulut ${aiProgram.days.size} gün ve ${aiProgram.days.sumOf { it.exercises.size }} hareket ayrıştırdı."
                        } else if (discrepancies.isNotEmpty()) {
                            "Gemini Bulut ${discrepancies.size} uyuşmazlık/ek hareket buldu."
                        } else {
                            "Gemini Bulut doğruladı; parser sonucu ile uyumlu."
                        }
                    )
                }
                is AiProviderOutcome.Skipped -> {
                    // Kullanıcı kapalı bırakmışsa sessiz geç
                }
                is AiProviderOutcome.Unavailable -> {
                    notices.add("${cloudOutcome.providerLabel}: ${cloudOutcome.reason}")
                }
            }
        }

        // Fallback: parser sonucuyla devam et ve kullanıcıya bildir
        val fallbackNotice = if (notices.isNotEmpty()) {
            "AI analizi kullanılamadı (${notices.joinToString(" • ")}). Kural tabanlı analiz sonucuyla devam ediliyor."
        } else {
            "Kural tabanlı analiz sonucu gösteriliyor."
        }

        return HybridAnalysisResult(
            program = preliminary,
            sourceLabel = AnalysisSourceLabel.RULE_BASED,
            aiTriggered = true,
            discrepancies = emptyList(),
            statusNotice = fallbackNotice
        )
    }

    private fun convertAiResponseToProgram(ai: AiProgramResponse, base: ParsedProgram): ParsedProgram {
        val aiDays = ai.days.mapIndexed { idx, d ->
            ParsedDay(
                title = d.title.ifBlank { "Gün ${idx + 1}" },
                dayIndex = idx,
                exercises = d.exercises.map { mapAiExerciseToParsed(it) }
            )
        }.filter { it.exercises.isNotEmpty() }
        return base.copy(
            suggestedName = ai.programName?.takeIf { it.isNotBlank() } ?: base.suggestedName,
            days = if (aiDays.isNotEmpty()) aiDays else base.days
        )
    }

    private fun applySuggestedNameIfBetter(base: ParsedProgram, ai: AiProgramResponse): ParsedProgram {
        val aiName = ai.programName?.trim()
        return if (!aiName.isNullOrBlank() && (base.suggestedName == "Yeni Antrenman Programı" || base.suggestedName.length < 4)) {
            base.copy(suggestedName = aiName)
        } else {
            base
        }
    }

    fun compareResults(parserProgram: ParsedProgram, aiResponse: AiProgramResponse): List<AnalysisDiscrepancy> {
        val discrepancies = mutableListOf<AnalysisDiscrepancy>()
        var idCounter = 1

        aiResponse.days.forEachIndexed { aiDayIdx, aiDay ->
            val matchedDayIdx = parserProgram.days.indexOfFirst {
                it.title.equals(aiDay.title, ignoreCase = true)
            }.takeIf { it >= 0 } ?: aiDayIdx.takeIf { it in parserProgram.days.indices } ?: 0

            val parserDay = parserProgram.days.getOrNull(matchedDayIdx)

            for (aiExRaw in aiDay.exercises) {
                val aiEx = mapAiExerciseToParsed(aiExRaw)
                if (parserDay == null) {
                    discrepancies.add(
                        AnalysisDiscrepancy(
                            id = "disc_${idCounter++}",
                            dayIndex = matchedDayIdx,
                            dayTitle = aiDay.title,
                            exerciseIndex = null,
                            summary = "AI yeni hareket buldu: ${aiEx.name}",
                            parserExercise = null,
                            aiExercise = aiEx
                        )
                    )
                    continue
                }

                val matchedExIdx = parserDay.exercises.indexOfFirst { pEx ->
                    namesMatch(pEx, aiEx)
                }

                if (matchedExIdx < 0) {
                    discrepancies.add(
                        AnalysisDiscrepancy(
                            id = "disc_${idCounter++}",
                            dayIndex = matchedDayIdx,
                            dayTitle = parserDay.title,
                            exerciseIndex = null,
                            summary = "AI ek hareket önerdi: ${aiEx.name}",
                            parserExercise = null,
                            aiExercise = aiEx
                        )
                    )
                } else {
                    val pEx = parserDay.exercises[matchedExIdx]
                    val diffs = mutableListOf<String>()
                    if (aiExRaw.sets != null && pEx.sets != aiEx.sets) diffs.add("Set: ${pEx.sets} ↔ ${aiEx.sets}")
                    if (!aiExRaw.reps.isNullOrBlank() && !pEx.reps.equals(aiEx.reps, ignoreCase = true)) diffs.add("Tekrar: ${pEx.reps ?: "—"} ↔ ${aiEx.reps}")
                    if (aiExRaw.holdSeconds != null && pEx.holdSeconds != aiEx.holdSeconds) diffs.add("Hold: ${pEx.holdSeconds ?: "—"}sn ↔ ${aiEx.holdSeconds}sn")
                    if (pEx.section != aiEx.section) diffs.add("Bölüm: ${pEx.section.labelTr} ↔ ${aiEx.section.labelTr}")
                    if (pEx.category != aiEx.category) diffs.add("Kategori: ${pEx.category.labelTr} ↔ ${aiEx.category.labelTr}")

                    if (diffs.isNotEmpty()) {
                        discrepancies.add(
                            AnalysisDiscrepancy(
                                id = "disc_${idCounter++}",
                                dayIndex = matchedDayIdx,
                                dayTitle = parserDay.title,
                                exerciseIndex = matchedExIdx,
                                summary = diffs.joinToString(" • "),
                                parserExercise = pEx,
                                aiExercise = aiEx
                            )
                        )
                    }
                }
            }
        }
        return discrepancies
    }

    fun applyResolution(
        program: ParsedProgram,
        discrepancy: AnalysisDiscrepancy,
        resolution: DiscrepancyResolution
    ): ParsedProgram {
        if (resolution == DiscrepancyResolution.USE_PARSER) return program

        val days = program.days.toMutableList()
        if (discrepancy.dayIndex !in days.indices) {
            days.add(
                ParsedDay(
                    title = discrepancy.dayTitle,
                    dayIndex = days.size,
                    exercises = listOf(discrepancy.aiExercise)
                )
            )
            return program.copy(days = days)
        }

        val day = days[discrepancy.dayIndex]
        val exercises = day.exercises.toMutableList()
        val exIdx = discrepancy.exerciseIndex
        if (exIdx != null && exIdx in exercises.indices) {
            val existing = exercises[exIdx]
            exercises[exIdx] = discrepancy.aiExercise.copy(
                rawLine = existing.rawLine,
                sourcePage = discrepancy.aiExercise.sourcePage ?: existing.sourcePage,
                sourceQuote = discrepancy.aiExercise.sourceQuote ?: existing.sourceQuote
            )
        } else {
            exercises.add(discrepancy.aiExercise)
        }
        days[discrepancy.dayIndex] = day.copy(exercises = exercises)
        return program.copy(days = days)
    }

    private fun namesMatch(parser: ParsedExercise, ai: ParsedExercise): Boolean {
        val pName = parser.name.lowercase().trim()
        val aName = ai.name.lowercase().trim()
        if (pName == aName || pName.contains(aName) || aName.contains(pName)) return true
        val pCanon = parser.canonicalName?.lowercase()?.trim()
        val aCanon = ai.canonicalName?.lowercase()?.trim()
        return pCanon != null && (pCanon == aCanon || pCanon == aName || aCanon == pName)
    }

    private fun mapAiExerciseToParsed(ai: AiExerciseResponse): ParsedExercise {
        val section = runCatching { WorkoutSection.valueOf(ai.section.uppercase()) }.getOrDefault(WorkoutSection.MAIN)
        val dictMeta = CalisthenicsDictionary.enrich(ai.name, ai.sourceQuote.orEmpty(), section)
        val category = runCatching { ExerciseCategory.valueOf(ai.category.uppercase()) }.getOrDefault(dictMeta.category)
        val equipment = runCatching { Equipment.valueOf(ai.equipment.uppercase()) }.getOrDefault(dictMeta.equipment)
        val progression = runCatching { ProgressionLevel.valueOf(ai.progressionLevel.uppercase()) }.getOrDefault(dictMeta.progressionLevel)
        val laterality = runCatching { Laterality.valueOf(ai.laterality.uppercase()) }.getOrDefault(dictMeta.laterality)
        val conf = ai.confidence.coerceIn(0f, 1f)
        val format = when {
            ai.reps?.contains("max hold", ignoreCase = true) == true -> CalisthenicsFormat.MAX_HOLD
            ai.holdSeconds != null && ai.holdSeconds > 0 -> CalisthenicsFormat.STATIC_HOLD
            section == WorkoutSection.SKILL -> CalisthenicsFormat.SKILL_PRACTICE
            else -> CalisthenicsFormat.STANDARD
        }

        return ParsedExercise(
            name = ai.name.trim(),
            sets = (ai.sets ?: 1).coerceAtLeast(1),
            reps = ai.reps?.trim()?.takeIf { it.isNotEmpty() },
            holdSeconds = ai.holdSeconds?.takeIf { it > 0 },
            restSeconds = ai.restSeconds?.takeIf { it >= 0 },
            notes = ai.notes?.trim()?.takeIf { it.isNotEmpty() },
            confidence = conf,
            confidenceLevel = confidenceLevelFor(conf),
            rawLine = ai.sourceQuote?.takeIf { it.isNotBlank() } ?: ai.name,
            category = category,
            equipment = equipment,
            progressionLevel = progression,
            targetMuscleOrSkill = ai.targetMuscleOrSkill?.takeIf { it.isNotBlank() } ?: dictMeta.targetMuscleOrSkill,
            laterality = laterality,
            section = section,
            trainingFormat = format,
            canonicalName = dictMeta.canonicalName,
            sourcePage = ai.sourcePage,
            sourceQuote = ai.sourceQuote
        )
    }
}
