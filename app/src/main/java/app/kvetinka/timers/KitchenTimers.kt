package app.kvetinka.timers

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.compose.runtime.mutableStateListOf

/** One running kitchen timer, e.g. "Bake the loaf · 40 min". */
data class KitchenTimer(val id: Int, val label: String, val totalSeconds: Int, val endsAtMillis: Long) {
    fun remainingSeconds(now: Long = System.currentTimeMillis()) = ((endsAtMillis - now + 999) / 1000).toInt().coerceAtLeast(0)
    /** Short timers show as an egg timer, longer ones as a big digital clock. */
    val isShort get() = totalSeconds < 10 * 60
}

/**
 * Several timers can run at once. Each one sets a system alarm, so it rings even if you leave
 * the app or the screen turns off.
 */
object KitchenTimers {
    const val CHANNEL = "kitchen_timers"
    const val EXTRA_ID = "timer_id"
    const val EXTRA_LABEL = "timer_label"

    val running = mutableStateListOf<KitchenTimer>()
    private var nextId = 1

    fun start(context: Context, label: String, seconds: Int): KitchenTimer {
        val timer = KitchenTimer(nextId++, label, seconds, System.currentTimeMillis() + seconds * 1000L)
        running += timer
        TimerNotifications.show(context, timer)
        TimerBubble.refresh()
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = alarmIntent(context, timer)
        val canExact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (canExact) {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(timer.endsAtMillis, pi), pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timer.endsAtMillis, pi)
        }
        return timer
    }

    fun cancel(context: Context, timer: KitchenTimer) {
        running.removeAll { it.id == timer.id }
        context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context, timer))
        TimerNotifications.hide(context, timer.id)
        TimerBubble.refresh()
    }

    fun finished(context: Context, id: Int) {
        running.removeAll { it.id == id }
        TimerNotifications.hide(context, id)
        TimerBubble.refresh()
    }

    private fun alarmIntent(context: Context, t: KitchenTimer): PendingIntent =
        PendingIntent.getBroadcast(
            context, t.id,
            Intent(context, TimerAlarmReceiver::class.java).putExtra(EXTRA_ID, t.id).putExtra(EXTRA_LABEL, t.label),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "Kitchen timers", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Rings when a cooking timer is done"
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 300, 600, 300, 600)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun format(seconds: Int): String {
        val h = seconds / 3600; val m = (seconds % 3600) / 60; val s = seconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }
}
