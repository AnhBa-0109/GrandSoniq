package ntu.ntth.grandsoniq.feature.player.service

import android.content.ComponentName
import android.view.SurfaceView
import android.view.ViewGroup
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.content.Context
import ntu.ntth.grandsoniq.GrandSoniqApp
import ntu.ntth.grandsoniq.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class DemoAdPlaybackTest {
    @Test
    fun cloudClipReachesReadyAndReportsVideoThroughTheRealSession() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val app = context as GrandSoniqApp
            lateinit var bridge: Media3PlaybackBridge
            lateinit var future: com.google.common.util.concurrent.ListenableFuture<MediaController>
            instrumentation.runOnMainSync {
                bridge = Media3PlaybackBridge(context, app.audioEngineHost, app.appLocaleManager)
                bridge.ensureConnected()
                future = MediaController.Builder(
                    context, SessionToken(context, ComponentName(context, PlaybackService::class.java))
                ).buildAsync()
            }
            val controller = future.get(15, TimeUnit.SECONDS)
            var surface: SurfaceView? = null
            try {
                Thread.sleep(1_000)
                scenario.onActivity { activity ->
                    val videoSurface = SurfaceView(activity)
                    surface = videoSurface
                    activity.addContentView(videoSurface, ViewGroup.LayoutParams(300, 500))
                    bridge.attachDemoAdVideo(videoSurface)
                }
                instrumentation.runOnMainSync {
                    assertTrue("The real bridge rejected the demo clip", bridge.loadAndPlayDemoAd())
                }
                val deadline = System.currentTimeMillis() + 25_000
                var ready = false
                while (!ready && System.currentTimeMillis() < deadline) {
                    instrumentation.runOnMainSync {
                        assertEquals(null, controller.playerError)
                        ready = controller.currentMediaItem?.mediaId == "grandsoniq:demo-ad" &&
                            controller.playbackState == Player.STATE_READY &&
                            controller.videoSize.width > 0 && controller.videoSize.height > 0
                    }
                    if (!ready) Thread.sleep(100)
                }
                assertTrue("The clip did not reach READY with a video track", ready)
                var positionBeforeDetach = 0L
                instrumentation.runOnMainSync {
                    positionBeforeDetach = controller.currentPosition
                    surface?.let(bridge::detachDemoAdVideo)
                }
                Thread.sleep(750)
                instrumentation.runOnMainSync {
                    assertTrue("Audio stopped after detaching video", controller.isPlaying)
                    assertTrue(controller.currentPosition > positionBeforeDetach)
                    surface?.let(bridge::attachDemoAdVideo)
                }
            } finally {
                instrumentation.runOnMainSync {
                    surface?.let(bridge::detachDemoAdVideo)
                    bridge.stop()
                    controller.release()
                }
            }
        }
    }
}
