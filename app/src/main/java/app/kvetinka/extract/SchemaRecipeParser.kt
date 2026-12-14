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
        val carbsGrams: Double? = null,
        val fatGrams: Double? = null,
        val sugarGrams: Double? = null,
    )

    data class ParsedStep(val title: String, val text: String, val stage: CookStage, val timerSeconds: Int?)

    /** Returns null when the page has no usable Recipe data. */
    fun parse(html: String, baseUrl: String? = null): Recipe? {
        val doc = Jsoup.parse(html, baseUrl.orEmpty())
        val siteName = doc.selectFirst("meta[property=og:site_name]")?.attr("content")?.let(::clean)?.takeIf { it.isNotBlank() }
        // Some pages carry two Recipe blocks (an SEO plugin and a recipe plugin); keep the fullest.
        val recipe = doc.select("script[type~=(?i)application/ld\\+json]")
            .asSequence()
            .mapNotNull { parseJsonLenient(it.data()) }
            .flatMap { findRecipes(it) }
            .filter { it.has("recipeIngredient") || it.has("ingredients") }
            .mapNotNull { toRecipe(it, siteName) }
            .maxByOrNull { it.ingredients.size * 2 + it.steps.size }
        return recipe ?: HtmlRecipeFallback.parse(doc, siteName)
    }

    /** Sites often ship slightly broken JSON: comments, CDATA, raw line breaks, trailing commas. */
    internal fun parseJsonLenient(raw: String): Any? {
        var s = raw.trim()
            .removePrefix("<!--").removeSuffix("-->")
            .replace("//<![CDATA[", "").replace("//]]>", "")
            .replace("<![CDATA[", "").replace("]]>", "").trim()
        if (s.isEmpty()) return null
        runCatching { return parseJson(s) }
        s = s.replace(Regex("[\\r\\n\\t]+"), " ").replace(Regex(",\\s*([}\\]])"), "$1")
        return runCatching { parseJson(s) }.getOrNull()
    }

    private fun parseJson(s: String): Any = if (s.startsWith("[")) JSONArray(s) else JSONObject(s)

    /** Walks objects, arrays and @graph to find every node whose @type includes Recipe. */
    private fun findRecipes(node: Any?): Sequence<JSONObject> = sequence {
        when (node) {
            is JSONArray -> for (i in 0 until node.length()) yieldAll(findRecipes(node.opt(i)))
            is JSONObject -> {
                if (isType(node, "Recipe")) yield(node)
                node.optJSONArray("@graph")?.let { yieldAll(findRecipes(it)) }
                node.opt("mainEntity")?.let { yieldAll(findRecipes(it)) }
                node.opt("mainEntityOfPage")?.let { if (it !is String) yieldAll(findRecipes(it)) }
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
        val ingredients = strings(o.opt("recipeIngredient") ?: o.opt("ingredients"))
            .flatMap { it.split('\n') }          // one string holding every line
            .map { cleanLine(it) }
            .filter { it.isNotBlank() }
        if (ingredients.isEmpty()) return null
        val rawSteps = dedupe(instructions(o.opt("recipeInstructions")))
        val steps = rawSteps.mapIndexed { i, st ->
            ParsedStep(st.title, st.text, StageGuesser.stageFor(st.text, i, rawSteps.size), StageGuesser.timerSeconds(st.text) ?: st.seconds)
        }
        val nutrition = o.optJSONObject("nutrition")
        return Recipe(
            title = title,
            servings = servings(o.opt("recipeYield")),
            ingredients = ingredients,
            steps = steps,
            categoryHints = (strings(o.opt("recipeCategory")) + strings(o.opt("recipeCuisine")) + keywords(o.opt("keywords")))
                .map(::clean).filter { it.isNotBlank() },
            caloriesKcal = nutrition?.optString("calories")?.let(::kcal),
            proteinGrams = nutrition?.optString("proteinContent")?.let(::firstNumber),
            carbsGrams = nutrition?.optString("carbohydrateContent")?.let(::firstNumber),
            fatGrams = nutrition?.optString("fatContent")?.let(::firstNumber),
            sugarGrams = nutrition?.optString("sugarContent")?.let(::firstNumber),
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

    private data class RawStep(val title: String, val text: String, val seconds: Int? = null)

    /**
     * recipeInstructions can be a string, a list of strings, HowToSteps, HowToSections,
     * an ItemList, or HowToSteps that hold HowToDirection/HowToTip items.
     */
    private fun instructions(node: Any?, section: String = ""): List<RawStep> = when (node) {
        null, JSONObject.NULL -> emptyList()
        is String -> splitText(node).map { RawStep(section, it) }
        is JSONArray -> (0 until node.length()).flatMap { instructions(node.opt(it), section) }
        is JSONObject -> when {
            isType(node, "HowToSection") || isType(node, "ItemList") ->
                instructions(node.opt("itemListElement"), clean(node.optString("name")).ifBlank { section })
            isType(node, "HowToTip") -> emptyList()
            node.has("text") -> {
                val text = cleanStep(node.optString("text"))
                if (text.isBlank()) emptyList()
                else listOf(RawStep(section.ifBlank { stepName(node, text) }, text, isoSeconds(node.optString("performTime").ifBlank { node.optString("totalTime") })))
            }
            node.has("itemListElement") -> instructions(node.opt("itemListElement"), section.ifBlank { clean(node.optString("name")) })
            node.has("name") -> {
                val text = cleanStep(node.optString("name"))
                if (text.isBlank()) emptyList() else listOf(RawStep(section, text))
            }
            else -> emptyList()
        }
        else -> emptyList()
    }

    /** Drops repeated steps (some sites list the method twice) and steps that only repeat a heading. */
    private fun dedupe(steps: List<RawStep>): List<RawStep> {
        val seen = HashSet<String>()
        return steps.filter { st ->
            val key = st.text.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), "")
            key.isNotEmpty() && key != st.title.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), "") && seen.add(key)
        }
    }

    /** ISO 8601 durations such as PT1H30M or P0DT0H45M, in seconds. */
    fun isoSeconds(s: String?): Int? {
        val m = Regex("""(?i)^P(?:(\d+)D)?(?:T(?:(\d+(?:\.\d+)?)H)?(?:(\d+(?:\.\d+)?)M)?(?:(\d+)S)?)?$""").find(s?.trim().orEmpty()) ?: return null
        val (d, h, mi, se) = m.destructured
        val total = (d.toDoubleOrNull() ?: 0.0) * 86400 + (h.toDoubleOrNull() ?: 0.0) * 3600 + (mi.toDoubleOrNull() ?: 0.0) * 60 + (se.toDoubleOrNull() ?: 0.0)
        return total.toInt().takeIf { it > 0 }
    }

    /** Ingredient line: entities decoded, checkbox and bullet characters removed. */
    internal fun cleanLine(s: String): String = clean(s).replace(Regex("^[▢☐□•·*\\-–]+\\s*"), "").trim()

    /** Step text: like [cleanLine], plus "1." or "Step 1:" numbering removed. */
    internal fun cleanStep(s: String): String =
        cleanLine(s).replace(Regex("(?i)^(?:step\\s*)?\\d{1,2}\\s*[.):](?!\\d)\\s*"), "").trim()

    private fun stepName(o: JSONObject, text: String): String {
        val n = clean(o.optString("name"))
        return if (n.isNotBlank() && n != text && !text.startsWith(n.removeSuffix("…").removeSuffix("..."))) n else ""
    }

    /** A plain-text method block: split on line breaks or numbered steps. */
    private fun splitText(s: String): List<String> {
        val text = Jsoup.parse(s.replace(Regex("(?i)<br\\s*/?>|</p>|</li>"), "\n")).wholeText()
        return text.split(Regex("\\n+|(?<=\\.)\\s+(?=\\d+[.)]\\s)"))
            .map { cleanStep(it) }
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

    /** "250 kcal", "250 calories", or kilojoules ("1046 kJ") converted to kcal. */
    private fun kcal(s: String): Int? {
        val n = firstNumber(s) ?: return null
        return (if (Regex("(?i)\\bkj\\b").containsMatchIn(s) && !Regex("(?i)kcal").containsMatchIn(s)) n / 4.184 else n).toInt()
    }

    private fun firstNumber(s: String): Double? = Regex("""\d+(?:[.,]\d+)?""").find(s)?.value?.replace(',', '.')?.toDoubleOrNull()

    /** Decodes HTML entities, strips tags, and collapses whitespace. */
    fun clean(s: String): String =
        Jsoup.parse(Parser.unescapeEntities(s, false)).text().replace(Regex("\\s+"), " ").trim()
}
