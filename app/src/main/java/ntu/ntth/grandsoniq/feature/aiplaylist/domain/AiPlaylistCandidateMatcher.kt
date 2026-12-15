package ntu.ntth.grandsoniq.feature.aiplaylist.domain

import ntu.ntth.grandsoniq.core.audio.resolveAudioUrl
import ntu.ntth.grandsoniq.core.common.normalizeForMatching
import ntu.ntth.grandsoniq.core.model.Song

/**
 * Thuật toán chọn bài hát 3 tầng chỉ chạy trên tập kho nhạc thật ([catalogSongs]):
 * - Tầng 1: Ràng buộc cứng không bao giờ vi phạm (chỉ bài đã duyệt + có URL phát + loại trừ tuyệt đối exclude*).
 * - Tầng 2: Chấm điểm khớp Genre, Mood/Tags, dải BPM, từ khóa title/lyrics, và đa dạng hóa nghệ sĩ.
 * - Tầng 3: Nới lỏng có kiểm soát khi ít bài khớp chặt (chỉ nới BPM và nhóm thể loại/mood gần; KHÔNG bao giờ phá bỏ exclude* và KHÔNG tự bịa bài).
 */
internal object AiPlaylistCandidateMatcher {

    private val RELATED_GENRES: Map<String, Set<String>> = mapOf(
        "vpop" to setOf("ballad", "indie", "chill", "pop"),
        "ballad" to setOf("vpop", "indie", "chill"),
        "indie" to setOf("chill", "ballad", "vpop"),
        "chill" to setOf("indie", "ballad", "vpop"),
        "pop" to setOf("vpop", "ballad"),
        "electronica" to setOf("pop")
    )

    private val RELATED_MOODS: Map<String, Set<String>> = mapOf(
        "sad" to setOf("chill", "focus", "dark", "romantic"),
        "chill" to setOf("sad", "focus", "romantic"),
        "focus" to setOf("chill", "sad"),
        "romantic" to setOf("chill", "sad", "happy"),
        "happy" to setOf("romantic", "energetic"),
        "energetic" to setOf("happy"),
        "dark" to setOf("sad")
    )

    private val MOOD_TAG_SYNONYMS: Map<String, Set<String>> = mapOf(
        "sad" to setOf("sad", "ballad_sad", "heartbreak", "rainy_night", "late_night", "breakup", "emotional"),
        "chill" to setOf("chill", "calm", "soft", "acoustic", "cafe", "healing", "late_night", "rainy_night"),
        "focus" to setOf("focus", "coding", "late_night", "rainy_night", "calm", "acoustic", "lofi"),
        "happy" to setOf("happy", "upbeat", "warm", "holiday", "tet", "christmas"),
        "energetic" to setOf("energetic", "upbeat", "workout", "party", "dance", "remix", "edm"),
        "romantic" to setOf("romantic", "sweet", "warm", "love"),
        "dark" to setOf("dark", "dramatic", "deep", "experimental")
    )

    fun match(
        catalogSongs: List<Song>,
        filter: AiPlaylistFilterSpec,
        playableOnlyForFreeTier: Boolean = false
    ): List<AiMatchedSong> {
        val incGenres = normalizeSet(filter.includeGenres)
        val exGenres = normalizeSet(filter.excludeGenres)
        val incMoods = normalizeSet(filter.includeMoods)
        val exMoods = normalizeSet(filter.excludeMoods)
        val incKeywords = normalizeList(filter.includeKeywords)
        val exKeywords = normalizeList(filter.excludeKeywords)
        val incArtists = normalizeList(filter.includeArtistNames)
        val exArtists = normalizeList(filter.excludeArtistNames)

        // Tầng 1: Ràng buộc cứng tuyệt đối trên kho nhạc thật
        val hardEligible = catalogSongs
            .asSequence()
            .filter { it.id.isNotBlank() && it.isPubliclyApproved }
            .distinctBy { it.id }
            .filter { it.resolveAudioUrl().isNotBlank() }
            .filter { !playableOnlyForFreeTier || !it.isPremium }
            .filter { song ->
                !matchesAnyExcluded(
                    song = song,
                    exGenres = exGenres,
                    exMoods = exMoods,
                    exKeywords = exKeywords,
                    exArtists = exArtists
                )
            }
            .toList()

        if (hardEligible.isEmpty()) return emptyList()

        // Ngăn nới lỏng bừa bãi khi người dùng yêu cầu một thể loại hoàn toàn không tồn tại trong kho (vd: jazz, rock, metal)
        val availableGenres = hardEligible.flatMap { songGenreTokens(it) }.toSet()
        val hasKnownRequestedGenreOrRelated = incGenres.isEmpty() || incGenres.any { req ->
            req in availableGenres || RELATED_GENRES[req].orEmpty().any { it in availableGenres }
        }
        val hasPositiveFilter = incGenres.isNotEmpty() ||
            incMoods.isNotEmpty() ||
            filter.bpmMin != null ||
            filter.bpmMax != null ||
            incKeywords.isNotEmpty() ||
            incArtists.isNotEmpty()

        val scoredCandidates = hardEligible.mapNotNull { song ->
            evaluateCandidate(
                song = song,
                incGenres = incGenres,
                incMoods = incMoods,
                bpmMin = filter.bpmMin,
                bpmMax = filter.bpmMax,
                incKeywords = incKeywords,
                incArtists = incArtists,
                hasPositiveFilter = hasPositiveFilter,
                allowGenreRelaxation = hasKnownRequestedGenreOrRelated
            )
        }

        if (scoredCandidates.isEmpty()) return emptyList()

        val targetCount = filter.targetCount.coerceIn(1, 30)
        val strictCandidates = scoredCandidates.filter { it.matchLevel == AiMatchLevel.EXACT }
        val pool = if (strictCandidates.size >= minOf(5, targetCount)) {
            strictCandidates
        } else {
            scoredCandidates
        }

        val sorted = pool.sortedWith(
            compareByDescending<AiMatchedSong> { it.matchLevel == AiMatchLevel.EXACT }
                .thenByDescending { it.score }
                .thenByDescending { it.song.bpm != null }
                .thenByDescending { it.song.playCount }
                .thenBy { it.song.id }
        )

        return applyArtistDiversity(sorted, incArtists, targetCount)
    }

    private fun evaluateCandidate(
        song: Song,
        incGenres: Set<String>,
        incMoods: Set<String>,
        bpmMin: Int?,
        bpmMax: Int?,
        incKeywords: List<String>,
        incArtists: List<String>,
        hasPositiveFilter: Boolean,
        allowGenreRelaxation: Boolean
    ): AiMatchedSong? {
        val songGenres = songGenreTokens(song)
        val songMood = song.mood.normalizeForMatching()
        val songTags = song.vibeTags.map { it.normalizeForMatching() }.filter { it.isNotBlank() }.toSet()
        val artistNamesNorm = song.resolvedArtistNames().map { it.normalizeForMatching() }.ifEmpty {
            listOf(song.artistName.normalizeForMatching())
        }.filter { it.isNotBlank() }
        val searchableText = buildSearchableText(song, artistNamesNorm, songTags)

        val reasons = linkedSetOf<AiMatchReason>()
        var score = 0

        val exactGenreMatch = incGenres.isNotEmpty() && incGenres.any { it in songGenres }
        val relaxedGenreMatch = incGenres.isNotEmpty() && !exactGenreMatch && allowGenreRelaxation &&
            incGenres.any { req -> RELATED_GENRES[req].orEmpty().any { it in songGenres } }

        if (exactGenreMatch) {
            score += 40
            reasons += AiMatchReason.GENRE_MATCH
        } else if (relaxedGenreMatch) {
            score += 18
        }

        val exactMoodMatch = incMoods.isNotEmpty() && incMoods.any { req ->
            songMood == req || req in songTags ||
                MOOD_TAG_SYNONYMS[req].orEmpty().any { syn -> syn in songTags || syn == songMood }
        }
        val relaxedMoodMatch = incMoods.isNotEmpty() && !exactMoodMatch && incMoods.any { req ->
            RELATED_MOODS[req].orEmpty().any { rel ->
                songMood == rel || rel in songTags ||
                    MOOD_TAG_SYNONYMS[rel].orEmpty().any { syn -> syn in songTags }
            }
        }
        if (exactMoodMatch) {
            score += 30
            reasons += AiMatchReason.MOOD_MATCH
        } else if (relaxedMoodMatch) {
            score += 14
        }

        val effectiveBpm = song.bpm ?: estimateBpm(song)
        val hasRealBpm = song.bpm != null
        val bpmMatchedExact = when {
            bpmMin == null && bpmMax == null -> true
            effectiveBpm == null -> false
            else -> {
                val lo = bpmMin ?: 0
                val hi = bpmMax ?: Int.MAX_VALUE
                effectiveBpm in lo..hi
            }
        }
        val bpmMatchedNear = !bpmMatchedExact && effectiveBpm != null && (bpmMin != null || bpmMax != null) && run {
            val lo = (bpmMin ?: 0) - 15
            val hi = if (bpmMax != null) bpmMax + 15 else Int.MAX_VALUE
            effectiveBpm in lo..hi
        }
        if ((bpmMin != null || bpmMax != null) && bpmMatchedExact) {
            score += if (hasRealBpm) 25 else 12
            reasons += if (hasRealBpm) AiMatchReason.BPM_IN_RANGE else AiMatchReason.BPM_ESTIMATED
        } else if ((bpmMin != null || bpmMax != null) && bpmMatchedNear) {
            score += if (hasRealBpm) 10 else 5
        }

        val keywordHits = incKeywords.count { kw -> containsTokenOrPhrase(searchableText, kw) }
        if (keywordHits > 0) {
            score += minOf(30, keywordHits * 15)
            reasons += AiMatchReason.KEYWORD_MATCH
        }

        val artistMatch = incArtists.isNotEmpty() && incArtists.any { req ->
            artistNamesNorm.any { artist -> req in artist || artist in req }
        }
        if (artistMatch) {
            score += 35
            reasons += AiMatchReason.ARTIST_MATCH
        }

        if (!hasPositiveFilter) {
            return AiMatchedSong(
                song = song,
                score = 50,
                matchLevel = AiMatchLevel.EXACT,
                reasons = emptyList(),
                effectiveBpm = effectiveBpm
            )
        }

        if (score <= 0) return null

        // Nếu user chỉ định nghệ sĩ cụ thể mà bài không khớp nghệ sĩ lẫn genre/keyword
        if (incArtists.isNotEmpty() && !artistMatch && keywordHits == 0 && !exactGenreMatch) {
            return null
        }

        // Nếu yêu cầu genre ngoài hệ thống không có và mood/keyword cũng không liên quan
        if (incGenres.isNotEmpty() && !exactGenreMatch && !relaxedGenreMatch && keywordHits == 0 && !artistMatch) {
            return null
        }

        val strictGenreOk = incGenres.isEmpty() || exactGenreMatch
        val strictMoodOk = incMoods.isEmpty() || exactMoodMatch
        val strictBpmOk = (bpmMin == null && bpmMax == null) || bpmMatchedExact
        val strictArtistOk = incArtists.isEmpty() || artistMatch

        val isExact = strictGenreOk && strictMoodOk && strictBpmOk && strictArtistOk
        if (!isExact) {
            reasons += AiMatchReason.RELAXED_SIMILAR_VIBE
        }

        return AiMatchedSong(
            song = song,
            score = score,
            matchLevel = if (isExact) AiMatchLevel.EXACT else AiMatchLevel.RELAXED,
            reasons = reasons.toList(),
            effectiveBpm = effectiveBpm
        )
    }

    private fun applyArtistDiversity(
        sorted: List<AiMatchedSong>,
        requestedArtists: List<String>,
        targetCount: Int
    ): List<AiMatchedSong> {
        if (sorted.size <= 1 || requestedArtists.isNotEmpty()) {
            return sorted.take(targetCount)
        }
        val selected = mutableListOf<AiMatchedSong>()
        val deferred = mutableListOf<AiMatchedSong>()
        val artistCounts = mutableMapOf<String, Int>()

        for (item in sorted) {
            val primaryArtist = item.song.resolvedArtistNames().firstOrNull()
                ?.normalizeForMatching()
                .orEmpty()
                .ifBlank { item.song.artistId.ifBlank { item.song.id } }
            val count = artistCounts[primaryArtist] ?: 0
            if (count < MAX_PER_ARTIST_DIVERSE && selected.size < targetCount) {
                selected += item
                artistCounts[primaryArtist] = count + 1
            } else {
                deferred += item
            }
        }
        if (selected.size < targetCount) {
            selected.addAll(deferred.take(targetCount - selected.size))
        }
        return selected.take(targetCount)
    }

    private fun matchesAnyExcluded(
        song: Song,
        exGenres: Set<String>,
        exMoods: Set<String>,
        exKeywords: List<String>,
        exArtists: List<String>
    ): Boolean {
        val songGenres = songGenreTokens(song)
        if (exGenres.isNotEmpty() && exGenres.any { it in songGenres }) return true

        val songMood = song.mood.normalizeForMatching()
        val songTags = song.vibeTags.map { it.normalizeForMatching() }.filter { it.isNotBlank() }.toSet()
        if (exMoods.isNotEmpty() && (songMood in exMoods || exMoods.any { it in songTags })) return true

        val artistNames = song.resolvedArtistNames().map { it.normalizeForMatching() }.ifEmpty {
            listOf(song.artistName.normalizeForMatching())
        }.filter { it.isNotBlank() }

        if (exArtists.isNotEmpty() && exArtists.any { ex -> artistNames.any { it.contains(ex) } }) {
            return true
        }

        if (exKeywords.isNotEmpty()) {
            val text = buildSearchableText(song, artistNames, songTags)
            val tagSubTokens = songTags.flatMap { it.split('_', '-', '/', ' ') }.filter { it.isNotBlank() }.toSet()
            if (exKeywords.any { kw -> kw in songGenres || kw in tagSubTokens || containsTokenOrPhrase(text, kw) }) {
                return true
            }
        }
        return false
    }

    private fun songGenreTokens(song: Song): Set<String> {
        val raw = listOf(song.genreID, song.genre)
            .map { it.normalizeForMatching() }
            .filter { it.isNotBlank() }
        val tokens = linkedSetOf<String>()
        raw.forEach { entry ->
            tokens += entry
            entry.split('/', ',', '-', ' ').map { it.trim() }.filter { it.isNotBlank() }.forEach { tokens += it }
            if (entry.contains("v-pop") || entry.contains("vpop")) tokens += "vpop"
            if (entry.contains("hip-hop") || entry.contains("hiphop") || entry.contains("rap")) {
                tokens += listOf("rap", "hip-hop")
            }
            if (entry.contains("electronica") || entry.contains("edm")) {
                tokens += listOf("electronica", "edm")
            }
        }
        return tokens
    }

    private fun buildSearchableText(
        song: Song,
        artistNamesNorm: List<String>,
        songTags: Set<String>
    ): String = listOf(
        song.title.normalizeForMatching(),
        song.genre.normalizeForMatching(),
        song.genreID.normalizeForMatching(),
        song.mood.normalizeForMatching(),
        songTags.joinToString(" "),
        artistNamesNorm.joinToString(" "),
        song.lyrics.normalizeForMatching()
    ).filter { it.isNotBlank() }.joinToString(" ")

    private fun estimateBpm(song: Song): Int? {
        val titleNorm = song.title.normalizeForMatching()
        if (titleNorm.contains("remix") || titleNorm.contains("mashup")) return 128
        return when (song.genreID.normalizeForMatching()) {
            "ballad" -> 76
            "chill", "indie" -> 84
            "electronica" -> 126
            "rap" -> 95
            "pop", "vpop" -> when (song.mood.normalizeForMatching()) {
                "sad", "dark" -> 76
                "energetic" -> 122
                else -> 94
            }
            else -> null
        }
    }

    private fun containsTokenOrPhrase(text: String, keyword: String): Boolean {
        if (text.isBlank() || keyword.isBlank()) return false
        val regex = Regex("(^|[^a-z0-9])${Regex.escape(keyword)}($|[^a-z0-9])")
        return regex.containsMatchIn(text)
    }

    private fun normalizeSet(items: List<String>): Set<String> =
        items.map { it.normalizeForMatching() }.filter { it.isNotBlank() }.toSet()

    private fun normalizeList(items: List<String>): List<String> =
        items.map { it.normalizeForMatching() }.filter { it.isNotBlank() }.distinct()

    private const val MAX_PER_ARTIST_DIVERSE = 2
}
