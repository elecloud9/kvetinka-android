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
