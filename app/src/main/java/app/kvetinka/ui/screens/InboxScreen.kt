package app.kvetinka.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kvetinka.data.Repository
import app.kvetinka.data.SaveKind
import app.kvetinka.data.SaveStatus
import app.kvetinka.data.SavedItem
import app.kvetinka.sharing.ShareRecipeSheet
import app.kvetinka.ui.Eyebrow
import app.kvetinka.ui.FavoriteStar
import app.kvetinka.ui.KCard
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import app.kvetinka.ui.ScreenHeader
import app.kvetinka.ui.recipe.RecipeActivity
import app.kvetinka.ui.SunflowerArt
import androidx.compose.foundation.layout.height

private enum class InboxFilter(val label: String) { INBOX("Inbox"), FAVORITES("Favorites"), TO_TRY("To try"), TRIED("Tried") }

/** Screen 03 · Kvetinka inbox. */
@Composable
fun InboxScreen(repo: Repository) {
    val saves by repo.saves.activeSaves().collectAsStateWithLifecycle(initialValue = emptyList())
    val toBuyCount by repo.toBuy.openCount().collectAsStateWithLifecycle(initialValue = 0)
    val context = androidx.compose.ui.platform.LocalContext.current
    var filter by rememberSaveable { mutableStateOf(InboxFilter.INBOX) }
    var showTip by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(saves.isNotEmpty()) {
        if (saves.isNotEmpty() && app.kvetinka.ui.Onboarding.firstTime(context, "hold_to_organise")) showTip = true
    }
    // Until the recipe screen (04) exists, tapping a save opens its Share options.
    var sharing by rememberSaveable { mutableStateOf<Long?>(null) }
    saves.firstOrNull { it.id == sharing }?.let { ShareRecipeSheet(it, repo) { sharing = null } }
    var scanning by rememberSaveable { mutableStateOf(false) }
    if (scanning) ScanSheet(repo) { scanning = false }

    val shown = saves.filter {
        when (filter) {
            InboxFilter.INBOX -> true
            InboxFilter.FAVORITES -> it.favorite
            InboxFilter.TO_TRY -> it.status == SaveStatus.TO_TRY
            InboxFilter.TRIED -> it.status == SaveStatus.TRIED
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenHeader("Your recipe library", "Kvetinka", "Pick up where you left off.") }
        if (showTip && saves.isNotEmpty()) {
            item { app.kvetinka.ui.TipCard("Press and hold a save to move it to a category, mark it To try, or delete it.") { showTip = false } }
        }
        item {
            // Scrolls sideways instead of squeezing the last chip when text is large.
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InboxFilter.entries.forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label, maxLines = 1, softWrap = false) },
                    )
                }
            }
        }
        val pinned = shown.filter { it.pinned }
        if (pinned.isNotEmpty()) {
            item { Eyebrow("Pinned · cooked regularly", Modifier.padding(top = 6.dp)) }
            items(pinned, key = { "p" + it.id }) { save -> SaveCard(save, repo) { RecipeActivity.open(context, save.id) } }
        }
        item { Eyebrow("Recent saves", Modifier.padding(top = 6.dp)) }
        if (shown.isEmpty()) {
            item { SunflowerArt(Modifier.fillMaxWidth().height(180.dp)) }
            item {
                Text(
                    "Nothing here yet. Tap Share › Save to Kvetinka in Chrome, Facebook or Instagram to save your first recipe.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(shown.filterNot { it.pinned }, key = { it.id }) { save -> SaveCard(save, repo) { RecipeActivity.open(context, save.id) } }
        item { KCard("📷  Scan or snap", "Photograph a recipe, choose a photo, or snap your food", onClick = { scanning = true }) }
        item { KCard("To buy · $toBuyCount items", onClick = { /* TODO: screen 07 */ }) }
    }
}

@Composable
internal fun SaveCard(save: SavedItem, repo: Repository, onOpen: () -> Unit) {
    val scope = rememberCoroutineScope()
    val selecting = app.kvetinka.ui.Selection.active
    val selected = save.id in app.kvetinka.ui.Selection.ids
    KCard(
        (if (selecting) (if (selected) "☑  " else "☐  ") else "") + save.title,
        subtitleOf(save),
        tagOf(save.kind),
        // While selecting, a tap adds or removes the save; otherwise it opens it.
        onClick = { if (selecting) app.kvetinka.ui.Selection.toggle(save.id) else onOpen() },
        trailing = { FavoriteStar(save.favorite) { scope.launch { repo.saves.setFavorite(save.id, !save.favorite) } } },
        // Press and hold to select it (then tap others) and move, mark or delete.
        onLongClick = { app.kvetinka.ui.Selection.toggle(save.id) },
    )
}

internal fun subtitleOf(s: SavedItem) = listOfNotNull(
    when (s.status) { SaveStatus.TO_TRY -> "To try"; SaveStatus.TRIED -> "Tried ✓"; else -> null },
    s.sourceName,
).joinToString(" · ").ifBlank { null }

internal fun tagOf(kind: SaveKind) = when (kind) {
    SaveKind.PIN -> "For later"
    SaveKind.SCREENSHOT -> "Screenshot"
    SaveKind.RECIPE -> "Recipe"
    SaveKind.IDEA -> "Idea"
    SaveKind.SCAN -> "Scan"
}
