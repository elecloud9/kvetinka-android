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
        val lines = result.textBlocks.flatMap { it.lines }
            .filter { l -> l.boundingBox != null && l.text.count(Char::isLetter) >= 3 }
        val upper = lines.filter { it.boundingBox!!.top < imageHeight * 0.5 }.ifEmpty { lines }
        val title = upper.maxByOrNull { it.boundingBox!!.height() }?.text
        return Result(text, title)
    }
}
