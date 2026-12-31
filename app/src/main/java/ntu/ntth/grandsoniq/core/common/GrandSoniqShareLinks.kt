package ntu.ntth.grandsoniq.core.common

import android.content.Context
import ntu.ntth.grandsoniq.R
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

sealed interface ParsedShareLink {
    data class Playlist(val playlistId: String, val isCollabInvite: Boolean = false) : ParsedShareLink
    data class Album(val albumId: String) : ParsedShareLink
    data class Artist(val artistId: String) : ParsedShareLink
    data class Song(val songId: String) : ParsedShareLink
    data class LiveJam(val roomId: String) : ParsedShareLink
}

/**
 * Tạo và phân tích các liên kết chia sẻ chuẩn HTTPS & deep link của GrandSoniq
 * (thay thế hoàn toàn việc chia sẻ chữ thô).
 */
object GrandSoniqShareLinks {
    const val BASE_HTTPS_URL = "https://grandsoniq.web.app"
    const val SCHEME_HTTPS = "https"
    const val HOST = "grandsoniq.web.app"
    const val CUSTOM_SCHEME = "grandsoniq"
    private val SUPPORTED_HOSTS = setOf("grandsoniq.web.app", "grandsoniq.firebaseapp.com", "grandsoniq.app")

    fun resolveLanguageCode(context: Context? = null): String {
        val raw = context?.resources?.configuration?.locales?.let { locales ->
            if (!locales.isEmpty) locales[0]?.language else null
        } ?: Locale.getDefault().language
        return if (raw.equals("en", ignoreCase = true)) "en" else "vi"
    }

    private fun normalizeOptionalLang(languageCode: String?): String? =
        when (languageCode?.trim()?.lowercase()) {
            "en" -> "en"
            "vi" -> "vi"
            else -> null
        }

    fun playlistUrl(
        playlistId: String,
        isCollabInvite: Boolean = false,
        languageCode: String? = null
    ): String {
        val encoded = encode(playlistId.ifBlank { "unknown" })
        val params = buildList {
            if (isCollabInvite) add("collab=1")
            normalizeOptionalLang(languageCode)?.let { add("lang=$it") }
        }
        val suffix = if (params.isEmpty()) "" else "?${params.joinToString("&")}"
        return "$BASE_HTTPS_URL/playlist/$encoded$suffix"
    }

    fun albumUrl(albumId: String, languageCode: String? = null): String {
        val lang = normalizeOptionalLang(languageCode)
        val suffix = if (lang != null) "?lang=$lang" else ""
        return "$BASE_HTTPS_URL/album/${encode(albumId.ifBlank { "unknown" })}$suffix"
    }

    fun artistUrl(artistId: String, languageCode: String? = null): String {
        val lang = normalizeOptionalLang(languageCode)
        val suffix = if (lang != null) "?lang=$lang" else ""
        return "$BASE_HTTPS_URL/artist/${encode(artistId.ifBlank { "unknown" })}$suffix"
    }

    fun songUrl(songId: String, languageCode: String? = null): String {
        val lang = normalizeOptionalLang(languageCode)
        val suffix = if (lang != null) "?lang=$lang" else ""
        return "$BASE_HTTPS_URL/song/${encode(songId.ifBlank { "unknown" })}$suffix"
    }

    fun playlistShareText(
        context: Context,
        playlistName: String,
        playlistId: String,
        ownerName: String = "",
        isCollabInvite: Boolean = false,
        memberNames: List<String> = emptyList()
    ): String {
        val url = playlistUrl(playlistId, isCollabInvite, resolveLanguageCode(context))
        val cleanName = playlistName.ifBlank { context.getString(R.string.share_playlist_fallback) }
        val cleanMembers = memberNames.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val urlBlock = if (cleanMembers.isNotEmpty()) {
            val preview = cleanMembers.take(4).joinToString(", ")
            val formattedNames = if (cleanMembers.size > 4) {
                context.getString(R.string.share_playlist_members_more, preview, cleanMembers.size - 4)
            } else {
                preview
            }
            val membersLine = context.getString(
                R.string.share_playlist_members_line,
                cleanMembers.size,
                formattedNames
            )
            "$membersLine\n$url"
        } else {
            url
        }
        return when {
            isCollabInvite -> context.getString(R.string.share_collab_playlist_invite, cleanName, urlBlock)
            ownerName.isNotBlank() -> context.getString(R.string.share_playlist_by_owner, cleanName, ownerName, urlBlock)
            else -> context.getString(R.string.share_playlist_simple, cleanName, urlBlock)
        }
    }

    fun albumShareText(context: Context, title: String, artistName: String, albumId: String): String {
        val url = albumUrl(albumId, resolveLanguageCode(context))
        val cleanTitle = title.ifBlank { context.getString(R.string.share_album_fallback) }
        return if (artistName.isNotBlank()) {
            context.getString(R.string.share_album_by_artist, cleanTitle, artistName, url)
        } else {
            context.getString(R.string.share_album_simple, cleanTitle, url)
        }
    }

    fun artistShareText(context: Context, artistName: String, artistId: String): String {
        val url = artistUrl(artistId, resolveLanguageCode(context))
        val cleanArtist = artistName.ifBlank { context.getString(R.string.share_artist_fallback) }
        return context.getString(R.string.share_artist_text, cleanArtist, url)
    }

    fun songShareText(context: Context, title: String, artistName: String, songId: String): String {
        val url = songUrl(songId, resolveLanguageCode(context))
        val cleanTitle = title.ifBlank { context.getString(R.string.share_song_fallback) }
        return if (artistName.isNotBlank()) {
            context.getString(R.string.share_song_with_artist, cleanTitle, artistName, url)
        } else {
            context.getString(R.string.share_song_simple, cleanTitle, url)
        }
    }

    fun playlistShareText(
        playlistName: String,
        playlistId: String,
        ownerName: String = "",
        isCollabInvite: Boolean = false
    ): String {
        val url = playlistUrl(playlistId, isCollabInvite)
        val cleanName = playlistName.ifBlank { "Playlist GrandSoniq" }
        return if (isCollabInvite) {
            "Tham gia cộng tác playlist \"$cleanName\" cùng mình trên GrandSoniq:\n$url"
        } else if (ownerName.isNotBlank()) {
            "Nghe playlist \"$cleanName\" của $ownerName trên GrandSoniq:\n$url"
        } else {
            "Nghe playlist \"$cleanName\" trên GrandSoniq:\n$url"
        }
    }

    fun albumShareText(title: String, artistName: String, albumId: String): String {
        val url = albumUrl(albumId)
        val byArtist = if (artistName.isNotBlank()) " của $artistName" else ""
        return "Nghe album \"${title.ifBlank { "Album GrandSoniq" }}\"$byArtist trên GrandSoniq:\n$url"
    }

    fun artistShareText(artistName: String, artistId: String): String {
        val url = artistUrl(artistId)
        return "Nghe nhạc của ${artistName.ifBlank { "Nghệ sĩ" }} trên GrandSoniq:\n$url"
    }

    fun songShareText(title: String, artistName: String, songId: String): String {
        val url = songUrl(songId)
        val artistPart = if (artistName.isNotBlank()) " - $artistName" else ""
        return "Nghe \"${title.ifBlank { "Bài hát" }}\"$artistPart trên GrandSoniq:\n$url"
    }

    private val liveJamRoomIdPattern = Regex("[A-Za-z0-9_-]{1,128}")

    fun liveJamUrl(roomId: String): String = "$BASE_HTTPS_URL/livejam/${encode(roomId)}"

    fun parseDeepLink(rawUri: String?): ParsedShareLink? {
        if (rawUri.isNullOrBlank()) return null
        return runCatching {
            val uri = URI(rawUri.trim())
            val scheme = uri.scheme?.lowercase().orEmpty()
            val segments: List<String> = when {
                (scheme == "https" || scheme == "http") && SUPPORTED_HOSTS.any { uri.host.equals(it, ignoreCase = true) } -> {
                    uri.rawPath.orEmpty().trim('/').split('/').filter { it.isNotBlank() }
                }
                scheme == CUSTOM_SCHEME -> {
                    val hostPart = uri.host?.takeIf { it.isNotBlank() }
                    val pathParts = uri.rawPath.orEmpty().trim('/').split('/').filter { it.isNotBlank() }
                    listOfNotNull(hostPart) + pathParts
                }
                else -> emptyList()
            }
            if (segments.size < 2) return null
            val type = segments[0].lowercase()
            val id = decode(segments[1])
            if (id.isBlank()) return null
            val isCollab = uri.rawQuery.orEmpty().contains("collab=1")
            when (type) {
                "playlist" -> ParsedShareLink.Playlist(id, isCollabInvite = isCollab)
                "album" -> ParsedShareLink.Album(id)
                "artist" -> ParsedShareLink.Artist(id)
                "song" -> ParsedShareLink.Song(id)
                "livejam" -> if (segments.size == 2 && liveJamRoomIdPattern.matches(id)) {
                    ParsedShareLink.LiveJam(id)
                } else {
                    null
                }
                else -> null
            }
        }.getOrNull()
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

    private fun decode(value: String): String =
        URLDecoder.decode(value, StandardCharsets.UTF_8.name())
}
