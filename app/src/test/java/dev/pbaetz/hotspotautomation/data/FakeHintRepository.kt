package dev.pbaetz.hotspotautomation.data

import kotlinx.coroutines.flow.MutableStateFlow

class FakeHintRepository : HintRepository {
    override val autoTurnOffHintDismissed = MutableStateFlow(false)

    override suspend fun dismissAutoTurnOffHint() {
        autoTurnOffHintDismissed.value = true
    }
}
