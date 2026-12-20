package dev.pbaetz.hotspotautomation

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class HotspotAutomationApp : Application() {
    @Inject lateinit var gracePeriodWakeLock: GracePeriodWakeLock

    override fun onCreate() {
        super.onCreate()
        gracePeriodWakeLock.start()
    }
}
