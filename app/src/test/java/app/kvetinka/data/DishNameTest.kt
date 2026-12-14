package app.kvetinka.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DishNameTest {
    @Test fun `site suffix and filler words are ignored`() {
        assertTrue(DishName.same("Easy Banana Bread Recipe | Simply Recipes", "Banana bread"))
        assertTrue(DishName.same("BANANA BREAD", "The Best Banana Bread - Sally's Baking"))
        assertTrue(DishName.same("Banana bread", "Banana bread loaf"))
    }

    @Test fun `different dishes stay apart`() {
        assertFalse(DishName.same("Banana bread", "Chocolate chip banana bread muffins"))
        assertFalse(DishName.same("Screenshot", "Photo"))
        assertFalse(DishName.same("Pie", "Pie crust"))
        assertFalse(DishName.same("Lemon loaf", "Orange loaf"))
    }

    @Test fun `Slovak names`() {
        assertTrue(DishName.same("Najlepší jednoduchý bábovka recept", "Bábovka"))
    }
}
