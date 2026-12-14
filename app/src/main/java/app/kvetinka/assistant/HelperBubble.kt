package app.kvetinka.assistant

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** The recipe that's open, as plain text, so the helper can answer about it. */
object HelperContext { var recipe by mutableStateOf<String?>(null) }

/** Chat kept while the app is open (not saved). */
private object HelperChat { val turns = mutableStateListOf<ChatTurn>() }

/** A small 🌻 bubble you can drag anywhere; tap it to ask the kitchen helper. */
@Composable
fun BoxScope.HelperBubble() {
    val context = LocalContext.current
    val prefs = remember { HelperPrefs(context) }
    if (!prefs.showBubble) return
    var open by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    var dx by remember { mutableStateOf(0f) }
    var dy by remember { mutableStateOf(0f) }
    Surface(
        onClick = { open = true },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .navigationBarsPadding()
            .padding(end = 14.dp, bottom = 96.dp)
            .offset { IntOffset(dx.roundToInt(), dy.roundToInt()) }
            .pointerInput(Unit) { detectDragGestures { _, d -> dx += d.x; dy += d.y } }
            .shadow(8.dp, CircleShape)
            .size(52.dp),
    ) {
        Box(contentAlignment = Alignment.Center) { Text("🌻", style = MaterialTheme.typography.headlineSmall) }
    }
    if (open) HelperSheet(prefs, HelperContext.recipe) { open = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HelperSheet(prefs: HelperPrefs, recipe: String?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val turns = HelperChat.turns
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    LaunchedEffect(turns.size, busy) { if (turns.isNotEmpty()) list.animateScrollToItem(turns.size - 1 + if (busy) 1 else 0) }

    fun send(q: String) {
        val question = q.trim(); if (question.isEmpty() || busy) return
        turns += ChatTurn(true, question); text = ""; busy = true
        scope.launch {
            val reply = runCatching { Gemini.ask(prefs, turns.toList(), recipe) }
                .getOrElse { it.message ?: "Something went wrong." }
            turns += ChatTurn(false, reply); busy = false
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).imePadding().navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🌻 Kitchen helper", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (turns.isNotEmpty()) TextButton(onClick = { turns.clear() }) { Text("Clear") }
            }
            if (prefs.apiKey.isBlank()) {
                Text(
                    "The helper uses Google's Gemini with your own free key. Get one in a minute at Google AI Studio, " +
                        "then paste it in Settings › Kitchen helper. On the free tier Google may use your questions to improve its products, " +
                        "so don't type anything private.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")))
                }) { Text("Get a free key ›") }
            } else {
                if (recipe != null) Text("Knows the recipe you have open.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 380.dp), state = list, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(turns) { t ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (t.fromUser) Arrangement.End else Arrangement.Start) {
                            Text(
                                t.text,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier
                                    .background(
                                        if (t.fromUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                        RoundedCornerShape(14.dp),
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                    if (busy) item { Text("…thinking", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                val quick = if (recipe != null) listOf(
                    "What can I swap if I'm missing something?",
                    "Tidy up this recipe",
                    "Make it for 6",
                    "How do I make this in the air fryer?",
                    "Translate this to Slovak",
                ) else listOf(
                    "What can I cook with eggs, spinach and cheese?",
                    "Substitute for buttermilk?",
                    "How long to boil an egg soft?",
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    quick.forEach { q -> app.kvetinka.ui.KChip(q, false, { send(q) }) }
                }
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    placeholder = { Text("Ask anything about cooking") },
                    trailingIcon = { TextButton(onClick = { send(text) }, enabled = !busy) { Text("Send") } },
                    modifier = Modifier.fillMaxWidth(), maxLines = 4,
                )
            }
            Box(Modifier.size(8.dp))
        }
    }
}
