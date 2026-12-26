package com.antrenmanim.parser

import com.antrenmanim.parser.model.BlockType
import com.antrenmanim.parser.model.CalisthenicsFormat
import com.antrenmanim.parser.model.ParsedExercise
import com.antrenmanim.parser.model.ProgressionLevel
import com.antrenmanim.parser.model.WorkoutSection
import com.antrenmanim.parser.model.confidenceLevelFor

internal object ExerciseLineParser {

    private val leadingBulletRegex = Regex("^(?:\\d{1,2}\\s*[.)]\\s+|[-•*▪◦+]\\s+)+")
    private val weekPrefixRegex = Regex("^WK\\s*(\\d+(?:\\s*[-–]\\s*\\d+)?)\\s+", RegexOption.IGNORE_CASE)
    private val middleDotRestRegex = Regex(
        "[·•]\\s*(\\d{1,2}:\\d{2}|\\d+(?:[.,]\\d+)?\\s*(?:sn|sec|secs|second|seconds|saniye|dk|min|mins|minute|minutes|dakika|s|m))\\s*$",
        RegexOption.IGNORE_CASE
    )
    private val vestTokenRegex = Regex("\\bVEST\\b", RegexOption.IGNORE_CASE)
    private val testAttemptRegex = Regex(
        "\\b(ladder\\s+stage\\s+attempt|phase[\\s-]*matched\\s+rep\\s+check)\\b",
        RegexOption.IGNORE_CASE
    )

    private val labeledNoteRegex = Regex("(?:\\b(?:not|notes|note|açıklama)\\s*[:\\-]\\s*)(.+)$", RegexOption.IGNORE_CASE)
    private val parenContentRegex = Regex("\\(([^)]{2,})\\)")

    private val tempoRegex = Regex(
        "(?:\\b(?:tempo|t)\\s*[:\\-]?\\s*)(\\d\\s*-?\\s*\\d\\s*-?\\s*\\d\\s*-?\\s*\\d|\\d{4})\\b|\\b(\\d-\\d-\\d-\\d)\\b",
        RegexOption.IGNORE_CASE
    )
    private val rpeRegex = Regex(
        "\\b(RPE\\s*\\d{1,2}(?:[.,]\\d)?|RIR\\s*\\d{1,2})\\b|@\\s*(\\d{1,2}(?:[.,]\\d)?)",
        RegexOption.IGNORE_CASE
    )
    private val restPrefixRegex = Regex(
        "\\b(?:rest|dinlenme|din|ara|mola|r)\\s*[:\\-]?\\s*(\\d{1,2}:\\d{2}|\\d+(?:[.,]\\d+)?\\s*(?:sn|sec|secs|second|seconds|saniye|dk|min|mins|minute|minutes|dakika|s|m))\\b",
        RegexOption.IGNORE_CASE
    )
    private val restSuffixRegex = Regex(
        "\\b(\\d{1,3}\\s*(?:sn|sec|saniye|dk|min|dakika))\\s*(?:dinlenme|ara|rest)\\b",
        RegexOption.IGNORE_CASE
    )
    private val weightRegex = Regex(
        "([+]?\\d+(?:[.,]\\d+)?\\s*(?:kg|lbs|lb)|v[uü]cut\\s+a[gğ][iı]rl[iı][gğ][iı]|\\b(?:bodyweight|body\\s+weight|bw)\\b)",
        RegexOption.IGNORE_CASE
    )

    // Calisthenics özel format regex'leri
    private val clusterSetRegex = Regex(
        "\\b(\\d{1,2})\\s*x\\s*\\(([\\d+\\s]{3,})\\)",
        RegexOption.IGNORE_CASE
    )
    private val percentMaxRegex = Regex(
        "(?:\\b(\\d{1,2})\\s*x\\s*)?(%\\s*\\d{2,3}|\\d{2,3}\\s*%)\\s*(?:max(?:imum)?|maks)?(?:\\s*hold)?",
        RegexOption.IGNORE_CASE
    )
    private val setsMaxHoldRegex = Regex(
        "(?:\\b(\\d{1,2})\\s*(?:x|set|sets)\\s*)?\\b(max\\s+hold|maks\\s+tutuş|max\\s+tutuş|tükenişe\\s+kadar\\s+tut)\\b",
        RegexOption.IGNORE_CASE
    )
    private val greaseTheGrooveRegex = Regex(
        "\\b(?:gtg|grease\\s+the\\s+groove)\\b",
        RegexOption.IGNORE_CASE
    )
    private val negativeRegex = Regex(
        "\\b(?:negatif|negative|negatives|eccentric|eksantrik)\\b",
        RegexOption.IGNORE_CASE
    )
    private val isoPauseRegex = Regex(
        "(?:[iİı]zometrik(?:\\s+bekleme)?|isometric(?:\\s+pause|\\s+hold)?|pause\\s+rep|beklemeli)",
        RegexOption.IGNORE_CASE
    )

    // Standart + aralık hold ("6 × 6–8 sec", "4x8-12 sec", "4x3-5 sec")
    private val setXHoldRangeRegex = Regex(
        "\\b(\\d{1,2})\\s*x\\s*(\\d{1,3})\\s*-\\s*(\\d{1,3})\\s*(?:sn|sec|secs|second|seconds|saniye|dk|min|mins|dakika|s|m)\\b",
        RegexOption.IGNORE_CASE
    )
    private val setXHoldRegex = Regex(
        "\\b(\\d{1,2})\\s*x\\s*(\\d{1,2}:\\d{2}|\\d{1,3}\\s*(?:sn|sec|secs|second|seconds|saniye|dk|min|mins|dakika|s|m))\\b",
        RegexOption.IGNORE_CASE
    )
    private val setXRepRegex = Regex(
        "\\b(\\d{1,2})\\s*x\\s*(\\d{1,3}(?:\\s*-\\s*\\d{1,3})?(?:\\s*/\\s*[a-zçğıöşü]+)?|max|amrap|tükeniş|tukenis|fail(?:ure)?)(?:\\s*(?:tekrar|reps?))?\\b",
        RegexOption.IGNORE_CASE
    )
    private val setWordsHoldRegex = Regex(
        "\\b(\\d{1,2})\\s*(?:set|sets)(?:\\s*(?:x|of|-)\\s*|\\s+)(\\d{1,2}:\\d{2}|\\d{1,3}\\s*(?:sn|sec|secs|saniye|dk|min|dakika|s))\\b",
        RegexOption.IGNORE_CASE
    )
    private val setWordsRepRegex = Regex(
        "\\b(\\d{1,2})\\s*(?:set|sets)(?:\\s*(?:x|of|-)\\s*|\\s+)(\\d{1,3}(?:\\s*-\\s*\\d{1,3})?|max|amrap)\\s*(?:tekrar|reps?|rep)?\\b",
        RegexOption.IGNORE_CASE
    )
    private val standaloneHoldRegex = Regex(
        "\\b(\\d{1,2}:\\d{2}|\\d{1,3}\\s*(?:sn|sec|secs|second|seconds|saniye|dk|min|mins|dakika))\\b",
        RegexOption.IGNORE_CASE
    )
    private val standaloneRepsOnlyRegex = Regex(
        "\\b(\\d{1,3}(?:\\s*-\\s*\\d{1,3})?)\\s*(?:tekrar|reps?|rep)\\b",
        RegexOption.IGNORE_CASE
    )
    private val standaloneSetsOnlyRegex = Regex(
        "\\b(\\d{1,2})\\s*(?:set|sets)\\b",
        RegexOption.IGNORE_CASE
    )

    private val durationUnitRegex = Regex(
        "^(\\d{1,2}):(\\d{2})$|^(\\d+(?:[.,]\\d+)?)\\s*(sn|sec|secs|second|seconds|saniye|dk|min|mins|minute|minutes|dakika|s|m)$",
        RegexOption.IGNORE_CASE
    )

    private val nonExercisePrefixRegex = Regex(
        "^(?:ısınma|isinma|soğuma|soguma|warm[\\s-]*up|cool[\\s-]*down|ipucu|tip|öneri|oneri|uyarı|uyari|açıklama|aciklama|not|note|giriş|beslenme|teori|hrv|continued)\\s*[:\\-]",
        RegexOption.IGNORE_CASE
    )

    fun hasCoreMetric(rawLine: String): Boolean {
        val (line, _) = TextNormalizer.fixOcrMetrics(rawLine)
        return clusterSetRegex.containsMatchIn(line) ||
            percentMaxRegex.containsMatchIn(line) ||
            setsMaxHoldRegex.containsMatchIn(line) ||
            setXHoldRangeRegex.containsMatchIn(line) ||
            setXHoldRegex.containsMatchIn(line) ||
            setXRepRegex.containsMatchIn(line) ||
            setWordsHoldRegex.containsMatchIn(line) ||
            setWordsRepRegex.containsMatchIn(line) ||
            standaloneHoldRegex.containsMatchIn(line) ||
            standaloneRepsOnlyRegex.containsMatchIn(line) ||
            testAttemptRegex.containsMatchIn(line)
    }

    fun parse(
        rawLine: String,
        blockContext: BlockContext,
        section: WorkoutSection = WorkoutSection.MAIN,
        sourcePage: Int? = null
    ): ParsedExercise? {
        val normalized = TextNormalizer.collapseSpaces(rawLine)
        if (normalized.length < 3) return null
        if (TextNormalizer.isNoiseLine(normalized)) return null
        if (NonWorkoutFilter.isNonWorkoutLine(normalized)) return null
        if (nonExercisePrefixRegex.containsMatchIn(normalized)) return null

        val (ocrCleaned, ocrAdjusted) = TextNormalizer.fixOcrMetrics(normalized)
        var working = ocrCleaned.replace(leadingBulletRegex, "").trim()

        val noteParts = mutableListOf<String>()
        var detectedFormat: CalisthenicsFormat? = null
        var hasVest = false

        // 0) Orta nokta dinlenme ("· 3 min", "· 90 sec", "· 60 sec") — önce çıkar ki hold ile karışmasın!
        var restSeconds: Int? = null
        middleDotRestRegex.find(working)?.let { m ->
            restSeconds = parseDurationSeconds(m.groupValues[1])
            working = working.removeRange(m.range).trim()
        }

        // 0b) "WK 1-2 ..." faz ön eki
        weekPrefixRegex.find(working)?.let { m ->
            val wk = m.groupValues[1].replace(" ", "")
            noteParts.add("WK $wk")
            working = working.removeRange(m.range).trim()
        }

        // 0c) "VEST" etiketi
        if (vestTokenRegex.containsMatchIn(working)) {
            hasVest = true
            noteParts.add("Weighted Vest")
            working = vestTokenRegex.replace(working, " ").trim()
        }

        var blockType = blockContext.type
        var blockGroup = blockContext.group
        BlockDetector.extractInlineSuperset(working)?.let { (groupLetter, _, remainder) ->
            blockGroup = groupLetter
            if (blockType == BlockType.NORMAL) blockType = BlockType.SUPERSET
            working = remainder
        }

        if (greaseTheGrooveRegex.containsMatchIn(working)) {
            detectedFormat = CalisthenicsFormat.GREASE_THE_GROOVE
            working = greaseTheGrooveRegex.replace(working, " ").trim()
        }
        if (negativeRegex.containsMatchIn(working)) {
            if (detectedFormat == null) detectedFormat = CalisthenicsFormat.NEGATIVE
        }
        if (isoPauseRegex.containsMatchIn(working)) {
            if (detectedFormat == null) detectedFormat = CalisthenicsFormat.ISOMETRIC_PAUSE
        }

        // 1) "Not: ..." / "Note: ..."
        labeledNoteRegex.find(working)?.let { m ->
            val noteText = m.groupValues[1].trim()
            if (noteText.isNotEmpty()) noteParts.add(noteText)
            working = working.removeRange(m.range).trim()
        }

        // 2) Parantez içi içerik
        val parenMatches = parenContentRegex.findAll(working).toList()
        for (m in parenMatches.asReversed()) {
            val inside = m.groupValues[1].trim()
            val isClusterPattern = Regex("^\\d+(?:\\s*\\+\\s*\\d+)+$").matches(inside)
            if (isClusterPattern) continue
            val isMetricOnly = restPrefixRegex.containsMatchIn(inside) ||
                restSuffixRegex.containsMatchIn(inside) ||
                tempoRegex.containsMatchIn(inside) ||
                rpeRegex.containsMatchIn(inside) ||
                weightRegex.matches(inside) ||
                percentMaxRegex.containsMatchIn(inside) ||
                setsMaxHoldRegex.containsMatchIn(inside)
            if (!isMetricOnly && inside.length >= 2) {
                noteParts.add(0, inside)
                working = working.removeRange(m.range).trim()
            } else {
                working = working.replaceRange(m.range, " $inside ")
            }
        }

        // 3) Rest / Dinlenme (eğer orta noktadan gelmediyse)
        if (restSeconds == null) {
            val restMatch = restPrefixRegex.find(working) ?: restSuffixRegex.find(working)
            restMatch?.let { m ->
                restSeconds = parseDurationSeconds(m.groupValues[1])
                working = working.removeRange(m.range)
            }
        }

        // 4) Tempo
        var tempo: String? = null
        tempoRegex.find(working)?.let { m ->
            val token = m.groupValues[1].ifBlank { m.groupValues[2] }
            tempo = token.replace(" ", "")
            working = working.removeRange(m.range)
        }

        // 5) RPE / RIR
        var rpe: String? = null
        rpeRegex.find(working)?.let { m ->
            val token = if (m.groupValues[1].isNotBlank()) {
                m.groupValues[1].uppercase().replace(",", ".")
            } else {
                "RPE ${m.groupValues[2].replace(",", ".")}"
            }
            rpe = token
            working = working.removeRange(m.range)
        }

        // 6) Ağırlık
        var weight: String? = null
        weightRegex.find(working)?.let { m ->
            weight = m.groupValues[1].trim().replace(",", ".")
            working = working.removeRange(m.range)
        }

        // 7) Set x Reps / Hold / Calisthenics formatları
        var sets: Int? = null
        var reps: String? = null
        var holdSeconds: Int? = null
        var matchedMetric = false

        when {
            testAttemptRegex.containsMatchIn(working) -> {
                val m = testAttemptRegex.find(working)!!
                sets = 1
                reps = m.groupValues[1].trim()
                detectedFormat = CalisthenicsFormat.SKILL_PRACTICE
                working = working.removeRange(m.range)
                matchedMetric = true
            }
            clusterSetRegex.containsMatchIn(working) -> {
                val m = clusterSetRegex.find(working)!!
                sets = m.groupValues[1].toIntOrNull()
                reps = m.groupValues[2].replace(" ", "")
                detectedFormat = CalisthenicsFormat.CLUSTER_SET
                working = working.removeRange(m.range)
                matchedMetric = true
            }
            setsMaxHoldRegex.containsMatchIn(working) -> {
                val m = setsMaxHoldRegex.find(working)!!
                sets = m.groupValues[1].toIntOrNull()
                reps = "MAX HOLD"
                detectedFormat = CalisthenicsFormat.MAX_HOLD
                working = working.removeRange(m.range)
                matchedMetric = true
            }
            percentMaxRegex.containsMatchIn(working) -> {
                val m = percentMaxRegex.find(working)!!
                sets = m.groupValues[1].toIntOrNull()
                val pct = m.groupValues[2].replace(" ", "")
                val normalizedPct = if (pct.startsWith("%")) pct else "%${pct.removeSuffix("%")}"
                reps = "$normalizedPct max"
                detectedFormat = CalisthenicsFormat.PERCENT_MAX
                working = working.removeRange(m.range)
                matchedMetric = true
            }
            setXHoldRangeRegex.containsMatchIn(working) -> {
                val m = setXHoldRangeRegex.find(working)!!
                sets = m.groupValues[1].toIntOrNull()
                val low = m.groupValues[2].toIntOrNull() ?: 0
                val high = m.groupValues[3].toIntOrNull() ?: low
                val isMin = m.value.contains("dk", ignoreCase = true) || m.value.contains("min", ignoreCase = true)
                holdSeconds = if (isMin) high * 60 else high
                reps = if (isMin) "$low-$high dk" else "$low-$high sn"
                if (detectedFormat == null) detectedFormat = CalisthenicsFormat.STATIC_HOLD
                working = working.removeRange(m.range)
                matchedMetric = true
            }
            setXHoldRegex.containsMatchIn(working) -> {
                val m = setXHoldRegex.find(working)!!
                sets = m.groupValues[1].toIntOrNull()
                holdSeconds = parseDurationSeconds(m.groupValues[2])
                if (detectedFormat == null) detectedFormat = CalisthenicsFormat.STATIC_HOLD
                working = working.removeRange(m.range)
                matchedMetric = true
            }
            setWordsHoldRegex.containsMatchIn(working) -> {
                val m = setWordsHoldRegex.find(working)!!
                sets = m.groupValues[1].toIntOrNull()
                holdSeconds = parseDurationSeconds(m.groupValues[2])
                if (detectedFormat == null) detectedFormat = CalisthenicsFormat.STATIC_HOLD
                working = working.removeRange(m.range)
                matchedMetric = true
            }
            setXRepRegex.containsMatchIn(working) -> {
                val m = setXRepRegex.find(working)!!
                sets = m.groupValues[1].toIntOrNull()
                reps = m.groupValues[2].replace(" ", "").uppercase()
                    .let { if (it.contains("TÜKEN") || it.contains("TUKEN")) "MAX" else it }
                working = working.removeRange(m.range)
                matchedMetric = true
            }
            setWordsRepRegex.containsMatchIn(working) -> {
                val m = setWordsRepRegex.find(working)!!
                sets = m.groupValues[1].toIntOrNull()
                reps = m.groupValues[2].replace(" ", "").uppercase()
                working = working.removeRange(m.range)
                matchedMetric = true
            }
            standaloneHoldRegex.containsMatchIn(working) -> {
                val m = standaloneHoldRegex.find(working)!!
                holdSeconds = parseDurationSeconds(m.groupValues[1])
                if (detectedFormat == null) {
                    detectedFormat = if (section == WorkoutSection.SKILL) {
                        CalisthenicsFormat.SKILL_PRACTICE
                    } else {
                        CalisthenicsFormat.STATIC_HOLD
                    }
                }
                working = working.removeRange(m.range)
                matchedMetric = true
                standaloneSetsOnlyRegex.find(working)?.let { sm ->
                    sets = sm.groupValues[1].toIntOrNull()
                    working = working.removeRange(sm.range)
                }
            }
            standaloneRepsOnlyRegex.containsMatchIn(working) -> {
                val m = standaloneRepsOnlyRegex.find(working)!!
                reps = m.groupValues[1].replace(" ", "")
                working = working.removeRange(m.range)
                matchedMetric = true
                standaloneSetsOnlyRegex.find(working)?.let { sm ->
                    sets = sm.groupValues[1].toIntOrNull()
                    working = working.removeRange(sm.range)
                }
            }
            standaloneSetsOnlyRegex.containsMatchIn(working) -> {
                val m = standaloneSetsOnlyRegex.find(working)!!
                sets = m.groupValues[1].toIntOrNull()
                working = working.removeRange(m.range)
                matchedMetric = true
            }
        }

        if (!matchedMetric && (blockType == BlockType.EMOM || blockType == BlockType.AMRAP || blockType == BlockType.CIRCUIT)) {
            val leadCountRegex = Regex("^(\\d{1,3})\\s+([A-Za-zÇĞİÖŞÜçğıöşü].{2,})$")
            leadCountRegex.matchEntire(working.trim())?.let { m ->
                reps = m.groupValues[1]
                sets = blockContext.defaultRounds ?: 1
                working = m.groupValues[2]
                matchedMetric = true
            }
        }

        if (!matchedMetric) return null

        val cleanedName = working
            .replace("·", " ")
            .replace("•", " ")
            .replace(Regex("[,;|]+"), " ")
            .replace(Regex("\\s+-\\s*$"), "")
            .replace(Regex("^\\s*[-:]+\\s*"), "")
            .replace(Regex("[:\\-\\s]+$"), "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
            .trimStart('-', ':', '•', '*', '·', ' ')
            .trimEnd('-', ':', '•', '*', '·', ',', ';', ' ')
            .trim()

        if (cleanedName.length < 2 || cleanedName.all { it.isDigit() || !it.isLetter() }) return null
        if (sets == null && reps == null && holdSeconds != null && cleanedName.split(" ").size > 4) return null

        val finalSets = (sets ?: blockContext.defaultRounds ?: 1).coerceAtLeast(1)

        var confidence = when {
            sets != null && (reps != null || holdSeconds != null) -> 0.86f
            holdSeconds != null -> 0.72f
            reps != null -> 0.66f
            else -> 0.45f
        }
        if (restSeconds != null) confidence += 0.05f
        if (weight != null || hasVest) confidence += 0.04f
        if (tempo != null) confidence += 0.03f
        if (rpe != null) confidence += 0.03f
        if (noteParts.isNotEmpty()) confidence += 0.02f

        if (cleanedName.contains("?")) confidence -= 0.30f
        if (cleanedName.length <= 3) confidence -= 0.18f
        if (rawLine.contains("???") || rawLine.contains("belirsiz", ignoreCase = true)) confidence -= 0.25f
        if (ocrAdjusted) confidence -= 0.08f
        confidence = confidence.coerceIn(0.15f, 1.0f)

        val meta = CalisthenicsDictionary.enrich(cleanedName, rawLine, section)
        val effectiveProgression = if (meta.progressionLevel == ProgressionLevel.UNSPECIFIED && hasVest) {
            ProgressionLevel.WEIGHTED
        } else {
            meta.progressionLevel
        }
        val effectiveFormat = detectedFormat ?: when {
            section == WorkoutSection.SKILL -> CalisthenicsFormat.SKILL_PRACTICE
            holdSeconds != null && holdSeconds > 0 -> CalisthenicsFormat.STATIC_HOLD
            else -> CalisthenicsFormat.STANDARD
        }

        val finalNotes = noteParts.distinct().joinToString(" | ").takeIf { it.isNotBlank() }

        return ParsedExercise(
            name = cleanedName.replace("?", "").trim().ifEmpty { cleanedName },
            sets = finalSets,
            reps = reps,
            holdSeconds = holdSeconds,
            restSeconds = restSeconds,
            tempo = tempo,
            rpe = rpe,
            weight = weight,
            notes = finalNotes,
            blockType = blockType,
            blockGroup = blockGroup,
            blockDurationMinutes = blockContext.durationMinutes,
            confidence = confidence,
            confidenceLevel = confidenceLevelFor(confidence),
            rawLine = rawLine,
            category = meta.category,
            equipment = meta.equipment,
            progressionLevel = effectiveProgression,
            targetMuscleOrSkill = meta.targetMuscleOrSkill,
            laterality = meta.laterality,
            section = section,
            trainingFormat = effectiveFormat,
            canonicalName = meta.canonicalName,
            sourcePage = sourcePage,
            sourceQuote = rawLine.trim().take(180)
        )
    }

    fun parseDurationSeconds(token: String): Int? {
        val cleaned = token.trim().replace(",", ".")
        val m = durationUnitRegex.matchEntire(cleaned) ?: return null
        if (m.groupValues[1].isNotBlank()) {
            val mins = m.groupValues[1].toIntOrNull() ?: return null
            val secs = m.groupValues[2].toIntOrNull() ?: return null
            return mins * 60 + secs
        }
        val value = m.groupValues[3].toDoubleOrNull() ?: return null
        val unit = m.groupValues[4].lowercase()
        return when {
            unit.startsWith("d") || unit == "min" || unit == "mins" || unit.startsWith("minute") || unit == "m" ->
                (value * 60).toInt()
            else -> value.toInt()
        }.takeIf { it > 0 }
    }
}
