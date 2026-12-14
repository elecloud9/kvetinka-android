package app.kvetinka.extract

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrSanityTest {
    @Test fun garbledLineIsFlagged() = assertTrue(OcrSanity.looksWrong("Grease two go0-g/2-b nt"))
    @Test fun goodLinesPass() {
        listOf(
            "Grease two 900g/2lb loaf tins",
            "Preheat the oven to 180°C / 350°F",
            "1 1/2 cups flour",
            "200 g butter, softened",
            "Bake for 25-30 mins in a 20cm tin",
            "½ tsp salt",
            "Use a 9x13 pan",
            "2 vajcia a 1 lyžica cukru",
        ).forEach { assertFalse(it, OcrSanity.looksWrong(it)) }
    }
    @Test fun fixesLettersInNumbers() {
        assertEquals("100 g sugar", OcrSanity.fix("1O0 g sugar"))
        assertEquals("200g flour", OcrSanity.fix("2o0g flour"))
        assertEquals("Grease a tin", OcrSanity.fix("Grease a tin"))
    }
}

class YieldLineTest {
    @Test fun yieldLinesAreNeverTitles() {
        listOf("MAKES 2 LARGE", "MAKEES 2 LARGE", "LOAVES", "Serves 4", "Makes 12 muffins", "Porcie: 6")
            .forEach { assertTrue(it, TextRecipeParser.isYieldLine(it)) }
        listOf("WALNUT & SEED BREAD", "Banana bread", "Makový koláč")
            .forEach { assertFalse(it, TextRecipeParser.isYieldLine(it)) }
    }
    @Test fun skipsYieldForTitle() {
        val p = TextRecipeParser.parse(
            "MAKEES 2 LARGE\nLOAVES\nWALNUT &\nSEED BREAD\n450 g/1 lb wholemeal flour\n2 tsp salt\nIn a mixing bowl, mix together the flours.",
            titleHint = "MAKEES 2 LARGE",
        )
        assertFalse(p.title, p.title!!.contains("MAKE", ignoreCase = true))
    }
}
