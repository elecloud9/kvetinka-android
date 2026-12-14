package app.kvetinka.extract

import app.kvetinka.data.CookStage
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.parser.Parser

/**
 * Step 1 of extraction: reads the schema.org/Recipe data most recipe sites embed for Google
 * (`<script type="application/ld+json">`). Exact, fast, and needs no AI.
 */
object SchemaRecipeParser {

    data class Recipe(
        val title: String,
        val servings: String?,
        val ingredients: List<String>,
        val steps: List<ParsedStep>,
        val categoryHints: List<String>,
        val caloriesKcal: Int?,
        val proteinGrams: Double?,
        val siteName: String?,
        /** Who published it (schema.org author), e.g. "Anna Nováková". */
        val author: String? = null,
        /** As given by the page, e.g. "2024-03-01". */
        val datePublished: String? = null,
    )

    data class ParsedStep(val title: String, val text: String, val stage: CookStage, val timerSeconds: Int?)

    /** Returns null when the page has no usable Recipe data. */
    fun parse(html: String, baseUrl: String? = null): Recipe? {
        val doc = Jsoup.parse(html, baseUrl.orEmpty())
        val siteName = doc.selectFirst("meta[property=og:site_name]")?.attr("content")?.takeIf { it.isNotBlank() }
        val recipe = doc.select("script[type=application/ld+json]")
            .asSequence()
            .mapNotNull { runCatching { parseJson(it.data().trim()) }.getOrNull() }
            .flatMap { findRecipes(it) }
            .firstOrNull { it.has("recipeIngredient") || it.has("ingredients") }
            ?: return null
        return toRecipe(recipe, siteName)
    }

    private fun parseJson(s: String): Any = if (s.startsWith("[")) JSONArray(s) else JSONObject(s)

    /** Walks objects, arrays and @graph to find every node whose @type includes Recipe. */
    private fun findRecipes(node: Any?): Sequence<JSONObject> = sequence {
        when (node) {
            is JSONArray -> for (i in 0 until node.length()) yieldAll(findRecipes(node.opt(i)))
            is JSONObject -> {
                if (isType(node, "Recipe")) yield(node)
                node.optJSONArray("@graph")?.let { yieldAll(findRecipes(it)) }
                node.optJSONObject("mainEntity")?.let { yieldAll(findRecipes(it)) }
            }
        }
    }

    private fun isType(o: JSONObject, type: String): Boolean = when (val t = o.opt("@type")) {
        is String -> t.equals(type, true) || t.endsWith("/$type", true)
        is JSONArray -> (0 until t.length()).any { t.optString(it).equals(type, true) }
        else -> false
    }

    private fun toRecipe(o: JSONObject, siteName: String?): Recipe? {
        val title = clean(o.optString("name")).ifBlank { return null }
        val ingredients = strings(o.opt("recipeIngredient") ?: o.opt("ingredients")).map(::clean).filter { it.isNotBlank() }
        if (ingredients.isEmpty()) return null
        val rawSteps = instructions(o.opt("recipeInstructions"))
        val steps = rawSteps.mapIndexed { i, (title, text) ->
            ParsedStep(title, text, StageGuesser.stageFor(text, i, rawSteps.size), StageGuesser.timerSeconds(text))
        }
        val nutrition = o.optJSONObject("nutrition")
        return Recipe(
            title = title,
            servings = servings(o.opt("recipeYield")),
            ingredients = ingredients,
            steps = steps,
            categoryHints = (strings(o.opt("recipeCategory")) + strings(o.opt("recipeCuisine")) + keywords(o.opt("keywords")))
                .map(::clean).filter { it.isNotBlank() },
            caloriesKcal = nutrition?.optString("calories")?.let(::firstNumber)?.toInt(),
            proteinGrams = nutrition?.optString("proteinContent")?.let(::firstNumber),
            siteName = siteName ?: o.optJSONObject("publisher")?.optString("name")?.takeIf { it.isNotBlank() },
            author = authorOf(o.opt("author")),
            datePublished = o.optString("datePublished").take(10).takeIf { it.isNotBlank() },
        )
    }

    /** author can be a string, a Person/Organization, or a list of them. */
    private fun authorOf(node: Any?): String? = when (node) {
        is String -> clean(node).takeIf { it.isNotBlank() }
        is JSONObject -> clean(node.optString("name")).takeIf { it.isNotBlank() }
        is JSONArray -> (0 until node.length()).mapNotNull { authorOf(node.opt(it)) }.takeIf { it.isNotEmpty() }?.joinToString(" & ")
        else -> null
    }

    /** recipeInstructions can be a string, a list of strings, HowToSteps, or HowToSections. */
    private fun instructions(node: Any?, section: String = ""): List<Pair<String, String>> = when (node) {
        null, JSONObject.NULL -> emptyList()
        is String -> splitText(node).map { section to it }
        is JSONArray -> (0 until node.length()).flatMap { instructions(node.opt(it), section) }
        is JSONObject -> when {
            isType(node, "HowToSection") ->
                instructions(node.opt("itemListElement"), clean(node.optString("name")))
            node.has("text") || node.has("name") -> {
                val text = clean(node.optString("text").ifBlank { node.optString("name") })
                if (text.isBlank()) emptyList() else listOf(section.ifBlank { stepName(node, text) } to text)
            }
            else -> emptyList()
        }
        else -> emptyList()
    }

    private fun stepName(o: JSONObject, text: String): String {
        val n = clean(o.optString("name"))
        return if (n.isNotBlank() && n != text && !text.startsWith(n.removeSuffix("…").removeSuffix("..."))) n else ""
    }

    /** A plain-text method block: split on line breaks or numbered steps. */
    private fun splitText(s: String): List<String> {
        val text = Jsoup.parse(s.replace(Regex("(?i)<br\\s*/?>|</p>|</li>"), "\n")).wholeText()
        return text.split(Regex("\\n+|(?<=\\.)\\s+(?=\\d+[.)]\\s)"))
            .map { clean(it.replace(Regex("^\\s*\\d+[.)]\\s*"), "")) }
            .filter { it.isNotBlank() }
    }

    private fun strings(node: Any?): List<String> = when (node) {
        is String -> listOf(node)
        is JSONArray -> (0 until node.length()).flatMap { strings(node.opt(it)) }
        is JSONObject -> listOfNotNull(node.optString("name").takeIf { it.isNotBlank() })
        is Number -> listOf(node.toString())
        else -> emptyList()
    }

    private fun keywords(node: Any?): List<String> =
        strings(node).flatMap { it.split(',') }.map { it.trim() }.filter { it.isNotBlank() }.take(12)

    private fun servings(node: Any?): String? = strings(node)
        .map(::clean).filter { it.isNotBlank() }
        // Many sites give ["4", "4 servings"]; keep the most descriptive.
        .maxByOrNull { it.length }
        ?.let { if (it.all(Char::isDigit)) "Serves $it" else it }

    private fun firstNumber(s: String): Double? = Regex("""\d+(?:[.,]\d+)?""").find(s)?.value?.replace(',', '.')?.toDoubleOrNull()

    /** Decodes HTML entities, strips tags, and collapses whitespace. */
    fun clean(s: String): String =
        Jsoup.parse(Parser.unescapeEntities(s, false)).text().replace(Regex("\\s+"), " ").trim()
}
