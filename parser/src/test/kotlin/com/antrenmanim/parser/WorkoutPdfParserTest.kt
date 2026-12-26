package com.antrenmanim.parser

import com.antrenmanim.parser.model.BlockType
import com.antrenmanim.parser.model.ConfidenceLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutPdfParserTest {

    private val parser = WorkoutPdfParser()

    @Test
    fun `1 - duz liste formati ve detayli metrikler`() {
        val text = """
            Hipertrofi Programı
            Gün 1
            Bench Press 4x10 80kg tempo 3-1-1-0 RPE 8 rest 90s (Göğse kadar indir)
            Incline Dumbbell Press 3 x 8-12 24kg dinlenme 2dk Not: Kontrollü negatif
            Plank 3x45sn rest 60s
            Handstand Hold 1:30
        """.trimIndent()

        val result = parser.parse(text, fileName = "hipertrofi.pdf")
        assertEquals("Hipertrofi Programı", result.suggestedName)
        assertEquals(1, result.days.size)

        val ex = result.days[0].exercises
        assertEquals(4, ex.size)

        assertEquals("Bench Press", ex[0].name)
        assertEquals(4, ex[0].sets)
        assertEquals("10", ex[0].reps)
        assertEquals("80kg", ex[0].weight)
        assertEquals("3-1-1-0", ex[0].tempo)
        assertEquals("RPE 8", ex[0].rpe)
        assertEquals(90, ex[0].restSeconds)
        assertEquals("Göğse kadar indir", ex[0].notes)
        assertEquals(ConfidenceLevel.HIGH, ex[0].confidenceLevel)

        assertEquals("Incline Dumbbell Press", ex[1].name)
        assertEquals(3, ex[1].sets)
        assertEquals("8-12", ex[1].reps)
        assertEquals("24kg", ex[1].weight)
        assertEquals(120, ex[1].restSeconds)
        assertEquals("Kontrollü negatif", ex[1].notes)

        assertEquals("Plank", ex[2].name)
        assertEquals(3, ex[2].sets)
        assertEquals(45, ex[2].holdSeconds)
        assertEquals(60, ex[2].restSeconds)

        assertEquals("Handstand Hold", ex[3].name)
        assertEquals(1, ex[3].sets)
        assertEquals(90, ex[3].holdSeconds)
    }

    @Test
    fun `2 - tablo formati turkce ingilizce ve bosluklu`() {
        val text = """
            Gün 1 - Güç
            Egzersiz | Set | Tekrar | Dinlenme | Ağırlık
            ---|---|---|---|---
            Back Squat | 5 | 5 | 3dk | 100kg
            Romanian Deadlift | 4 | 8-10 | 90sn | 80kg

            Day 2 - Upper/Lower
            Exercise | Sets | Reps | Rest | Tempo | RPE
            Overhead Press | 4 | 6-8 | 120s | 3010 | RPE 8.5
            Pull Up | 3 | MAX | 90s | 2110 | RPE 9

            Day 3 - Pull
            Exercise        Sets   Reps    Rest
            Barbell Row     4      10      90s
            Face Pull       3      15      60s
        """.trimIndent()

        val result = parser.parse(text)
        assertEquals(3, result.days.size)

        val d1 = result.days[0].exercises
        assertEquals(2, d1.size)
        assertEquals("Back Squat", d1[0].name)
        assertEquals(5, d1[0].sets)
        assertEquals("5", d1[0].reps)
        assertEquals(180, d1[0].restSeconds)
        assertEquals("100kg", d1[0].weight)

        val d2 = result.days[1].exercises
        assertEquals(2, d2.size)
        assertEquals("Overhead Press", d2[0].name)
        assertEquals(4, d2[0].sets)
        assertEquals("6-8", d2[0].reps)
        assertEquals(120, d2[0].restSeconds)
        assertEquals("3010", d2[0].tempo)
        assertEquals("RPE 8.5", d2[0].rpe)
        assertEquals("MAX", d2[1].reps)

        val d3 = result.days[2].exercises
        assertEquals(2, d3.size)
        assertEquals("Barbell Row", d3[0].name)
        assertEquals(4, d3[0].sets)
        assertEquals("10", d3[0].reps)
        assertEquals(90, d3[0].restSeconds)
    }

    @Test
    fun `3 - turkce program gunleri ve ifadeleri`() {
        val text = """
            Haftalık Kuvvet Planı
            Pazartesi
            Şınav 3 set 12 tekrar Vücut ağırlığı dinlenme 2dk
            L-Sit 4 set 30 saniye ara 90sn

            Çarşamba
            Barfiks 4x8 dinlenme 2 dakika
            Kırık Satır Hareketi
            3x15 60sn dinlenme
        """.trimIndent()

        val result = parser.parse(text)
        assertEquals(2, result.days.size)
        assertEquals("Pazartesi", result.days[0].title)
        assertEquals("Çarşamba", result.days[1].title)

        val pushup = result.days[0].exercises[0]
        assertEquals("Şınav", pushup.name)
        assertEquals(3, pushup.sets)
        assertEquals("12", pushup.reps)
        assertEquals(120, pushup.restSeconds)
        assertNotNull(pushup.weight)

        val lSit = result.days[0].exercises[1]
        assertEquals("L-Sit", lSit.name)
        assertEquals(4, lSit.sets)
        assertEquals(30, lSit.holdSeconds)
        assertEquals(90, lSit.restSeconds)

        val broken = result.days[1].exercises[1]
        assertEquals("Kırık Satır Hareketi", broken.name)
        assertEquals(3, broken.sets)
        assertEquals("15", broken.reps)
        assertEquals(60, broken.restSeconds)
    }

    @Test
    fun `4 - ingilizce split gun basliklari`() {
        val text = """
            Day 1 - Push Day
            Handstand Push-up 4 x 6-8 rest 120s RPE 8.5
            Dips 3 sets of 12 reps +15kg rest 90s

            Pull
            Weighted Pull-up 4x8 +10kg rest 2 min

            Legs
            Pistol Squat 3x10/bacak rest 90s

            Upper/Lower
            Dead Bug 3x45 sec rest 45s
        """.trimIndent()

        val result = parser.parse(text)
        assertEquals(4, result.days.size)
        assertEquals("Day 1 - Push Day", result.days[0].title)
        assertEquals("Pull", result.days[1].title)
        assertEquals("Legs", result.days[2].title)
        assertEquals("Upper/Lower", result.days[3].title)

        assertEquals("Handstand Push-up", result.days[0].exercises[0].name)
        assertEquals("6-8", result.days[0].exercises[0].reps)
        assertEquals(120, result.days[0].exercises[0].restSeconds)
        assertEquals("RPE 8.5", result.days[0].exercises[0].rpe)

        assertEquals("Dead Bug", result.days[3].exercises[0].name)
        assertEquals(45, result.days[3].exercises[0].holdSeconds)
    }

    @Test
    fun `5 - superset circuit emom ve amrap bloklari`() {
        val text = """
            Gün 1 - Kondisyon
            A1. Dumbbell Curl 3x12 rest 0s
            A2. Tricep Extension 3x12 rest 60s

            Superset B:
            Lateral Raise 3x15
            Rear Delt Fly 3x15 rest 60s

            Circuit 3 Tur
            10 Burpee
            15 Air Squat

            EMOM 10 dk
            5 Pull-up
            10 Push-up

            AMRAP 12 min
            8 Kettlebell Swing
            12 Box Jump
        """.trimIndent()

        val result = parser.parse(text)
        assertEquals(1, result.days.size)
        val ex = result.days[0].exercises
        assertEquals(10, ex.size)

        // Inline A1/A2
        assertEquals(BlockType.SUPERSET, ex[0].blockType)
        assertEquals("A", ex[0].blockGroup)
        assertEquals(BlockType.SUPERSET, ex[1].blockType)
        assertEquals("A", ex[1].blockGroup)

        // Superset B header
        assertEquals(BlockType.SUPERSET, ex[2].blockType)
        assertEquals("B", ex[2].blockGroup)
        assertEquals(BlockType.SUPERSET, ex[3].blockType)

        // Circuit 3 Tur
        assertEquals(BlockType.CIRCUIT, ex[4].blockType)
        assertEquals(3, ex[4].sets)
        assertEquals("10", ex[4].reps)
        assertEquals("Burpee", ex[4].name)

        // EMOM 10 dk
        assertEquals(BlockType.EMOM, ex[6].blockType)
        assertEquals(10, ex[6].blockDurationMinutes)
        assertEquals("Pull-up", ex[6].name)

        // AMRAP 12 min
        assertEquals(BlockType.AMRAP, ex[8].blockType)
        assertEquals(12, ex[8].blockDurationMinutes)
        assertEquals("Box Jump", ex[9].name)
    }

    @Test
    fun `6 - guven skoru ayristirilamayanlar ocr duzeltme ve sha256 hash`() {
        val text = """
            Gün 1
            Squat 4xIO rest 9Osn
            Mystery? 3 set
            Isınma: 5 dakika hafif koşu yapın
            Kocun özel hatırlatması burada duracak
            Sayfa 1 / 2
            ====
        """.trimIndent()

        val hash1 = WorkoutPdfParser.sha256Hex("pdf-icerik-1".toByteArray())
        val hash2 = WorkoutPdfParser.sha256Hex("pdf-icerik-2".toByteArray())
        assertEquals(64, hash1.length)
        assertNotEquals(hash1, hash2)

        val result = parser.parse(text, sourceHash = hash1, usedOcr = true)
        assertEquals(hash1, result.sourceHash)
        assertTrue(result.usedOcr)

        val ex = result.days[0].exercises
        assertEquals(2, ex.size)
        // OCR düzeltmesi çalıştı: 4xIO -> 4x10, 9Osn -> 90s
        assertEquals("Squat", ex[0].name)
        assertEquals(4, ex[0].sets)
        assertEquals("10", ex[0].reps)
        assertEquals(90, ex[0].restSeconds)

        // Düşük güvenli satır sarı (LOW) işaretlendi
        assertEquals(ConfidenceLevel.LOW, ex[1].confidenceLevel)
        assertTrue(ex[1].confidence < 0.60f)

        // Tanınamayan satırlar listeye düştü ve sayfa/dekorasyon gürültüsü filtrelendi
        assertTrue(result.unparsedLines.any { it.rawText.contains("Kocun özel hatırlatması") })
        assertTrue(result.unparsedLines.none { it.rawText.contains("Sayfa 1") })
        assertTrue(result.unparsedLines.none { it.rawText.contains("====") })
    }
}
