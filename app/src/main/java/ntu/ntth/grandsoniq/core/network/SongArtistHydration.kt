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
import ntu.ntth.grandsoniq.core.model.SongArtistCredit
import ntu.ntth.grandsoniq.core.model.SongArtistRole

internal suspend fun FirebaseFirestore.hydrateSongArtists(
    songs: List<Song>,
    knownNames: Map<String, String> = emptyMap()
): List<Song> {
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
    val fetchedArtistsById = readArtistBatches(artistIds.filterNot(knownNames::containsKey)) { ids ->
        collection("artists").whereIn(FieldPath.documentId(), ids).get().await().documents
    }.mapNotNull { it.toArtistSafe() }.associateBy { it.id }
    val artistsById = knownNames.mapValues { (id, name) -> Artist(id = id, name = name) } + fetchedArtistsById
    return mergeSongArtists(songs, links, artistsById)
}

internal data class SongArtistLink(
    val songId: String,
    val artistId: String,
    val role: String?,
    val position: Long?
)

@JvmName("mergeSongArtistsByName")
internal fun mergeSongArtists(
    songs: List<Song>,
    links: List<SongArtistLink>,
    artistNamesById: Map<String, String>
): List<Song> = mergeSongArtists(
    songs = songs,
    links = links,
    artistsById = artistNamesById.mapValues { (id, name) -> Artist(id = id, name = name) }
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
        val credits = linksBySong[song.id].orEmpty()
            .map { link ->
                SongArtistCredit(
                    artistId = link.artistId,
                    role = SongArtistRole.fromKey(link.role),
                    position = (link.position ?: Long.MAX_VALUE).toInt()
                )
            }
            .sortedWith(
                compareBy<SongArtistCredit> { it.role.sortOrder }
                    .thenBy { it.position }
            )
            .distinctBy { it.artistId }
            .ifEmpty { song.resolvedArtistCredits() }
        val ids = credits.map { it.artistId }.ifEmpty { legacyIds }
        val names = ids.mapNotNull { artistsById[it]?.name?.trim()?.takeIf(String::isNotEmpty) ?: legacyById[it] }
            .ifEmpty { legacyNames }
        val performingCredits = credits.filter {
            it.role == SongArtistRole.MAIN || it.role == SongArtistRole.FEATURED
        }.ifEmpty { credits }
        val performingNames = performingCredits
            .mapNotNull { artistsById[it.artistId]?.name?.trim()?.takeIf(String::isNotEmpty) ?: legacyById[it.artistId] }
            .ifEmpty { names }
        val resolvedArtistAvatar = ids.firstNotNullOfOrNull { id ->
            artistsById[id]?.let { art ->
                ntu.ntth.grandsoniq.core.model.pickRealAvatarUrl(art.avatarUrl)
            }?.takeIf { it.isNotBlank() }
        } ?: artistsById[song.artistId]?.let { art ->
            ntu.ntth.grandsoniq.core.model.pickRealAvatarUrl(art.avatarUrl)
        }?.takeIf { it.isNotBlank() }
        val resolvedCoverUrl = ntu.ntth.grandsoniq.core.model.pickRealAvatarUrl(
            song.coverUrl,
            resolvedArtistAvatar,
            song.publisher?.logoUrl
        )

        if (ids.isEmpty() && names.isEmpty() && resolvedCoverUrl == song.coverUrl) song else song.copy(
            artistId = credits.firstOrNull { it.role.isMainRole }?.artistId ?: ids.firstOrNull() ?: song.artistId,
            artistIds = ids,
            artistName = performingNames.joinToString(", ").ifBlank { song.artistName },
            artistNames = names,
            artistCredits = credits,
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
