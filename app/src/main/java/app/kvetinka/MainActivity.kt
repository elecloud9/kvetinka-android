package app.kvetinka

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.kvetinka.ui.KvetinkaApp
import app.kvetinka.ui.theme.KvetinkaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = (application as KvetinkaApplication).repository
        setContent {
            KvetinkaTheme { KvetinkaApp(repo) }
        }
    }
}
