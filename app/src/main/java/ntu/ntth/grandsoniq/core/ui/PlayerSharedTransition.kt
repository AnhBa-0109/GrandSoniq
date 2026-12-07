package ntu.ntth.grandsoniq.core.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Shared keys và helper modifier đồng bộ hiệu ứng chuyển tiếp mượt mà giữa
 * [MiniPlayerBar] và [ntu.ntth.grandsoniq.feature.player.ui.PlayerScreen].
 */
@OptIn(ExperimentalSharedTransitionApi::class)
object PlayerSharedTransition {
    private const val SURFACE_KEY = "player_surface_container"

    fun artworkKey(songId: String): String = "player_artwork_$songId"
    fun titleKey(songId: String): String = "player_title_$songId"
    fun artistKey(songId: String): String = "player_artist_$songId"

    val boundsTransform: BoundsTransform = BoundsTransform { _, _ ->
        spring(
            dampingRatio = 0.88f,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    @Composable
    fun Modifier.sharedPlayerSurface(
        sharedTransitionScope: SharedTransitionScope?,
        animatedVisibilityScope: AnimatedVisibilityScope?
    ): Modifier {
        if (sharedTransitionScope == null || animatedVisibilityScope == null) return this
        return with(sharedTransitionScope) {
            this@sharedPlayerSurface.sharedBounds(
                sharedContentState = rememberSharedContentState(key = SURFACE_KEY),
                animatedVisibilityScope = animatedVisibilityScope,
                enter = fadeIn(),
                exit = fadeOut(),
                boundsTransform = boundsTransform,
                resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds
            )
        }
    }

    @Composable
    fun Modifier.sharedPlayerArtwork(
        songId: String,
        sharedTransitionScope: SharedTransitionScope?,
        animatedVisibilityScope: AnimatedVisibilityScope?
    ): Modifier {
        if (sharedTransitionScope == null || animatedVisibilityScope == null || songId.isBlank()) {
            return this
        }
        return with(sharedTransitionScope) {
            this@sharedPlayerArtwork.sharedElement(
                sharedContentState = rememberSharedContentState(key = artworkKey(songId)),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = boundsTransform
            )
        }
    }

    @Composable
    fun Modifier.sharedPlayerTitle(
        songId: String,
        sharedTransitionScope: SharedTransitionScope?,
        animatedVisibilityScope: AnimatedVisibilityScope?
    ): Modifier {
        if (sharedTransitionScope == null || animatedVisibilityScope == null || songId.isBlank()) {
            return this
        }
        return with(sharedTransitionScope) {
            this@sharedPlayerTitle.sharedBounds(
                sharedContentState = rememberSharedContentState(key = titleKey(songId)),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = boundsTransform
            )
        }
    }

    @Composable
    fun Modifier.sharedPlayerArtist(
        songId: String,
        sharedTransitionScope: SharedTransitionScope?,
        animatedVisibilityScope: AnimatedVisibilityScope?
    ): Modifier {
        if (sharedTransitionScope == null || animatedVisibilityScope == null || songId.isBlank()) {
            return this
        }
        return with(sharedTransitionScope) {
            this@sharedPlayerArtist.sharedBounds(
                sharedContentState = rememberSharedContentState(key = artistKey(songId)),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = boundsTransform
            )
        }
    }
}
