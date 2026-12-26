package com.antrenmanim.parser

import com.antrenmanim.parser.model.BlockType
import com.antrenmanim.parser.model.CalisthenicsFormat
import com.antrenmanim.parser.model.ConfidenceLevel
import com.antrenmanim.parser.model.Equipment
import com.antrenmanim.parser.model.ExerciseCategory
import com.antrenmanim.parser.model.ExtractedLine
import com.antrenmanim.parser.model.ExtractedPage
import com.antrenmanim.parser.model.ParsedDay
import com.antrenmanim.parser.model.ParsedExercise
import com.antrenmanim.parser.model.ParsedProgram
import com.antrenmanim.parser.model.ProgressionLevel
import com.antrenmanim.parser.model.UnparsedLine
import com.antrenmanim.parser.model.WorkoutSection
import java.security.MessageDigest

class WorkoutPdfParser {

    fun parse(
        rawText: String,
        fileName: String = "",
        sourceHash: String = "",
        usedOcr: Boolean = false
    ): ParsedProgram {
        val lines = rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')
            .map { ExtractedLine(text = it, pageNumber = 1) }
        return parsePages(
            pages = listOf(ExtractedPage(pageNumber = 1, lines = lines)),
            fileName = fileName,
            sourceHash = sourceHash,
            usedOcr = usedOcr
        )
    }

    fun parsePages(
        pages: List<ExtractedPage>,
        fileName: String = "",
        sourceHash: String = "",
        usedOcr: Boolean = false
    ): ParsedProgram {
        val rawStream = mutableListOf<ExtractedLine>()
        var filteredCount = 0

        for (page in pages) {
            // Tam sayfa overview / referans / roadmap sayfalarını doğrudan atla
            if (pages.size > 1 && NonWorkoutFilter.isNonWorkoutPage(page)) {
                filteredCount += page.lines.size
                continue
            }
            for (line in page.lines) {
                val norm = TextNormalizer.normalizeLine(line.text)
                if (norm.isEmpty()) continue
                if (TextNormalizer.isNoiseLine(norm)) {
                    filteredCount++
                    continue
                }
                rawStream.add(line.copy(text = norm, pageNumber = page.pageNumber))
            }
        }

        val preparedLines = joinBrokenExtractedLines(rawStream)

        val days = mutableListOf<MutableDay>()
        val unparsedLines = mutableListOf<UnparsedLine>()

        var currentDay: MutableDay? = null
        var pendingDaySubtitleMerge = false
        var currentBlock = BlockContext()
        var currentSection = WorkoutSection.MAIN
        var inNonWorkoutSection = false
        var inLoadLadder = false
        var loadLadderTitle: String? = null
        val loadLadderStages = mutableListOf<String>()
        var blockAutoCounter = 0
        var activeTableSchema: TableSchema? = null
        var candidateTitle: String? = null

        fun ensureDay(): MutableDay {
            val existing = currentDay
            if (existing != null) return existing
            val created = MutableDay(title = "Gün 1", dayIndex = days.size)
            days.add(created)
            currentDay = created
            return created
        }

        fun flushLoadLadderIfActive(pageNo: Int) {
            if (inLoadLadder && loadLadderStages.isNotEmpty()) {
                val rawName = (loadLadderTitle ?: "Full Planche Hold")
                    .substringBefore("—")
                    .substringBefore("-")
                    .trim()
                val meta = CalisthenicsDictionary.enrich(rawName, loadLadderStages.first(), WorkoutSection.SKILL)
                ensureDay().exercises.add(
                    ParsedExercise(
                        name = rawName,
                        sets = 6,
                        reps = "10 sn (5 aşama)",
                        holdSeconds = 10,
                        restSeconds = 180,
                        notes = "Load Ladder: ${loadLadderStages.joinToString(" | ")}",
                        confidence = 0.90f,
                        confidenceLevel = ConfidenceLevel.HIGH,
                        rawLine = loadLadderStages.joinToString(" / "),
                        category = meta.category,
                        equipment = meta.equipment,
                        progressionLevel = if (meta.progressionLevel != ProgressionLevel.UNSPECIFIED) meta.progressionLevel else ProgressionLevel.FULL,
                        targetMuscleOrSkill = meta.targetMuscleOrSkill,
                        laterality = meta.laterality,
                        section = WorkoutSection.SKILL,
                        trainingFormat = CalisthenicsFormat.STATIC_HOLD,
                        canonicalName = meta.canonicalName,
                        sourcePage = pageNo,
                        sourceQuote = loadLadderStages.firstOrNull()
                    )
                )
            }
            inLoadLadder = false
            loadLadderTitle = null
            loadLadderStages.clear()
        }

        var index = 0
        while (index < preparedLines.size) {
            val extracted = preparedLines[index]
            val line = extracted.text
            val pageNo = extracted.pageNumber

            // Load Ladder aşamalarını tek bir harekette birleştir
            if (line.contains("LOAD LADDER", ignoreCase = true) && !line.startsWith("STAGE", ignoreCase = true)) {
                flushLoadLadderIfActive(pageNo)
                inNonWorkoutSection = false
                inLoadLadder = true
                loadLadderTitle = line
                currentSection = WorkoutSection.SKILL
                ensureDay()
                index++
                continue
            }
            if (inLoadLadder) {
                if (line.startsWith("STAGE ", ignoreCase = true)) {
                    loadLadderStages.add(line)
                    index++
                    continue
                } else {
                    flushLoadLadderIfActive(pageNo)
                }
            }

            // "DAY 1 OF 5" hemen ardından gelen başlığı gün adına birleştir ("Day 1 — Front Lever — Strength")
            if (pendingDaySubtitleMerge && currentDay != null && !ExerciseLineParser.hasCoreMetric(line) &&
                !NonWorkoutFilter.isNonWorkoutSectionHeader(line) &&
                NonWorkoutFilter.detectWorkoutSectionHeader(line) == null &&
                line.length in 3..54 && !line.endsWith(".")
            ) {
                val baseDay = currentDay!!.title.replace(Regex("\\s+OF\\s+\\d+$", RegexOption.IGNORE_CASE), "")
                currentDay = currentDay!!.copy(title = "$baseDay — $line")
                days[days.lastIndex] = currentDay!!
                pendingDaySubtitleMerge = false
                // Bir sonraki satır kısa açıklama alt başlığıysa atla ("Static hold, weighted raises...")
                val nextLine = preparedLines.getOrNull(index + 1)
                if (nextLine != null && nextLine.pageNumber == pageNo &&
                    !ExerciseLineParser.hasCoreMetric(nextLine.text) &&
                    NonWorkoutFilter.detectWorkoutSectionHeader(nextLine.text) == null &&
                    !NonWorkoutFilter.isPhaseSubHeader(nextLine.text) &&
                    !BlockDetector.isBlockHeader(nextLine.text) &&
                    !nextLine.text.contains("LOAD LADDER", ignoreCase = true) &&
                    nextLine.text.length in 6..75
                ) {
                    filteredCount++
                    index += 2
                    continue
                }
                index++
                continue
            }
            pendingDaySubtitleMerge = false

            // 1) Gün başlığı her zaman antrenman dışı bölümü sonlandırır
            val dayTitle = DayHeaderDetector.detectDayTitle(line, extracted.isVisualHeading)
            if (dayTitle != null) {
                inNonWorkoutSection = false
                activeTableSchema = null
                currentBlock = BlockContext()
                currentSection = WorkoutSection.MAIN
                val newDay = MutableDay(title = dayTitle, dayIndex = days.size)
                days.add(newDay)
                currentDay = newDay
                pendingDaySubtitleMerge = DayHeaderDetector.isDayNumberOnlyHeader(line)
                index++
                continue
            }

            // 2) Faz alt başlığı (ör. "FL TOUCH — CURRENT PHASE") antrenman dışı modu kapatır, section = SKILL
            if (NonWorkoutFilter.isPhaseSubHeader(line)) {
                inNonWorkoutSection = false
                currentBlock = BlockContext()
                currentSection = WorkoutSection.SKILL
                ensureDay()
                index++
                continue
            }

            // 3) Blok başlığı (BLOCK A — ALTERNATE / Superset / Circuit / EMOM / AMRAP)
            val detectedBlock = BlockDetector.detectBlockHeader(line, blockAutoCounter)
            if (detectedBlock != null) {
                inNonWorkoutSection = false
                currentSection = WorkoutSection.MAIN
                blockAutoCounter++
                currentBlock = detectedBlock
                activeTableSchema = null
                ensureDay()
                index++
                continue
            }

            // 4) Antrenman bölüm başlığı (Isınma / Skill / Ana / Soğuma)
            val sectionHeader = NonWorkoutFilter.detectWorkoutSectionHeader(line)
            if (sectionHeader != null) {
                inNonWorkoutSection = false
                activeTableSchema = null
                currentBlock = BlockContext()
                currentSection = sectionHeader
                ensureDay()
                index++
                continue
            }

            // 5) Antrenman dışı bölüm başlığı (Referans, Kurallar, Progression, Ladder Rule...)
            if (NonWorkoutFilter.isNonWorkoutSectionHeader(line)) {
                inNonWorkoutSection = true
                activeTableSchema = null
                filteredCount++
                index++
                continue
            }

            // 6) Tablo başlık satırı
            val detectedHeader = TableParser.detectHeader(line)
            if (detectedHeader != null) {
                inNonWorkoutSection = false
                activeTableSchema = detectedHeader
                index++
                continue
            }

            // Antrenman dışı bölüm içindeysek satırları ele (yalnızca gerçek set x tekrar/hold satırı bölümü sonlandırabilir)
            if (inNonWorkoutSection) {
                val hasExplicitSetXMetric = Regex("\\b\\d{1,2}\\s*[xX]\\s*(?:\\d{1,3}|max|amrap|\\()\\b", RegexOption.IGNORE_CASE)
                    .containsMatchIn(line)
                if (!hasExplicitSetXMetric || NonWorkoutFilter.isProseSentence(line) || line.length > 72) {
                    filteredCount++
                    index++
                    continue
                } else {
                    inNonWorkoutSection = false
                }
            }

            // Aktif hareketin hemen altındaki kısa koçluk ipucunu nota ekle ("Build toward 10 sec...", "5-7.5 kg vest"...)
            val lastExList = currentDay?.exercises
            if (!lastExList.isNullOrEmpty() && NonWorkoutFilter.looksLikeExerciseCue(line)) {
                val prev = lastExList.last()
                val mergedNotes = listOfNotNull(prev.notes, line.trim()).joinToString(" | ")
                lastExList[lastExList.lastIndex] = prev.copy(notes = mergedNotes)
                index++
                continue
            }

            // Satır düzeyinde teori/reklam/iletişim elemesi (tablo satırları hariç)
            if (activeTableSchema == null && NonWorkoutFilter.isNonWorkoutLine(line)) {
                filteredCount++
                index++
                continue
            }

            // 7) Tablo ayırıcı satırları atla
            if (activeTableSchema != null && TableParser.isSeparatorRow(line)) {
                index++
                continue
            }

            // 8) Aktif tablo satırı
            if (activeTableSchema != null) {
                val rowExercise = TableParser.parseRow(
                    rawLine = line,
                    schema = activeTableSchema,
                    blockContext = currentBlock,
                    section = currentSection,
                    sourcePage = pageNo
                )
                if (rowExercise != null) {
                    ensureDay().exercises.add(rowExercise)
                    index++
                    continue
                } else {
                    activeTableSchema = null
                }
            }

            // 9) Normal egzersiz satırı
            val parsedExercise = ExerciseLineParser.parse(
                rawLine = line,
                blockContext = currentBlock,
                section = currentSection,
                sourcePage = pageNo
            )
            if (parsedExercise != null) {
                if (BlockDetector.extractInlineSuperset(line) != null && currentBlock.type == BlockType.NORMAL) {
                    currentBlock = BlockContext(type = BlockType.NORMAL)
                }
                ensureDay().exercises.add(parsedExercise)
                index++
                continue
            }

            // 10) Program adı adayı
            if (currentDay == null && candidateTitle == null && line.length in 3..64 && !line.contains("?")) {
                candidateTitle = line.trimStart('#', '*', ' ', '-').trim()
                index++
                continue
            }

            unparsedLines.add(
                UnparsedLine(
                    lineNumber = index + 1,
                    rawText = line,
                    suggestedDayIndex = (currentDay?.dayIndex ?: 0).coerceAtLeast(0),
                    sourcePage = pageNo
                )
            )
            index++
        }

        flushLoadLadderIfActive(preparedLines.lastOrNull()?.pageNumber ?: 1)

        val nonEmptyDays = days.filter { it.exercises.isNotEmpty() }
        val finalDays = if (nonEmptyDays.isNotEmpty()) {
            nonEmptyDays.mapIndexed { idx, d ->
                ParsedDay(title = d.title, dayIndex = idx, exercises = d.exercises.toList())
            }
        } else {
            days.mapIndexed { idx, d ->
                ParsedDay(title = d.title, dayIndex = idx, exercises = d.exercises.toList())
            }
        }

        return ParsedProgram(
            suggestedName = deriveProgramName(fileName, candidateTitle),
            days = finalDays,
            unparsedLines = unparsedLines,
            sourceHash = sourceHash,
            usedOcr = usedOcr,
            filteredNonWorkoutCount = filteredCount
        )
    }

    private fun joinBrokenExtractedLines(lines: List<ExtractedLine>): List<ExtractedLine> {
        val output = mutableListOf<ExtractedLine>()
        var i = 0
        while (i < lines.size) {
            val current = lines[i]
            val next = lines.getOrNull(i + 1)
            val startsWithMetric = next != null && Regex(
                "^(?:\\d+\\s*[xX]\\s*(?:\\d+|max|amrap|\\()|\\d+\\s*(?:set|sets)\\b|\\d+\\s*(?:sn|s|sec|saniye|dk|min|dakika)\\b|(?:rest|dinlenme|ara|tempo|rpe|max\\s+hold|%\\s*\\d+)\\b)",
                RegexOption.IGNORE_CASE
            ).containsMatchIn(next.text.trim())

            if (
                next != null &&
                next.pageNumber == current.pageNumber &&
                !TextNormalizer.isTableLike(current.text) &&
                !TextNormalizer.isTableLike(next.text) &&
                !DayHeaderDetector.isDayHeader(current.text, current.isVisualHeading) &&
                !BlockDetector.isBlockHeader(current.text) &&
                !NonWorkoutFilter.isNonWorkoutSectionHeader(current.text) &&
                NonWorkoutFilter.detectWorkoutSectionHeader(current.text) == null &&
                !ExerciseLineParser.hasCoreMetric(current.text) &&
                startsWithMetric &&
                current.text.length in 3..55 &&
                !current.text.endsWith(":") &&
                !current.text.contains("?")
            ) {
                output.add(current.copy(text = "${current.text.trim()} - ${next.text.trim()}"))
                i += 2
            } else {
                output.add(current)
                i++
            }
        }
        return output
    }

    private fun deriveProgramName(fileName: String, candidateTitle: String?): String {
        val cleanedFile = fileName
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
        return when {
            !candidateTitle.isNullOrBlank() && candidateTitle.length >= 4 -> candidateTitle
            cleanedFile.isNotBlank() -> cleanedFile
            else -> "Yeni Antrenman Programı"
        }
    }

    private data class MutableDay(
        val title: String,
        val dayIndex: Int,
        val exercises: MutableList<ParsedExercise> = mutableListOf()
    )

    companion object {
        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return buildString(digest.size * 2) {
                for (b in digest) {
                    append(String.format("%02x", b))
                }
            }
        }
    }
}
