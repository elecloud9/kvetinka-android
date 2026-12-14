package app.kvetinka.data

class Repository(private val db: KvetinkaDatabase) {
    val saves get() = db.saves()
    val categories get() = db.categories()
    val toBuy get() = db.toBuy()

    suspend fun seedIfEmpty() {
        if (db.categories().count() == 0) db.categories().insertAll(KvetinkaDatabase.DEFAULT_CATEGORIES)
    }

    /** Quick save from the share sheet. Extraction and screenshots are filled in later. */
    suspend fun quickSave(kind: SaveKind, title: String, url: String?, categoryId: Long? = null): Long =
        db.saves().insert(
            SavedItem(
                kind = kind,
                title = title.ifBlank { url ?: "Untitled save" },
                sourceUrl = url,
                sourceName = url?.let(::hostOf),
                categoryId = categoryId,
            )
        )

    /** Saves a recipe found by extraction, with its ingredients and stage-sorted steps. */
    suspend fun saveExtracted(r: app.kvetinka.extract.SchemaRecipeParser.Recipe, url: String): Long {
        val categoryId = guessCategory(r.categoryHints + r.title)?.let { db.categories().byName(it)?.id }
        val id = db.saves().insert(
            SavedItem(
                kind = SaveKind.RECIPE,
                title = r.title,
                sourceUrl = url,
                sourceName = r.siteName ?: hostOf(url),
                servings = r.servings,
                categoryId = categoryId,
                caloriesKcal = r.caloriesKcal,
                proteinGrams = r.proteinGrams,
            )
        )
        db.saves().insertIngredients(r.ingredients.mapIndexed { i, t -> Ingredient(saveId = id, position = i, originalText = t) })
        db.saves().insertSteps(r.steps.mapIndexed { i, s ->
            Step(saveId = id, position = i, stage = s.stage, title = s.title, originalText = s.text, timerSeconds = s.timerSeconds)
        })
        return id
    }

    /**
     * Saves a photo, scan or screenshot. If its text reads like a recipe, the ingredients and
     * steps are saved too, so it can be cooked from like any other recipe.
     */
    suspend fun saveFromImage(
        kind: SaveKind,
        fallbackTitle: String,
        imagePath: String,
        text: String?,
        url: String? = null,
    ): ImageSaveResult {
        val parsed = text?.let { app.kvetinka.extract.TextRecipeParser.parse(it) }
        val isRecipe = parsed?.looksLikeRecipe == true
        val title = parsed?.title?.takeIf { isRecipe } ?: fallbackTitle
        val categoryId = if (isRecipe) guessCategory(listOf(title) + parsed!!.ingredients)?.let { db.categories().byName(it)?.id } else null
        val id = db.saves().insert(
            SavedItem(
                kind = kind,
                title = title,
                sourceUrl = url,
                sourceName = url?.let(::hostOf) ?: if (kind == SaveKind.SCAN) "Scanned" else null,
                screenshotPath = imagePath,
                categoryId = categoryId,
            )
        )
        if (isRecipe) {
            db.saves().insertIngredients(parsed!!.ingredients.mapIndexed { i, t -> Ingredient(saveId = id, position = i, originalText = t) })
            db.saves().insertSteps(parsed.steps.mapIndexed { i, s ->
                Step(saveId = id, position = i, stage = s.stage, title = s.title, originalText = s.text, timerSeconds = s.timerSeconds)
            })
        }
        return ImageSaveResult(id, title, if (isRecipe) parsed!!.ingredients.size else 0, if (isRecipe) parsed!!.steps.size else 0)
    }

    data class ImageSaveResult(val id: Long, val title: String, val ingredients: Int, val steps: Int) {
        val message get() = if (ingredients + steps > 0) "$title saved: $ingredients ingredients, $steps steps" else "$title saved"
    }

    companion object {
        /** Maps the site's own category words onto the starting Kvetinka categories. */
        fun guessCategory(hints: List<String>): String? {
            val text = hints.joinToString(" ").lowercase()
            val rules = listOf(
                "Breakfast" to listOf("breakfast", "brunch", "pancake", "porridge", "granola"),
                "Baking" to listOf("bread", "cake", "loaf", "bake", "baking", "muffin", "pastry", "pastries", "bun", "roll", "scone", "pie crust"),
                "Sweets" to listOf("dessert", "sweet", "cookie", "biscuit", "candy", "chocolate", "pudding", "treat"),
                "Dinner" to listOf("dinner", "main course", "main dish", "mains", "entree", "supper", "stew", "curry", "pasta"),
                "Savory" to listOf("snack", "side", "appetizer", "starter", "savory", "savoury", "salad", "soup"),
                "Diet idea" to listOf("diet", "low carb", "low-carb", "keto", "high protein", "healthy", "vegan"),
            )
            return rules.firstOrNull { (_, words) -> words.any { w -> Regex("\\b${Regex.escape(w)}s?\\b").containsMatchIn(text) } }?.first
        }


        fun hostOf(url: String): String? =
            runCatching { java.net.URI(url).host?.removePrefix("www.") }.getOrNull()
    }
}
