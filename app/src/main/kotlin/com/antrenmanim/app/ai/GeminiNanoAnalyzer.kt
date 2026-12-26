package com.antrenmanim.app.ai

import com.antrenmanim.parser.ai.AiAnalysisProvider
import com.antrenmanim.parser.ai.AiDayResponse
import com.antrenmanim.parser.ai.AiExerciseResponse
import com.antrenmanim.parser.ai.AiProgramResponse
import com.antrenmanim.parser.ai.AiProviderOutcome
import com.antrenmanim.parser.model.ExtractedPage
import com.antrenmanim.parser.model.ParsedProgram
import com.google.mlkit.genai.common.ExperimentalGenAiApi
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Feature
import com.google.mlkit.genai.prompt.GenerateContentRequest
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateTypedContentRequest
import com.google.mlkit.genai.schema.annotations.Generable
import com.google.mlkit.genai.schema.annotations.Guide

@Generable("Calisthenics exercise extracted from the PDF text")
data class NanoExercise(
    @Guide(description = "Exercise name verbatim from the PDF")
    val name: String = "",
    @Guide(
        description = "Exercise category",
        enumValues = ["STATIC", "DYNAMIC_PUSH", "DYNAMIC_PULL", "CORE", "MOBILITY", "LEGS"]
    )
    val category: String = "DYNAMIC_PUSH",
    @Guide(
        description = "Equipment required",
        enumValues = ["FLOOR", "PULL_UP_BAR", "PARALLETTE", "RINGS", "WALL", "DIP_BARS", "RESISTANCE_BAND", "OTHER"]
    )
    val equipment: String = "FLOOR",
    @Guide(
        description = "Calisthenics progression level",
        enumValues = ["BEGINNER", "TUCK", "ADV_TUCK", "ONE_LEG", "STRADDLE", "FULL", "WEIGHTED", "ASSISTED", "UNSPECIFIED"]
    )
    val progressionLevel: String = "UNSPECIFIED",
    @Guide(
        description = "Workout section",
        enumValues = ["WARMUP", "SKILL", "MAIN", "COOLDOWN"]
    )
    val section: String = "MAIN",
    @Guide(
        description = "Laterality",
        enumValues = ["BILATERAL", "UNILATERAL"]
    )
    val laterality: String = "BILATERAL",
    @Guide(description = "Number of sets, 0 if unknown", minimum = 0.0, maximum = 30.0)
    val sets: Int = 0,
    @Guide(description = "Reps string if dynamic, empty if unknown or hold")
    val reps: String = "",
    @Guide(description = "Hold duration in seconds if static hold, 0 otherwise", minimum = 0.0, maximum = 600.0)
    val holdSeconds: Int = 0,
    @Guide(description = "Rest duration in seconds if stated, 0 otherwise", minimum = 0.0, maximum = 600.0)
    val restSeconds: Int = 0,
    @Guide(description = "Source page number", minimum = 1.0, maximum = 200.0)
    val sourcePage: Int = 1,
    @Guide(description = "Exact short quote from source PDF")
    val sourceQuote: String = "",
    @Guide(description = "Confidence score between 0 and 1", minimum = 0.0, maximum = 1.0)
    val confidence: Float = 0.5f
)

@Generable("Workout day containing exercises")
data class NanoDay(
    @Guide(description = "Day title from PDF")
    val title: String = "",
    @Guide(description = "Exercises for this day", minItems = 0, maxItems = 25)
    val exercises: List<NanoExercise> = emptyList()
)

@Generable("Extracted calisthenics workout program")
data class NanoCalisthenicsResponse(
    @Guide(description = "Program name if clearly stated")
    val programName: String = "",
    @Guide(description = "Workout days only; exclude theory, nutrition, TOC, ads", minItems = 0, maxItems = 14)
    val days: List<NanoDay> = emptyList()
)

/**
 * Cihaz içi Gemini Nano analizörü (ML Kit GenAI Prompt API + @Generable Structured Output).
 * Cihazda Nano yoksa sessizce [AiProviderOutcome.Skipped] döner.
 */
class GeminiNanoAnalyzer : AiAnalysisProvider {

    override val label: String = "Gemini Nano (Cihaz İçi)"

    suspend fun checkNanoStatusLabel(): String {
        val model = runCatching { Generation.getClient() }.getOrNull() ?: return "Bu cihazda desteklenmiyor"
        return try {
            when (model.checkStatus()) {
                FeatureStatus.AVAILABLE -> {
                    val hasStructured = runCatching {
                        model.getAvailableFeatures().contains(Feature.STRUCTURED_OUTPUT)
                    }.getOrDefault(false)
                    if (hasStructured) "Kullanıma hazır (Structured Output)" else "Mevcut (Structured Output yok)"
                }
                FeatureStatus.DOWNLOADABLE -> "İndirilebilir (AICore)"
                FeatureStatus.DOWNLOADING -> "İndiriliyor..."
                else -> "Bu cihazda desteklenmiyor"
            }
        } catch (_: Throwable) {
            "Kontrol edilemedi"
        } finally {
            runCatching { model.close() }
        }
    }

    @OptIn(ExperimentalGenAiApi::class)
    override suspend fun analyze(
        pages: List<ExtractedPage>,
        preliminary: ParsedProgram,
        promptText: String
    ): AiProviderOutcome {
        val model = runCatching { Generation.getClient() }.getOrNull()
            ?: return AiProviderOutcome.Skipped("Gemini Nano istemcisi başlatılamadı")

        return try {
            val status = model.checkStatus()
            if (status != FeatureStatus.AVAILABLE) {
                return AiProviderOutcome.Skipped("Gemini Nano mevcut değil")
            }
            if (!model.getAvailableFeatures().contains(Feature.STRUCTURED_OUTPUT)) {
                return AiProviderOutcome.Skipped("Structured Output özelliği desteklenmiyor")
            }

            // Cihaz içi context penceresine sığdırmak için promptu sınırla (~4000 token)
            val compactPrompt = promptText.take(9_000)
            val baseRequest = GenerateContentRequest.Builder(TextPart(compactPrompt)).build()
            val typedRequest = generateTypedContentRequest(
                generateContentRequest = baseRequest,
                outputClass = NanoCalisthenicsResponse::class
            )

            val response = model.generateContent(typedRequest)
            val nanoObj = response.candidates.firstOrNull()?.response
                ?: return AiProviderOutcome.Unavailable(label, "Yapılandırılmış yanıt üretilemedi")

            AiProviderOutcome.Success(
                providerLabel = label,
                response = nanoObj.toAiProgramResponse()
            )
        } catch (t: Throwable) {
            AiProviderOutcome.Skipped("Cihaz içi analiz atlandı")
        } finally {
            runCatching { model.close() }
        }
    }

    private fun NanoCalisthenicsResponse.toAiProgramResponse(): AiProgramResponse =
        AiProgramResponse(
            programName = programName.takeIf { it.isNotBlank() },
            days = days.map { day ->
                AiDayResponse(
                    title = day.title.ifBlank { "Gün" },
                    exercises = day.exercises.map { ex ->
                        AiExerciseResponse(
                            name = ex.name,
                            category = ex.category,
                            equipment = ex.equipment,
                            progressionLevel = ex.progressionLevel,
                            laterality = ex.laterality,
                            section = ex.section,
                            sets = ex.sets.takeIf { it > 0 },
                            reps = ex.reps.takeIf { it.isNotBlank() },
                            holdSeconds = ex.holdSeconds.takeIf { it > 0 },
                            restSeconds = ex.restSeconds.takeIf { it > 0 },
                            sourcePage = ex.sourcePage.takeIf { it > 0 },
                            sourceQuote = ex.sourceQuote.takeIf { it.isNotBlank() },
                            confidence = ex.confidence.coerceIn(0f, 1f)
                        )
                    }
                )
            }
        )
}
