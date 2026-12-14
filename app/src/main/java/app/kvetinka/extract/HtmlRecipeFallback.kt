package app.kvetinka.extract

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * For pages without schema.org JSON-LD: reads microdata, the common recipe-plugin markup
 * (WP Recipe Maker, Tasty Recipes, Mediavine Create, Zip/EasyRecipe), and finally an
 * "Ingredients" / "Method" heading followed by a list, in English or Slovak/Czech.
 */
object HtmlRecipeFallback {

    private val INGREDIENT_HEADINGS = Regex(
        "(?i)^\\s*(ingredients?|ingrediencie|ingredience|suroviny|potrebujeme|potřebujeme|na \\w+ potrebujeme|you(?:'|’)ll need|what you need)\\b"
    )
    private val METHOD_HEADINGS = Regex(
        "(?i)^\\s*(method|directions?|instructions?|preparation|how to make( it)?|steps|postup|príprava|priprava|příprava|návod)\\b"
    )

    fun parse(doc: Document, siteName: String?): SchemaRecipeParser.Recipe? =
        microdata(doc, siteName) ?: plugins(doc, siteName) ?: headings(doc, siteName)

    private fun microdata(doc: Document, siteName: String?): SchemaRecipeParser.Recipe? {
        val scope = doc.selectFirst("[itemtype~=(?i)schema.org/Recipe]") ?: return null
        val ingredients = scope.select("[itemprop=recipeIngredient], [itemprop=ingredients]").map { lineOf(it) }
        val steps = scope.select("[itemprop=recipeInstructions]").flatMap { el ->
            val items = el.select("li, [itemprop=text], p")
            if (items.isEmpty()) listOf(lineOf(el)) else items.map { lineOf(it) }
        }
        val title = scope.selectFirst("[itemprop=name]")?.let { lineOf(it) } ?: titleOf(doc)
        return build(title, ingredients, steps, scope.selectFirst("[itemprop=recipeYield]")?.let { lineOf(it) }, siteName)
    }

    private fun plugins(doc: Document, siteName: String?): SchemaRecipeParser.Recipe? {
        data class Markup(val box: String, val ingredient: String, val step: String, val title: String)
        val known = listOf(
            Markup(".wprm-recipe-container, .wprm-recipe", ".wprm-recipe-ingredient", ".wprm-recipe-instruction-text", ".wprm-recipe-name"),
            Markup(".tasty-recipes", ".tasty-recipes-ingredients li", ".tasty-recipes-instructions li", ".tasty-recipes-title"),
            Markup(".mv-create-card", ".mv-create-ingredients li", ".mv-create-instructions li", ".mv-create-title"),
            Markup(".zlrecipe-container, .easyrecipe", ".ingredient", ".instruction", ".fn, .name"),
        )
        for (m in known) {
            val box = doc.selectFirst(m.box) ?: continue
            val ingredients = box.select(m.ingredient).map { lineOf(it) }
            if (ingredients.isEmpty()) continue
            val steps = box.select(m.step).map { lineOf(it) }
            val title = box.selectFirst(m.title)?.let { lineOf(it) } ?: titleOf(doc)
            return build(title, ingredients, steps, null, siteName)
        }
        return null
    }

    /** A heading saying "Ingredients" followed by a list, and one saying "Method" followed by a list or paragraphs. */
    private fun headings(doc: Document, siteName: String?): SchemaRecipeParser.Recipe? {
        val body = doc.body() ?: return null
        val heads = body.select("h1, h2, h3, h4, h5, strong, b, p > strong")
        val ingHead = heads.firstOrNull { INGREDIENT_HEADINGS.containsMatchIn(it.text()) && it.text().length < 60 } ?: return null
        val ingredients = linesAfter(ingHead, preferList = true)
        if (ingredients.size < 2) return null
        val methodHead = heads.firstOrNull { METHOD_HEADINGS.containsMatchIn(it.text()) && it.text().length < 60 }
        val steps = methodHead?.let { linesAfter(it, preferList = false) }.orEmpty()
        return build(titleOf(doc), ingredients, steps, null, siteName)
    }

    /** Collects list items (or paragraphs) after a heading, until the next heading. */
    private fun linesAfter(head: Element, preferList: Boolean): List<String> {
        // A <strong> inside a <p>: start from the paragraph.
        var start: Element = head
        while (start.parent() != null && start.parent()!!.tagName() in setOf("p", "span", "b", "strong")) start = start.parent()!!
        val out = mutableListOf<String>()
        var el = start.nextElementSibling()
        var steps = 0
        while (el != null && steps < 40) {
            val tag = el.tagName()
            if (tag.matches(Regex("h[1-6]")) && out.isNotEmpty()) break
            if (el.selectFirst("strong, b")?.text()?.let { METHOD_HEADINGS.containsMatchIn(it) || INGREDIENT_HEADINGS.containsMatchIn(it) } == true &&
                el.text().length < 60 && out.isNotEmpty()) break
            when {
                tag == "ul" || tag == "ol" -> out += el.select("li").map { lineOf(it) }
                tag == "p" && !preferList -> out += lineOf(el)
                tag == "p" && preferList && out.isEmpty() && el.select("br").size >= 2 ->
                    out += el.wholeText().split('\n').map { SchemaRecipeParser.cleanLine(it) }
                el.select("li").isNotEmpty() -> out += el.select("li").map { lineOf(it) }
            }
            if (preferList && out.isNotEmpty() && (tag == "ul" || tag == "ol")) break
            el = el.nextElementSibling(); steps++
        }
        return out.filter { it.isNotBlank() }
    }

    private fun lineOf(el: Element) = SchemaRecipeParser.cleanLine(el.text())

    private fun titleOf(doc: Document): String =
        doc.selectFirst("meta[property=og:title]")?.attr("content")?.let(SchemaRecipeParser::clean)?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst("h1")?.text()?.let(SchemaRecipeParser::clean)?.takeIf { it.isNotBlank() }
            ?: SchemaRecipeParser.clean(doc.title()).substringBefore(" | ").substringBefore(" - ")

    private fun build(title: String, ingredients: List<String>, steps: List<String>, yield_: String?, siteName: String?): SchemaRecipeParser.Recipe? {
        val ing = ingredients.filter { it.isNotBlank() }
        if (ing.isEmpty() || title.isBlank()) return null
        val st = steps.map { SchemaRecipeParser.cleanStep(it) }.filter { it.isNotBlank() }.distinct()
        return SchemaRecipeParser.Recipe(
            title = title,
            servings = yield_?.takeIf { it.isNotBlank() },
            ingredients = ing,
            steps = st.mapIndexed { i, t ->
                SchemaRecipeParser.ParsedStep("", t, StageGuesser.stageFor(t, i, st.size), StageGuesser.timerSeconds(t))
            },
            categoryHints = emptyList(),
            caloriesKcal = null,
            proteinGrams = null,
            siteName = siteName,
        )
    }
}
