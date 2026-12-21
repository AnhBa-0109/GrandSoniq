package ntu.ntth.grandsoniq.core.network

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.Song

internal suspend fun FirebaseFirestore.hydrateSongArtists(songs: List<Song>): List<Song> {
    val remoteSongs = songs.filter { it.id.isNotBlank() && !it.id.startsWith("local_") }
    if (remoteSongs.isEmpty()) return songs

    val links = readArtistBatches(remoteSongs.map { it.id }) { ids ->
        collection("song_artists").whereIn("song_id", ids).get().await().documents
    }.mapNotNull { doc ->
        val songId = doc.getString("song_id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val artistId = doc.getString("artist_id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        SongArtistLink(
            songId = songId,
            artistId = artistId,
            role = doc.getString("role") ?: doc.getString("artist_role"),
            position = doc.getLong("position") ?: doc.getLong("display_order"),
        )
    }

    val artistIds = links.map { it.artistId } + remoteSongs.flatMap { it.resolvedArtistIds() }
    val artistsById = readArtistBatches(artistIds) { ids ->
        collection("artists").whereIn(FieldPath.documentId(), ids).get().await().documents
    }.mapNotNull { it.toArtistSafe() }.associateBy { it.id }
    return mergeSongArtists(songs, links, artistsById)
}

internal data class SongArtistLink(
    val songId: String,
    val artistId: String,
    val role: String?,
    val position: Long?
)

internal fun mergeSongArtists(
    songs: List<Song>,
    links: List<SongArtistLink>,
    artistsById: Map<String, Artist>
): List<Song> {
    val linksBySong = links.groupBy { it.songId }
    return songs.map { song ->
        if (song.id.isBlank() || song.id.startsWith("local_")) return@map song
        val legacyIds = song.resolvedArtistIds()
        val legacyNames = song.resolvedArtistNames()
        val legacyById = if (legacyIds.size == legacyNames.size) legacyIds.zip(legacyNames).toMap() else emptyMap()
        val ids = linksBySong[song.id].orEmpty()
            .sortedWith(compareBy<SongArtistLink> {
                when (it.role?.lowercase()) {
                    "main", "primary" -> 0
                    "featured" -> 1
                    else -> 2
                }
            }.thenBy { it.position ?: Long.MAX_VALUE })
            .map { it.artistId }.distinct().ifEmpty { legacyIds }
        val names = ids.mapNotNull { artistsById[it]?.name?.trim()?.takeIf(String::isNotEmpty) ?: legacyById[it] }
            .ifEmpty { legacyNames }
        val resolvedCoverUrl = song.coverUrl.ifBlank {
            ids.firstNotNullOfOrNull { id ->
                artistsById[id]?.let { art ->
                    art.avatarUrl.ifBlank { art.coverUrl }
                }?.takeIf { it.isNotBlank() }
            } ?: artistsById[song.artistId]?.let { art ->
                art.avatarUrl.ifBlank { art.coverUrl }
            }?.takeIf { it.isNotBlank() }.orEmpty()
        }

        if (ids.isEmpty() && names.isEmpty() && resolvedCoverUrl == song.coverUrl) song else song.copy(
            artistId = ids.firstOrNull() ?: song.artistId,
            artistIds = ids,
            artistName = names.joinToString(", ").ifBlank { song.artistName },
            artistNames = names,
            coverUrl = resolvedCoverUrl
        )
    }
}

private suspend fun readArtistBatches(
    ids: List<String>,
    read: suspend (List<String>) -> List<DocumentSnapshot>
): List<DocumentSnapshot> = coroutineScope {
    ids.distinct().chunked(10).map { chunk ->
        async {
            try {
                read(chunk)
            } catch (_: FirebaseFirestoreException) {
                emptyList()
            }
        }
    }.awaitAll().flatten()
}
