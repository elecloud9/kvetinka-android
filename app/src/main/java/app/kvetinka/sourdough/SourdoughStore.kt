package app.kvetinka.sourdough

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** One starter feed. */
data class Feed(val atMillis: Long, val starter: Int, val flour: Int, val water: Int, val note: String? = null)

/** A bake in progress: which stage you're on, when it started, folds done, and the planned times. */
data class Bake(
    val stageIndex: Int,
    val stageStartedAt: Long,
    val foldsDone: Int,
    val startedAt: Long,
)

/**
 * Sourdough lives in its own small store (not the recipe database), so it needs no migration.
 * Your own stage timings are remembered and used next time.
 */
class SourdoughStore(context: Context) {
    private val p = context.applicationContext.getSharedPreferences("sourdough", Context.MODE_PRIVATE)

    // ---- Starter ----
    fun feeds(): List<Feed> {
        val a = runCatching { JSONArray(p.getString("feeds", "[]")) }.getOrElse { JSONArray() }
        return (0 until a.length()).mapNotNull { i ->
            a.optJSONObject(i)?.let {
                Feed(it.getLong("at"), it.optInt("s"), it.optInt("f"), it.optInt("w"), it.optString("n").ifBlank { null })
            }
        }.sortedByDescending { it.atMillis }
    }

    fun addFeed(f: Feed) {
        val list = (listOf(f) + feeds()).take(60)
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("at", it.atMillis).put("s", it.starter).put("f", it.flour).put("w", it.water).put("n", it.note ?: "")) }
        p.edit().putString("feeds", a.toString()).apply()
    }

    fun deleteFeed(atMillis: Long) {
        val list = feeds().filterNot { it.atMillis == atMillis }
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("at", it.atMillis).put("s", it.starter).put("f", it.flour).put("w", it.water).put("n", it.note ?: "")) }
        p.edit().putString("feeds", a.toString()).apply()
    }

    /** Hours from a feed until the starter peaks. */
    var peakHours: Int
        get() = p.getInt("peakHours", 5)
        set(v) = p.edit().putInt("peakHours", v.coerceIn(1, 24)).apply()

    /** Calendar reminder used for "feed me", if set. */
    var feedReminderId: Long
        get() = p.getLong("feedReminderId", 0L)
        set(v) = p.edit().putLong("feedReminderId", v).apply()

    // ---- Bake stages (your own timings) ----
    fun stages(): List<Stage> {
        val saved = runCatching { JSONObject(p.getString("stages", "{}")) }.getOrElse { JSONObject() }
        return BakePlan.DEFAULT.map { s ->
            val o = saved.optJSONObject(s.key) ?: return@map s
            s.copy(
                minutes = o.optInt("m", s.minutes),
                sets = o.optInt("sets", s.sets),
                interval = o.optInt("int", s.interval),
            )
        }
    }

    fun saveStage(s: Stage) {
        val saved = runCatching { JSONObject(p.getString("stages", "{}")) }.getOrElse { JSONObject() }
        saved.put(s.key, JSONObject().put("m", s.minutes).put("sets", s.sets).put("int", s.interval))
        p.edit().putString("stages", saved.toString()).apply()
    }

    fun resetStages() = p.edit().remove("stages").apply()

    // ---- Bake in progress ----
    var bake: Bake?
        get() {
            val s = p.getString("bake", null) ?: return null
            return runCatching {
                val o = JSONObject(s)
                Bake(o.getInt("i"), o.getLong("at"), o.optInt("folds"), o.getLong("start"))
            }.getOrNull()
        }
        set(v) {
            if (v == null) p.edit().remove("bake").apply()
            else p.edit().putString(
                "bake",
                JSONObject().put("i", v.stageIndex).put("at", v.stageStartedAt).put("folds", v.foldsDone).put("start", v.startedAt).toString(),
            ).apply()
        }
}
