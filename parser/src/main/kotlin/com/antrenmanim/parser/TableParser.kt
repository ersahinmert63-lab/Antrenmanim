package com.antrenmanim.parser

import com.antrenmanim.parser.model.BlockType
import com.antrenmanim.parser.model.CalisthenicsFormat
import com.antrenmanim.parser.model.Equipment
import com.antrenmanim.parser.model.ParsedExercise
import com.antrenmanim.parser.model.WorkoutSection
import com.antrenmanim.parser.model.confidenceLevelFor
import java.util.Locale

internal enum class TableColumn {
    EXERCISE,
    EQUIPMENT,
    SETS,
    REPS,
    HOLD,
    REST,
    WEIGHT,
    TEMPO,
    RPE,
    NOTES,
    UNKNOWN
}

internal enum class TableDelimiter {
    PIPE,
    TAB,
    MULTI_SPACE
}

internal data class TableSchema(
    val columns: List<TableColumn>,
    val delimiter: TableDelimiter
)

internal object TableParser {

    private val trLocale = Locale("tr", "TR")
    private val multiSpaceSplitRegex = Regex("\\s{2,}")

    fun looksLikeHeaderRow(rawLine: String): Boolean = detectHeader(rawLine) != null

    fun detectHeader(rawLine: String): TableSchema? {
        val line = rawLine.trim()
        if (line.isEmpty()) return null

        val (delimiter, rawCells) = when {
            line.contains('|') -> TableDelimiter.PIPE to splitPipe(line)
            line.contains('\t') -> TableDelimiter.TAB to line.split('\t').map { it.trim() }
            multiSpaceSplitRegex.containsMatchIn(line) -> TableDelimiter.MULTI_SPACE to line.split(multiSpaceSplitRegex).map { it.trim() }
            else -> return null
        }

        if (rawCells.size < 2) return null

        val mapped = rawCells.map { classifyHeader(it) }
        val recognizedCount = mapped.count { it != TableColumn.UNKNOWN }
        val hasExerciseCol = mapped.contains(TableColumn.EXERCISE)
        val hasMetricCol = mapped.any {
            it == TableColumn.SETS || it == TableColumn.REPS || it == TableColumn.HOLD || it == TableColumn.REST
        }

        return if (recognizedCount >= 2 && hasExerciseCol && hasMetricCol) {
            TableSchema(mapped, delimiter)
        } else {
            null
        }
    }

    fun isSeparatorRow(rawLine: String): Boolean {
        val stripped = rawLine.replace("|", "").replace("-", "").replace("=", "").replace(":", "").replace("+", "").trim()
        return stripped.isEmpty()
    }

    fun parseRow(
        rawLine: String,
        schema: TableSchema,
        blockContext: BlockContext,
        section: WorkoutSection = WorkoutSection.MAIN,
        sourcePage: Int? = null
    ): ParsedExercise? {
        val line = rawLine.trim()
        if (line.isEmpty() || isSeparatorRow(line)) return null

        val cells = when (schema.delimiter) {
            TableDelimiter.PIPE -> splitPipe(line)
            TableDelimiter.TAB -> line.split('\t').map { it.trim() }
            TableDelimiter.MULTI_SPACE -> line.split(multiSpaceSplitRegex).map { it.trim() }
        }

        if (cells.size < 2) return null
        if (DayHeaderDetector.isDayHeader(line) || BlockDetector.isBlockHeader(line)) return null

        var name = ""
        var equipmentCell: String? = null
        var sets: Int? = null
        var reps: String? = null
        var holdSeconds: Int? = null
        var restSeconds: Int? = null
        var weight: String? = null
        var tempo: String? = null
        var rpe: String? = null
        var notes: String? = null
        var ocrAdjusted = false

        for (i in schema.columns.indices) {
            val rawCell = cells.getOrNull(i)?.trim().orEmpty()
            if (rawCell.isEmpty() || rawCell == "-" || rawCell == "—") continue
            val (cell, fixed) = TextNormalizer.fixOcrMetrics(rawCell)
            if (fixed) ocrAdjusted = true

            when (schema.columns[i]) {
                TableColumn.EXERCISE -> name = cell
                TableColumn.EQUIPMENT -> equipmentCell = cell
                TableColumn.SETS -> {
                    val m = Regex("(\\d{1,2})").find(cell)
                    sets = m?.groupValues?.get(1)?.toIntOrNull()
                }
                TableColumn.REPS -> {
                    val hold = ExerciseLineParser.parseDurationSeconds(cell)
                    if (hold != null && !Regex("^\\d+(?:\\s*-\\s*\\d+)?$").matches(cell)) {
                        holdSeconds = hold
                    } else if (Regex("(\\d+)\\s*x\\s*([\\d\\-]+)", RegexOption.IGNORE_CASE).containsMatchIn(cell)) {
                        val sxr = Regex("(\\d+)\\s*x\\s*([\\d\\-]+)", RegexOption.IGNORE_CASE).find(cell)!!
                        if (sets == null) sets = sxr.groupValues[1].toIntOrNull()
                        reps = sxr.groupValues[2]
                    } else {
                        reps = cell
                    }
                }
                TableColumn.HOLD -> holdSeconds = ExerciseLineParser.parseDurationSeconds(cell)
                TableColumn.REST -> {
                    restSeconds = ExerciseLineParser.parseDurationSeconds(cell)
                        ?: Regex("^(\\d{1,3})$").find(cell)?.groupValues?.get(1)?.toIntOrNull()
                }
                TableColumn.WEIGHT -> weight = cell
                TableColumn.TEMPO -> tempo = cell
                TableColumn.RPE -> rpe = cell
                TableColumn.NOTES -> notes = cell
                TableColumn.UNKNOWN -> {}
            }
        }

        val cleanedInline = BlockDetector.extractInlineSuperset(name)
        var effectiveBlockType = blockContext.type
        var effectiveGroup = blockContext.group
        if (cleanedInline != null) {
            effectiveGroup = cleanedInline.first
            effectiveBlockType = if (blockContext.type == BlockType.NORMAL) BlockType.SUPERSET else blockContext.type
            name = cleanedInline.third
        }

        name = name.trimStart('-', '•', '*', ' ').trim()
        if (name.length < 2) return null

        val finalSets = sets ?: blockContext.defaultRounds ?: 1
        var confidence = 0.72f
        if (sets != null) confidence += 0.14f
        if (reps != null || holdSeconds != null) confidence += 0.08f
        if (restSeconds != null) confidence += 0.04f
        if (weight != null || tempo != null || rpe != null || notes != null || equipmentCell != null) confidence += 0.02f
        if (name.length < 4 || (reps == null && holdSeconds == null)) confidence -= 0.25f
        if (ocrAdjusted) confidence -= 0.08f
        confidence = confidence.coerceIn(0.20f, 1.0f)

        val enrichHint = if (equipmentCell != null) "$rawLine $equipmentCell" else rawLine
        val meta = CalisthenicsDictionary.enrich(name, enrichHint, section)
        val explicitEquipment = equipmentCell?.let { parseEquipmentText(it) } ?: meta.equipment

        val format = when {
            reps?.contains("max hold", ignoreCase = true) == true -> CalisthenicsFormat.MAX_HOLD
            holdSeconds != null && holdSeconds > 0 -> CalisthenicsFormat.STATIC_HOLD
            section == WorkoutSection.SKILL -> CalisthenicsFormat.SKILL_PRACTICE
            else -> CalisthenicsFormat.STANDARD
        }

        return ParsedExercise(
            name = name,
            sets = finalSets,
            reps = reps,
            holdSeconds = holdSeconds,
            restSeconds = restSeconds,
            tempo = tempo,
            rpe = rpe,
            weight = weight,
            notes = notes,
            blockType = effectiveBlockType,
            blockGroup = effectiveGroup,
            blockDurationMinutes = blockContext.durationMinutes,
            confidence = confidence,
            confidenceLevel = confidenceLevelFor(confidence),
            rawLine = rawLine,
            category = meta.category,
            equipment = explicitEquipment,
            progressionLevel = meta.progressionLevel,
            targetMuscleOrSkill = meta.targetMuscleOrSkill,
            laterality = meta.laterality,
            section = section,
            trainingFormat = format,
            canonicalName = meta.canonicalName,
            sourcePage = sourcePage,
            sourceQuote = rawLine.trim().take(180)
        )
    }

    private fun parseEquipmentText(text: String): Equipment? {
        val l = text.lowercase(trLocale)
        return when {
            l.contains("paral") -> Equipment.PARALLETTE
            l.contains("ring") || l.contains("halka") -> Equipment.RINGS
            l.contains("dip") -> Equipment.DIP_BARS
            l.contains("bar") -> Equipment.PULL_UP_BAR
            l.contains("duvar") || l.contains("wall") -> Equipment.WALL
            l.contains("bant") || l.contains("band") -> Equipment.RESISTANCE_BAND
            l.contains("zemin") || l.contains("floor") || l.contains("yer") -> Equipment.FLOOR
            else -> null
        }
    }

    private fun splitPipe(line: String): List<String> =
        line.trim().trim('|').split('|').map { it.trim() }

    private fun classifyHeader(cell: String): TableColumn {
        val c = cell.lowercase(trLocale).replace(".", "").trim()
        val r = cell.lowercase(Locale.ROOT).replace(".", "").trim()
        return when {
            c in listOf("egzersiz", "hareket", "hareket adı", "egzersiz adı", "egzersizler") ||
                r in listOf("exercise", "exercises", "movement", "name", "lift", "workout") -> TableColumn.EXERCISE
            c in listOf("ekipman", "alet", "malzeme") || r in listOf("equipment", "gear", "apparatus") -> TableColumn.EQUIPMENT
            c in listOf("set", "setler", "seri") || r in listOf("set", "sets", "rounds") -> TableColumn.SETS
            c in listOf("tekrar", "tekrarlar", "tek") ||
                r in listOf("rep", "reps", "repetition", "repetitions", "reps/time", "tekrar/süre", "tekrar / süre", "reps/hold", "tekrar/hold") ||
                c.contains("tekrar") -> TableColumn.REPS
            c in listOf("süre", "sure", "tutuş", "tutus", "hold", "time", "duration") -> TableColumn.HOLD
            c in listOf("dinlenme", "din", "ara", "mola") || r in listOf("rest", "recovery", "pause") -> TableColumn.REST
            c in listOf("ağırlık", "agirlik", "yük", "yuk", "kg", "kilo") ||
                r in listOf("weight", "load", "kg", "lbs") -> TableColumn.WEIGHT
            c == "tempo" || r == "tempo" -> TableColumn.TEMPO
            c in listOf("rpe", "rir", "yoğunluk", "yogunluk") || r in listOf("rpe", "rir", "intensity") -> TableColumn.RPE
            c in listOf("not", "notlar", "açıklama", "aciklama", "ipucu") ||
                r in listOf("note", "notes", "cue", "cues", "comment", "comments") -> TableColumn.NOTES
            else -> TableColumn.UNKNOWN
        }
    }
}
