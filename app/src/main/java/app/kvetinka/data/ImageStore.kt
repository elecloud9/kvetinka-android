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

    /**
     * Cameras often save photos sideways with a "rotate me" note (EXIF). Turn the pixels the right
     * way up once, so text reading and every preview see an upright page.
     */
    fun normalizeOrientation(context: Context, path: String) = runCatching {
        val f = File(context.filesDir, path)
        val exif = android.media.ExifInterface(f.path)
        val deg = when (exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return@runCatching
        }
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(f.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 3200) sample *= 2
        val src = android.graphics.BitmapFactory.decodeFile(f.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return@runCatching
        val rotated = android.graphics.Bitmap.createBitmap(src, 0, 0, src.width, src.height, android.graphics.Matrix().apply { postRotate(deg) }, true)
        f.outputStream().use { rotated.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, it) }
        // The new file has no rotation note, so nothing turns it a second time.
    }

    fun exists(context: Context, path: String) = File(context.filesDir, path).let { it.isFile && it.length() > 0 }
}
