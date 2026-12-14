package app.kvetinka.timers

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import app.kvetinka.MainActivity

/** Rings when a kitchen timer ends. */
class TimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(KitchenTimers.EXTRA_ID, 0)
        // "Stop" on the countdown notification.
        if (intent.action == TimerNotifications.ACTION_STOP) {
            KitchenTimers.running.firstOrNull { it.id == id }?.let { KitchenTimers.cancel(context, it) }
                ?: TimerNotifications.hide(context, id)
            return
        }
        val label = intent.getStringExtra(KitchenTimers.EXTRA_LABEL) ?: "Timer"
        KitchenTimers.finished(context, id)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, KitchenTimers.CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("⏰ Time's up")
            .setContentText(label)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        runCatching { context.getSystemService(NotificationManager::class.java).notify(1000 + id, n) }
    }
}
