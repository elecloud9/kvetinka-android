package app.kvetinka.data

/**
 * A comparable form of a link, so sharing the same page twice is spotted even when the
 * second share carries tracking bits (utm_*, fbclid, igshid...), a #fragment, "www." or
 * a trailing slash.
 */
object UrlKey {
    private val tracking = Regex("^(utm_.*|fbclid|gclid|igshid|igsh|si|mc_cid|mc_eid|ref|ref_src|share|mibextid)$", RegexOption.IGNORE_CASE)

    fun of(url: String): String {
        var u = url.trim().substringBefore('#')
        u = u.replaceFirst(Regex("^https?://", RegexOption.IGNORE_CASE), "")
        u = u.replaceFirst(Regex("^(www\\.|m\\.)", RegexOption.IGNORE_CASE), "")
        val path = u.substringBefore('?')
        val query = u.substringAfter('?', "")
            .split('&').filter { it.isNotBlank() && !tracking.matches(it.substringBefore('=')) }
            .sorted().joinToString("&")
        val host = path.substringBefore('/').lowercase()
        val rest = path.substringAfter('/', "").trimEnd('/')
        return buildString {
            append(host)
            if (rest.isNotEmpty()) append('/').append(rest)
            if (query.isNotEmpty()) append('?').append(query)
        }
    }
}
