package app.kvetinka.extract

/**
 * Works out who originally published a recipe, so their name travels with it when shared.
 * Sources, best first: the page's recipe data (author), the shared text or link (an @handle
 * or a profile in the URL), or text read from a screenshot ("Recipe by …", "@name").
 */
object Attribution {
    private val handle = Regex("""(?<![\w@.])@([A-Za-z0-9_](?:[A-Za-z0-9_.]{0,28}[A-Za-z0-9_])?)""")
    private val byLine = Regex(
        """(?im)^\s*(?:recipe\s+(?:by|from)|by|from|credit|author|autor(?:ka)?|recept\s+od|podľa)\s*[:\-–]?\s+([\p{L}][\p{L}'’.\- ]{1,40}?)\s*$""",
    )
    private val profileInUrl = listOf(
        Regex("""tiktok\.com/@([\w.]+)""", RegexOption.IGNORE_CASE),
        Regex("""youtube\.com/@([\w.\-]+)""", RegexOption.IGNORE_CASE),
        // instagram.com/<user>/ but not /p/, /reel/, /stories/... which carry no name.
        Regex("""instagram\.com/(?!p/|reel/|reels/|tv/|stories/|explore/)([\w.]{2,30})/?(?:\?|$)""", RegexOption.IGNORE_CASE),
        Regex("""pinterest\.\w+/(?!pin/)([\w]{3,30})/?(?:\?|$)""", RegexOption.IGNORE_CASE),
    )
    private val notNames = setOf("gmail", "media", "everyone", "here")

    /** "@name" from a link to a profile or a TikTok/YouTube post, or null. */
    fun fromUrl(url: String?): String? {
        url ?: return null
        return profileInUrl.firstNotNullOfOrNull { it.find(url)?.groupValues?.get(1) }?.let { "@$it" }
    }

    /**
     * From shared text or a screenshot's text: a "Recipe by …" line wins, then the first @handle.
     * Email addresses are ignored.
     */
    fun fromText(text: String?): String? {
        if (text.isNullOrBlank()) return null
        byLine.find(text)?.groupValues?.get(1)?.trim()?.trimEnd('.')?.takeIf { it.length >= 2 }?.let { return it }
        return handle.findAll(text).map { it.groupValues[1] }
            .firstOrNull { it.lowercase() !in notNames && it.any(Char::isLetter) }?.let { "@$it" }
    }

    /** Best guess from everything we have. */
    fun guess(pageAuthor: String? = null, sharedText: String? = null, url: String? = null, ocrText: String? = null): String? =
        pageAuthor?.takeIf { it.isNotBlank() } ?: fromText(sharedText) ?: fromUrl(url) ?: fromText(ocrText)

    /** "Recipe by Anna Nováková · The Weekday Table" for the recipe screen and shares. */
    fun line(author: String?, site: String?): String? {
        val a = author?.takeIf { it.isNotBlank() }
        val s = site?.takeIf { it.isNotBlank() && !it.equals(a, true) }
        return when {
            a != null && s != null -> "Recipe by $a · $s"
            a != null -> "Recipe by $a"
            s != null -> "From $s"
            else -> null
        }
    }
}
