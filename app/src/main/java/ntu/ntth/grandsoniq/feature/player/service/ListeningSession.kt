package ntu.ntth.grandsoniq.feature.player.service

/** Uses elapsed playback time, never the seek position. Called on the player thread. */
internal class ListeningSession {
    private var id: String? = null
    private var since: Long? = null
    private var elapsed = 0L
    private var duration = 0L
    private var counted = false

    fun remainingMs(): Long? = if (since != null && !counted) 30_000L - elapsed else null

    fun update(now: Long, song: String?, playing: Boolean, durationMs: Long, completed: Boolean): String? {
        since?.let { elapsed += (now - it).coerceAtLeast(0L) }
        val shortPlay = completed && duration in 1L until 30_000L && elapsed * 10 >= duration * 9
        val earned = id?.takeIf { !counted && (elapsed >= 30_000L || shortPlay) }
        if (earned != null) counted = true
        if (song != id || completed) {
            id = song
            elapsed = 0
            duration = 0
            counted = false
        }
        if (durationMs > 0) duration = durationMs
        since = now.takeIf { playing && !song.isNullOrBlank() }
        return earned
    }
}
