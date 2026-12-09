package ntu.ntth.grandsoniq.feature.player.service

import ntu.ntth.grandsoniq.core.model.Song

internal fun filterPlayableQueue(
    songs: List<Song>,
    isOnline: Boolean,
    locallyAvailableIds: Set<String>
): List<Song> = if (isOnline) songs else songs.filter { it.id in locallyAvailableIds }

internal fun nextPlayableIndex(
    queueSize: Int,
    currentIndex: Int,
    playableIndices: Set<Int>,
    direction: Int,
    wrap: Boolean
): Int? {
    if (queueSize <= 0 || currentIndex !in 0 until queueSize || direction !in setOf(-1, 1)) return null
    for (step in 1..queueSize) {
        val candidate = currentIndex + step * direction
        val index = if (wrap) Math.floorMod(candidate, queueSize) else candidate
        if (index !in 0 until queueSize) return null
        if (index in playableIndices) return index
    }
    return null
}
