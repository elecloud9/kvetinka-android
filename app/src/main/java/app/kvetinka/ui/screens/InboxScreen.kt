package app.kvetinka.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.clickable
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

private enum class Period(val label: String) { TODAY("Today"), WEEK("This week"), MONTH("This month"), ALL("All") }

/** Start of the period in millis, in the phone's time zone. */
private fun Period.since(): Long {
    val cal = java.util.Calendar.getInstance()
    cal.set(java.util.Calendar.HOUR_OF_DAY, 0); cal.set(java.util.Calendar.MINUTE, 0)
    cal.set(java.util.Calendar.SECOND, 0); cal.set(java.util.Calendar.MILLISECOND, 0)
    when (this) {
        Period.TODAY -> {}
        Period.WEEK -> cal.set(java.util.Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
        Period.MONTH -> cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
        Period.ALL -> return 0L
    }
    return cal.timeInMillis
}

private const val RECENT_LIMIT = 5

private enum class InboxFilter(val label: String) { INBOX("📥 Inbox"), FAVORITES("⭐ Favorites"), IDEAS("💡 Ideas"), TO_TRY("🥄 To try"), TRIED("✅ Tried") }

/** Screen 03 · Kvetinka inbox. */
@Composable
fun InboxScreen(repo: Repository, onOpenSettings: () -> Unit = {}, onOpenCalendar: () -> Unit = {}, resetKey: Int = 0) {
    val saves by repo.saves.activeSaves().collectAsStateWithLifecycle(initialValue = emptyList())
    val toBuyCount by repo.toBuy.openCount().collectAsStateWithLifecycle(initialValue = 0)
    val context = androidx.compose.ui.platform.LocalContext.current
    var filter by rememberSaveable { mutableStateOf(InboxFilter.INBOX) }
    // Main page shows the 5 newest saves; "See all" opens the full list by period.
    var seeAll by rememberSaveable { mutableStateOf(false) }
    var period by rememberSaveable { mutableStateOf(Period.WEEK) }
    // Bottom-bar Inbox tapped: back to the plain Inbox.
    var lastReset by rememberSaveable { mutableStateOf(resetKey) }
    var showToBuy by rememberSaveable { mutableStateOf(false) }
    if (resetKey != lastReset) { lastReset = resetKey; filter = InboxFilter.INBOX; seeAll = false; showToBuy = false }
    if (showToBuy) {
        androidx.activity.compose.BackHandler { showToBuy = false }
        ToBuyScreen(repo) { showToBuy = false }
        return
    }
    androidx.activity.compose.BackHandler(enabled = seeAll && !app.kvetinka.ui.Selection.active) { seeAll = false }
    var showTip by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Saves that look like the same dish (often from before joining existed): offer to join them.
    var keptApart by remember { mutableStateOf(context.getSharedPreferences("same_dish", 0).getStringSet("kept", emptySet())!!.toSet()) }
    var sameDish by remember { mutableStateOf<List<SavedItem>?>(null) }
    androidx.compose.runtime.LaunchedEffect(saves, keptApart) {
        sameDish = repo.sameDishGroups().firstOrNull { g -> g.map { it.id }.sorted().joinToString(",") !in keptApart }
    }
    androidx.compose.runtime.LaunchedEffect(saves.isNotEmpty()) {
        if (saves.isNotEmpty() && app.kvetinka.ui.Onboarding.firstTime(context, "hold_to_organise")) showTip = true
    }
    // Until the recipe screen (04) exists, tapping a save opens its Share options.
    var sharing by rememberSaveable { mutableStateOf<Long?>(null) }
    saves.firstOrNull { it.id == sharing }?.let { ShareRecipeSheet(it, repo) { sharing = null } }
    var scanning by rememberSaveable { mutableStateOf(false) }
    if (scanning) ScanSheet(repo) { scanning = false }

    var recentClearedAt by remember { mutableStateOf(context.getSharedPreferences("kvetinka_settings", 0).getLong("recent_cleared_at", 0L)) }
    val shown = saves.filter {
        when (filter) {
            InboxFilter.INBOX -> true
            InboxFilter.FAVORITES -> it.favorite
            InboxFilter.IDEAS -> it.kind == app.kvetinka.data.SaveKind.IDEA
            InboxFilter.TO_TRY -> it.status == SaveStatus.TO_TRY
            InboxFilter.TRIED -> it.status == SaveStatus.TRIED
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenHeader("Your recipe library", "Kvetinka", "Pick up where you left off.", logo = true) }
        sameDish?.let { g ->
            item(key = "same-dish") {
                SameDishOffer(
                    group = g,
                    onJoin = {
                        scope.launch {
                            repo.merge(g.map { it.id })
                            android.widget.Toast.makeText(context, "Joined into one recipe", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                    onKeep = {
                        val key = g.map { it.id }.sorted().joinToString(",")
                        context.getSharedPreferences("same_dish", 0).edit()
                            .putStringSet("kept", (keptApart + key).toSet()).apply()
                        keptApart = keptApart + key
                    },
                )
            }
        }
        if (showTip && saves.isNotEmpty()) {
            item { app.kvetinka.ui.TipCard("Press and hold a save to move it to a category (or a new one), mark it To try, or delete it.") { showTip = false } }
        }
        item {
            // Scrolls sideways instead of squeezing the last chip when text is large.
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                InboxFilter.entries.forEach { f ->
                    // No Inbox chip while you're already in the Inbox; tapping a chip again goes back.
                    if (f != InboxFilter.INBOX || filter != InboxFilter.INBOX) {
                        app.kvetinka.ui.KChip(f.label, filter == f, onClick = { filter = if (filter == f) InboxFilter.INBOX else f })
                    }
                    // Calendar sits right after To try.
                    if (f == InboxFilter.TO_TRY) app.kvetinka.ui.KChip("📅", false, onClick = onOpenCalendar)
                }
                // Settings lives here instead of the bottom bar.
                app.kvetinka.ui.KChip("⚙", false, onClick = onOpenSettings)
            }
        }
        val pinned = shown.filter { it.pinned }
        if (pinned.isNotEmpty()) {
            item { Eyebrow("Pinned · cooked regularly", Modifier.padding(top = 6.dp)) }
            items(pinned, key = { "p" + it.id }) { save -> SaveCard(save, repo) { RecipeActivity.open(context, save.id) } }
        }
        val others = shown.filterNot { it.pinned }
        // "Clear" hides what's in Recent saves now (nothing is deleted); new saves show up again.
        val recent = others.filter { it.createdAt > recentClearedAt }
        val listed = if (seeAll) others.filter { it.createdAt >= period.since() } else if (filter == InboxFilter.INBOX) recent.take(RECENT_LIMIT) else others.take(RECENT_LIMIT)
        if (seeAll) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    androidx.compose.material3.TextButton(onClick = { seeAll = false }) { Text("‹ Recent") }
                    Period.entries.forEach { p -> app.kvetinka.ui.KChip(p.label, period == p, onClick = { period = p }) }
                }
            }
            item { Eyebrow("${period.label} · ${listed.size} saves", Modifier.padding(top = 2.dp)) }
        } else {
            item {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Eyebrow("Recent saves", Modifier.weight(1f))
                    if (filter == InboxFilter.INBOX && recent.isNotEmpty()) {
                        androidx.compose.material3.TextButton(onClick = {
                            recentClearedAt = System.currentTimeMillis()
                            context.getSharedPreferences("kvetinka_settings", 0).edit().putLong("recent_cleared_at", recentClearedAt).apply()
                        }) { Text("Clear") }
                    } else if (filter == InboxFilter.INBOX && recentClearedAt > 0L && others.isNotEmpty()) {
                        androidx.compose.material3.TextButton(onClick = {
                            recentClearedAt = 0L
                            context.getSharedPreferences("kvetinka_settings", 0).edit().putLong("recent_cleared_at", 0L).apply()
                        }) { Text("Show again") }
                    }
                }
            }
            if (filter == InboxFilter.INBOX && recent.isEmpty() && others.isNotEmpty()) item {
                Text(
                    "Cleared. Your saves are still in Categories and See all, and new saves show here.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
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
        if (seeAll && listed.isEmpty() && shown.isNotEmpty()) {
            item {
                Text(
                    "No saves ${if (period == Period.TODAY) "today" else period.label.lowercase()}. Try a longer period.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(listed, key = { it.id }) { save -> SaveCard(save, repo) { RecipeActivity.open(context, save.id) } }
        if (!seeAll && others.size > RECENT_LIMIT) {
            item {
                androidx.compose.material3.OutlinedButton(
                    onClick = { seeAll = true; period = Period.WEEK },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("See all ${others.size} saves · by day, week or month") }
            }
        }
        item { KCard("🛒  To buy", if (toBuyCount == 0) "Your shopping list" else "$toBuyCount to get", "›", onClick = { showToBuy = true }) }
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
        trailing = {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                // Tap the green tick to untick Tried.
                if (save.status == SaveStatus.TRIED) Text(
                    "✅",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.clickable { scope.launch { repo.saves.setStatus(listOf(save.id), SaveStatus.INBOX) } }.padding(6.dp),
                )
                FavoriteStar(save.favorite) { scope.launch { repo.saves.setFavorite(save.id, !save.favorite) } }
            }
        },
        // Press and hold to select it (then tap others) and move, mark or delete.
        onLongClick = { app.kvetinka.ui.Selection.hold(save.id) },
    )
}

internal fun subtitleOf(s: SavedItem) = listOfNotNull(
    when (s.status) { SaveStatus.TO_TRY -> "🥄 To try"; SaveStatus.TRIED -> "✅ Tried"; else -> null },
    s.sourceName,
).joinToString(" · ").ifBlank { null }

internal fun tagOf(kind: SaveKind) = when (kind) {
    SaveKind.PIN -> "🔖 For later"
    SaveKind.SCREENSHOT -> "📸 Screenshot"
    SaveKind.RECIPE -> "🍳 Recipe"
    SaveKind.IDEA -> "💡 Idea"
    SaveKind.SCAN -> "Scan"
}

@Composable
private fun SameDishOffer(group: List<SavedItem>, onJoin: () -> Unit, onKeep: () -> Unit) {
    androidx.compose.material3.Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        androidx.compose.foundation.layout.Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("🔗  ${group.first().title} is saved ${group.size} times", style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(
                group.joinToString(" · ") { tagOf(it.kind) } + ". Join them into one recipe with all the photos, screenshots and notes?",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.Button(onClick = onJoin) { Text("Join") }
                androidx.compose.material3.TextButton(onClick = onKeep) { Text("Keep apart") }
            }
        }
    }
}
