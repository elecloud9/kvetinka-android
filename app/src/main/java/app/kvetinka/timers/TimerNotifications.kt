package app.kvetinka.timers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

/**
 * A live countdown in the notification shade (and on Samsung's Now Bar / lock screen) for each
 * running timer, so you can see it after leaving the app. The system ticks the clock itself.
 */
object TimerNotifications {
    private const val CHANNEL = "timer_countdown"
    const val ACTION_STOP = "app.kvetinka.timers.STOP"

    fun createChannel(context: Context) {
        val ch = NotificationChannel(CHANNEL, "Running timers", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Shows how long is left on each timer"
            setShowBadge(false)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    fun openAppIntent(context: Context): PendingIntent {
        // Brings Kvetinka back as you left it, recipe included.
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)!!
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return PendingIntent.getActivity(context, 1, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    fun show(context: Context, t: KitchenTimer) {
        val stop = PendingIntent.getBroadcast(
            context, 5000 + t.id,
            Intent(context, TimerAlarmReceiver::class.java).setAction(ACTION_STOP).putExtra(KitchenTimers.EXTRA_ID, t.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(t.label)
            .setContentText(if (t.isShort) "🥚 Egg timer" else "⏲ Timer")
            .setWhen(t.endsAtMillis)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent(context))
            .addAction(0, "Stop", stop)
            .build()
        runCatching { context.getSystemService(NotificationManager::class.java).notify(2000 + t.id, n) }
    }

    fun hide(context: Context, id: Int) {
        context.getSystemService(NotificationManager::class.java).cancel(2000 + id)
    }
}
