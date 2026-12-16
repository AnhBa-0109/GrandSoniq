package ntu.ntth.grandsoniq.feature.aiplaylist.domain

import ntu.ntth.grandsoniq.core.common.normalizeForMatching

/**
 * Bộ phân tích từ khóa quy tắc (tiếng Việt / tiếng Anh) dùng để:
 * 1. Gia cố cưỡng bức các điều kiện loại trừ ("không X", "trừ X", "no X") bất kể kết quả LLM.
 * 2. Làm phương án phân tích cục bộ độc lập cho kiểm thử và gợi ý nhanh offline.
 */
internal object AiPlaylistPromptFallback {

    private val NEGATION_CLAUSE_REGEX =
        Regex("(?:khong co|khong nghe|khong|bo qua|bo|tru ra|tru|loai tru|loai|tranh|no|without|exclude)\\s+([a-z0-9\\s/-]{1,36})")

    private val BPM_GT_REGEX = Regex("(?:bpm|>|tren|hon)\\s*(\\d{2,3})")
    private val BPM_LT_REGEX = Regex("(?:<|duoi|it hon)\\s*(\\d{2,3})\\s*(?:bpm)?")
    private val BPM_RANGE_REGEX = Regex("(\\d{2,3})\\s*(?:-|den|to)\\s*(\\d{2,3})\\s*(?:bpm)?")

    private val GENRE_KEYWORD_MAP: Map<String, List<String>> = linkedMapOf(
        "vpop" to listOf("v-pop", "vpop", "nhac viet", "viet nam"),
        "ballad" to listOf("ballad", "balad"),
        "indie" to listOf("indie"),
        "chill" to listOf("chill", "lofi", "lo-fi", "thu gian"),
        "rap" to listOf("rap", "hip-hop", "hiphop", "hip hop", "cypher", "freestyle"),
        "electronica" to listOf("electronica", "edm", "remix", "vinahouse", "dance", "dj"),
        "pop" to listOf("pop")
    )

    private val MOOD_KEYWORD_MAP: Map<String, List<String>> = linkedMapOf(
        "sad" to listOf("buon", "tam trang", "sau lang", "co don", "chia tay", "that tinh", "mua", "dem mua", "sad", "melancholic"),
        "chill" to listOf("chill", "thu gian", "nhe nhang", "cafe", "cuoi tuan", "binh yen", "mua", "dem", "lofi", "relax"),
        "focus" to listOf("code", "lap trinh", "hoc bai", "lam viec", "tap trung", "doc sach", "khuya", "dem khuya", "study", "focus", "coding"),
        "happy" to listOf("vui", "yeu doi", "tet", "xuan", "giang sinh", "noel", "happy", "bright"),
        "energetic" to listOf("tap gym", "gym", "chay bo", "workout", "soi dong", "bung no", "quay", "party", "nang luong", "energetic"),
        "romantic" to listOf("tinh yeu", "lang man", "ngot ngao", "crush", "yeu", "hen ho", "romantic", "love"),
        "dark" to listOf("u toi", "tam toi", "noi tam", "gay gat", "dark")
    )

    private val CONTEXT_KEYWORDS = listOf(
        "mua", "dem", "khuya", "code", "co don", "lofi", "acoustic", "cafe",
        "tet", "giang sinh", "gym", "remix", "rap", "hip-hop", "vinahouse", "edm"
    )

    fun extractExplicitExclusions(prompt: String): Pair<Set<String>, Set<String>> {
        val norm = prompt.normalizeForMatching()
        if (norm.isBlank()) return emptySet<String>() to emptySet()

        val excludedGenres = linkedSetOf<String>()
        val excludedKeywords = linkedSetOf<String>()

        NEGATION_CLAUSE_REGEX.findAll(norm).forEach { match ->
            val fragment = match.groupValues.getOrNull(1).orEmpty()
                .substringBefore(",")
                .substringBefore(".")
                .trim()
            if (fragment.isBlank()) return@forEach

            GENRE_KEYWORD_MAP.forEach { (genreId, aliases) ->
                if (aliases.any { alias -> containsTokenPhrase(fragment, alias) }) {
                    excludedGenres += genreId
                    excludedKeywords += genreId
                    if (genreId == "rap") {
                        excludedKeywords += listOf("hip-hop", "hiphop", "feat_rap")
                    } else if (genreId == "electronica") {
                        excludedKeywords += listOf("remix", "vinahouse", "edm")
                    }
                }
            }

            fragment.split(Regex("[\\s,/]+"))
                .map { it.trim() }
                .filter { it.length >= 2 && it !in STOP_WORDS }
                .forEach { token -> excludedKeywords += token }
        }

        if (containsTokenPhrase(norm, "khong rap") || containsTokenPhrase(norm, "no rap")) {
            excludedGenres += "rap"
            excludedKeywords += listOf("rap", "hip-hop", "hiphop", "feat_rap")
        }
        if (containsTokenPhrase(norm, "khong remix") || containsTokenPhrase(norm, "no remix")) {
            excludedKeywords += listOf("remix", "mashup", "vinahouse")
        }

        return excludedGenres to excludedKeywords
    }

    fun enforcePromptExclusions(prompt: String, spec: AiPlaylistFilterSpec): AiPlaylistFilterSpec {
        val (forcedGenres, forcedKeywords) = extractExplicitExclusions(prompt)
        if (forcedGenres.isEmpty() && forcedKeywords.isEmpty()) return spec

        val mergedExGenres = (spec.excludeGenres.map { it.normalizeForMatching() } + forcedGenres)
            .filter { it.isNotBlank() }
            .distinct()
        val mergedExKeywords = (spec.excludeKeywords.map { it.normalizeForMatching() } + forcedKeywords)
            .filter { it.isNotBlank() }
            .distinct()

        return spec.copy(
            includeGenres = spec.includeGenres
                .map { it.normalizeForMatching() }
                .filter { it.isNotBlank() && it !in mergedExGenres }
                .distinct(),
            excludeGenres = mergedExGenres,
            includeKeywords = spec.includeKeywords
                .map { it.normalizeForMatching() }
                .filter { it.isNotBlank() && it !in mergedExKeywords }
                .distinct(),
            excludeKeywords = mergedExKeywords
        )
    }

    fun parse(prompt: String): AiPlaylistFilterSpec {
        val norm = prompt.normalizeForMatching()
        val (excludedGenres, excludedKeywords) = extractExplicitExclusions(prompt)

        val positiveText = NEGATION_CLAUSE_REGEX.replace(norm, " ").trim()
        val includeGenres = linkedSetOf<String>()
        GENRE_KEYWORD_MAP.forEach { (genreId, aliases) ->
            if (genreId !in excludedGenres && aliases.any { containsTokenPhrase(positiveText, it) }) {
                includeGenres += genreId
            }
        }
        if ("vpop" in includeGenres && "ballad" !in excludedGenres &&
            MOOD_KEYWORD_MAP["sad"].orEmpty().any { containsTokenPhrase(positiveText, it) }
        ) {
            includeGenres += "ballad"
        }

        val includeMoods = linkedSetOf<String>()
        MOOD_KEYWORD_MAP.forEach { (mood, aliases) ->
            if (aliases.any { containsTokenPhrase(positiveText, it) }) {
                includeMoods += mood
            }
        }

        val excludeMoods = linkedSetOf<String>()
        if ("focus" in includeMoods || "sad" in includeMoods || "chill" in includeMoods) {
            excludeMoods += listOf("energetic")
        }

        var (bpmMin, bpmMax) = parseExplicitBpmRange(positiveText)
        if (bpmMin == null && bpmMax == null) {
            when {
                "energetic" in includeMoods -> {
                    bpmMin = 115
                    bpmMax = 165
                }
                "focus" in includeMoods || "sad" in includeMoods -> {
                    bpmMin = 60
                    bpmMax = 98
                }
                "chill" in includeMoods -> {
                    bpmMin = 68
                    bpmMax = 104
                }
                "happy" in includeMoods || "romantic" in includeMoods -> {
                    bpmMin = 82
                    bpmMax = 122
                }
            }
        }

        val includeKeywords = CONTEXT_KEYWORDS.filter { kw ->
            kw !in excludedKeywords && containsTokenPhrase(positiveText, kw)
        }.distinct()

        val title = prompt.trim()
            .replaceFirstChar { it.uppercase() }
            .take(56)
            .ifBlank { "AI Playlist" }

        return enforcePromptExclusions(
            prompt = prompt,
            spec = AiPlaylistFilterSpec(
                suggestedTitle = title,
                suggestedDescription = prompt.trim(),
                includeGenres = includeGenres.toList(),
                excludeGenres = excludedGenres.toList(),
                includeMoods = includeMoods.toList(),
                excludeMoods = excludeMoods.toList(),
                bpmMin = bpmMin,
                bpmMax = bpmMax,
                includeKeywords = includeKeywords,
                excludeKeywords = excludedKeywords.toList(),
                targetCount = 12
            )
        )
    }

    private fun parseExplicitBpmRange(norm: String): Pair<Int?, Int?> {
        BPM_RANGE_REGEX.find(norm)?.let { m ->
            val a = m.groupValues[1].toIntOrNull()?.coerceIn(40, 220)
            val b = m.groupValues[2].toIntOrNull()?.coerceIn(40, 220)
            if (a != null && b != null) return minOf(a, b) to maxOf(a, b)
        }
        val gt = BPM_GT_REGEX.find(norm)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(40, 220)
        val lt = BPM_LT_REGEX.find(norm)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(40, 220)
        if (gt != null || lt != null) return gt to lt
        return null to null
    }

    private fun containsTokenPhrase(text: String, phrase: String): Boolean {
        val cleanPhrase = phrase.normalizeForMatching()
        if (text.isBlank() || cleanPhrase.isBlank()) return false
        val regex = Regex("(^|[^a-z0-9])${Regex.escape(cleanPhrase)}($|[^a-z0-9])")
        return regex.containsMatchIn(text)
    }

    private val STOP_WORDS = setOf(
        "nhac", "bai", "hat", "co", "tieng", "giong", "the", "loai", "va", "hoac", "hay", "song", "songs", "music"
    )
}
