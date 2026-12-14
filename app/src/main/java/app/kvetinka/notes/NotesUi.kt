package app.kvetinka.notes

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kvetinka.data.Note
import app.kvetinka.data.NoteKind
import app.kvetinka.data.Repository
import kotlinx.coroutines.launch
import java.io.File
import java.text.DateFormat
import java.util.Date

/**
 * One button for cooking notes: hold to record your voice, tap to type.
 * [stepPosition] ties the note to the method step you're on in cooking mode.
 */
@Composable
fun NoteButton(repo: Repository, saveId: Long, stepPosition: Int? = null, modifier: Modifier = Modifier, compact: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var typing by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf<Pair<VoiceRecorder, String>?>(null) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        Toast.makeText(context, if (ok) "Now hold the button and talk" else "Kvetinka needs the microphone for voice notes", Toast.LENGTH_SHORT).show()
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (recording != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primaryContainer,
        contentColor = if (recording != null) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = (if (compact) modifier.height(44.dp) else modifier.fillMaxWidth().height(60.dp)).pointerInput(saveId, stepPosition) {
            detectTapGestures(
                onTap = { typing = true },
                // Recording happens in onPress; this stops a long hold also counting as a tap.
                onLongPress = { },
                onPress = {
                    // Only a long hold records; a quick tap opens the text box instead.
                    val released = kotlinx.coroutines.withTimeoutOrNull(350) { tryAwaitRelease() }
                    if (released != null) return@detectTapGestures
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        askMic.launch(Manifest.permission.RECORD_AUDIO); tryAwaitRelease(); return@detectTapGestures
                    }
                    val path = "voice/note-${System.currentTimeMillis()}.wav"
                    val rec = VoiceRecorder(File(context.filesDir, path)).also { it.start() }
                    recording = rec to path
                    tryAwaitRelease()
                    val ms = rec.stop()
                    recording = null
                    if (ms < 700) { File(context.filesDir, path).delete(); return@detectTapGestures }
                    scope.launch {
                        repo.saves.insertNote(Note(saveId = saveId, kind = NoteKind.VOICE, filePath = path, stepPosition = stepPosition, durationMs = ms))
                    }
                },
            )
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Text(
                if (recording != null) (if (compact) "● Rec…" else "● Recording… let go to save")
                else if (compact) "🎙 ✎ Note" else "🎙 Hold to talk  ·  ✎ Tap to type",
                style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = if (compact) Modifier.padding(horizontal = 16.dp) else Modifier.fillMaxWidth(),
            )
        }
    }

    if (typing) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { typing = false },
            title = { Text(if (stepPosition != null) "Note for step ${stepPosition + 1}" else "Note for this recipe") },
            text = { OutlinedTextField(text, { text = it }, placeholder = { Text("Next time: less sugar, 5 min longer…") }, minLines = 3) },
            confirmButton = {
                TextButton(onClick = {
                    typing = false
                    if (text.isNotBlank()) scope.launch {
                        repo.saves.insertNote(Note(saveId = saveId, kind = NoteKind.TEXT, text = text.trim(), stepPosition = stepPosition))
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { typing = false }) { Text("Cancel") } },
        )
    }
}

/** "My notes" on the recipe: typed notes, and voice notes you can play or transcribe. */
@Composable
fun NotesList(repo: Repository, saveId: Long, onlyStep: Int? = null) {
    val all by repo.saves.cookingNotes(saveId).collectAsStateWithLifecycle(initialValue = emptyList())
    val notes = if (onlyStep != null) all.filter { it.stepPosition == onlyStep } else all
    if (notes.isEmpty()) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        notes.forEach { NoteRow(repo, it) }
    }
}

@Composable
internal fun NoteRow(repo: Repository, note: Note) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var busy by remember { mutableStateOf(false) }
    DisposableEffect(note.id) { onDispose { player?.release() } }
    val when_ = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(note.createdAt))
    val label = listOfNotNull(note.stepPosition?.let { "Step ${it + 1}" }, when_).joinToString(" · ")

    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            note.text?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val file = note.filePath?.let { File(context.filesDir, it) }
                if (note.kind == NoteKind.VOICE && file != null) {
                    TextButton(onClick = {
                        player?.let { it.release(); player = null } ?: run {
                            player = MediaPlayer().apply {
                                setDataSource(file.path); prepare(); start()
                                setOnCompletionListener { it.release(); player = null }
                            }
                        }
                    }) { Text(if (player != null) "■ Stop" else "▶ Play ${note.durationMs?.let { "${(it / 1000).coerceAtLeast(1)}s" } ?: ""}") }
                    if (note.text == null) {
                        TextButton(enabled = !busy, onClick = {
                            if (!Transcriber.supported(context)) {
                                Toast.makeText(context, "Transcribing needs Android 13 or newer", Toast.LENGTH_LONG).show()
                                return@TextButton
                            }
                            busy = true
                            scope.launch {
                                Transcriber.transcribe(context, file)
                                    .onSuccess { repo.saves.setNoteText(note.id, it) }
                                    .onFailure { Toast.makeText(context, it.message ?: "Couldn't transcribe", Toast.LENGTH_LONG).show() }
                                busy = false
                            }
                        }) { Text(if (busy) "Transcribing…" else "Aa Transcribe") }
                    }
                }
                TextButton(onClick = {
                    scope.launch {
                        repo.saves.deleteNote(note)
                        note.filePath?.let { File(context.filesDir, it).delete() }
                    }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}
