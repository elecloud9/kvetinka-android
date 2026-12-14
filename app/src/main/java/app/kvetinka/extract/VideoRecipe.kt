package app.kvetinka.extract

import android.content.Context
import app.kvetinka.assistant.Gemini
import app.kvetinka.assistant.HelperPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL

/**
 * Recipes from videos: YouTube (and Shorts), Instagram Reels, TikTok and Facebook videos.
 * 1. The caption or description, when the recipe is written there.
 * 2. With a Gemini key: Gemini watches YouTube videos itself, or reads the caption and subtitles.
 */
object VideoRecipe {

    sealed interface Outcome {
        data class Found(val recipe: SchemaRecipeParser.Recipe, val how: String) : Outcome
        data class NotFound(val message: String) : Outcome
    }

    private fun host(url: String) = runCatching { URL(url).host.lowercase().removePrefix("www.").removePrefix("m.") }.getOrDefault("")

    fun isYouTube(url: String) = host(url).let { it == "youtube.com" || it == "youtu.be" || it == "music.youtube.com" }

    fun isVideo(url: String): Boolean {
        val h = host(url); val path = runCatching { URL(url).path }.getOrDefault("")
        return isYouTube(url) || h.endsWith("tiktok.com") ||
            (h.endsWith("instagram.com") && (path.startsWith("/reel") || path.startsWith("/p/") || path.startsWith("/tv/"))) ||
            (h.endsWith("facebook.com") && (path.contains("/reel") || path.contains("/videos") || path.startsWith("/watch"))) || h == "fb.watch"
    }

    /** youtu.be/ID and /shorts/ID as a normal watch link, which Gemini can open. */
    internal fun watchUrl(url: String): String {
        val id = Regex("(?:youtu\\.be/|/shorts/|/live/|[?&]v=)([A-Za-z0-9_-]{11})").find(url)?.groupValues?.get(1) ?: return url
        return "https://www.youtube.com/watch?v=$id"
    }

    fun siteName(url: String): String = host(url).let {
        when {
            it.contains("youtu") -> "YouTube"
            it.contains("tiktok") -> "TikTok"
            it.contains("instagram") -> "Instagram"
            it.contains("facebook") || it == "fb.watch" -> "Facebook"
            else -> it
        }
    }

    private class Page(val title: String?, val caption: String?, val channel: String?, val transcript: String?)

    private fun jsonString(html: String, key: String): String? =
        Regex("\"" + Regex.escape(key) + "\":\"((?:[^\"\\\\]|\\\\.)*)\"").find(html)?.groupValues?.get(1)
            ?.let { raw -> runCatching { JSONObject("{\"v\":\"$raw\"}").getString("v") }.getOrNull() }

    private fun meta(doc: org.jsoup.nodes.Document, prop: String): String? =
        doc.selectFirst("meta[property=$prop], meta[name=$prop]")?.attr("content")?.takeIf { it.isNotBlank() }

    private fun readPage(url: String): Page {
        val html = RecipeExtractor.download(url)
        val doc = org.jsoup.Jsoup.parse(html, url)
        if (!isYouTube(url)) {
            return Page(meta(doc, "og:title") ?: doc.title(), meta(doc, "og:description") ?: meta(doc, "description"), null, null)
        }
        val desc = jsonString(html, "shortDescription") ?: meta(doc, "og:description")
        val title = meta(doc, "og:title") ?: jsonString(html, "title")
        val channel = jsonString(html, "ownerChannelName") ?: jsonString(html, "author")
        val transcript = runCatching {
            val base = jsonString(html, "baseUrl")?.takeIf { it.contains("timedtext") } ?: return@runCatching null
            val xml = RecipeExtractor.download(base)
            org.jsoup.Jsoup.parse(xml, "", org.jsoup.parser.Parser.xmlParser()).select("text")
                .joinToString(" ") { org.jsoup.parser.Parser.unescapeEntities(it.text(), false) }.takeIf { it.length > 40 }
        }.getOrNull()
        return Page(title, desc, channel, transcript)
    }

    /** Drops the "follow me", links and hashtag lines that video captions end with. */
    internal fun cleanCaption(text: String): String = text.lines().filterNot { l ->
        val t = l.trim()
        t.contains("http", true) || t.startsWith("#") || t.startsWith("@") ||
            Regex("(?i)\\b(follow|subscribe|instagram|tiktok|youtube|facebook|my channel|link in bio|music|song|affiliate|sponsor)\\b").containsMatchIn(t)
    }.joinToString("\n")

    private fun toRecipe(parsed: TextRecipeParser.Parsed, title: String, url: String, author: String?, servings: String? = null) =
        SchemaRecipeParser.Recipe(
            title = parsed.title?.takeIf { it.length in 3..90 } ?: title,
            servings = servings,
            ingredients = parsed.ingredients,
            steps = parsed.steps,
            categoryHints = emptyList(),
            caloriesKcal = null, proteinGrams = null,
            siteName = siteName(url),
            author = author,
        )

    suspend fun extract(context: Context, url: String): Outcome = withContext(Dispatchers.IO) {
        val site = siteName(url)
        val page = runCatching { readPage(if (isYouTube(url)) watchUrl(url) else url) }.getOrNull()
        val title = page?.title?.removeSuffix(" - YouTube")?.trim()?.takeIf { it.isNotBlank() } ?: "$site video"

        // 1. Written in the caption or description.
        page?.caption?.let { cap ->
            val parsed = TextRecipeParser.parse(cleanCaption(cap), title)
            if (parsed.ingredients.size >= 2) return@withContext Outcome.Found(toRecipe(parsed, title, url, page.channel), "from the video's description")
        }

        // 2. Gemini, with the user's own key.
        val prefs = HelperPrefs(context)
        if (prefs.apiKey.isBlank()) {
            return@withContext Outcome.NotFound(
                if (page == null) "$site didn't let Kvetinka open this video. Screenshot the recipe and share the screenshots instead."
                else "This video's description has no written recipe. Add your free Gemini key in Settings › 🌻 Kitchen helper and Kvetinka can watch the video for you, or screenshot the recipe and share the screenshots."
            )
        }
        val context2 = listOfNotNull(page?.title?.let { "Title: $it" }, page?.caption?.let { "Caption: $it" }, page?.transcript?.let { "Transcript: $it" })
            .joinToString("\n\n").takeIf { it.isNotBlank() }
        if (!isYouTube(url) && context2 == null) {
            return@withContext Outcome.NotFound("$site didn't let Kvetinka open this video. Screenshot the recipe and share the screenshots instead.")
        }
        val text = runCatching { Gemini.recipeFromVideo(prefs, if (isYouTube(url)) watchUrl(url) else null, context2) }
            .getOrElse { return@withContext Outcome.NotFound("Couldn't read the video: ${it.message}. The link is saved to your Inbox.") }
        if (text.isBlank() || text.startsWith("NO RECIPE")) {
            return@withContext Outcome.NotFound("Gemini didn't find a recipe in this video. The link is saved to your Inbox.")
        }
        val aiTitle = Regex("(?im)^TITLE:\\s*(.+)$").find(text)?.groupValues?.get(1)?.trim()
        val serves = Regex("(?im)^SERVES:\\s*(\\S.*)$").find(text)?.groupValues?.get(1)?.trim()
        val body = text.lines().filterNot { it.matches(Regex("(?i)^(TITLE|SERVES):.*")) }.joinToString("\n")
            .replace(Regex("(?im)^INGREDIENTS\\s*:?\\s*$"), "Ingredients").replace(Regex("(?im)^METHOD\\s*:?\\s*$"), "Method")
        val parsed = TextRecipeParser.parse(body, aiTitle ?: title)
        if (!parsed.looksLikeRecipe) return@withContext Outcome.NotFound("Couldn't make out a recipe in this video. The link is saved to your Inbox.")
        Outcome.Found(toRecipe(parsed.copy(title = aiTitle ?: parsed.title), aiTitle ?: title, url, page?.channel, serves), "read by Gemini from the video")
    }
}
