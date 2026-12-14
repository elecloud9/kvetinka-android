package app.kvetinka.assistant

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

/** Settings › Kitchen helper: your free Gemini key and the floating 🌻 bubble. */
@Composable
fun HelperSettings() {
    val context = LocalContext.current
    val prefs = remember { HelperPrefs(context) }
    var key by remember { mutableStateOf(prefs.apiKey) }
    var bubble by remember { mutableStateOf(prefs.showBubble) }
    var saved by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Show the 🌻 helper bubble", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Switch(bubble, { bubble = it; prefs.showBubble = it })
        }
        OutlinedTextField(
            value = key, onValueChange = { key = it; saved = false }, singleLine = true,
            label = { Text("Your free Gemini API key") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Row {
            TextButton(onClick = { prefs.apiKey = key; saved = true }) { Text(if (saved) "✓ Saved" else "Save key") }
            TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))) }) {
                Text("Get a free key ›")
            }
        }
        Text(
            "The key stays on this phone. When you ask the helper, your question and the open recipe go to Google's Gemini. " +
                "On the free tier Google may use them to improve its products, so don't type anything private. Needs internet.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
