package app.kvetinka.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.kvetinka.data.Repository
import app.kvetinka.ui.Eyebrow
import app.kvetinka.ui.KCard
import app.kvetinka.ui.LocalPhotoActions

/**
 * Camera options: photograph a recipe to read it, pick a photo, or snap the food itself.
 * The camera itself lives at app level (PhotoCaptureHost), so closing this sheet can't lose a photo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanSheet(@Suppress("UNUSED_PARAMETER") repo: Repository, onDismiss: () -> Unit) {
    val photos = LocalPhotoActions.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.padding(horizontal = 22.dp).padding(bottom = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Eyebrow("Camera")
            Text("Scan or snap", style = MaterialTheme.typography.headlineSmall)
            KCard("📷  Photograph a recipe", "A cookbook page or handwritten card. Kvetinka reads the ingredients and method.",
                onClick = { onDismiss(); photos?.takePhoto?.invoke(false) })
            KCard("🖼  Choose a photo", "A recipe photo or screenshot you already have.",
                onClick = { onDismiss(); photos?.pickPhoto?.invoke() })
            KCard("🍽  Photo of food", "Snap a dish to keep as an idea.",
                onClick = { onDismiss(); photos?.takePhoto?.invoke(true) })
            Text(
                "Every photo is saved to your Inbox and Photos. Reading happens on your phone and works offline.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
