package app.kvetinka.extract

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/** Downloads a page and runs the extraction steps: schema.org data, then microdata, plugin markup and headings. */
object RecipeExtractor {

    sealed interface Result {
        data class Found(val recipe: SchemaRecipeParser.Recipe) : Result
        /** The page loaded but has no recipe data. Step 2 (AI) will handle these. */
        data object NoRecipeData : Result
        data class Failed(val reason: String) : Result
    }

    suspend fun fromUrl(url: String): Result = withContext(Dispatchers.IO) {
        val html = try {
            download(resolve(url))
        } catch (e: Exception) {
            return@withContext Result.Failed(e.message ?: e.javaClass.simpleName)
        }
        SchemaRecipeParser.parse(html, url)?.let { Result.Found(it) } ?: Result.NoRecipeData
    }

    /** Link shorteners and app share links that hide the real recipe site. */
    private val SHORT_HOSTS = Regex(
        "(?i)^(share\\.google|goo\\.gl|g\\.co|bit\\.ly|t\\.co|tinyurl\\.com|pin\\.it|fb\\.me|l\\.facebook\\.com|lm\\.facebook\\.com|" +
            "l\\.instagram\\.com|ow\\.ly|buff\\.ly|rebrand\\.ly|shorturl\\.at|is\\.gd|search\\.app|app\\.goo\\.gl)$"
    )

    fun isShortLink(url: String): Boolean =
        runCatching { SHORT_HOSTS.matches(URL(url).host.removePrefix("www.")) }.getOrDefault(false) || unwrapRedirector(url) != null

    /** google.com/url?q=…, facebook l.php?u=… and similar wrappers carry the real address as a parameter. */
    internal fun unwrapRedirector(url: String): String? {
        val u = runCatching { java.net.URI(url) }.getOrNull() ?: return null
        val host = u.host?.lowercase() ?: return null
        val wrapper = (host.contains("google.") && (u.path == "/url" || u.path.startsWith("/share"))) ||
            host.endsWith("facebook.com") && u.path.startsWith("/l.php") || host == "l.instagram.com"
        if (!wrapper) return null
        val params = u.rawQuery.orEmpty().split('&').mapNotNull {
            val i = it.indexOf('='); if (i <= 0) null else it.substring(0, i) to java.net.URLDecoder.decode(it.substring(i + 1), "UTF-8")
        }.toMap()
        return listOf("url", "q", "u", "link").firstNotNullOfOrNull { k -> params[k]?.takeIf { v -> v.startsWith("http") } }
    }

    /**
     * Follows a short or share link to the real recipe page, so the save is named after the
     * real site and the recipe can be read. Returns the link unchanged when it can't be resolved.
     */
    suspend fun resolve(url: String): String = withContext(Dispatchers.IO) {
        if (!isShortLink(url)) return@withContext url
        var current = url
        repeat(8) {
            unwrapRedirector(current)?.let { current = it; return@repeat }
            val host = runCatching { URL(current).host.removePrefix("www.") }.getOrNull() ?: return@withContext current
            if (!SHORT_HOSTS.matches(host) && !host.contains("google.")) return@withContext current
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 10_000; readTimeout = 10_000
                setRequestProperty("User-Agent", UA)
            }
            try {
                val code = conn.responseCode
                val loc = conn.getHeaderField("Location")
                if (code in 300..399 && loc != null) {
                    current = URL(URL(current), loc).toString()
                } else {
                    // Some share pages redirect with a meta refresh, or only link to the page.
                    val body = runCatching { conn.inputStream.bufferedReader().use { r -> r.readText().take(200_000) } }.getOrDefault("")
                    val next = Regex("(?i)<meta[^>]+http-equiv=[\"']?refresh[^>]+url=([^\"'>]+)").find(body)?.groupValues?.get(1)
                        ?: Regex("(?i)<link[^>]+rel=[\"']canonical[\"'][^>]+href=[\"']([^\"']+)").find(body)?.groupValues?.get(1)
                            ?.takeIf { c -> runCatching { !URL(c).host.contains("google.") }.getOrDefault(false) }
                        ?: Regex("(?i)<a[^>]+href=[\"'](https?://[^\"']+)").findAll(body).map { m -> m.groupValues[1] }
                            .firstOrNull { c -> runCatching { URL(c).host.let { h -> !h.contains("google.") && !h.contains("gstatic") } }.getOrDefault(false) }
                    if (next == null) return@withContext current
                    current = org.jsoup.parser.Parser.unescapeEntities(next.trim(), false)
                }
            } catch (e: Exception) {
                return@withContext current
            } finally {
                conn.disconnect()
            }
        }
        current
    }

    private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

    internal fun download(url: String, maxBytes: Int = 4 * 1024 * 1024): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            // Some recipe sites refuse requests that don't look like a browser.
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36")
            setRequestProperty("Accept", "text/html,application/xhtml+xml")
            setRequestProperty("Accept-Language", "en-GB,en;q=0.9,sk;q=0.8")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("The page answered with HTTP $code")
            val out = ByteArrayOutputStream()
            conn.inputStream.use { input ->
                val buf = ByteArray(16 * 1024)
                while (out.size() < maxBytes) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                }
            }
            val bytes = out.toByteArray()
            // Header first, then <meta charset> in the page (some Slovak sites still use windows-1250).
            val declared = Regex("charset=([\\w-]+)", RegexOption.IGNORE_CASE).find(conn.contentType.orEmpty())?.groupValues?.get(1)
                ?: Regex("<meta[^>]+charset=[\"']?([\\w-]+)", RegexOption.IGNORE_CASE)
                    .find(String(bytes, 0, minOf(bytes.size, 4096), Charsets.ISO_8859_1))?.groupValues?.get(1)
            val charset = declared?.let { runCatching { charset(it) }.getOrNull() } ?: Charsets.UTF_8
            return String(bytes, charset)
        } finally {
            conn.disconnect()
        }
    }
}
