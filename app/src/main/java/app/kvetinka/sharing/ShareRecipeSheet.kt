package app.kvetinka.sharing

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.kvetinka.data.Repository
import app.kvetinka.data.SavedItem
import app.kvetinka.ui.Eyebrow
import app.kvetinka.ui.KCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Share one recipe with family: as a WhatsApp-friendly message, or as a Kvetinka file. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareRecipeSheet(save: SavedItem, repo: Repository, onDelete: (() -> Unit)? = null, onEditSource: (() -> Unit)? = null, onOrganise: (() -> Unit)? = null, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sharer = RecipeSharer(context, repo)

    fun share(asFile: Boolean) = scope.launch {
        val intent = withContext(Dispatchers.IO) {
            sharer.load(save.id)?.let { if (asFile) sharer.fileIntent(it) else sharer.messageIntent(it) }
        }
        if (intent != null) context.startActivity(intent)
        else Toast.makeText(context, "Couldn't load this recipe", Toast.LENGTH_SHORT).show()
        onDismiss()
    }

    // Open fully and scroll, so the last options (Move, Who published, Delete) are never cut off.
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(save.title, style = MaterialTheme.typography.headlineSmall)
            // One tap to mark or unmark, right at the top.
            androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val st = save.status
                fun mark(to: app.kvetinka.data.SaveStatus) = scope.launch {
                    repo.saves.setStatus(listOf(save.id), if (st == to) app.kvetinka.data.SaveStatus.INBOX else to); onDismiss()
                }
                app.kvetinka.ui.KChip("🥄 To try", st == app.kvetinka.data.SaveStatus.TO_TRY, { mark(app.kvetinka.data.SaveStatus.TO_TRY) })
                app.kvetinka.ui.KChip(if (st == app.kvetinka.data.SaveStatus.TRIED) "✅ Tried ✕" else "✅ Tried", st == app.kvetinka.data.SaveStatus.TRIED, { mark(app.kvetinka.data.SaveStatus.TRIED) })
                app.kvetinka.ui.KChip(if (save.favorite) "★ Favourite" else "☆ Favourite", save.favorite, { scope.launch { repo.saves.setFavorite(save.id, !save.favorite); onDismiss() } })
            }
            KCard(
                if (save.pinned) "📌  Unpin" else "📌  Pin as a regular",
                if (save.pinned) "Remove from the top of your Inbox." else "Keep it at the top of your Inbox for quick cooking.",
                onClick = { scope.launch { repo.saves.setPinned(save.id, !save.pinned); onDismiss() } },
            )
            androidx.compose.foundation.layout.Row(Modifier.padding(top = 6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                app.kvetinka.ui.ShareSliceIcon(28.dp)
                androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
                Eyebrow("Share a slice with friends and family")
            }
            KCard(
                "Send to a friend",
                "A tidy message with photos, for WhatsApp, email or texts. Anyone can read it.",
                onClick = { share(asFile = false) },
                trailing = { app.kvetinka.ui.ShareSliceIcon(32.dp) },
            )
            KCard(
                "🌻  Send Kvetinka file",
                "Opens straight into their Kvetinka app, with your tweaks and photos.",
                onClick = { share(asFile = true) },
            )
            Text(
                "Your tweaks are included and marked as tweaks. Personal notes and voice memos stay on your phone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (onOrganise != null) {
                KCard("🗂  Move · mark", "Category, To try, Tried or Favourite.", onClick = { onDismiss(); onOrganise() })
            }
            if (onEditSource != null) {
                KCard(
                    "✎  Who published this",
                    app.kvetinka.extract.Attribution.line(save.author, save.sourceName) ?: "Add the original author so it travels with every share.",
                    onClick = { onDismiss(); onEditSource() },
                )
            }
            if (onDelete != null) {
                KCard("🗑  Delete", "Remove this save with its photos and notes.", onClick = { onDismiss(); onDelete() })
            }
        }
    }
}
