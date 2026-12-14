package app.kvetinka.data

/** Compares recipe names the way a person would: "Easy Banana Bread Recipe | Site" is "banana bread". */
object DishName {
    private val FILLER = setOf(
        "recipe", "recipes", "easy", "best", "the", "a", "an", "homemade", "simple", "quick", "classic", "perfect",
        "my", "our", "moist", "delicious", "ultimate", "favorite", "favourite", "healthy", "how", "to", "make",
        "recept", "recepty", "jednoduchý", "jednoduchá", "jednoduché", "rýchly", "rýchla", "rýchle", "najlepší",
        "najlepšia", "domáci", "domáca", "domáce", "babkin", "babkina",
    )

    /** The core of a name: lower case, no site suffix ("… | Site", "… - Site"), no filler words. */
    fun core(title: String): String {
        val noSite = title.split(Regex("\\s[|–—]\\s|\\s-\\s")).first()
        return noSite.lowercase()
            .replace(Regex("[^\\p{L}\\p{N} ]"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() && it !in FILLER }
            .joinToString(" ")
    }

    fun same(a: String, b: String): Boolean {
        val x = core(a); val y = core(b)
        if (x.length < 4 || y.length < 4) return false
        if (x == y) return true
        // One name holds the other as whole words: "banana bread" and "chocolate chip banana bread" are not
        // the same dish, but "banana bread" and "banana bread loaf" are close enough to ask.
        val (short, long) = if (x.length <= y.length) x to y else y to x
        if (short.length < 6) return false
        val extra = long.replace(short, "").trim().split(' ').filter { it.isNotBlank() }
        return long.contains(short) && extra.size <= 1
    }
}
