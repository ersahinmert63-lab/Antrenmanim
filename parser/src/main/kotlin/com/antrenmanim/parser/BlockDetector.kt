package com.antrenmanim.parser

import com.antrenmanim.parser.model.BlockType

internal data class BlockContext(
    val type: BlockType = BlockType.NORMAL,
    val group: String? = null,
    val durationMinutes: Int? = null,
    val defaultRounds: Int? = null
)

internal object BlockDetector {

    private val blockHeaderRegex = Regex(
        "^block\\s+([A-Z0-9]{1,2})(?:\\s*[:\\-–]\\s*(?:alternate|alternating|superset|süperset|pair|eşli)?)?\\s*$",
        RegexOption.IGNORE_CASE
    )
    private val supersetHeaderRegex = Regex(
        "^(?:superset|s[uü]perset|super\\s*set|ss)\\s*([A-Z0-9]{1,3})?(?:\\s*[:\\-–]|\\s*\\(.*\\))?\\s*(.*)$",
        RegexOption.IGNORE_CASE
    )
    private val circuitHeaderRegex = Regex(
        "^(?:circuit|devre(?:\\s+antrenmanı)?)\\s*([A-Z0-9]{1,2})?(?:\\s*[:\\-–(]?\\s*(\\d+)\\s*(?:tur|rounds?|x|set)\\)?)?.*$",
        RegexOption.IGNORE_CASE
    )
    private val emomHeaderRegex = Regex(
        "^emom\\s*(?:[:\\-–]?\\s*(\\d+)\\s*(?:dk|min|dakika|m|minutes?)?)?.*$",
        RegexOption.IGNORE_CASE
    )
    private val amrapHeaderRegex = Regex(
        "^amrap\\s*(?:[:\\-–]?\\s*(\\d+)\\s*(?:dk|min|dakika|m|minutes?)?)?.*$",
        RegexOption.IGNORE_CASE
    )
    private val inlineSupersetLabelRegex = Regex(
        "^([A-E])([1-9])\\s*[.):\\-]?\\s+(.+)$"
    )
    private val inlineRoundsRegex = Regex("(\\d+)\\s*(?:tur|rounds?|x|set)", RegexOption.IGNORE_CASE)
    private val inlineMinutesRegex = Regex("(\\d+)\\s*(?:dk|min|dakika|minutes?)", RegexOption.IGNORE_CASE)

    fun isBlockHeader(rawLine: String): Boolean = detectBlockHeader(rawLine, 0) != null

    /**
     * Satır bir blok başlığıysa (örn. "Superset A:", "Circuit 3 Tur", "EMOM 10 dk", "AMRAP 12 min")
     * yeni [BlockContext] döner. Eğer aynı satırda hareket bilgisi yoksa yalnızca blok durumu güncellenir.
     */
    fun detectBlockHeader(rawLine: String, autoGroupCounter: Int): BlockContext? {
        val line = TextNormalizer.collapseSpaces(rawLine)
            .trimStart('#', '*', '-', '•', ' ')
            .trim()
        if (line.isEmpty() || line.length > 80) return null

        // Egzersiz satırının içinde "3xAMRAP" geçiyorsa blok başlığı değildir!
        if (Regex("\\d+\\s*x\\s*(?:amrap|emom)", RegexOption.IGNORE_CASE).containsMatchIn(line)) {
            return null
        }

        emomHeaderRegex.matchEntire(line)?.let { m ->
            if (line.startsWith("emom", ignoreCase = true)) {
                val mins = m.groupValues[1].toIntOrNull()
                    ?: inlineMinutesRegex.find(line)?.groupValues?.get(1)?.toIntOrNull()
                return BlockContext(
                    type = BlockType.EMOM,
                    group = "EMOM-${autoGroupCounter + 1}",
                    durationMinutes = mins
                )
            }
        }

        amrapHeaderRegex.matchEntire(line)?.let { m ->
            if (line.startsWith("amrap", ignoreCase = true)) {
                val mins = m.groupValues[1].toIntOrNull()
                    ?: inlineMinutesRegex.find(line)?.groupValues?.get(1)?.toIntOrNull()
                return BlockContext(
                    type = BlockType.AMRAP,
                    group = "AMRAP-${autoGroupCounter + 1}",
                    durationMinutes = mins
                )
            }
        }

        circuitHeaderRegex.matchEntire(line)?.let { m ->
            if (line.startsWith("circuit", ignoreCase = true) || line.startsWith("devre", ignoreCase = true)) {
                val label = m.groupValues[1].takeIf { it.isNotBlank() && it.length == 1 && it[0].isLetter() }
                    ?: "C${autoGroupCounter + 1}"
                val rounds = m.groupValues[2].toIntOrNull()
                    ?: inlineRoundsRegex.find(line)?.groupValues?.get(1)?.toIntOrNull()
                return BlockContext(
                    type = BlockType.CIRCUIT,
                    group = label.uppercase(),
                    defaultRounds = rounds
                )
            }
        }

        blockHeaderRegex.matchEntire(line)?.let { m ->
            val label = m.groupValues[1].uppercase()
            return BlockContext(
                type = BlockType.SUPERSET,
                group = label
            )
        }

        supersetHeaderRegex.matchEntire(line)?.let { m ->
            if (
                line.startsWith("superset", ignoreCase = true) ||
                line.startsWith("süperset", ignoreCase = true) ||
                line.startsWith("super set", ignoreCase = true) ||
                Regex("^ss\\s*[A-Z0-9:]", RegexOption.IGNORE_CASE).containsMatchIn(line)
            ) {
                val label = m.groupValues[1].takeIf { it.isNotBlank() }?.uppercase()
                    ?: ('A' + (autoGroupCounter % 26)).toString()
                val trailing = m.groupValues[2].trim()
                // Satır sonu açıklama set x tekrar içermiyorsa saf blok başlığıdır
                if (trailing.isEmpty() || !ExerciseLineParser.hasCoreMetric(trailing)) {
                    return BlockContext(
                        type = BlockType.SUPERSET,
                        group = label
                    )
                }
            }
        }

        return null
    }

    /**
     * "A1. Bench Press 4x8" veya "B2 - Cable Fly 3x15" gibi satır içi superset etiketini ayırır.
     */
    fun extractInlineSuperset(line: String): Triple<String, String, String>? {
        val m = inlineSupersetLabelRegex.matchEntire(line.trim()) ?: return null
        val groupLetter = m.groupValues[1].uppercase()
        val label = "$groupLetter${m.groupValues[2]}"
        val remainder = m.groupValues[3].trim()
        return Triple(groupLetter, label, remainder)
    }
}
