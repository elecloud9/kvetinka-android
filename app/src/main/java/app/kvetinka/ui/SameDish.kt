package app.kvetinka.ui

import android.widget.Toast
import androidx.compose.material3.AlertDialog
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
import app.kvetinka.data.Repository
import kotlinx.coroutines.launch

/**
 * After a new save: if it's the same page or the same dish name as an earlier save, it's joined automatically;
 * if an earlier save has the same or a similar name, asks "Add to …?". [onDone] gets the id
 * of the recipe that now holds everything.
 */
@Composable
fun SameDishCheck(repo: Repository, newId: Long, onDone: (Long) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ask by remember { mutableStateOf<Repository.SameDish?>(null) }
    LaunchedEffect(newId) {
        val match = repo.findSameDish(newId)
        when {
            match == null -> onDone(newId)
            match.samePage -> {
                val kept = repo.merge(listOf(match.save.id, newId)) ?: newId
                Toast.makeText(context, "Added to your recipe \"${match.save.title}\", so there's only one copy", Toast.LENGTH_LONG).show()
                onDone(kept)
            }
            else -> ask = match
        }
    }
    ask?.let { m ->
        AlertDialog(
            onDismissRequest = { ask = null; onDone(newId) },
            title = { Text("Same recipe?") },
            text = { Text("You already have \"${m.save.title}\". Add this to it, so the screenshots, photos and recipe are all in one place?") },
            confirmButton = {
                TextButton(onClick = {
                    ask = null
                    scope.launch {
                        val kept = repo.merge(listOf(m.save.id, newId)) ?: newId
                        Toast.makeText(context, "Added to \"${m.save.title}\"", Toast.LENGTH_SHORT).show()
                        onDone(kept)
                    }
                }) { Text("Add to it") }
            },
            dismissButton = { TextButton(onClick = { ask = null; onDone(newId) }) { Text("Keep separate") } },
        )
    }
}
