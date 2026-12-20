package dev.pbaetz.hotspotautomation.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Singleton
class DefaultHintRepository @Inject constructor(private val dataStore: DataStore<Preferences>) : HintRepository {
    override val autoTurnOffHintDismissed: Flow<Boolean> = dataStore.data
        .map { preferences -> preferences[AUTO_TURN_OFF_HINT_DISMISSED] ?: false }
        .distinctUntilChanged()

    override suspend fun dismissAutoTurnOffHint() {
        dataStore.edit { preferences -> preferences[AUTO_TURN_OFF_HINT_DISMISSED] = true }
    }

    private companion object {
        val AUTO_TURN_OFF_HINT_DISMISSED = booleanPreferencesKey("auto_turn_off_hint_dismissed")
    }
}
