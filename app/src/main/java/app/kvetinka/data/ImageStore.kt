package app.kvetinka.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** Keeps screenshots and photos inside the app, so they're cached on the phone and in backups. */
object ImageStore {
    private const val DIR = "photos"

    /** A new empty file for the camera to write into, and its shareable Uri. */
    fun newPhoto(context: Context): Pair<String, Uri> {
        val name = "$DIR/photo-${System.currentTimeMillis()}.jpg"
        val file = File(context.filesDir, name).apply { parentFile?.mkdirs() }
        return name to FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }

    /** Copies a shared image (e.g. a screenshot from the Share menu) into the app. Returns its path. */
    fun copyIn(context: Context, uri: Uri): String? = runCatching {
        val name = "$DIR/shot-${System.currentTimeMillis()}.jpg"
        val file = File(context.filesDir, name).apply { parentFile?.mkdirs() }
        context.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
        name
    }.getOrNull()

    fun uriFor(context: Context, path: String): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.files", File(context.filesDir, path))

    fun exists(context: Context, path: String) = File(context.filesDir, path).let { it.isFile && it.length() > 0 }
}
