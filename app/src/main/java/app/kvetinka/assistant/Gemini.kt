package app.kvetinka.assistant

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Your own free Gemini API key and model, kept on this phone only. */
class HelperPrefs(context: Context) {
    private val p = context.applicationContext.getSharedPreferences("helper", Context.MODE_PRIVATE)
    /**
     * Stored encrypted with the phone's Android Keystore (see [KeyVault]). A key saved by an older
     * version in plain text is read once and re-saved encrypted.
     */
    var apiKey: String
        get() {
            val stored = p.getString("key", "") ?: ""
            if (stored.isEmpty()) return ""
            if (!stored.startsWith(KeyVault.PREFIX)) { apiKey = stored; return stored.trim() }
            return KeyVault.open(stored) ?: ""
        }
        set(v) {
            val plain = v.trim()
            // If the Keystore can't be used on this phone, keep the old behaviour rather than lose the key.
            val stored = if (plain.isEmpty()) "" else KeyVault.seal(plain) ?: plain
            p.edit().putString("key", stored).apply()
        }
    /** Found automatically the first time; an alias that follows Google's newest Flash model. */
    var model: String
        get() = p.getString("model", DEFAULT_MODEL) ?: DEFAULT_MODEL
        set(v) = p.edit().putString("model", v).apply()
    var showBubble: Boolean
        get() = p.getBoolean("bubble", true)
        set(v) = p.edit().putBoolean("bubble", v).apply()

    companion object { const val DEFAULT_MODEL = "gemini-flash-latest" }
}

data class ChatTurn(val fromUser: Boolean, val text: String)

/**
 * Talks to Google's Gemini API with the user's own free key. Only what you type, plus the open
 * recipe when there is one, is sent. On the free tier Google may use it to improve its products.
 */
object Gemini {
    private const val BASE = "https://generativelanguage.googleapis.com/v1beta"

    private val SYSTEM = """
        You are Kvetinka's kitchen helper, inside a personal recipe app. Be warm, short and practical:
        a few lines or a short list, metric first with cups or °F in brackets when useful.
        Answer in the language the user writes in (often English, Slovak or Czech).
        When asked to tidy or fix a recipe, return clean ingredient lines and numbered steps only.
        If a recipe is given below, answer about that recipe.
    """.trimIndent()

    class GeminiException(message: String, val code: Int = 0) : Exception(message)

    private fun post(url: String, body: JSONObject): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        return try {
            c.requestMethod = "POST"; c.doOutput = true
            c.connectTimeout = 15_000; c.readTimeout = 60_000
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            code to text
        } finally { c.disconnect() }
    }

    private fun get(url: String): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = 15_000; c.readTimeout = 30_000
            val code = c.responseCode
            code to ((if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: "")
        } finally { c.disconnect() }
    }

    /** Picks a Flash model this key can use, if the saved one has gone away. */
    private fun discoverModel(key: String): String? {
        val (code, text) = get("$BASE/models?key=$key&pageSize=200")
        if (code !in 200..299) return null
        val models = JSONObject(text).optJSONArray("models") ?: return null
        val names = (0 until models.length()).mapNotNull { i ->
            val m = models.getJSONObject(i)
            val methods = m.optJSONArray("supportedGenerationMethods")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
            m.optString("name").removePrefix("models/").takeIf { "generateContent" in methods }
        }
        return names.filter { "flash" in it && "image" !in it && "tts" !in it && "lite" !in it }.maxOrNull()
            ?: names.firstOrNull { "flash" in it } ?: names.firstOrNull()
    }

    suspend fun ask(prefs: HelperPrefs, history: List<ChatTurn>, recipe: String?): String = withContext(Dispatchers.IO) {
        val key = prefs.apiKey
        if (key.isBlank()) throw GeminiException("Add your free Gemini key in Settings › Kitchen helper.")
        val contents = JSONArray()
        history.takeLast(12).forEach { t ->
            contents.put(JSONObject().put("role", if (t.fromUser) "user" else "model")
                .put("parts", JSONArray().put(JSONObject().put("text", t.text))))
        }
        val system = SYSTEM + (recipe?.let { "\n\nThe recipe that is open:\n$it" } ?: "")
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", contents)
        var model = prefs.model
        var (code, text) = post("$BASE/models/$model:generateContent?key=$key", body)
        if (code == 404) {
            discoverModel(key)?.let { found ->
                model = found; prefs.model = found
                val r = post("$BASE/models/$model:generateContent?key=$key", body); code = r.first; text = r.second
            }
        }
        if (code !in 200..299) {
            val msg = runCatching { JSONObject(text).getJSONObject("error").getString("message") }.getOrNull()
            throw GeminiException(when (code) {
                400, 403 -> "The key wasn't accepted. Check it in Settings › Kitchen helper." + (msg?.let { " ($it)" } ?: "")
                429 -> "The free allowance is used up for now. Try again in a minute."
                else -> msg ?: "Gemini didn't answer (error $code)."
            }, code)
        }
        val parts = JSONObject(text).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
        val answer = parts?.let { p -> (0 until p.length()).joinToString("") { p.getJSONObject(it).optString("text") } }?.trim()
        answer?.takeIf { it.isNotEmpty() } ?: throw GeminiException("No answer this time. Try asking another way.")
    }

    /**
     * Reads a recipe out of a video. YouTube videos are watched by Gemini directly (sound and
     * picture); for other sites, the caption and any transcript text are sent instead.
     * Returns plain text with TITLE, SERVES, INGREDIENTS and METHOD sections.
     */
    suspend fun recipeFromVideo(prefs: HelperPrefs, youtubeUrl: String?, text: String?): String = withContext(Dispatchers.IO) {
        val key = prefs.apiKey
        if (key.isBlank()) throw GeminiException("No Gemini key")
        val ask = """
            Write out the recipe from this cooking video${if (text != null) " (its caption and transcript are below)" else ""}.
            Use exactly this format, in the video's language, with nothing before or after:
            TITLE: <dish name>
            SERVES: <number, or leave empty>
            INGREDIENTS
            - <amount and ingredient, one per line>
            METHOD
            1. <step>
            If there is no recipe in it, answer only: NO RECIPE
        """.trimIndent() + (text?.let { "\n\n" + it.take(30_000) } ?: "")
        val parts = JSONArray()
        if (youtubeUrl != null) parts.put(JSONObject().put("file_data", JSONObject().put("file_uri", youtubeUrl)))
        parts.put(JSONObject().put("text", ask))
        val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
        var model = prefs.model
        var (code, out) = post("$BASE/models/$model:generateContent?key=$key", body)
        if (code == 404) discoverModel(key)?.let { found ->
            model = found; prefs.model = found
            val r = post("$BASE/models/$model:generateContent?key=$key", body); code = r.first; out = r.second
        }
        if (code !in 200..299) {
            val msg = runCatching { JSONObject(out).getJSONObject("error").getString("message") }.getOrNull()
            throw GeminiException(when (code) {
                429 -> "the free Gemini allowance is used up for now"
                400, 403 -> "Gemini couldn't open this video" + (msg?.let { " ($it)" } ?: "")
                else -> msg ?: "Gemini error $code"
            }, code)
        }
        val p = JSONObject(out).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
        p?.let { a -> (0 until a.length()).joinToString("") { a.getJSONObject(it).optString("text") } }?.trim().orEmpty()
    }
}
