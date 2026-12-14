package app.kvetinka

import android.app.Application
import app.kvetinka.data.KvetinkaDatabase
import app.kvetinka.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class KvetinkaApplication : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var repository: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        app.kvetinka.ui.theme.ThemePrefs.load(this)
        app.kvetinka.units.UnitPrefs.load(this)
        app.kvetinka.data.ProfilePrefs.load(this)
        app.kvetinka.security.AppLock.load(this)
        app.kvetinka.timers.KitchenTimers.createChannel(this)
        app.kvetinka.timers.TimerNotifications.createChannel(this)
        app.kvetinka.reminders.ReminderScheduler.createChannel(this)
        app.kvetinka.timers.TimerBubble.load(this)
        app.kvetinka.ui.screens.Shops.load(this)
        repository = Repository(KvetinkaDatabase.create(this))
        appScope.launch { repository.seedIfEmpty() }
        // Automatic backup when you leave the app, if one is due.
        app.kvetinka.backup.Backup.load(this)
        androidx.lifecycle.ProcessLifecycleOwner.get().lifecycle.addObserver(object : androidx.lifecycle.DefaultLifecycleObserver {
            override fun onStop(owner: androidx.lifecycle.LifecycleOwner) {
                appScope.launch { app.kvetinka.backup.Backup.backUpIfDue(this@KvetinkaApplication) }
            }
        })
    }
}
