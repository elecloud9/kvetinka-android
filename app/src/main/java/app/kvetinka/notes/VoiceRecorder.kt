package app.kvetinka.notes

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File
import java.io.RandomAccessFile
import kotlin.concurrent.thread

/**
 * Records a voice note as 16 kHz mono WAV: plays back anywhere, and is the format the phone's
 * speech recogniser accepts for transcribing later.
 */
class VoiceRecorder(private val file: File) {
    @Volatile private var running = false
    private var worker: Thread? = null
    private var startedAt = 0L

    @SuppressLint("MissingPermission") // Checked by the caller before starting.
    fun start() {
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, min * 4)
        file.parentFile?.mkdirs()
        running = true
        startedAt = System.currentTimeMillis()
        worker = thread(name = "voice-note") {
            RandomAccessFile(file, "rw").use { out ->
                out.setLength(0)
                out.write(ByteArray(44)) // Header written at the end, once the length is known.
                val buf = ByteArray(min)
                rec.startRecording()
                while (running) {
                    val n = rec.read(buf, 0, buf.size)
                    if (n > 0) out.write(buf, 0, n)
                }
                rec.stop(); rec.release()
                writeHeader(out, (out.length() - 44).toInt())
            }
        }
    }

    /** Stops and returns the length in ms. */
    fun stop(): Long {
        running = false
        worker?.join(2000)
        return System.currentTimeMillis() - startedAt
    }

    private fun writeHeader(out: RandomAccessFile, dataLen: Int) {
        fun le32(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte())
        fun le16(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte())
        out.seek(0)
        out.write("RIFF".toByteArray()); out.write(le32(36 + dataLen)); out.write("WAVE".toByteArray())
        out.write("fmt ".toByteArray()); out.write(le32(16)); out.write(le16(1)); out.write(le16(1))
        out.write(le32(RATE)); out.write(le32(RATE * 2)); out.write(le16(2)); out.write(le16(16))
        out.write("data".toByteArray()); out.write(le32(dataLen))
    }

    companion object { const val RATE = 16_000 }
}
