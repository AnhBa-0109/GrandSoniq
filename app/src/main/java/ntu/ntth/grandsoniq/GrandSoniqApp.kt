package ntu.ntth.grandsoniq

import android.app.Application
import com.facebook.FacebookSdk
import dagger.hilt.android.HiltAndroidApp
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.core.auth.PermissionDenialReason
import ntu.ntth.grandsoniq.feature.player.service.PlaybackController
import ntu.ntth.grandsoniq.integration.widget.WidgetSyncManager
import javax.inject.Inject

@HiltAndroidApp
class GrandSoniqApp : Application() {

    @Inject
    lateinit var widgetSyncManager: WidgetSyncManager

    @Inject
    lateinit var accessControlManager: AccessControlManager

    @Inject
    lateinit var playbackController: PlaybackController

    @Suppress("DEPRECATION")
    override fun onCreate() {
        super.onCreate()
        val appId = getString(R.string.facebook_app_id).trim()
        val clientToken = getString(R.string.facebook_client_token).trim()
        if (
            appId.isNotBlank() &&
            appId != "YOUR_FACEBOOK_APP_ID" &&
            clientToken.isNotBlank() &&
            clientToken != "YOUR_FACEBOOK_CLIENT_TOKEN" &&
            !FacebookSdk.isInitialized()
        ) {
            runCatching {
                FacebookSdk.setApplicationId(appId)
                FacebookSdk.setClientToken(clientToken)
                FacebookSdk.sdkInitialize(applicationContext)
            }
        }
        playbackController.songPermissionGate = accessControlManager::checkCanPlaySong
        playbackController.skipPermissionGate = accessControlManager::tryConsumeSkip
        playbackController.previewLimitMsProvider = accessControlManager::currentPreviewLimitMs
        playbackController.onPreviewLimitReached = { limitMs ->
            val secs = (limitMs / 1_000L).coerceAtLeast(1L)
            accessControlManager.reportDenial(
                PermissionCheckResult.Denied(
                    reason = PermissionDenialReason.PREVIEW_LIMIT_REACHED,
                    message = "Bạn đã nghe hết ${secs} giây nghe thử ở chế độ Khách. Đăng nhập tài khoản Free hoặc Premium để nghe trọn bài."
                )
            )
        }
        widgetSyncManager.startObserving()
    }
}
