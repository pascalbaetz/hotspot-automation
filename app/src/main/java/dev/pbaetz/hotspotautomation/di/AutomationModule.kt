package dev.pbaetz.hotspotautomation.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.pbaetz.hotspotautomation.AndroidPhoneCalendar
import dev.pbaetz.hotspotautomation.AndroidPhoneClock
import dev.pbaetz.hotspotautomation.alarm.AndroidReminderAlarm
import dev.pbaetz.hotspotautomation.bluetooth.BluetoothDeviceConnections
import dev.pbaetz.hotspotautomation.data.DeviceRepository
import dev.pbaetz.hotspotautomation.data.ReminderRepository
import dev.pbaetz.hotspotautomation.data.SessionHistoryRepository
import dev.pbaetz.hotspotautomation.domain.HotspotAutomation
import dev.pbaetz.hotspotautomation.domain.Reminders
import dev.pbaetz.hotspotautomation.hotspot.AccessibilityHotspotController
import dev.pbaetz.hotspotautomation.hotspot.AndroidPrerequisites
import dev.pbaetz.hotspotautomation.notification.AndroidNotifier
import dev.pbaetz.hotspotautomation.notification.AndroidReminderNotifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@Module
@InstallIn(SingletonComponent::class)
object AutomationModule {
    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    fun provideHotspotAutomation(
        hotspot: AccessibilityHotspotController,
        notifier: AndroidNotifier,
        deviceRepository: DeviceRepository,
        history: SessionHistoryRepository,
        connections: BluetoothDeviceConnections,
        prerequisites: AndroidPrerequisites,
        clock: AndroidPhoneClock,
        @ApplicationScope scope: CoroutineScope
    ): HotspotAutomation =
        HotspotAutomation(hotspot, notifier, deviceRepository, history, connections, prerequisites, clock, scope)

    // One instance, so that changes from different places wait for each other.
    @Provides
    @Singleton
    fun provideReminders(
        repository: ReminderRepository,
        notifier: AndroidReminderNotifier,
        alarm: AndroidReminderAlarm,
        clock: AndroidPhoneClock,
        calendar: AndroidPhoneCalendar,
        deviceRepository: DeviceRepository,
        @ApplicationScope scope: CoroutineScope
    ): Reminders = Reminders(repository, notifier, alarm, clock, calendar, deviceRepository, scope)
}
