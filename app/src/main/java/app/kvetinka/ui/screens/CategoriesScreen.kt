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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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

private const val PHOTOS = -2L
private const val NOTES = -3L
private const val SOURDOUGH = -4L
private const val VIDEOS = -5L
private const val UNCATEGORIZED = -1L

/** Screen 08 · Categories. Tap a category to see its saves; tap a save to open it. */
@Composable
fun CategoriesScreen(repo: Repository, onOpenSettings: () -> Unit = {}, resetKey: Int = 0) {
    var open by rememberSaveable { mutableStateOf<Long?>(null) }
    var openName by rememberSaveable { mutableStateOf("") }
    var lastReset by rememberSaveable { mutableStateOf(resetKey) }
    if (resetKey != lastReset) { lastReset = resetKey; open = null }
    val current = open
    if (current == PHOTOS) {
        BackHandler { open = null }
        PhotosScreen(repo) { open = null }
        return
    }
    if (current == SOURDOUGH) {
        BackHandler { open = null }
        app.kvetinka.sourdough.SourdoughScreen(repo) { open = null }
        return
    }
    if (current == VIDEOS) {
        BackHandler { open = null }
        VideosScreen(repo) { open = null }
        return
    }
    if (current == NOTES) {
        BackHandler { open = null }
        NotesScreen(repo) { open = null }
        return
    }
    if (current != null) {
        BackHandler { open = null }
        CategoryDetail(repo, if (current == UNCATEGORIZED) null else current, openName) { open = null }
        return
    }
    val cats by repo.categories.withCounts().collectAsStateWithLifecycle(initialValue = emptyList())
    val uncategorized by repo.saves.uncategorizedCount().collectAsStateWithLifecycle(initialValue = 0)
    val photoFlow = remember { repo.saves.photos() }
    val photoCount = photoFlow.collectAsStateWithLifecycle(initialValue = emptyList()).value.size
    val noteFlow = remember { repo.saves.allNotes() }
    val noteCount = noteFlow.collectAsStateWithLifecycle(initialValue = emptyList()).value.size
    val videoFlow = remember { repo.saves.withLinks() }
    val videoCount = videoFlow.collectAsStateWithLifecycle(initialValue = emptyList()).value.count { it.sourceUrl?.let(app.kvetinka.extract.VideoRecipe::isVideo) == true }
    var query by rememberSaveable { mutableStateOf("") }
    val q = query.trim()
    val results by remember(q) { if (q.length >= 2) repo.saves.search(q) else kotlinx.coroutines.flow.flowOf(emptyList()) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val context = LocalContext.current
    var newCat by remember { mutableStateOf(false) }
    if (newCat) {
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        var name by remember { mutableStateOf("") }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { newCat = false },
            title = { Text("New category") },
            text = { androidx.compose.material3.OutlinedTextField(name, { name = it }, singleLine = true, placeholder = { Text("e.g. Christmas baking") }) },
            confirmButton = {
                androidx.compose.material3.TextButton(enabled = name.isNotBlank(), onClick = {
                    val n = name.trim(); newCat = false
                    scope.launch {
                        if (repo.categories.byName(n) == null)
                            repo.categories.insert(app.kvetinka.data.Category(name = n, sortOrder = repo.categories.maxSort() + 1))
                    }
                }) { Text("Create") }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { newCat = false }) { Text("Cancel") } },
        )
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth()) {
                ScreenHeader("Your recipe library", "Categories")
                app.kvetinka.ui.KChip("⚙", false, onClick = onOpenSettings,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.TopStart))
            }
        }
        item {
            androidx.compose.material3.OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Search recipes") },
                placeholder = { Text("A dish, an ingredient, a site or a note") },
                leadingIcon = { Text("🔍") },
                trailingIcon = { if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("✕") } },
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    unfocusedLabelColor = MaterialTheme.colorScheme.primary,
                ),
            )
        }
        if (q.length >= 2) {
            item { app.kvetinka.ui.Eyebrow("${results.size} found") }
            if (results.isEmpty()) item {
                Text("Nothing matches \"$q\". Try one word, like an ingredient.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(results, key = { "s" + it.id }) { save -> SaveCard(save, repo) { RecipeActivity.open(context, save.id) } }
            return@LazyColumn
        }
        item { app.kvetinka.ui.Eyebrow("🍽  Food") }
        items(cats, key = { it.id }) { c ->
            KCard(categoryIcon(c.name) + "  " + c.name, c.description, "${c.count}  ›", onClick = { open = c.id; openName = c.name })
        }
        item {
            KCard("🗂  Uncategorized", "Saves still waiting for a category", "$uncategorized  ›",
                onClick = { open = UNCATEGORIZED; openName = "Uncategorized" })
        }
        item { KCard("➕  New category", "Make your own, e.g. Christmas baking", onClick = { newCat = true }) }
        // Kitchen tools sit apart from the food categories.
        item { app.kvetinka.ui.Eyebrow("🧰  Kitchen tools", Modifier.padding(top = 12.dp)) }
        item {
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ToolTile(app.kvetinka.R.drawable.ic_tool_loaf, "Sourdough", null, Modifier.weight(1f)) { open = SOURDOUGH }
                ToolTile(app.kvetinka.R.drawable.ic_tool_film, "Videos", videoCount, Modifier.weight(1f)) { open = VIDEOS }
                ToolTile("📷", "Photos", photoCount, Modifier.weight(1f)) { open = PHOTOS }
                ToolTile("📝", "Notes", noteCount, Modifier.weight(1f)) { open = NOTES }
            }
        }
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
            // Same card as the Inbox: tap to open, star to favourite, press and hold to delete.
            SaveCard(save, repo) { RecipeActivity.open(context, save.id) }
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

/** A small cooking picture for each category, guessed from its name. */
internal fun categoryIcon(name: String): String {
    val n = name.lowercase()
    return when {
        Regex("breakfast|raňajk|snídan").containsMatchIn(n) -> "🥞"
        Regex("diet|light|salad|šalát|zdrav").containsMatchIn(n) -> "🥗"
        Regex("bak|bread|chlieb|pečiv|cake|koláč").containsMatchIn(n) -> "🥐"
        Regex("sweet|dessert|sladk|cookie|christmas|vianoc").containsMatchIn(n) -> "🍰"
        Regex("dinner|lunch|main|obed|večer").containsMatchIn(n) -> "🍲"
        Regex("savou?ry|snack|side|slan").containsMatchIn(n) -> "🧀"
        Regex("soup|polievk").containsMatchIn(n) -> "🥣"
        Regex("drink|nápoj|cocktail").containsMatchIn(n) -> "🍹"
        Regex("fish|ryb|seafood").containsMatchIn(n) -> "🐟"
        Regex("meat|mäso|chicken|kur").containsMatchIn(n) -> "🍗"
        else -> "🍴"
    }
}


/** A drawn icon tile (loaf, film canister). */
@Composable
private fun ToolTile(icon: Int, label: String, count: Int?, modifier: Modifier, onClick: () -> Unit) =
    ToolTileBase(label, count, modifier, onClick) {
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(icon), contentDescription = label, modifier = Modifier.height(36.dp))
    }

@Composable
private fun ToolTile(icon: String, label: String, count: Int?, modifier: Modifier, onClick: () -> Unit) =
    ToolTileBase(label, count, modifier, onClick) {
        Text(icon, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { contentDescription = label })
    }

/** A small square tile for the kitchen tools: just the icon, and a count where it helps. */
@Composable
private fun ToolTileBase(label: String, count: Int?, modifier: Modifier, onClick: () -> Unit, icon: @Composable () -> Unit) {
    androidx.compose.material3.Surface(
        onClick = onClick,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        color = androidx.compose.material3.MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier,
    ) {
        androidx.compose.foundation.layout.Column(
            Modifier.padding(vertical = 14.dp, horizontal = 8.dp).fillMaxWidth(),
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
        ) {
            icon()
            if (count != null && count > 0) Text("$count", style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
        }
    }
}
