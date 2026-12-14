package app.kvetinka.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.kvetinka.data.Repository

/**
 * The save that was just deleted, waiting for Undo. Shared between screens, so deleting
 * from the full-screen recipe still shows Undo when you land back in the Inbox.
 */
object PendingDelete {
    var current by mutableStateOf<List<Repository.DeletedSave>?>(null)
}

/** Shows "Deleted · Undo" for the pending delete, and removes its files once Undo has passed. */
@Composable
fun UndoDeleteSnackbar(repo: Repository, host: SnackbarHostState) {
    val context = LocalContext.current
    val pending = PendingDelete.current
    LaunchedEffect(pending) {
        val d = pending?.takeIf { it.isNotEmpty() } ?: return@LaunchedEffect
        var undone = false
        try {
            val what = if (d.size == 1) "\"${d[0].save.title}\"" else "${d.size} saves"
            val result = host.showSnackbar("Deleted $what", actionLabel = "Undo", duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) { d.forEach { repo.restore(it) }; undone = true }
        } finally {
            // Also runs when a second delete replaces this one, so no files are left behind.
            if (!undone) d.forEach { repo.purgeFiles(context, it) }
        }
        if (PendingDelete.current === d) PendingDelete.current = null
    }
}

/** "Delete this recipe?" confirmation. */
@Composable
fun ConfirmDeleteDialog(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete this save?") },
        text = { Text("\"$title\" and its photos and notes will be removed. You can undo straight after.") },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Keep") } },
    )
}
