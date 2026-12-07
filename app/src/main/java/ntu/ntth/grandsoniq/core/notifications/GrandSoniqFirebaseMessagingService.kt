package ntu.ntth.grandsoniq.core.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Nhận token mới và thông điệp Push từ Firebase Cloud Messaging (FCM).
 */
@AndroidEntryPoint
class GrandSoniqFirebaseMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var tokenManager: FcmTokenManager

    @Inject
    lateinit var notificationManager: GrandSoniqNotificationManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        serviceScope.launch {
            tokenManager.onNewToken(token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        serviceScope.launch {
            notificationManager.handleIncomingMessage(
                data = message.data,
                fallbackTitle = message.notification?.title,
                fallbackBody = message.notification?.body
            )
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
