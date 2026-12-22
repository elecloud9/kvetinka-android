@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package app.kvetinka.ui.recipe

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kvetinka.R
import app.kvetinka.data.CookStage
import app.kvetinka.data.Ingredient
import app.kvetinka.data.Repository
import app.kvetinka.data.SavedItem
import app.kvetinka.data.Step
import app.kvetinka.sharing.ShareRecipeSheet
import app.kvetinka.ui.Eyebrow
import app.kvetinka.ui.theme.LocalIsDark
import app.kvetinka.ui.theme.LocalTweakColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class Mode { RECIPE, CHART, COOK }

/** Tint for the faded logo behind recipes. */
private val LogoTint = androidx.compose.ui.graphics.Color(0xFF0F9488)

/** Soft faded pink for the "Up next" line: deeper on light backgrounds, paler on dark. */
@Composable
private fun UpNextPink(): androidx.compose.ui.graphics.Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) androidx.compose.ui.graphics.Color(0xFFF2A7BB).copy(alpha = 0.8f)
    else androidx.compose.ui.graphics.Color(0xFFC0627E).copy(alpha = 0.75f)
}

@Composable
fun RecipeScreen(repo: Repository, saveId: Long, askName: Boolean = false, onClose: () -> Unit) {
    val save by repo.saves.byId(saveId).collectAsStateWithLifecycle(initialValue = null)
    val ingredients by repo.saves.ingredients(saveId).collectAsStateWithLifecycle(initialValue = emptyList())
    val steps by repo.saves.steps(saveId).collectAsStateWithLifecycle(initialValue = emptyList())
    var mode by rememberSaveable { mutableStateOf(Mode.RECIPE) }
    var cookIndex by rememberSaveable { mutableIntStateOf(0) }
    // How much to make: 0.5 = half, 2 = double. Only changes what you see until you make a copy.
    var factor by rememberSaveable { mutableStateOf(1.0) }
    // 🌐 Translation of the open recipe (on the phone, ML Kit).
    var translateTo by rememberSaveable { mutableStateOf<String?>(null) }
    var trState by remember { mutableStateOf(app.kvetinka.translate.TranslationState()) }
    val trCtx = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(translateTo, ingredients, steps) {
        val target = translateTo?.let { app.kvetinka.translate.Lang.valueOf(it) }
        if (target == null) { trState = app.kvetinka.translate.TranslationState(); return@LaunchedEffect }
        trState = trState.copy(target = target, busy = true, error = null)
        val lines = ingredients.map { it.tweakText ?: it.originalText } + steps.map { it.tweakText ?: it.originalText }
        trState = runCatching { app.kvetinka.translate.RecipeTranslator.translate(trCtx, lines, target) }.fold(
            onSuccess = { (map, from) -> app.kvetinka.translate.TranslationState(target, map, from) },
            onFailure = { app.kvetinka.translate.TranslationState(target, error = it.message ?: "no connection") },
        )
    }
    val translation = trState.copy(set = { l -> translateTo = l?.name })
    // Let the 🌻 helper know which recipe is open.
    val helperText = save?.let { sv ->
        buildString {
            append(sv.title)
            sv.servings?.let { append("\nServes: ").append(it) }
            if (ingredients.isNotEmpty()) append("\nIngredients:\n").append(ingredients.joinToString("\n") { "- " + (it.tweakText ?: it.originalText) })
            if (steps.isNotEmpty()) append("\nMethod:\n").append(steps.mapIndexed { i, st -> "${i + 1}. " + (st.tweakText ?: st.originalText) }.joinToString("\n"))
        }
    }
    androidx.compose.runtime.DisposableEffect(helperText) {
        app.kvetinka.assistant.HelperContext.recipe = helperText
        onDispose { app.kvetinka.assistant.HelperContext.recipe = null }
    }
    // Finishing cooking: mark it Tried, and offer a "photo finish" of the dish.
    var finishing by remember { mutableStateOf(false) }
    val finishCtx = LocalContext.current
    val finishScope = rememberCoroutineScope()
    var pendingFinishPhoto by rememberSaveable { mutableStateOf<String?>(null) }
    val finishCamera = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.TakePicture()
    ) { _ ->
        val path = pendingFinishPhoto ?: return@rememberLauncherForActivityResult
        pendingFinishPhoto = null
        if (app.kvetinka.data.ImageStore.exists(finishCtx, path)) finishScope.launch {
            repo.saves.insertNote(app.kvetinka.data.Note(saveId = saveId, kind = app.kvetinka.data.NoteKind.PHOTO, filePath = path))
            android.widget.Toast.makeText(finishCtx, "📸 Photo finish saved to this recipe", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    if (finishing) {
        fun done() {
            finishing = false
            finishScope.launch { repo.saves.setStatus(listOf(saveId), app.kvetinka.data.SaveStatus.TRIED) }
            mode = Mode.RECIPE
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { finishing = false },
            title = { Text("🏁 Well done!") },
            text = { Text("It's marked as Tried. Take a photo finish of the dish? It's kept with this recipe and in Photos.") },
            confirmButton = {
                TextButton(onClick = {
                    done()
                    val (path, uri) = app.kvetinka.data.ImageStore.newPhoto(finishCtx)
                    pendingFinishPhoto = path
                    app.kvetinka.security.AppLock.skipNextLock()
                    finishCamera.launch(uri)
                }) { Text("📸 Photo finish") }
            },
            dismissButton = { TextButton(onClick = { done() }) { Text("Just finish") } },
        )
    }
    androidx.activity.compose.BackHandler(enabled = mode != Mode.RECIPE) { mode = Mode.RECIPE }
    var showSheet by remember { mutableStateOf(false) }
    var showShot by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }
    var editSource by remember { mutableStateOf(false) }
    var organising by remember { mutableStateOf(false) }
    var naming by rememberSaveable { mutableStateOf(askName) }
    var checkingSame by remember { mutableStateOf(false) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val ctx = LocalContext.current
    var units by remember(saveId) { mutableStateOf(app.kvetinka.units.UnitPrefs.forRecipe(ctx, saveId)) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(saveId) { repo.saves.markOpened(saveId) }
    val ctx0 = LocalContext.current
    var recipeTip by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { recipeTip = app.kvetinka.ui.Onboarding.firstTime(ctx0, "recipe_open") }
    // A brand-new recipe read from a page, scan or screenshot: ask for a quick check.
    var reviewTip by rememberSaveable { mutableStateOf(askName) }

    val s = save ?: return
    // A themed Surface gives every Text the right on-background colour. Without it, text
    // fell back to black and was unreadable on the dark window in dark mode.
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
    Box(Modifier.fillMaxSize()) {
    app.kvetinka.ui.VineBorder(Modifier.fillMaxSize(), subtle = true)
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        // Faded orb behind the recipe.
        Image(
            painterResource(R.mipmap.ic_launcher_foreground),
            contentDescription = null,
            // PlumbSnap teal (#0F9488), as faint as it can be while still showing.
            // Modulate keeps the orb's own shading (flowers, ribbons) washed in teal,
            // instead of flattening it into a plain disc.
            alpha = 0.05f,
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                LogoTint, androidx.compose.ui.graphics.BlendMode.Modulate,
            ),
            modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.95f).then(Modifier.aspectRatio(1f)),
        )
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
            if (mode == Mode.COOK) {
                // Cooking: one slim row so the step gets the screen.
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { mode = Mode.RECIPE }) { Text("‹ Recipe") }
                    Text(
                        s.title, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        "${cookIndex.coerceIn(0, maxOf(0, steps.lastIndex)) + 1} / ${steps.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClose) { Text("✕  Close") }
                Spacer(Modifier.weight(1f))
                // Filled and in the accent colour so it's easy to spot.
                androidx.compose.material3.Button(
                    onClick = { showSheet = true },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    elevation = androidx.compose.material3.ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    app.kvetinka.ui.ShareSliceIcon(26.dp)
                    androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
                    Text("Share · 📌 Pin", style = MaterialTheme.typography.titleMedium)
                }
            }
            if (reviewTip) app.kvetinka.ui.TipCard(
                "Please check what Kvetinka read. Press and hold any ingredient or step to fix it, or clear it to remove it."
            ) { reviewTip = false }
            else if (recipeTip) app.kvetinka.ui.TipCard("Tap the name to rename it. Press and hold a line to fix it. 🍰 Share · Pin has Organise and Delete.") { recipeTip = false }
            // Header shrinks while you read: the chip rows fold away once you scroll.
            val collapsed = mode == Mode.RECIPE &&
                (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 40)
            Text(
                s.title,
                // Tap the name to change it.
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { naming = true },
                style = if (collapsed) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = if (collapsed) 1 else 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            androidx.compose.animation.AnimatedVisibility(visible = !collapsed) {
                // Mode and units in one swipeable row to save space.
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(selected = mode == Mode.RECIPE, onClick = { mode = Mode.RECIPE }, label = { Text("Recipe") })
                    if (ingredients.isNotEmpty() && steps.isNotEmpty()) {
                        FilterChip(selected = mode == Mode.CHART, onClick = { mode = Mode.CHART }, label = { Text("Chart") })
                    }
                    if (steps.isNotEmpty()) {
                        FilterChip(selected = mode == Mode.COOK, onClick = { mode = Mode.COOK }, label = { Text("Cook step by step") })
                    }
                    if (s.screenshotPath != null) {
                        FilterChip(selected = false, onClick = { showShot = true }, label = { Text("🖼 Original") })
                    }
                }
            }
            }
            androidx.compose.runtime.CompositionLocalProvider(app.kvetinka.units.LocalUnitSystem provides units) {
            Box(Modifier.weight(1f)) {
                when (mode) {
                    Mode.RECIPE -> androidx.compose.runtime.CompositionLocalProvider(app.kvetinka.translate.LocalTranslation provides translation) { RecipeBody(repo, s, ingredients, steps, listState, factor, { factor = it }, onShowShot = { showShot = true }, units = units, onUnits = { u -> units = u; app.kvetinka.units.UnitPrefs.setForRecipe(ctx, saveId, u) }) }
                    Mode.CHART -> androidx.compose.runtime.CompositionLocalProvider(app.kvetinka.translate.LocalTranslation provides translation) { ChartBody(s, ingredients, steps, factor, { factor = it }, onUnits = { u -> units = u; app.kvetinka.units.UnitPrefs.setForRecipe(ctx, saveId, u) }) { cookIndex = it; mode = Mode.COOK } }
                    Mode.COOK -> androidx.compose.runtime.CompositionLocalProvider(app.kvetinka.translate.LocalTranslation provides translation) { CookBody(repo, s, steps, cookIndex, onIndex = { cookIndex = it }, onFinish = { finishing = true }) }
                }
            }
            }
            RunningTimersBar()
        }
    }
    }
    }
    if (showSheet) ShareRecipeSheet(s, repo, onDelete = { askDelete = true }, onEditSource = { editSource = true }, onOrganise = { organising = true }) { showSheet = false }
    if (askDelete) {
        app.kvetinka.ui.ConfirmDeleteDialog(s.title, onDismiss = { askDelete = false }, onConfirm = {
            askDelete = false
            // Undo is offered back in the Inbox, then the photos and files are removed.
            scope.launch {
                app.kvetinka.ui.PendingDelete.current = listOfNotNull(repo.delete(s.id))
                onClose()
            }
        })
    }
    if (naming) app.kvetinka.ui.NameDialog(s.title) { name ->
        naming = false
        scope.launch {
            if (name != null) repo.rename(s.id, name)
            if (askName) checkingSame = true
        }
    }
    // A brand-new save of a dish you already have: join them into one recipe.
    if (checkingSame) app.kvetinka.ui.SameDishCheck(repo, s.id) { kept ->
        checkingSame = false
        if (kept != s.id) { RecipeActivity.open(ctx, kept); onClose() }
    }
    if (organising) app.kvetinka.ui.OrganizeSheet(repo, listOf(s.id)) { organising = false }
    if (editSource) SourceDialog(s.author, s.sourceName, onDismiss = { editSource = false }) { a, site ->
        editSource = false
        scope.launch { repo.setSource(s.id, a, site) }
    }
    if (showShot && s.screenshotPath != null) {
        val shot = s.screenshotPath
        ScreenshotViewer(shot, onDelete = { scope.launch { repo.deletePhoto(ctx, shot) } }) { showShot = false }
    }
}

@Composable
private fun RecipeBody(repo: Repository, s: SavedItem, ingredients: List<Ingredient>, steps: List<Step>, list: androidx.compose.foundation.lazy.LazyListState, factor: Double, onFactor: (Double) -> Unit, onShowShot: () -> Unit, units: app.kvetinka.units.UnitSystem, onUnits: (app.kvetinka.units.UnitSystem) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Index of the "Method" heading, so a long ingredient list never hides the method.
    val methodIndex = if (ingredients.isNotEmpty()) ingredients.size + 1 else 0
    // Every photo and screenshot that belongs to this recipe (joined saves bring theirs along).
    val photoNotes by remember(s.id) { repo.saves.photosFor(s.id) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val photos = listOfNotNull(s.screenshotPath) + photoNotes.mapNotNull { it.filePath }
    var viewing by remember { mutableStateOf<String?>(null) }
    viewing?.let { p ->
        ScreenshotViewer(p, onDelete = { scope.launch { repo.deletePhoto(context, p) } }) { viewing = null }
    }
    // Press and hold a line to change it. Your change is kept next to the original.
    var changing by remember { mutableStateOf<LineEdit?>(null) }
    changing?.let { e -> ChangeLineDialog(repo, s.id, e) { changing = null } }
    var copying by remember { mutableStateOf(false) }
    if (copying) CopyDialog(repo, s, factor) { newId ->
        copying = false
        if (newId != null) RecipeActivity.open(context, newId)
    }
    var customScale by remember { mutableStateOf(false) }
    var editMode by rememberSaveable { mutableStateOf(false) }
    if (customScale) ScaleDialog(s, factor, onDismiss = { customScale = false }) { onFactor(it); customScale = false }
    Box(Modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize(), state = list, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (ingredients.isEmpty() && steps.isEmpty()) {
            item {
                Text(
                    if (s.screenshotPath != null) "Kvetinka couldn't read a recipe in this one yet. Tap Original to see it full screen."
                    else "Only the link is saved so far. Open the original to read it.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                )
            }
            if (s.screenshotPath != null) item { ShotPreview(s.screenshotPath, onShowShot) }
            item { ScreenshotsRow(repo, s, photoNotes) }
        }
        if (ingredients.isNotEmpty() || steps.isNotEmpty()) {
            item { RecipeControls(s, units, onUnits, factor, onFactor, onCustom = { customScale = true }, editMode = editMode, onEdit = { editMode = !editMode }, onCopy = { copying = true }) }
        }
        if (ingredients.isNotEmpty()) {
            item { SectionTitle("🧂  Ingredients") }
            itemsIndexed(ingredients, key = { _, i -> "i" + i.id }) { _, ing -> IngredientLine(ing, factor, editMode) { changing = LineEdit.OfIngredient(ing) } }
        }
        if (ingredients.isNotEmpty() || steps.isNotEmpty()) {
            item {
                Row {
                    TextButton(onClick = { changing = LineEdit.NewIngredient }) { Text("+ Add ingredient") }
                    if (ingredients.isNotEmpty()) TextButton(onClick = {
                        scope.launch {
                            val shop = app.kvetinka.ui.screens.Shops.current
                            val n = repo.addToBuy(ingredients.map { app.kvetinka.scale.Scaler.scaleLine(it.tweakText ?: it.originalText, factor) }, s.id, shop)
                            android.widget.Toast.makeText(context, "🛒 $n added to your ${shop ?: "shopping"} list", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }) { Text("🛒 Add all to list") }
                }
            }
        }
        if (steps.isNotEmpty()) {
            item { SectionTitle("🍳  Method") }
            itemsIndexed(steps, key = { _, st -> "s" + st.id }) { i, st ->
                Column(
                    Modifier.combinedClickable(onClick = { if (editMode || (st.tweakText == null && app.kvetinka.extract.OcrSanity.looksWrong(st.originalText))) changing = LineEdit.OfStep(st) }, onLongClick = { changing = LineEdit.OfStep(st) }),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val trs = app.kvetinka.translate.LocalTranslation.current
                    val stText = st.tweakText ?: st.originalText
                    Text((if (editMode) "✎ " else "") + "${i + 1}.  ${app.kvetinka.units.stepIn(trs.tr(stText), app.kvetinka.units.LocalUnitSystem.current)}", style = MaterialTheme.typography.bodyLarge)
                    if (trs.isTranslated(stText) && st.tweakText == null) Text(stText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (st.tweakText == null && app.kvetinka.extract.OcrSanity.looksWrong(st.originalText)) LooksWrong()
                    if (st.tweakText != null) {
                        Text("Original: ${st.originalText}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (st.timerSeconds != null) {
                        TimerButtons("${s.title} · step ${i + 1}", st.timerSeconds, large = false) { secs ->
                            scope.launch { repo.saves.setStepTimer(st.id, secs) }
                        }
                    }
                }
            }
        }
        if (ingredients.isNotEmpty() || steps.isNotEmpty()) {
            item {
                Column {
                    TextButton(onClick = { changing = LineEdit.NewStep }) { Text("+ Add step") }
                    Text(if (editMode) "Tap any line to change it, or 🎙 to say it. The original stays underneath." else "Tap ✎ Edit, or press and hold a line, to change it. The original stays underneath.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (photos.isNotEmpty()) {
            item { SectionTitle("📷  Photos") }
            item { PhotoStrip(photos) { viewing = it } }
        }
        if (ingredients.isNotEmpty() || steps.isNotEmpty()) item { ScreenshotsRow(repo, s, photoNotes) }
        item { SectionTitle("🥦  Nutrition") }
        item { NutritionSection(repo, s) }
        item { SectionTitle("📝  My notes") }
        item { app.kvetinka.notes.NoteButton(repo, s.id) }
        item { app.kvetinka.notes.NotesList(repo, s.id) }
        s.sourceUrl?.let { url ->
            item {
                TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }) {
                    Text("Open original source  ↗")
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
    if (steps.isNotEmpty() && ingredients.isNotEmpty() && list.firstVisibleItemIndex < methodIndex) {
        androidx.compose.material3.SmallFloatingActionButton(
            onClick = { scope.launch { list.animateScrollToItem(methodIndex) } },
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
        ) { Text("Method ↓", modifier = Modifier.padding(horizontal = 14.dp)) }
    }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
}

/** Your tweak is shown in the tweak colour, with the original kept visible underneath. */
@Composable
private fun IngredientLine(ing: Ingredient, factor: Double = 1.0, editMode: Boolean = false, onEdit: () -> Unit = {}) {
    val units = app.kvetinka.units.LocalUnitSystem.current
    val tc = LocalTweakColors.current
    if (ing.tweakText == null) {
        val shown = app.kvetinka.units.ingredientIn(app.kvetinka.scale.Scaler.scaleLine(app.kvetinka.translate.LocalTranslation.current.tr(ing.originalText), factor), units)
        val odd = app.kvetinka.extract.OcrSanity.looksWrong(ing.originalText)
        Column(Modifier.fillMaxWidth().combinedClickable(onClick = { if (editMode || odd) onEdit() }, onLongClick = onEdit)) {
            Text((if (editMode) "✎  " else "•  ") + shown, style = MaterialTheme.typography.bodyLarge)
            if (odd) LooksWrong()
            if (shown != ing.originalText) {
                Text("    (${ing.originalText})", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    } else {
        Surface(shape = RoundedCornerShape(10.dp), color = tc.background, border = BorderStroke(1.dp, tc.border),
            modifier = Modifier.combinedClickable(onClick = { if (editMode) onEdit() }, onLongClick = onEdit)) {
            Column(Modifier.padding(10.dp).fillMaxWidth()) {
                Text("MY CHANGE", style = MaterialTheme.typography.labelSmall, color = tc.text)
                Text(app.kvetinka.units.ingredientIn(app.kvetinka.scale.Scaler.scaleLine(app.kvetinka.translate.LocalTranslation.current.tr(ing.tweakText), factor), units), style = MaterialTheme.typography.titleMedium, color = tc.text)
                Text("Original: ${ing.originalText}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** One step at a time, big and centred, with its timer. */
@Composable
private fun CookBody(repo: Repository, s: SavedItem, steps: List<Step>, index: Int, onIndex: (Int) -> Unit, onFinish: () -> Unit) {
    val scope = rememberCoroutineScope()
    val i = index.coerceIn(0, steps.lastIndex)
    val st = steps[i]
    fun go(to: Int) = onIndex(to.coerceIn(0, steps.lastIndex))
    var drag by remember { mutableStateOf(0f) }
    Column(
        Modifier.fillMaxSize()
            // Swipe left or right to move between steps.
            .pointerInput(i) {
                detectHorizontalDragGestures(
                    onDragEnd = { if (drag < -120) go(i + 1) else if (drag > 120) go(i - 1); drag = 0f },
                    onDragCancel = { drag = 0f },
                ) { _, amount -> drag += amount }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The step is the hero, centred in the free space; long steps scroll.
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Eyebrow("Step ${i + 1} of ${steps.size}  ·  ${stageLabel(st.stage)}")
                if (st.title.isNotBlank()) Text(st.title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Text(
                    app.kvetinka.units.stepIn(app.kvetinka.translate.LocalTranslation.current.tr(st.tweakText ?: st.originalText), app.kvetinka.units.LocalUnitSystem.current),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 14.dp),
                )
                Column { app.kvetinka.notes.NotesList(repo, s.id, onlyStep = i) }
            }
        }
        // Small tools row: timer only when the step has a time, plus a compact note button.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            if (st.timerSeconds != null) {
                TimerButtons("${s.title} · step ${i + 1}", st.timerSeconds, large = false) { secs ->
                    scope.launch { repo.saves.setStepTimer(st.id, secs) }
                }
            }
            app.kvetinka.notes.NoteButton(repo, s.id, stepPosition = i, compact = true)
        }
        steps.getOrNull(i + 1)?.let { next ->
            Text(
                "Up next: " + app.kvetinka.translate.LocalTranslation.current.tr(next.tweakText ?: next.originalText),
                textAlign = TextAlign.Center, color = UpNextPink(),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp).navigationBarsPadding(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(onClick = { go(i - 1) }, enabled = i > 0, modifier = Modifier.weight(1f).height(56.dp)) {
                Text("‹  Previous")
            }
            if (i < steps.lastIndex) {
                Button(onClick = { go(i + 1) }, modifier = Modifier.weight(1f).height(56.dp)) { Text("Next  ›") }
            } else {
                Button(onClick = onFinish, modifier = Modifier.weight(1f).height(56.dp)) { Text("🏁 Finish") }
            }
        }
    }
}

private fun stageLabel(stage: CookStage) = when (stage) {
    CookStage.GATHER -> "Gather"
    CookStage.PREP -> "Prep"
    CookStage.DRY_WET -> "Dry / Wet"
    CookStage.COMBINE -> "Combine"
    CookStage.COOK -> "Cook"
    CookStage.FINISH -> "Finish"
}

@Composable
internal fun rememberImage(path: String, maxSide: Int): ImageBitmap? {
    val context = LocalContext.current
    val state = produceState<ImageBitmap?>(null, path) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val f = File(context.filesDir, path)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.path, bounds)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
                val b = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
                    ?: return@runCatching null
                // Older photos may still carry a "rotate me" note; respect it.
                val deg = when (android.media.ExifInterface(f.path).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
                    android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
                (if (deg == 0f) b else android.graphics.Bitmap.createBitmap(b, 0, 0, b.width, b.height, android.graphics.Matrix().apply { postRotate(deg) }, true))
                    .asImageBitmap()
            }.getOrNull()
        }
    }
    return state.value
}

@Composable
private fun ShotPreview(path: String, onClick: () -> Unit) {
    val img = rememberImage(path, 1200) ?: return
    Surface(onClick = onClick, shape = RoundedCornerShape(12.dp)) {
        Image(img, contentDescription = "Saved screenshot", contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun ScreenshotViewer(path: String, action: Pair<String, () -> Unit>? = null, onDelete: (() -> Unit)? = null, onDismiss: () -> Unit) {
    val img = rememberImage(path, 2400)
    var askDelete by remember { mutableStateOf(false) }
    if (askDelete) androidx.compose.material3.AlertDialog(
        onDismissRequest = { askDelete = false },
        title = { Text("Delete this photo?") },
        text = { Text("It's removed from Kvetinka and its recipe. The recipe itself stays. This can't be undone.") },
        confirmButton = { TextButton(onClick = { askDelete = false; onDismiss(); onDelete?.invoke() }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { askDelete = false }) { Text("Keep") } },
    )
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
                if (img != null) {
                    // Fits the whole page on screen; pinch to zoom, drag to move, double-tap to reset.
                    var scale by remember { mutableStateOf(1f) }
                    var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
                    Image(
                        img,
                        contentDescription = "Saved photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    scale = (scale * zoom).coerceIn(1f, 6f)
                                    offset = if (scale == 1f) androidx.compose.ui.geometry.Offset.Zero else offset + pan
                                }
                            }
                            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { scale = 1f; offset = androidx.compose.ui.geometry.Offset.Zero }) }
                            .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
                    )
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) { Text("✕  Close") }
                if (onDelete != null) TextButton(onClick = { askDelete = true }, modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
                    Text("🗑  Delete", color = MaterialTheme.colorScheme.error)
                }
                action?.let { (label, go) ->
                    androidx.compose.material3.Button(
                        onClick = { onDismiss(); go() },
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 56.dp),
                    ) { Text(label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                }
            }
        }
    }
}

/** Edit who published the recipe and where. */
@Composable
private fun SourceDialog(author: String?, site: String?, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var a by remember { mutableStateOf(author.orEmpty()) }
    var w by remember { mutableStateOf(site.orEmpty()) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Who published this?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.OutlinedTextField(a, { a = it }, label = { Text("Recipe by (name or @handle)") }, singleLine = true)
                androidx.compose.material3.OutlinedTextField(w, { w = it }, label = { Text("Website, book or account") }, singleLine = true)
                Text("This stays with the recipe whenever you share it.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(a, w) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** A row of thumbnails; tap one to see it full screen. */
@Composable
private fun PhotoStrip(paths: List<String>, onOpen: (String) -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(paths.size) { i ->
            val img = rememberImage(paths[i], 400)
            Surface(onClick = { onOpen(paths[i]) }, shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(110.dp)) {
                if (img != null) Image(img, contentDescription = "Photo ${i + 1}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
    }
}


/** Shown under a line that was probably read wrong from a photo. Tapping the line opens it to fix. */
@Composable
private fun LooksWrong() {
    Text(
        "⚠ Looks wrong, please check. Tap to fix or 🎙 say it.",
        style = MaterialTheme.typography.bodySmall,
        color = androidx.compose.ui.graphics.Color(0xFFB45309),
    )
}


/**
 * A recipe spread over several screenshots: add them all to one recipe, then read them together
 * (in the order added) into ingredients and steps.
 */
@Composable
private fun ScreenshotsRow(repo: Repository, s: SavedItem, photoNotes: List<app.kvetinka.data.Note>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val shots = listOfNotNull(s.screenshotPath) + photoNotes.filter { it.text == Repository.SCREENSHOT_NOTE }.mapNotNull { it.filePath }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia(12)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val paths = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                uris.mapNotNull { u -> app.kvetinka.data.ImageStore.copyIn(context, u)?.also { app.kvetinka.data.ImageStore.normalizeOrientation(context, it) } }
            }
            if (s.screenshotPath == null && paths.isNotEmpty()) {
                repo.saves.update(s.copy(screenshotPath = paths.first()))
                repo.addScreenshots(s.id, paths.drop(1))
            } else repo.addScreenshots(s.id, paths)
            android.widget.Toast.makeText(context, "📸 ${paths.size} added. Tap Read all to fill in the recipe.", android.widget.Toast.LENGTH_LONG).show()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = {
                app.kvetinka.security.AppLock.skipNextLock()
                pick.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Text("📸 Add screenshots") }
            if (shots.isNotEmpty()) TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    val texts = shots.mapNotNull { p -> app.kvetinka.extract.Ocr.read(context, app.kvetinka.data.ImageStore.uriFor(context, p)) }
                    val (ing, st) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { repo.readScreenshots(s.id, texts, null) }
                    busy = false
                    android.widget.Toast.makeText(context,
                        if (ing + st > 0) "Read ${shots.size} screenshots: $ing ingredients, $st steps" else "Couldn't find a recipe in these screenshots yet",
                        android.widget.Toast.LENGTH_LONG).show()
                }
            }) { Text(if (busy) "Reading…" else "📖 Read all ${shots.size}") }
        }
        Text(
            "Recipe on several screenshots? Add them here in order, then Read all puts them together.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
