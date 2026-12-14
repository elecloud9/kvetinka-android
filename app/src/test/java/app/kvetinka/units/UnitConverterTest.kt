package app.kvetinka.units

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UnitConverterTest {
    private fun m(s: String) = UnitConverter.convertLine(s, UnitSystem.METRIC)
    private fun i(s: String) = UnitConverter.convertLine(s, UnitSystem.IMPERIAL)

    @Test fun flourCupsToGrams() = assertEquals("250 g all-purpose flour", m("2 cups all-purpose flour"))
    @Test fun sugarFraction() = assertEquals("150 g sugar", m("3/4 cup sugar"))
    @Test fun unicodeFraction() = assertEquals("63 g flour", m("½ cup flour"))
    @Test fun mixedNumber() = assertEquals("190 g flour", m("1 1/2 cups flour"))
    @Test fun milkCupsToMl() = assertEquals("240 ml milk", m("1 cup milk"))
    @Test fun butterTbspToGrams() = assertEquals("28 g butter, melted", m("2 tbsp butter, melted"))
    @Test fun vanillaSpoonStays() = assertNull(m("1 tsp vanilla extract"))
    @Test fun ouncesToGrams() = assertEquals("225 g cream cheese", m("8 oz cream cheese"))
    @Test fun poundsToGrams() = assertEquals("905 g potatoes", m("2 lb potatoes"))
    @Test fun metricAlreadyMetric() = assertNull(m("200 g flour"))
    @Test fun gramsFlourToCups() = assertEquals("2 cups flour", i("250 g flour"))
    @Test fun gramsMeatToLb() = assertEquals("1.1 lb chicken", i("500 g chicken"))
    @Test fun mlToCups() = assertEquals("1 cup milk", i("250 ml milk"))
    @Test fun slovakDkg() = assertEquals("1 ¼ cups hladká múka", i("15 dkg hladká múka"))
    @Test fun range() = assertEquals("250–375 g flour", m("2-3 cups flour"))
    @Test fun noAmount() = assertNull(m("Salt and pepper to taste"))
    @Test fun ovenToC() = assertEquals("Bake at 175°C for 30 min.", UnitConverter.convertTemperatures("Bake at 350°F for 30 min.", UnitSystem.METRIC))
    @Test fun ovenToF() = assertEquals("Heat oven to 350°F.", UnitConverter.convertTemperatures("Heat oven to 180 C.", UnitSystem.IMPERIAL))
}
