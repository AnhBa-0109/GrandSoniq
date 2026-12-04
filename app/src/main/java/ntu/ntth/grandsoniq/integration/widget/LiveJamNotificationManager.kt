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

object LiveJamNotificationManager {

    private const val CHANNEL_ID = "grandsoniq_live_jam"
    private const val NOTIFICATION_ID = 3101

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

class LiveJamActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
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
