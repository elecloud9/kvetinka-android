package app.kvetinka.reminders

import java.util.Calendar
import java.util.TimeZone

/** Repeat rules for reminders, worked out in the phone's time zone. Pure Kotlin so it can be unit tested. */
enum class Repeat(val label: String) {
    NONE("Does not repeat"), DAILY("Daily"), WEEKLY("Weekly"), MONTHLY("Monthly");

    companion object {
        fun of(s: String?) = entries.firstOrNull { it.name == s } ?: NONE
    }
}

object Recurrence {

    /** The n-th occurrence (0 = the first). Monthly on the 31st falls on the month's last day. */
    fun occurrence(firstMillis: Long, repeat: Repeat, n: Int, tz: TimeZone = TimeZone.getDefault()): Long {
        if (n == 0 || repeat == Repeat.NONE) return firstMillis
        val c = Calendar.getInstance(tz).apply { timeInMillis = firstMillis }
        when (repeat) {
            Repeat.DAILY -> c.add(Calendar.DAY_OF_MONTH, n)
            Repeat.WEEKLY -> c.add(Calendar.WEEK_OF_YEAR, n)
            Repeat.MONTHLY -> {
                val day = c.get(Calendar.DAY_OF_MONTH)
                c.set(Calendar.DAY_OF_MONTH, 1)
                c.add(Calendar.MONTH, n)
                c.set(Calendar.DAY_OF_MONTH, minOf(day, c.getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
            Repeat.NONE -> {}
        }
        return c.timeInMillis
    }

    /** The first occurrence strictly after [afterMillis], or null when a one-off is already past. */
    fun next(firstMillis: Long, repeat: Repeat, afterMillis: Long, tz: TimeZone = TimeZone.getDefault()): Long? {
        if (firstMillis > afterMillis) return firstMillis
        if (repeat == Repeat.NONE) return null
        // Jump close first so a daily reminder from years ago doesn't loop thousands of times.
        val approxStep = when (repeat) { Repeat.DAILY -> 86_400_000L; Repeat.WEEKLY -> 7 * 86_400_000L; else -> 28 * 86_400_000L }
        var n = maxOf(0, ((afterMillis - firstMillis) / approxStep - 2).toInt())
        while (true) {
            val t = occurrence(firstMillis, repeat, n, tz)
            if (t > afterMillis) return t
            n++
        }
    }

    /** Every occurrence in [from, to). */
    fun between(firstMillis: Long, repeat: Repeat, from: Long, to: Long, tz: TimeZone = TimeZone.getDefault()): List<Long> {
        val out = mutableListOf<Long>()
        var t: Long? = if (firstMillis >= from) firstMillis else next(firstMillis, repeat, from - 1, tz)
        var guard = 0
        while (t != null && t < to && guard++ < 400) {
            out += t
            t = if (repeat == Repeat.NONE) null else next(firstMillis, repeat, t, tz)
        }
        return out
    }

    /** "Every Saturday", "Monthly on the 23rd", … */
    fun describe(firstMillis: Long, repeat: Repeat, tz: TimeZone = TimeZone.getDefault()): String {
        val c = Calendar.getInstance(tz).apply { timeInMillis = firstMillis }
        return when (repeat) {
            Repeat.NONE -> "Does not repeat"
            Repeat.DAILY -> "Every day"
            Repeat.WEEKLY -> "Every " + c.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, java.util.Locale.UK)
            Repeat.MONTHLY -> "Monthly on the " + ordinal(c.get(Calendar.DAY_OF_MONTH))
        }
    }

    fun ordinal(d: Int) = d.toString() + when {
        d % 100 in 11..13 -> "th"
        d % 10 == 1 -> "st"
        d % 10 == 2 -> "nd"
        d % 10 == 3 -> "rd"
        else -> "th"
    }
}
