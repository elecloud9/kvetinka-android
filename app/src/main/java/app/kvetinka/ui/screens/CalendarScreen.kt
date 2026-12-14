package app.kvetinka.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kvetinka.data.Reminder
import app.kvetinka.data.Repository
import app.kvetinka.data.SavedItem
import app.kvetinka.reminders.Recurrence
import app.kvetinka.reminders.ReminderScheduler
import app.kvetinka.reminders.Repeat
import app.kvetinka.ui.Eyebrow
import app.kvetinka.ui.KCard
import app.kvetinka.ui.ScreenHeader
import app.kvetinka.ui.recipe.RecipeActivity
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Screens 12–14: a month calendar of reminders and saves, reminder details, and add/edit reminder. */
@Composable
fun CalendarScreen(repo: Repository) {
    // null = month view; a positive id = details; 0 = new reminder; negative = editing -id.
    var page by rememberSaveable { mutableStateOf<Long?>(null) }
    var newForDay by rememberSaveable { mutableLongStateOf(0L) }
    BackHandler(enabled = page != null) { page = if (page!! < 0) -page!! else null }
    when {
        page == null -> MonthView(repo, onOpen = { page = it }, onAdd = { day -> newForDay = day; page = 0 })
        page == 0L -> EditReminder(repo, null, newForDay, onDone = { page = it })
        page!! < 0 -> EditReminder(repo, -page!!, 0L, onDone = { page = it ?: -page!! })
        else -> ReminderDetails(repo, page!!, onBack = { page = null }, onEdit = { page = -page!! })
    }
}

/* ----------------------------- 12 · Month view ----------------------------- */

private fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = millis; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun addDays(dayStart: Long, n: Int): Long =
    Calendar.getInstance().apply { timeInMillis = dayStart; add(Calendar.DAY_OF_MONTH, n) }.timeInMillis

@Composable
private fun MonthView(repo: Repository, onOpen: (Long) -> Unit, onAdd: (Long) -> Unit) {
    val context = LocalContext.current
    val reminders by repo.reminders.all().collectAsStateWithLifecycle(initialValue = emptyList())
    val saves by repo.saves.activeSaves().collectAsStateWithLifecycle(initialValue = emptyList())
    val today = startOfDay(System.currentTimeMillis())
    var selected by rememberSaveable { mutableLongStateOf(today) }
    // First day of the month shown.
    var month by rememberSaveable {
        mutableLongStateOf(Calendar.getInstance().apply { timeInMillis = today; set(Calendar.DAY_OF_MONTH, 1) }.timeInMillis)
    }
    val cal = Calendar.getInstance().apply { timeInMillis = month }
    // Grid starts on the Monday on or before the 1st, six rows.
    val lead = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
    val gridStart = addDays(month, -lead)
    val gridEnd = addDays(gridStart, 42)
    val occurrences = remember(reminders, gridStart) {
        reminders.flatMap { r -> Recurrence.between(r.atMillis, Repeat.of(r.repeatRule), gridStart, gridEnd).map { it to r } }
            .sortedBy { it.first }
    }
    val reminderDays = occurrences.map { startOfDay(it.first) }.toSet()
    val saveDays = remember(saves) { saves.map { startOfDay(it.createdAt) }.toSet() }
    val dayEnd = addDays(selected, 1)
    val dayReminders = occurrences.filter { it.first in selected until dayEnd }
    val daySaves = saves.filter { it.createdAt in selected until dayEnd }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenHeader("Your reminders", "Calendar", "Keep track of what you want to do and when.") }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { month = Calendar.getInstance().apply { timeInMillis = month; add(Calendar.MONTH, -1) }.timeInMillis }) {
                    Text("‹", style = MaterialTheme.typography.headlineSmall)
                }
                Text(
                    SimpleDateFormat("LLLL yyyy", Locale.UK).format(month),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).clickable {
                        selected = today
                        month = Calendar.getInstance().apply { timeInMillis = today; set(Calendar.DAY_OF_MONTH, 1) }.timeInMillis
                    },
                )
                TextButton(onClick = { month = Calendar.getInstance().apply { timeInMillis = month; add(Calendar.MONTH, 1) }.timeInMillis }) {
                    Text("›", style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth()) {
                listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
                    Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        items(6) { row ->
            Row(Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val day = addDays(gridStart, row * 7 + col)
                    val inMonth = Calendar.getInstance().apply { timeInMillis = day }.get(Calendar.MONTH) == cal.get(Calendar.MONTH)
                    DayCell(
                        day = day,
                        inMonth = inMonth,
                        isToday = day == today,
                        isSelected = day == selected,
                        hasReminder = day in reminderDays,
                        hasSave = day in saveDays,
                        modifier = Modifier.weight(1f),
                    ) { selected = day }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Dot(MaterialTheme.colorScheme.error); Text("Reminders", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.width(10.dp))
                Dot(MaterialTheme.colorScheme.primary); Text("Saves", style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            Eyebrow(
                SimpleDateFormat("EEE d MMMM", Locale.UK).format(selected).uppercase() +
                    "  ·  ${dayReminders.size} reminder" + (if (dayReminders.size == 1) "" else "s").uppercase(),
                Modifier.padding(top = 8.dp),
            )
        }
        items(dayReminders, key = { "r${it.second.id}-${it.first}" }) { (at, r) ->
            val linked = saves.firstOrNull { it.id == r.saveId }
            KCard(
                SimpleDateFormat("HH:mm", Locale.UK).format(at) + "   " + r.title,
                listOfNotNull(linked?.let { "Recipe · ${it.title}" }, Repeat.of(r.repeatRule).takeIf { it != Repeat.NONE }?.label)
                    .joinToString(" · ").ifBlank { null },
                onClick = { onOpen(r.id) },
                trailing = { Text("›", style = MaterialTheme.typography.titleLarge) },
            )
        }
        item {
            Button(onClick = { onAdd(selected) }, modifier = Modifier.fillMaxWidth()) { Text("+ Add reminder") }
        }
        if (daySaves.isNotEmpty()) {
            item { Eyebrow("Saved this day · ${daySaves.size}", Modifier.padding(top = 8.dp)) }
            items(daySaves, key = { "s" + it.id }) { save ->
                // When it was saved, and roughly how long the recipe's timed steps take.
                val secs by androidx.compose.runtime.produceState(0, save.id) { value = repo.saves.timerSecondsTotal(save.id) }
                val cook = if (secs >= 60) " · ⏱ about ${if (secs >= 3600) "${secs / 3600} h ${secs % 3600 / 60} min" else "${secs / 60} min"} cooking" else ""
                SaveCard(save, repo, extra = "🕘 Saved " + SimpleDateFormat("HH:mm", Locale.UK).format(save.createdAt) + cook) { RecipeActivity.open(context, save.id) }
            }
        }
    }
}

@Composable
private fun Dot(color: androidx.compose.ui.graphics.Color, size: Int = 6) =
    Box(Modifier.size(size.dp).background(color, CircleShape))

@Composable
private fun DayCell(
    day: Long, inMonth: Boolean, isToday: Boolean, isSelected: Boolean, hasReminder: Boolean, hasSave: Boolean,
    modifier: Modifier, onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val bg = when { isSelected -> cs.primary; else -> androidx.compose.ui.graphics.Color.Transparent }
    Column(
        modifier.aspectRatio(1f).padding(2.dp)
            .background(bg, RoundedCornerShape(10.dp))
            .then(if (isToday && !isSelected) Modifier.border(1.5.dp, cs.primary, RoundedCornerShape(10.dp)) else Modifier)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            Calendar.getInstance().apply { timeInMillis = day }.get(Calendar.DAY_OF_MONTH).toString(),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = when { isSelected -> cs.onPrimary; inMonth -> cs.onSurface; else -> cs.onSurfaceVariant.copy(alpha = 0.5f) },
        )
        Row(Modifier.height(8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            if (hasReminder) Dot(if (isSelected) cs.onPrimary else cs.error)
            if (hasSave) Dot(if (isSelected) cs.onPrimary.copy(alpha = 0.7f) else cs.primary, 5)
        }
    }
}

/* --------------------------- 13 · Reminder details -------------------------- */

@Composable
private fun ReminderDetails(repo: Repository, id: Long, onBack: () -> Unit, onEdit: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val r by repo.reminders.observe(id).collectAsStateWithLifecycle(initialValue = null)
    val rem = r ?: return
    val linked by remember(rem.saveId) { repo.saves.byIds(listOfNotNull(rem.saveId)) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val repeat = Repeat.of(rem.repeatRule)
    val now = System.currentTimeMillis()
    val next = Recurrence.next(rem.atMillis, repeat, now)
    val shown = next ?: rem.atMillis
    val full = SimpleDateFormat("EEEE, d MMMM yyyy · HH:mm", Locale.UK)
    var askDelete by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Eyebrow("Calendar  /  Reminder")
        Text(rem.title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Text(full.format(shown), style = MaterialTheme.typography.bodyLarge)
        KCard(
            if (next != null) "Scheduled" else "Done",
            if (next != null) "An alert is set for the date and time above." else "This one-off reminder has passed.",
        )
        Eyebrow("Linked item", Modifier.padding(top = 6.dp))
        val save = linked.firstOrNull()
        if (save != null) KCard(save.title, subtitleOf(save), onClick = { RecipeActivity.open(context, save.id) },
            trailing = { Text("›", style = MaterialTheme.typography.titleLarge) })
        else Text("None", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Eyebrow("Repeat", Modifier.padding(top = 6.dp))
        Text(Recurrence.describe(rem.atMillis, repeat), style = MaterialTheme.typography.bodyLarge)
        if (repeat != Repeat.NONE && next != null) {
            Recurrence.next(rem.atMillis, repeat, next)?.let {
                Text("Next after this: " + SimpleDateFormat("EEEE, d MMMM · HH:mm", Locale.UK).format(it),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!rem.notes.isNullOrBlank()) {
            Eyebrow("Notes", Modifier.padding(top = 6.dp))
            Text(rem.notes, style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(6.dp))
        if (save != null) Button(onClick = { RecipeActivity.open(context, save.id) }, modifier = Modifier.fillMaxWidth()) {
            Text("Open ${save.title}", maxLines = 1)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) { Text("Edit") }
            OutlinedButton(onClick = { askDelete = true }, modifier = Modifier.weight(1f)) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        }
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back to calendar") }
    }
    if (askDelete) AlertDialog(
        onDismissRequest = { askDelete = false },
        title = { Text("Delete this reminder?") },
        text = { Text(rem.title) },
        confirmButton = {
            TextButton(onClick = {
                askDelete = false
                scope.launch { ReminderScheduler.cancel(context, rem.id); repo.reminders.delete(rem.id); onBack() }
            }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { askDelete = false }) { Text("Keep") } },
    )
}

/* ---------------------------- 14 · Add reminder ----------------------------- */

@Composable
private fun EditReminder(repo: Repository, id: Long?, dayHint: Long, onDone: (Long?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(id == null) }
    var title by rememberSaveable { mutableStateOf("") }
    var at by rememberSaveable {
        // New reminder: the chosen day at 09:00 (or the next hour if that's today and already past).
        val c = Calendar.getInstance().apply {
            timeInMillis = if (dayHint > 0) dayHint else startOfDay(System.currentTimeMillis())
            set(Calendar.HOUR_OF_DAY, 9)
        }
        if (c.timeInMillis < System.currentTimeMillis()) {
            c.timeInMillis = System.currentTimeMillis(); c.add(Calendar.HOUR_OF_DAY, 1); c.set(Calendar.MINUTE, 0)
        }
        mutableLongStateOf(c.timeInMillis)
    }
    var repeat by rememberSaveable { mutableStateOf(Repeat.NONE) }
    var saveId by rememberSaveable { mutableStateOf<Long?>(null) }
    var notes by rememberSaveable { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    val saves by repo.saves.activeSaves().collectAsStateWithLifecycle(initialValue = emptyList())

    if (!loaded) {
        androidx.compose.runtime.LaunchedEffect(id) {
            repo.reminders.get(id!!)?.let { r ->
                title = r.title; at = r.atMillis; repeat = Repeat.of(r.repeatRule); saveId = r.saveId; notes = r.notes.orEmpty()
            }
            loaded = true
        }
        return
    }
    val notify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Eyebrow(if (id == null) "Calendar  /  New reminder" else "Calendar  /  Edit reminder")
        Text(if (id == null) "Add reminder" else "Edit reminder", style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary)
        Text("Set a one-time or repeating reminder.", color = MaterialTheme.colorScheme.onSurfaceVariant)

        OutlinedTextField(title, { title = it }, label = { Text("Reminder name") }, singleLine = true,
            placeholder = { Text("e.g. Check pantry staples") }, modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val c = Calendar.getInstance().apply { timeInMillis = at }
            OutlinedButton(onClick = {
                DatePickerDialog(context, { _, y, m, d ->
                    at = Calendar.getInstance().apply { timeInMillis = at; set(y, m, d) }.timeInMillis
                }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).apply {
                    datePicker.firstDayOfWeek = Calendar.MONDAY
                }.show()
            }, modifier = Modifier.weight(1.4f)) { Text("📅  " + SimpleDateFormat("EEE, d MMM yyyy", Locale.UK).format(at)) }
            OutlinedButton(onClick = {
                TimePickerDialog(context, { _, h, mi ->
                    at = Calendar.getInstance().apply { timeInMillis = at; set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, mi); set(Calendar.SECOND, 0) }.timeInMillis
                }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show()
            }, modifier = Modifier.weight(1f)) { Text("🕘  " + SimpleDateFormat("HH:mm", Locale.UK).format(at)) }
        }

        Eyebrow("Linked item  ·  optional", Modifier.padding(top = 4.dp))
        val linked = saves.firstOrNull { it.id == saveId }
        KCard(
            linked?.title ?: "None selected",
            if (linked != null) "Tap to change" else "Add a recipe or idea",
            onClick = { picking = true },
            trailing = { Text("›", style = MaterialTheme.typography.titleLarge) },
        )

        Eyebrow("Repeat", Modifier.padding(top = 4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Repeat.entries.forEach { rp ->
                FilterChip(selected = repeat == rp, onClick = { repeat = rp },
                    label = { Text(if (rp == Repeat.NONE) "Once" else rp.label, maxLines = 1, softWrap = false) })
            }
        }
        if (repeat != Repeat.NONE) Text(Recurrence.describe(at, repeat), color = MaterialTheme.colorScheme.onSurfaceVariant)

        OutlinedTextField(notes, { notes = it }, label = { Text("Notes · optional") },
            placeholder = { Text("e.g. Check flour, yeast, and parchment.") }, modifier = Modifier.fillMaxWidth(), minLines = 2)

        Button(
            enabled = title.isNotBlank(),
            onClick = {
                if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) notify.launch(Manifest.permission.POST_NOTIFICATIONS)
                scope.launch {
                    val r = Reminder(id = id ?: 0, title = title.trim(), atMillis = at, repeatRule = repeat.name,
                        saveId = saveId, notes = notes.trim().ifBlank { null })
                    val newId = if (id == null) repo.reminders.insert(r) else { repo.reminders.update(r); id }
                    ReminderScheduler.schedule(context, r.copy(id = newId))
                    android.widget.Toast.makeText(context, "Reminder set for " +
                        SimpleDateFormat("EEE d MMM, HH:mm", Locale.UK).format(Recurrence.next(at, repeat, System.currentTimeMillis()) ?: at),
                        android.widget.Toast.LENGTH_SHORT).show()
                    onDone(newId)
                }
            },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        ) { Text("Save reminder") }
        TextButton(onClick = { onDone(id) }, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
    }

    if (picking) LinkPicker(saves, onPick = { saveId = it; picking = false; if (title.isBlank() && it != null) title = "Make " + saves.first { s -> s.id == it }.title }, onDismiss = { picking = false })
}

@Composable
private fun LinkPicker(saves: List<SavedItem>, onPick: (Long?) -> Unit, onDismiss: () -> Unit) {
    var q by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Link a recipe") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(q, { q = it }, singleLine = true, placeholder = { Text("Search your saves") }, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { KCard("None", onClick = { onPick(null) }) }
                    items(saves.filter { q.isBlank() || it.title.contains(q.trim(), ignoreCase = true) }.take(60), key = { it.id }) { s ->
                        KCard(s.title, tagOf(s.kind), onClick = { onPick(s.id) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
