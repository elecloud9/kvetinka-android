package app.kvetinka.notes

import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import kotlin.concurrent.thread
import kotlin.coroutines.resume

/**
 * Turns a recorded voice note into text with the phone's own speech recogniser, on the phone
 * where it supports that (Android 13+ can read from a recording). Only runs when you tap Transcribe.
 */
object Transcriber {
    fun supported(context: Context) =
        Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isRecognitionAvailable(context)

    suspend fun transcribe(context: Context, wav: File, language: String? = null): Result<String> {
        if (!supported(context)) return Result.failure(IllegalStateException("Transcribing needs Android 13 or newer"))
        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                val onDevice = Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
                val sr = if (onDevice) SpeechRecognizer.createOnDeviceSpeechRecognizer(context) else SpeechRecognizer.createSpeechRecognizer(context)
                val pipe = ParcelFileDescriptor.createPipe()
                val pieces = mutableListOf<String>()
                fun finish(r: Result<String>) {
                    runCatching { sr.destroy() }
                    runCatching { pipe[0].close() }
                    if (cont.isActive) cont.resume(r)
                }
                sr.setRecognitionListener(object : RecognitionListener {
                    override fun onResults(results: Bundle?) {
                        results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { pieces += it }
                        val text = pieces.joinToString(" ").trim()
                        finish(if (text.isNotEmpty()) Result.success(text) else Result.failure(IllegalStateException("No words heard")))
                    }
                    override fun onSegmentResults(segmentResults: Bundle) {
                        segmentResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { pieces += it }
                    }
                    override fun onEndOfSegmentedSession() {
                        val text = pieces.joinToString(" ").trim()
                        finish(if (text.isNotEmpty()) Result.success(text) else Result.failure(IllegalStateException("No words heard")))
                    }
                    override fun onError(error: Int) {
                        val text = pieces.joinToString(" ").trim()
                        finish(if (text.isNotEmpty()) Result.success(text) else Result.failure(IllegalStateException("Couldn't transcribe (code $error)")))
                    }
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    language?.let { putExtra(RecognizerIntent.EXTRA_LANGUAGE, it) }
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, pipe[0])
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, VoiceRecorder.RATE)
                    // Long notes come back in pieces instead of stopping at the first pause.
                    putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE)
                }
                sr.startListening(intent)
                // Feed the recording (minus its 44-byte WAV header) into the recogniser.
                thread(name = "transcribe-feed") {
                    runCatching {
                        ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use { out ->
                            FileInputStream(wav).use { input -> input.skip(44); input.copyTo(out) }
                        }
                    }
                }
                cont.invokeOnCancellation { runCatching { sr.destroy() } }
            }
        }
    }
}
