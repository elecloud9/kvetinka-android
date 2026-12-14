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

    fun parse(text: String): Parsed {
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
        return Parsed(title, ingredients.map { it.replace(Regex("\\s+"), " ").trim() }, steps)
    }

    private enum class Section { UNKNOWN, INGREDIENTS, METHOD, STOP }
}
