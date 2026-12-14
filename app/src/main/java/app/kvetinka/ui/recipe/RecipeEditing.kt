package app.kvetinka.ui.recipe

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.kvetinka.data.Ingredient
import app.kvetinka.data.Repository
import app.kvetinka.data.SavedItem
import app.kvetinka.data.Step
import app.kvetinka.scale.Scaler
import app.kvetinka.ui.KChip
import kotlinx.coroutines.launch

/** What the change dialog is editing. */
sealed interface LineEdit {
    data class OfIngredient(val ing: Ingredient) : LineEdit
    data class OfStep(val step: Step) : LineEdit
    data object NewIngredient : LineEdit
    data object NewStep : LineEdit
}

/** ½× · 1× · 2× · 3× · Other, plus Make a copy. */
@Composable
internal fun ScaleRow(s: SavedItem, factor: Double, onFactor: (Double) -> Unit, onCustom: () -> Unit, onCopy: () -> Unit, editMode: Boolean, onEdit: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KChip(if (editMode) "✓ Done editing" else "✎ Edit", editMode, onEdit)
            KChip("📄 Copy to edit", false, onCopy)
        }
        if (editMode) Text(
            "Tap any ingredient or step to change it (🎙 to dictate). Your changes show in colour, with the original underneath.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("⚖", style = MaterialTheme.typography.titleMedium)
            listOf(0.5, 1.0, 2.0, 3.0).forEach { f -> KChip(Scaler.label(f), factor == f, { onFactor(f) }) }
            KChip(if (factor in listOf(0.5, 1.0, 2.0, 3.0)) "Other…" else Scaler.label(factor), factor !in listOf(0.5, 1.0, 2.0, 3.0), onCustom)
        }
        val serves = Scaler.servingsNumber(s.servings)
        if (factor != 1.0) {
            Text(
                (if (serves != null) "Makes about ${Math.round(serves * factor).coerceAtLeast(1L)} instead of $serves. " else "Amounts are ${Scaler.label(factor)}. ") +
                    "Cooking times don't scale the same way: a bigger tin or deeper dish usually needs longer, so check it's done. Hold a step to change its time.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** Scale by a number, or by servings when the recipe says how many it serves. */
@Composable
internal fun ScaleDialog(s: SavedItem, factor: Double, onDismiss: () -> Unit, onSet: (Double) -> Unit) {
    val serves = Scaler.servingsNumber(s.servings)
    var text by remember { mutableStateOf(if (serves != null) Math.round(serves * factor).toString() else Scaler.format(factor, false)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (serves != null) "How many servings?" else "How much?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text, onValueChange = { v -> text = v.filter { it.isDigit() || it == '.' || it == ',' }.take(5) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = { Text(if (serves != null) "Servings (recipe makes $serves)" else "Times the recipe, e.g. 1.5") },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val v = text.replace(',', '.').toDoubleOrNull()
                if (v != null && v > 0) onSet(if (serves != null) v / serves else v.coerceIn(0.1, 20.0)) else onDismiss()
            }) { Text("Use") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Make your own copy: with the amounts as shown, and optionally for the air fryer. */
@Composable
internal fun CopyDialog(repo: Repository, s: SavedItem, factor: Double, onDone: (Long?) -> Unit) {
    val scope = rememberCoroutineScope()
    var useScale by remember { mutableStateOf(factor != 1.0) }
    var airFryer by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        title = { Text("Make your own copy") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("The original stays as it is. In the copy you can change anything.", style = MaterialTheme.typography.bodyMedium)
                if (factor != 1.0) Row(Modifier.fillMaxWidth().clickable { useScale = !useScale }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(useScale, { useScale = it }); Text("Use the ${Scaler.label(factor)} amounts")
                }
                Row(Modifier.fillMaxWidth().clickable { airFryer = !airFryer }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(airFryer, { airFryer = it }); Text("🌀 Convert for the air fryer")
                }
                if (airFryer) Text(
                    "Oven temperatures go down about 20°C (25°F) and cooking times about 20%. Check early the first time. It goes in your Air fryer category.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch { onDone(repo.copyRecipe(s.id, if (useScale) factor else 1.0, airFryer)) }
            }) { Text("Make copy") }
        },
        dismissButton = { TextButton(onClick = { onDone(null) }) { Text("Cancel") } },
    )
}

/** Change, add or remove an ingredient or step. Changes are kept next to the original. */
@Composable
internal fun ChangeLineDialog(repo: Repository, saveId: Long, e: LineEdit, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val (initial, original, isStep) = when (e) {
        is LineEdit.OfIngredient -> Triple(e.ing.tweakText ?: e.ing.originalText, e.ing.originalText, false)
        is LineEdit.OfStep -> Triple(e.step.tweakText ?: e.step.originalText, e.step.originalText, true)
        LineEdit.NewIngredient -> Triple("", null, false)
        LineEdit.NewStep -> Triple("", null, true)
    }
    val changed = (e as? LineEdit.OfIngredient)?.ing?.tweakText != null || (e as? LineEdit.OfStep)?.step?.tweakText != null
    var text by remember { mutableStateOf(initial) }
    var minutes by remember { mutableStateOf(((e as? LineEdit.OfStep)?.step?.timerSeconds?.div(60))?.toString() ?: "") }
    var fixReading by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val dictate = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { r ->
        val said = r.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!said.isNullOrBlank()) text = said.replaceFirstChar { it.uppercase() }
    }
    fun startDictation() {
        val i = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, if (isStep) "Say the step" else "Say the ingredient")
        runCatching { app.kvetinka.security.AppLock.skipNextLock(); dictate.launch(i) }
            .onFailure { android.widget.Toast.makeText(context, "No voice typing on this phone", android.widget.Toast.LENGTH_LONG).show() }
    }
    AlertDialog(
        onDismissRequest = onDone,
        title = {
            Text(when (e) {
                LineEdit.NewIngredient -> "Add an ingredient"
                LineEdit.NewStep -> "Add a step"
                is LineEdit.OfIngredient -> "Change ingredient"
                is LineEdit.OfStep -> "Change step"
            })
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (e is LineEdit.OfIngredient) {
                    androidx.compose.material3.FilledTonalButton(onClick = {
                        scope.launch {
                            val shop = app.kvetinka.ui.screens.Shops.current
                            val n = repo.addToBuy(listOf(text), saveId, shop)
                            android.widget.Toast.makeText(context, if (n > 0) "🛒 Added to your ${shop ?: "shopping"} list" else "Already on your ${shop ?: "shopping"} list", android.widget.Toast.LENGTH_SHORT).show()
                            onDone()
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("🛒 Add to shopping list") }
                }
                OutlinedTextField(text, { text = it }, minLines = if (isStep) 3 else 1, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(if (isStep) "e.g. Bake for 25 minutes until golden" else "e.g. 200 g flour") },
                    trailingIcon = { TextButton(onClick = { startDictation() }) { Text("🎙") } })
                if (isStep) OutlinedTextField(
                    value = minutes, onValueChange = { v -> minutes = v.filter { it.isDigit() }.take(4) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text("Timer minutes (empty for none)") }, modifier = Modifier.fillMaxWidth(),
                )
                if (original != null) {
                    Text("Original: $original", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().clickable { fixReading = !fixReading }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(fixReading, { fixReading = it })
                        Text("It was read wrong: correct the original instead", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val mins = minutes.toIntOrNull()
                scope.launch {
                    when (e) {
                        LineEdit.NewIngredient -> if (text.isNotBlank()) repo.addIngredient(saveId, text)
                        LineEdit.NewStep -> if (text.isNotBlank()) repo.addStep(saveId, text, mins)
                        is LineEdit.OfIngredient ->
                            if (fixReading) repo.editIngredient(e.ing.copy(tweakText = null), text) else repo.tweakIngredient(e.ing, text)
                        is LineEdit.OfStep ->
                            if (fixReading) {
                                repo.editStep(e.step.copy(tweakText = null, timerSeconds = mins?.takeIf { it > 0 }?.let { it * 60 }), text)
                            } else repo.tweakStep(e.step, text, mins)
                    }
                    onDone()
                }
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (changed) TextButton(onClick = {
                    scope.launch {
                        when (e) {
                            is LineEdit.OfIngredient -> repo.tweakIngredient(e.ing, null)
                            is LineEdit.OfStep -> repo.tweakStep(e.step, null, e.step.timerSeconds?.div(60))
                            else -> {}
                        }
                        onDone()
                    }
                }) { Text("Undo change") }
                if (original != null) TextButton(onClick = {
                    scope.launch {
                        when (e) {
                            is LineEdit.OfIngredient -> repo.editIngredient(e.ing, "")
                            is LineEdit.OfStep -> repo.editStep(e.step, "")
                            else -> {}
                        }
                        onDone()
                    }
                }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDone) { Text("Cancel") }
            }
        },
    )
}
