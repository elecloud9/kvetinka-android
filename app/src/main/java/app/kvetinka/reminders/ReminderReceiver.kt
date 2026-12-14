package app.kvetinka.reminders

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import app.kvetinka.KvetinkaApplication
import app.kvetinka.MainActivity
import app.kvetinka.ui.recipe.RecipeActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Shows a due reminder, then sets the alarm for the next repeat. Also re-arms every reminder after a restart. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as KvetinkaApplication
        val done = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = app.repository.reminders
                if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                    dao.allOnce().forEach { ReminderScheduler.schedule(context, it) }
                    return@launch
                }
                val r = dao.get(intent.getLongExtra(ReminderScheduler.EXTRA_ID, -1)) ?: return@launch
                val linked = r.saveId?.let { app.repository.saves.get(it) }
                val open = if (linked != null) {
                    Intent(context, RecipeActivity::class.java).putExtra("save_id", linked.id)
                } else Intent(context, MainActivity::class.java).putExtra(EXTRA_OPEN_CALENDAR, true)
                val pi = PendingIntent.getActivity(
                    context, (r.id % Int.MAX_VALUE).toInt(),
                    open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val text = listOfNotNull(linked?.title, r.notes?.takeIf { it.isNotBlank() }).joinToString(" · ")
                val n = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_popup_reminder)
                    .setContentTitle(r.title)
                    .setContentText(text.ifBlank { "Kvetinka reminder" })
                    .setStyle(NotificationCompat.BigTextStyle().bigText(text.ifBlank { "Kvetinka reminder" }))
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(pi)
                    .build()
                runCatching { context.getSystemService(NotificationManager::class.java).notify(50_000 + r.id.toInt(), n) }
                ReminderScheduler.schedule(context, r, now = System.currentTimeMillis() + 1000)
            } finally {
                done.finish()
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_CALENDAR = "open_calendar"
    }
}
