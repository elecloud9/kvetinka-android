package app.kvetinka.extract

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AttributionTest {
    @Test fun recipeByLine() = assertEquals("Anna Nováková", Attribution.fromText("Lemon loaf\nRecipe by Anna Nováková\n2 cups flour"))
    @Test fun slovakAuthor() = assertEquals("Mária K", Attribution.fromText("Makovník\nAutor: Mária K\n"))
    @Test fun handleInText() = assertEquals("@bakewithmaria", Attribution.fromText("So good 😍 via @bakewithmaria #baking"))
    @Test fun emailIgnored() = assertNull(Attribution.fromText("write to me at anna@gmail.com"))
    @Test fun tiktokUrl() = assertEquals("@chef.joe", Attribution.fromUrl("https://www.tiktok.com/@chef.joe/video/123"))
    @Test fun instagramPostHasNoName() = assertNull(Attribution.fromUrl("https://www.instagram.com/p/AbC123/"))
    @Test fun instagramProfile() = assertEquals("@grandmas_kitchen", Attribution.fromUrl("https://instagram.com/grandmas_kitchen/"))
    @Test fun pageAuthorWins() = assertEquals("Sally", Attribution.guess(pageAuthor = "Sally", sharedText = "@other"))
    @Test fun lineBoth() = assertEquals("Recipe by Sally · Sally's Baking", Attribution.line("Sally", "Sally's Baking"))
    @Test fun lineSameName() = assertEquals("Recipe by Sally", Attribution.line("Sally", "sally"))
}
