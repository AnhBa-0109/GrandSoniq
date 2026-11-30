package ntu.ntth.grandsoniq.integration.widget

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import ntu.ntth.grandsoniq.feature.player.service.PlaybackController
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Quan sát [PlaybackController.snapshot] để tự động lưu cache và cập nhật Widget màn hình chính.
 */
@Singleton
class WidgetSyncManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val playbackController: PlaybackController,
    private val widgetPlaybackCache: WidgetPlaybackCache
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var started = false

    fun startObserving() {
        if (started) return
        started = true
        scope.launch {
            playbackController.snapshot
                .distinctUntilChangedBy { snap ->
                    Triple(
                        snap.currentSong?.id,
                        snap.isPlaying,
                        snap.queue.size
                    )
                }
                .collect { snap ->
                    if (snap.currentSong != null) {
                        widgetPlaybackCache.save(
                            song = snap.currentSong,
                            queue = snap.queue,
                            isPlaying = snap.isPlaying
                        )
                    }
                    MusicAppWidget.updateAllWidgets(context)
                }
        }
    }
}
