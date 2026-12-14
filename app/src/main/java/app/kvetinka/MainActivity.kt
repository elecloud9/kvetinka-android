package app.kvetinka

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.compose.runtime.DisposableEffect
import app.kvetinka.ui.theme.LocalIsDark
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import app.kvetinka.assistant.HelperBubble
import androidx.compose.foundation.layout.fillMaxSize
import androidx.activity.enableEdgeToEdge
import app.kvetinka.ui.KvetinkaApp
import app.kvetinka.ui.theme.KvetinkaTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = (application as KvetinkaApplication).repository
        handle(intent)
        setContent {
            KvetinkaTheme {
                // Status and navigation bar icons follow the in-app theme, not just the phone's.
                val dark = LocalIsDark.current
                DisposableEffect(dark) {
                    enableEdgeToEdge(
                        statusBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                            else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                        navigationBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                            else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    )
                    onDispose { }
                }
                app.kvetinka.ui.PhotoCaptureHost {
                    app.kvetinka.security.LockGate {
                        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                            KvetinkaApp(repo)
                            HelperBubble()
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: android.content.Intent?) {
        if (intent?.getBooleanExtra(app.kvetinka.reminders.ReminderReceiver.EXTRA_OPEN_CALENDAR, false) == true) {
            app.kvetinka.ui.AppNav.openCalendar = true
        }
    }
}
