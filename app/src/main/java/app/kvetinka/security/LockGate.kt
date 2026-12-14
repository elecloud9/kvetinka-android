package app.kvetinka.security

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import app.kvetinka.R
import app.kvetinka.ui.KCard

/** Shows [content] only when Kvetinka is unlocked; otherwise a lock screen that asks for the phone's unlock. */
@Composable
fun LockGate(content: @Composable () -> Unit) {
    if (!AppLock.locked) { content(); return }
    val activity = LocalContext.current as? FragmentActivity
    LaunchedEffect(Unit) { activity?.let { AppLock.prompt(it, "Unlock Kvetinka") } }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(painterResource(R.mipmap.ic_launcher_foreground), contentDescription = null, modifier = Modifier.size(140.dp))
            Text("Kvetinka is locked", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text(
                "Unlock with your fingerprint, face or screen lock.",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = { activity?.let { AppLock.prompt(it, "Unlock Kvetinka") } }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("Unlock")
            }
        }
    }
}

/** Settings row: turn the app lock on or off (asks for the phone's unlock first). */
@Composable
fun AppLockSetting() {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val available = AppLock.available(context)
    KCard(
        "Lock Kvetinka",
        if (available) "Ask for your fingerprint, face or screen lock when opening the app."
        else "Set up a screen lock on your phone first (Settings › Lock screen).",
        trailing = {
            Switch(
                checked = AppLock.enabled,
                enabled = available,
                onCheckedChange = { on ->
                    // Confirm it's really you before changing the lock either way.
                    activity?.let { a -> AppLock.prompt(a, if (on) "Turn on app lock" else "Turn off app lock") { ok -> if (ok) AppLock.setEnabled(context, on) } }
                },
            )
        },
    )
}
