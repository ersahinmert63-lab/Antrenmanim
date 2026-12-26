package com.antrenmanim.parser

import com.antrenmanim.parser.ai.AiAnalysisProvider
import com.antrenmanim.parser.ai.AiDayResponse
import com.antrenmanim.parser.ai.AiExerciseResponse
import com.antrenmanim.parser.ai.AiProgramResponse
import com.antrenmanim.parser.ai.AiProviderOutcome
import com.antrenmanim.parser.ai.AnalysisSourceLabel
import com.antrenmanim.parser.ai.DiscrepancyResolution
import com.antrenmanim.parser.ai.HybridWorkoutAnalyzer
import com.antrenmanim.parser.model.BlockType
import com.antrenmanim.parser.model.CalisthenicsFormat
import com.antrenmanim.parser.model.Equipment
import com.antrenmanim.parser.model.ExerciseCategory
import com.antrenmanim.parser.model.ExtractedLine
import com.antrenmanim.parser.model.ExtractedPage
import com.antrenmanim.parser.model.Laterality
import com.antrenmanim.parser.model.ParsedProgram
import com.antrenmanim.parser.model.ProgressionLevel
import com.antrenmanim.parser.model.WorkoutSection
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalisthenicsAndHybridAiTest {

    private val parser = WorkoutPdfParser()
    private val hybrid = HybridWorkoutAnalyzer(parser)

    @Test
    fun `1 - statik hold programi ve max hold yuzde formatlari`() {
        val text = """
            Statik Güç Programı
            Day 1 - Static Day
            Tuck Planche Hold 5x10sn paralette rest 2dk
            FL 3x max hold bar rest 3dk
            Handstand Hold 4x %80 max wall rest 90s
            L-Sit 4x15sn paralette rest 90s
            Human Flag 3x8sn rest 2dk
        """.trimIndent()

        val result = parser.parse(text)
        assertEquals(1, result.days.size)
        val ex = result.days[0].exercises
        assertEquals(5, ex.size)

        assertEquals(ExerciseCategory.STATIC, ex[0].category)
        assertEquals(Equipment.PARALLETTE, ex[0].equipment)
        assertEquals(ProgressionLevel.TUCK, ex[0].progressionLevel)
        assertEquals(5, ex[0].sets)
        assertEquals(10, ex[0].holdSeconds)
        assertEquals(CalisthenicsFormat.STATIC_HOLD, ex[0].trainingFormat)

        assertEquals("Front Lever", ex[1].canonicalName)
        assertEquals(3, ex[1].sets)
        assertEquals(CalisthenicsFormat.MAX_HOLD, ex[1].trainingFormat)

        assertEquals("Handstand", ex[2].canonicalName)
        assertEquals(Equipment.WALL, ex[2].equipment)
        assertEquals(4, ex[2].sets)
        assertEquals(CalisthenicsFormat.PERCENT_MAX, ex[2].trainingFormat)

        assertEquals(4, ex[3].sets)
        assertEquals(15, ex[3].holdSeconds)
        assertEquals(3, ex[4].sets)
        assertEquals("Human Flag", ex[4].canonicalName)
    }

    @Test
    fun `2 - skill ve guc karisik gun kisaltmalar ve tek taraf`() {
        val text = """
            Gün 1 - İtiş ve Skill
            Skill Practice:
            Wall Handstand Balance 10dk
            Ana Antrenman:
            HSPU 4x6 duvar rest 2dk
            OAP 3x3 bar rest 3dk
            PPPU 4x10 zemin rest 90s
        """.trimIndent()

        val result = parser.parse(text)
        assertEquals(1, result.days.size)
        val ex = result.days[0].exercises
        assertEquals(4, ex.size)

        assertEquals(WorkoutSection.SKILL, ex[0].section)
        assertEquals(CalisthenicsFormat.SKILL_PRACTICE, ex[0].trainingFormat)
        assertEquals(1, ex[0].sets)

        assertEquals("Handstand Push-Up", ex[1].canonicalName)
        assertEquals(ExerciseCategory.DYNAMIC_PUSH, ex[1].category)
        assertEquals(Equipment.WALL, ex[1].equipment)
        assertEquals(4, ex[1].sets)

        assertEquals("One Arm Pull-Up", ex[2].canonicalName)
        assertEquals(ExerciseCategory.DYNAMIC_PULL, ex[2].category)
        assertEquals(Laterality.UNILATERAL, ex[2].laterality)
        assertEquals(3, ex[2].sets)

        assertEquals("Pseudo Planche Push-Up", ex[3].canonicalName)
        assertEquals(Equipment.FLOOR, ex[3].equipment)
        assertEquals(4, ex[3].sets)
    }

    @Test
    fun `3 - turkce calisthenics rutini negatifler ve izometrik bekleme`() {
        val text = """
            Pazartesi - Çekiş ve Core
            Isınma:
            Bilek Hazırlığı 2x45sn
            Ana Bölüm:
            Barfiks Negatif 4x5 bar rest 2dk
            Şınav İzometrik Bekleme 3x10 rest 90s
            Amut Duruşu 3x30sn duvar rest 60s
            Soğuma:
            Omuz Mobilitesi 2x40sn
        """.trimIndent()

        val result = parser.parse(text)
        assertEquals(1, result.days.size)
        val ex = result.days[0].exercises
        assertEquals(5, ex.size)

        assertEquals(WorkoutSection.WARMUP, ex[0].section)
        assertEquals(ExerciseCategory.MOBILITY, ex[0].category)
        assertEquals(2, ex[0].sets)

        assertEquals(WorkoutSection.MAIN, ex[1].section)
        assertEquals(CalisthenicsFormat.NEGATIVE, ex[1].trainingFormat)
        assertEquals(4, ex[1].sets)

        assertEquals(CalisthenicsFormat.ISOMETRIC_PAUSE, ex[2].trainingFormat)
        assertEquals(3, ex[2].sets)

        assertEquals(ExerciseCategory.STATIC, ex[3].category)
        assertEquals(3, ex[3].sets)

        assertEquals(WorkoutSection.COOLDOWN, ex[4].section)
        assertEquals(ExerciseCategory.MOBILITY, ex[4].category)
        assertEquals(2, ex[4].sets)
    }

    @Test
    fun `4 - tablo formati calisthenics ekipman sutunu`() {
        val text = """
            Gün 1 - Halka ve Paralette
            Egzersiz | Ekipman | Set | Tekrar/Süre | Dinlenme
            ---|---|---|---|---
            Ring Dip | Rings | 4 | 8-10 | 90sn
            L-Sit | Paralette | 5 | 15sn | 60sn
            Pistol Squat | Zemin | 3 | 6/bacak | 90sn
        """.trimIndent()

        val result = parser.parse(text)
        assertEquals(1, result.days.size)
        val ex = result.days[0].exercises
        assertEquals(3, ex.size)

        assertEquals(Equipment.RINGS, ex[0].equipment)
        assertEquals(4, ex[0].sets)
        assertEquals(Equipment.PARALLETTE, ex[1].equipment)
        assertEquals(5, ex[1].sets)
        assertEquals(15, ex[1].holdSeconds)
        assertEquals(ExerciseCategory.LEGS, ex[2].category)
        assertEquals(Laterality.UNILATERAL, ex[2].laterality)
        assertEquals(3, ex[2].sets)
    }

    @Test
    fun `5 - isinma teori beslenme icindekiler ve iletisim filtreleme`() {
        val pages = listOf(
            ExtractedPage(
                pageNumber = 1,
                lines = listOf(
                    ExtractedLine("İçindekiler", pageNumber = 1, isVisualHeading = true),
                    ExtractedLine("Bölüm 1: Giriş .......... 2", pageNumber = 1),
                    ExtractedLine("Bölüm 2: Beslenme ....... 4", pageNumber = 1),
                    ExtractedLine("Giriş:", pageNumber = 1, isVisualHeading = true),
                    ExtractedLine("Bu rehber vücut ağırlığıyla güçlenmek isteyen sporcular için hazırlanmış kapsamlı bir program kitabıdır ve teori içerir.", pageNumber = 1),
                    ExtractedLine("Beslenme:", pageNumber = 1, isVisualHeading = true),
                    ExtractedLine("Günlük protein alımını kilogram başına 1.8 gram olarak tutun ve bol su için.", pageNumber = 1),
                    ExtractedLine("İletişim: koc@ornek.com | @calisthenics_tr", pageNumber = 1)
                )
            ),
            ExtractedPage(
                pageNumber = 2,
                lines = listOf(
                    ExtractedLine("Gün 1 - İtiş", pageNumber = 2, isVisualHeading = true, isBold = true, fontSize = 18f),
                    ExtractedLine("Isınma:", pageNumber = 2),
                    ExtractedLine("Wrist Prep 2x40sn", pageNumber = 2),
                    ExtractedLine("Ana Antrenman:", pageNumber = 2),
                    ExtractedLine("Dips 4x10 rest 90s", pageNumber = 2),
                    ExtractedLine("Push-Up 3x15 rest 60s", pageNumber = 2),
                    ExtractedLine("Soğuma:", pageNumber = 2),
                    ExtractedLine("Pancake Stretch 2x60sn", pageNumber = 2)
                )
            )
        )

        val result = parser.parsePages(pages)
        assertEquals(1, result.days.size)
        val ex = result.days[0].exercises
        assertEquals(4, ex.size)
        assertEquals(WorkoutSection.WARMUP, ex[0].section)
        assertEquals(WorkoutSection.MAIN, ex[1].section)
        assertEquals(WorkoutSection.MAIN, ex[2].section)
        assertEquals(WorkoutSection.COOLDOWN, ex[3].section)
        assertEquals(2, ex[1].sourcePage)
        assertTrue(result.filteredNonWorkoutCount >= 5)
        assertTrue(result.unparsedLines.isEmpty())
    }

    @Test
    fun `6 - superset cluster set ve grease the groove`() {
        val text = """
            Day 1 - Pull Strength
            A1. Pull-Up 4x(2+2+2) rest 2dk
            A2. Inverted Row 4x12 rings rest 90s
            Push-Up 5x6 GTG rest 0s
        """.trimIndent()

        val result = parser.parse(text)
        assertEquals(1, result.days.size)
        val ex = result.days[0].exercises
        assertEquals(3, ex.size)

        assertEquals(BlockType.SUPERSET, ex[0].blockType)
        assertEquals(CalisthenicsFormat.CLUSTER_SET, ex[0].trainingFormat)
        assertEquals(4, ex[0].sets)
        assertEquals("2+2+2", ex[0].reps)

        assertEquals(BlockType.SUPERSET, ex[1].blockType)
        assertEquals(Equipment.RINGS, ex[1].equipment)
        assertEquals(4, ex[1].sets)

        assertEquals(CalisthenicsFormat.GREASE_THE_GROOVE, ex[2].trainingFormat)
        assertEquals(5, ex[2].sets)
    }

    @Test
    fun `7 - emom amrap ve circuit bloklari`() {
        val text = """
            Gün 1 - Kondisyon
            EMOM 10 dk
            5 Bar Muscle-Up
            10 Dips
            AMRAP 12 min
            8 Hanging Leg Raise
            15 Air Squat
            Circuit 3 Tur
            12 Burpee
        """.trimIndent()

        val result = parser.parse(text)
        assertEquals(1, result.days.size)
        val ex = result.days[0].exercises
        assertEquals(5, ex.size)

        assertEquals(BlockType.EMOM, ex[0].blockType)
        assertEquals(10, ex[0].blockDurationMinutes)
        assertEquals("Bar Muscle-Up", ex[0].canonicalName)

        assertEquals(BlockType.AMRAP, ex[2].blockType)
        assertEquals(12, ex[2].blockDurationMinutes)
        assertEquals(ExerciseCategory.CORE, ex[2].category)

        assertEquals(BlockType.CIRCUIT, ex[4].blockType)
        assertEquals(3, ex[4].sets)
    }

    @Test
    fun `8 - progresyon seviyeli planche programi`() {
        val text = """
            Planche Master
            Day 1 - Planche A
            Tuck Planche Hold 4x12sn paralette rest 2dk
            Adv. Tuck Planche Hold 4x8sn paralette rest 3dk
            One Leg Planche Hold 3x6sn paralette rest 3dk
            Straddle Planche Hold 3x5sn rings rest 3dk
            Full Planche Lean 3x15sn floor rest 90s
        """.trimIndent()

        val result = parser.parse(text)
        assertEquals(1, result.days.size)
        val ex = result.days[0].exercises
        assertEquals(5, ex.size)

        assertEquals(ProgressionLevel.TUCK, ex[0].progressionLevel)
        assertEquals(4, ex[0].sets)
        assertEquals(ProgressionLevel.ADV_TUCK, ex[1].progressionLevel)
        assertEquals(4, ex[1].sets)
        assertEquals(ProgressionLevel.ONE_LEG, ex[2].progressionLevel)
        assertEquals(3, ex[2].sets)
        assertEquals(ProgressionLevel.STRADDLE, ex[3].progressionLevel)
        assertEquals(Equipment.RINGS, ex[3].equipment)
        assertEquals(ProgressionLevel.FULL, ex[4].progressionLevel)
        assertEquals(Equipment.FLOOR, ex[4].equipment)
    }

    @Test
    fun `9 - mock ai hibrit analiz uyusmazlik tespiti ve secim uygulama`() = runBlocking {
        val pages = listOf(
            ExtractedPage(
                pageNumber = 1,
                lines = listOf(
                    ExtractedLine("Gün 1 - Skill", pageNumber = 1, isVisualHeading = true),
                    ExtractedLine("Straddle Planche 3 set", pageNumber = 1), // düşük güvenli (tekrar/hold eksik)
                    ExtractedLine("Biraz belirsiz satır FL çalışması", pageNumber = 1)
                )
            )
        )

        val mockNano = object : AiAnalysisProvider {
            override val label = "Mock Gemini Nano"
            override suspend fun analyze(
                pages: List<ExtractedPage>,
                preliminary: ParsedProgram,
                promptText: String
            ): AiProviderOutcome {
                assertTrue(promptText.contains("ASLA hareket"))
                return AiProviderOutcome.Success(
                    providerLabel = label,
                    response = AiProgramResponse(
                        programName = "Planche & FL",
                        days = listOf(
                            AiDayResponse(
                                title = "Gün 1 - Skill",
                                exercises = listOf(
                                    AiExerciseResponse(
                                        name = "Straddle Planche",
                                        category = "STATIC",
                                        equipment = "PARALLETTE",
                                        progressionLevel = "STRADDLE",
                                        section = "SKILL",
                                        sets = 4,
                                        holdSeconds = 8,
                                        sourcePage = 1,
                                        sourceQuote = "Straddle Planche 3 set",
                                        confidence = 0.88f
                                    ),
                                    AiExerciseResponse(
                                        name = "Front Lever",
                                        category = "STATIC",
                                        equipment = "PULL_UP_BAR",
                                        section = "MAIN",
                                        sets = 3,
                                        holdSeconds = 10,
                                        sourcePage = 1,
                                        sourceQuote = "Biraz belirsiz satır FL çalışması",
                                        confidence = 0.72f
                                    )
                                )
                            )
                        )
                    )
                )
            }
        }

        val res = hybrid.analyze(pages, "planche.pdf", "hash123", usedOcr = false, nanoProvider = mockNano)
        assertTrue(res.aiTriggered)
        assertEquals(AnalysisSourceLabel.GEMINI_NANO, res.sourceLabel)
        assertEquals(2, res.discrepancies.size)

        // İlk uyuşmazlık AI lehine uygulansın -> set 3'ten 4'e ve hold 8sn'ye güncellenmeli
        val updated = hybrid.applyResolution(res.program, res.discrepancies[0], DiscrepancyResolution.USE_AI)
        assertEquals(4, updated.days[0].exercises[0].sets)
        assertEquals(8, updated.days[0].exercises[0].holdSeconds)
        assertEquals(1, updated.days[0].exercises[0].sourcePage)
        assertNotNull(updated.days[0].exercises[0].sourceQuote)
    }

    @Test
    fun `10 - mock ai erisilemez oldugunda parser sonucu ile devam eder`() = runBlocking {
        val pages = listOf(
            ExtractedPage(
                pageNumber = 1,
                lines = listOf(
                    ExtractedLine("Gün 1", pageNumber = 1),
                    ExtractedLine("Barfiks 4x8 rest 90s", pageNumber = 1),
                    ExtractedLine("Belirsiz not satırı", pageNumber = 1)
                )
            )
        )

        val unavailableCloud = object : AiAnalysisProvider {
            override val label = "Gemini Bulut"
            override suspend fun analyze(
                pages: List<ExtractedPage>,
                preliminary: ParsedProgram,
                promptText: String
            ): AiProviderOutcome = AiProviderOutcome.Unavailable(label, "İnternet bağlantısı yok")
        }

        val res = hybrid.analyze(pages, "test.pdf", "hash456", usedOcr = false, nanoProvider = null, cloudProvider = unavailableCloud)
        assertTrue(res.aiTriggered)
        assertEquals(AnalysisSourceLabel.RULE_BASED, res.sourceLabel)
        assertEquals(1, res.program.days.size)
        assertEquals(1, res.program.days[0].exercises.size)
        assertEquals(4, res.program.days[0].exercises[0].sets)
        assertNotNull(res.statusNotice)
        assertTrue(res.statusNotice!!.contains("Kural tabanlı"))
    }
}
