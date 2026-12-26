package com.antrenmanim.parser

import com.antrenmanim.parser.model.ExtractedPage
import com.antrenmanim.parser.model.WorkoutSection
import java.util.Locale

/**
 * Antrenman dışı PDF bölümlerini/sayfalarını (giriş, program overview, referans, roadmap,
 * beslenme, teori, içindekiler, reklam/iletişim, koçluk kuralları) tespit eder ve
 * ısınma / skill / ana / soğuma bölümlerini birbirinden ayırır.
 */
object NonWorkoutFilter {

    private val trLocale = Locale.forLanguageTag("tr-TR")

    private val nonWorkoutSectionHeaders = listOf(
        "içindekiler", "icindekiler", "table of contents", "contents",
        "giriş", "giris", "introduction", "önsöz", "onsoz", "preface", "foreword", "hakkımda", "hakkimda", "about me", "about the author",
        "beslenme", "nutrition", "diyet", "diet", "makro", "macros", "kalori", "calories", "su tüketimi", "supplement", "takviye",
        "teori", "theory", "anatomi", "anatomy", "biyomekanik", "biomechanics", "bilimsel temel", "science", "fizyoloji", "physiology", "prensipler", "principles", "uyku ve toparlanma", "recovery theory",
        "iletişim", "iletisim", "contact", "sosyal medya", "social media", "kaynakça", "kaynakca", "references",
        "yasal uyarı", "yasal uyari", "disclaimer", "telif hakkı", "copyright", "reklam", "indirim", "discount", "sss", "faq", "sıkça sorulan",
        // Calisthenics PDF'lerde sık görülen overview / kural / not kutuları
        "program overview", "this week", "what's new", "whats new", "hrv autoregulation", "equipment",
        "reference", "rest guide", "rest & load guide", "program rules", "vest rule", "deload",
        "progressive overload roadmap", "8-week phase roadmap", "key cues", "load rule",
        "ladder rule", "why a ladder", "progression", "run current phase only", "match day", "test day",
        "ilerleme", "kurallar", "ekipmanlar"
    )

    private val tocLineRegex = Regex("^.+\\.{3,}\\s*\\d+\\s*$")
    private val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val urlOrSocialRegex = Regex("(?:https?://|www\\.|@[a-zA-Z0-9_.]{3,}|instagram\\.com|youtube\\.com|tiktok\\.com)", RegexOption.IGNORE_CASE)
    private val priceOrPromoRegex = Regex("(?:€|\\$|£|\\bTL\\b|\\bTRY\\b|indirim\\s*kodu|kupon\\s*kodu|satın\\s*al|buy\\s+now)", RegexOption.IGNORE_CASE)
    private val phoneRegex = Regex("(?:\\+\\d{1,3}[\\s-]?)?\\(?\\d{3}\\)?[\\s-]\\d{3}[\\s-]\\d{2,4}")

    private val warmupHeaderRegex = Regex(
        "^(?:[#*•\\-]+\\s*)?(?:ısınma|isinma|warm[\\s-]*up|hazırlık|hazirlik|aktivasyon|activation|joint\\s+prep|eklem\\s+hazırlığı)(?:\\s*[:\\-–(].*)?$",
        RegexOption.IGNORE_CASE
    )
    private val skillHeaderRegex = Regex(
        "^(?:[#*•\\-]+\\s*)?(?:skill(?:\\s+practice|\\s+work|\\s+training|\\s+bloku)?|beceri(?:\\s+çalışması|\\s+pratiği|\\s+bloku)?|teknik\\s+çalışma|handstand\\s+practice|denge\\s+çalışması)(?:\\s*[:\\-–(].*)?$",
        RegexOption.IGNORE_CASE
    )
    private val mainHeaderRegex = Regex(
        "^(?:[#*•\\-]+\\s*)?(?:ana\\s+antrenman|ana\\s+bölüm|ana\\s+bolum|güç\\s+bölümü|kuvvet\\s+bölümü|main(?:\\s+workout|\\s+work)?|strength(?:\\s+work|\\s+training)?|hypertrophy|hipertrofi|conditioning|kondisyon)(?:\\s*[:\\-–(].*)?$",
        RegexOption.IGNORE_CASE
    )
    private val cooldownHeaderRegex = Regex(
        "^(?:[#*•\\-]+\\s*)?(?:soğuma|soguma|cool[\\s-]*down|esneme|esnetme|stretching|stretch|mobilite|mobility|toparlanma)(?:\\s*[:\\-–(].*)?$",
        RegexOption.IGNORE_CASE
    )

    /**
     * Sayfa tamamen bir genel bakış (overview), referans kılavuzu veya roadmap sayfası mı?
     * Bu sayfalar doğrudan antrenman günlerine sızdırılmamalıdır.
     */
    fun isNonWorkoutPage(page: ExtractedPage): Boolean {
        val topLines = page.lines.take(5).map {
            TextNormalizer.collapseSpaces(it.text).uppercase(Locale.ROOT)
        }
        val footerText = page.lines.takeLast(2).joinToString(" ") { it.text }.uppercase(Locale.ROOT)

        // Açık "DAY 1 OF 5" gibi antrenman günü sayfasıysa asla eleme
        val hasExplicitDay = page.lines.take(4).any { DayHeaderDetector.isDayNumberOnlyHeader(it.text) }
        if (hasExplicitDay) return false

        val isOverviewPage = topLines.any { it.contains("THIS WEEK") || it.contains("PROGRAM OVERVIEW") || it.contains("5-DAY WEIGHTED") } ||
            footerText.contains("PROGRAM OVERVIEW")
        val isReferencePage = topLines.any {
            it == "REFERENCE" || it.startsWith("REST GUIDE") || it.contains("REST & PROGRAM RULES") ||
                it.startsWith("PROGRESSIVE OVERLOAD ROADMAP") || it.contains("8-WEEK PHASE ROADMAP")
        } || footerText.contains("REFERENCE —") || footerText.contains("ROADMAP —") || footerText.contains("ROADMAP PAGE")

        return isOverviewPage || isReferencePage
    }

    fun isNonWorkoutSectionHeader(line: String): Boolean {
        val cleaned = TextNormalizer.collapseSpaces(line)
            .trimStart('#', '*', '-', '•', ' ', '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', '.')
            .trimEnd(':', ' ')
        if (cleaned.isEmpty() || cleaned.length > 72) return false
        if (ExerciseLineParser.hasCoreMetric(line)) return false

        val tr = cleaned.lowercase(trLocale)
        val root = cleaned.lowercase(Locale.ROOT)
        return nonWorkoutSectionHeaders.any { kw ->
            tr == kw || root == kw ||
                tr.startsWith("$kw:") || tr.startsWith("$kw -") || tr.startsWith("$kw —") ||
                root.startsWith("$kw:") || root.startsWith("$kw -") || root.startsWith("$kw —") ||
                (kw == "what's new" && root.startsWith("what's new")) ||
                (kw == "match day" && root.startsWith("match day"))
        }
    }

    fun isPhaseSubHeader(line: String): Boolean {
        val cleaned = TextNormalizer.collapseSpaces(line).uppercase(Locale.ROOT)
        return cleaned.contains("— CURRENT PHASE") ||
            cleaned.contains("— VOLUME (") ||
            cleaned.contains("— LOAD LADDER")
    }

    fun detectWorkoutSectionHeader(line: String): WorkoutSection? {
        val cleaned = TextNormalizer.collapseSpaces(line).trim()
        if (cleaned.isEmpty() || cleaned.length > 72) return null
        if (Regex("\\b\\d+\\s*x\\s*\\d+\\b", RegexOption.IGNORE_CASE).containsMatchIn(cleaned)) return null

        return when {
            warmupHeaderRegex.matches(cleaned) -> WorkoutSection.WARMUP
            skillHeaderRegex.matches(cleaned) -> WorkoutSection.SKILL
            mainHeaderRegex.matches(cleaned) -> WorkoutSection.MAIN
            cooldownHeaderRegex.matches(cleaned) -> WorkoutSection.COOLDOWN
            else -> null
        }
    }

    fun isProseSentence(line: String): Boolean {
        val trimmed = TextNormalizer.collapseSpaces(line)
        if (trimmed.isEmpty()) return false
        // Parantez içi notlar ve "Not: ..." kısmı hariç düz cümle analizi
        val withoutNotes = trimmed
            .substringBefore(" Not:")
            .substringBefore(" not:")
            .replace(Regex("\\([^)]*\\)"), " ")
            .trim()
        val words = withoutNotes.split(Regex("\\s+")).filter { it.any { c -> c.isLetter() } }
        val lower = withoutNotes.lowercase(Locale.ROOT)
        if (Regex("[a-zA-Z]{4,}\\.\\s+[A-Z]").containsMatchIn(withoutNotes)) return true
        if (Regex("^(?:attempt\\s+to|advance\\s+one|at\\s+\\d|reset\\s+to|if\\s+last|this\\s+is\\s+also|hit\\s+\\d+\\+|full\\s+lever:|planche\\s+negatives\\s+stay|volume\\s+day:|run\\s+whatever)", RegexOption.IGNORE_CASE).containsMatchIn(lower)) return true
        return words.size >= 12
    }

    fun isNonWorkoutLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return true
        if (tocLineRegex.matches(trimmed)) return true
        if (emailRegex.containsMatchIn(trimmed)) return true
        if (urlOrSocialRegex.containsMatchIn(trimmed) && !ExerciseLineParser.hasCoreMetric(trimmed)) return true
        if (priceOrPromoRegex.containsMatchIn(trimmed) && !ExerciseLineParser.hasCoreMetric(trimmed)) return true
        if (phoneRegex.containsMatchIn(trimmed) && !ExerciseLineParser.hasCoreMetric(trimmed)) return true
        if (isProseSentence(trimmed)) return true

        val wordCount = trimmed.split(Regex("\\s+")).size
        if (wordCount >= 16 && !ExerciseLineParser.hasCoreMetric(trimmed)) return true
        if (wordCount >= 10 && trimmed.endsWith(".") && !ExerciseLineParser.hasCoreMetric(trimmed) &&
            !trimmed.contains("set", ignoreCase = true) && !trimmed.contains("hold", ignoreCase = true)
        ) return true

        return false
    }

    /** Hareket satırının hemen altında duran kısa koçluk notu mu? (örn. "Build toward...", "5-7.5 kg vest", "1-2 RIR.") */
    fun looksLikeExerciseCue(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.length > 110) return false
        if (trimmed.startsWith("STAGE ", ignoreCase = true)) return false
        if (trimmed.startsWith("WK ", ignoreCase = true)) return false
        if (trimmed.contains("·") || trimmed.contains("•")) return false
        return Regex(
            "^(?:build toward|add\\s+\\d|reset from|4-sec|5-sec|\\d+[-–]\\d+(?:\\.\\d+)?\\s*kg\\s*vest|body rigid|slow,|full extension|max lean|test weighted|performance check|peak effort|strict,|1[-–]2\\s*rir|volume day)",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(trimmed)
    }
}
