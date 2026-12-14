package app.kvetinka.extract

/**
 * Turns plain recipe text (from a photo, cookbook page or screenshot, read on the phone) into
 * a title, ingredients and method steps. Rule-based, so it works offline; the AI helper can
 * tidy the result later.
 */
object TextRecipeParser {

    data class Parsed(val title: String?, val ingredients: List<String>, val steps: List<SchemaRecipeParser.ParsedStep>) {
        val looksLikeRecipe get() = ingredients.size >= 2 || steps.size >= 2
    }

    private val ingredientsHeader = Regex("""^\s*(ingredients?|ingrediencie|suroviny|you('| wi)ll need|what you need)\b.*$""", RegexOption.IGNORE_CASE)
    private val methodHeader = Regex("""^\s*(method|directions?|instructions?|steps?|preparation|how to make( it)?|postup|príprava)\b.*$""", RegexOption.IGNORE_CASE)
    private val stopHeader = Regex("""^\s*(notes?|tips?|nutrition|serving suggestions?|poznámky)\b.*$""", RegexOption.IGNORE_CASE)
    private val numbered = Regex("""^\s*(\d{1,2})\s*[.):]\s+(.+)$""")
    private val stepWord = Regex("""^\s*step\s*(\d{1,2})\s*[.:)-]?\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val bullet = Regex("""^\s*[•·\-–*▪●○]\s*(.+)$""")
    private val quantity = Regex(
        """^\s*(\d+([.,/]\d+)?|[½¼¾⅓⅔⅛]|a |an |one |two |three |pinch|handful|few)\s*(g|kg|ml|l|dl|cl|oz|lb|lbs|tbsp|tsp|tbs|cups?|pinch|cloves?|large|medium|small|x|ks|lyž|PL|ČL|g\b)?\b""",
        RegexOption.IGNORE_CASE,
    )
    private val imperative = Regex(
        """^\s*(preheat|heat|mix|stir|add|combine|whisk|bake|cook|fry|boil|simmer|pour|place|put|cut|chop|slice|beat|fold|knead|roll|leave|let|serve|cool|remove|transfer|season|grease|line|melt|bring|cover|spread|sprinkle|drain|blend|roast|grill|toast|marinate|chill|refrigerate|top|garnish|drizzle|squeeze|peel|dice|mince|grate|wash|rinse|soak|divide|shape|form|turn|flip|steam|whip|sift|layer|arrange|tip|finish)\b""",
        RegexOption.IGNORE_CASE,
    )

    /** "Makes 25", "Serves 4", "Porcie: 6": never a title. */
    // Fuzzy, because OCR misspells these ("MAKEES 2 LARGE").
    private val servingsLine = Regex("""^(ma+k\w{0,3}|serv\w{0,3}|yields?|for|porci[ae]|počet porcií|na)\b.*\d""", RegexOption.IGNORE_CASE)
    /** The second line of a yield, like "LOAVES" after "MAKES 2 LARGE". */
    private val yieldWord = Regex("""^(loaves|loaf|servings?|portions?|people|pieces|slices|cakes|muffins|cookies|biscuits|rolls|buns|porci[ií]|kusov|ks)\.?$""", RegexOption.IGNORE_CASE)

    /** True for "Makes 2 large loaves", "Serves 4" and their second lines: never a title. */
    fun isYieldLine(line: String): Boolean = servingsLine.containsMatchIn(line.trim()) || yieldWord.matches(line.trim())

    /**
     * Fixes common OCR slips on cookbook pages: "o2"/"0z" for oz, "8" or "9" for g in
     * "225 8/8 oz", and keeps the metric half of dual amounts ("225 g/8 oz butter" -> "225 g butter").
     */
    fun cleanOcrLine(line: String): String {
        var l = line
        l = Regex("""(\d)\s*(?:o2|0z|02|oZ|Oz)\b""").replace(l) { "${it.groupValues[1]} oz" }
        l = Regex("""(\d)\s+[89gq]\s*/\s*(\d)""").replace(l) { "${it.groupValues[1]} g/${it.groupValues[2]}" }
        l = Regex("""(\d)\s*[89]\s*/\s*(\d+(?:\s*[\d/½¼¾]+)?)\s*(oz|cups?|lb)""", RegexOption.IGNORE_CASE)
            .replace(l) { "${it.groupValues[1]} g/${it.groupValues[2]} ${it.groupValues[3]}" }
        l = Regex("""(\d)\s*(?:mI|rnl|m1)\b""").replace(l) { "${it.groupValues[1]} ml" }
        // Dual amounts: keep the metric one.
        l = Regex("""^(\s*[\d.,½¼¾]+\s*(?:g|kg|ml|l))\s*/\s*[\d.,/ ½¼¾]+\s*(?:oz|lb|cups?|fl oz|pints?|tbsp|tsp)\b\.?""", RegexOption.IGNORE_CASE)
            .replace(l) { it.groupValues[1] }
        return l.replace(Regex("\\s+"), " ").trim()
    }

    /** [titleHint]: the largest text on the page, from OCR, used when it isn't a servings line. */
    fun parse(text: String, titleHint: String? = null): Parsed {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return Parsed(null, emptyList(), emptyList())

        val ingredients = mutableListOf<String>()
        val method = mutableListOf<String>()
        var section = Section.UNKNOWN
        var title: String? = null

        for (line in lines) {
            when {
                ingredientsHeader.matches(line) && line.length < 40 -> { section = Section.INGREDIENTS; continue }
                methodHeader.matches(line) && line.length < 40 -> { section = Section.METHOD; continue }
                stopHeader.matches(line) && line.length < 40 -> { section = Section.STOP; continue }
            }
            if (section == Section.STOP) continue
            val num = numbered.find(line) ?: stepWord.find(line)
            val bul = bullet.find(line)?.groupValues?.get(1)
            when (section) {
                Section.INGREDIENTS -> when {
                    num != null && num.groupValues[2].length > 40 -> { section = Section.METHOD; method += num.groupValues[2] }
                    else -> ingredients += bul ?: line
                }
                Section.METHOD -> when {
                    num != null -> method += num.groupValues[2]
                    bul != null -> method += bul
                    // OCR splits sentences across lines: join continuation lines to the last step.
                    method.isNotEmpty() && !method.last().trimEnd().endsWith('.') -> method[method.lastIndex] = method.last() + " " + line
                    else -> method += line
                }
                Section.UNKNOWN -> when {
                    isYieldLine(line) -> Unit
                    title == null && ingredients.isEmpty() && method.isEmpty() && !quantity.containsMatchIn(line) && line.length <= 60 -> title = line
                    num != null && num.groupValues[2].length > 25 -> method += num.groupValues[2]
                    quantity.containsMatchIn(line) && line.length <= 60 -> ingredients += bul ?: line
                    bul != null && bul.length <= 60 -> ingredients += bul
                    imperative.containsMatchIn(line) -> method += line
                    method.isNotEmpty() && !method.last().trimEnd().endsWith('.') -> method[method.lastIndex] = method.last() + " " + line
                    // Once the method has started, a full sentence is another step.
                    method.isNotEmpty() && line.length > 25 -> method += line
                }
                Section.STOP -> Unit
            }
        }
        val cleanSteps = method.map { it.replace(Regex("\\s+"), " ").trim() }.filter { it.length > 2 }
        val steps = cleanSteps.mapIndexed { i, s ->
            SchemaRecipeParser.ParsedStep("", s, StageGuesser.stageFor(s, i, cleanSteps.size), StageGuesser.timerSeconds(s))
        }
        val bestTitle = titleHint?.trim()?.takeIf { it.length in 3..60 && !isYieldLine(it) && !quantity.containsMatchIn(it) }
            ?: title
        return Parsed(
            bestTitle?.let { t -> if (t == t.uppercase() && t.any(Char::isLetter)) t.lowercase().replaceFirstChar { it.titlecase() } else t },
            ingredients.map { cleanOcrLine(it) },
            steps,
        )
    }

    private enum class Section { UNKNOWN, INGREDIENTS, METHOD, STOP }
}
