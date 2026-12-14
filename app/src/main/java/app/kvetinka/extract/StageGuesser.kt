package app.kvetinka.extract

import app.kvetinka.data.CookStage

/**
 * Sorts method steps into the cooking-mode stages from the wireframes
 * (Gather, Prep, Dry/Wet, Combine, Cook, Finish) and finds a timer in each step.
 * Simple keyword rules; the AI helper can refine this later.
 */
object StageGuesser {

    private val cook = Regex("""\b(bake|baking|roast|fry|sauté|saute|simmer|boil|grill|broil|cook|steam|poach|sear|toast|braise|microwave|air[- ]?fry)\w*""", RegexOption.IGNORE_CASE)
    private val finish = Regex("""\b(cool|serve|garnish|glaze|drizzle|decorate|dust|slice and serve|rest|let (it )?stand|enjoy|store)\w*""", RegexOption.IGNORE_CASE)
    private val combine = Regex("""\b(combine|fold|stir in|add the|mix (in|together|until)|pour|knead|beat in|whisk in|transfer|assemble|spread)\b""", RegexOption.IGNORE_CASE)
    private val dryWet = Regex("""\b(dry ingredients|wet ingredients|sift|whisk together (the )?(flour|eggs|milk)|in a (large|medium|small|separate) bowl)\b""", RegexOption.IGNORE_CASE)
    private val prep = Regex("""\b(preheat|chop|dice|slice|mince|grate|zest|peel|weigh|measure|grease|line|wash|trim|soak|marinate|prepare|cut)\w*""", RegexOption.IGNORE_CASE)

    fun stageFor(text: String, index: Int, total: Int): CookStage {
        // Strongest signal wins; a step that preheats the oven is still prep.
        if (Regex("""\bpre-?heat|\bheat (?:the |your )?oven|\boven to \d|\bline (?:a|the) (?:tin|pan|tray)|\bgrease (?:a|the)""", RegexOption.IGNORE_CASE).containsMatchIn(text)) return CookStage.PREP
        if (index == total - 1 && finish.containsMatchIn(text) && !cook.containsMatchIn(text)) return CookStage.FINISH
        return when {
            dryWet.containsMatchIn(text) -> CookStage.DRY_WET
            cook.containsMatchIn(text) -> CookStage.COOK
            finish.containsMatchIn(text) && index >= total / 2 -> CookStage.FINISH
            combine.containsMatchIn(text) -> CookStage.COMBINE
            prep.containsMatchIn(text) -> CookStage.PREP
            index == 0 -> CookStage.PREP
            else -> CookStage.COMBINE
        }
    }

    private val duration = Regex(
        """(\d+(?:[.,]\d+)?)\s*(?:(?:-|–|to)\s*\d+(?:[.,]\d+)?\s*)?(hours?|hrs?|h\b|minutes?|mins?|m\b|seconds?|secs?)""",
        RegexOption.IGNORE_CASE,
    )

    /** First duration in the step, e.g. "Bake for 40–45 minutes" → 2400 seconds. Ranges use the lower bound. */
    fun timerSeconds(text: String): Int? {
        val m = duration.find(text) ?: return null
        val n = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val unit = m.groupValues[2].lowercase()
        val secs = when {
            unit.startsWith("h") -> n * 3600
            unit.startsWith("s") -> n
            else -> n * 60
        }.toInt()
        return secs.takeIf { it in 10..(24 * 3600) }
    }
}
