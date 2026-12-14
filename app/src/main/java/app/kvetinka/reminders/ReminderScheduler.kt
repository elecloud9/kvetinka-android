package app.kvetinka.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.kvetinka.data.Reminder

/** Sets the phone alarm for each reminder's next time. Re-run after a change, after it rings, and after a restart. */
object ReminderScheduler {
    const val CHANNEL = "reminders"
    const val EXTRA_ID = "reminder_id"

    fun createChannel(context: Context) {
        val ch = NotificationChannel(CHANNEL, "Reminders", NotificationManager.IMPORTANCE_HIGH)
            .apply { description = "Calendar reminders you set in Kvetinka" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    private fun pending(context: Context, id: Long): PendingIntent = PendingIntent.getBroadcast(
        context, (id % Int.MAX_VALUE).toInt(),
        Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_ID, id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun schedule(context: Context, r: Reminder, now: Long = System.currentTimeMillis()) {
        val am = context.getSystemService(AlarmManager::class.java)
        val next = Recurrence.next(r.atMillis, Repeat.of(r.repeatRule), now)
        if (next == null) { am.cancel(pending(context, r.id)); return }
        val pi = pending(context, r.id)
        // Exact when allowed (it rings on the minute); otherwise Android may delay it a few minutes.
        if (android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
        }
    }

    fun cancel(context: Context, id: Long) =
        context.getSystemService(AlarmManager::class.java).cancel(pending(context, id))
}
