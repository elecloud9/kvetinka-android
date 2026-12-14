package app.kvetinka.sharing

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** Give Kvetinka to a friend: a download link, or the app file itself. */
object ShareApp {
    const val LINK = "https://github.com/elecloud9/kvetinka-releases/releases/latest"

    private val steps = """
        1. Open the link on your Android phone and tap the file that ends in .apk.
        2. If the phone asks, allow installing apps from your browser (or from WhatsApp, if you got the file there).
        3. Tap Install, then open Kvetinka 🌻
        It updates itself from Settings › Updates.
    """.trimIndent()

    /** A message with the download link and short install steps. */
    fun shareLink(c: Context) {
        val text = "🍰 Here's Kvetinka, the recipe app I use to save and cook recipes. It's free.\n\n$LINK\n\n$steps"
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        c.startActivity(Intent.createChooser(send, "Share Kvetinka").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Sends this phone's copy of the app (works by Quick Share or WhatsApp, no internet needed for them). */
    fun shareFile(c: Context) {
        val dir = File(c.cacheDir, "shared").apply { mkdirs() }
        val apk = File(dir, "Kvetinka.apk")
        File(c.applicationInfo.sourceDir).copyTo(apk, overwrite = true)
        val uri = FileProvider.getUriForFile(c, "${c.packageName}.files", apk)
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/vnd.android.package-archive")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, "🍰 Kvetinka recipe app. Tap the file, allow installing if asked, then Install.")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        c.startActivity(Intent.createChooser(send, "Send the Kvetinka app").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
