package com.antrenmanim.parser

import com.antrenmanim.parser.model.Equipment
import com.antrenmanim.parser.model.ExerciseCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class MinerUOutputParserTest {

    private val parser = MinerUOutputParser()

    @Test
    fun `1 - markdown h1 h2 gun basliklari ve pipe tablo ayrilmali`() {
        val md = """
            # Calisthenics Temel Program

            ## Day 1 — Push & Skill

            | Egzersiz | Set | Tekrar | Dinlenme |
            | --- | --- | --- | --- |
            | HSPU | 4 | 6 | 120sn |
            | Dips | 4 | 10 | 90sn |
            | L-Sit | 3 | 20sn | 60sn |

            ## Day 2 — Pull

            | Egzersiz | Set | Tekrar | Dinlenme |
            | --- | --- | --- | --- |
            | Pull-Up | 5 | 8 | 90sn |
            | FL Hold | 4 | 10sn | 120sn |
        """.trimIndent()

        val result = parser.parseAuto(md, fileName = "program.md")
        assertEquals(2, result.days.size)
        assertEquals(3, result.days[0].exercises.size)
        assertEquals(2, result.days[1].exercises.size)

        val hspu = result.days[0].exercises[0]
        assertEquals("Handstand Push-Up", hspu.canonicalName)
        assertEquals(4, hspu.sets)
        assertEquals(120, hspu.restSeconds)
        assertEquals(ExerciseCategory.DYNAMIC_PUSH, hspu.category)

        val lsit = result.days[0].exercises[2]
        assertEquals(20, lsit.holdSeconds)
        assertEquals(Equipment.PARALLETTE, lsit.equipment)

        val fl = result.days[1].exercises[1]
        assertEquals("Front Lever", fl.canonicalName)
        assertEquals(10, fl.holdSeconds)
    }

    @Test
    fun `2 - markdown icindeki gomulu html tablo hucreleri korunmali`() {
        val md = """
            ## Gün 1 — Front Lever

            <table>
              <tr><td colspan="3">FL TOUCH — CURRENT PHASE</td></tr>
              <tr><td>WK 1–2</td><td>Jump-to-FL Negative</td><td>4×3–4 · 3 min</td></tr>
              <tr><td>WK 3–4</td><td>Floor-Assisted FL Touch</td><td>4×2–4 · 3 min</td></tr>
              <tr><td>WK 5–6</td><td>FL Touch — Low Bar</td><td>5×1–3 · 3 min</td></tr>
            </table>
        """.trimIndent()

        val result = parser.parseMarkdown(md, fileName = "fl.md")
        assertEquals(1, result.days.size)
        assertEquals(3, result.days[0].exercises.size)
        assertEquals(4, result.days[0].exercises[0].sets)
        assertEquals(180, result.days[0].exercises[0].restSeconds)
        assertEquals(5, result.days[0].exercises[2].sets)
    }

    @Test
    fun `3 - mineru 4x docvortex middle json sayfa numarasi ve bbox birlestirme`() {
        val middleJson = """
            {
              "schema": "docvortex.middle",
              "schema_version": "2.1",
              "pages": [
                {
                  "page_idx": 0,
                  "blocks": [
                    {"type": "header", "index": 0, "bbox": [0.06, 0.04, 0.20, 0.06], "content": [{"type": "text", "content": "DAY 1 OF 2"}]},
                    {"type": "doc_title", "index": 1, "bbox": [0.06, 0.07, 0.50, 0.09], "content": [{"type": "text", "content": "Front Lever — Strength"}]},
                    {"type": "paragraph_title", "index": 2, "bbox": [0.06, 0.14, 0.22, 0.16], "content": [{"type": "text", "content": "SKILL WORK"}]},
                    {"type": "text", "index": 3, "bbox": [0.06, 0.18, 0.27, 0.20], "content": [{"type": "text", "content": "Full Front Lever Hold", "styles": ["bold"]}]},
                    {"type": "text", "index": 4, "bbox": [0.78, 0.18, 0.93, 0.20], "content": [{"type": "text", "content": "6 × 6–8 sec · 3 min"}]},
                    {"type": "table", "index": 5, "bbox": [0.06, 0.40, 0.93, 0.55], "content": [
                      {"type": "table_body", "content": "<table><tr><td>Weighted Pull-ups</td><td>5×5-7 · 90 sec</td><td>Weighted FL Rows</td><td>4×5-6 · 2 min</td></tr></table>"}
                    ]},
                    {"type": "page_number", "index": 6, "bbox": [0.87, 0.96, 0.93, 0.97], "content": [{"type": "text", "content": "PAGE 01"}]}
                  ]
                },
                {
                  "page_idx": 1,
                  "blocks": [
                    {"type": "header", "index": 0, "bbox": [0.06, 0.04, 0.20, 0.06], "content": [{"type": "text", "content": "DAY 2 OF 2"}]},
                    {"type": "doc_title", "index": 1, "bbox": [0.06, 0.07, 0.50, 0.09], "content": [{"type": "text", "content": "Planche — Strength"}]},
                    {"type": "text", "index": 2, "bbox": [0.06, 0.18, 0.30, 0.20], "content": [{"type": "text", "content": "Straddle Planche Hold", "styles": ["bold"]}]},
                    {"type": "text", "index": 3, "bbox": [0.78, 0.18, 0.93, 0.20], "content": [{"type": "text", "content": "4 × 10 sec · 2 min"}]}
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = parser.parseAuto(middleJson, fileName = "doc.json")
        assertEquals(2, result.days.size)
        assertEquals(3, result.days[0].exercises.size)
        assertEquals(1, result.days[0].exercises[0].sourcePage)
        assertEquals(6, result.days[0].exercises[0].sets)
        assertEquals(180, result.days[0].exercises[0].restSeconds)
        assertEquals(1, result.days[0].exercises[1].sourcePage)
        assertEquals(1, result.days[0].exercises[2].sourcePage)

        assertEquals(1, result.days[1].exercises.size)
        assertEquals(2, result.days[1].exercises[0].sourcePage)
        assertEquals(10, result.days[1].exercises[0].holdSeconds)
        assertEquals(120, result.days[1].exercises[0].restSeconds)
    }

    @Test
    fun `4 - klasik content_list json dizisi ve sayfa numaralari`() {
        val contentList = """
            [
              {"type": "title", "text": "Day 1 - Core & Pull", "text_level": 1, "page_idx": 2},
              {"type": "table", "table_body": "<table><tr><th>Egzersiz</th><th>Set</th><th>Tekrar</th><th>Dinlenme</th></tr><tr><td>Hanging Leg Raise</td><td>4</td><td>12</td><td>60sn</td></tr><tr><td>Australian Row</td><td>4</td><td>15</td><td>90sn</td></tr></table>", "page_idx": 2}
            ]
        """.trimIndent()

        val result = parser.parseJson(contentList, fileName = "content_list.json")
        assertEquals(1, result.days.size)
        assertEquals(2, result.days[0].exercises.size)
        assertEquals(3, result.days[0].exercises[0].sourcePage)
        assertEquals(ExerciseCategory.CORE, result.days[0].exercises[0].category)
        assertEquals(ExerciseCategory.DYNAMIC_PULL, result.days[0].exercises[1].category)
    }

    @Test
    fun `5 - fastapi parse yanit zarfi middleJson uzerinden ayristirmali`() {
        val envelope = """
            {
              "fileName": "rutin.pdf",
              "tier": "standard",
              "markdown": "## Day 1\nPush-Up 3x12 rest 60s",
              "middleJson": {
                "pdf_info": [
                  {
                    "page_idx": 4,
                    "para_blocks": [
                      {"type": "title", "lines": [{"spans": [{"content": "Day 1 — Push"}]}]},
                      {"type": "text", "lines": [{"spans": [{"content": "Dips 4x10 rest 90s"}]}]}
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val result = parser.parseAuto(envelope, fileName = "rutin.pdf")
        assertEquals(1, result.days.size)
        assertEquals(1, result.days[0].exercises.size)
        assertEquals("Dips", result.days[0].exercises[0].name)
        assertEquals(4, result.days[0].exercises[0].sets)
        assertEquals(5, result.days[0].exercises[0].sourcePage)
    }

    @Test
    fun `6 - gercek mineru cikti dosyasi olcumu`() {
        val jsonFile = File("../cikti/media_1798313185724_74aced28.json")
        assumeTrue("Yerel cikti dosyası yok; ölçüm atlandı.", jsonFile.exists())
        val parsed = parser.parseJson(jsonFile.readText(Charsets.UTF_8), fileName = jsonFile.name)
        val totalEx = parsed.days.sumOf { it.exercises.size }
        println("=== GERCEK MINERU 4.5.6 JSON + MinerUOutputParser SONUCU ===")
        println("Gun sayisi: ${parsed.days.size}, Toplam hareket: $totalEx, Ayristirilamayan: ${parsed.unparsedLines.size}, Filtrelenen: ${parsed.filteredNonWorkoutCount}")
        parsed.days.forEachIndexed { idx, d ->
            println("  [G${idx + 1}] ${d.title} (${d.exercises.size} hareket)")
            d.exercises.forEach { e ->
                println("     - p.${e.sourcePage} ${e.name} | ${e.sets}x${e.holdSeconds?.let { "${it}sn" } ?: e.reps} | rest=${e.restSeconds}s")
            }
        }
        assertTrue("En az 1 gün bulunmalı", parsed.days.isNotEmpty())
    }
}
