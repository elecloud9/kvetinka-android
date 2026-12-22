// Copyright (c) 2026 elecloud9. Licensed under the PolyForm Noncommercial License 1.0.0 - see LICENSE.
package app.kvetinka.ui.recipe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.kvetinka.chart.RecipeChartBuilder
import app.kvetinka.data.Ingredient
import app.kvetinka.data.SavedItem
import app.kvetinka.data.Step
import app.kvetinka.scale.Scaler
import app.kvetinka.translate.LocalTranslation
import app.kvetinka.ui.theme.LocalTweakColors
import app.kvetinka.units.LocalUnitSystem
import app.kvetinka.units.UnitSystem
import app.kvetinka.units.ingredientIn
import app.kvetinka.units.stepIn

/** The whole recipe as a chart, with your changes, amounts, units and language as in the recipe. */
@Composable
internal fun ChartBody(
    s: SavedItem,
    ingredients: List<Ingredient>,
    steps: List<Step>,
    factor: Double,
    onFactor: (Double) -> Unit,
    onUnits: (UnitSystem) -> Unit,
    onCook: (Int) -> Unit,
) {
    val tr = LocalTranslation.current
    val units = LocalUnitSystem.current
    val names = ingredients.map { tr.tr(it.tweakText ?: it.originalText) }
    val method = steps.map { stepIn(tr.tr(it.tweakText ?: it.originalText), units) }
    val chart = remember(names, method) { RecipeChartBuilder.build(names, method) }
    val lines = ingredients.mapIndexed { i, ing ->
        ChartLine(ingredientIn(Scaler.scaleLine(names[i], factor), units), ing.tweakText != null)
    }
    var open by remember { mutableStateOf<Int?>(null) }
    open?.takeIf { it in method.indices }?.let { i ->
        AlertDialog(
            onDismissRequest = { open = null },
            title = { Text("Step ${i + 1} of ${method.size}") },
            text = { Text(method[i], style = MaterialTheme.typography.bodyLarge, modifier = Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { open = null; onCook(i) }) { Text("Cook from here") } },
            dismissButton = { TextButton(onClick = { open = null }) { Text("Close") } },
        )
    }
    var customScale by remember { mutableStateOf(false) }
    if (customScale) ScaleDialog(s, factor, onDismiss = { customScale = false }) { onFactor(it); customScale = false }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 6.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // The same choices as in Recipe, so changing one here changes it there too.
        RecipeControls(s, units, onUnits, factor, onFactor, onCustom = { customScale = true })
        RecipeChartTable(chart, lines, LocalTweakColors.current.text, onStep = { open = it })
        Text(
            "Read from left to right, and swipe sideways if there is more. Tap a box for the full step. Kvetinka works the chart out from the method, so if something looks wrong, reword that step in Recipe.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
