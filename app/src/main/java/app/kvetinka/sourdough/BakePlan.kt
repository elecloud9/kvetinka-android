package app.kvetinka.sourdough

/** How a stage is run: a plain timer, or repeated stretch-and-fold sets. */
enum class StageKind { TIMER, FOLDS }

/**
 * One stage of a sourdough bake. [minutes] is the whole stage length; for [StageKind.FOLDS]
 * it is [sets] × [interval]. [parallel] stages (preheating) run during the previous stage and
 * don't add to the total time.
 */
data class Stage(
    val key: String,
    val title: String,
    val minutes: Int,
    val hint: String,
    val kind: StageKind = StageKind.TIMER,
    val sets: Int = 0,
    val interval: Int = 0,
    val parallel: Boolean = false,
) {
    /** Length that counts towards the schedule. */
    val length: Int get() = if (kind == StageKind.FOLDS) sets * interval else minutes
}

object BakePlan {
    /** A classic open-crumb loaf with an overnight cold proof. Every value can be changed. */
    val DEFAULT: List<Stage> = listOf(
        Stage("levain", "Feed the levain", 300, "Mix starter, flour and water. It's ready when bubbly, domed and about doubled."),
        Stage("autolyse", "Autolyse", 45, "Mix just the flour and water until no dry bits remain. Cover and rest."),
        Stage("mix", "Add levain and salt", 15, "Dimple in the levain and salt with wet hands, then squeeze and fold until combined."),
        Stage("folds", "Stretch and folds", 120, "Grab one side, stretch up and fold over. Turn the bowl and repeat on all four sides.",
            kind = StageKind.FOLDS, sets = 4, interval = 30),
        Stage("bulk", "Bulk ferment", 150, "Leave covered until about 50% bigger, jiggly, with bubbles on the sides."),
        Stage("preshape", "Pre-shape and bench rest", 30, "Turn out, shape into a loose round and let it relax."),
        Stage("shape", "Shape", 10, "Shape tightly into a boule or batard and place seam-up in a floured banneton."),
        Stage("proof", "Cold proof", 720, "Cover and put in the fridge overnight, 8–16 hours."),
        Stage("preheat", "Preheat oven and Dutch oven", 45, "250°C / 480°F with the pot inside.", parallel = true),
        Stage("lidon", "Bake, lid on", 20, "Score, lower into the hot pot, lid on. Drop to 230°C / 450°F."),
        Stage("lidoff", "Bake, lid off", 25, "Lid off and bake until deep brown."),
        Stage("cool", "Cool", 60, "Cool on a rack at least an hour before cutting."),
    )

    /** Total minutes from the first stage until bread is out of the oven (excludes cooling). */
    fun minutesUntilOut(stages: List<Stage>): Int {
        val out = stages.indexOfFirst { it.key == "cool" }.let { if (it < 0) stages.size else it }
        return stages.take(out).filterNot { it.parallel }.sumOf { it.length }
    }

    /**
     * Start time (millis) of each stage, working backwards from when the bread should come out
     * of the oven. Parallel stages start that long before the stage that follows them.
     */
    fun startTimes(stages: List<Stage>, outAtMillis: Long): List<Long> {
        val start = outAtMillis - minutesUntilOut(stages) * 60_000L
        return forward(stages, start)
    }

    /** Start time of each stage when the first one starts at [startMillis]. */
    fun forward(stages: List<Stage>, startMillis: Long): List<Long> {
        val times = LongArray(stages.size)
        var t = startMillis
        for ((i, s) in stages.withIndex()) {
            if (s.parallel) continue
            times[i] = t
            t += s.length * 60_000L
        }
        for ((i, s) in stages.withIndex()) {
            if (!s.parallel) continue
            val next = (i + 1 until stages.size).firstOrNull { !stages[it].parallel }
            val anchor = if (next != null) times[next] else t
            times[i] = anchor - s.length * 60_000L
        }
        return times.toList()
    }

    /** Ratio text like "1:1:1" for starter, flour and water grams. */
    fun ratio(starter: Int, flour: Int, water: Int): String {
        if (starter <= 0) return "—"
        fun r(x: Int): String { val v = x.toDouble() / starter; return if (v == Math.floor(v)) v.toInt().toString() else "%.1f".format(v) }
        return "1:${r(flour)}:${r(water)}"
    }

    /** Hydration in percent (water ÷ flour). */
    fun hydration(flour: Int, water: Int): Int = if (flour <= 0) 0 else Math.round(water * 100.0 / flour).toInt()
}
