package ntu.ntth.grandsoniq.core.database.mapper

import ntu.ntth.grandsoniq.core.database.entity.DownloadedSongEntity
import ntu.ntth.grandsoniq.core.database.entity.LocalDeviceSongEntity
import ntu.ntth.grandsoniq.core.database.entity.PlaybackCacheEntity
import ntu.ntth.grandsoniq.core.database.entity.PlayerPreferencesEntity
import ntu.ntth.grandsoniq.core.database.entity.RecognitionHistoryEntity
import ntu.ntth.grandsoniq.core.model.DownloadedSong
import ntu.ntth.grandsoniq.core.model.LocalDeviceSong
import ntu.ntth.grandsoniq.core.model.PlaybackCache
import ntu.ntth.grandsoniq.core.model.PlayerPreferences
import ntu.ntth.grandsoniq.core.model.RecognitionRecord

fun DownloadedSongEntity.toDomain(): DownloadedSong = DownloadedSong(
    songId = songId,
    title = title,
    artistName = artistName,
    localAudioPath = localAudioPath,
    localCoverPath = localCoverPath,
    fileSizeBytes = fileSizeBytes,
    downloadedAt = downloadedAt
)

fun DownloadedSong.toEntity(): DownloadedSongEntity = DownloadedSongEntity(
    songId = songId,
    title = title,
    artistName = artistName,
    localAudioPath = localAudioPath,
    localCoverPath = localCoverPath,
    fileSizeBytes = fileSizeBytes,
    downloadedAt = downloadedAt
)

fun LocalDeviceSongEntity.toDomain(): LocalDeviceSong = LocalDeviceSong(
    localId = localId,
    title = title,
    artistName = artistName,
    filePath = filePath,
    durationMs = durationMs
)

fun LocalDeviceSong.toEntity(scannedAt: Long = System.currentTimeMillis()): LocalDeviceSongEntity =
    LocalDeviceSongEntity(
        localId = localId,
        title = title,
        artistName = artistName,
        filePath = filePath,
        durationMs = durationMs,
        scannedAt = scannedAt
    )

fun PlaybackCacheEntity.toDomain(): PlaybackCache = PlaybackCache(
    lastSongId = lastSongId,
    lastPositionMs = lastPositionMs,
    queueJson = queueJson
)

fun PlaybackCache.toEntity(updatedAt: Long = System.currentTimeMillis()): PlaybackCacheEntity =
    PlaybackCacheEntity(
        id = PlaybackCacheEntity.SINGLETON_ROW_ID,
        lastSongId = lastSongId,
        lastPositionMs = lastPositionMs,
        queueJson = queueJson,
        updatedAt = updatedAt
    )

fun PlayerPreferencesEntity.toDomain(): PlayerPreferences = PlayerPreferences(
    eqPreset = eqPreset,
    eqBandsJson = eqBandsJson,
    crossfadeSeconds = crossfadeSeconds,
    sleepTimerEndMs = sleepTimerEndMs,
    repeatMode = repeatMode,
    isShuffle = isShuffle,
    autoplayEnabled = autoplayEnabled,
    gaplessEnabled = gaplessEnabled,
    replayGainEnabled = replayGainEnabled,
    equalizerEnabled = equalizerEnabled
)

fun PlayerPreferences.toEntity(): PlayerPreferencesEntity = PlayerPreferencesEntity(
    id = PlayerPreferencesEntity.SINGLETON_ROW_ID,
    eqPreset = eqPreset,
    eqBandsJson = eqBandsJson,
    crossfadeSeconds = crossfadeSeconds,
    sleepTimerEndMs = sleepTimerEndMs,
    repeatMode = repeatMode,
    isShuffle = isShuffle,
    autoplayEnabled = autoplayEnabled,
    gaplessEnabled = gaplessEnabled,
    replayGainEnabled = replayGainEnabled,
    equalizerEnabled = equalizerEnabled
)

fun RecognitionHistoryEntity.toDomain(): RecognitionRecord = RecognitionRecord(
    id = id,
    songId = songId,
    title = title,
    artistName = artistName,
    coverUrl = coverUrl,
    audioUrl = audioUrl,
    matchSource = matchSource,
    confidence = confidence,
    recognizedAt = recognizedAt
)

fun RecognitionRecord.toEntity(): RecognitionHistoryEntity = RecognitionHistoryEntity(
    id = id,
    songId = songId,
    title = title,
    artistName = artistName,
    coverUrl = coverUrl,
    audioUrl = audioUrl,
    matchSource = matchSource,
    confidence = confidence,
    recognizedAt = recognizedAt
)
