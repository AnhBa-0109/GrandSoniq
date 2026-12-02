package ntu.ntth.grandsoniq

import android.app.Application
import com.facebook.FacebookSdk
import dagger.hilt.android.HiltAndroidApp
import ntu.ntth.grandsoniq.integration.widget.WidgetSyncManager
import javax.inject.Inject

@HiltAndroidApp
class GrandSoniqApp : Application() {

    @Inject
    lateinit var widgetSyncManager: WidgetSyncManager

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
        widgetSyncManager.startObserving()
    }
}
