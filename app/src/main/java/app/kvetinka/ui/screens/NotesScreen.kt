package app.kvetinka.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kvetinka.data.Repository
import app.kvetinka.notes.NoteRow
import app.kvetinka.ui.Eyebrow
import app.kvetinka.ui.recipe.RecipeActivity

/** Every typed and voice note across all recipes. Tap the recipe name to open that recipe. */
@Composable
fun NotesScreen(repo: Repository, onBack: () -> Unit) {
    val context = LocalContext.current
    val all by repo.saves.allNotes().collectAsStateWithLifecycle(initialValue = emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    val q = query.trim()
    val notes = if (q.isEmpty()) all else all.filter {
        it.recipeTitle.contains(q, true) || (it.note.text?.contains(q, true) == true)
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Categories") }
            }
            Eyebrow("📝 My notes · ${all.size}")
        }
        if (all.size > 4) item {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text("Search notes or recipes") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (notes.isEmpty()) item {
            Text(
                if (all.isEmpty()) "No notes yet. While cooking, tap 🎙 ✎ Note on a step to add one."
                else "No notes match \"$q\".",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        items(notes, key = { it.note.id }) { n ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "🍲 ${n.recipeTitle}  ›",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                        .clickable { RecipeActivity.open(context, n.note.saveId) }
                        .padding(vertical = 4.dp),
                )
                NoteRow(repo, n.note)
            }
        }
    }
}
