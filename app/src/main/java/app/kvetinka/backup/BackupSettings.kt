package app.kvetinka.backup

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.kvetinka.ui.KCard
import app.kvetinka.ui.KChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/** Settings › Backup: Google Drive or OneDrive, now or automatically, and restore on a new phone. */
@Composable
fun BackupSettings() {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { Backup.load(c) }
    var busy by remember { mutableStateOf(false) }
    var tutorial by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf<Uri?>(null) }

    fun run(uri: Uri?) = scope.launch {
        busy = true
        val err = withContext(Dispatchers.IO) { Backup.backUp(c, uri) }
        busy = false
        Toast.makeText(c, err?.let { "Backup didn't work: $it" } ?: "Backed up to ${Backup.placeName(Backup.target)} ✓", Toast.LENGTH_LONG).show()
    }

    val choose = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) { Backup.setTarget(c, uri); run(uri) }
    }
    val pickRestore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { Backup.looksValid(c, uri) }
            if (ok) restoring = uri else Toast.makeText(c, "That file isn't a Kvetinka backup.", Toast.LENGTH_LONG).show()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val where = Backup.placeName(Backup.target)
        val last = if (Backup.lastAt == 0L) "never" else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(Backup.lastAt))
        Text(
            if (Backup.target == null) "Not set up yet. Your recipes, photos, notes, sourdough and settings go into one file on your Drive or OneDrive."
            else "Saving to $where (${Backup.targetName ?: Backup.FILE_NAME}). Last backup: $last.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Backup.lastError?.let { Text("Last try didn't work: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        KCard(
            if (busy) "☁️  Backing up…" else "☁️  Back up now",
            if (Backup.target == null) "Pick Google Drive or OneDrive, then a folder, then Save." else "Updates the same file on $where.",
            onClick = { if (!busy) { if (Backup.target == null) choose.launch(Backup.FILE_NAME) else run(Backup.target) } },
        )
        if (Backup.target != null) {
            KCard("📁  Change where it's saved", "Choose another folder, or switch between Drive and OneDrive.", onClick = { choose.launch(Backup.FILE_NAME) })
        }
        Text("Automatic backup", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Backup.Auto.entries.forEach { a -> KChip(a.label, Backup.auto == a, { Backup.setAuto(c, a); if (a != Backup.Auto.OFF && Backup.target == null) choose.launch(Backup.FILE_NAME) }) }
        }
        if (Backup.auto != Backup.Auto.OFF) Text(
            "Kvetinka backs up when you close it, once ${Backup.auto.label.lowercase()}.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
        )
        KCard("♻️  Restore from a backup", "On a new or second phone: sign in to Drive or OneDrive with the same email, then pick kvetinka-backup.zip.", onClick = { pickRestore.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) })
        KCard("📖  How to link Google Drive or OneDrive", if (tutorial) null else "Step by step, about 2 minutes.", onClick = { tutorial = !tutorial })
        if (tutorial) Text(
            """
            Back up
            1. Make sure the Google Drive app (or OneDrive app) is on your phone and signed in with your email. Samsung phones usually have both.
            2. Tap ☁️ Back up now.
            3. In the screen that opens, tap ☰ (top left) and choose Drive or OneDrive.
            4. Open the folder you want, for example "My Drive", and tap Save.
            5. Set Automatic backup to Daily or Weekly. Kvetinka keeps updating that same file.

            Restore on a new or second phone
            1. Install Kvetinka and the Drive or OneDrive app.
            2. Sign in to Drive or OneDrive with the same email you used before. That is what links your backup to you.
            3. In Kvetinka, open Settings › Backup › ♻️ Restore from a backup.
            4. Tap ☰, choose Drive or OneDrive, and pick kvetinka-backup.zip.
            5. Confirm. Kvetinka restarts with all your recipes, photos and notes.

            Your Gemini key isn't included in the backup, so add it again in Settings › 🌻 Kitchen helper.
            """.trimIndent(),
            style = MaterialTheme.typography.bodyMedium,
        )
    }

    restoring?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoring = null },
            title = { Text("Restore this backup?") },
            text = { Text("Everything in Kvetinka on this phone is replaced with the backup, then the app restarts. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { restoring = null; scope.launch(Dispatchers.IO) { Backup.restore(c, uri) } }) {
                    Text("Restore", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { restoring = null }) { Text("Cancel") } },
        )
    }
}
