package app.kvetinka.extract

import app.kvetinka.data.CookStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SchemaRecipeParserTest {

    private fun page(jsonLd: String, extraHead: String = "") =
        """<html><head>$extraHead<script type="application/ld+json">$jsonLd</script></head><body><p>Life story…</p></body></html>"""

    @Test fun `plain Recipe object with HowToSteps`() {
        val r = SchemaRecipeParser.parse(page("""
            {"@context":"https://schema.org","@type":"Recipe","name":"Lemon loaf",
             "recipeYield":["1","1 loaf"],
             "recipeIngredient":["200 g plain flour","150 g sugar","2 eggs","Zest and juice of 1 lemon"],
             "recipeCategory":"Baking",
             "nutrition":{"@type":"NutritionInformation","calories":"250 kcal","proteinContent":"4.5 g"},
             "recipeInstructions":[
               {"@type":"HowToStep","text":"Preheat the oven to 175°C and line a loaf tin."},
               {"@type":"HowToStep","text":"In a large bowl, whisk together the flour and sugar."},
               {"@type":"HowToStep","text":"Fold in the eggs and lemon."},
               {"@type":"HowToStep","text":"Bake for 40–45 minutes until a skewer comes out clean."},
               {"@type":"HowToStep","text":"Cool the loaf, then add the glaze."}
             ]}
        """, """<meta property="og:site_name" content="The Weekday Table">"""))
        assertNotNull(r); r!!
        assertEquals("Lemon loaf", r.title)
        assertEquals("1 loaf", r.servings)
        assertEquals(4, r.ingredients.size)
        assertEquals("The Weekday Table", r.siteName)
        assertEquals(250, r.caloriesKcal)
        assertEquals(4.5, r.proteinGrams!!, 0.001)
        assertEquals(listOf(CookStage.PREP, CookStage.DRY_WET, CookStage.COMBINE, CookStage.COOK, CookStage.FINISH), r.steps.map { it.stage })
        assertEquals(40 * 60, r.steps[3].timerSeconds)
        assertTrue("Baking" in r.categoryHints)
    }

    @Test fun `Yoast style @graph with sections and HTML entities`() {
        val r = SchemaRecipeParser.parse(page("""
            {"@context":"https://schema.org","@graph":[
              {"@type":"WebPage","name":"Ignore me"},
              {"@type":["Recipe","NewsArticle"],"name":"Grandma&#8217;s poppy seed rolls",
               "recipeYield":"12",
               "recipeIngredient":["500 g flour","1 cup poppy seeds &amp; honey"],
               "recipeInstructions":[
                 {"@type":"HowToSection","name":"Dough","itemListElement":[
                   {"@type":"HowToStep","text":"Knead the dough for 10 mins."}]},
                 {"@type":"HowToSection","name":"Filling","itemListElement":[
                   {"@type":"HowToStep","text":"Simmer the poppy seeds with honey for 5 minutes."}]}
               ]}
            ]}
        """))!!
        assertEquals("Grandma’s poppy seed rolls", r.title)
        assertEquals("Serves 12", r.servings)
        assertEquals("1 cup poppy seeds & honey", r.ingredients[1])
        assertEquals(listOf("Dough", "Filling"), r.steps.map { it.title })
        assertEquals(10 * 60, r.steps[0].timerSeconds)
        assertEquals(CookStage.COOK, r.steps[1].stage)
    }

    @Test fun `top-level array and instructions as one text block`() {
        val r = SchemaRecipeParser.parse(page("""
            [{"@type":"Organization","name":"Blog"},
             {"@type":"Recipe","name":"Lentil stew","recipeIngredient":["1 onion","200 g lentils"],
              "recipeInstructions":"1. Chop the onion.<br>2. Fry it for 5 minutes. 3. Add the lentils and simmer for 1 hour."}]
        """))!!
        assertEquals(3, r.steps.size)
        assertEquals("Chop the onion.", r.steps[0].text)
        assertEquals(3600, r.steps[2].timerSeconds)
    }

    @Test fun `page without recipe data returns null`() {
        assertNull(SchemaRecipeParser.parse("<html><body><h1>Lemon loaf</h1><p>200 g flour</p></body></html>"))
        assertNull(SchemaRecipeParser.parse(page("""{"@type":"Article","name":"Not a recipe"}""")))
        assertNull(SchemaRecipeParser.parse(page("""{ broken json""")))
    }

    @Test fun `timer parsing`() {
        assertEquals(90 * 60, StageGuesser.timerSeconds("Roast for 1.5 hours"))
        assertEquals(30, StageGuesser.timerSeconds("Microwave 30 seconds"))
        assertNull(StageGuesser.timerSeconds("Add 2 eggs"))
    }
}
