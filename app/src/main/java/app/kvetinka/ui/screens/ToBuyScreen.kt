package app.kvetinka.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kvetinka.data.Repository
import app.kvetinka.ui.Eyebrow
import app.kvetinka.ui.recipe.RecipeActivity
import kotlinx.coroutines.launch

/** 🛒 Shopping list: add by typing or voice, tick off as you shop, share to WhatsApp or anywhere. */
@Composable
fun ToBuyScreen(repo: Repository, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val all by repo.toBuy.all().collectAsStateWithLifecycle(initialValue = emptyList())
    androidx.compose.runtime.LaunchedEffect(Unit) { Shops.load(context) }
    val shop = Shops.current
    // Any shop shows everything; a shop shows its own list.
    val items = if (shop == null) all else all.filter { it.shop == shop }
    var addingShop by remember { mutableStateOf(false) }
    if (addingShop) AddShopDialog(onDone = { name -> addingShop = false; if (name != null) Shops.add(context, name) })
    var text by rememberSaveable { mutableStateOf("") }
    val dictate = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { r ->
        r.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { said ->
            // "eggs, milk and flour" → three items
            val parts = said.split(Regex(",| and | a ")).map { it.trim() }.filter { it.isNotEmpty() }
            scope.launch { repo.addToBuy(parts.map { p -> p.replaceFirstChar { it.uppercase() } }, null, Shops.current) }
        }
    }
    fun add() {
        val t = text.trim(); if (t.isEmpty()) return
        text = ""
        scope.launch { repo.addToBuy(listOf(t), null, Shops.current) }
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Back") }
                Row(Modifier.weight(1f)) {}
                if (items.any { !it.bought }) TextButton(onClick = {
                    val list = items.filter { !it.bought }.joinToString("\n") { "☐ " + it.name }
                    context.startActivity(Intent.createChooser(
                        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "🛒 ${shop ?: "Shopping"} list\n$list"), "Share list"))
                }) { app.kvetinka.ui.ShareSliceIcon(20.dp); Text(" Share") }
            }
            Eyebrow("🛒 To buy · ${items.count { !it.bought }}")
            ShopPicker(all, onAddShop = { addingShop = true }, onRemoveShop = { name ->
                scope.launch { repo.toBuy.forgetShop(name) }; Shops.remove(context, name)
            })
        }
        item {
            // Looks like a box you can type in: a label, a ✏️, a strong outline, and it's ready
            // to type straight away when the list is empty.
            val focus = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
            androidx.compose.runtime.LaunchedEffect(Unit) { if (items.none { !it.bought }) runCatching { focus.requestFocus() } }
            val cs = MaterialTheme.colorScheme
            OutlinedTextField(
                value = text, onValueChange = { text = it }, singleLine = true,
                label = { Text("Add to the list") },
                placeholder = { Text("Type here, e.g. 2 lemons", color = cs.onSurfaceVariant) },
                leadingIcon = { Text("✏️") },
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = cs.primary.copy(alpha = 0.7f),
                    focusedBorderColor = cs.primary,
                    cursorColor = cs.primary,
                    unfocusedLabelColor = cs.primary,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
                trailingIcon = {
                    Row {
                        TextButton(onClick = {
                            val i = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Say what to buy")
                            runCatching { app.kvetinka.security.AppLock.skipNextLock(); dictate.launch(i) }
                        }) { Text("🎙") }
                        TextButton(onClick = { add() }) { Text("Add") }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).focusRequester(focus),
            )
        }
        if (items.isEmpty()) item {
            Text(
                "Nothing yet. Add items here, or in a recipe press and hold an ingredient and choose 🛒 Add to shopping list. " +
                    "The 🛒 chip on a recipe adds all its ingredients.",
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(items, key = { it.id }) { it ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(it.bought, { b -> scope.launch { repo.toBuy.update(it.copy(bought = b)) } })
                Column(Modifier.weight(1f).clickable { scope.launch { repo.toBuy.update(it.copy(bought = !it.bought)) } }) {
                    Text(
                        it.name, style = MaterialTheme.typography.bodyLarge,
                        textDecoration = if (it.bought) TextDecoration.LineThrough else null,
                        color = if (it.bought) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (shop == null && it.shop != null) Text(it.shop, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                if (it.forSaveId != null) TextButton(onClick = { RecipeActivity.open(context, it.forSaveId) }) { Text("🍲") }
                TextButton(onClick = { scope.launch { repo.toBuy.delete(it) } }) { Text("🗑") }
            }
        }
        if (items.any { it.bought }) item {
            TextButton(onClick = { scope.launch { if (shop == null) repo.toBuy.clearBought() else repo.toBuy.clearBoughtIn(shop) } }) { Text("Clear ticked items") }
        }
    }
}


/** Shops you shop at, each with its own list. The last one picked is used when adding from a recipe. */
object Shops {
    private const val FILE = "kvetinka_shops"
    val DEFAULT = listOf("Lidl", "ASDA", "Sainsbury's", "Tesco", "M&S", "Costco")

    var names by mutableStateOf(DEFAULT); private set
    /** Null means Any shop. */
    var current by mutableStateOf<String?>(null); private set

    fun load(c: android.content.Context) {
        val p = c.getSharedPreferences(FILE, 0)
        names = p.getString("names", null)?.split("\n")?.filter { it.isNotBlank() } ?: DEFAULT
        current = p.getString("current", null)?.takeIf { it in names }
    }

    fun pick(c: android.content.Context, shop: String?) {
        current = shop; c.getSharedPreferences(FILE, 0).edit().putString("current", shop).apply()
    }

    fun add(c: android.content.Context, name: String) {
        val n = name.trim().take(30); if (n.isEmpty()) return
        if (names.none { it.equals(n, true) }) { names = names + n; save(c) }
        pick(c, names.first { it.equals(n, true) })
    }

    fun remove(c: android.content.Context, name: String) {
        names = names - name; save(c); if (current == name) pick(c, null)
    }

    private fun save(c: android.content.Context) = c.getSharedPreferences(FILE, 0).edit().putString("names", names.joinToString("\n")).apply()
}

/** 🏪 Any shop ▾ — pick a shop's list, add a shop, or remove one. */
@Composable
private fun ShopPicker(all: List<app.kvetinka.data.ToBuyItem>, onAddShop: () -> Unit, onRemoveShop: (String) -> Unit) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    fun count(s: String?) = all.count { !it.bought && (s == null || it.shop == s) }
    androidx.compose.foundation.layout.Box(Modifier.padding(vertical = 4.dp)) {
        app.kvetinka.ui.KChip("🏪 ${Shops.current ?: "Any shop"} · ${count(Shops.current)} ▾", Shops.current != null, { open = true })
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            androidx.compose.material3.DropdownMenuItem(
                text = { Text((if (Shops.current == null) "✓  " else "     ") + "Any shop (everything) · ${count(null)}") },
                onClick = { open = false; Shops.pick(context, null) },
            )
            Shops.names.forEach { s ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text((if (Shops.current == s) "✓  " else "     ") + s + (all.count { !it.bought && it.shop == s }.takeIf { it > 0 }?.let { " · $it" } ?: "")) },
                    onClick = { open = false; Shops.pick(context, s) },
                )
            }
            androidx.compose.material3.HorizontalDivider()
            androidx.compose.material3.DropdownMenuItem(text = { Text("+  Add a shop…") }, onClick = { open = false; onAddShop() })
            Shops.current?.let { s ->
                androidx.compose.material3.DropdownMenuItem(text = { Text("🗑  Remove $s (its items move to Any shop)") }, onClick = { open = false; onRemoveShop(s) })
            }
        }
    }
}

@Composable
private fun AddShopDialog(onDone: (String?) -> Unit) {
    var name by remember { mutableStateOf("") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { onDone(null) },
        title = { Text("Add a shop") },
        text = { OutlinedTextField(name, { name = it }, singleLine = true, placeholder = { Text("e.g. Aldi") }) },
        confirmButton = { TextButton(onClick = { onDone(name) }) { Text("Add") } },
        dismissButton = { TextButton(onClick = { onDone(null) }) { Text("Cancel") } },
    )
}
