package ntu.ntth.grandsoniq.core.database.mapper

import ntu.ntth.grandsoniq.core.model.Album
import ntu.ntth.grandsoniq.core.model.Artist
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Publisher
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.SongArtistCredit
import ntu.ntth.grandsoniq.core.model.SongArtistRole
import ntu.ntth.grandsoniq.core.model.WeeklyRank
import ntu.ntth.grandsoniq.core.network.mapToAlbum
import ntu.ntth.grandsoniq.core.network.mapToArtist
import ntu.ntth.grandsoniq.core.network.mapToPlaylist
import ntu.ntth.grandsoniq.core.network.mapToPublisher
import ntu.ntth.grandsoniq.core.network.mapToSong

internal object CatalogCacheCodec {

    fun encodeSongs(songs: List<Song>): String = SimpleJson.stringify(songs.map { it.toCacheMap() })

    fun decodeSongs(json: String): List<Song> = decodeObjects(json).mapNotNull { map ->
        val id = (map["id"] as? String).orEmpty()
        if (id.isBlank() && (map["title"] as? String).isNullOrBlank()) null
        else mapToSong(id, map).let { song ->
            val explicitLower = map["titleLowercase"] as? String
            val restoredPublisher = decodeNestedPublisher(map)
            val restoredCredits = decodeArtistCredits(map)
            song.copy(
                titleLowercase = explicitLower ?: song.titleLowercase,
                artistCredits = restoredCredits,
                publisher = restoredPublisher ?: song.publisher,
                weeklyRank = (map["weekRank"] as? Number)?.let {
                    WeeklyRank(it.toInt(), (map["previousRank"] as? Number)?.toInt(),
                    map["chartDate"] as? String ?: "", (map["chartPublishedAt"] as? Number)?.toLong())
                }
            )
        }
    }

    fun encodeAlbums(albums: List<Album>): String = SimpleJson.stringify(albums.map { it.toCacheMap() })

    fun decodeAlbums(json: String): List<Album> = decodeObjects(json).mapNotNull { map ->
        val id = (map["id"] as? String).orEmpty()
        if (id.isBlank() && (map["title"] as? String).isNullOrBlank()) null
        else mapToAlbum(id, map).let { album ->
            val explicitLower = map["titleLowercase"] as? String
            val restoredPublisher = decodeNestedPublisher(map)
            album.copy(
                titleLowercase = explicitLower ?: album.titleLowercase,
                publisher = restoredPublisher ?: album.publisher
            )
        }
    }

    fun encodeArtists(artists: List<Artist>): String = SimpleJson.stringify(artists.map { it.toCacheMap() })

    fun decodeArtists(json: String): List<Artist> = decodeObjects(json).mapNotNull { map ->
        val id = (map["id"] as? String).orEmpty()
        if (id.isBlank() && (map["name"] as? String).isNullOrBlank()) null
        else mapToArtist(id, map).let { artist ->
            val explicitLower = map["nameLowercase"] as? String
            if (explicitLower != null) artist.copy(nameLowercase = explicitLower) else artist
        }
    }

    fun encodePlaylists(playlists: List<Playlist>): String =
        SimpleJson.stringify(playlists.map { it.toCacheMap() })

    fun decodePlaylists(json: String): List<Playlist> = decodeObjects(json).mapNotNull { map ->
        val id = (map["id"] as? String).orEmpty()
        if (id.isBlank() && (map["name"] as? String).isNullOrBlank()) null else mapToPlaylist(id, map)
    }

    fun encodeGenres(genres: List<Pair<String, String>>): String = SimpleJson.stringify(
        genres.map { (id, name) -> mapOf("id" to id, "name" to name) }
    )

    fun decodeGenres(json: String): List<Pair<String, String>> = decodeObjects(json).mapNotNull { map ->
        val id = (map["id"] as? String)?.trim().orEmpty()
        val name = (map["name"] as? String)?.trim().orEmpty()
        if (id.isBlank() || name.isBlank()) null else id to name
    }

    fun encodeGenreShowcase(genres: List<Triple<String, String, String>>): String = SimpleJson.stringify(
        genres.map { (id, name, coverUrl) ->
            mapOf("id" to id, "name" to name, "coverUrl" to coverUrl)
        }
    )

    fun decodeGenreShowcase(json: String): List<Triple<String, String, String>> = decodeObjects(json).mapNotNull { map ->
        val id = (map["id"] as? String)?.trim().orEmpty()
        val name = (map["name"] as? String)?.trim().orEmpty()
        val coverUrl = (map["coverUrl"] as? String)?.trim().orEmpty()
        if (id.isBlank() || name.isBlank()) null else Triple(id, name, coverUrl)
    }

    fun encodeHomeTasteMemory(
        recentRecommendedIds: Set<String>,
        skippedSongIds: Set<String>
    ): String = SimpleJson.stringify(
        listOf(
            mapOf(
                "recentRecommendedIds" to recentRecommendedIds.filter { it.isNotBlank() }.distinct(),
                "skippedSongIds" to skippedSongIds.filter { it.isNotBlank() }.distinct()
            )
        )
    )

    fun decodeHomeTasteMemory(json: String): Pair<Set<String>, Set<String>> {
        val map = decodeObjects(json).firstOrNull() ?: return emptySet<String>() to emptySet()
        val rec = (map["recentRecommendedIds"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }
            ?.toSet()
            .orEmpty()
        val skipped = (map["skippedSongIds"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }
            ?.toSet()
            .orEmpty()
        return rec to skipped
    }

    @Suppress("UNCHECKED_CAST")
    private fun decodeObjects(json: String): List<Map<String, Any?>> {
        if (json.isBlank()) return emptyList()
        val parsed = runCatching { SimpleJson.parse(json) }.getOrNull() as? List<*> ?: return emptyList()
        return parsed.mapNotNull { it as? Map<String, Any?> }
    }

    private fun Song.toCacheMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "title" to title,
        "titleLowercase" to titleLowercase,
        "artistId" to artistId,
        "artistIds" to artistIds,
        "artistName" to artistName,
        "artistNames" to artistNames,
        "artistCredits" to artistCredits.map { credit ->
            mapOf(
                "artistId" to credit.artistId,
                "role" to credit.role.key,
                "position" to credit.position
            )
        },
        "albumId" to albumId,
        "trackNumber" to trackNumber,
        "publisherId" to publisherId,
        "playlistIds" to playlistIds,
        "genre" to genre,
        "genreId" to genreID,
        "mood" to mood,
        "bpm" to bpm,
        "vibeTags" to vibeTags,
        "audioUrl" to audioUrl,
        "audioUrls" to mapOf(
            "normal" to audioUrls.normal,
            "high" to audioUrls.high,
            "lossless" to audioUrls.lossless
        ),
        "coverUrl" to coverUrl,
        "mvUrl" to mvUrl,
        "shortVideoUrl" to shortVideoUrl,
        "duration" to duration,
        "playCount" to playCount,
        "releaseAt" to releaseAt,
        "weekRank" to weeklyRank?.rank,
        "previousRank" to weeklyRank?.previous,
        "chartDate" to weeklyRank?.date,
        "chartPublishedAt" to weeklyRank?.publishedAt,
        "lyrics" to lyrics,
        "replayGainDb" to replayGainDb,
        "isPremium" to isPremium,
        "moderationStatus" to moderationStatus.key,
        "submittedByUid" to submittedByUid,
        "reviewedBy" to reviewedBy,
        "reviewedAt" to reviewedAt,
        "reviewNote" to reviewNote,
        "createdAt" to createdAt,
        "publisher" to publisher?.toCacheMap()
    )

    private fun Album.toCacheMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "title" to title,
        "titleLowercase" to titleLowercase,
        "artistId" to artistId,
        "artistName" to artistName,
        "publisherId" to publisherId,
        "coverUrl" to coverUrl,
        "songIds" to songIds,
        "releaseDate" to releaseDate,
        "moderationStatus" to moderationStatus.key,
        "submittedByUid" to submittedByUid,
        "reviewedBy" to reviewedBy,
        "reviewedAt" to reviewedAt,
        "reviewNote" to reviewNote,
        "createdAt" to createdAt,
        "publisher" to publisher?.toCacheMap()
    )

    private fun Publisher.toCacheMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "name" to name,
        "representativeUid" to representativeUid,
        "logoUrl" to logoUrl,
        "isVerified" to isVerified,
        "status" to status.key,
        "createdAt" to createdAt
    )

    @Suppress("UNCHECKED_CAST")
    private fun decodeArtistCredits(container: Map<String, Any?>): List<SongArtistCredit> {
        val raw = container["artistCredits"] as? List<*> ?: return emptyList()
        return raw.mapNotNull { entry ->
            val item = entry as? Map<*, *> ?: return@mapNotNull null
            val artistId = (item["artistId"] as? String)?.trim().orEmpty()
            if (artistId.isBlank()) return@mapNotNull null
            val role = SongArtistRole.fromKey(item["role"] as? String)
            val pos = (item["position"] as? Number)?.toInt() ?: 0
            SongArtistCredit(artistId = artistId, role = role, position = pos)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun decodeNestedPublisher(container: Map<String, Any?>): Publisher? {
        val raw = container["publisher"] as? Map<String, Any?> ?: return null
        val pubId = (raw["id"] as? String).orEmpty()
        val pubName = (raw["name"] as? String).orEmpty()
        if (pubId.isBlank() && pubName.isBlank()) return null
        return mapToPublisher(pubId, raw)
    }

    private fun Artist.toCacheMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "name" to name,
        "nameLowercase" to nameLowercase,
        "avatarUrl" to avatarUrl,
        "coverUrl" to coverUrl,
        "bio" to bio,
        "followerCount" to followerCount,
        "isVerified" to isVerified
    )

    private fun Playlist.toCacheMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "name" to name,
        "description" to description,
        "ownerId" to ownerId,
        "ownerName" to ownerName,
        "coverUrl" to coverUrl,
        "category" to category,
        "songIds" to songIds,
        "isPublic" to isPublic,
        "isCollaborative" to isCollaborative,
        "collaboratorIds" to collaboratorIds,
        "memberRoles" to memberRoles,
        "version" to version,
        "updatedAt" to updatedAt,
        "lastEditedBy" to lastEditedBy,
        "createdAt" to createdAt
    )
}

internal object SimpleJson {

    fun stringify(value: Any?): String {
        val sb = StringBuilder()
        writeValue(value, sb)
        return sb.toString()
    }

    fun parse(input: String): Any? = Parser(input).parseValue()

    private fun writeValue(value: Any?, sb: StringBuilder) {
        when (value) {
            null -> sb.append("null")
            is Boolean, is Number -> sb.append(value.toString())
            is String -> writeString(value, sb)
            is Map<*, *> -> {
                sb.append('{')
                var first = true
                value.forEach { (k, v) ->
                    if (!first) sb.append(',')
                    first = false
                    writeString(k.toString(), sb)
                    sb.append(':')
                    writeValue(v, sb)
                }
                sb.append('}')
            }
            is Iterable<*> -> {
                sb.append('[')
                var first = true
                value.forEach { item ->
                    if (!first) sb.append(',')
                    first = false
                    writeValue(item, sb)
                }
                sb.append(']')
            }
            else -> writeString(value.toString(), sb)
        }
    }

    private fun writeString(text: String, sb: StringBuilder) {
        sb.append('"')
        for (ch in text) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) error("Unexpected end of JSON")
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            skipWhitespace()
            val map = linkedMapOf<String, Any?>()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (pos < src.length) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                require(pos < src.length && src[pos] == ':') { "Expected ':' at $pos" }
                pos++
                map[key] = parseValue()
                skipWhitespace()
                when {
                    pos < src.length && src[pos] == ',' -> pos++
                    pos < src.length && src[pos] == '}' -> {
                        pos++
                        return map
                    }
                    else -> error("Malformed JSON object at $pos")
                }
            }
            error("Unterminated JSON object")
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            skipWhitespace()
            val list = mutableListOf<Any?>()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                list += parseValue()
                skipWhitespace()
                when {
                    pos < src.length && src[pos] == ',' -> pos++
                    pos < src.length && src[pos] == ']' -> {
                        pos++
                        return list
                    }
                    else -> error("Malformed JSON array at $pos")
                }
            }
            error("Unterminated JSON array")
        }

        private fun parseString(): String {
            require(pos < src.length && src[pos] == '"') { "Expected '\"' at $pos" }
            pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                if (ch == '"') return sb.toString()
                if (ch == '\\') {
                    if (pos >= src.length) error("Unterminated escape")
                    when (val esc = src[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            require(pos + 4 <= src.length) { "Invalid unicode escape" }
                            sb.append(src.substring(pos, pos + 4).toInt(16).toChar())
                            pos += 4
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(ch)
                }
            }
            error("Unterminated JSON string")
        }

        private fun parseLiteral(literal: String, result: Any?): Any? {
            require(src.startsWith(literal, pos)) { "Invalid token at $pos" }
            pos += literal.length
            return result
        }

        private fun parseNumber(): Number {
            val start = pos
            while (pos < src.length && src[pos] in "-+0123456789.eE") pos++
            val raw = src.substring(start, pos)
            return if (raw.contains('.') || raw.contains('e', ignoreCase = true)) {
                raw.toDouble()
            } else {
                raw.toLong()
            }
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }
}
