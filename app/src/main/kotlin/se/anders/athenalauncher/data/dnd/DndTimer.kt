package se.anders.athenalauncher.data.dnd

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** Schedules the end of a timed Do Not Disturb. */
interface DndAlarm {
    /** True when the system lets Athena schedule alarms that fire on time. */
    val isExact: Boolean

    fun schedule(endMillis: Long)
    fun cancel()
}

/**
 * Wakes the app to end a timed Do Not Disturb. With the optional "alarms and reminders" access the alarm is exact;
 * without it Android may deliver it late, by up to about three quarters of the timer's length (measured: a
 * 2-minute timer ended about 90 s late). [DndController.reconcile] also runs on every start and resume.
 */
class DndTimer(context: Context) : DndAlarm {
    private val appContext = context.applicationContext
    private val alarms = appContext.getSystemService(AlarmManager::class.java)

    private fun pendingIntent(): PendingIntent = PendingIntent.getBroadcast(
        appContext,
        0,
        Intent(appContext, DndTimerReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    override val isExact: Boolean get() = alarms.canScheduleExactAlarms()

    override fun schedule(endMillis: Long) {
        val pending = pendingIntent()
        if (isExact) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endMillis, pending)
                return
            } catch (_: SecurityException) {
                // Access was withdrawn between the check and the call: fall back to an approximate alarm.
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endMillis, pending)
    }

    override fun cancel() = alarms.cancel(pendingIntent())
}
