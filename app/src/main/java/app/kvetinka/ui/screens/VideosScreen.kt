package app.kvetinka.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kvetinka.data.Repository
import app.kvetinka.data.SaveKind
import app.kvetinka.extract.VideoRecipe
import app.kvetinka.ui.Eyebrow
import app.kvetinka.ui.KCard
import app.kvetinka.ui.recipe.RecipeActivity
import kotlinx.coroutines.launch

/**
 * 🎞 Videos: cooking videos kept to watch again, whether or not a recipe could be read from them.
 * Anything you share from YouTube, TikTok, Instagram or Facebook shows up here too.
 */
@Composable
fun VideosScreen(repo: Repository, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val linked by remember { repo.saves.withLinks() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val videos = linked.filter { it.sourceUrl?.let(VideoRecipe::isVideo) == true }
    var link by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }

    fun watch(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹  Categories") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.Image(painterResource(app.kvetinka.R.drawable.ic_tool_film), contentDescription = null, modifier = Modifier.height(44.dp))
                Text("  Videos", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                "Cooking videos to watch again. Share one from YouTube, TikTok, Instagram or Facebook and choose Save, or paste a link here.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            OutlinedTextField(link, { link = it.trim() }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                label = { Text("Video link") }, placeholder = { Text("https://youtube.com/…") }, leadingIcon = { Text("🔗") })
            OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                label = { Text("Name (optional)") }, placeholder = { Text("e.g. Granny's goulash") })
            TextButton(enabled = link.startsWith("http"), onClick = {
                val url = link; val title = name.trim().ifBlank { VideoRecipe.siteName(url) + " video" }
                link = ""; name = ""
                scope.launch {
                    repo.quickSave(SaveKind.PIN, title, url)
                    Toast.makeText(context, "🎞 Saved to Videos", Toast.LENGTH_SHORT).show()
                }
            }) { Text("🎞  Save video") }
        }
        item { Eyebrow("${videos.size} saved") }
        if (videos.isEmpty()) item {
            Text("No videos yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(videos, key = { it.id }) { v ->
            val url = v.sourceUrl.orEmpty()
            KCard(
                "▶  " + v.title,
                listOfNotNull(VideoRecipe.siteName(url), v.author).joinToString(" · "),
                onClick = { watch(url) },
                trailing = { TextButton(onClick = { RecipeActivity.open(context, v.id) }) { Text("Recipe ›") } },
            )
        }
    }
}
