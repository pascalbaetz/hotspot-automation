package dev.pbaetz.hotspotautomation.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room3.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.pbaetz.hotspotautomation.data.AppDatabase
import dev.pbaetz.hotspotautomation.data.DefaultDeviceRepository
import dev.pbaetz.hotspotautomation.data.DefaultHintRepository
import dev.pbaetz.hotspotautomation.data.DefaultReminderRepository
import dev.pbaetz.hotspotautomation.data.DefaultSessionHistoryRepository
import dev.pbaetz.hotspotautomation.data.DeviceRepository
import dev.pbaetz.hotspotautomation.data.HintRepository
import dev.pbaetz.hotspotautomation.data.ReminderRepository
import dev.pbaetz.hotspotautomation.data.SessionHistoryRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
interface DataModule {
    @Binds
    fun bindDeviceRepository(repository: DefaultDeviceRepository): DeviceRepository

    @Binds
    fun bindHintRepository(repository: DefaultHintRepository): HintRepository

    @Binds
    fun bindSessionHistoryRepository(repository: DefaultSessionHistoryRepository): SessionHistoryRepository

    @Binds
    fun bindReminderRepository(repository: DefaultReminderRepository): ReminderRepository

    companion object {
        @Provides
        @Singleton
        fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
            PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }

        @Provides
        @Singleton
        fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
            Room.databaseBuilder<AppDatabase>(context, "app.db").build()
    }
}
