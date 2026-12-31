package ntu.ntth.grandsoniq.feature.social

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.feature.social.data.LiveJamRoom
import ntu.ntth.grandsoniq.integration.widget.LiveJamNotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LiveJamNotificationTest {
    @Test
    fun ongoingRoomPostsAReopenActionAndRequestsPromotionOnlyWhileListening() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            assumeTrue(
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            )
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        assumeTrue(manager.areNotificationsEnabled())
        val room = LiveJamRoom(
            roomId = "notification-test",
            hostId = "host",
            title = "Test room",
            isPlaying = true,
            trackTitle = "Test track",
            hostLastSeenMs = System.currentTimeMillis()
        )
        fun awaitNotification(check: (Notification) -> Boolean): Notification {
            repeat(30) {
                manager.activeNotifications
                    .map { it.notification }
                    .firstOrNull { it.smallIcon.resId == R.drawable.ic_live_jam_notification && check(it) }
                    ?.let { return it }
                Thread.sleep(100L)
            }
            throw AssertionError("Live Jam notification was not posted")
        }

        try {
            LiveJamNotificationManager.showOngoingRoom(context, room, listeningAlong = true)
            val listeningText = context.getString(R.string.live_jam_notification_listening, room.trackTitle)
            val playing = awaitNotification { it.extras.getCharSequence(Notification.EXTRA_TEXT) == listeningText }
            assertTrue(playing.flags and Notification.FLAG_ONGOING_EVENT != 0)
            assertNotNull(playing.contentIntent)
            assertEquals(context.getString(R.string.live_jam_notification_open), playing.actions.single().title)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                assertTrue(playing.hasPromotableCharacteristics())
            }

            LiveJamNotificationManager.showOngoingRoom(context, room, listeningAlong = false)
            val idleText = context.getString(R.string.live_jam_notification_in_room)
            val paused = awaitNotification { it.extras.getCharSequence(Notification.EXTRA_TEXT) == idleText }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                assertFalse(paused.hasPromotableCharacteristics())
            }
        } finally {
            LiveJamNotificationManager.dismissOngoingRoom(context)
        }
    }
}
