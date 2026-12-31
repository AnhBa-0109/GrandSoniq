package ntu.ntth.grandsoniq.integration.widget

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ntu.ntth.grandsoniq.MainActivity
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.feature.player.service.PlaybackService
import ntu.ntth.grandsoniq.feature.social.data.LIVE_JAM_HOST_TIMEOUT_MS
import ntu.ntth.grandsoniq.feature.social.data.LiveJamRoom

object LiveJamNotificationManager {

    private const val CHANNEL_ID = "grandsoniq_live_jam"
    private const val NOTIFICATION_ID = 3101
    private const val ONGOING_NOTIFICATION_ID = 3104
    internal const val RESUME_ROUTE_PREFIX = "resume-livejam/"
    internal const val ACTION_DISMISS_ONGOING = "ntu.ntth.grandsoniq.action.DISMISS_LIVE_JAM_NOTIFICATION"
    internal const val EXTRA_ROOM_ID = "live_jam_room_id"

    internal var dismissedOngoingRoomId: String? = null

    internal fun showOngoingRoom(context: Context, room: LiveJamRoom, listeningAlong: Boolean) {
        if (dismissedOngoingRoomId == room.roomId) return
        val timeoutMs = liveJamNotificationTimeoutMs(room.hostLastSeenMs, System.currentTimeMillis())
        if (timeoutMs == 0L) {
            dismissOngoingRoom(context)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        ensureChannel(context)
        val route = RESUME_ROUTE_PREFIX + room.roomId
        val openIntent = Intent(context, MainActivity::class.java).setAction(route).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(PlaybackService.EXTRA_WIDGET_DESTINATION, route)
        }
        val openRoom = PendingIntent.getActivity(
            context,
            ONGOING_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val dismissRoom = PendingIntent.getBroadcast(
            context,
            ONGOING_NOTIFICATION_ID,
            Intent(context, LiveJamActionReceiver::class.java)
                .setAction(ACTION_DISMISS_ONGOING)
                .setData(android.net.Uri.fromParts("grandsoniq-livejam", room.roomId, null))
                .putExtra(EXTRA_ROOM_ID, room.roomId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = if (listeningAlong && room.trackTitle.isNotBlank()) {
            context.getString(R.string.live_jam_notification_listening, room.trackTitle)
        } else {
            context.getString(R.string.live_jam_notification_in_room)
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_live_jam_notification)
            .setContentTitle(
                if (room.title.isBlank()) context.getString(R.string.widget_live_jam_channel_name)
                else context.getString(R.string.live_jam_notification_title, room.title)
            )
            .setContentText(body)
            .setContentIntent(openRoom)
            .setDeleteIntent(dismissRoom)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setTimeoutAfter(timeoutMs)
            .addAction(0, context.getString(R.string.live_jam_notification_open), openRoom)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA && listeningAlong) {
            builder.setRequestPromotedOngoing(true)
        }
        NotificationManagerCompat.from(context).notify(ONGOING_NOTIFICATION_ID, builder.build())
    }

    internal fun dismissOngoingRoom(context: Context) {
        NotificationManagerCompat.from(context).cancel(ONGOING_NOTIFICATION_ID)
    }

    const val ACTION_LIVE_JAM_REACTION = "ntu.ntth.grandsoniq.action.LIVE_JAM_REACTION"
    const val ACTION_LIVE_JAM_LEAVE = "ntu.ntth.grandsoniq.action.LIVE_JAM_LEAVE"

    fun showDevelopingNotification(
        context: Context,
        roomName: String = context.getString(R.string.widget_live_jam_room_developing),
        songTitle: String = context.getString(R.string.widget_developing_badge),
        participantCountText: String = context.getString(R.string.widget_developing_badge)
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        ensureChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(PlaybackService.EXTRA_WIDGET_DESTINATION, WidgetDeepLinks.DEST_FRIENDS)
            putExtra(
                PlaybackService.EXTRA_WIDGET_NOTICE,
                context.getString(R.string.widget_live_jam_developing_notice)
            )
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            3100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val reactionPendingIntent = PendingIntent.getBroadcast(
            context,
            3102,
            Intent(context, LiveJamActionReceiver::class.java).setAction(ACTION_LIVE_JAM_REACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val leavePendingIntent = PendingIntent.getBroadcast(
            context,
            3103,
            Intent(context, LiveJamActionReceiver::class.java).setAction(ACTION_LIVE_JAM_LEAVE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val expandedBody = context.getString(
            R.string.widget_live_jam_expanded_body,
            songTitle,
            participantCountText
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.logo)
            .setContentTitle(roomName)
            .setContentText(context.getString(R.string.widget_live_jam_summary_developing))
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedBody))
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .addAction(
                0,
                context.getString(R.string.widget_live_jam_action_reaction),
                reactionPendingIntent
            )
            .addAction(
                0,
                context.getString(R.string.widget_live_jam_action_leave),
                leavePendingIntent
            )
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    fun dismiss(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.widget_live_jam_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)
        }
    }
}

internal fun liveJamNotificationTimeoutMs(hostLastSeenMs: Long?, nowMs: Long): Long {
    val lastSeen = hostLastSeenMs ?: return 0L
    return (LIVE_JAM_HOST_TIMEOUT_MS - (nowMs - lastSeen).coerceAtLeast(0L)).coerceAtLeast(0L)
}

class LiveJamActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            LiveJamNotificationManager.ACTION_DISMISS_ONGOING -> {
                LiveJamNotificationManager.dismissedOngoingRoomId =
                    intent.getStringExtra(LiveJamNotificationManager.EXTRA_ROOM_ID)
            }
            LiveJamNotificationManager.ACTION_LIVE_JAM_LEAVE -> {
                LiveJamNotificationManager.dismiss(context)
            }
            LiveJamNotificationManager.ACTION_LIVE_JAM_REACTION -> {
                val launch = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(PlaybackService.EXTRA_WIDGET_DESTINATION, WidgetDeepLinks.DEST_FRIENDS)
                    putExtra(
                        PlaybackService.EXTRA_WIDGET_NOTICE,
                        context.getString(R.string.widget_live_jam_reaction_developing_notice)
                    )
                }
                context.startActivity(launch)
            }
        }
    }
}
