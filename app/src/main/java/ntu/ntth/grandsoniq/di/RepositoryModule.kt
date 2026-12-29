package ntu.ntth.grandsoniq.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import ntu.ntth.grandsoniq.core.notifications.FirestoreUserNotificationRepository
import ntu.ntth.grandsoniq.core.notifications.UserNotificationRepository
import ntu.ntth.grandsoniq.feature.aiplaylist.data.AiPlaylistRepository
import ntu.ntth.grandsoniq.feature.aiplaylist.data.AiPlaylistRepositoryImpl
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepositoryImpl
import ntu.ntth.grandsoniq.feature.offline.data.OfflineRepository
import ntu.ntth.grandsoniq.feature.offline.data.OfflineRepositoryImpl
import ntu.ntth.grandsoniq.feature.player.data.PlayerRepository
import ntu.ntth.grandsoniq.feature.player.data.PlayerRepositoryImpl
import ntu.ntth.grandsoniq.feature.settings.data.DeviceSessionRepository
import ntu.ntth.grandsoniq.feature.settings.data.DeviceSessionRepositoryImpl
import ntu.ntth.grandsoniq.feature.settings.data.SettingsRepository
import ntu.ntth.grandsoniq.feature.settings.data.SettingsRepositoryImpl
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        impl: AuthRepositoryImpl
    ): AuthRepository

    @Binds
    @Singleton
    abstract fun bindPlayerRepository(
        impl: PlayerRepositoryImpl
    ): PlayerRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(
        impl: SettingsRepositoryImpl
    ): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindDeviceSessionRepository(
        impl: DeviceSessionRepositoryImpl
    ): DeviceSessionRepository

    @Binds
    @Singleton
    abstract fun bindOfflineRepository(
        impl: OfflineRepositoryImpl
    ): OfflineRepository

    @Binds
    @Singleton
    abstract fun bindUserNotificationRepository(
        impl: FirestoreUserNotificationRepository
    ): UserNotificationRepository

    @Binds
    @Singleton
    abstract fun bindAiPlaylistRepository(
        impl: AiPlaylistRepositoryImpl
    ): AiPlaylistRepository
}
