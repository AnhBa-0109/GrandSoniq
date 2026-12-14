package ntu.ntth.grandsoniq.feature.discover.domain

import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Song

import kotlin.math.ln

internal data class HomePersonalizationSignals(
    val preferredArtistIds: Set<String> = emptySet(),
    val favoriteSongIds: Set<String> = emptySet(),
    val recentSongIds: List<String> = emptyList(),
    val recentPlayCounts: Map<String, Int> = emptyMap(),
    val savedAlbumIds: Set<String> = emptySet(),
    val weeklyArtistPlayCounts: Map<String, Int> = emptyMap(),
    val weeklyGenrePlayCounts: Map<String, Int> = emptyMap(),
    val weeklySongPlayCounts: Map<String, Int> = emptyMap(),
    val signalReferenceSongs: List<Song> = emptyList(),
    val recentlyRecommendedIds: Set<String> = emptySet()
) {
    val hasSignals: Boolean
        get() = preferredArtistIds.isNotEmpty() ||
            favoriteSongIds.isNotEmpty() ||
            recentSongIds.isNotEmpty() ||
            recentPlayCounts.isNotEmpty() ||
            savedAlbumIds.isNotEmpty() ||
            weeklyArtistPlayCounts.isNotEmpty() ||
            weeklyGenrePlayCounts.isNotEmpty() ||
            weeklySongPlayCounts.isNotEmpty()
}

internal data class DiscoveryQueryHints(
    val topGenreIds: List<String> = emptyList(),
    val topArtistIds: List<String> = emptyList()
)

internal sealed interface PlaylistMatchReason {
    data class Artist(val artistName: String) : PlaylistMatchReason
    data object FavoriteSongs : PlaylistMatchReason
    data object RecentSongs : PlaylistMatchReason
    data class Genre(val genreName: String) : PlaylistMatchReason
    data object Taste : PlaylistMatchReason
}

internal data class PersonalizedPlaylistItem(
    val playlist: Playlist,
    val displayCoverUrl: String,
    val songCount: Int,
    val matchScore: Int,
    val matchReason: PlaylistMatchReason?
)

internal object HomePersonalization {

    fun selectPersonalizedPlaylists(
        playlists: List<Playlist>,
        songs: List<Song>,
        artists: List<Artist>,
        signals: HomePersonalizationSignals,
        limit: Int
    ): List<PersonalizedPlaylistItem> {
        if (playlists.isEmpty()) return emptyList()

        val songById = songs.associateBy { it.id }
        val artistNameById = artists.associate { it.id to it.name }
        val tasteProfile = buildTasteProfile(songs + signals.signalReferenceSongs, signals)

        return playlists
            .filter { it.isCuratedForHome }
            .distinctBy { it.id }
            .map { playlist ->
                val resolvedSongs = resolvePlaylistSongs(playlist, songs, songById)
                val coverUrl = playlist.coverUrl.trim().ifBlank {
                    resolvedSongs.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl.orEmpty()
                }
                val songCount = maxOf(playlist.songIds.size, resolvedSongs.size)

                val scoreResult = scorePlaylist(
                    playlist = playlist,
                    playlistSongs = resolvedSongs,
                    tasteProfile = tasteProfile,
                    signals = signals,
                    artistNameById = artistNameById
                )

                PersonalizedPlaylistItem(
                    playlist = playlist,
                    displayCoverUrl = coverUrl,
                    songCount = songCount,
                    matchScore = scoreResult.first,
                    matchReason = scoreResult.second
                )
            }
            .sortedWith(
                compareByDescending<PersonalizedPlaylistItem> { it.matchScore }
                    .thenByDescending { it.songCount > 0 }
                    .thenByDescending { it.displayCoverUrl.isNotBlank() }
                    .thenByDescending { it.songCount }
                    .thenByDescending { it.playlist.createdAt }
            )
            .take(limit)
    }

    fun extractDiscoveryHints(
        songs: List<Song>,
        signals: HomePersonalizationSignals
    ): DiscoveryQueryHints {
        if (!signals.hasSignals) {
            return DiscoveryQueryHints()
        }
        val combinedCatalog = (songs + signals.signalReferenceSongs)
            .filter { it.isPubliclyApproved }
            .distinctBy { it.id }
        val taste = buildTasteProfile(combinedCatalog, signals)

        val genreIdScoreMap = mutableMapOf<String, Int>()
        combinedCatalog.forEach { song ->
            val genreId = song.genreID.trim()
            if (genreId.isNotBlank()) {
                val gNameKey = song.genre.trim().lowercase()
                val gScore = maxOf(
                    taste.genreIdScores[genreId.lowercase()] ?: 0,
                    if (gNameKey.isNotBlank()) taste.genreScores[gNameKey] ?: 0 else 0
                )
                if (gScore > 0) {
                    genreIdScoreMap[genreId] = maxOf(genreIdScoreMap[genreId] ?: 0, gScore)
                }
            }
        }
        val topGenreIds = genreIdScoreMap.entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(3)

        val topArtistIds = (
            taste.artistScores.entries
                .sortedByDescending { it.value }
                .map { it.key } +
                signals.preferredArtistIds
            )
            .filter { it.isNotBlank() }
            .distinct()
            .take(5)

        return DiscoveryQueryHints(
            topGenreIds = topGenreIds,
            topArtistIds = topArtistIds
        )
    }

    fun selectPersonalizedSongs(
        songs: List<Song>,
        signals: HomePersonalizationSignals,
        limit: Int
    ): List<Song> {
        if (songs.isEmpty() || limit <= 0) return emptyList()
        val approvedSongs = songs
            .asSequence()
            .filter { it.id.isNotBlank() && it.isPubliclyApproved }
            .distinctBy { it.id }
            .toList()
        if (approvedSongs.isEmpty()) return emptyList()

        if (!signals.hasSignals) {
            val coldStartScored = approvedSongs.map { song ->
                val popularity = (ln((song.playCount.coerceAtLeast(0L) + 1).toDouble()) * 14.0).toInt()
                val recencyBonus = if (song.createdAt > 0L) 6 else 0
                val repeatPenalty = if (song.id in signals.recentlyRecommendedIds) 24 else 0
                song to (popularity + recencyBonus - repeatPenalty)
            }.sortedWith(
                compareByDescending<Pair<Song, Int>> { it.second }
                    .thenByDescending { it.first.playCount }
                    .thenByDescending { it.first.createdAt }
            )
            return diversifySongs(coldStartScored, limit)
        }

        val taste = buildTasteProfile(approvedSongs + signals.signalReferenceSongs, signals)
        val scored = approvedSongs
            .map { song -> song to scoreSong(song, taste, signals) }
            .sortedWith(
                compareByDescending<Pair<Song, Int>> { it.second }
                    .thenByDescending { it.first.playCount }
                    .thenByDescending { it.first.createdAt }
            )
        return diversifySongs(scored, limit)
    }

    fun selectPersonalizedArtists(
        artists: List<Artist>,
        songs: List<Song>,
        signals: HomePersonalizationSignals,
        limit: Int
    ): List<Artist> {
        if (artists.isEmpty()) return emptyList()
        val taste = buildTasteProfile(songs + signals.signalReferenceSongs, signals)
        val songCountByArtist = buildMap<String, Int> {
            songs.forEach { song ->
                song.resolvedArtistIds().forEach { artistId ->
                    put(artistId, (get(artistId) ?: 0) + 1)
                }
            }
        }

        return artists
            .distinctBy { it.id }
            .sortedWith(
                compareByDescending<Artist> { it.id in signals.preferredArtistIds }
                    .thenByDescending { taste.artistScores[it.id] ?: 0 }
                    .thenByDescending { it.isVerified }
                    .thenByDescending { it.followerCount }
                    .thenByDescending { songCountByArtist[it.id] ?: 0 }
                    .thenByDescending { it.avatarUrl.isNotBlank() }
            )
            .take(limit)
    }

    fun selectPersonalizedAlbums(
        albums: List<Album>,
        songs: List<Song>,
        signals: HomePersonalizationSignals,
        limit: Int
    ): List<Album> {
        if (albums.isEmpty()) return emptyList()
        val taste = buildTasteProfile(songs + signals.signalReferenceSongs, signals)
        val songById = songs.associateBy { it.id }

        return albums
            .distinctBy { it.id }
            .sortedWith(
                compareByDescending<Album> { album ->
                    scoreAlbum(album, songById, taste, signals)
                }
                    .thenByDescending { it.songIds.isNotEmpty() }
                    .thenByDescending { it.coverUrl.isNotBlank() }
                    .thenByDescending { it.songIds.size }
                    .thenByDescending { it.releaseDate }
            )
            .take(limit)
    }

    private data class TasteProfile(
        val artistScores: Map<String, Int>,
        val genreScores: Map<String, Int>,
        val genreIdScores: Map<String, Int>,
        val moodScores: Map<String, Int>,
        val albumScores: Map<String, Int>,
        val recentRankBySongId: Map<String, Int>
    )

    private fun buildTasteProfile(
        catalogSongs: List<Song>,
        signals: HomePersonalizationSignals
    ): TasteProfile {
        val songById = catalogSongs
            .filter { it.id.isNotBlank() }
            .distinctBy { it.id }
            .associateBy { it.id }
        val artistScores = mutableMapOf<String, Int>()
        val genreScores = mutableMapOf<String, Int>()
        val genreIdScores = mutableMapOf<String, Int>()
        val moodScores = mutableMapOf<String, Int>()
        val albumScores = mutableMapOf<String, Int>()
        val recentRank = mutableMapOf<String, Int>()

        fun addSongAffinity(song: Song, weight: Int) {
            if (weight <= 0) return
            song.resolvedArtistIds().forEach { artistId ->
                artistScores[artistId] = (artistScores[artistId] ?: 0) + weight
            }
            val genreName = song.genre.trim().lowercase()
            if (genreName.isNotBlank()) {
                genreScores[genreName] = (genreScores[genreName] ?: 0) + weight
            }
            val genreId = song.genreID.trim().lowercase()
            if (genreId.isNotBlank()) {
                genreIdScores[genreId] = (genreIdScores[genreId] ?: 0) + weight
            }
            val mood = song.mood.trim().lowercase()
            if (mood.isNotBlank()) {
                moodScores[mood] = (moodScores[mood] ?: 0) + (weight / 2).coerceAtLeast(1)
            }
            if (song.albumId.isNotBlank()) {
                albumScores[song.albumId] = (albumScores[song.albumId] ?: 0) + (weight * 2 / 3).coerceAtLeast(2)
            }
        }

        // Nghệ sĩ theo dõi / onboarding: tăng trọng số nghệ sĩ và gieo thêm sở thích thể loại liên quan.
        signals.preferredArtistIds.forEach { artistId ->
            if (artistId.isNotBlank()) {
                artistScores[artistId] = (artistScores[artistId] ?: 0) + 20
            }
        }
        if (signals.preferredArtistIds.isNotEmpty()) {
            songById.values
                .filter { song -> song.resolvedArtistIds().any { it in signals.preferredArtistIds } }
                .take(30)
                .forEach { song ->
                    val gName = song.genre.trim().lowercase()
                    if (gName.isNotBlank()) genreScores[gName] = (genreScores[gName] ?: 0) + 6
                    val gId = song.genreID.trim().lowercase()
                    if (gId.isNotBlank()) genreIdScores[gId] = (genreIdScores[gId] ?: 0) + 6
                    val mood = song.mood.trim().lowercase()
                    if (mood.isNotBlank()) moodScores[mood] = (moodScores[mood] ?: 0) + 3
                }
        }

        signals.weeklyArtistPlayCounts.forEach { (artistId, plays) ->
            if (artistId.isNotBlank() && plays > 0) {
                artistScores[artistId] = (artistScores[artistId] ?: 0) + (plays.coerceAtMost(20) * 4)
            }
        }

        signals.weeklyGenrePlayCounts.forEach { (genre, plays) ->
            val clean = genre.trim().lowercase()
            if (clean.isNotBlank() && plays > 0) {
                genreScores[clean] = (genreScores[clean] ?: 0) + (plays.coerceAtMost(20) * 5)
            }
        }

        signals.savedAlbumIds.forEach { albumId ->
            if (albumId.isNotBlank()) {
                albumScores[albumId] = (albumScores[albumId] ?: 0) + 16
            }
        }

        // Bài hát yêu thích: phản ánh gu âm nhạc cốt lõi.
        signals.favoriteSongIds.forEach { songId ->
            songById[songId]?.let { song -> addSongAffinity(song, weight = 10) }
        }

        // USER_RECENT_PLAYS: kết hợp thứ tự gần đây + tần suất nghe (play_count_by_user).
        signals.recentSongIds.forEachIndexed { index, songId ->
            val recencyBonus = (16 - index).coerceAtLeast(3)
            recentRank.putIfAbsent(songId, recencyBonus)
            val userPlayFreq = (signals.recentPlayCounts[songId] ?: 1).coerceIn(1, 15)
            val combinedWeight = (recencyBonus / 2) + (userPlayFreq * 2)
            songById[songId]?.let { song -> addSongAffinity(song, weight = combinedWeight) }
        }

        // Trường hợp recentPlayCounts có songId chưa nằm trong recentSongIds
        signals.recentPlayCounts.forEach { (songId, count) ->
            if (songId !in recentRank && count > 0) {
                songById[songId]?.let { song -> addSongAffinity(song, weight = count.coerceAtMost(15) * 2) }
            }
        }

        return TasteProfile(
            artistScores = artistScores,
            genreScores = genreScores,
            genreIdScores = genreIdScores,
            moodScores = moodScores,
            albumScores = albumScores,
            recentRankBySongId = recentRank
        )
    }

    private fun resolvePlaylistSongs(
        playlist: Playlist,
        catalogSongs: List<Song>,
        songById: Map<String, Song>
    ): List<Song> {
        val fromIds = playlist.songIds.mapNotNull { songById[it] }
        val seenIds = fromIds.mapTo(mutableSetOf()) { it.id }
        val fromBackLinks = catalogSongs.filter { it.id !in seenIds && playlist.id in it.playlistIds }
        return fromIds + fromBackLinks
    }

    private fun scorePlaylist(
        playlist: Playlist,
        playlistSongs: List<Song>,
        tasteProfile: TasteProfile,
        signals: HomePersonalizationSignals,
        artistNameById: Map<String, String>
    ): Pair<Int, PlaylistMatchReason?> {
        if (!signals.hasSignals) return 0 to null

        var score = 0
        var matchedFavSongs = 0
        var matchedRecentSongs = 0
        var matchedArtistId: String? = null
        var bestArtistScore = 0
        val matchedGenres = mutableSetOf<String>()

        if (playlist.ownerId in signals.preferredArtistIds) {
            score += 24
            matchedArtistId = playlist.ownerId
            bestArtistScore = Int.MAX_VALUE
        }

        playlistSongs.forEach { song ->
            if (song.id in signals.favoriteSongIds) {
                score += 14
                matchedFavSongs++
            }
            val recency = tasteProfile.recentRankBySongId[song.id]
            if (recency != null) {
                score += 6 + recency
                matchedRecentSongs++
            }
            val weeklySongPlays = signals.weeklySongPlayCounts[song.id] ?: 0
            if (weeklySongPlays > 0) {
                score += weeklySongPlays.coerceAtMost(10) * 3
            }
            song.resolvedArtistIds().forEach { artistId ->
                val aScore = tasteProfile.artistScores[artistId] ?: 0
                if (aScore > 0) {
                    score += if (artistId in signals.preferredArtistIds) 14 else aScore.coerceAtMost(12)
                    if (aScore > bestArtistScore) {
                        bestArtistScore = aScore
                        matchedArtistId = artistId
                    }
                }
            }
            val genreLower = song.genre.trim().lowercase()
            if (genreLower.isNotBlank() && (tasteProfile.genreScores[genreLower] ?: 0) > 0) {
                score += (tasteProfile.genreScores[genreLower] ?: 0).coerceAtMost(10)
                matchedGenres += song.genre.trim()
            }
            if (song.albumId.isNotBlank() && (tasteProfile.albumScores[song.albumId] ?: 0) > 0) {
                score += 6
            }
        }

        if (score == 0) {
            val categoryLower = playlist.category.trim().lowercase()
            if (categoryLower.isNotBlank() && (tasteProfile.genreScores[categoryLower] ?: 0) > 0) {
                score += 8
            }
        }

        val reason: PlaylistMatchReason? = when {
            score <= 0 -> null
            matchedArtistId != null && !artistNameById[matchedArtistId].isNullOrBlank() ->
                PlaylistMatchReason.Artist(artistNameById[matchedArtistId].orEmpty())
            matchedFavSongs > 0 -> PlaylistMatchReason.FavoriteSongs
            matchedRecentSongs > 0 -> PlaylistMatchReason.RecentSongs
            matchedGenres.isNotEmpty() -> PlaylistMatchReason.Genre(matchedGenres.first())
            else -> PlaylistMatchReason.Taste
        }

        return score to reason
    }

    private fun scoreSong(
        song: Song,
        taste: TasteProfile,
        signals: HomePersonalizationSignals
    ): Int {
        var tasteAffinity = 0
        var artistMatchScore = 0
        song.resolvedArtistIds().forEach { artistId ->
            if (artistId in signals.preferredArtistIds) artistMatchScore += 28
            artistMatchScore += (taste.artistScores[artistId] ?: 0).coerceAtMost(26)
        }
        tasteAffinity += artistMatchScore.coerceAtMost(46)

        val genreNameKey = song.genre.trim().lowercase()
        val genreIdKey = song.genreID.trim().lowercase()
        val genreAffinity = maxOf(
            if (genreNameKey.isNotBlank()) taste.genreScores[genreNameKey] ?: 0 else 0,
            if (genreIdKey.isNotBlank()) taste.genreIdScores[genreIdKey] ?: 0 else 0
        )
        tasteAffinity += genreAffinity.coerceAtMost(38)

        val moodKey = song.mood.trim().lowercase()
        if (moodKey.isNotBlank()) {
            tasteAffinity += (taste.moodScores[moodKey] ?: 0).coerceAtMost(14)
        }

        if (song.albumId.isNotBlank()) {
            if (song.albumId in signals.savedAlbumIds) tasteAffinity += 14
            tasteAffinity += (taste.albumScores[song.albumId] ?: 0).coerceAtMost(12)
        }

        val popularitySignal = (ln((song.playCount.coerceAtLeast(0L) + 1).toDouble()) * 3.0)
            .toInt()
            .coerceAtMost(18)

        val userPlays = maxOf(
            signals.recentPlayCounts[song.id] ?: 0,
            signals.weeklySongPlayCounts[song.id] ?: 0
        )
        val recentIndex = signals.recentSongIds.indexOf(song.id)
        val hasHeardBefore = userPlays > 0 || recentIndex >= 0

        // Ưu tiên đề xuất bài hát mới (chưa nghe) có cùng thể loại, nghệ sĩ hoặc đặc điểm âm nhạc tương đồng.
        val discoveryAdjustment = when {
            !hasHeardBefore && (genreAffinity > 0 || artistMatchScore > 0 || moodKey in taste.moodScores) -> +22
            !hasHeardBefore -> +6
            recentIndex in 0..2 -> -28
            userPlays >= 5 -> -26
            userPlays >= 3 -> -16
            else -> -6
        }

        // Bài yêu thích chỉ cộng điểm nhẹ khi vẫn giữ ưu tiên khám phá bài mới
        val favoriteAdjustment = if (song.id in signals.favoriteSongIds) {
            if (userPlays >= 3) 2 else 6
        } else {
            0
        }

        // Giảm trùng lặp bài vừa xuất hiện liên tục ở lần gợi ý trước
        val repeatExposurePenalty = if (song.id in signals.recentlyRecommendedIds) 24 else 0

        return tasteAffinity + popularitySignal + discoveryAdjustment + favoriteAdjustment - repeatExposurePenalty
    }

    private fun Song.effectiveGenreBucket(): String =
        genreID.trim().lowercase()
            .ifBlank { genre.trim().lowercase() }
            .ifBlank { "_unknown_${resolvedArtistIds().firstOrNull().orEmpty().lowercase()}" }

    private fun diversifySongs(
        sortedCandidates: List<Pair<Song, Int>>,
        limit: Int
    ): List<Song> {
        if (sortedCandidates.isEmpty() || limit <= 0) return emptyList()
        if (sortedCandidates.size <= 1 || limit == 1) return sortedCandidates.take(limit).map { it.first }

        val candidatePool = sortedCandidates.take(maxOf(limit * 4, 40)).toMutableList()
        val distinctGenreCount = candidatePool.map { it.first.effectiveGenreBucket() }.distinct().size
        val maxPerGenreInPrimary = when {
            distinctGenreCount >= 4 -> maxOf(2, (limit + 2) / 3)
            distinctGenreCount >= 2 -> maxOf(2, (limit + 1) / 2)
            else -> limit
        }
        val maxPerArtistInPrimary = maxOf(2, limit / 3)

        val picked = mutableListOf<Song>()
        val pickedIds = mutableSetOf<String>()
        val genreCounts = mutableMapOf<String, Int>()
        val artistCounts = mutableMapOf<String, Int>()

        // Pass 1: Chọn xen kẽ nhiều thể loại và hạn chế lặp nghệ sĩ bằng adaptive diversity penalty.
        while (picked.size < limit && candidatePool.isNotEmpty()) {
            var bestIndex = -1
            var bestAdjustedScore = Int.MIN_VALUE

            for (i in candidatePool.indices) {
                val (song, baseScore) = candidatePool[i]
                val genreKey = song.effectiveGenreBucket()
                val primaryArtistKey = song.resolvedArtistIds().firstOrNull()?.lowercase()
                    ?: song.artistName.trim().lowercase()

                val gCount = genreCounts[genreKey] ?: 0
                val aCount = if (primaryArtistKey.isNotBlank()) artistCounts[primaryArtistKey] ?: 0 else 0

                if (gCount >= maxPerGenreInPrimary) continue
                if (primaryArtistKey.isNotBlank() && aCount >= maxPerArtistInPrimary) continue

                val adjusted = baseScore - (gCount * 22) - (aCount * 16)
                if (adjusted > bestAdjustedScore) {
                    bestAdjustedScore = adjusted
                    bestIndex = i
                }
            }

            if (bestIndex < 0) break

            val chosen = candidatePool.removeAt(bestIndex).first
            if (pickedIds.add(chosen.id)) {
                picked += chosen
                val genreKey = chosen.effectiveGenreBucket()
                genreCounts[genreKey] = (genreCounts[genreKey] ?: 0) + 1
                val primaryArtistKey = chosen.resolvedArtistIds().firstOrNull()?.lowercase()
                    ?: chosen.artistName.trim().lowercase()
                if (primaryArtistKey.isNotBlank()) {
                    artistCounts[primaryArtistKey] = (artistCounts[primaryArtistKey] ?: 0) + 1
                }
            }
        }

        // Pass 2: Bổ sung các slot còn thiếu theo thứ tự điểm chuẩn nếu số lượng thể loại bị giới hạn.
        if (picked.size < limit) {
            for ((song, _) in sortedCandidates) {
                if (picked.size >= limit) break
                if (pickedIds.add(song.id)) {
                    picked += song
                }
            }
        }

        return picked
    }

    private fun scoreAlbum(
        album: Album,
        songById: Map<String, Song>,
        taste: TasteProfile,
        signals: HomePersonalizationSignals
    ): Int {
        if (!signals.hasSignals) return 0
        var score = 0
        if (album.id in signals.savedAlbumIds) score += 28
        if (album.artistId in signals.preferredArtistIds) score += 24
        score += (taste.artistScores[album.artistId] ?: 0).coerceAtMost(20)
        album.songIds.forEach { songId ->
            val song = songById[songId] ?: return@forEach
            val genreKey = song.genre.trim().lowercase()
            if (genreKey.isNotBlank()) {
                score += ((taste.genreScores[genreKey] ?: 0) / 2).coerceAtMost(8)
            }
            if (song.id in signals.favoriteSongIds) score += 6
        }
        return score
    }
}
