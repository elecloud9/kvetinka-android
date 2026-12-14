package app.kvetinka.extract

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Step 3 of extraction: reads the text in a photo or screenshot, on the phone, offline. */
object Ocr {
    /** [titleHint]: the biggest line of text in the top half of the page, usually the recipe's name. */
    data class Result(val text: String, val titleHint: String?)

    suspend fun read(context: Context, uri: Uri): String? = readWithTitle(context, uri)?.text

    suspend fun readWithTitle(context: Context, uri: Uri): Result? {
        val image = runCatching { InputImage.fromFilePath(context, uri) }.getOrNull() ?: return null
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            suspendCancellableCoroutine { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { result -> cont.resume(toResult(result, image.height)) }
                    .addOnFailureListener { cont.resume(null) }
            }
        } finally {
            recognizer.close()
        }
    }

    private fun toResult(result: Text, imageHeight: Int): Result {
        // Keep reading order: block by block, line by line.
        val text = result.textBlocks.joinToString("\n") { b -> b.lines.joinToString("\n") { it.text } }
        val all = result.textBlocks.flatMap { it.lines }
        // Real letter height from the corner points, so sideways or tilted pages still work.
        fun height(l: Text.Line): Float {
            val c = l.cornerPoints ?: return l.boundingBox?.height()?.toFloat() ?: 0f
            if (c.size < 4) return l.boundingBox?.height()?.toFloat() ?: 0f
            return kotlin.math.hypot((c[3].x - c[0].x).toFloat(), (c[3].y - c[0].y).toFloat())
        }
        val cands = all.filter { l ->
            l.text.count(Char::isLetter) >= 3 && !TextRecipeParser.isYieldLine(l.text) &&
                !Regex("\\d\\s*(g|kg|ml|l|oz|lb|tbsp|tsp|cups?)\\b", RegexOption.IGNORE_CASE).containsMatchIn(l.text)
        }
        val best = cands.maxByOrNull { height(it) } ?: return Result(text, null)
        val h = height(best)
        // Two-line titles ("WALNUT &" / "SEED BREAD"): join the next line of the same size.
        val i = all.indexOf(best)
        val next = all.getOrNull(i + 1)?.takeIf { it in cands && height(it) >= h * 0.75f && height(it) <= h * 1.3f }
        val prev = all.getOrNull(i - 1)?.takeIf { it in cands && height(it) >= h * 0.75f && height(it) <= h * 1.3f }
        val title = listOfNotNull(prev, best, next).joinToString(" ") { it.text.trim() }
            .replace(Regex("\\s+"), " ").takeIf { it.length <= 60 } ?: best.text
        return Result(text, title)
    }
}
