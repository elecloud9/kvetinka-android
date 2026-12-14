package app.kvetinka.scale

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Scales the amounts in an ingredient line: "1 1/2 cups flour" × 2 → "3 cups flour".
 * Handles whole numbers, decimals (1.5 or 1,5), fractions (1/2), mixed numbers (1 1/2),
 * unicode fractions (½), ranges (2-3, 2 to 3) and amounts in brackets ("(400 g)").
 * Lines with no amount ("salt to taste") are left alone.
 */
object Scaler {
    private val UNI = mapOf('½' to 0.5, '¼' to 0.25, '¾' to 0.75, '⅓' to 1.0 / 3, '⅔' to 2.0 / 3, '⅛' to 0.125, '⅜' to 0.375, '⅝' to 0.625, '⅞' to 0.875)
    private const val UNI_CHARS = "½¼¾⅓⅔⅛⅜⅝⅞"

    // One amount: "1 1/2", "1½", "1/2", "½", "1.5", "1,5", "2".
    private const val NUM = "(?:\\d+\\s+\\d+/\\d+|\\d+\\s*[$UNI_CHARS]|\\d+/\\d+|[$UNI_CHARS]|\\d+(?:[.,]\\d+)?)"
    private val LEADING = Regex("^(\\s*)($NUM)(?:(\\s*(?:-|–|to)\\s*)($NUM))?")
    private val BRACKETED = Regex("\\(\\s*($NUM)(\\s*(?:g|kg|ml|l|oz|lb|cups?|tbsp|tsp)\\b)", RegexOption.IGNORE_CASE)
    private val SPOONY = Regex("^\\s*(cups?|c\\.|tbsp|tablespoons?|tsp|teaspoons?|pinch|handful|cloves?|eggs?|large|medium|small|whole|cans?|tins?|sticks?|slices?|pieces?)\\b|^\\s*$", RegexOption.IGNORE_CASE)
    private val METRIC = Regex("^\\s*(g|grams?|kg|ml|l|litres?|liters?|oz|lb)\\b", RegexOption.IGNORE_CASE)

    fun parse(s: String): Double? {
        val t = s.trim()
        Regex("^(\\d+)\\s+(\\d+)/(\\d+)$").matchEntire(t)?.let { m ->
            val d = m.groupValues[3].toDouble(); if (d == 0.0) return null
            return m.groupValues[1].toDouble() + m.groupValues[2].toDouble() / d
        }
        Regex("^(\\d+)\\s*([$UNI_CHARS])$").matchEntire(t)?.let { m ->
            return m.groupValues[1].toDouble() + UNI.getValue(m.groupValues[2][0])
        }
        Regex("^(\\d+)/(\\d+)$").matchEntire(t)?.let { m ->
            val d = m.groupValues[2].toDouble(); if (d == 0.0) return null
            return m.groupValues[1].toDouble() / d
        }
        if (t.length == 1 && t[0] in UNI) return UNI.getValue(t[0])
        return t.replace(',', '.').toDoubleOrNull()
    }

    /** Kitchen-friendly number: fractions for spoons and cups, rounded weights otherwise. */
    fun format(v: Double, fractions: Boolean): String {
        if (v <= 0) return "0"
        if (fractions && v < 20) {
            val whole = v.toInt()
            val rest = v - whole
            val options = listOf(0.0 to "", 0.25 to "¼", 1.0 / 3 to "⅓", 0.5 to "½", 2.0 / 3 to "⅔", 0.75 to "¾", 1.0 to "")
            val (frac, sym) = options.minBy { abs(it.first - rest) }
            val w = whole + if (frac == 1.0) 1 else 0
            return when {
                w == 0 && sym.isEmpty() -> "¼"
                w == 0 -> sym
                else -> "$w$sym"
            }
        }
        return when {
            v >= 100 -> ((v / 5).roundToInt() * 5).toString()
            v >= 10 -> v.roundToInt().toString()
            abs(v - v.roundToInt()) < 0.05 -> v.roundToInt().toString()
            else -> "%.1f".format(java.util.Locale.ROOT, v).trimEnd('0').trimEnd('.')
        }
    }

    fun scaleLine(line: String, factor: Double): String {
        if (factor == 1.0 || factor <= 0) return line
        var out = line
        val m = LEADING.find(out)
        if (m != null) {
            val after = out.substring(m.range.last + 1)
            val fractions = !METRIC.containsMatchIn(after) && SPOONY.containsMatchIn(after)
            val a = parse(m.groupValues[2])
            if (a != null) {
                val first = format(a * factor, fractions)
                val second = m.groupValues[4].takeIf { it.isNotEmpty() }?.let { parse(it) }?.let { format(it * factor, fractions) }
                val rebuilt = m.groupValues[1] + first + (second?.let { m.groupValues[3] + it } ?: "")
                out = rebuilt + if (a <= 1.0 && a * factor > 1.0) plural(after) else after
            }
        }
        // Amounts in brackets, like "1 can (400 g) tomatoes".
        out = BRACKETED.replace(out) { b ->
            val v = parse(b.groupValues[1]) ?: return@replace b.value
            val unit = b.groupValues[2]
            val fractions = Regex("cup|tbsp|tsp", RegexOption.IGNORE_CASE).containsMatchIn(unit)
            "(" + format(v * factor, fractions) + unit
        }
        return out
    }

    private val COUNT_NOUN = Regex("^(\\s*)(can|tin|cup|stick|slice|clove|egg|piece|handful)\\b", RegexOption.IGNORE_CASE)

    /** "1 can" → "2 cans" when the amount goes above one. */
    private fun plural(after: String): String = COUNT_NOUN.replace(after) { m -> m.groupValues[1] + m.groupValues[2] + "s" }

    /** "Serves 4", "4 servings", "Makes 12 muffins" → 4 / 12. */
    fun servingsNumber(servings: String?): Int? =
        servings?.let { Regex("(\\d+)").find(it)?.groupValues?.get(1)?.toIntOrNull() }?.takeIf { it in 1..200 }

    /** Short label for a factor: ½×, 2×, 1.5×. */
    fun label(factor: Double): String = when (factor) {
        0.5 -> "½×"; 0.25 -> "¼×"; 1.0 -> "1×"
        else -> format(factor, fractions = false) + "×"
    }
}
