package app.kvetinka.sharing

import android.util.Base64
import app.kvetinka.data.CookStage
import app.kvetinka.data.Ingredient
import app.kvetinka.data.SavedItem
import app.kvetinka.data.Step
import org.json.JSONArray
import org.json.JSONObject

/**
 * A recipe packed for sharing with family: the `.kvetinka` file format.
 *
 * Shared: title, source, servings, category name, ingredients and steps (with your tweaks marked
 * as tweaks), timers, nutrition, and photos.
 * Never shared: personal notes and voice memos.
 */
data class RecipePackage(
    val title: String,
    val sourceUrl: String?,
    val sourceName: String?,
    /** The original publisher. Never replaced by whoever passes it on. */
    val author: String?,
    val publishedAt: String?,
    val servings: String?,
    val category: String?,
    val ingredients: List<Line>,
    val steps: List<StepLine>,
    val caloriesKcal: Int?,
    val proteinGrams: Double?,
    val sharedBy: String?,
    /** JPEG/PNG bytes, already size-limited by the caller. */
    val photos: List<ByteArray>,
    val carbsGrams: Double? = null,
    val fatGrams: Double? = null,
    val sugarGrams: Double? = null,
    val sugarFree: Boolean = false,
) {
    data class Line(val original: String, val tweak: String?)
    data class StepLine(val stage: String, val title: String, val original: String, val tweak: String?, val timerSeconds: Int?)

    fun toJson(): String = JSONObject().apply {
        put("format", FORMAT)
        put("version", VERSION)
        put("title", title)
        putOpt("sourceUrl", sourceUrl)
        putOpt("sourceName", sourceName)
        putOpt("author", author)
        putOpt("publishedAt", publishedAt)
        putOpt("servings", servings)
        putOpt("category", category)
        putOpt("caloriesKcal", caloriesKcal)
        putOpt("proteinGrams", proteinGrams)
        putOpt("sharedBy", sharedBy)
        put("ingredients", JSONArray().apply {
            ingredients.forEach { put(JSONObject().put("original", it.original).putOpt("tweak", it.tweak)) }
        })
        put("steps", JSONArray().apply {
            steps.forEach {
                put(JSONObject().put("stage", it.stage).put("title", it.title).put("original", it.original)
                    .putOpt("tweak", it.tweak).putOpt("timerSeconds", it.timerSeconds))
            }
        })
        putOpt("carbsGrams", carbsGrams)
        putOpt("fatGrams", fatGrams)
        putOpt("sugarGrams", sugarGrams)
        if (sugarFree) put("sugarFree", true)
        put("photos", JSONArray().apply { photos.forEach { put(Base64.encodeToString(it, Base64.NO_WRAP)) } })
    }.toString()

    /** Plain-text card that reads well in WhatsApp (uses *bold* and _italic_). */
    fun toMessage(): String = buildString {
        append("*").append(title).append("*\n")
        app.kvetinka.extract.Attribution.line(author, sourceName)?.let { append("_").append(it).append("_\n") }
        servings?.let { append(it).append('\n') }
        if (caloriesKcal != null || proteinGrams != null || carbsGrams != null || fatGrams != null || sugarGrams != null || sugarFree) {
            append(listOfNotNull(
                caloriesKcal?.let { "$it kcal" }, proteinGrams?.let { "${fmt(it)} g protein" },
                carbsGrams?.let { "${fmt(it)} g carbs" }, fatGrams?.let { "${fmt(it)} g fat" },
                sugarGrams?.let { "${fmt(it)} g sugar" }, if (sugarFree) "sugar-free" else null,
            ).joinToString(" · "))
            append(" per serving\n")
        }
        if (ingredients.isNotEmpty()) {
            append("\n*Ingredients*\n")
            ingredients.forEach {
                append("• ").append(it.original).append('\n')
                it.tweak?.let { t -> append("   ✎ _My tweak: ").append(t).append("_\n") }
            }
        }
        if (steps.isNotEmpty()) {
            append("\n*Method*\n")
            steps.forEachIndexed { i, s ->
                append(i + 1).append(". ").append(s.original)
                s.timerSeconds?.let { append(" (⏱ ").append(it / 60).append(" min)") }
                append('\n')
                s.tweak?.let { t -> append("   ✎ _My tweak: ").append(t).append("_\n") }
            }
        }
        sourceUrl?.let { append("\nOriginal recipe: ").append(it).append('\n') }
        sharedBy?.let { append("\nShared by ").append(it).append(" with Kvetinka 🌻") } ?: append("\nShared from Kvetinka 🌻")
    }

    companion object {
        const val FORMAT = "kvetinka-recipe"
        const val VERSION = 1
        const val MIME = "application/vnd.kvetinka+json"
        const val EXTENSION = "kvetinka"

        private fun fmt(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else "%.1f".format(d)

        fun from(
            save: SavedItem,
            category: String?,
            ingredients: List<Ingredient>,
            steps: List<Step>,
            photos: List<ByteArray>,
            sharedBy: String? = null,
        ) = RecipePackage(
            title = save.title,
            sourceUrl = save.sourceUrl,
            sourceName = save.sourceName,
            author = save.author,
            publishedAt = save.publishedAt,
            servings = save.servings,
            category = category,
            ingredients = ingredients.map { Line(it.originalText, it.tweakText) },
            steps = steps.map { StepLine(it.stage.name, it.title, it.originalText, it.tweakText, it.timerSeconds) },
            caloriesKcal = if (save.nutritionEnabled) save.caloriesKcal else null,
            proteinGrams = if (save.nutritionEnabled) save.proteinGrams else null,
            sharedBy = sharedBy,
            photos = photos,
            carbsGrams = if (save.nutritionEnabled) save.carbsGrams else null,
            fatGrams = if (save.nutritionEnabled) save.fatGrams else null,
            sugarGrams = if (save.nutritionEnabled) save.sugarGrams else null,
            sugarFree = save.sugarFree,
        )

        /** Returns null if the text is not a Kvetinka recipe file. */
        fun parse(json: String): RecipePackage? = runCatching {
            val o = JSONObject(json)
            if (o.optString("format") != FORMAT) return null
            fun JSONObject.str(k: String) = if (has(k) && !isNull(k)) getString(k) else null
            val ing = o.optJSONArray("ingredients") ?: JSONArray()
            val st = o.optJSONArray("steps") ?: JSONArray()
            val ph = o.optJSONArray("photos") ?: JSONArray()
            RecipePackage(
                title = o.getString("title"),
                sourceUrl = o.str("sourceUrl"),
                sourceName = o.str("sourceName"),
                author = o.str("author"),
                publishedAt = o.str("publishedAt"),
                servings = o.str("servings"),
                category = o.str("category"),
                ingredients = (0 until ing.length()).map { ing.getJSONObject(it).let { j -> Line(j.getString("original"), j.str("tweak")) } },
                steps = (0 until st.length()).map {
                    st.getJSONObject(it).let { j ->
                        val stage = j.optString("stage").takeIf { s -> CookStage.entries.any { e -> e.name == s } } ?: CookStage.COOK.name
                        StepLine(stage, j.optString("title"), j.getString("original"), j.str("tweak"),
                            if (j.has("timerSeconds") && !j.isNull("timerSeconds")) j.getInt("timerSeconds") else null)
                    }
                },
                caloriesKcal = if (o.has("caloriesKcal") && !o.isNull("caloriesKcal")) o.getInt("caloriesKcal") else null,
                proteinGrams = if (o.has("proteinGrams") && !o.isNull("proteinGrams")) o.getDouble("proteinGrams") else null,
                sharedBy = o.str("sharedBy"),
                photos = (0 until ph.length()).map { Base64.decode(ph.getString(it), Base64.NO_WRAP) },
                carbsGrams = if (o.has("carbsGrams") && !o.isNull("carbsGrams")) o.getDouble("carbsGrams") else null,
                fatGrams = if (o.has("fatGrams") && !o.isNull("fatGrams")) o.getDouble("fatGrams") else null,
                sugarGrams = if (o.has("sugarGrams") && !o.isNull("sugarGrams")) o.getDouble("sugarGrams") else null,
                sugarFree = o.optBoolean("sugarFree", false),
            )
        }.getOrNull()
    }
}
