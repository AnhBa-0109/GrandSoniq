package ntu.ntth.grandsoniq.feature.aiplaylist.viewmodel

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.DailyQuotaUsage
import ntu.ntth.grandsoniq.core.auth.ListeningTier
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.auth.PermissionDenialReason
import ntu.ntth.grandsoniq.core.auth.QuotaStatus
import ntu.ntth.grandsoniq.core.auth.QuotaType
import ntu.ntth.grandsoniq.core.auth.TierConfigAndQuotaRepository
import ntu.ntth.grandsoniq.core.auth.TierQuotaConfig
import ntu.ntth.grandsoniq.core.common.PlaylistSyncCoordinator
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.feature.aiplaylist.data.AiPlaylistRepository
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiPlaylistOutcome
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.anyBoolean
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

@OptIn(ExperimentalCoroutinesApi::class)
class AiPlaylistViewModelQuotaTest {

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
    fun `exhausted premium user cannot generate and tapping create reports close-only quota denial`() = runTest(testDispatcher) {
        val user = User(uid = "u_prem", displayName = "Giang", listeningTier = "premium", isPremium = true)
        val config = TierQuotaConfig(premiumDailyAiPlaylistLimit = 3)
        val usage = DailyQuotaUsage(aiPlaylistsUsed = 3)
        val expectedDenial = PermissionChecker.check(
            user = user,
            permission = AppPermission.GENERATE_AI_PLAYLIST,
            config = config,
            usage = usage
        ) as PermissionCheckResult.Denied

        val aiRepo = mock(AiPlaylistRepository::class.java)
        `when`(aiRepo.warmUpCatalogCache()).thenReturn(Unit)

        val accessControlManager = mock(AccessControlManager::class.java)
        `when`(accessControlManager.currentUser).thenReturn(MutableStateFlow(user))
        `when`(
            accessControlManager.check(
                org.mockito.ArgumentMatchers.eq(AppPermission.GENERATE_AI_PLAYLIST) ?: AppPermission.GENERATE_AI_PLAYLIST,
                org.mockito.ArgumentMatchers.isNull(),
                anyBoolean(),
                anyLong(),
                org.mockito.ArgumentMatchers.isNull()
            )
        ).thenReturn(expectedDenial)

        val quotaRepo = mock(TierConfigAndQuotaRepository::class.java)
        `when`(quotaRepo.config).thenReturn(MutableStateFlow(config))
        `when`(quotaRepo.dailyUsage).thenReturn(MutableStateFlow(usage))

        val localeManager = mock(AppLocaleManager::class.java)
        `when`(localeManager.getString(anyInt())).thenReturn("Thông báo")
        `when`(localeManager.getString(R.string.quota_ai_playlist)).thenReturn("Tạo AI Playlist")
        `when`(
            localeManager.getString(
                R.string.denial_msg_quota_reached,
                "tạo ai playlist",
                3
            )
        ).thenReturn("Bạn đã đạt hạn mức tạo ai playlist hôm nay (3 lượt/ngày).")

        val viewModel = AiPlaylistViewModel(
            aiPlaylistRepository = aiRepo,
            accessControlManager = accessControlManager,
            tierConfigAndQuotaRepository = quotaRepo,
            playlistSyncCoordinator = PlaylistSyncCoordinator(),
            appLocaleManager = localeManager
        )
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.canSubmitPrompt)
        assertEquals(0, viewModel.uiState.value.quotaStatus.remaining)

        // Both clicking "Tạo playlist" and clicking a suggestion report quota exhaustion without calling AI API.
        viewModel.generate()
        viewModel.onQuickPromptSelected("nhạc buồn")
        advanceUntilIdle()

        verify(aiRepo, never()).generatePlaylist(anyString(), anyBoolean())
        val captor = ArgumentCaptor.forClass(PermissionCheckResult.Denied::class.java)
        verify(accessControlManager, times(2)).reportDenial(captor.capture() ?: expectedDenial)
        captor.allValues.forEach { reported ->
            assertEquals(PermissionDenialReason.DAILY_QUOTA_EXCEEDED, reported.reason)
            assertFalse(reported.allowUpgradeAction)
        }
    }

    @Test
    fun `server 429 quota exceeded locks subsequent generate calls and keeps upgrade hidden for premium`() = runTest(testDispatcher) {
        val user = User(uid = "u_prem", displayName = "Giang", listeningTier = "premium", isPremium = true)
        // Stale local cache still thinks limit is 6 while server enforces 3.
        val staleConfig = TierQuotaConfig(premiumDailyAiPlaylistLimit = 6)
        val usage = DailyQuotaUsage(aiPlaylistsUsed = 5)
        val serverDenial = PermissionCheckResult.Denied(
            reason = PermissionDenialReason.DAILY_QUOTA_EXCEEDED,
            message = "Đã đạt hạn mức 5/3 lượt AI Playlist hôm nay.",
            quotaStatus = QuotaStatus(QuotaType.AI_PLAYLIST, usedToday = 5, dailyLimit = 3, dateKey = usage.dateKey),
            allowUpgradeAction = false
        )

        val aiRepo = mock(AiPlaylistRepository::class.java)
        `when`(aiRepo.warmUpCatalogCache()).thenReturn(Unit)
        `when`(aiRepo.generatePlaylist("nhạc chill", false)).thenReturn(AiPlaylistOutcome.Denied(serverDenial))

        val accessControlManager = mock(AccessControlManager::class.java)
        `when`(accessControlManager.currentUser).thenReturn(MutableStateFlow(user))
        `when`(
            accessControlManager.check(
                org.mockito.ArgumentMatchers.eq(AppPermission.GENERATE_AI_PLAYLIST) ?: AppPermission.GENERATE_AI_PLAYLIST,
                org.mockito.ArgumentMatchers.isNull(),
                anyBoolean(),
                anyLong(),
                org.mockito.ArgumentMatchers.isNull()
            )
        ).thenReturn(PermissionCheckResult.Allowed)

        val quotaRepo = mock(TierConfigAndQuotaRepository::class.java)
        `when`(quotaRepo.config).thenReturn(MutableStateFlow(staleConfig))
        `when`(quotaRepo.dailyUsage).thenReturn(MutableStateFlow(usage))

        val localeManager = mock(AppLocaleManager::class.java)
        `when`(localeManager.getString(anyInt())).thenReturn("Thông báo")

        val viewModel = AiPlaylistViewModel(
            aiPlaylistRepository = aiRepo,
            accessControlManager = accessControlManager,
            tierConfigAndQuotaRepository = quotaRepo,
            playlistSyncCoordinator = PlaylistSyncCoordinator(),
            appLocaleManager = localeManager
        )
        advanceUntilIdle()

        viewModel.onPromptChanged("nhạc chill")
        viewModel.generate()
        advanceUntilIdle()

        assertEquals(ListeningTier.PREMIUM, viewModel.uiState.value.effectiveTier)
        assertFalse(viewModel.uiState.value.canSubmitPrompt)
        assertEquals(0, viewModel.uiState.value.quotaStatus.remaining)

        // Pressing generate again re-emits the 429 denial instead of calling server again.
        viewModel.generate()
        advanceUntilIdle()

        verify(aiRepo, times(1)).generatePlaylist(anyString(), anyBoolean())
        val captor = ArgumentCaptor.forClass(PermissionCheckResult.Denied::class.java)
        verify(accessControlManager, times(1)).reportDenial(captor.capture() ?: serverDenial)
        assertEquals(PermissionDenialReason.DAILY_QUOTA_EXCEEDED, captor.value.reason)
        assertFalse(captor.value.allowUpgradeAction)
    }
}
