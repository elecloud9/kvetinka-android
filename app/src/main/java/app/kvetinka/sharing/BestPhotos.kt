package app.kvetinka.sharing

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.kvetinka.data.ImageStore
import app.kvetinka.data.PhotoItem

/** Your ⭐ best dish photos: a showcase to share or post. Kept on the phone by photo path. */
object BestPhotos {
    private const val FILE = "kvetinka_best_photos"
    private const val KEY = "paths"

    var paths by mutableStateOf<Set<String>>(emptySet())
        private set

    fun load(context: Context) {
        paths = prefs(context).getStringSet(KEY, emptySet())!!.toSet()
    }

    fun toggle(context: Context, path: String) {
        paths = if (path in paths) paths - path else paths + path
        prefs(context).edit().putStringSet(KEY, paths).apply()
    }

    /** Share one or more photos at once (WhatsApp, Instagram, Facebook…), with the dish names as the caption. */
    fun share(context: Context, photos: List<PhotoItem>) {
        if (photos.isEmpty()) return
        val uris = photos.map { ImageStore.uriFor(context, it.path) }
        val names = photos.map { it.title }.distinct()
        val caption = (if (names.size == 1) "🍰 ${names[0]}" else "🍰 From my kitchen: " + names.joinToString(", ")) + "\nMade with Kvetinka 🌻"
        val send = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }.apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_TEXT, caption)
            clipData = ClipData.newRawUri(null, uris[0]).also { c -> uris.drop(1).forEach { c.addItem(ClipData.Item(it)) } }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share your best photos").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun prefs(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
