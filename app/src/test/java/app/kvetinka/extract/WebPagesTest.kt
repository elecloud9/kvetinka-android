package app.kvetinka.extract

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Page shapes seen on real recipe sites (saved as fixtures; the build has no network). */
class WebPagesTest {

    private fun load(name: String): SchemaRecipeParser.Recipe {
        val html = javaClass.getResource("/pages/$name")!!.readText()
        val r = SchemaRecipeParser.parse(html, "https://example.com/recipe")
        assertNotNull("no recipe found in $name", r)
        return r!!
    }

    private fun noJunk(r: SchemaRecipeParser.Recipe) {
        (r.ingredients + r.steps.map { it.text } + r.title).forEach {
            assertFalse("entity left in: $it", Regex("&[a-z#0-9]+;").containsMatchIn(it))
            assertFalse("tag left in: $it", it.contains('<'))
            assertFalse("checkbox left in: $it", it.startsWith("▢"))
            assertEquals("untrimmed: '$it'", it.trim(), it)
        }
    }

    @Test fun `BBC style steps wrapped in paragraphs`() {
        val r = load("bbc_style.html"); noJunk(r)
        assertEquals("Easy pancakes", r.title)
        assertEquals("Makes 12", r.servings)
        assertEquals(5, r.ingredients.size)
        assertEquals("lemon wedges, to serve (optional)", r.ingredients[4])
        assertEquals(4, r.steps.size)
        assertTrue(r.steps[0].text.startsWith("Put 100g plain flour"))
        assertEquals(30 * 60, r.steps[1].timerSeconds)
        assertEquals("Good Food team", r.author)
    }

    @Test fun `AllRecipes style top-level array with unicode fractions`() {
        val r = load("allrecipes_style.html"); noJunk(r)
        assertEquals("Good Old-Fashioned Pancakes", r.title)
        assertEquals("1 ½ cups all-purpose flour", r.ingredients[0])
        assertEquals("8 pancakes", r.servings)
        assertEquals(3, r.steps.size)
        assertEquals(158, r.caloriesKcal)
    }

    @Test fun `two Recipe blocks keeps the full one`() {
        val r = load("wordpress_two_blocks.html"); noJunk(r)
        assertEquals("Poppy Seed Strudel (Makovník)", r.title)
        assertEquals(8, r.ingredients.size)
        assertEquals(4, r.steps.size)
        assertEquals(listOf("Dough", "Dough", "Filling", "Bake"), r.steps.map { it.title })
        assertTrue(r.steps[3].text.contains("180°C"))
        assertEquals("Babka's Kitchen", r.siteName)
        assertEquals("2023-11-02", r.datePublished)
    }

    @Test fun `broken JSON with raw line breaks, trailing commas and CDATA`() {
        val r = load("broken_json.html"); noJunk(r)
        assertEquals("Garlic soup (Cesnaková polievka)", r.title)
        assertEquals(3, r.ingredients.size)
        assertEquals(2, r.steps.size)
    }

    @Test fun `nested directions, tips skipped, duplicates and numbering removed`() {
        val r = load("nested_steps.html"); noJunk(r)
        assertEquals(listOf("1 kg chicken thighs", "2 onions, chopped", "2 tbsp sweet paprika", "200 ml sour cream"), r.ingredients)
        assertEquals(
            listOf(
                "Fry the onions in a little oil until soft.",
                "Brown the chicken on all sides.",
                "Stir in the paprika, add 300 ml water, cover and simmer for 45 minutes.",
                "Stir in the sour cream and serve with dumplings.",
            ),
            r.steps.map { it.text },
        )
        assertEquals(45 * 60, r.steps[2].timerSeconds)
    }

    @Test fun `Slovak site with the method as one numbered string`() {
        val r = load("slovak_jsonld_text.html"); noJunk(r)
        assertEquals("Bryndzové halušky", r.title)
        assertEquals("4 porcie", r.servings)
        assertEquals(4, r.steps.size)
        assertEquals("Zemiaky ošúpeme a nastrúhame najjemnejšie.", r.steps[0].text)
        assertEquals("Varecha", r.siteName)
    }

    @Test fun `recipe plugin markup without JSON-LD`() {
        val r = load("wprm_html_only.html"); noJunk(r)
        assertEquals("Easy kolache", r.title)
        assertEquals(listOf("2 cups flour", "½ cup sugar", "1 packet dry yeast"), r.ingredients)
        assertEquals(2, r.steps.size)
    }

    @Test fun `plain blog with Ingredients and Method headings`() {
        val r = load("plain_blog.html"); noJunk(r)
        assertEquals("My mum’s apple cake", r.title)
        assertEquals(4, r.ingredients.size)
        assertEquals(3, r.steps.size)
        assertEquals(40 * 60, r.steps[2].timerSeconds)
    }

    @Test fun `Slovak blog with Suroviny and Postup`() {
        val r = load("slovak_headings.html"); noJunk(r)
        assertEquals("Lokše", r.title)
        assertEquals(listOf("1 kg zemiakov", "250 g hladkej múky", "soľ"), r.ingredients)
        assertEquals(3, r.steps.size)
    }

    @Test fun `microdata markup`() {
        val r = load("microdata.html"); noJunk(r)
        assertEquals("Linzer cookies", r.title)
        assertEquals("30 cookies", r.servings)
        assertEquals(3, r.ingredients.size)
        assertEquals(3, r.steps.size)
    }

    @Test fun `ISO 8601 durations`() {
        assertEquals(90 * 60, SchemaRecipeParser.isoSeconds("PT1H30M"))
        assertEquals(45 * 60, SchemaRecipeParser.isoSeconds("P0DT0H45M"))
        assertEquals(null, SchemaRecipeParser.isoSeconds("PT0S"))
        assertEquals(null, SchemaRecipeParser.isoSeconds("30 minutes"))
    }

    @Test fun `full nutrition and kilojoules`() {
        val html = """<script type="application/ld+json">{"@type":"Recipe","name":"Oat bowl","recipeIngredient":["50 g oats","200 ml milk"],
            "nutrition":{"calories":"1046 kJ","proteinContent":"12,5 g","carbohydrateContent":"40 g","fatContent":"6 g","sugarContent":"0 g"}}</script>"""
        val r = SchemaRecipeParser.parse(html)!!
        assertEquals(250, r.caloriesKcal)
        assertEquals(12.5, r.proteinGrams!!, 0.01)
        assertEquals(40.0, r.carbsGrams!!, 0.01)
        assertEquals(6.0, r.fatGrams!!, 0.01)
        assertEquals(0.0, r.sugarGrams!!, 0.01)
    }
}
