package app.kvetinka.ui.recipe

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import app.kvetinka.assistant.HelperBubble
import androidx.compose.foundation.layout.fillMaxSize
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.kvetinka.KvetinkaApplication
import app.kvetinka.ui.theme.KvetinkaTheme

/**
 * The recipe takes over the whole phone: system bars hidden (swipe from an edge to see them),
 * screen kept awake while you cook.
 */
class RecipeActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val saveId = intent.getLongExtra(EXTRA_SAVE_ID, -1)
        val askName = intent.getBooleanExtra(EXTRA_ASK_NAME, false) && savedInstanceState == null
        val repo = (application as KvetinkaApplication).repository
        setContent {
            KvetinkaTheme {
                app.kvetinka.security.LockGate {
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                        RecipeScreen(repo, saveId, askName = askName, onClose = { finish() })
                        HelperBubble()
                    }
                }
            }
        }
    }

    companion object {
        private const val EXTRA_SAVE_ID = "save_id"
        private const val EXTRA_ASK_NAME = "ask_name"
        /** [askName]: a brand-new save, so ask what it's called first. */
        fun open(context: Context, saveId: Long, askName: Boolean = false) =
            context.startActivity(
                Intent(context, RecipeActivity::class.java).putExtra(EXTRA_SAVE_ID, saveId).putExtra(EXTRA_ASK_NAME, askName)
                    .apply { if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            )
    }
}
