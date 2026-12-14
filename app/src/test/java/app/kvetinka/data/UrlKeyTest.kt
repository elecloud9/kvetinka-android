package app.kvetinka.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class UrlKeyTest {
    @Test fun sameRecipeWithTrackingMatches() {
        assertEquals(
            UrlKey.of("https://www.example.com/lemon-loaf/"),
            UrlKey.of("http://example.com/lemon-loaf?utm_source=facebook&fbclid=abc#comments"),
        )
    }

    @Test fun differentRecipeDoesNotMatch() {
        assertNotEquals(UrlKey.of("https://example.com/lemon-loaf"), UrlKey.of("https://example.com/lemon-cake"))
    }

    @Test fun meaningfulQueryKept() {
        assertNotEquals(UrlKey.of("https://site.sk/recept?id=1"), UrlKey.of("https://site.sk/recept?id=2"))
    }
}
