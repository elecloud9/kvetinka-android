// Copyright (c) 2026 elecloud9. Licensed under the PolyForm Noncommercial License 1.0.0 - see LICENSE.
package app.kvetinka.chart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeChartTest {
    /** Each labelled box as "label: ingredient indexes". */
    private fun boxes(c: RecipeChart) = c.cells.filter { it.label != null }.sortedWith(compareBy({ it.col }, { it.row }))
        .map { b -> "${b.label}: " + c.order.subList(b.row, b.row + b.rowSpan).sorted().joinToString(",") }

    /** Every square to the right of the ingredients is covered exactly once. */
    private fun assertNoGapsOrOverlaps(c: RecipeChart) {
        val seen = mutableMapOf<Pair<Int, Int>, Int>()
        for (b in c.cells) for (r in b.row until b.row + b.rowSpan) for (k in b.col until b.col + b.colSpan) seen.merge(r to k, 1, Int::plus)
        assertEquals(c.order.size * c.columns, seen.size)
        assertTrue(seen.values.all { it == 1 })
    }

    @Test fun brownie() {
        val c = RecipeChartBuilder.build(
            listOf(
                "4 oz (115 g) unsalted butter", "1 cup (200 g) sugar", "1/4 tsp. (2.5 mL) vanilla extract",
                "1 shot (4 Tbs; 60 mL) fresh brewed espresso or very strong coffee", "2 large (100 g) eggs",
                "1/2 cup (80 g) all-purpose flour", "1/3 cup (80 g) cocoa powder", "1/4 tsp. baking soda", "1/4 tsp. table salt",
            ),
            listOf(
                "Butter and flour an 8x8-in pan. Preheat oven to 350°F (170°C).",
                "Melt the butter. Mix in the sugar, vanilla and espresso.",
                "Add the eggs and mix.",
                "Fold in the flour, cocoa powder, baking soda and salt.",
                "Bake at 350°F (170°C) for 30 to 40 minutes.",
            ),
        )
        assertEquals(listOf("Butter and flour an 8x8-in pan", "Preheat oven to 350°F (170°C)"), c.prep.map { it.text })
        assertEquals((0..8).toList(), c.order)
        assertEquals(
            listOf("melt: 0", "mix in: 0,1,2,3", "mix: 0,1,2,3,4", "fold in: 0,1,2,3,4,5,6,7,8", "bake: 0,1,2,3,4,5,6,7,8"),
            boxes(c),
        )
        assertEquals("350°F (170°C) · 30 to 40 min", c.cells.last { it.label == "bake" }.detail)
        assertNoGapsOrOverlaps(c)
    }

    @Test fun separateBowlsMeet() {
        val c = RecipeChartBuilder.build(
            listOf("225g butter", "200g brown sugar", "100g caster sugar", "2 eggs", "300g plain flour", "1 tsp baking soda"),
            listOf(
                "In a large bowl, cream together the butter and both sugars.", "Beat in the eggs.",
                "In a separate bowl, whisk the flour and baking soda.", "Add the dry ingredients to the wet ingredients and mix.",
            ),
        )
        assertEquals(listOf("cream: 0,1,2", "whisk: 4,5", "beat in: 0,1,2,3", "mix: 0,1,2,3,4,5"), boxes(c))
        assertNoGapsOrOverlaps(c)
    }

    @Test fun sauceMeetsPasta() {
        val c = RecipeChartBuilder.build(
            listOf("1 onion", "2 tbsp tomato paste", "400g chopped tomatoes", "400g spaghetti"),
            listOf("Fry the onion for 5 minutes.", "Stir in the tomato paste and tomatoes.", "Meanwhile, cook the spaghetti in a large pot of salted water.", "Toss the spaghetti with the sauce."),
        )
        assertEquals(listOf("fry: 0", "cook: 3", "stir in: 0,1,2", "toss: 0,1,2,3"), boxes(c))
    }

    @Test fun slovak() {
        val c = RecipeChartBuilder.build(
            listOf("1 kg zemiakov", "300 g hladkej múky", "1 ČL soli", "250 g bryndze", "150 g slaniny"),
            listOf("Zemiaky ošúpeme a nastrúhame.", "Pridáme múku a soľ a vymiešame cesto.", "Halušky hádžeme do vriacej osolenej vody a varíme 3 minúty.", "Zmiešame s bryndzou a posypeme opečenou slaninou."),
        )
        assertEquals(listOf("ošúpeme, nastrúhame: 0", "pridáme, vymiešame: 0,1,2", "varíme: 0,1,2", "zmiešame: 0,1,2,3", "posypeme: 0,1,2,3,4"), boxes(c))
        assertNoGapsOrOverlaps(c)
    }

    @Test fun unusedIngredientKeepsItsRow() {
        val c = RecipeChartBuilder.build(listOf("2 eggs", "1 lemon", "100ml milk"), listOf("Whisk the eggs and milk."))
        assertEquals(setOf(0, 1, 2), c.order.toSet())
        assertEquals(listOf("whisk: 0,2"), boxes(c))
        assertNoGapsOrOverlaps(c)
    }

    @Test fun unreadableStepIsStillThere() {
        val c = RecipeChartBuilder.build(listOf("2 eggs", "100ml milk"), listOf("Whisk the eggs and milk.", "Do the thing grandma does."))
        assertEquals(listOf("whisk: 0,1", "step 2: 0,1"), boxes(c))
    }

    @Test fun nothingToRead() {
        assertEquals(0, RecipeChartBuilder.build(emptyList(), emptyList()).columns)
        val c = RecipeChartBuilder.build(listOf("2 eggs", "", "???"), listOf("", "Enjoy!"))
        assertEquals(3, c.order.size)
        assertEquals(0, c.columns)
    }
}
