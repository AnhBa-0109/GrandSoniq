package ntu.ntth.grandsoniq.feature.aiplaylist.viewmodel

import ntu.ntth.grandsoniq.core.model.PlaylistAccess
import ntu.ntth.grandsoniq.core.model.PlaylistAccessChange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.auth.DailyQuotaUsage
import ntu.ntth.grandsoniq.core.auth.ListeningTier
import ntu.ntth.grandsoniq.core.auth.QuotaStatus
import ntu.ntth.grandsoniq.core.auth.QuotaType
import ntu.ntth.grandsoniq.core.auth.TierConfigAndQuotaRepository
import ntu.ntth.grandsoniq.core.auth.TierQuotaConfig
import ntu.ntth.grandsoniq.core.common.PlaylistSyncCoordinator
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.feature.aiplaylist.data.AiPlaylistRepository
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiMatchLevel
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiMatchReason
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiMatchedSong
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiPlaylistFilterSpec
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiPlaylistGenerationResult
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiPlaylistOutcome
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

@OptIn(ExperimentalCoroutinesApi::class)
class AiPlaylistViewModelSaveTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `savePlaylist deduplicates identical repeated saves unless playlist was deleted`() = runTest(testDispatcher) {
        val user = User(uid = "u_1", displayName = "Giang", listeningTier = "premium", isPremium = true)
        val song = Song(id = "s_1", title = "Nàng Thơ", artistName = "Hoàng Dũng", audioUrl = "https://cdn/s1.mp3")
        val filter = AiPlaylistFilterSpec(suggestedTitle = "Nhạc chia tay buồn", includeMoods = listOf("buồn"))
        val savedPlaylist = Playlist(id = "pl_1", name = "Nhạc chia tay buồn", ownerId = "u_1", songIds = listOf("s_1"))
        val reSavedPlaylist = Playlist(id = "pl_2", name = "Nhạc chia tay buồn", ownerId = "u_1", songIds = listOf("s_1"))

        val aiRepo = mock(AiPlaylistRepository::class.java)
        `when`(aiRepo.warmUpCatalogCache()).thenReturn(Unit)
        `when`(aiRepo.generatePlaylist("nhạc buồn", false)).thenReturn(
            AiPlaylistOutcome.Success(
                AiPlaylistGenerationResult(
                    prompt = "nhạc buồn",
                    filter = filter,
                    matches = listOf(
                        AiMatchedSong(
                            song = song,
                            score = 100,
                            matchLevel = AiMatchLevel.EXACT,
                            reasons = listOf(AiMatchReason.MOOD_MATCH),
                            effectiveBpm = 80
                        )
                    ),
                    effectiveTier = ListeningTier.PREMIUM,
                    quotaStatus = QuotaStatus(QuotaType.AI_PLAYLIST, usedToday = 1, dailyLimit = 50, dateKey = "2026-12-17"),
                    emptyCatalogMatch = false
                )
            )
        )
        `when`(aiRepo.savePlaylist("Nhạc chia tay buồn", "", listOf(song), PlaylistAccessChange(PlaylistAccess.PRIVATE)))
            .thenReturn(Result.success(savedPlaylist), Result.success(reSavedPlaylist))

        val coordinator = PlaylistSyncCoordinator()
        val viewModel = createViewModel(user, aiRepo, coordinator)
        advanceUntilIdle()

        viewModel.onPromptChanged("nhạc buồn")
        viewModel.generate()
        advanceUntilIdle()

        val firstEvent = async { viewModel.events.first() }
        // No default visibility and no AI prompt copied to a shared description.
        viewModel.savePlaylist()
        advanceUntilIdle()
        verify(aiRepo, times(0)).savePlaylist("Nhạc chia tay buồn", "", listOf(song), PlaylistAccessChange(PlaylistAccess.PRIVATE))
        viewModel.onAccessSelected(PlaylistAccessChange(PlaylistAccess.PRIVATE))
        viewModel.savePlaylist()
        advanceUntilIdle()
        assertEquals(AiPlaylistUiEvent.PlaylistSaved("pl_1", "Nhạc chia tay buồn"), firstEvent.await())

        // Repeating save without changing title/songs/visibility opens existing saved playlist without duplicate write.
        val secondEvent = async { viewModel.events.first() }
        viewModel.savePlaylist()
        advanceUntilIdle()
        assertEquals(AiPlaylistUiEvent.PlaylistSaved("pl_1", "Nhạc chia tay buồn"), secondEvent.await())
        verify(aiRepo, times(1)).savePlaylist("Nhạc chia tay buồn", "", listOf(song), PlaylistAccessChange(PlaylistAccess.PRIVATE))

        // If user deleted pl_1 and returns, saving again creates pl_2 cleanly.
        coordinator.notifyPlaylistDeleted("pl_1")
        val thirdEvent = async { viewModel.events.first() }
        viewModel.savePlaylist()
        advanceUntilIdle()
        assertEquals(AiPlaylistUiEvent.PlaylistSaved("pl_2", "Nhạc chia tay buồn"), thirdEvent.await())
        verify(aiRepo, times(2)).savePlaylist("Nhạc chia tay buồn", "", listOf(song), PlaylistAccessChange(PlaylistAccess.PRIVATE))
    }

    private fun createViewModel(
        user: User,
        aiRepo: AiPlaylistRepository,
        coordinator: PlaylistSyncCoordinator
    ): AiPlaylistViewModel {
        val accessControlManager = mock(AccessControlManager::class.java)
        `when`(accessControlManager.currentUser).thenReturn(MutableStateFlow(user))

        val quotaRepo = mock(TierConfigAndQuotaRepository::class.java)
        `when`(quotaRepo.config).thenReturn(MutableStateFlow(TierQuotaConfig()))
        `when`(quotaRepo.dailyUsage).thenReturn(MutableStateFlow(DailyQuotaUsage()))

        val localeManager = mock(AppLocaleManager::class.java)

        return AiPlaylistViewModel(
            aiPlaylistRepository = aiRepo,
            accessControlManager = accessControlManager,
            tierConfigAndQuotaRepository = quotaRepo,
            playlistSyncCoordinator = coordinator,
            appLocaleManager = localeManager
        )
    }
}
