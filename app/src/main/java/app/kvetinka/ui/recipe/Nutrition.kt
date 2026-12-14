package app.kvetinka.ui.recipe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.kvetinka.data.Repository
import app.kvetinka.data.SavedItem
import app.kvetinka.ui.KCard
import kotlinx.coroutines.launch

/** "250 kcal · 12 g protein · 30 g carbs · 8 g fat · 5 g sugar · Sugar-free", or null when nothing is set. */
fun nutritionLine(s: SavedItem, short: Boolean = false): String? {
    fun g(v: Double?) = v?.let { if (it % 1.0 == 0.0) it.toInt().toString() else "%.1f".format(it) }
    val parts = buildList {
        s.caloriesKcal?.let { add("$it kcal") }
        g(s.proteinGrams)?.let { add("$it g protein") }
        if (!short) {
            g(s.carbsGrams)?.let { add("$it g carbs") }
            g(s.fatGrams)?.let { add("$it g fat") }
            g(s.sugarGrams)?.let { add("$it g sugar") }
        }
        if (s.sugarFree) add("Sugar-free")
    }
    return parts.joinToString(" · ").ifBlank { null }
}

/** Nutrition per serving on the recipe: filled from the page when it has data, otherwise optional fields. */
@Composable
fun NutritionSection(repo: Repository, s: SavedItem) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    val line = nutritionLine(s)
    KCard(
        if (line != null) "Nutrition · per serving" else "Nutrition",
        line ?: "Not added yet. Read it from the recipe page, search the web, or type it in.",
        onClick = { editing = true },
        trailing = { Text(if (line != null) "Edit" else "+", color = MaterialTheme.colorScheme.primary) },
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // 1. The recipe page's own nutrition data, when it has some.
        if (s.sourceUrl != null) androidx.compose.material3.OutlinedButton(
            enabled = !reading,
            onClick = {
                reading = true
                scope.launch {
                    val msg = when (val r = app.kvetinka.extract.RecipeExtractor.fromUrl(s.sourceUrl)) {
                        is app.kvetinka.extract.RecipeExtractor.Result.Found -> {
                            val n = r.recipe
                            if (listOf(n.caloriesKcal?.toDouble(), n.proteinGrams, n.carbsGrams, n.fatGrams, n.sugarGrams).all { it == null }) {
                                "This page has no nutrition data. Try Search the web."
                            } else {
                                repo.setNutrition(
                                    s.id, n.caloriesKcal ?: s.caloriesKcal, n.proteinGrams ?: s.proteinGrams, n.carbsGrams ?: s.carbsGrams,
                                    n.fatGrams ?: s.fatGrams, n.sugarGrams ?: s.sugarGrams, s.sugarFree || n.sugarGrams == 0.0,
                                )
                                "Nutrition added from the recipe page"
                            }
                        }
                        app.kvetinka.extract.RecipeExtractor.Result.NoRecipeData -> "This page has no nutrition data. Try Search the web."
                        is app.kvetinka.extract.RecipeExtractor.Result.Failed -> "Couldn't open the page: ${r.reason}"
                    }
                    reading = false
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                }
            },
            modifier = Modifier.weight(1f),
        ) { Text(if (reading) "Reading…" else "From recipe page", maxLines = 1) }
        // 2. Look it up on the web, then type or paste the numbers in.
        androidx.compose.material3.OutlinedButton(
            onClick = {
                val q = "${s.title} nutrition per serving calories protein carbs fat sugar"
                context.startActivity(
                    android.content.Intent(android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://www.google.com/search?q=" + android.net.Uri.encode(q)))
                )
                editing = true
            },
            modifier = Modifier.weight(1f),
        ) { Text("🔎 Search the web", maxLines = 1) }
    }
    if (editing) NutritionDialog(repo, s) { editing = false }
}

@Composable
private fun NutritionDialog(repo: Repository, s: SavedItem, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    fun d(v: Double?) = v?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }.orEmpty()
    var kcal by remember { mutableStateOf(s.caloriesKcal?.toString().orEmpty()) }
    var protein by remember { mutableStateOf(d(s.proteinGrams)) }
    var carbs by remember { mutableStateOf(d(s.carbsGrams)) }
    var fat by remember { mutableStateOf(d(s.fatGrams)) }
    var sugar by remember { mutableStateOf(d(s.sugarGrams)) }
    var sugarFree by remember { mutableStateOf(s.sugarFree) }
    fun num(t: String) = t.trim().replace(',', '.').toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nutrition per serving") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                s.servings?.let { Text("Recipe: $it", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Calories (kcal)", kcal, Modifier.weight(1f)) { kcal = it }
                    Field("Protein (g)", protein, Modifier.weight(1f)) { protein = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Carbs (g)", carbs, Modifier.weight(1f)) { carbs = it }
                    Field("Fat (g)", fat, Modifier.weight(1f)) { fat = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Field("Sugar (g)", sugar, Modifier.weight(1f)) { sugar = it }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Sugar-free", style = MaterialTheme.typography.labelLarge)
                        Switch(checked = sugarFree, onCheckedChange = { sugarFree = it })
                    }
                }
                Text("All fields are optional. Leave a box empty to clear it.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch {
                    repo.setNutrition(s.id, num(kcal)?.toInt(), num(protein), num(carbs), num(fat), num(sugar), sugarFree)
                    onDismiss()
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Field(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) =
    OutlinedTextField(
        value, { onChange(it.filter { c -> c.isDigit() || c == '.' || c == ',' }) },
        label = { Text(label, maxLines = 1) }, singleLine = true, modifier = modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
