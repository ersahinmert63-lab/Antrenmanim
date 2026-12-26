package com.antrenmanim.parser

import com.antrenmanim.parser.model.BlockType
import com.antrenmanim.parser.model.Equipment
import com.antrenmanim.parser.model.ExerciseCategory
import com.antrenmanim.parser.model.ExtractedLine
import com.antrenmanim.parser.model.ExtractedPage
import com.antrenmanim.parser.model.ProgressionLevel
import com.antrenmanim.parser.model.WorkoutSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MertErsahinV7ProgramTest {

    private val parser = WorkoutPdfParser()

    @Test
    fun `10 sayfalik gercek 5-day weighted calisthenics pdf tam 5 gun ayrilmali`() {
        val pages = listOf(
            ExtractedPage(
                1, listOf(
                    ExtractedLine("MERT ERSAHIN — ADVANCED EDITION", 1),
                    ExtractedLine("5-DAY WEIGHTED", 1, isVisualHeading = true),
                    ExtractedLine("CALISTHENICS PROGRAM", 1, isVisualHeading = true),
                    ExtractedLine("THIS WEEK", 1),
                    ExtractedLine("WHAT'S NEW IN V7", 1),
                    ExtractedLine("HRV AUTOREGULATION", 1),
                    ExtractedLine("EQUIPMENT", 1),
                    ExtractedLine("PROGRAM OVERVIEW PAGE 01", 1)
                )
            ),
            ExtractedPage(
                2, listOf(
                    ExtractedLine("DAY 1 OF 5", 2),
                    ExtractedLine("Front Lever — Strength", 2, isVisualHeading = true, isBold = true, fontSize = 22f),
                    ExtractedLine("Static hold, weighted raises, Front Lever Touch skill work", 2),
                    ExtractedLine("SKILL WORK", 2),
                    ExtractedLine("Full Front Lever Hold 6 × 6–8 sec · 3 min", 2, isBold = true),
                    ExtractedLine("Build toward a clean 10 sec before adding any load.", 2),
                    ExtractedLine("Weighted Front Lever Raises VEST 5 × 3–5 · 3 min", 2, isVisualHeading = true, isBold = true),
                    ExtractedLine("Add 2.5 kg once every set feels sub-max.", 2),
                    ExtractedLine("FL TOUCH — CURRENT PHASE", 2),
                    ExtractedLine("WK 1–2 Jump-to-FL Negative 4×3–4 · 3 min", 2),
                    ExtractedLine("WK 3–4 Floor-Assisted FL Touch 4×2–4 · 3 min", 2),
                    ExtractedLine("WK 5–6 FL Touch — Low Bar 5×1–3 · 3 min", 2),
                    ExtractedLine("RUN CURRENT PHASE ONLY", 2),
                    ExtractedLine("Full breakdown and cues live on the reference pages.", 2),
                    ExtractedLine("BLOCK A — ALTERNATE", 2),
                    ExtractedLine("Weighted Pull-ups VEST 5×5–7 · 90 sec", 2),
                    ExtractedLine("Hanging Leg Raises 5×12–15 · 60 sec", 2),
                    ExtractedLine("BLOCK B — ALTERNATE", 2),
                    ExtractedLine("Weighted FL Rows VEST 4×5–6 · 2 min", 2),
                    ExtractedLine("5–7.5 kg vest", 2),
                    ExtractedLine("Straddle Planche Hold 4×8–12 sec · 60 sec", 2),
                    ExtractedLine("PROGRESSION", 2),
                    ExtractedLine("Full lever: +1 sec/week toward 10 sec.", 2),
                    ExtractedLine("DAY 1 — FRONT LEVER PAGE 02", 2)
                )
            ),
            ExtractedPage(
                3, listOf(
                    ExtractedLine("DAY 2 OF 5", 3),
                    ExtractedLine("Planche — Strength", 3, isVisualHeading = true, isBold = true, fontSize = 22f),
                    ExtractedLine("Hold ladder, press roadmap, straddle support work", 3),
                    ExtractedLine("FULL PLANCHE HOLD — LOAD LADDER", 3, isVisualHeading = true),
                    ExtractedLine("STAGE 1 6 × 10 sec, clean hips level BODYWEIGHT", 3),
                    ExtractedLine("STAGE 2 6 × 10 sec, same standard +1.25 KG", 3),
                    ExtractedLine("STAGE 3 6 × 10 sec, same standard +2.5 KG", 3),
                    ExtractedLine("STAGE 4 6 × 10 sec, same standard +3.75 KG", 3),
                    ExtractedLine("STAGE 5 6 × 10 sec, same standard +5 KG", 3),
                    ExtractedLine("LADDER RULE", 3),
                    ExtractedLine("Advance one stage only once all 6 sets hit 10 sec clean.", 3),
                    ExtractedLine("PLANCHE PRESS — CURRENT PHASE", 3),
                    ExtractedLine("WK 1–2 Bottom-Range Press Pulses 4×3–5 · 2 min", 3),
                    ExtractedLine("WK 3–4 Foot-Assisted Planche Push-up 4×2–4 · 3 min", 3),
                    ExtractedLine("WK 5–8 Planche Push-up — Single 5×1 · 3 min", 3),
                    ExtractedLine("BLOCK A — ALTERNATE", 3),
                    ExtractedLine("Weighted Dips VEST 5×8–10 · 90 sec", 3),
                    ExtractedLine("Planche Push-up Negatives 5×2–3 · 2 min", 3),
                    ExtractedLine("4-sec descent, full ROM", 3),
                    ExtractedLine("BLOCK B — ALTERNATE", 3),
                    ExtractedLine("Elevated Pike Push-ups VEST 4×8–12 · 90 sec", 3),
                    ExtractedLine("L-Sit 4×20 sec · 60 sec", 3),
                    ExtractedLine("DAY 2 — PLANCHE PAGE 03", 3)
                )
            ),
            ExtractedPage(
                4, listOf(
                    ExtractedLine("DAY 3 OF 5", 4),
                    ExtractedLine("HSPU + 90° Push-Up", 4, isVisualHeading = true, isBold = true, fontSize = 22f),
                    ExtractedLine("Weighted vertical pressing and the 90° rep roadmap", 4),
                    ExtractedLine("SKILL WORK", 4),
                    ExtractedLine("HSPU — 5 kg Vest VEST 5 × 3–5 · 3 min", 4),
                    ExtractedLine("Negative HSPU 3 × 2–3 · 2 min", 4),
                    ExtractedLine("90° PUSH-UP — CURRENT PHASE", 4),
                    ExtractedLine("WK 1–2 90° Hold at Top 4×3–5 sec · 3 min", 4),
                    ExtractedLine("WK 3–4 90° Push-up — Single 5×1 · 3 min", 4),
                    ExtractedLine("WK 5–8 90° Push-up — Cluster Double 4×2 · 3 min", 4),
                    ExtractedLine("BLOCK A — ALTERNATE", 4),
                    ExtractedLine("Weighted Pull-ups VEST 5×5–7 · 90 sec", 4),
                    ExtractedLine("Hollow Body Hold 5×30 sec · 45 sec", 4),
                    ExtractedLine("BLOCK B — ALTERNATE", 4),
                    ExtractedLine("Weighted Dips VEST 4×10 · 90 sec", 4),
                    ExtractedLine("Toes-to-Bar 4×10–12 · 60 sec", 4),
                    ExtractedLine("Strict, no swing.", 4),
                    ExtractedLine("PROGRESSION", 4),
                    ExtractedLine("At 5–6 clean HSPU: vest goes on now. Reset to 5×3 and rebuild to 5×5 weighted before adding more load.", 4),
                    ExtractedLine("DAY 3 — HSPU + 90° PAGE 04", 4)
                )
            ),
            ExtractedPage(
                5, listOf(
                    ExtractedLine("DAY 4 OF 5", 5),
                    ExtractedLine("Front Lever — Volume", 5, isVisualHeading = true, isBold = true, fontSize = 22f),
                    ExtractedLine("Lower intensity, technique focus, FL Touch continuation", 5),
                    ExtractedLine("SKILL WORK", 5),
                    ExtractedLine("Full Front Lever Hold 6 × 6–8 sec · 2 min", 5),
                    ExtractedLine("Front Lever Raises 4 × 4 · 2 min", 5),
                    ExtractedLine("FL TOUCH — VOLUME (SAME PHASE AS DAY 1)", 5),
                    ExtractedLine("WK 1–2 Tuck FL Hold -> Slow Extension 3×4–5 · 2 min", 5),
                    ExtractedLine("WK 3–4 Floor-Assisted FL Touch — Volume 3×4–5 · 2 min", 5),
                    ExtractedLine("WK 5–6 FL Touch + Slow Lower 4×2–3 · 2 min", 5),
                    ExtractedLine("BLOCK A — ALTERNATE", 5),
                    ExtractedLine("Weighted Australian Rows VEST 5×12 · 90 sec", 5),
                    ExtractedLine("Pike Compressions 5×10–15 · 90 sec", 5),
                    ExtractedLine("BLOCK B — ALTERNATE", 5),
                    ExtractedLine("Weighted FL Rows VEST 4×6 · 2 min", 5),
                    ExtractedLine("L-Sit Hold 4×20 sec · 45 sec", 5),
                    ExtractedLine("DAY 4 — FL VOLUME PAGE 05", 5)
                )
            ),
            ExtractedPage(
                6, listOf(
                    ExtractedLine("DAY 5 OF 5", 6),
                    ExtractedLine("Planche + HSPU + 90° — Integration", 6, isVisualHeading = true, isBold = true, fontSize = 22f),
                    ExtractedLine("Weekly test day: ladder attempts and rep-max checks", 6),
                    ExtractedLine("TEST DAY", 6),
                    ExtractedLine("Attempt to advance one stage on the Planche Hold Ladder if last session's 6×10 sec felt clean. This is also your weekly unbroken-rep check for the Planche Press and 90° Push-up roadmaps.", 6),
                    ExtractedLine("SKILL WORK", 6),
                    ExtractedLine("Full Planche Hold Ladder stage attempt · 3 min", 6),
                    ExtractedLine("Planche Push-up Negatives 4 × 3 · 2 min", 6),
                    ExtractedLine("HSPU — Max Quality VEST 4 × 2–5 · 3 min", 6),
                    ExtractedLine("90° Push-Up Phase-matched rep check · 3 min", 6),
                    ExtractedLine("BLOCK A — ALTERNATE", 6),
                    ExtractedLine("HSPU Volume Sets VEST 5×3 · 2 min", 6),
                    ExtractedLine("Weighted Pull-ups VEST 5×5–7 · 90 sec", 6),
                    ExtractedLine("BLOCK B — ALTERNATE", 6),
                    ExtractedLine("Weighted Dips VEST 4×10 · 90 sec", 6),
                    ExtractedLine("L-Sit 4×20 sec · 60 sec", 6),
                    ExtractedLine("DAY 5 — INTEGRATION PAGE 06", 6)
                )
            ),
            ExtractedPage(
                7, listOf(
                    ExtractedLine("REFERENCE", 7),
                    ExtractedLine("Rest Guide & Program Rules", 7),
                    ExtractedLine("Skill holds (Planche / FL) 6×5–10 sec 3 min", 7),
                    ExtractedLine("REFERENCE — REST & RULES PAGE 07", 7)
                )
            ),
            ExtractedPage(
                8, listOf(
                    ExtractedLine("PROGRESSIVE OVERLOAD ROADMAP", 8),
                    ExtractedLine("Full Planche — Hold Ladder", 8),
                    ExtractedLine("STAGE 1 6 × 10 sec, clean hips level BODYWEIGHT", 8),
                    ExtractedLine("PLANCHE ROADMAP — HOLD LADDER PAGE 08", 8)
                )
            ),
            ExtractedPage(
                9, listOf(
                    ExtractedLine("PROGRESSIVE OVERLOAD ROADMAP", 9),
                    ExtractedLine("Full Planche — The Press", 9),
                    ExtractedLine("Planche Push-up Negatives 5×2–3 · 2 min", 9),
                    ExtractedLine("PLANCHE ROADMAP — PRESS PAGE 09", 9)
                )
            ),
            ExtractedPage(
                10, listOf(
                    ExtractedLine("PROGRESSIVE OVERLOAD ROADMAP", 10),
                    ExtractedLine("90° Push-Up — Rep Roadmap", 10),
                    ExtractedLine("90° Hold at Top 4×3–5 sec · 3 min", 10),
                    ExtractedLine("90° PUSH-UP ROADMAP PAGE 10", 10)
                )
            )
        )

        val result = parser.parsePages(pages, fileName = "5-day-weighted-calisthenics-v7.pdf")
        assertEquals(5, result.days.size)

        // Gün 1 kontrolleri
        val d1 = result.days[0]
        assertTrue(d1.title.contains("Front Lever"))
        assertEquals(9, d1.exercises.size)
        val flHold = d1.exercises[0]
        assertEquals(6, flHold.sets)
        assertEquals(8, flHold.holdSeconds)
        assertEquals(180, flHold.restSeconds)
        assertEquals(WorkoutSection.SKILL, flHold.section)
        assertTrue(flHold.notes?.contains("Build toward") == true)
        assertFalse(d1.exercises.any { it.name.contains("90 se") })

        val pullUps = d1.exercises.first { it.name.contains("Pull-ups") }
        assertEquals(BlockType.SUPERSET, pullUps.blockType)
        assertEquals("A", pullUps.blockGroup)
        assertEquals(90, pullUps.restSeconds)
        assertEquals(ProgressionLevel.WEIGHTED, pullUps.progressionLevel)

        val flRows = d1.exercises.first { it.name.contains("FL Rows") }
        assertEquals("B", flRows.blockGroup)
        assertEquals(120, flRows.restSeconds)
        assertEquals(ExerciseCategory.DYNAMIC_PULL, flRows.category)
        assertTrue(flRows.notes?.contains("5–7.5 kg") == true || flRows.notes?.contains("5-7.5 kg") == true)
        assertEquals(ExerciseCategory.STATIC, flHold.category)
        assertEquals(ExerciseCategory.DYNAMIC_PULL, d1.exercises.first { it.name.contains("Front Lever Raises") }.category)
        assertEquals(ExerciseCategory.DYNAMIC_PULL, d1.exercises.first { it.name.contains("Jump-to-FL Negative") }.category)

        // Gün 2 kontrolleri (5 aşamalı Load Ladder tek harekete birleşmiş olmalı!)
        val d2 = result.days[1]
        assertTrue(d2.title.contains("Planche"))
        assertEquals(8, d2.exercises.size)
        assertEquals(6, d2.exercises[0].sets)
        assertEquals(10, d2.exercises[0].holdSeconds)
        assertTrue(d2.exercises[0].notes?.contains("STAGE 5") == true)
        assertEquals(ExerciseCategory.DYNAMIC_PUSH, d2.exercises.first { it.name.contains("Foot-Assisted Planche Push-up") }.category)
        assertEquals(ExerciseCategory.DYNAMIC_PUSH, d2.exercises.first { it.name.contains("Planche Push-up") && it.name.contains("Single") }.category)
        assertEquals(ExerciseCategory.DYNAMIC_PUSH, d2.exercises.first { it.name.contains("Planche Push-up Negatives") }.category)

        // Gün 3 kontrolleri (90° Push-Up + PROGRESSION kutusundan sızıntı olmamalı)
        val d3 = result.days[2]
        assertTrue(d3.title.contains("HSPU"))
        assertEquals(9, d3.exercises.size)
        assertFalse(d3.exercises.any { it.name.contains("At 5", ignoreCase = true) || it.name.contains("rebuild", ignoreCase = true) })
        val hold90 = d3.exercises.first { it.name.contains("90° Hold") }
        assertEquals(4, hold90.sets)
        assertEquals(5, hold90.holdSeconds)
        assertEquals(180, hold90.restSeconds)
        assertEquals(ExerciseCategory.STATIC, hold90.category)
        assertEquals(Equipment.PARALLETTE, hold90.equipment)
        val ttb = d3.exercises.first { it.name.contains("Toes-to-Bar") }
        assertEquals(ExerciseCategory.CORE, ttb.category)
        assertEquals(Equipment.PULL_UP_BAR, ttb.equipment)

        // Gün 4 kontrolleri
        val d4 = result.days[3]
        assertTrue(d4.title.contains("Volume"))
        assertEquals(9, d4.exercises.size)
        assertEquals(ExerciseCategory.DYNAMIC_PULL, d4.exercises.first { it.name.contains("Front Lever Raises") }.category)
        assertEquals(ExerciseCategory.DYNAMIC_PULL, d4.exercises.first { it.name.contains("Weighted FL Rows") }.category)

        // Gün 5 kontrolleri (TEST DAY kutusundan sızıntı olmamalı, test hareketleri dahil)
        val d5 = result.days[4]
        assertTrue(d5.title.contains("Integration"))
        assertEquals(8, d5.exercises.size)
        assertFalse(d5.exercises.any { it.name.contains("Attempt to advance", ignoreCase = true) })
        assertEquals(180, d5.exercises[0].restSeconds)
        assertEquals(ExerciseCategory.DYNAMIC_PUSH, d5.exercises.first { it.name.contains("Planche Push-up Negatives") }.category)
        assertEquals(180, d5.exercises[3].restSeconds)
    }
}
