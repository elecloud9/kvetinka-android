package app.kvetinka.ui.recipe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.kvetinka.data.SavedItem
import app.kvetinka.scale.Scaler
import app.kvetinka.translate.Lang
import app.kvetinka.translate.LocalTranslation
import app.kvetinka.translate.RecipeTranslator
import app.kvetinka.ui.KChip
import app.kvetinka.units.UnitSystem

private fun unitIcon(u: UnitSystem) = when (u) {
    UnitSystem.ORIGINAL -> "✒️"
    UnitSystem.METRIC -> "🥄"
    UnitSystem.IMPERIAL -> "🥛"
}

/** One entry in a control's dropdown. */
private class Choice(val label: String, val selected: Boolean = false, val onClick: () -> Unit)

/** An icon chip that opens a dropdown. Shows the icon, plus a short value when it isn't the default. */
@Composable
private fun IconDropdown(icon: String, value: String?, active: Boolean, choices: List<Choice?>, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        KChip(if (value != null) "$icon $value ▾" else "$icon ▾", active, { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { c ->
                if (c == null) HorizontalDivider()
                else DropdownMenuItem(
                    text = {
                        Text(
                            (if (c.selected) "✓  " else "     ") + c.label,
                            fontWeight = if (c.selected) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    onClick = { open = false; c.onClick() },
                )
            }
        }
    }
}

/**
 * ✒ As written · 🌐 Language · 📝 Edit · ⚖× Scale, as four small dropdowns in one row.
 * The chart leaves out Edit by passing no [onEdit].
 * Any explanation (translating, editing, scaled amounts) shows underneath.
 */
@Composable
internal fun RecipeControls(
    s: SavedItem,
    units: UnitSystem,
    onUnits: (UnitSystem) -> Unit,
    factor: Double,
    onFactor: (Double) -> Unit,
    onCustom: () -> Unit,
    editMode: Boolean = false,
    onEdit: (() -> Unit)? = null,
    onCopy: () -> Unit = {},
) {
    val t = LocalTranslation.current
    val presets = listOf(0.5, 1.0, 2.0, 3.0)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // Units show as an icon only: ✒️ as written, 🥄 metric (ml, g), 🥛 imperial (cups, oz).
            IconDropdown(
                unitIcon(units), null, units != UnitSystem.ORIGINAL,
                UnitSystem.entries.map { u -> Choice(unitIcon(u) + "  " + u.label, units == u) { onUnits(u) } },
            )
            IconDropdown(
                "🌐", t.target?.code?.uppercase(), t.target != null,
                listOf(Choice("Original", t.target == null) { t.set(null) }) +
                    Lang.entries.map { l -> Choice(l.label, t.target == l) { t.set(l) } },
            )
            if (onEdit != null) IconDropdown(
                "📝", if (editMode) "Editing" else null, editMode,
                listOf(
                    Choice(if (editMode) "Done editing" else "Edit this recipe", editMode, onEdit),
                    Choice("Copy to edit…", false, onCopy),
                ),
            )
            IconDropdown(
                "⚖️×", if (factor == 1.0) null else Scaler.label(factor), factor != 1.0,
                presets.map { f -> Choice(Scaler.label(f), factor == f) { onFactor(f) } } +
                    listOf(null, Choice(if (factor in presets) "Other amount…" else "Other: ${Scaler.label(factor)}", factor !in presets, onCustom)),
            )
        }
        val trStatus = when {
            t.target == null -> null
            t.busy -> "Translating… The first time, the language is downloaded once (about 30 MB), then it works offline."
            t.error != null -> "Couldn't translate: ${t.error}. Check the internet for the first download."
            t.from == t.target.code -> "This recipe is already in ${t.target.label}."
            else -> "Translated from ${RecipeTranslator.nameOf(t.from)} on your phone." + if (onEdit != null) " The original is shown underneath each line." else ""
        }
        val note = MaterialTheme.typography.bodySmall
        val c = MaterialTheme.colorScheme.primary
        if (trStatus != null) Text(trStatus, style = note, color = c)
        if (editMode) Text("Tap any ingredient or step to change it (🎙 to dictate). Your changes show in colour, with the original underneath.", style = note, color = c)
        if (factor != 1.0) {
            val serves = Scaler.servingsNumber(s.servings)
            Text(
                (if (serves != null) "Makes about ${Math.round(serves * factor).coerceAtLeast(1L)} instead of $serves. " else "Amounts are ${Scaler.label(factor)}. ") +
                    "Cooking times don't scale the same way: a bigger tin or deeper dish usually needs longer, so check it's done.",
                style = note, color = c,
            )
        }
    }
}
