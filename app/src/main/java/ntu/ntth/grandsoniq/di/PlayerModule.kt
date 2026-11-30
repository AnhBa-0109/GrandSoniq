package ntu.ntth.grandsoniq.di

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import ntu.ntth.grandsoniq.feature.player.service.Media3PlaybackBridge
import ntu.ntth.grandsoniq.feature.player.service.MediaPlaybackBridge
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PlayerModule {

    @Binds
    @Singleton
    abstract fun bindMediaPlaybackBridge(impl: Media3PlaybackBridge): MediaPlaybackBridge

    companion object {
        @Provides
        @Singleton
        fun provideAudioAttributes(): AudioAttributes =
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build()
    }
}
