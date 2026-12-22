package app.kvetinka.units

import kotlin.math.abs
import kotlin.math.roundToInt

enum class UnitSystem(val label: String) { ORIGINAL("As written"), METRIC("Metric"), IMPERIAL("Imperial") }

/**
 * Converts ingredient amounts and oven temperatures.
 * Cups of dry things (flour, sugar...) become grams using typical densities; liquids become ml.
 * US cup = 236.6 ml.
 */
object UnitConverter {
    private const val CUP = 236.588
    private const val TBSP = 14.787
    private const val TSP = 4.929
    private const val FLOZ = 29.574
    private const val PINT = 473.176
    private const val OZ = 28.3495
    private const val LB = 453.592

    /** Grams per US cup, matched by words in the ingredient (English and Slovak). Longest match wins. */
    private val density: List<Pair<String, Double>> = listOf(
        "bread flour" to 130.0, "cake flour" to 115.0, "whole wheat flour" to 120.0, "wholemeal flour" to 120.0,
        "almond flour" to 96.0, "ground almonds" to 96.0, "rye flour" to 102.0, "flour" to 125.0, "múka" to 125.0, "muka" to 125.0,
        "brown sugar" to 220.0, "powdered sugar" to 120.0, "icing sugar" to 120.0, "confectioners" to 120.0,
        "práškový cukor" to 120.0, "caster sugar" to 200.0, "sugar" to 200.0, "cukor" to 200.0,
        "cocoa" to 85.0, "kakao" to 85.0, "cornstarch" to 128.0, "cornflour" to 128.0, "škrob" to 128.0,
        "baking powder" to 192.0, "prášok do pečiva" to 192.0, "baking soda" to 220.0, "bicarbonate" to 220.0, "sóda" to 220.0,
        "salt" to 288.0, "soľ" to 288.0,
        "butter" to 227.0, "maslo" to 227.0, "margarine" to 227.0, "lard" to 205.0, "masť" to 205.0,
        "rolled oats" to 90.0, "oats" to 90.0, "ovsené vločky" to 90.0, "rice" to 185.0, "ryža" to 185.0,
        "semolina" to 167.0, "krupica" to 167.0, "breadcrumbs" to 108.0, "strúhanka" to 108.0,
        "poppy seed" to 140.0, "mak" to 140.0, "ground walnuts" to 100.0, "mleté orechy" to 100.0,
        "walnuts" to 120.0, "orechy" to 120.0, "nuts" to 120.0, "chocolate chips" to 170.0, "raisins" to 150.0, "hrozienka" to 150.0,
        "coconut" to 85.0, "kokos" to 85.0, "grated cheese" to 100.0, "parmesan" to 100.0, "cheese" to 113.0, "syr" to 113.0,
        "quark" to 240.0, "tvaroh" to 240.0, "cottage cheese" to 225.0, "ricotta" to 245.0,
        "yogurt" to 245.0, "yoghurt" to 245.0, "jogurt" to 245.0, "sour cream" to 230.0, "kyslá smotana" to 230.0,
        "peanut butter" to 258.0, "honey" to 340.0, "med" to 340.0, "maple syrup" to 315.0, "jam" to 320.0, "džem" to 320.0,
    )

    private val unicodeFractions = mapOf('½' to 0.5, '⅓' to 1.0 / 3, '⅔' to 2.0 / 3, '¼' to 0.25, '¾' to 0.75, '⅛' to 0.125)

    private const val NUM = """(\d+(?:[.,]\d+)?(?:\s+\d+/\d+)?|\d+/\d+|\d*\s?[½⅓⅔¼¾⅛])"""
    private val unitWords = listOf(
        "cups" to "cup", "cup" to "cup", "c\\." to "cup",
        "tablespoons" to "tbsp", "tablespoon" to "tbsp", "tbsps" to "tbsp", "tbsp" to "tbsp", "tbs" to "tbsp", "lyžice" to "tbsp", "lyžica" to "tbsp", "PL" to "tbsp",
        "teaspoons" to "tsp", "teaspoon" to "tsp", "tsps" to "tsp", "tsp" to "tsp", "lyžičky" to "tsp", "lyžička" to "tsp", "ČL" to "tsp",
        "fl\\.? ?oz" to "floz", "fluid ounces" to "floz", "pints" to "pint", "pint" to "pint",
        "ounces" to "oz", "ounce" to "oz", "oz" to "oz", "pounds" to "lb", "pound" to "lb", "lbs" to "lb", "lb" to "lb",
        "kilograms" to "kg", "kg" to "kg", "grams" to "g", "gram" to "g", "g" to "g", "dkg" to "dkg", "dag" to "dkg",
        "millilitres" to "ml", "milliliters" to "ml", "ml" to "ml", "dl" to "dl", "litres" to "l", "liters" to "l", "litre" to "l", "liter" to "l", "l" to "l",
    )
    private val amountRegex = Regex(
        "^\\s*(?:[•*-]\\s*)?$NUM(?:\\s*(?:-|–|to)\\s*$NUM)?\\s*(" + unitWords.joinToString("|") { it.first } + ")(?![\\p{L}])\\.?\\s*(.*)$",
        RegexOption.IGNORE_CASE,
    )

    private val bracket = Regex("""^\(\s*([\d.,/ ½¼¾⅓⅔]+)\s*(g|grams?|kg|ml|l|oz|ounces?|cups?|lbs?)\s*\)""", RegexOption.IGNORE_CASE)

    private fun parseNumber(raw: String): Double? {
        val s = raw.trim().replace(',', '.')
        unicodeFractions[s.lastOrNull()]?.let { frac ->
            val whole = s.dropLast(1).trim()
            return (whole.toDoubleOrNull() ?: 0.0) + frac
        }
        val parts = s.split(Regex("\\s+"))
        var total = 0.0
        for (p in parts) {
            total += if ('/' in p) {
                val (a, b) = p.split('/')
                (a.toDoubleOrNull() ?: return null) / (b.toDoubleOrNull()?.takeIf { it != 0.0 } ?: return null)
            } else p.toDoubleOrNull() ?: return null
        }
        return total
    }

    private fun canonicalUnit(word: String): String? =
        unitWords.firstOrNull { Regex("^(?:${it.first})$", RegexOption.IGNORE_CASE).matches(word.trim()) }?.second

    fun gramsPerCup(ingredient: String): Double? {
        val t = ingredient.lowercase()
        return density.filter { (k, _) -> Regex("(?<![\\p{L}])" + Regex.escape(k)).containsMatchIn(t) }
            .maxByOrNull { it.first.length }?.second
    }

    /** The line in [system], or null when there's nothing to change. */
    fun convertLine(line: String, system: UnitSystem): String? {
        if (system == UnitSystem.ORIGINAL) return null
        // Recipe sites often use non-breaking or thin spaces ("1\u00A0cup").
        val clean = line.replace('\u00A0', ' ').replace('\u2009', ' ').replace('\u202F', ' ')
        val m = amountRegex.find(clean) ?: return null
        val q1 = parseNumber(m.groupValues[1]) ?: return null
        val q2 = m.groupValues[2].takeIf { it.isNotBlank() }?.let { parseNumber(it) }
        val unit = canonicalUnit(m.groupValues[3]) ?: return null
        val rest = m.groupValues[4].trim()
        // "1 cup (120 g) flour": the page already gives the other system, so use that.
        bracket.find(rest)?.let { b ->
            val bUnit = canonicalUnit(b.groupValues[2])
            val bMetric = bUnit in setOf("g", "dkg", "kg", "ml", "dl", "l")
            val wanted = (system == UnitSystem.METRIC && bMetric) || (system == UnitSystem.IMPERIAL && bUnit != null && !bMetric)
            if (wanted) return "${b.groupValues[1].trim()} ${b.groupValues[2].trim()} ${rest.substring(b.range.last + 1).trim()}".trim()
        }
        val f1 = convertAmount(q1, unit, rest, system) ?: return null
        val f2 = q2?.let { convertAmount(it, unit, rest, system) }
        val amount = if (f2 != null && f2.second == f1.second) "${f1.first}–${f2.first} ${f1.second}" else "${f1.first} ${f1.second}"
        return "$amount $rest".trim()
    }

    /** (number text, unit) or null when the unit is already in [system]. */
    private fun convertAmount(q: Double, unit: String, ingredient: String, system: UnitSystem): Pair<String, String>? {
        val volumeMl = when (unit) {
            "cup" -> q * CUP; "tbsp" -> q * TBSP; "tsp" -> q * TSP; "floz" -> q * FLOZ; "pint" -> q * PINT
            "ml" -> q; "dl" -> q * 100; "l" -> q * 1000; else -> null
        }
        val massG = when (unit) {
            "oz" -> q * OZ; "lb" -> q * LB; "g" -> q; "dkg" -> q * 10; "kg" -> q * 1000; else -> null
        }
        val isMetricUnit = unit in setOf("ml", "dl", "l", "g", "dkg", "kg")
        return when (system) {
            UnitSystem.METRIC -> {
                if (isMetricUnit) return null
                // Spoons are used in metric kitchens too: "1 tsp baking powder" stays as it is.
                if (unit == "tsp" || unit == "tbsp") return null
                if (massG != null) return metricMass(massG)
                val ml = volumeMl ?: return null
                val gpc = gramsPerCup(ingredient)
                // Cups of dry things become grams; liquids become millilitres.
                if (gpc != null) metricMass(ml / CUP * gpc) else metricVolume(ml)
            }
            UnitSystem.IMPERIAL -> {
                if (!isMetricUnit) return null
                if (volumeMl != null) return imperialVolume(volumeMl)
                val g = massG ?: return null
                // Dry baking staples read best in cups; everything else in ounces and pounds.
                val gpc = gramsPerCup(ingredient)
                if (gpc != null && g >= 30 && isBakingStaple(ingredient)) imperialVolume(g / gpc * CUP, forceCups = true)
                else imperialMass(g)
            }
            UnitSystem.ORIGINAL -> null
        }
    }

    private fun isBakingStaple(ingredient: String) =
        Regex("flour|múka|muka|sugar|cukor|cocoa|kakao|oats|vločky", RegexOption.IGNORE_CASE).containsMatchIn(ingredient)

    private fun metricMass(g: Double): Pair<String, String> = when {
        g >= 1000 -> trim(g / 1000, 2) to "kg"
        g >= 100 -> (roundTo(g, 5.0)).toInt().toString() to "g"
        g >= 10 -> roundTo(g, 1.0).toInt().toString() to "g"
        else -> trim(g, 1) to "g"
    }

    private fun metricVolume(ml: Double): Pair<String, String> = when {
        ml >= 1000 -> trim(ml / 1000, 2) to "l"
        ml >= 100 -> roundTo(ml, 10.0).toInt().toString() to "ml"
        else -> roundTo(ml, 5.0).toInt().coerceAtLeast(1).toString() to "ml"
    }

    private fun imperialVolume(ml: Double, forceCups: Boolean = false): Pair<String, String> = when {
        forceCups || ml >= CUP / 4 - 1 -> fraction(ml / CUP, 4).let { it to if ((ml / CUP * 4).roundToInt() > 4) "cups" else "cup" }
        ml >= TBSP - 0.5 -> fraction(ml / TBSP, 2) to "tbsp"
        else -> fraction(ml / TSP, 4) to "tsp"
    }

    private fun imperialMass(g: Double): Pair<String, String> =
        if (g >= LB) trim(g / LB, 2) to "lb" else fraction(g / OZ, 4).let { it to "oz" }

    private fun roundTo(v: Double, step: Double) = (v / step).roundToInt() * step

    private fun trim(v: Double, decimals: Int): String {
        val s = "%.${decimals}f".format(java.util.Locale.US, v).trimEnd('0').trimEnd('.')
        return s.ifEmpty { "0" }
    }

    /** 1.5 -> "1 ½", nearest 1/[denominator]. */
    private fun fraction(v: Double, denominator: Int): String {
        val n = (v * denominator).roundToInt().coerceAtLeast(1)
        val whole = n / denominator
        val part = n % denominator
        val sym = when (part * (4 / denominator.coerceAtMost(4)).coerceAtLeast(1)) {
            0 -> ""; 1 -> "¼"; 2 -> "½"; 3 -> "¾"; else -> ""
        }
        return when {
            whole == 0 -> sym
            sym.isEmpty() -> whole.toString()
            else -> "$whole $sym"
        }
    }

    private val tempRegex = Regex("""(\d{2,3})\s*(?:°|º|degrees?\s*)?\s*([CF])(?![\p{L}])""", RegexOption.IGNORE_CASE)

    private const val TEMP = """\d{2,3}\s*(?:°|º|degrees?\s*)?\s*([CF])(?![\p{L}])"""
    /** Both scales given, "350°F (170°C)" or "180C/350F". */
    private val tempPair = Regex("""($TEMP)(?:\s*\(\s*($TEMP)\s*\)|\s*/\s*($TEMP))""", RegexOption.IGNORE_CASE)

    /** Oven temperatures in method text: 180°C <-> 350°F (rounded to the usual oven steps). */
    fun convertTemperatures(text: String, system: UnitSystem): String? {
        if (system == UnitSystem.ORIGINAL) return null
        var changed = false
        val wanted = if (system == UnitSystem.METRIC) "C" else "F"
        // When the recipe gives both, keep its own number instead of working one out.
        val single = tempPair.replace(text) { m ->
            val second = m.groupValues[3].ifEmpty { m.groupValues[5] }
            val scale2 = m.groupValues[4].ifEmpty { m.groupValues[6] }
            when {
                m.groupValues[2].equals(scale2, ignoreCase = true) -> m.value
                m.groupValues[2].equals(wanted, ignoreCase = true) -> { changed = true; m.groupValues[1] }
                else -> { changed = true; second }
            }
        }
        val out = tempRegex.replace(single) { m ->
            val v = m.groupValues[1].toInt()
            val scale = m.groupValues[2].uppercase()
            when {
                system == UnitSystem.METRIC && scale == "F" && v >= 200 -> { changed = true; "${roundTo((v - 32) / 1.8, 5.0).toInt()}°C" }
                system == UnitSystem.IMPERIAL && scale == "C" && v in 50..300 -> { changed = true; "${roundTo(v * 1.8 + 32, 25.0).toInt()}°F" }
                else -> m.value
            }
        }
        return out.takeIf { changed }
    }

    @Suppress("unused") private fun near(a: Double, b: Double) = abs(a - b) < 1e-6
}
