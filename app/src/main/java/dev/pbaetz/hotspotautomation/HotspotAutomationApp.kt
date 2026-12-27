package dev.pbaetz.hotspotautomation

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import dev.pbaetz.hotspotautomation.di.ApplicationScope
import dev.pbaetz.hotspotautomation.domain.Reminders
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@HiltAndroidApp
class HotspotAutomationApp : Application() {
    @Inject lateinit var gracePeriodWakeLock: GracePeriodWakeLock

    @Inject lateinit var reminders: Reminders

    @Inject @ApplicationScope
    lateinit var scope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        gracePeriodWakeLock.start()
        // Android also drops the alarm when the user force-stops the app, and says nothing about it.
        scope.launch { reminders.refresh() }
    }
}
