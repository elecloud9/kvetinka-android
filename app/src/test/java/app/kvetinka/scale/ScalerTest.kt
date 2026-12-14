package app.kvetinka.scale

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScalerTest {
    private fun s(l: String, f: Double) = Scaler.scaleLine(l, f)

    @Test fun doublesWhole() = assertEquals("4 eggs", s("2 eggs", 2.0))
    @Test fun halvesCupsAsFractions() = assertEquals("¾ cup sugar", s("1 1/2 cup sugar", 0.5))
    @Test fun mixedNumberDoubles() = assertEquals("3 cups flour", s("1 1/2 cups flour", 2.0))
    @Test fun unicodeFraction() = assertEquals("1 tsp salt", s("½ tsp salt", 2.0))
    @Test fun gramsRounded() = assertEquals("750 g flour", s("500 g flour", 1.5))
    @Test fun gramsHalved() = assertEquals("63 g butter", s("125 g butter", 0.5))
    @Test fun decimalComma() = assertEquals("3 l water", s("1,5 l water", 2.0))
    @Test fun range() = assertEquals("4-6 cloves garlic", s("2-3 cloves garlic", 2.0))
    @Test fun bracketed() = assertEquals("2 cans (800 g) tomatoes", s("1 can (400 g) tomatoes", 2.0))
    @Test fun noAmount() = assertEquals("Salt to taste", s("Salt to taste", 2.0))
    @Test fun oneTimesIsUnchanged() = assertEquals("1 1/2 cups", s("1 1/2 cups", 1.0))
    @Test fun thirdOfACup() = assertEquals("⅓ cup milk", s("2/3 cup milk", 0.5))
    @Test fun parse() { assertEquals(1.5, Scaler.parse("1 1/2")!!, 1e-9); assertNull(Scaler.parse("1/0")) }
    @Test fun servings() { assertEquals(4, Scaler.servingsNumber("Serves 4")); assertNull(Scaler.servingsNumber(null)) }
    @Test fun labels() { assertEquals("½×", Scaler.label(0.5)); assertEquals("1.5×", Scaler.label(1.5)); assertEquals("3×", Scaler.label(3.0)) }
}
