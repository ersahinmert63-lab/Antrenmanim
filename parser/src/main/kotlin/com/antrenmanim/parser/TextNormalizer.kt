package com.antrenmanim.parser

internal object TextNormalizer {

    private val zeroWidthRegex = Regex("[\\u200B-\\u200D\\uFEFF]")
    private val decorativeLineRegex = Regex("^[\\s=\\-_*~─━═•·.]{3,}$")
    private val pageNumberRegex = Regex(
        "^(?:sayfa|page|sf\\.?|p\\.?)\\s*0?\\d+(?:\\s*(?:/|of|-)\\s*\\d+)?$|^[-–—]?\\s*\\d+\\s*[-–—]?$|^\\d+\\s*/\\s*\\d+$|^.+\\b(?:page|sayfa)\\s*0?\\d{1,3}$",
        RegexOption.IGNORE_CASE
    )
    private val footerNoiseRegex = Regex(
        "^(?:hazırlayan|notlar|www\\.|http://|https://|copyright|©|tüm hakları).*$",
        RegexOption.IGNORE_CASE
    )
    private val multipleSpacesRegex = Regex(" {2,}")

    // OCR düzeltme: yalnızca set x tekrar veya süre belirteçleri içindeki O/I/l/S harf karışıklıkları
    private val ocrSetRepRegex = Regex(
        "\\b([0-9IlO]{1,2})\\s*([xX])\\s*([0-9IlO]{1,3}(?:\\s*-\\s*[0-9IlO]{1,3})?(?:\\s*(?:sn|s|sec|dk|min))?)\\b"
    )
    private val ocrRestRegex = Regex(
        "\\b(rest|dinlenme|ara)\\s*[:\\-]?\\s*([0-9IlOS]{1,3})\\s*(sn|s|sec|saniye|dk|min|dakika)\\b",
        RegexOption.IGNORE_CASE
    )
    private val ocrUnitNumberRegex = Regex(
        "\\b([0-9IlO]{1,3})\\s*(set|sets|tekrar|reps|rep|sn|sec|saniye|dk|min|dakika|kg|lbs)\\b",
        RegexOption.IGNORE_CASE
    )

    private val startsWithMetricRegex = Regex(
        "^(?:\\d+\\s*[xX]\\s*(?:\\d+|max|amrap)|\\d+\\s*(?:set|sets)\\b|\\d+\\s*(?:sn|s|sec|saniye|dk|min|dakika)\\b|(?:rest|dinlenme|ara|tempo|rpe)\\b)",
        RegexOption.IGNORE_CASE
    )

    fun normalizeLine(raw: String): String {
        var line = raw
            .replace(zeroWidthRegex, "")
            .replace('\u00A0', ' ')
            .replace('×', 'x')
            .replace('✕', 'x')
            .replace('✖', 'x')
            .replace('＊', '*')
            .replace('–', '-')
            .replace('—', '-')
            .replace('−', '-')
            .replace('’', '\'')
            .replace('‘', '\'')
            .replace('“', '"')
            .replace('”', '"')
            .replace('｜', '|')
            .trim()

        if (line.isEmpty()) return ""
        // Tab veya çoklu boşluk tablo yapısını bozmamak için doğrudan replaceAll(' ') yapma
        return line
    }

    fun fixOcrMetrics(line: String): Pair<String, Boolean> {
        var fixed = false
        var result = ocrSetRepRegex.replace(line) { m ->
            val left = fixOcrDigits(m.groupValues[1])
            val sep = m.groupValues[2].lowercase()
            val right = fixOcrDigits(m.groupValues[3])
            val replaced = "${left}${sep}${right}"
            if (replaced != m.value) fixed = true
            replaced
        }
        result = ocrRestRegex.replace(result) { m ->
            val prefix = m.groupValues[1]
            val num = fixOcrDigits(m.groupValues[2])
            val unit = m.groupValues[3]
            val replaced = "$prefix $num$unit"
            if (num != m.groupValues[2]) fixed = true
            replaced
        }
        result = ocrUnitNumberRegex.replace(result) { m ->
            val rawNum = m.groupValues[1]
            // "I set" veya tek başına "O" gibi Türkçe/İngilizce zamir olabilecekleri yalnızca rakamla karışmışsa düzelt
            val shouldFix = rawNum.any { it.isDigit() } || (rawNum.length >= 2 && rawNum.all { it in "IlO" })
            if (shouldFix) {
                val fixedNum = fixOcrDigits(rawNum)
                if (fixedNum != rawNum) {
                    fixed = true
                    "$fixedNum ${m.groupValues[2]}"
                } else {
                    m.value
                }
            } else {
                m.value
            }
        }
        return result to fixed
    }

    private fun fixOcrDigits(token: String): String {
        val sb = StringBuilder(token.length)
        for (ch in token) {
            when (ch) {
                'I', 'l' -> sb.append('1')
                'O', 'o' -> sb.append('0')
                'S' -> sb.append('5')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun isNoiseLine(line: String): Boolean {
        if (line.isBlank()) return true
        if (decorativeLineRegex.matches(line)) return true
        if (pageNumberRegex.matches(line.trim())) return true
        if (footerNoiseRegex.matches(line.trim())) return true
        return false
    }

    fun collapseSpaces(line: String): String =
        multipleSpacesRegex.replace(line.replace('\t', ' '), " ").trim()

    fun joinBrokenLines(lines: List<String>): List<String> {
        val output = mutableListOf<String>()
        var i = 0
        while (i < lines.size) {
            val current = lines[i]
            val next = lines.getOrNull(i + 1)
            if (
                next != null &&
                !isTableLike(current) &&
                !isTableLike(next) &&
                !DayHeaderDetector.isDayHeader(current) &&
                !BlockDetector.isBlockHeader(current) &&
                !ExerciseLineParser.hasCoreMetric(current) &&
                startsWithMetricRegex.containsMatchIn(next.trim()) &&
                current.length in 3..55 &&
                !current.endsWith(":") &&
                !current.contains("?")
            ) {
                output.add("${current.trim()} - ${next.trim()}")
                i += 2
            } else {
                output.add(current)
                i++
            }
        }
        return output
    }

    fun isTableLike(line: String): Boolean =
        line.contains('|') || line.contains('\t') || multipleSpacesRegex.containsMatchIn(line)
}
