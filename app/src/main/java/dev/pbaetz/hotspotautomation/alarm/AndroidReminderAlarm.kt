package dev.pbaetz.hotspotautomation.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pbaetz.hotspotautomation.domain.ReminderAlarm
import javax.inject.Inject
import kotlin.time.Instant

/**
 * An inexact alarm, which needs no permission. Android may delay it, but also lets it go off while the
 * phone is idle.
 */
class AndroidReminderAlarm @Inject constructor(@param:ApplicationContext private val context: Context) :
    ReminderAlarm {
    private val manager = context.getSystemService(AlarmManager::class.java)

    override fun setFor(time: Instant) =
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time.toEpochMilliseconds(), pendingIntent())

    override fun cancel() = manager.cancel(pendingIntent())

    /** Always the same one, so that setting the alarm again replaces it. */
    private fun pendingIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_ALARM),
        PendingIntent.FLAG_IMMUTABLE
    )
}
