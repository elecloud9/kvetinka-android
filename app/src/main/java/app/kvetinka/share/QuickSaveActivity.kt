package app.kvetinka.share

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import app.kvetinka.KvetinkaApplication
import app.kvetinka.data.SaveKind
import app.kvetinka.data.ImageStore
import app.kvetinka.extract.Ocr
import app.kvetinka.extract.RecipeExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.kvetinka.ui.Eyebrow
import app.kvetinka.ui.recipe.RecipeActivity
import app.kvetinka.ui.KCard
import app.kvetinka.ui.theme.KvetinkaTheme
import kotlinx.coroutines.launch

/**
 * Screens 01 + 02: receives a link or image from the phone's Share menu and shows the
 * Quick save sheet over the app the person was in.
 */
class QuickSaveActivity : ComponentActivity() {
    /** The save just made, so its name can be asked for. */
    private var lastId: Long? = null
    /** True when a full recipe was read from the page: open it for review instead of the quick name box. */
    private var extractedRecipe = false


    data class Shared(val url: String?, val title: String, val image: Uri?, val text: String = "", val moreImages: List<Uri> = emptyList()) {
        /** The original publisher, if the shared text or link names one. */
        val author get() = app.kvetinka.extract.Attribution.guess(sharedText = text, url = url)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sharedAsIs = parse(intent)
        val repo = (application as KvetinkaApplication).repository
        setContent {
            KvetinkaTheme {
                var naming by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Pair<Long, String>?>(null) }
                val cats by repo.categories.all().collectAsStateWithLifecycle(initialValue = emptyList())
                if (naming == null) QuickSaveSheet(
                    shared = sharedAsIs,
                    categories = cats,
                    onDismiss = { finish() },
                    onSave = { kind, pickedCategory, toTry ->
                        lifecycleScope.launch {
                            // share.google and other short links: use the real recipe site from here on.
                            val shared = sharedAsIs.url?.let { sharedAsIs.copy(url = RecipeExtractor.resolve(it)) } ?: sharedAsIs
                            // Same page shared again: open or fill in the earlier save, never a duplicate.
                            val existing = if (shared.image == null && shared.url != null)
                                withContext(Dispatchers.IO) { repo.findByUrl(shared.url) } else null
                            if (existing != null) {
                                val hasRecipe = withContext(Dispatchers.IO) { repo.hasRecipe(existing.id) }
                                val msg = if (kind == SaveKind.RECIPE && !hasRecipe) {
                                    extractAndSave(repo, shared, intoId = existing.id)
                                } else "Already in Kvetinka, opened it for you"
                                Toast.makeText(this@QuickSaveActivity, msg, Toast.LENGTH_LONG).show()
                                RecipeActivity.open(this@QuickSaveActivity, existing.id)
                                finish()
                                return@launch
                            }
                            val msg = when {
                                kind == SaveKind.RECIPE && shared.url != null -> extractAndSave(repo, shared)
                                // A shared screenshot is kept in the app and read on the phone, so
                                // a recipe in it can be cooked from like any other.
                                shared.image != null && kind != SaveKind.PIN -> saveImage(repo, shared, kind)
                                else -> {
                                    // TODO: open the category picker (screen 11) for IDEA.
                                    lastId = repo.quickSave(kind, shared.title.ifBlank { shared.url?.let { app.kvetinka.extract.VideoRecipe.siteName(it) + " video" } ?: "" }, shared.url, author = shared.author)
                                    if (shared.url?.let(app.kvetinka.extract.VideoRecipe::isVideo) == true) "🎞 Saved to Videos (Categories › Videos)" else "Saved to Kvetinka"
                                }
                            }
                            Toast.makeText(this@QuickSaveActivity, msg, Toast.LENGTH_LONG).show()
                            // Category and To try picked in the sheet win over Kvetinka's guess.
                            lastId?.let { newId ->
                                withContext(Dispatchers.IO) {
                                    if (pickedCategory != null) repo.saves.setCategory(listOf(newId), pickedCategory)
                                    if (toTry) repo.saves.setStatus(listOf(newId), app.kvetinka.data.SaveStatus.TO_TRY)
                                }
                            }
                            // Ask for the name straight away, pre-filled with what Kvetinka found.
                            val id = lastId
                            val save = id?.let { withContext(Dispatchers.IO) { repo.saves.get(it) } }
                            if (save != null && extractedRecipe) {
                                // Same review as after a scan: name, same-dish check, and press-and-hold to fix lines.
                                RecipeActivity.open(this@QuickSaveActivity, save.id, askName = true)
                                finish()
                            } else if (save != null) naming = save.id to save.title else finish()
                        }
                    },
                )
                var checking by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Long?>(null) }
                naming?.let { (id, title) ->
                    if (checking == null) app.kvetinka.ui.NameDialog(
                        initial = title,
                        onDone = { name ->
                            lifecycleScope.launch {
                                if (name != null) withContext(Dispatchers.IO) { repo.rename(id, name) }
                                checking = id
                            }
                        },
                    )
                }
                // Same dish saved before? Join them so everything is in one recipe.
                checking?.let { id -> app.kvetinka.ui.SameDishCheck(repo, id) { finish() } }
            }
        }
    }

    private suspend fun saveImage(repo: app.kvetinka.data.Repository, shared: Shared, kind: SaveKind): String {
        val path = withContext(Dispatchers.IO) { ImageStore.copyIn(this@QuickSaveActivity, shared.image!!) }
            ?: return "Couldn't read that image"
        Toast.makeText(this, "Reading the screenshot…", Toast.LENGTH_SHORT).show()
        withContext(Dispatchers.IO) { ImageStore.normalizeOrientation(this@QuickSaveActivity, path) }
        val ocr = Ocr.readWithTitle(this, ImageStore.uriFor(this, path))
        val saveKind = if (kind == SaveKind.RECIPE) SaveKind.SCREENSHOT else kind
        // The other screenshots of the same recipe, read in the order they were shared.
        val more = withContext(Dispatchers.IO) {
            shared.moreImages.mapNotNull { u -> ImageStore.copyIn(this@QuickSaveActivity, u)?.also { ImageStore.normalizeOrientation(this@QuickSaveActivity, it) } }
        }
        val moreText = more.mapNotNull { Ocr.read(this, ImageStore.uriFor(this, it)) }
        val allText = (listOfNotNull(ocr?.text) + moreText).joinToString("\n").ifBlank { null }
        return withContext(Dispatchers.IO) {
            val r = repo.saveFromImage(saveKind, shared.title.ifBlank { "Screenshot" }, path, allText, shared.url, titleHint = ocr?.titleHint)
            if (more.isNotEmpty()) repo.addScreenshots(r.id, more)
            lastId = r.id
            r.message + if (more.isNotEmpty()) " (from ${more.size + 1} screenshots)" else ""
        }
    }

    private suspend fun extractAndSave(repo: app.kvetinka.data.Repository, shared: Shared, intoId: Long? = null): String {
        val url = shared.url!!
        if (app.kvetinka.extract.VideoRecipe.isVideo(url)) {
            Toast.makeText(this, "Reading the recipe from the video…", Toast.LENGTH_LONG).show()
            return when (val v = app.kvetinka.extract.VideoRecipe.extract(this, url)) {
                is app.kvetinka.extract.VideoRecipe.Outcome.Found -> {
                    lastId = withContext(Dispatchers.IO) { repo.saveExtracted(v.recipe, url, intoId, sharedText = shared.text) }
                    extractedRecipe = true
                    "Recipe saved ${v.how}: ${v.recipe.ingredients.size} ingredients, ${v.recipe.steps.size} steps"
                }
                is app.kvetinka.extract.VideoRecipe.Outcome.NotFound -> {
                    if (intoId == null) lastId = repo.quickSave(SaveKind.PIN, shared.title, url, author = shared.author)
                    v.message
                }
            }
        }
        Toast.makeText(this, "Reading the recipe…", Toast.LENGTH_SHORT).show()
        val result = RecipeExtractor.fromUrl(url)
        // Re-shared page without recipe data: keep the earlier save as it is.
        if (intoId != null && result !is RecipeExtractor.Result.Found) return "Already in Kvetinka, opened it for you"
        return when (result) {
            is RecipeExtractor.Result.Found -> {
                val r = result.recipe
                lastId = withContext(Dispatchers.IO) { repo.saveExtracted(r, url, intoId, sharedText = shared.text) }
                extractedRecipe = true
                (if (intoId != null) "Already saved, recipe added: " else "Recipe saved: ") +
                    "${r.ingredients.size} ingredients, ${r.steps.size} steps"
            }
            RecipeExtractor.Result.NoRecipeData -> {
                lastId = repo.quickSave(SaveKind.PIN, shared.title, url, author = shared.author)
                "No recipe data on this page yet, so the link was pinned to your Inbox"
            }
            is RecipeExtractor.Result.Failed -> {
                lastId = repo.quickSave(SaveKind.PIN, shared.title, url, author = shared.author)
                "Couldn't open the page, so the link was pinned to your Inbox"
            }
        }
    }

    companion object {
        private val URL_REGEX = Regex("""https?://\S+""")

        fun parse(intent: Intent): Shared {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
            val url = URL_REGEX.find(text)?.value
            val image: Uri? = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            val title = subject.ifBlank { text.replace(url.orEmpty(), "").trim() }
            // Several screenshots shared at once: one recipe, read from all of them in order.
            if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
                val list: List<Uri> = (if (Build.VERSION.SDK_INT >= 33) intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                    else @Suppress("DEPRECATION") intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)) ?: arrayListOf()
                if (list.isNotEmpty()) return Shared(url, title, list.first(), text, list.drop(1))
            }
            return Shared(url, title, image, text)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickSaveSheet(
    shared: QuickSaveActivity.Shared,
    categories: List<app.kvetinka.data.Category>,
    onDismiss: () -> Unit,
    onSave: (SaveKind, Long?, Boolean) -> Unit,
) {
    var categoryId by remember { mutableStateOf<Long?>(null) }
    var toTry by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var choice by remember { mutableStateOf(if (shared.image != null) SaveKind.SCREENSHOT else SaveKind.PIN) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Eyebrow("Quick save")
            Text("Save to Kvetinka", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Choose what to keep now. You can add more later.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            KCard(shared.title.ifBlank { "Shared item" }, shared.url ?: if (shared.image != null) "Screenshot" else null)

            val isVideo = shared.url?.let(app.kvetinka.extract.VideoRecipe::isVideo) == true
            if (isVideo) Option("01", "🎞 Save video", "Keep it in Videos to watch again, even if the recipe can't be read.", choice == SaveKind.PIN) { choice = SaveKind.PIN }
            else Option("01", "Pin for later", "Keep the original link in your inbox.", choice == SaveKind.PIN) { choice = SaveKind.PIN }
            Option("02", "Save screenshot", "Attach an image and keep the source link.", choice == SaveKind.SCREENSHOT) { choice = SaveKind.SCREENSHOT }
            Option("03", "Extract recipe", "Try to save ingredients and method from the page.", choice == SaveKind.RECIPE) { choice = SaveKind.RECIPE }
            Option("04", "Save screenshot as idea", "Choose a category for the screenshot.", choice == SaveKind.IDEA) { choice = SaveKind.IDEA }

            // Optional: file it straight away.
            Eyebrow("Category (optional)", Modifier.padding(top = 4.dp))
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                androidx.compose.material3.FilterChip(selected = toTry, onClick = { toTry = !toTry }, label = { Text("🥄 To try") })
                categories.forEach { c ->
                    androidx.compose.material3.FilterChip(
                        selected = categoryId == c.id,
                        onClick = { categoryId = if (categoryId == c.id) null else c.id },
                        label = { Text(c.name) },
                    )
                }
            }
            Button(
                onClick = { onSave(choice, categoryId, toTry) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(top = 4.dp),
            ) { Text("Save to inbox", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

@Composable
private fun Option(n: String, title: String, body: String, selected: Boolean, onClick: () -> Unit) {
    KCard("$n  $title", body, if (selected) "●" else "○", onClick = onClick)
}
