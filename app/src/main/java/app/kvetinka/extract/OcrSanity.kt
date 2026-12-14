package app.kvetinka.extract

/**
 * A sense check for text read from photos and screenshots.
 *
 * [fix] makes only safe, confident corrections: letters that OCR often reads in place of digits
 * (o→0, l/I→1) inside numbers, and common split units ("2 lb", "900 g" written as "9OOg").
 * [looksWrong] flags lines that still contain nonsense, so the recipe screen can mark them
 * "looks wrong, please check" instead of silently showing garbage.
 */
object OcrSanity {
    // Letters inside a number: "9o0g", "1O0 ml", "2l0g" → digits.
    private val DIGITISH = Regex("(?<![A-Za-z])(\\d[\\doOlI]*[oOlI][\\doOlI]*|[oO](?=\\d)[\\doO]*)(?=\\s*(?:g|kg|ml|l|lb|oz|cm|°|min|\\b))")
    private val KNOWN = Regex(
        "^(" +
            "\\d+([.,]\\d+)?|\\d+/\\d+|\\d*[½¼¾⅓⅔⅛]|" +                         // numbers and fractions
            "\\d+([.,]\\d+)?(g|kg|mg|ml|l|cl|dl|lb|lbs|oz|cm|mm|in|x|°|°c|°f|c|f|h|hr|hrs|min|mins|m|s|st|nd|rd|th|%)|" + // amount+unit
            "\\d+x\\d+(cm|in)?|\\d+(-|–)\\d+(g|ml|cm|min|mins)?|" +               // 9x13, 2-3
            "\\d+([.,]\\d+)?(g|kg|ml|l|lb|oz)/\\d+([.,]\\d+)?(g|kg|ml|l|lb|lbs|oz|fl\\.?oz|cups?)" + // 900g/2lb
            ")$",
        RegexOption.IGNORE_CASE,
    )

    fun fix(line: String): String = DIGITISH.replace(line) { m ->
        m.value.replace('o', '0').replace('O', '0').replace('l', '1').replace('I', '1')
    }

    /** True when a token mixes letters and digits in a way no recipe would. */
    fun badToken(raw: String): Boolean {
        val t = raw.trim('(', ')', ',', '.', ';', ':', '"', '\'', '!', '?')
        if (t.isEmpty()) return false
        val hasDigit = t.any { it.isDigit() }
        val hasLetter = t.any { it.isLetter() }
        if (!hasDigit) {
            // Words with odd symbols inside, like "go-g" or "b/nt".
            return hasLetter && Regex("[A-Za-z][/\\\\|][A-Za-z]|[A-Za-z]-[A-Za-z]-[A-Za-z]").containsMatchIn(t) && t.length <= 6
        }
        if (!hasLetter && Regex("^[\\d.,/½¼¾⅓⅔⅛\\-–x×]+$").matches(t)) return false
        return !KNOWN.matches(t.replace("×", "x"))
    }

    fun looksWrong(line: String): Boolean {
        val tokens = line.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return false
        if (tokens.any { badToken(it) }) return true
        // Mostly symbols or single letters: "a - b nt ,"
        val junk = tokens.count { it.length <= 2 && !it.any { c -> c.isDigit() } && it.lowercase() !in SHORT_WORDS }
        return tokens.size >= 3 && junk * 2 > tokens.size
    }

    private val SHORT_WORDS = setOf(
        "a", "an", "to", "of", "in", "on", "or", "at", "by", "if", "it", "is", "as", "up", "do", "so", "be", "&", "-", "–",
        "g", "kg", "ml", "l", "lb", "oz", "cm", "x", "c", "f", "°c", "°f",
        "na", "do", "so", "po", "za", "a", "v", "z", "s", "k", "je", "sa", "ze",   // Slovak/Czech short words
    )
}
