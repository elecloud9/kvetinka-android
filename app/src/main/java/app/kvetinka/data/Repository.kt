package app.kvetinka.data

class Repository(private val db: KvetinkaDatabase) {
    /** Writes everything to the main database file, so a backup copy is complete. */
    fun checkpoint() {
        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
    }

    /** Closes the database before a restore replaces it. */
    fun close() = db.close()

    val saves get() = db.saves()
    val categories get() = db.categories()

    /** Per-serving nutrition typed in by hand. Empty values clear a field. */
    suspend fun setNutrition(id: Long, kcal: Int?, protein: Double?, carbs: Double?, fat: Double?, sugar: Double?, sugarFree: Boolean) {
        val s = db.saves().get(id) ?: return
        db.saves().update(
            s.copy(
                caloriesKcal = kcal, proteinGrams = protein, carbsGrams = carbs, fatGrams = fat, sugarGrams = sugar,
                sugarFree = sugarFree,
                nutritionEnabled = listOf(kcal, protein, carbs, fat, sugar).any { it != null } || sugarFree,
            )
        )
    }
    val reminders get() = db.reminders()
    val toBuy get() = db.toBuy()

    suspend fun seedIfEmpty() {
        if (db.categories().count() == 0) db.categories().insertAll(KvetinkaDatabase.DEFAULT_CATEGORIES)
        airFryerCategory()
    }

    /** Adds to the shopping list, skipping anything already on it (not yet bought). Returns how many were added. */
    suspend fun addToBuy(names: List<String>, saveId: Long?, shop: String? = null): Int {
        var n = 0
        for (raw in names) {
            val name = raw.trim().removePrefix("•").trim()
            if (name.isEmpty() || db.toBuy().openWithName(name, shop) > 0) continue
            db.toBuy().insert(ToBuyItem(name = name, forSaveId = saveId, shop = shop)); n++
        }
        return n
    }

    /** The Air fryer category, added for everyone (also on phones set up before it existed). */
    suspend fun airFryerCategory(): Long =
        db.categories().byName("Air fryer")?.id ?: db.categories().insert(
            Category(name = "Air fryer", description = "Air fryer recipes and conversions", sortOrder = db.categories().maxSort() + 1)
        )

    /** Change a line your way: the original is kept and shown underneath. Blank clears the change. */
    suspend fun tweakIngredient(ing: Ingredient, text: String?) =
        db.saves().updateIngredient(ing.copy(tweakText = text?.trim()?.takeIf { it.isNotEmpty() && it != ing.originalText }))

    suspend fun tweakStep(step: Step, text: String?, timerMinutes: Int?) =
        db.saves().updateStep(step.copy(
            tweakText = text?.trim()?.takeIf { it.isNotEmpty() && it != step.originalText },
            timerSeconds = timerMinutes?.takeIf { it > 0 }?.let { it * 60 },
        ))

    suspend fun addIngredient(saveId: Long, text: String) {
        val pos = (db.saves().ingredientsOnce(saveId).maxOfOrNull { it.position } ?: -1) + 1
        db.saves().insertIngredients(listOf(Ingredient(saveId = saveId, position = pos, originalText = text.trim())))
    }

    suspend fun addStep(saveId: Long, text: String, timerMinutes: Int?) {
        val steps = db.saves().stepsOnce(saveId)
        val pos = (steps.maxOfOrNull { it.position } ?: -1) + 1
        val stage = steps.lastOrNull()?.stage ?: CookStage.COOK
        db.saves().insertSteps(listOf(Step(saveId = saveId, position = pos, stage = stage, title = "", originalText = text.trim(),
            timerSeconds = timerMinutes?.takeIf { it > 0 }?.let { it * 60 })))
    }

    /**
     * Makes your own copy of a recipe: amounts scaled by [factor], your tweaks kept as the new
     * text, and optionally converted for the air fryer. The original is left as it was.
     */
    suspend fun copyRecipe(id: Long, factor: Double, airFryer: Boolean): Long? {
        val src = db.saves().get(id) ?: return null
        val suffix = listOfNotNull(
            if (factor != 1.0) app.kvetinka.scale.Scaler.label(factor) else null,
            if (airFryer) "air fryer" else null,
        ).joinToString(", ").ifEmpty { "my version" }
        val servings = src.servings?.let { sv ->
            app.kvetinka.scale.Scaler.servingsNumber(sv)?.let { n ->
                val scaled = Math.round(n * factor).toInt().coerceAtLeast(1)
                sv.replaceFirst(n.toString(), scaled.toString())
            } ?: sv
        }
        val newId = db.saves().insert(src.copy(
            id = 0,
            title = "${src.title} ($suffix)",
            servings = servings,
            categoryId = if (airFryer) airFryerCategory() else src.categoryId,
            favorite = false, pinned = false,
            createdAt = System.currentTimeMillis(), lastOpenedAt = null,
        ))
        db.saves().insertIngredients(db.saves().ingredientsOnce(id).map {
            Ingredient(saveId = newId, position = it.position,
                originalText = app.kvetinka.scale.Scaler.scaleLine(it.tweakText ?: it.originalText, factor))
        })
        db.saves().insertSteps(db.saves().stepsOnce(id).map {
            val text = it.tweakText ?: it.originalText
            Step(saveId = newId, position = it.position, stage = it.stage, title = it.title,
                originalText = if (airFryer) app.kvetinka.scale.AirFryer.step(text) else text,
                timerSeconds = if (airFryer) app.kvetinka.scale.AirFryer.timerSeconds(it.timerSeconds) else it.timerSeconds)
        })
        return newId
    }

    /** Quick save from the share sheet. Extraction and screenshots are filled in later. */
    suspend fun quickSave(kind: SaveKind, title: String, url: String?, categoryId: Long? = null, author: String? = null): Long =
        db.saves().insert(
            SavedItem(
                kind = kind,
                title = title.ifBlank { url ?: "Untitled save" },
                sourceUrl = url,
                sourceName = url?.let(::hostOf),
                author = author,
                categoryId = categoryId,
            )
        )

    suspend fun rename(id: Long, title: String) {
        val s = db.saves().get(id) ?: return
        title.trim().takeIf { it.isNotEmpty() }?.let { db.saves().update(s.copy(title = it)) }
    }

    /** Fix a line that was read wrongly. Empty text removes it. */
    suspend fun editIngredient(ing: Ingredient, text: String) =
        if (text.isBlank()) db.saves().deleteIngredient(ing) else db.saves().updateIngredient(ing.copy(originalText = text.trim()))

    suspend fun editStep(step: Step, text: String) =
        if (text.isBlank()) db.saves().deleteStep(step) else db.saves().updateStep(step.copy(originalText = text.trim()))

    /**
     * Puts several saves of the same dish together in one recipe: the recipe text, every
     * screenshot and photo (kept as photos on the recipe), notes, link and author. The
     * others are removed. Returns the id that was kept.
     */
    suspend fun merge(ids: List<Long>): Long? {
        val saves = ids.mapNotNull { db.saves().get(it) }
        if (saves.size < 2) return saves.firstOrNull()?.id
        // Keep the one that already has a recipe, else the oldest.
        val keep = saves.firstOrNull { hasRecipe(it.id) } ?: saves.minBy { it.createdAt }
        var merged = keep
        val keepHasRecipe = hasRecipe(keep.id)
        for (o in saves) {
            if (o.id == keep.id) continue
            if (!keepHasRecipe && hasRecipe(o.id)) {
                db.saves().moveIngredients(o.id, keep.id); db.saves().moveSteps(o.id, keep.id)
            }
            db.saves().moveNotes(o.id, keep.id)
            o.screenshotPath?.let { path ->
                if (merged.screenshotPath == null) merged = merged.copy(screenshotPath = path)
                else db.saves().insertNote(Note(saveId = keep.id, kind = NoteKind.PHOTO, filePath = path, createdAt = o.createdAt))
            }
            merged = merged.copy(
                sourceUrl = merged.sourceUrl ?: o.sourceUrl,
                sourceName = merged.sourceName ?: o.sourceName,
                author = merged.author ?: o.author,
                categoryId = merged.categoryId ?: o.categoryId,
                servings = merged.servings ?: o.servings,
                favorite = merged.favorite || o.favorite,
                pinned = merged.pinned || o.pinned,
                kind = if (merged.kind == SaveKind.RECIPE || o.kind != SaveKind.RECIPE) merged.kind else SaveKind.RECIPE,
            )
            db.saves().delete(o) // Files now belong to the kept recipe, so they stay.
        }
        db.saves().update(merged)
        return keep.id
    }

    /** Another save that looks like the same dish: same page, or the same/similar name. */
    data class SameDish(val save: SavedItem, val samePage: Boolean)

    suspend fun findSameDish(id: Long): SameDish? {
        val me = db.saves().get(id) ?: return null
        val others = db.saves().allOnce().filter { it.id != id }
        me.sourceUrl?.let { u -> val k = UrlKey.of(u); others.firstOrNull { it.sourceUrl != null && UrlKey.of(it.sourceUrl) == k }?.let { return SameDish(it, true) } }
        // Exactly the same dish name: join without asking. Similar names: ask.
        return others.firstOrNull { DishName.same(me.title, it.title) }
            ?.let { SameDish(it, samePage = DishName.core(me.title) == DishName.core(it.title)) }
    }

    /**
     * Saves that look like the same dish (same page, or the same name once "recipe", "easy",
     * site names and so on are set aside), in groups of two or more. Newest group first.
     */
    suspend fun sameDishGroups(): List<List<SavedItem>> {
        val all = db.saves().allOnce().sortedBy { it.createdAt }
        val groupOf = HashMap<Long, Int>()
        val groups = mutableListOf<MutableList<SavedItem>>()
        for (s in all) {
            val match = groups.indexOfFirst { g ->
                g.any { o ->
                    (s.sourceUrl != null && o.sourceUrl != null && UrlKey.of(s.sourceUrl) == UrlKey.of(o.sourceUrl)) ||
                        DishName.same(s.title, o.title)
                }
            }
            if (match >= 0) { groups[match] += s; groupOf[s.id] = match } else { groups += mutableListOf(s); groupOf[s.id] = groups.size - 1 }
        }
        return groups.filter { it.size >= 2 }.sortedByDescending { g -> g.maxOf { it.createdAt } }
    }

    /** Edit the "Recipe by … · site" line by hand. */
    suspend fun setSource(id: Long, author: String?, site: String?) {
        val s = db.saves().get(id) ?: return
        db.saves().update(s.copy(author = author?.trim()?.ifBlank { null }, sourceName = site?.trim()?.ifBlank { null }))
    }

    /** Everything that belongs to a deleted save, so Undo can put it back exactly. */
    data class DeletedSave(val save: SavedItem, val ingredients: List<Ingredient>, val steps: List<Step>, val notes: List<Note>) {
        /** Photos, screenshots and voice notes on the phone that go with it. */
        val files: List<String> get() = listOfNotNull(save.screenshotPath) + notes.mapNotNull { it.filePath }
    }

    /** Deletes a save with its ingredients, steps and notes. Files stay until [purgeFiles]. */
    suspend fun delete(id: Long): DeletedSave? {
        val save = db.saves().get(id) ?: return null
        val snapshot = DeletedSave(save, db.saves().ingredientsOnce(id), db.saves().stepsOnce(id), db.saves().notesOnce(id))
        db.saves().delete(save)
        return snapshot
    }

    /** Undo: puts a deleted save back with the same id. */
    suspend fun restore(d: DeletedSave) {
        db.saves().insertWithId(d.save)
        if (d.ingredients.isNotEmpty()) db.saves().insertIngredients(d.ingredients)
        if (d.steps.isNotEmpty()) db.saves().insertSteps(d.steps)
        if (d.notes.isNotEmpty()) db.saves().insertNotes(d.notes)
    }

    /** Removes a deleted save's photos and files once Undo is no longer offered. */
    fun purgeFiles(context: android.content.Context, d: DeletedSave) {
        d.files.forEach { runCatching { java.io.File(context.filesDir, it).delete() } }
    }

    /** An earlier link save of the same page (ignoring tracking bits), or null. */
    suspend fun findByUrl(url: String): SavedItem? {
        val key = UrlKey.of(url)
        return db.saves().linkSavesOnce().firstOrNull { it.sourceUrl != null && UrlKey.of(it.sourceUrl) == key }
    }

    /** True when the save already has ingredients or steps to cook from. */
    suspend fun hasRecipe(id: Long): Boolean =
        db.saves().ingredientsOnce(id).isNotEmpty() || db.saves().stepsOnce(id).isNotEmpty()

    /**
     * Saves a recipe found by extraction, with its ingredients and stage-sorted steps.
     * With [intoId], fills in an earlier link-only save of the same page instead of adding a new one.
     */
    suspend fun saveExtracted(r: app.kvetinka.extract.SchemaRecipeParser.Recipe, url: String, intoId: Long? = null, sharedText: String? = null): Long {
        val author = app.kvetinka.extract.Attribution.guess(pageAuthor = r.author, sharedText = sharedText, url = url)
        val categoryId = guessCategory(r.categoryHints + r.title)?.let { db.categories().byName(it)?.id }
        val existing = intoId?.let { db.saves().get(it) }
        val id = if (existing != null) {
            db.saves().update(
                existing.copy(
                    kind = SaveKind.RECIPE,
                    title = r.title,
                    sourceName = r.siteName ?: existing.sourceName ?: hostOf(url),
                    author = existing.author ?: author,
                    publishedAt = r.datePublished ?: existing.publishedAt,
                    servings = r.servings ?: existing.servings,
                    categoryId = existing.categoryId ?: categoryId,
                    caloriesKcal = r.caloriesKcal ?: existing.caloriesKcal,
                    proteinGrams = r.proteinGrams ?: existing.proteinGrams,
                    carbsGrams = r.carbsGrams ?: existing.carbsGrams,
                    fatGrams = r.fatGrams ?: existing.fatGrams,
                    sugarGrams = r.sugarGrams ?: existing.sugarGrams,
                    nutritionEnabled = existing.nutritionEnabled || r.caloriesKcal != null || r.proteinGrams != null,
                )
            )
            existing.id
        } else db.saves().insert(
            SavedItem(
                kind = SaveKind.RECIPE,
                title = r.title,
                sourceUrl = url,
                sourceName = r.siteName ?: hostOf(url),
                author = author,
                publishedAt = r.datePublished,
                servings = r.servings,
                categoryId = categoryId,
                caloriesKcal = r.caloriesKcal,
                proteinGrams = r.proteinGrams,
                carbsGrams = r.carbsGrams,
                fatGrams = r.fatGrams,
                sugarGrams = r.sugarGrams,
                // Filled from the page's own nutrition data when it has some.
                nutritionEnabled = r.caloriesKcal != null || r.proteinGrams != null,
            )
        )
        // Reading the same page again replaces the lines instead of adding a second copy.
        if (existing != null) { db.saves().clearIngredients(id); db.saves().clearSteps(id) }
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
        titleHint: String? = null,
    ): ImageSaveResult {
        // Safe OCR clean-up first ("9o0g" → "900g"); anything still odd is flagged on the recipe.
        val parsed = text?.let { t -> app.kvetinka.extract.TextRecipeParser.parse(t.lines().joinToString("\n") { app.kvetinka.extract.OcrSanity.fix(it) }, titleHint) }
        val isRecipe = parsed?.looksLikeRecipe == true
        val title = parsed?.title?.takeIf { isRecipe } ?: fallbackTitle
        val categoryId = if (isRecipe) guessCategory(listOf(title) + parsed!!.ingredients)?.let { db.categories().byName(it)?.id } else null
        val id = db.saves().insert(
            SavedItem(
                kind = kind,
                title = title,
                sourceUrl = url,
                sourceName = url?.let(::hostOf),
                screenshotPath = imagePath,
                author = app.kvetinka.extract.Attribution.guess(url = url, ocrText = text),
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

    /**
     * Deletes one photo or screenshot from the app: from its recipe and from the phone's
     * Kvetinka storage. The recipe itself stays.
     */
    suspend fun deletePhoto(context: android.content.Context, path: String) {
        db.saves().deletePhotoNotes(path)
        for (s in db.saves().withScreenshot(path)) {
            // The next screenshot of the same recipe takes its place, if there is one.
            val next = db.saves().photosOnce(s.id).firstOrNull { it.text == SCREENSHOT_NOTE }
            if (next != null) db.saves().deleteNote(next)
            db.saves().update(s.copy(screenshotPath = next?.filePath))
        }
        java.io.File(context.filesDir, path).delete()
    }

    /** Adds more screenshots (already copied in) to a recipe, as photos in the order given. */
    suspend fun addScreenshots(saveId: Long, paths: List<String>) {
        val now = System.currentTimeMillis()
        paths.forEachIndexed { i, p -> db.saves().insertNote(Note(saveId = saveId, kind = NoteKind.PHOTO, filePath = p, text = SCREENSHOT_NOTE, createdAt = now + i)) }
    }

    /**
     * Reads the recipe from all of a save's screenshots together (page 1, page 2…) and puts it in
     * the recipe, replacing what was read before. Returns ingredients and steps found.
     */
    suspend fun readScreenshots(saveId: Long, texts: List<String>, titleHint: String?): Pair<Int, Int> {
        val joined = texts.joinToString("\n").lines().joinToString("\n") { app.kvetinka.extract.OcrSanity.fix(it) }
        val parsed = app.kvetinka.extract.TextRecipeParser.parse(joined, titleHint)
        if (!parsed.looksLikeRecipe) return 0 to 0
        db.saves().clearIngredients(saveId); db.saves().clearSteps(saveId)
        db.saves().insertIngredients(parsed.ingredients.mapIndexed { i, t -> Ingredient(saveId = saveId, position = i, originalText = t) })
        db.saves().insertSteps(parsed.steps.mapIndexed { i, s ->
            Step(saveId = saveId, position = i, stage = s.stage, title = s.title, originalText = s.text, timerSeconds = s.timerSeconds)
        })
        db.saves().get(saveId)?.let { s ->
            val t = parsed.title
            if (t != null && (s.title.startsWith("Screenshot", true) || s.title.isBlank())) db.saves().update(s.copy(title = t))
        }
        return parsed.ingredients.size to parsed.steps.size
    }

    data class ImageSaveResult(val id: Long, val title: String, val ingredients: Int, val steps: Int) {
        val message get() = if (ingredients + steps > 0) "$title saved: $ingredients ingredients, $steps steps" else "$title saved"
    }

    companion object {
        /** Marks a photo note as a recipe screenshot (read with the others), not a food photo. */
        const val SCREENSHOT_NOTE = "📸 Screenshot"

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
