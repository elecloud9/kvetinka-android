package app.kvetinka.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.kvetinka.BuildConfig
import kotlinx.coroutines.launch

/** Settings: "Check for updates", then download and install in one tap. */
@Composable
fun UpdateCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("You have version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}).") }
    var available by remember { mutableStateOf<Updater.Release?>(UpdateState.available) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun installNow(r: Updater.Release) {
        if (!Updater.canInstall(context)) {
            status = "Allow Kvetinka to install updates, then come back and tap Update again."
            Updater.openInstallPermission(context); return
        }
        busy = true; progress = 0f; status = "Downloading ${r.versionName}…"
        scope.launch {
            val apk = Updater.download(context, r) { progress = it }
            busy = false; progress = null
            if (apk == null) status = "The download didn't finish. Check your connection and try again."
            else { status = "Follow Android's prompt to install ${r.versionName}."; Updater.install(context, apk) }
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        progress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
        val r = available
        if (r != null) {
            Button(onClick = { installNow(r) }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("Update to ${r.versionName}")
            }
        } else {
            OutlinedButton(
                onClick = {
                    busy = true; status = "Checking…"
                    scope.launch {
                        when (val c = Updater.check(context)) {
                            is Updater.Check.Available -> { available = c.release; UpdateState.available = c.release; status = "Version ${c.release.versionName} is ready." }
                            Updater.Check.UpToDate -> status = "You're up to date (${BuildConfig.VERSION_NAME})."
                            is Updater.Check.Failed -> status = "Couldn't check: ${c.reason}."
                        }
                        busy = false
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Check for updates") }
        }
    }
}

/** A newer version found by the automatic check, shared with Settings. */
object UpdateState {
    var available by mutableStateOf<Updater.Release?>(null)
}
