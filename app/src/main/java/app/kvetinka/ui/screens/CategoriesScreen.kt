package app.kvetinka.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kvetinka.data.Repository
import app.kvetinka.data.SaveKind
import app.kvetinka.ui.FavoriteStar
import app.kvetinka.ui.KCard
import app.kvetinka.ui.ScreenHeader
import app.kvetinka.ui.SunflowerArt
import app.kvetinka.ui.recipe.RecipeActivity
import kotlinx.coroutines.launch

private const val UNCATEGORIZED = -1L

/** Screen 08 · Categories. Tap a category to see its saves; tap a save to open it. */
@Composable
fun CategoriesScreen(repo: Repository) {
    var open by rememberSaveable { mutableStateOf<Long?>(null) }
    var openName by rememberSaveable { mutableStateOf("") }
    val current = open
    if (current != null) {
        BackHandler { open = null }
        CategoryDetail(repo, if (current == UNCATEGORIZED) null else current, openName) { open = null }
        return
    }
    val cats by repo.categories.withCounts().collectAsStateWithLifecycle(initialValue = emptyList())
    val uncategorized by repo.saves.uncategorizedCount().collectAsStateWithLifecycle(initialValue = 0)
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenHeader("Your recipe library", "Categories", "Browse recipes and ideas by type.") }
        items(cats, key = { it.id }) { c ->
            KCard(c.name, c.description, "${c.count}  ›", onClick = { open = c.id; openName = c.name })
        }
        item {
            KCard("Uncategorized", "Saves still waiting for a category", "$uncategorized  ›",
                onClick = { open = UNCATEGORIZED; openName = "Uncategorized" })
        }
        item { KCard("+ New category", "Coming soon") }
        item { KCard("Search archive", "Coming soon") }
    }
}

@Composable
private fun CategoryDetail(repo: Repository, categoryId: Long?, name: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saves by repo.saves.inCategory(categoryId).collectAsStateWithLifecycle(initialValue = emptyList())
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { TextButton(onClick = onBack) { Text("‹  All categories") } }
        item { ScreenHeader("Categories", name, "${saves.size} saved") }
        if (saves.isEmpty()) {
            item { SunflowerArt(Modifier.fillMaxWidth().height(160.dp)) }
            item {
                Text(
                    "Nothing in $name yet.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        items(saves, key = { it.id }) { save ->
            KCard(
                (if (save.pinned) "📌  " else "") + save.title,
                listOfNotNull(save.sourceName, save.servings).joinToString(" · ").ifBlank { null },
                when (save.kind) {
                    SaveKind.PIN -> "For later"
                    SaveKind.SCREENSHOT -> "Screenshot"
                    SaveKind.RECIPE -> "Recipe"
                    SaveKind.IDEA -> "Idea"
                    SaveKind.SCAN -> "Scan"
                },
                onClick = { RecipeActivity.open(context, save.id) },
                trailing = { FavoriteStar(save.favorite) { scope.launch { repo.saves.setFavorite(save.id, !save.favorite) } } },
            )
        }
    }
}

@Composable
fun PlaceholderScreen(eyebrow: String, title: String, body: String) {
    Column(Modifier.fillMaxSize().padding(top = 24.dp)) {
        ScreenHeader(eyebrow, title)
        Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
