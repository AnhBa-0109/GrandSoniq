package ntu.ntth.grandsoniq

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import ntu.ntth.grandsoniq.integration.widget.WidgetSyncManager
import javax.inject.Inject

@HiltAndroidApp
class GrandSoniqApp : Application() {

    @Inject
    lateinit var widgetSyncManager: WidgetSyncManager

    override fun onCreate() {
        super.onCreate()
        widgetSyncManager.startObserving()
    }
}
