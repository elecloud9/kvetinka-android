package app.kvetinka.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kvetinka.data.Repository
import app.kvetinka.data.SaveStatus
import kotlinx.coroutines.launch
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType


/** Saves picked with press-and-hold, for moving, marking or deleting several at once. */
object Selection {
    val ids = mutableStateListOf<Long>()
    val active get() = ids.isNotEmpty()
    fun toggle(id: Long) { if (id in ids) ids.remove(id) else ids.add(id) }
    fun clear() = ids.clear()
    /** Set by a press and hold; the app opens the Organise sheet straight away. */
    var requestSheet by androidx.compose.runtime.mutableStateOf(false)
    /** Press and hold: one hold opens "Move to…" for that save. While selecting, it adds or removes. */
    fun hold(id: Long) {
        if (active) toggle(id) else { ids.add(id); requestSheet = true }
    }
}

/** Bar shown while saves are selected: "2 selected · Organise · ✕". */
@Composable
fun SelectionBar(onOrganise: () -> Unit, modifier: Modifier = Modifier) {
    if (!Selection.active) return
    Surface(
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${Selection.ids.size} selected", style = MaterialTheme.typography.titleMedium)
                Text("Tap others to add them", style = MaterialTheme.typography.labelSmall)
            }
            Button(
                onClick = onOrganise,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onPrimary,
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
            ) { Text("Move · mark · delete") }
            TextButton(onClick = { Selection.clear() }) { Text("✕", color = MaterialTheme.colorScheme.onPrimary) }
        }
    }
}

/**
 * Organise one or more saves: move to a category, mark To try / Tried, favourite, or delete.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizeSheet(repo: Repository, ids: List<Long>, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val saves by repo.saves.byIds(ids).collectAsStateWithLifecycle(initialValue = emptyList())
    val cats by repo.categories.all().collectAsStateWithLifecycle(initialValue = emptyList())
    var askDelete by remember { mutableStateOf(false) }
    val one = saves.singleOrNull()
    fun done() { Selection.clear(); onDismiss() }

    ModalBottomSheet(onDismissRequest = { done() }) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Eyebrow("Organise")
            Text(one?.title ?: "${ids.size} saves", style = MaterialTheme.typography.headlineSmall, maxLines = 2)

            // One hold, then pick: the category dropdown comes first.
            var menuOpen by remember { mutableStateOf(false) }
            var newCat by remember { mutableStateOf(false) }
            val currentCat = saves.map { it.categoryId }.distinct().singleOrNull()
            val currentName = cats.firstOrNull { it.id == currentCat }?.name
            fun moved(name: String) {
                android.widget.Toast.makeText(context, "Moved to $name", android.widget.Toast.LENGTH_SHORT).show()
                done()
            }
            ExposedDropdownMenuBox(expanded = menuOpen, onExpandedChange = { menuOpen = it }) {
                androidx.compose.material3.OutlinedTextField(
                    value = currentName ?: if (saves.isNotEmpty() && saves.all { it.categoryId == null }) "No category" else "Choose…",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Move to…") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuOpen) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                )
                ExposedDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    cats.forEach { c ->
                        DropdownMenuItem(
                            text = { Text((if (c.id == currentCat) "✓  " else "") + c.name) },
                            onClick = { menuOpen = false; scope.launch { repo.saves.setCategory(ids, c.id); moved(c.name) } },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("No category") },
                        onClick = { menuOpen = false; scope.launch { repo.saves.setCategory(ids, null); moved("No category") } },
                    )
                    DropdownMenuItem(
                        text = { Text("+ New category", color = MaterialTheme.colorScheme.primary) },
                        onClick = { menuOpen = false; newCat = true },
                    )
                }
            }
            if (newCat) {
                var name by remember { mutableStateOf("") }
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { newCat = false },
                    title = { Text("New category") },
                    text = {
                        androidx.compose.material3.OutlinedTextField(
                            value = name, onValueChange = { name = it }, singleLine = true,
                            placeholder = { Text("e.g. Christmas baking") },
                        )
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(enabled = name.isNotBlank(), onClick = {
                            val n = name.trim(); newCat = false
                            scope.launch {
                                val id = repo.categories.byName(n)?.id
                                    ?: repo.categories.insert(app.kvetinka.data.Category(name = n, sortOrder = repo.categories.maxSort() + 1))
                                repo.saves.setCategory(ids, id)
                                moved(n)
                            }
                        }) { Text("Create and move") }
                    },
                    dismissButton = { androidx.compose.material3.TextButton(onClick = { newCat = false }) { Text("Cancel") } },
                )
            }

            Eyebrow("Mark as", Modifier.padding(top = 4.dp))
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // To try and Tried switch on and off: tapping the lit one again puts the save back in the Inbox.
                listOf(SaveStatus.TO_TRY to "🥄 To try", SaveStatus.TRIED to "✅ Tried").forEach { (st, label) ->
                    val on = saves.isNotEmpty() && saves.all { it.status == st }
                    FilterChip(
                        selected = on,
                        onClick = { scope.launch { repo.saves.setStatus(ids, if (on) SaveStatus.INBOX else st) } },
                        label = { Text(label, maxLines = 1) },
                    )
                }
                val allFav = saves.isNotEmpty() && saves.all { it.favorite }
                FilterChip(
                    selected = allFav,
                    onClick = { scope.launch { repo.saves.setFavoriteMany(ids, !allFav) } },
                    label = { Text(if (allFav) "★ Favourite" else "☆ Favourite", maxLines = 1) },
                )
            }

            if (ids.size >= 2) {
                KCard("🔗  Join into one recipe", "Same dish saved more than once? Keep one recipe with all the screenshots, photos and notes.", onClick = {
                    scope.launch {
                        repo.merge(ids)
                        android.widget.Toast.makeText(context, "Joined ${ids.size} saves into one recipe", android.widget.Toast.LENGTH_SHORT).show()
                        done()
                    }
                })
            }
            // Full-width buttons so the labels never wrap.
            OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) { Text("☐  Select more saves", maxLines = 1) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { askDelete = true }, modifier = Modifier.weight(1f)) {
                    Text("🗑  Delete", color = MaterialTheme.colorScheme.error, maxLines = 1)
                }
                Button(onClick = { done() }, modifier = Modifier.weight(1f)) { Text("Done", maxLines = 1) }
            }
        }
    }
    if (askDelete) {
        ConfirmDeleteDialog(one?.title ?: "${ids.size} saves", onDismiss = { askDelete = false }, onConfirm = {
            askDelete = false
            scope.launch {
                PendingDelete.current = ids.mapNotNull { repo.delete(it) }
                done()
            }
        })
    }
}
