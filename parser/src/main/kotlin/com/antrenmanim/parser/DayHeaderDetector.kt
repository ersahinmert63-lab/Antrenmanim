package com.antrenmanim.parser

import java.util.Locale

internal object DayHeaderDetector {

    private val trLocale = Locale.forLanguageTag("tr-TR")

    // "DAY 1 OF 5", "DAY 1", "GÜN 1 / 5", "GÜN 2 - PLANCHE"
    private val explicitDayRegex = Regex(
        "^(?:(?:#|\\*+|•|-)\\s*)?(?:(?:day|g[uü]n)\\s*\\d+(?:\\s*(?:of|/)\\s*\\d+)?|\\d+\\s*\\.\\s*g[uü]n)(?:\\s*[:\\-–|/].*)?$",
        RegexOption.IGNORE_CASE
    )

    private val weekdayKeywords = listOf(
        "pazartesi", "salı", "sali", "çarşamba", "carsamba", "perşembe", "persembe",
        "cuma", "cumartesi", "pazar",
        "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"
    )

    private val splitKeywords = listOf(
        "push day", "pull day", "leg day", "legs day",
        "upper/lower", "upper / lower", "upper body", "lower body",
        "upper a", "upper b", "lower a", "lower b", "push a", "push b", "pull a", "pull b",
        "legs a", "legs b", "full body", "fullbody",
        "üst vücut", "ust vucut", "alt vücut", "alt vucut", "tüm vücut", "tum vucut",
        "itiş", "itis", "çekiş", "cekis", "bacak", "göğüs", "gogus", "sırt", "sirt", "omuz", "kol", "karın", "karin",
        "push", "pull", "legs", "upper", "lower", "core", "chest", "back", "arms", "shoulders",
        "planche day", "front lever day", "handstand day", "skill day", "static day"
    )

    private val forbiddenExerciseMetricRegex = Regex(
        "\\b\\d+\\s*x\\s*(?:\\d+|max|amrap|\\()\\b|\\b\\d+\\s*(?:set|sets|tekrar|reps|sn|sec|saniye|dk|min|dakika|kg|lbs)\\b|\\b(?:rest|dinlenme|tempo|rpe|rir|max\\s+hold|vest|page|sayfa)\\b",
        RegexOption.IGNORE_CASE
    )

    private val weekdayRegex = Regex(
        "^(?:(?:#|\\*+|•|-)\\s*)?(?:${weekdayKeywords.joinToString("|")})(?:\\s*[:\\-–|/(].*)?$",
        RegexOption.IGNORE_CASE
    )

    private val cleanPrefixRegex = Regex("^(?:[#*•\\-]+\\s*)+")
    private val cleanSuffixRegex = Regex("[:\\s]+$")

    /** "DAY 1 OF 5" gibi alt satırda başlığı olan gün ön-etiketi mi? */
    fun isDayNumberOnlyHeader(rawLine: String): Boolean {
        val line = TextNormalizer.collapseSpaces(rawLine)
            .replace(cleanPrefixRegex, "")
            .replace(cleanSuffixRegex, "")
            .trim()
        return Regex("^(?:day|g[uü]n)\\s*\\d+(?:\\s*(?:of|/)\\s*\\d+)?$", RegexOption.IGNORE_CASE).matches(line)
    }

    fun isDayHeader(rawLine: String, isVisualHeading: Boolean = false): Boolean =
        detectDayTitle(rawLine, isVisualHeading) != null

    fun detectDayTitle(rawLine: String, isVisualHeading: Boolean = false): String? {
        val line = TextNormalizer.collapseSpaces(rawLine)
            .replace(cleanPrefixRegex, "")
            .replace(cleanSuffixRegex, "")
            .trim()

        if (line.length < 3 || line.length > 76) return null
        if (TableParser.looksLikeHeaderRow(rawLine)) return null
        if (BlockDetector.isBlockHeader(line)) return null
        if (NonWorkoutFilter.isNonWorkoutSectionHeader(line)) return null
        if (NonWorkoutFilter.detectWorkoutSectionHeader(line) != null) return null
        if (TextNormalizer.isNoiseLine(rawLine)) return null
        // Guardrail: set x tekrar / süre / dinlenme / VEST / PAGE içeren satır gün başlığı değildir
        if (forbiddenExerciseMetricRegex.containsMatchIn(line)) return null

        val lowerTr = line.lowercase(trLocale)
        val lowerRoot = line.lowercase(Locale.ROOT)

        if (explicitDayRegex.matches(line)) return line
        if (weekdayRegex.matches(lowerTr) || weekdayRegex.matches(lowerRoot)) return line

        val exactOrPrefixedSplit = splitKeywords.any { kw ->
            lowerTr == kw ||
                lowerRoot == kw ||
                lowerTr.startsWith("$kw:") ||
                lowerTr.startsWith("$kw -") ||
                lowerTr.startsWith("$kw /") ||
                lowerTr.startsWith("$kw &") ||
                lowerTr.startsWith("$kw (") ||
                lowerRoot.startsWith("$kw:") ||
                lowerRoot.startsWith("$kw -") ||
                lowerRoot.startsWith("$kw /") ||
                lowerRoot.startsWith("$kw &") ||
                lowerRoot.startsWith("$kw (") ||
                (kw.length >= 5 && (lowerTr.contains(" & ") || lowerTr.contains("/")) && lowerTr.startsWith(kw))
        }
        if (exactOrPrefixedSplit) {
            return line
        }

        if (Regex("^[a-zçğıöşüA-ZÇĞİÖŞÜ0-9&/\\-\\s]{3,42}\\s+(?:günü|gunu|antrenmanı|antrenmani|workout|day|session|seansı|seansi)$", RegexOption.IGNORE_CASE).matches(line)) {
            if (!line.contains("hareket", ignoreCase = true) &&
                !line.contains("exercise", ignoreCase = true) &&
                !line.contains("test", ignoreCase = true)
            ) {
                return line
            }
        }

        // Yalnızca açık bölüm/gün kalıpları görsel başlık kuralından geçebilir (asla hareket adları değil!)
        if (isVisualHeading && line.length in 4..48 && !line.endsWith(".")) {
            val strictDayPrefix = Regex("^(?:bölüm|bolum|part|session|rutin|routine|gün|gun|day)\\s*\\d+", RegexOption.IGNORE_CASE)
                .containsMatchIn(lowerTr)
            if (strictDayPrefix) return line
        }

        return null
    }
}
