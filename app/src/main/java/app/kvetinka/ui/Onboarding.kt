package app.kvetinka.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

/** First-run tour and one-time tips. Replay from Settings › Help. */
object Onboarding {
    private const val FILE = "kvetinka_settings"
    fun seen(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean("tour_seen", false)
    fun markSeen(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean("tour_seen", true).apply()

    /** True the first time only, for one-time hints such as "press and hold". */
    fun firstTime(c: Context, key: String): Boolean {
        val p = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        if (p.getBoolean("tip_$key", false)) return false
        p.edit().putBoolean("tip_$key", true).apply()
        return true
    }

    fun resetTips(c: Context) {
        val p = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        p.edit().apply { p.all.keys.filter { it.startsWith("tip_") }.forEach { remove(it) } }.putBoolean("tour_seen", false).apply()
    }
}

private data class TourCard(val emoji: String, val title: String, val body: String)

private val cards = listOf(
    TourCard("🔗", "Save from anywhere", "In Chrome, Facebook, Instagram or a screenshot, tap Share › Save to Kvetinka. Pick \"Extract recipe\" to keep the ingredients and method."),
    TourCard("📷", "Scan or snap", "Tap the red camera at the bottom to photograph a cookbook page or your food. Every photo lands in your Inbox and in Photos. Calendar 📅 and Settings ⚙ are in the row of chips on the Inbox."),
    TourCard("☝", "Press and hold to organise", "Press and hold a save to select it, tap others to add them, then Move · mark · delete: choose a category, To try, Tried or Favourite. Tap ☆ for a quick favourite."),
    TourCard("🍳", "Cook with big steps and timers", "Open a recipe and tap Cook step by step. Start a timer with one tap, hold the notes button to talk, and switch Metric or Imperial at the top."),
)

@Composable
fun OnboardingTour(onDone: () -> Unit) {
    val pager = rememberPagerState { cards.size }
    val scope = rememberCoroutineScope()
    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth().padding(20.dp)) {
            Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Eyebrow("Welcome to Kvetinka")
                HorizontalPager(pager, Modifier.fillMaxWidth().height(300.dp)) { i ->
                    val c = cards[i]
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
                        Text(c.emoji, fontSize = 56.sp)
                        Text(c.title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                        Text(c.body, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                    }
                }
                Text("${pager.currentPage + 1} / ${cards.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.size(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDone) { Text("Skip") }
                    Spacer(Modifier.weight(1f))
                    Button(onClick = {
                        if (pager.currentPage == cards.lastIndex) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    }) { Text(if (pager.currentPage == cards.lastIndex) "Start cooking" else "Next") }
                }
            }
        }
    }
}

/** A dismissible one-time tip card. */
@Composable
fun TipCard(text: String, onDismiss: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("💡  $text", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text("Got it") }
        }
    }
}
