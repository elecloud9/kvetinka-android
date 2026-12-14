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
            download(url)
        } catch (e: Exception) {
            return@withContext Result.Failed(e.message ?: e.javaClass.simpleName)
        }
        SchemaRecipeParser.parse(html, url)?.let { Result.Found(it) } ?: Result.NoRecipeData
    }

    private fun download(url: String, maxBytes: Int = 4 * 1024 * 1024): String {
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
