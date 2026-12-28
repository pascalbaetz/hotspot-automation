package dev.pbaetz.hotspotautomation

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pbaetz.hotspotautomation.domain.PhoneClock
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class AndroidPhoneClock @Inject constructor(@param:ApplicationContext private val context: Context) : PhoneClock {
    override fun now(): Instant = Instant.fromEpochMilliseconds(System.currentTimeMillis())

    // Unlike uptime, this also counts while the phone sleeps.
    override fun sinceBoot(): Duration = SystemClock.elapsedRealtime().milliseconds

    override fun bootCount(): Int = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
}
