package app.kvetinka.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kvetinka.data.Repository
import app.kvetinka.data.SaveKind
import app.kvetinka.ui.Eyebrow
import app.kvetinka.ui.KCard
import app.kvetinka.ui.ScreenHeader
import app.kvetinka.ui.recipe.RecipeActivity
import app.kvetinka.ui.recipe.nutritionLine

private enum class NutriFilter(val label: String) {
    ALL("All"), PROTEIN("High protein"), LIGHT("Under 400 kcal"), SUGAR_FREE("Sugar-free"), MISSING("Not filled in")
}

/** Nutrition tab: recipes by calories and protein per serving, with quick filters. */
@Composable
fun NutritionScreen(repo: Repository) {
    val context = LocalContext.current
    val saves by repo.saves.activeSaves().collectAsStateWithLifecycle(initialValue = emptyList())
    var filter by rememberSaveable { mutableStateOf(NutriFilter.ALL) }
    val recipes = saves.filter { it.kind == SaveKind.RECIPE || it.kind == SaveKind.SCREENSHOT || it.nutritionEnabled }
    val withData = recipes.filter { nutritionLine(it) != null }
    val shown = when (filter) {
        NutriFilter.ALL -> withData.sortedBy { it.caloriesKcal ?: Int.MAX_VALUE }
        NutriFilter.PROTEIN -> withData.filter { (it.proteinGrams ?: 0.0) >= 20.0 }.sortedByDescending { it.proteinGrams }
        NutriFilter.LIGHT -> withData.filter { (it.caloriesKcal ?: Int.MAX_VALUE) < 400 }.sortedBy { it.caloriesKcal }
        NutriFilter.SUGAR_FREE -> withData.filter { it.sugarFree || it.sugarGrams == 0.0 }
        NutriFilter.MISSING -> recipes.filter { nutritionLine(it) == null }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenHeader("Your recipe library", "Nutrition", "Calories and protein per serving, then carbs, fat and sugar.") }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NutriFilter.entries.forEach { f ->
                    FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label, maxLines = 1, softWrap = false) })
                }
            }
        }
        item {
            Eyebrow(
                if (filter == NutriFilter.MISSING) "${shown.size} recipes without nutrition · open one to add it"
                else "${shown.size} recipes · ${recipes.size - withData.size} not filled in yet",
                Modifier.padding(top = 4.dp),
            )
        }
        if (shown.isEmpty()) item {
            Text(
                if (withData.isEmpty()) "No nutrition yet. Recipes from websites often fill it in by themselves. For others, open the recipe and tap Add nutrition."
                else "Nothing matches this filter.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(shown, key = { it.id }) { s ->
            KCard(s.title, nutritionLine(s) ?: "Tap to add nutrition", onClick = { RecipeActivity.open(context, s.id) })
        }
    }
}
