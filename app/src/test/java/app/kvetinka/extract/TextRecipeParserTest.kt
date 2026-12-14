package app.kvetinka.extract

import app.kvetinka.data.CookStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextRecipeParserTest {

    @Test fun `cookbook page with headers and OCR line breaks`() {
        val p = TextRecipeParser.parse(
            """
            Lemon Loaf
            Ingredients
            200 g plain flour
            150 g sugar
            2 eggs
            Zest and juice of 1 lemon
            Method
            1. Preheat the oven to 175°C and line
            a loaf tin.
            2. Mix the flour and sugar, then fold in the eggs and lemon.
            3. Bake for 40 minutes until golden.
            Notes
            Keeps for 3 days.
            """.trimIndent()
        )
        assertEquals("Lemon Loaf", p.title)
        assertEquals(4, p.ingredients.size)
        assertEquals(3, p.steps.size)
        assertEquals("Preheat the oven to 175°C and line a loaf tin.", p.steps[0].text)
        assertEquals(CookStage.PREP, p.steps[0].stage)
        assertEquals(40 * 60, p.steps[2].timerSeconds)
        assertTrue(p.looksLikeRecipe)
    }

    @Test fun `social media screenshot without headers`() {
        val p = TextRecipeParser.parse(
            """
            Crispy potatoes
            • 1 kg potatoes
            • 3 tbsp olive oil
            • 1 tsp salt
            Boil the potatoes for 10 min.
            Roast at 220°C for 40 min, turning once.
            """.trimIndent()
        )
        assertEquals("Crispy potatoes", p.title)
        assertEquals(listOf("1 kg potatoes", "3 tbsp olive oil", "1 tsp salt"), p.ingredients)
        assertEquals(2, p.steps.size)
        assertEquals(600, p.steps[0].timerSeconds)
    }

    @Test fun `slovak headers`() {
        val p = TextRecipeParser.parse("Makovník\nSuroviny\n500 g múky\n2 vajcia\nPostup\n1. Vymiesime cesto a necháme kysnúť 60 minút.")
        assertEquals(2, p.ingredients.size)
        assertEquals(1, p.steps.size)
        assertEquals(3600, p.steps[0].timerSeconds)
    }

    @Test fun `random text is not a recipe`() {
        assertFalse(TextRecipeParser.parse("Happy birthday Anna!\nSee you on Sunday").looksLikeRecipe)
    }

    @Test fun ocrDualUnitsKeepMetric() {
        assertEquals("225 g butter, melted", TextRecipeParser.cleanOcrLine("225 8/8 o2 butter, melted"))
        assertEquals("450 g walnuts", TextRecipeParser.cleanOcrLine("450 g/1 lb walnuts"))
        assertEquals("250 ml water", TextRecipeParser.cleanOcrLine("250 mI water"))
    }

    @Test fun servingsLineIsNotTitle() {
        val p = TextRecipeParser.parse("MAKES 25\nBaklava\nIngredients\n225 g/8 oz butter\n450 g walnuts\nMethod\nPreheat the oven to 180C and brush the tin with butter.")
        assertEquals("Baklava", p.title)
        assertEquals("225 g butter", p.ingredients.first())
    }

    @Test fun titleHintWinsAndIsTidied() {
        val p = TextRecipeParser.parse("MAKES 25\nIngredients\n450 g walnuts", titleHint = "BAKLAVA")
        assertEquals("Baklava", p.title)
    }
}
