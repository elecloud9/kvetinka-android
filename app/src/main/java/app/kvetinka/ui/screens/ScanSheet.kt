package app.kvetinka.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.kvetinka.data.ImageStore
import app.kvetinka.data.Repository
import app.kvetinka.data.SaveKind
import app.kvetinka.extract.Ocr
import app.kvetinka.ui.Eyebrow
import app.kvetinka.ui.KCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Camera options: photograph a recipe to read it, pick a photo, or snap the food itself. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanSheet(repo: Repository, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Survives the trip to the camera app and back.
    var pendingPath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingIsFood by rememberSaveable { mutableStateOf(false) }

    fun process(path: String, food: Boolean) = scope.launch {
        if (food) {
            val title = "Food photo · " + SimpleDateFormat("d MMM", Locale.getDefault()).format(Date())
            val r = withContext(Dispatchers.IO) { repo.saveFromImage(SaveKind.IDEA, title, path, text = null) }
            Toast.makeText(context, r.message, Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Reading the recipe…", Toast.LENGTH_SHORT).show()
            val text = Ocr.read(context, ImageStore.uriFor(context, path))
            val r = withContext(Dispatchers.IO) { repo.saveFromImage(SaveKind.SCAN, "Scanned recipe", path, text) }
            val msg = if (r.ingredients + r.steps > 0) r.message
                else "Photo saved. Couldn't find a recipe in it, so try a sharper, closer photo."
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
        onDismiss()
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val path = pendingPath
        if (ok && path != null && ImageStore.exists(context, path)) process(path, pendingIsFood) else onDismiss()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri == null) { onDismiss(); return@rememberLauncherForActivityResult }
        scope.launch {
            val path = withContext(Dispatchers.IO) { ImageStore.copyIn(context, uri) }
            if (path != null) process(path, food = false) else onDismiss()
        }
    }

    fun takePhoto(food: Boolean) {
        val (path, uri) = ImageStore.newPhoto(context)
        pendingPath = path
        pendingIsFood = food
        camera.launch(uri)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.padding(horizontal = 22.dp).padding(bottom = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Eyebrow("Camera")
            Text("Scan or snap", style = MaterialTheme.typography.headlineSmall)
            KCard("📷  Photograph a recipe", "A cookbook page or handwritten card. Kvetinka reads the ingredients and method.", onClick = { takePhoto(food = false) })
            KCard("🖼  Choose a photo", "A recipe photo or screenshot you already have.", onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            })
            KCard("🍽  Photo of food", "Snap a dish to keep as an idea.", onClick = { takePhoto(food = true) })
            Text(
                "Reading happens on your phone and works offline.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
