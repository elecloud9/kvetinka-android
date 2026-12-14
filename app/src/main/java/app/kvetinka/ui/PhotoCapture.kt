package app.kvetinka.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import app.kvetinka.KvetinkaApplication
import app.kvetinka.data.ImageStore
import app.kvetinka.data.SaveKind
import app.kvetinka.extract.Ocr
import app.kvetinka.security.AppLock
import app.kvetinka.ui.recipe.RecipeActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Take a photo (recipe or food) or pick one. Available anywhere under [PhotoCaptureHost]. */
class PhotoActions(val takePhoto: (food: Boolean) -> Unit, val pickPhoto: () -> Unit)

val LocalPhotoActions = staticCompositionLocalOf<PhotoActions?> { null }

/**
 * Holds the camera and photo-picker for the whole app, so a photo is never lost: earlier the
 * camera was started from a bottom sheet that could be gone (sheet closed, screen rotated by the
 * camera, app locked) by the time the photo came back, and the photo went nowhere.
 * The pending photo path is kept on disk, saving runs in the app's own scope, and every photo
 * ends with a message and opens the new save.
 */
@Composable
fun PhotoCaptureHost(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val (path, food) = Pending.take(context) ?: return@rememberLauncherForActivityResult
        // Some cameras report "cancelled" even though they wrote the photo, so trust the file.
        if (ImageStore.exists(context, path)) process(context, path, food)
        else if (ok) toast(context, "The camera didn't return a photo. Please try again.")
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        val app = context.applicationContext as KvetinkaApplication
        app.appScope.launch {
            val path = ImageStore.copyIn(app, uri)
            if (path != null) process(app, path, food = false)
            else withContext(Dispatchers.Main) { toast(app, "Couldn't open that photo") }
        }
    }
    val actions = remember {
        PhotoActions(
            takePhoto = { food ->
                val (path, uri) = ImageStore.newPhoto(context)
                Pending.put(context, path, food)
                AppLock.skipNextLock()
                camera.launch(uri)
            },
            pickPhoto = {
                AppLock.skipNextLock()
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        )
    }
    CompositionLocalProvider(LocalPhotoActions provides actions, content = content)
}

private fun toast(context: Context, msg: String) = Toast.makeText(context.applicationContext, msg, Toast.LENGTH_LONG).show()

private fun process(context: Context, path: String, food: Boolean) {
    val app = context.applicationContext as KvetinkaApplication
    val repo = app.repository
    app.appScope.launch {
        ImageStore.normalizeOrientation(app, path)
        val r = if (food) {
            val title = "Food photo · " + SimpleDateFormat("d MMM", Locale.getDefault()).format(Date())
            repo.saveFromImage(SaveKind.IDEA, title, path, text = null)
        } else {
            withContext(Dispatchers.Main) { toast(app, "Reading the recipe…") }
            val ocr = Ocr.readWithTitle(app, ImageStore.uriFor(app, path))
            repo.saveFromImage(SaveKind.SCAN, "Scanned recipe", path, ocr?.text, titleHint = ocr?.titleHint)
        }
        withContext(Dispatchers.Main) {
            toast(
                app,
                when {
                    food -> "Food photo saved to your Inbox and Photos"
                    r.ingredients + r.steps > 0 -> "${r.message}. Check it: press and hold any line to fix it."
                    else -> "Photo saved to your Inbox. No recipe text found, so try a sharper, closer photo."
                },
            )
            RecipeActivity.open(app, r.id, askName = true)
        }
    }
}

/** The photo the camera is writing, kept on disk in case Android restarts the app meanwhile. */
private object Pending {
    private const val FILE = "kvetinka_settings"
    fun put(c: Context, path: String, food: Boolean) =
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString("pending_photo", path).putBoolean("pending_food", food).commit()
    fun take(c: Context): Pair<String, Boolean>? {
        val p = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val path = p.getString("pending_photo", null) ?: return null
        val food = p.getBoolean("pending_food", false)
        p.edit().remove("pending_photo").remove("pending_food").apply()
        return path to food
    }
}
