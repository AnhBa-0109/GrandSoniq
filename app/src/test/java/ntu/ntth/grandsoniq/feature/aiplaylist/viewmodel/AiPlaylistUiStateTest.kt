package ntu.ntth.grandsoniq.feature.aiplaylist.viewmodel

import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiPlaylistFilterSpec
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiPlaylistUiStateTest {

    @Test
    fun `isShowingResults is true only when searched with activeFilter and not editing prompt`() {
        val initial = AiPlaylistUiState()
        assertFalse(initial.isShowingResults)

        val generated = initial.copy(
            hasSearched = true,
            activeFilter = AiPlaylistFilterSpec(includeGenres = listOf("ballad")),
            isEditingPrompt = false
        )
        assertTrue(generated.isShowingResults)

        val editing = generated.copy(isEditingPrompt = true)
        assertFalse(editing.isShowingResults)

        val restored = editing.copy(isEditingPrompt = false)
        assertTrue(restored.isShowingResults)
    }
}
