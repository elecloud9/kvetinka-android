package app.kvetinka.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kvetinka.data.Repository
import app.kvetinka.ui.Eyebrow
import app.kvetinka.ui.LocalPhotoActions
import app.kvetinka.ui.recipe.RecipeActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** All photos in a grid: food photos, cooking photos, screenshots and scans. Tap one to see it full screen, then open its recipe. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PhotosScreen(repo: Repository, onBack: () -> Unit) {
    val context = LocalContext.current
    var viewing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<app.kvetinka.data.PhotoItem?>(null) }
    viewing?.let { p ->
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        app.kvetinka.ui.recipe.ScreenshotViewer(
            p.path, action = "Open ${p.title}" to { RecipeActivity.open(context, p.saveId) },
            onDelete = {
                scope.launch {
                    repo.deletePhoto(context, p.path)
                    if (p.path in app.kvetinka.sharing.BestPhotos.paths) app.kvetinka.sharing.BestPhotos.toggle(context, p.path)
                }
            },
        ) { viewing = null }
    }
    val all by repo.saves.photos().collectAsStateWithLifecycle(initialValue = emptyList())
    androidx.compose.runtime.LaunchedEffect(Unit) { app.kvetinka.sharing.BestPhotos.load(context) }
    val best = app.kvetinka.sharing.BestPhotos.paths
    var bestOnly by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val bestPhotos = all.filter { it.path in best }
    val photos = if (bestOnly) bestPhotos else all
    val actions = LocalPhotoActions.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                TextButton(onClick = onBack) { Text("‹  Categories") }
                Eyebrow("Your recipe library")
                Text("Photos", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                TextButton(onClick = { actions?.takePhoto?.invoke(true) }) { Text("📷  Snap a food photo") }
                androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    app.kvetinka.ui.KChip("All", !bestOnly, { bestOnly = false })
                    app.kvetinka.ui.KChip("⭐ Best (${bestPhotos.size})", bestOnly, { bestOnly = true })
                }
                if (bestOnly && bestPhotos.isNotEmpty()) {
                    TextButton(onClick = { app.kvetinka.sharing.BestPhotos.share(context, bestPhotos) }) {
                        app.kvetinka.ui.ShareSliceIcon(24.dp)
                        Text("  Share or post your best photos")
                    }
                }
                Text(
                    "Tap ☆ on a photo to add it to your best. Hold a photo to share just that one.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (photos.isEmpty()) {
                    Text(
                        if (bestOnly) "No best photos yet. Tap ☆ on your favourite dish photos." else "Photos you take, scan or share into Kvetinka show up here.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
        items(photos, key = { it.path }) { p ->
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .combinedClickable(onClick = { viewing = p }, onLongClick = { app.kvetinka.sharing.BestPhotos.share(context, listOf(p)) }),
                contentAlignment = Alignment.BottomStart,
            ) {
                Thumbnail(File(context.filesDir, p.path))
                val starred = p.path in best
                Text(
                    if (starred) "⭐" else "☆",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (starred) androidx.compose.ui.graphics.Color(0xFFFFC83D) else androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier.align(Alignment.TopEnd)
                        .background(androidx.compose.ui.graphics.Color(0x66000000), RoundedCornerShape(bottomStart = 10.dp))
                        .clickable { app.kvetinka.sharing.BestPhotos.toggle(context, p.path) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Text(
                    p.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = androidx.compose.ui.graphics.Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Color(0x99000000)).padding(4.dp),
                )
            }
        }
    }
}

/** Small, correctly rotated preview, decoded off the main thread. */
@Composable
private fun Thumbnail(file: File) {
    val bmp by produceState<Bitmap?>(null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= 360 && bounds.outHeight / (sample * 2) >= 360) sample *= 2
                val b = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@runCatching null
                val deg = when (ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
                if (deg == 0f) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(deg) }, true)
            }.getOrNull()
        }
    }
    bmp?.let { Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
}
