package com.antrenmanim.parser

import com.antrenmanim.parser.model.Equipment
import com.antrenmanim.parser.model.ExerciseCategory
import com.antrenmanim.parser.model.Laterality
import com.antrenmanim.parser.model.ProgressionLevel
import com.antrenmanim.parser.model.WorkoutSection
import java.util.Locale

data class CalisthenicsMeta(
    val canonicalName: String?,
    val category: ExerciseCategory,
    val equipment: Equipment,
    val progressionLevel: ProgressionLevel,
    val targetMuscleOrSkill: String?,
    val laterality: Laterality
)

/**
 * Calisthenics hareket sözlüğü ve kısaltma çözümleyici (Türkçe / İngilizce).
 */
object CalisthenicsDictionary {

    private data class DictEntry(
        val aliases: List<String>,
        val canonicalName: String,
        val category: ExerciseCategory,
        val defaultEquipment: Equipment,
        val target: String,
        val forceUnilateral: Boolean = false
    )

    private val trLocale = Locale("tr", "TR")

    private val entries: List<DictEntry> = listOf(
        // Statik hareketler
        DictEntry(listOf("planche lean", "pl lean"), "Planche Lean", ExerciseCategory.STATIC, Equipment.FLOOR, "Planche / Ön Omuz"),
        DictEntry(listOf("planche", "pl "), "Planche", ExerciseCategory.STATIC, Equipment.PARALLETTE, "Planche / Omuz & Core"),
        DictEntry(listOf("front lever", "ön kaldıraç", "on kaldirac", "fl hold", "fl "), "Front Lever", ExerciseCategory.STATIC, Equipment.PULL_UP_BAR, "Front Lever / Sırt & Core"),
        DictEntry(listOf("back lever", "arka kaldıraç", "arka kaldirac", "bl hold", "bl "), "Back Lever", ExerciseCategory.STATIC, Equipment.RINGS, "Back Lever / Omuz & Biceps"),
        DictEntry(listOf("one arm handstand", "oahs", "tek kol amut"), "One Arm Handstand", ExerciseCategory.STATIC, Equipment.FLOOR, "Handstand / Denge", forceUnilateral = true),
        DictEntry(listOf("handstand hold", "handstand balance", "handstand", "amut duruşu", "amut durusu", "amut", "hs hold", "hs "), "Handstand", ExerciseCategory.STATIC, Equipment.WALL, "Handstand / Omuz"),
        DictEntry(listOf("human flag", "insan bayrağı", "insan bayragi", "hf "), "Human Flag", ExerciseCategory.STATIC, Equipment.PULL_UP_BAR, "Human Flag / Oblik & Omuz"),
        DictEntry(listOf("l-sit", "l sit", "lsit"), "L-Sit", ExerciseCategory.STATIC, Equipment.PARALLETTE, "Core & Kalça Fleksörü"),
        DictEntry(listOf("v-sit", "v sit", "vsit"), "V-Sit", ExerciseCategory.STATIC, Equipment.PARALLETTE, "Core & Kompresyon"),
        DictEntry(listOf("manna"), "Manna", ExerciseCategory.STATIC, Equipment.FLOOR, "Manna / Triceps & Core"),
        DictEntry(listOf("crow pose", "frog stand", "kurbağa duruşu"), "Frog Stand", ExerciseCategory.STATIC, Equipment.FLOOR, "El Dengesi / Omuz"),
        DictEntry(listOf("dead hang", "bar hang", "asılı kalma", "asili kalma"), "Dead Hang", ExerciseCategory.STATIC, Equipment.PULL_UP_BAR, "Kavrama & Omuz"),
        DictEntry(listOf("german hang"), "German Hang", ExerciseCategory.MOBILITY, Equipment.RINGS, "Omuz Ekstansiyonu"),
        DictEntry(listOf("ring support", "rto support", "support hold"), "Ring Support Hold", ExerciseCategory.STATIC, Equipment.RINGS, "Omuz Stabilitesi & Triceps"),
        DictEntry(listOf("hollow body", "hollow hold", "hollow"), "Hollow Body Hold", ExerciseCategory.CORE, Equipment.FLOOR, "Core & Gövde Kontrolü"),
        DictEntry(listOf("arch hold", "superman hold"), "Arch Hold", ExerciseCategory.CORE, Equipment.FLOOR, "Bel & Sırt Zinciri"),
        DictEntry(listOf("side plank", "yan plank"), "Side Plank", ExerciseCategory.CORE, Equipment.FLOOR, "Oblik & Core", forceUnilateral = true),
        DictEntry(listOf("plank"), "Plank", ExerciseCategory.CORE, Equipment.FLOOR, "Core"),

        // Dinamik itiş
        DictEntry(listOf("90° hold at top", "90° hold", "90 degree hold"), "90° Hold", ExerciseCategory.STATIC, Equipment.PARALLETTE, "90° Push-Up / Statik Kontrol"),
        DictEntry(listOf("90° push-up", "90° push up", "90 degree push-up", "90 push-up"), "90° Push-Up", ExerciseCategory.DYNAMIC_PUSH, Equipment.PARALLETTE, "90° Push-Up / Omuz & Triceps"),
        DictEntry(listOf("handstand push-up", "handstand push up", "handstand pushup", "hspu", "hespu", "amut şınavı", "amut sinavi"), "Handstand Push-Up", ExerciseCategory.DYNAMIC_PUSH, Equipment.WALL, "Omuz & Triceps"),
        DictEntry(listOf("pseudo planche push-up", "pseudo planche push up", "pseudo planche", "pppu"), "Pseudo Planche Push-Up", ExerciseCategory.DYNAMIC_PUSH, Equipment.FLOOR, "Ön Omuz & Planche"),
        DictEntry(listOf("planche push-up", "planche push up"), "Planche Push-Up", ExerciseCategory.DYNAMIC_PUSH, Equipment.PARALLETTE, "Planche / Omuz & Göğüs"),
        DictEntry(listOf("pike push-up", "pike push up", "pike pushup", "pike şınav", "pike sinav"), "Pike Push-Up", ExerciseCategory.DYNAMIC_PUSH, Equipment.FLOOR, "Omuz & Triceps"),
        DictEntry(listOf("ring dip", "halka dips"), "Ring Dip", ExerciseCategory.DYNAMIC_PUSH, Equipment.RINGS, "Göğüs & Triceps"),
        DictEntry(listOf("korean dip"), "Korean Dip", ExerciseCategory.DYNAMIC_PUSH, Equipment.DIP_BARS, "Omuz & Göğüs"),
        DictEntry(listOf("dip", "dips", "paralel bar dips"), "Dips", ExerciseCategory.DYNAMIC_PUSH, Equipment.DIP_BARS, "Göğüs & Triceps"),
        DictEntry(listOf("diamond push-up", "diamond push up", "elmas şınav", "elmas sinav"), "Diamond Push-Up", ExerciseCategory.DYNAMIC_PUSH, Equipment.FLOOR, "Triceps & Göğüs"),
        DictEntry(listOf("archer push-up", "archer push up", "okçu şınav", "okcu sinav"), "Archer Push-Up", ExerciseCategory.DYNAMIC_PUSH, Equipment.FLOOR, "Göğüs & Tek Taraf İtiş", forceUnilateral = true),
        DictEntry(listOf("one arm push-up", "oapu", "tek kol şınav", "tek kol sinav"), "One Arm Push-Up", ExerciseCategory.DYNAMIC_PUSH, Equipment.FLOOR, "Göğüs & Core", forceUnilateral = true),
        DictEntry(listOf("ring push-up", "halka şınav"), "Ring Push-Up", ExerciseCategory.DYNAMIC_PUSH, Equipment.RINGS, "Göğüs & Stabilite"),
        DictEntry(listOf("decline push-up", "eğimli şınav"), "Decline Push-Up", ExerciseCategory.DYNAMIC_PUSH, Equipment.FLOOR, "Üst Göğüs & Omuz"),
        DictEntry(listOf("push-up", "push up", "pushup", "şınav", "sinav"), "Push-Up", ExerciseCategory.DYNAMIC_PUSH, Equipment.FLOOR, "Göğüs & Triceps"),
        DictEntry(listOf("bench press"), "Bench Press", ExerciseCategory.DYNAMIC_PUSH, Equipment.OTHER, "Göğüs & Triceps"),
        DictEntry(listOf("overhead press", "ohp"), "Overhead Press", ExerciseCategory.DYNAMIC_PUSH, Equipment.OTHER, "Omuz & Triceps"),
        DictEntry(listOf("tricep extension", "triceps extension"), "Tricep Extension", ExerciseCategory.DYNAMIC_PUSH, Equipment.OTHER, "Triceps"),
        DictEntry(listOf("scapula push-up", "scapular push-up", "skapula şınav"), "Scapular Push-Up", ExerciseCategory.MOBILITY, Equipment.FLOOR, "Skapula & Ön Omuz"),

        // Dinamik çekiş
        DictEntry(listOf("one arm pull-up", "one arm pull up", "oap", "tek kol barfiks"), "One Arm Pull-Up", ExerciseCategory.DYNAMIC_PULL, Equipment.PULL_UP_BAR, "Sırt & Biceps", forceUnilateral = true),
        DictEntry(listOf("one arm chin-up", "one arm chin up", "oac"), "One Arm Chin-Up", ExerciseCategory.DYNAMIC_PULL, Equipment.PULL_UP_BAR, "Sırt & Biceps", forceUnilateral = true),
        DictEntry(listOf("ring muscle-up", "ring muscle up", "rmu"), "Ring Muscle-Up", ExerciseCategory.DYNAMIC_PULL, Equipment.RINGS, "Patlayıcı Çekiş & İtiş"),
        DictEntry(listOf("bar muscle-up", "bar muscle up", "bmu"), "Bar Muscle-Up", ExerciseCategory.DYNAMIC_PULL, Equipment.PULL_UP_BAR, "Patlayıcı Çekiş & Geçiş"),
        DictEntry(listOf("muscle-up", "muscle up", "mu "), "Muscle-Up", ExerciseCategory.DYNAMIC_PULL, Equipment.PULL_UP_BAR, "Patlayıcı Çekiş & Geçiş"),
        DictEntry(listOf("fl touch", "front lever touch"), "Front Lever Touch", ExerciseCategory.DYNAMIC_PULL, Equipment.PULL_UP_BAR, "Front Lever / Sırt & Core"),
        DictEntry(listOf("jump-to-fl", "jump to fl", "fl negative", "front lever negative"), "Front Lever Negative", ExerciseCategory.DYNAMIC_PULL, Equipment.PULL_UP_BAR, "Front Lever / Sırt"),
        DictEntry(listOf("fl row", "fl rows", "front lever row"), "Front Lever Rows", ExerciseCategory.DYNAMIC_PULL, Equipment.PULL_UP_BAR, "Front Lever / Sırt"),
        DictEntry(listOf("front lever raise", "fl raise", "front lever pull", "fl pull"), "Front Lever Raise", ExerciseCategory.DYNAMIC_PULL, Equipment.PULL_UP_BAR, "Front Lever / Sırt"),
        DictEntry(listOf("ice cream maker"), "Ice Cream Maker", ExerciseCategory.DYNAMIC_PULL, Equipment.PULL_UP_BAR, "Front Lever / Sırt"),
        DictEntry(listOf("archer pull-up", "archer pull up", "okçu barfiks"), "Archer Pull-Up", ExerciseCategory.DYNAMIC_PULL, Equipment.PULL_UP_BAR, "Sırt & Tek Taraf Çekiş", forceUnilateral = true),
        DictEntry(listOf("chin-up", "chin up", "chinup"), "Chin-Up", ExerciseCategory.DYNAMIC_PULL, Equipment.PULL_UP_BAR, "Biceps & Sırt"),
        DictEntry(listOf("pull-up", "pull up", "pullup", "barfiks"), "Pull-Up", ExerciseCategory.DYNAMIC_PULL, Equipment.PULL_UP_BAR, "Sırt & Biceps"),
        DictEntry(listOf("australian row", "inverted row", "bodyweight row", "ring row", "ters çekiş"), "Inverted Row", ExerciseCategory.DYNAMIC_PULL, Equipment.RINGS, "Üst Sırt & Skapula"),
        DictEntry(listOf("skin the cat", "stc"), "Skin the Cat", ExerciseCategory.DYNAMIC_PULL, Equipment.RINGS, "Omuz Mobilitesi & Çekiş"),
        DictEntry(listOf("face pull"), "Face Pull", ExerciseCategory.DYNAMIC_PULL, Equipment.RESISTANCE_BAND, "Arka Omuz & Skapula"),
        DictEntry(listOf("barbell row", "dumbbell row"), "Row", ExerciseCategory.DYNAMIC_PULL, Equipment.OTHER, "Sırt"),
        DictEntry(listOf("bicep curl", "dumbbell curl"), "Curl", ExerciseCategory.DYNAMIC_PULL, Equipment.OTHER, "Biceps"),
        DictEntry(listOf("scapular pull", "scapula pull", "skapula çekiş"), "Scapular Pull-Up", ExerciseCategory.MOBILITY, Equipment.PULL_UP_BAR, "Skapula Aktivasyonu"),
        DictEntry(listOf("burpee"), "Burpee", ExerciseCategory.DYNAMIC_PUSH, Equipment.FLOOR, "Kondisyon / Tüm Vücut"),

        // Core
        DictEntry(listOf("dragon flag", "df "), "Dragon Flag", ExerciseCategory.CORE, Equipment.FLOOR, "Core & Anti-Ekstansiyon"),
        DictEntry(listOf("toes-to-bar", "toes to bar", "ttb"), "Toes to Bar", ExerciseCategory.CORE, Equipment.PULL_UP_BAR, "Core & Kalça Fleksörü"),
        DictEntry(listOf("hanging leg raise", "hlr", "bar leg raise", "leg raise"), "Hanging Leg Raise", ExerciseCategory.CORE, Equipment.PULL_UP_BAR, "Core & Alt Karın"),
        DictEntry(listOf("compression", "pike compression", "straddle compression"), "Compression Drill", ExerciseCategory.CORE, Equipment.FLOOR, "Kalça Fleksörü & L-Sit"),
        DictEntry(listOf("ab wheel", "rollout"), "Ab Wheel Rollout", ExerciseCategory.CORE, Equipment.OTHER, "Core"),
        DictEntry(listOf("dead bug"), "Dead Bug", ExerciseCategory.CORE, Equipment.FLOOR, "Core Stabilitesi"),
        DictEntry(listOf("russian twist"), "Russian Twist", ExerciseCategory.CORE, Equipment.FLOOR, "Oblik"),

        // Mobilite & Esneme
        DictEntry(listOf("wrist warm-up", "wrist prep", "wrist stretch", "bilek hazırlığı", "bilek ısınma", "bilek esnetme"), "Wrist Prep", ExerciseCategory.MOBILITY, Equipment.FLOOR, "Bilek Mobilitesi"),
        DictEntry(listOf("shoulder dislocate", "band dislocate", "omuz açma", "omuz mobilitesi", "shoulder mobility", "shoulder warm-up"), "Shoulder Mobility", ExerciseCategory.MOBILITY, Equipment.RESISTANCE_BAND, "Omuz Mobilitesi"),
        DictEntry(listOf("cat cow", "cat-cow", "kedi inek"), "Cat-Cow", ExerciseCategory.MOBILITY, Equipment.FLOOR, "Omurga Mobilitesi"),
        DictEntry(listOf("hip flexor stretch", "couch stretch", "kalça esneme"), "Hip Flexor Stretch", ExerciseCategory.MOBILITY, Equipment.FLOOR, "Kalça Mobilitesi"),
        DictEntry(listOf("pancake stretch", "pancake"), "Pancake Stretch", ExerciseCategory.MOBILITY, Equipment.FLOOR, "Hamstring & Kalça"),
        DictEntry(listOf("pike stretch", "hamstring stretch"), "Pike Stretch", ExerciseCategory.MOBILITY, Equipment.FLOOR, "Hamstring Mobilitesi"),
        DictEntry(listOf("bridge", "köprü", "kopru"), "Bridge", ExerciseCategory.MOBILITY, Equipment.FLOOR, "Torasik & Omuz Esnekliği"),
        DictEntry(listOf("band pull apart", "pull-apart"), "Band Pull-Apart", ExerciseCategory.MOBILITY, Equipment.RESISTANCE_BAND, "Skapula & Arka Omuz"),
        DictEntry(listOf("stretching", "esneme", "mobilite", "mobility", "foam roll"), "Mobility Flow", ExerciseCategory.MOBILITY, Equipment.FLOOR, "Esneklik & Toparlanma"),

        // Bacak
        DictEntry(listOf("pistol squat", "tek bacak squat"), "Pistol Squat", ExerciseCategory.LEGS, Equipment.FLOOR, "Kuadriseps & Denge", forceUnilateral = true),
        DictEntry(listOf("shrimp squat"), "Shrimp Squat", ExerciseCategory.LEGS, Equipment.FLOOR, "Kuadriseps & Kalça", forceUnilateral = true),
        DictEntry(listOf("nordic curl", "nordic hamstring"), "Nordic Curl", ExerciseCategory.LEGS, Equipment.FLOOR, "Hamstring"),
        DictEntry(listOf("bulgarian split squat", "split squat"), "Split Squat", ExerciseCategory.LEGS, Equipment.FLOOR, "Kuadriseps & Kalça", forceUnilateral = true),
        DictEntry(listOf("box jump"), "Box Jump", ExerciseCategory.LEGS, Equipment.OTHER, "Patlayıcı Güç"),
        DictEntry(listOf("calf raise", "baldır"), "Calf Raise", ExerciseCategory.LEGS, Equipment.FLOOR, "Baldır"),
        DictEntry(listOf("romanian deadlift", "rdl"), "Romanian Deadlift", ExerciseCategory.LEGS, Equipment.OTHER, "Hamstring & Kalça"),
        DictEntry(listOf("air squat", "back squat", "front squat", "squat"), "Squat", ExerciseCategory.LEGS, Equipment.FLOOR, "Kuadriseps & Kalça"),
        DictEntry(listOf("lunge", "lunges"), "Lunge", ExerciseCategory.LEGS, Equipment.FLOOR, "Bacak & Denge", forceUnilateral = true),
        DictEntry(listOf("kettlebell swing"), "Kettlebell Swing", ExerciseCategory.LEGS, Equipment.OTHER, "Arka Zincir & Kondisyon")
    )

    private val shortTokenAbbreviations = mapOf(
        "hspu" to "Handstand Push-Up",
        "hespu" to "Handstand Push-Up",
        "fl" to "Front Lever",
        "bl" to "Back Lever",
        "oap" to "One Arm Pull-Up",
        "oac" to "One Arm Chin-Up",
        "pppu" to "Pseudo Planche Push-Up",
        "mu" to "Muscle-Up",
        "bmu" to "Bar Muscle-Up",
        "rmu" to "Ring Muscle-Up",
        "hs" to "Handstand",
        "oahs" to "One Arm Handstand",
        "df" to "Dragon Flag",
        "hlr" to "Hanging Leg Raise",
        "ttb" to "Toes to Bar",
        "hf" to "Human Flag",
        "stc" to "Skin the Cat"
    )

    fun enrich(name: String, rawLine: String, section: WorkoutSection): CalisthenicsMeta {
        val hayTr = "${name.lowercase(trLocale)} ${rawLine.lowercase(trLocale)} "
        val hayRoot = "${name.lowercase(Locale.ROOT)} ${rawLine.lowercase(Locale.ROOT)} "

        // Sözlük eşleşmesi (uzun eşleşmeler önce sıralandı)
        val matchedEntry = matchEntry(name.lowercase(trLocale), name.lowercase(Locale.ROOT))
            ?: matchEntry(hayTr, hayRoot)

        val category = when {
            section == WorkoutSection.COOLDOWN -> ExerciseCategory.MOBILITY
            matchedEntry != null -> matchedEntry.category
            section == WorkoutSection.WARMUP -> ExerciseCategory.MOBILITY
            hayTr.contains("hold") || hayTr.contains("duruş") -> ExerciseCategory.STATIC
            hayTr.contains("pull") || hayTr.contains("row") || hayTr.contains("çekiş") -> ExerciseCategory.DYNAMIC_PULL
            hayTr.contains("squat") || hayTr.contains("lunge") || hayTr.contains("bacak") -> ExerciseCategory.LEGS
            hayTr.contains("core") || hayTr.contains("karın") || hayTr.contains("abs") -> ExerciseCategory.CORE
            hayTr.contains("esneme") || hayTr.contains("stretch") || hayTr.contains("mobilite") -> ExerciseCategory.MOBILITY
            else -> ExerciseCategory.DYNAMIC_PUSH
        }

        val equipment = detectEquipment(hayTr, hayRoot) ?: matchedEntry?.defaultEquipment ?: Equipment.FLOOR
        val progression = detectProgression(hayTr, hayRoot)
        val unilateral = matchedEntry?.forceUnilateral == true ||
            Regex(
                "\\b(one[\\s-]?arm|single[\\s-]?arm|single[\\s-]?leg|one[\\s-]?leg|unilateral|pistol|archer|tek\\s+kol|tek\\s+bacak|tek\\s+taraf|okçu|/bacak|/kol|/taraf|per\\s+side|per\\s+arm|per\\s+leg|each\\s+side)\\b",
                RegexOption.IGNORE_CASE
            ).containsMatchIn(hayTr)

        return CalisthenicsMeta(
            canonicalName = matchedEntry?.canonicalName,
            category = category,
            equipment = equipment,
            progressionLevel = progression,
            targetMuscleOrSkill = matchedEntry?.target,
            laterality = if (unilateral) Laterality.UNILATERAL else Laterality.BILATERAL
        )
    }

    private fun matchEntry(textTr: String, textRoot: String): DictEntry? {
        val normTr = textTr.replace('-', ' ')
        val normRoot = textRoot.replace('-', ' ')

        // 1) En uzun alias eşleşmesini seç (örn. "planche push-up" > "planche", "front lever raise" > "front lever")
        var bestEntry: DictEntry? = null
        var bestAliasLen = 0
        for (entry in entries) {
            for (alias in entry.aliases) {
                if (alias.length <= bestAliasLen) continue
                val normAlias = alias.replace('-', ' ')
                val matched = textTr.contains(alias) || textRoot.contains(alias) ||
                    normTr.contains(normAlias) || normRoot.contains(normAlias)
                if (matched) {
                    bestEntry = entry
                    bestAliasLen = alias.length
                }
            }
        }
        if (bestEntry != null) return bestEntry

        // 2) Yalnızca hiçbir alias eşleşmediyse kısa kısaltma token fallback ("FL", "OAP", "HSPU", "PPPU", "HS", "MU"...)
        val tokens = textRoot.split(Regex("[^a-z0-9\\-]+")).filter { it.isNotBlank() }
        for (tok in tokens) {
            val mapped = shortTokenAbbreviations[tok]
            if (mapped != null) {
                entries.firstOrNull { it.canonicalName == mapped }?.let { return it }
            }
        }
        return null
    }

    private fun detectEquipment(hayTr: String, hayRoot: String): Equipment? = when {
        hayRoot.contains("parallette") || hayRoot.contains("parallettes") || hayTr.contains("parallet") -> Equipment.PARALLETTE
        hayRoot.contains("rings") || hayRoot.contains("ring ") || hayRoot.contains("rto") || hayTr.contains("halka") -> Equipment.RINGS
        hayRoot.contains("pull-up bar") || hayRoot.contains("pull up bar") || hayRoot.contains("barfiks bar") || hayRoot.contains("high bar") || hayRoot.contains("bmu") -> Equipment.PULL_UP_BAR
        hayRoot.contains("dip bar") || hayRoot.contains("parallel bar") || hayTr.contains("paralel bar") -> Equipment.DIP_BARS
        hayRoot.contains("wall") || hayTr.contains("duvar") || hayRoot.contains("chest to wall") || hayRoot.contains("back to wall") -> Equipment.WALL
        hayRoot.contains("band") || hayTr.contains("direnç bandı") || hayTr.contains("direnc bandi") || hayTr.contains("lastik") -> Equipment.RESISTANCE_BAND
        hayRoot.contains("floor") || hayTr.contains("zemin") || hayTr.contains("yerde") -> Equipment.FLOOR
        else -> null
    }

    private fun detectProgression(hayTr: String, hayRoot: String): ProgressionLevel = when {
        Regex("\\b(adv(?:anced)?\\.?\\s*tuck)\\b").containsMatchIn(hayRoot) -> ProgressionLevel.ADV_TUCK
        Regex("\\b(tuck)\\b").containsMatchIn(hayRoot) -> ProgressionLevel.TUCK
        Regex("\\b(one[\\s-]?leg|single[\\s-]?leg|tek\\s+bacak)\\b").containsMatchIn(hayTr) -> ProgressionLevel.ONE_LEG
        Regex("\\b(straddle|açık\\s+bacak)\\b").containsMatchIn(hayTr) -> ProgressionLevel.STRADDLE
        Regex("\\b(full|tam\\s+form)\\b").containsMatchIn(hayTr) -> ProgressionLevel.FULL
        Regex("\\b(weighted|ağırlıklı|agirlikli|\\+\\s*\\d+\\s*kg)\\b").containsMatchIn(hayTr) -> ProgressionLevel.WEIGHTED
        Regex("\\b(assisted|band\\s+assisted|bantlı|destekli|bant\\s+destekli)\\b").containsMatchIn(hayTr) -> ProgressionLevel.ASSISTED
        Regex("\\b(beginner|başlangıç|baslangic|lean|scapula|negatif|negative|incline)\\b").containsMatchIn(hayTr) -> ProgressionLevel.BEGINNER
        else -> ProgressionLevel.UNSPECIFIED
    }
}
