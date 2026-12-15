package ntu.ntth.grandsoniq.feature.aiplaylist.domain

import ntu.ntth.grandsoniq.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiPlaylistPromptFallbackTest {

    @Test
    fun `parses vietnamese sad vpop rainy coding without rap prompt`() {
        val spec = AiPlaylistPromptFallback.parse("nhạc V-Pop buồn để code đêm mưa, không rap")

        assertTrue("vpop" in spec.includeGenres)
        assertTrue("ballad" in spec.includeGenres)
        assertTrue("rap" in spec.excludeGenres)
        assertTrue("sad" in spec.includeMoods)
        assertTrue("focus" in spec.includeMoods)
        assertEquals(60, spec.bpmMin)
        assertEquals(98, spec.bpmMax)
        assertTrue("rap" in spec.excludeKeywords)
        assertTrue("hip-hop" in spec.excludeKeywords)
    }

    @Test
    fun `parses explicit bpm threshold and exclusion for workout prompt`() {
        val spec = AiPlaylistPromptFallback.parse("nhạc sôi động tập gym BPM trên 120, không ballad")

        assertTrue("energetic" in spec.includeMoods)
        assertTrue("ballad" in spec.excludeGenres)
        assertEquals(120, spec.bpmMin)
    }

    @Test
    fun `enforcePromptExclusions strips contradicting included genres and adds aliases`() {
        val rawAi = AiPlaylistFilterSpec(
            suggestedTitle = "Code đêm mưa",
            includeGenres = listOf("vpop", "rap"),
            excludeGenres = emptyList(),
            includeKeywords = listOf("rap", "mua"),
            excludeKeywords = emptyList()
        )

        val enforced = AiPlaylistPromptFallback.enforcePromptExclusions(
            prompt = "nhạc V-Pop buồn để code đêm mưa, không rap",
            spec = rawAi
        )

        assertFalse("rap" in enforced.includeGenres)
        assertTrue("rap" in enforced.excludeGenres)
        assertFalse("rap" in enforced.includeKeywords)
        assertTrue("rap" in enforced.excludeKeywords)
        assertTrue("hip-hop" in enforced.excludeKeywords)
    }

    @Test
    fun `ai playlist backend base url is configured cleanly`() {
        assertTrue(BuildConfig.AI_PLAYLIST_BASE_URL.startsWith("https://"))
        assertEquals("https://grandsoniq-ai-backend.vercel.app", BuildConfig.AI_PLAYLIST_BASE_URL)
    }
}
