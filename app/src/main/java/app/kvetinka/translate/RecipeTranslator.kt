package app.kvetinka.translate

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Languages the recipe can be shown in. */
enum class Lang(val code: String, val label: String) {
    EN(TranslateLanguage.ENGLISH, "English"),
    SK(TranslateLanguage.SLOVAK, "Slovenčina"),
    CS(TranslateLanguage.CZECH, "Čeština"),
}

/**
 * Translates a recipe on the phone with Google ML Kit. The first time a language is used its
 * model (about 30 MB) is downloaded; after that it works offline. Nothing is sent to a server.
 */
object RecipeTranslator {
    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
        addOnSuccessListener { c.resume(it) }
        addOnFailureListener { c.resumeWithException(it) }
    }

    /** ML Kit code of the text's language, or null when unsure. */
    suspend fun detect(text: String): String? {
        val client = LanguageIdentification.getClient()
        return try {
            client.identifyLanguage(text.take(600)).await().takeIf { it != "und" }
        } catch (_: Exception) { null } finally { client.close() }
    }

    fun nameOf(code: String?): String = when (code) {
        TranslateLanguage.ENGLISH -> "English"
        TranslateLanguage.SLOVAK -> "Slovak"
        TranslateLanguage.CZECH -> "Czech"
        TranslateLanguage.GERMAN -> "German"
        TranslateLanguage.POLISH -> "Polish"
        TranslateLanguage.HUNGARIAN -> "Hungarian"
        TranslateLanguage.FRENCH -> "French"
        TranslateLanguage.ITALIAN -> "Italian"
        TranslateLanguage.SPANISH -> "Spanish"
        null -> "the original"
        else -> code
    }

    /**
     * Translates every line into [target]. Returns original → translated, and the language it
     * was translated from. Lines already in [target] are left as they are.
     */
    suspend fun translate(context: Context, lines: List<String>, target: Lang): Pair<Map<String, String>, String?> {
        val wanted = lines.filter { it.isNotBlank() }.distinct()
        if (wanted.isEmpty()) return emptyMap<String, String>() to null
        val source = detect(wanted.joinToString("\n"))
        val from = source?.let { TranslateLanguage.fromLanguageTag(it) } ?: TranslateLanguage.ENGLISH
        if (from == target.code) return wanted.associateWith { it } to from
        val translator = Translation.getClient(
            TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(target.code).build()
        )
        try {
            translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            val out = LinkedHashMap<String, String>()
            for (l in wanted) out[l] = runCatching { translator.translate(l).await() }.getOrDefault(l)
            return out to from
        } finally {
            translator.close()
        }
    }
}
