package app.kvetinka

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.compose.runtime.DisposableEffect
import app.kvetinka.ui.theme.LocalIsDark
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.kvetinka.ui.KvetinkaApp
import app.kvetinka.ui.theme.KvetinkaTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = (application as KvetinkaApplication).repository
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
                app.kvetinka.ui.PhotoCaptureHost { app.kvetinka.security.LockGate { KvetinkaApp(repo) } }
            }
        }
    }
}
