package app.kvetinka.sharing

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import app.kvetinka.data.Repository
import java.io.File

/** Builds the Share intents for one recipe. Works with WhatsApp, email, Messages and so on. */
class RecipeSharer(private val context: Context, private val repo: Repository) {

    private val authority = "${context.packageName}.files"
    private val outDir get() = File(context.cacheDir, "shared").apply { mkdirs() }

    suspend fun load(saveId: Long): RecipePackage? {
        val save = repo.saves.get(saveId) ?: return null
        val category = save.categoryId?.let { repo.categories.get(it)?.name }
        val photoFiles = buildList {
            save.screenshotPath?.let { add(File(context.filesDir, it)) }
            repo.saves.photosOnce(saveId).mapNotNull { it.filePath }.forEach { add(File(context.filesDir, it)) }
        }.filter { it.isFile && it.length() <= MAX_PHOTO_BYTES }.take(MAX_PHOTOS)
        return RecipePackage.from(
            save = save,
            category = category,
            ingredients = repo.saves.ingredientsOnce(saveId),
            steps = repo.saves.stepsOnce(saveId),
            photos = photoFiles.map { it.readBytes() },
            sharedBy = app.kvetinka.data.ProfilePrefs.name.ifBlank { null },
        )
    }

    /** "Share recipe": readable text card, with photos attached when there are any. */
    fun messageIntent(pkg: RecipePackage): Intent {
        val photoUris = pkg.photos.mapIndexed { i, bytes ->
            val f = File(outDir, "${safeName(pkg.title)}-${i + 1}.jpg").apply { writeBytes(bytes) }
            uriFor(f)
        }
        val send = when (photoUris.size) {
            0 -> Intent(Intent.ACTION_SEND).setType("text/plain")
            1 -> Intent(Intent.ACTION_SEND).setType("image/*").putExtra(Intent.EXTRA_STREAM, photoUris[0])
            else -> Intent(Intent.ACTION_SEND_MULTIPLE).setType("image/*")
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(photoUris))
        }
        send.putExtra(Intent.EXTRA_TEXT, pkg.toMessage())
            .putExtra(Intent.EXTRA_SUBJECT, pkg.title)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(send, "Share ${pkg.title}")
    }

    /** "Send Kvetinka file": a small file that opens straight into someone else's Kvetinka. */
    fun fileIntent(pkg: RecipePackage): Intent {
        val f = File(outDir, "${safeName(pkg.title)}.${RecipePackage.EXTENSION}").apply { writeText(pkg.toJson()) }
        val send = Intent(Intent.ACTION_SEND)
            // A common type so WhatsApp and email accept it as a document.
            .setType("application/json")
            .putExtra(Intent.EXTRA_STREAM, uriFor(f))
            .putExtra(Intent.EXTRA_TEXT, "${pkg.title}: open this file with Kvetinka to add the recipe 🌻")
            .putExtra(Intent.EXTRA_SUBJECT, pkg.title)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(send, "Send ${pkg.title} as a Kvetinka file")
    }

    private fun uriFor(f: File): Uri = FileProvider.getUriForFile(context, authority, f)

    companion object {
        private const val MAX_PHOTOS = 4
        private const val MAX_PHOTO_BYTES = 3L * 1024 * 1024
        fun safeName(title: String) = title.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().replace(' ', '-').ifBlank { "recipe" }.take(40)
    }
}
