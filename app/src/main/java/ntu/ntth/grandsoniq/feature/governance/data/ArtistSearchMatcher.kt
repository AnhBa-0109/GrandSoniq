package ntu.ntth.grandsoniq.feature.governance.data

import ntu.ntth.grandsoniq.core.common.normalizeForMatching
import ntu.ntth.grandsoniq.core.model.Artist
import kotlin.math.abs
import kotlin.math.min

/**
 * Bộ tìm kiếm và gợi ý gần đúng tên nghệ sĩ (hỗ trợ tiếng Việt không dấu, khớp đầu từ,
 * chữ cái viết tắt và sai khác chính tả nhẹ) dùng cho các màn hình Quản trị & Phát hành.
 */
object ArtistSearchMatcher {

    fun findExactMatch(name: String, artists: List<Artist>): Artist? {
        val clean = name.normalizeForMatching().collapseSpaces()
        if (clean.isBlank()) return null
        return artists.firstOrNull { artist ->
            artist.id.isNotBlank() && artist.name.normalizeForMatching().collapseSpaces() == clean
        }
    }

    fun suggestArtists(
        query: String,
        artists: List<Artist>,
        excludeIds: Set<String> = emptySet(),
        limit: Int = 8
    ): List<Artist> {
        val candidates = artists.filter { it.id.isNotBlank() && it.id !in excludeIds }
        val cleanQuery = query.normalizeForMatching().collapseSpaces()
        if (cleanQuery.isBlank()) {
            return candidates
                .sortedWith(compareBy<Artist> { !it.isVerified }.thenBy { it.name.lowercase() })
                .take(limit)
        }

        val queryTokens = cleanQuery.split(' ').filter { it.isNotBlank() }
        val spacelessQuery = cleanQuery.replace(" ", "")

        return candidates
            .mapNotNull { artist ->
                val score = scoreArtist(artist, cleanQuery, spacelessQuery, queryTokens)
                if (score > 0) artist to score else null
            }
            .sortedWith(
                compareByDescending<Pair<Artist, Int>> { it.second }
                    .thenBy { !it.first.isVerified }
                    .thenBy { it.first.name.length }
                    .thenBy { it.first.name.lowercase() }
            )
            .take(limit)
            .map { it.first }
    }

    private fun scoreArtist(
        artist: Artist,
        cleanQuery: String,
        spacelessQuery: String,
        queryTokens: List<String>
    ): Int {
        val normName = artist.name.normalizeForMatching().collapseSpaces()
        if (normName.isBlank()) return 0
        val nameWords = normName.split(' ', '-', '_', '.', '&', ',').filter { it.isNotBlank() }
        val spacelessName = normName.replace(" ", "").replace("-", "")

        if (normName == cleanQuery || spacelessName == spacelessQuery) {
            return 1000
        }
        if (normName.startsWith(cleanQuery) || spacelessName.startsWith(spacelessQuery)) {
            return 840
        }
        if (nameWords.any { it.startsWith(cleanQuery) }) {
            return 720
        }
        if (queryTokens.isNotEmpty() && matchesOrderedWordPrefixes(queryTokens, nameWords)) {
            return 680
        }
        if (normName.contains(cleanQuery) || spacelessName.contains(spacelessQuery)) {
            return 540
        }
        if (queryTokens.size > 1 && queryTokens.all { token -> normName.contains(token) }) {
            return 440
        }

        val initials = nameWords.mapNotNull { it.firstOrNull() }.joinToString("")
        if (spacelessQuery.length >= 2 && initials.isNotEmpty()) {
            if (initials.startsWith(spacelessQuery)) return 360
            if (initials.contains(spacelessQuery)) return 320
        }

        // Khớp gần đúng theo edit distance (gõ sai dấu/thiếu ký tự/gõ liền)
        val fuzzyScore = computeFuzzySimilarityScore(spacelessQuery, spacelessName, queryTokens, nameWords)
        if (fuzzyScore > 0) return fuzzyScore

        // Khớp theo tiểu sử nếu không khớp tên nhưng từ khóa đủ dài
        if (cleanQuery.length >= 3) {
            val normBio = artist.bio.normalizeForMatching()
            if (normBio.contains(cleanQuery)) return 90
        }
        return 0
    }

    private fun matchesOrderedWordPrefixes(queryTokens: List<String>, nameWords: List<String>): Boolean {
        var wordCursor = 0
        for (token in queryTokens) {
            var matched = false
            while (wordCursor < nameWords.size) {
                if (nameWords[wordCursor].startsWith(token)) {
                    matched = true
                    wordCursor++
                    break
                }
                wordCursor++
            }
            if (!matched) return false
        }
        return true
    }

    private fun computeFuzzySimilarityScore(
        spacelessQuery: String,
        spacelessName: String,
        queryTokens: List<String>,
        nameWords: List<String>
    ): Int {
        if (spacelessQuery.length < 3) return 0

        val maxWholeDist = maxAllowedDistance(spacelessQuery.length)
        val wholeDist = boundedLevenshtein(spacelessQuery, spacelessName, maxWholeDist)
        if (wholeDist in 1..maxWholeDist) {
            return 280 - wholeDist * 35
        }

        // So từng token với từng từ trong tên nghệ sĩ
        var tokenMatchedCount = 0
        var totalPenalty = 0
        for (token in queryTokens) {
            if (token.length < 2) continue
            val allowed = maxAllowedDistance(token.length)
            val bestWordDist = nameWords.minOfOrNull { word ->
                if (word.startsWith(token)) 0
                else if (abs(word.length - token.length) > allowed + 2) Int.MAX_VALUE
                else boundedLevenshtein(token, word, allowed)
            } ?: Int.MAX_VALUE
            if (bestWordDist <= allowed) {
                tokenMatchedCount++
                totalPenalty += bestWordDist
            }
        }
        val significantTokens = queryTokens.count { it.length >= 2 }
        if (significantTokens > 0 && tokenMatchedCount == significantTokens) {
            return (260 - totalPenalty * 30).coerceAtLeast(140)
        }

        // Subsequence theo đúng thứ tự ký tự (vd: "sntg" -> "sontungmtp")
        if (spacelessQuery.length >= 3 && isOrderedSubsequence(spacelessQuery, spacelessName)) {
            val coverage = (spacelessQuery.length * 100) / spacelessName.length.coerceAtLeast(1)
            return if (coverage >= 35) 160 + (coverage / 4) else 130
        }
        return 0
    }

    private fun maxAllowedDistance(len: Int): Int = when {
        len <= 2 -> 0
        len <= 4 -> 1
        len <= 8 -> 2
        else -> 3
    }

    private fun isOrderedSubsequence(needle: String, haystack: String): Boolean {
        var i = 0
        var j = 0
        while (i < needle.length && j < haystack.length) {
            if (needle[i] == haystack[j]) i++
            j++
        }
        return i == needle.length
    }

    private fun boundedLevenshtein(a: String, b: String, maxDist: Int): Int {
        if (abs(a.length - b.length) > maxDist) return maxDist + 1
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            var rowMin = curr[0]
            val chA = a[i - 1]
            for (j in 1..b.length) {
                val cost = if (chA == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(prev[j] + 1, curr[j - 1] + 1),
                    prev[j - 1] + cost
                )
                rowMin = min(rowMin, curr[j])
            }
            if (rowMin > maxDist) return maxDist + 1
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }

    private fun String.collapseSpaces(): String =
        replace(Regex("\\s+"), " ").trim()
}
