package app.kvetinka.scale

import kotlin.math.roundToInt

/**
 * Rough oven → air fryer conversion, the usual rule of thumb: about 20 °C (25 °F) cooler and
 * about 20% shorter. Only temperatures that look like oven heat are changed.
 */
object AirFryer {
    private val C = Regex("(\\d{3})\\s*°?\\s*C\\b")
    private val F = Regex("(\\d{3})\\s*°?\\s*F\\b")
    private val MINUTES = Regex("(\\d+)(\\s*(?:-|–|to)\\s*(\\d+))?(\\s*(?:minutes?|mins?)\\b)", RegexOption.IGNORE_CASE)
    private val OVEN = Regex("\\b(the )?oven\\b", RegexOption.IGNORE_CASE)
    private val HEAT_WORDS = Regex("\\b(bake|baking|roast|roasting|oven|cook|grill|crisp)\\w*", RegexOption.IGNORE_CASE)

    fun minutes(m: Int): Int = (m * 0.8).roundToInt().coerceAtLeast(1)

    fun step(text: String): String {
        var t = C.replace(text) { m ->
            val v = m.groupValues[1].toInt()
            if (v in 140..260) "${v - 20}°C" else m.value
        }
        t = F.replace(t) { m ->
            val v = m.groupValues[1].toInt()
            if (v in 275..500) "${v - 25}°F" else m.value
        }
        if (HEAT_WORDS.containsMatchIn(text)) {
            t = MINUTES.replace(t) { m ->
                val a = minutes(m.groupValues[1].toInt())
                val b = m.groupValues[3].takeIf { it.isNotEmpty() }?.let { minutes(it.toInt()) }
                "$a" + (b?.let { "–$it" } ?: "") + m.groupValues[4]
            }
        }
        t = OVEN.replace(t) { m -> if (m.groupValues[1].isNotEmpty()) "the air fryer" else "air fryer" }
        return t
    }

    fun timerSeconds(s: Int?): Int? = s?.let { (it * 0.8).roundToInt().coerceAtLeast(60) }
}
