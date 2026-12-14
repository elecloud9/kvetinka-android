package app.kvetinka.sourdough

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.kvetinka.data.Reminder
import app.kvetinka.data.Repository
import app.kvetinka.reminders.ReminderScheduler
import app.kvetinka.timers.KitchenTimers
import app.kvetinka.ui.Eyebrow
import app.kvetinka.ui.KChip
import app.kvetinka.ui.recipe.RunningTimersBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun clock(millis: Long): String = SimpleDateFormat("EEE HH:mm", Locale.getDefault()).format(Date(millis))

private fun dur(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${minutes % 60} min"
}

/** 🫙 Sourdough: look after the starter, and bake with a timer for every stage. */
@Composable
fun SourdoughScreen(repo: Repository, onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { SourdoughStore(context) }
    var tab by rememberSaveable { mutableIntStateOf(if (store.bake != null) 1 else 0) }
    // Bumped after every change so the screen re-reads the store.
    var version by remember { mutableIntStateOf(0) }
    val bump: () -> Unit = { version++ }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Categories") }
        }
        Eyebrow("🫙 Sourdough")
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KChip("🫙 Starter", tab == 0, { tab = 0 })
            KChip("🍞 Bake", tab == 1, { tab = 1 })
        }
        RunningTimersBar()
        if (tab == 0) StarterTab(repo, store, version, bump) else BakeTab(repo, store, version, bump)
    }
}

// ---------------------------------------------------------------- Starter

@Composable
private fun StarterTab(repo: Repository, store: SourdoughStore, version: Int, bump: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val feeds = remember(version) { store.feeds() }
    val last = feeds.firstOrNull()
    var starter by rememberSaveable { mutableStateOf((last?.starter ?: 50).toString()) }
    var flour by rememberSaveable { mutableStateOf((last?.flour ?: 50).toString()) }
    var water by rememberSaveable { mutableStateOf((last?.water ?: 50).toString()) }
    val peak = remember(version) { store.peakHours }
    var reminder by remember { mutableStateOf<Reminder?>(null) }
    LaunchedEffect(version) {
        reminder = store.feedReminderId.takeIf { it != 0L }?.let { repo.reminders.get(it) }
    }

    fun setReminder(rule: String?) {
        scope.launch {
            store.feedReminderId.takeIf { it != 0L }?.let { old ->
                ReminderScheduler.cancel(context, old); repo.reminders.delete(old)
            }
            store.feedReminderId = 0L
            if (rule == null) { bump(); return@launch }
            val now = Calendar.getInstance()
            TimePickerDialog(context, { _, h, m ->
                val at = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 1)
                }.timeInMillis
                scope.launch {
                    val r = Reminder(title = "🫙 Feed your sourdough starter", atMillis = at, repeatRule = rule)
                    val id = repo.reminders.insert(r)
                    ReminderScheduler.schedule(context, r.copy(id = id))
                    store.feedReminderId = id
                    bump()
                }
            }, now.get(Calendar.HOUR_OF_DAY).coerceAtLeast(8), 0, true).show()
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Card {
                if (last == null) {
                    Text("No feeds logged yet.", style = MaterialTheme.typography.bodyLarge)
                } else {
                    Text("Last fed ${clock(last.atMillis)}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${BakePlan.ratio(last.starter, last.flour, last.water)} · ${last.starter} g starter, ${last.flour} g flour, ${last.water} g water · ${BakePlan.hydration(last.flour, last.water)}% hydration",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val peakAt = last.atMillis + peak * 3_600_000L
                    Text(
                        if (peakAt > System.currentTimeMillis()) "Should peak around ${clock(peakAt)}" else "Peaked around ${clock(peakAt)}",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        item {
            Card {
                Text("Feed", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Grams("Starter", starter, { starter = it }, Modifier.weight(1f))
                    Grams("Flour", flour, { flour = it }, Modifier.weight(1f))
                    Grams("Water", water, { water = it }, Modifier.weight(1f))
                }
                val s = starter.toIntOrNull() ?: 0; val f = flour.toIntOrNull() ?: 0; val w = water.toIntOrNull() ?: 0
                Text("Ratio ${BakePlan.ratio(s, f, w)} · ${BakePlan.hydration(f, w)}% hydration", style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Peaks after about $peak h", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { store.peakHours = peak - 1; bump() }) { Text("−") }
                    TextButton(onClick = { store.peakHours = peak + 1; bump() }) { Text("+") }
                }
                Button(onClick = {
                    store.addFeed(Feed(System.currentTimeMillis(), s, f, w))
                    KitchenTimers.start(context, "🫙 Starter should be at its peak", peak * 3600)
                    bump()
                }, enabled = s > 0 && f > 0, modifier = Modifier.fillMaxWidth()) { Text("🫙 Fed it now") }
                Text(
                    "Starts a $peak h timer that rings when it should be at its peak.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            Card {
                Text("Feed-me reminder", style = MaterialTheme.typography.titleMedium)
                val r = reminder
                Text(
                    if (r == null) "Off" else "${when (r.repeatRule) { "WEEKLY" -> "Every week"; "MONTHLY" -> "Every month"; else -> "Every day" }} at ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(r.atMillis))}. It's in your calendar too.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KChip("Off", r == null, { setReminder(null) })
                    KChip("D · daily", r?.repeatRule == "DAILY", { setReminder("DAILY") })
                    KChip("W · weekly", r?.repeatRule == "WEEKLY", { setReminder("WEEKLY") })
                    KChip("M · monthly", r?.repeatRule == "MONTHLY", { setReminder("MONTHLY") })
                }
                Text("Daily if it lives on the counter, weekly in the fridge, monthly if it's resting.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (feeds.isNotEmpty()) {
            item { Eyebrow("Feeding log") }
            items(feeds.take(14), key = { it.atMillis }) { f ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(clock(f.atMillis), style = MaterialTheme.typography.bodyLarge)
                        Text("${BakePlan.ratio(f.starter, f.flour, f.water)} · ${f.starter}/${f.flour}/${f.water} g",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { store.deleteFeed(f.atMillis); bump() }) { Text("🗑") }
                }
            }
        }
    }
}

@Composable
private fun Grams(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(
        value = value, onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(4)) },
        label = { Text("$label g") }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

// ---------------------------------------------------------------- Bake

@Composable
private fun BakeTab(repo: Repository, store: SourdoughStore, version: Int, bump: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stages = remember(version) { store.stages() }
    val bake = remember(version) { store.bake }
    var outAt by rememberSaveable { mutableLongStateOf(0L) }
    var editing by remember { mutableStateOf<Stage?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }

    editing?.let { s -> EditStageDialog(s, onDismiss = { editing = null }) { store.saveStage(it); editing = null; bump() } }

    val times: List<Long>? = when {
        bake != null -> BakePlan.forward(stages, bake.startedAt)
        outAt > 0 -> BakePlan.startTimes(stages, outAt)
        else -> null
    }

    fun pickOutTime() {
        val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 10); set(Calendar.MINUTE, 0) }
        DatePickerDialog(context, { _, y, mo, d ->
            TimePickerDialog(context, { _, h, mi ->
                outAt = Calendar.getInstance().apply { set(y, mo, d, h, mi, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
            }, 10, 0, true).show()
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
    }

    fun startStageTimer(s: Stage, minutes: Int) =
        KitchenTimers.start(context, "🍞 ${s.title}", minutes * 60)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (bake == null) {
            item {
                Card {
                    Text("About ${dur(BakePlan.minutesUntilOut(stages))} from feeding the levain to bread out of the oven.",
                        style = MaterialTheme.typography.bodyLarge)
                    Button(onClick = {
                        val t = System.currentTimeMillis()
                        store.bake = Bake(0, t, 0, t); outAt = 0; bump()
                    }, modifier = Modifier.fillMaxWidth()) { Text("🍞 Start a bake now") }
                    OutlinedButton(onClick = { pickOutTime() }, modifier = Modifier.fillMaxWidth()) {
                        Text("🕰 Plan from when you want bread")
                    }
                    if (outAt > 0 && times != null) {
                        Text("Bread out ${clock(outAt)}. Feed the levain ${clock(times[0])}.",
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary)
                        OutlinedButton(onClick = {
                            scope.launch {
                                val r = Reminder(title = "🍞 Feed the levain for your bake", atMillis = times[0])
                                val id = repo.reminders.insert(r)
                                ReminderScheduler.schedule(context, r.copy(id = id))
                                android.widget.Toast.makeText(context, "Reminder set for ${clock(times[0])}", android.widget.Toast.LENGTH_LONG).show()
                            }
                        }, enabled = times[0] > System.currentTimeMillis(), modifier = Modifier.fillMaxWidth()) {
                            Text("🔔 Remind me to feed the levain")
                        }
                    }
                }
            }
        } else {
            val s = stages.getOrNull(bake.stageIndex)
            if (s != null) item {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("STEP ${bake.stageIndex + 1} OF ${stages.size}", style = MaterialTheme.typography.labelSmall)
                        Text(s.title, style = MaterialTheme.typography.headlineSmall)
                        Text(s.hint, style = MaterialTheme.typography.bodyLarge)
                        val elapsed = ((now - bake.stageStartedAt) / 60_000).toInt()
                        if (s.kind == StageKind.FOLDS) {
                            Text("Fold ${(bake.foldsDone + 1).coerceAtMost(s.sets)} of ${s.sets} · every ${s.interval} min",
                                style = MaterialTheme.typography.titleMedium)
                            Button(onClick = {
                                val done = bake.foldsDone + 1
                                if (done >= s.sets) {
                                    store.bake = bake.copy(stageIndex = bake.stageIndex + 1, stageStartedAt = System.currentTimeMillis(), foldsDone = 0)
                                    stages.getOrNull(bake.stageIndex + 1)?.let { n -> startStageTimer(n, n.length) }
                                } else {
                                    store.bake = bake.copy(foldsDone = done)
                                    KitchenTimers.start(context, "🍞 Fold ${done + 1} of ${s.sets}", s.interval * 60)
                                }
                                bump()
                            }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (bake.foldsDone + 1 >= s.sets) "✓ Last fold done, start bulk" else "✓ Fold done, next in ${s.interval} min")
                            }
                        } else {
                            Text("${dur(elapsed)} in, of about ${dur(s.length)}", style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { startStageTimer(s, (s.length - elapsed).coerceAtLeast(1)) }, modifier = Modifier.weight(1f)) {
                                    Text("⏱ Timer")
                                }
                                Button(onClick = {
                                    val next = bake.stageIndex + 1
                                    if (next >= stages.size) store.bake = null
                                    else {
                                        store.bake = bake.copy(stageIndex = next, stageStartedAt = System.currentTimeMillis(), foldsDone = 0)
                                        val n = stages[next]
                                        if (n.kind == StageKind.TIMER && !n.parallel) startStageTimer(n, n.length)
                                    }
                                    bump()
                                }, modifier = Modifier.weight(1f)) { Text(if (bake.stageIndex + 1 >= stages.size) "✓ Finish" else "✓ Done, next") }
                            }
                        }
                        TextButton(onClick = { store.bake = null; bump() }) { Text("End this bake", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("Stages · tap to change", Modifier.weight(1f))
                TextButton(onClick = { store.resetStages(); bump() }) { Text("Reset") }
            }
        }
        itemsIndexed(stages, key = { _, s -> s.key }) { i, s ->
            val current = bake?.stageIndex == i
            val done = bake != null && i < bake.stageIndex
            Row(
                Modifier.fillMaxWidth().clickable { editing = s }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (done) "✓" else if (current) "▶" else "${i + 1}", Modifier.width(28.dp),
                    color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.weight(1f)) {
                    Text(s.title, style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                    Text(
                        (if (s.kind == StageKind.FOLDS) "${s.sets} sets, every ${s.interval} min" else dur(s.length)) +
                            (if (s.parallel) " · during the proof" else ""),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                times?.getOrNull(i)?.let {
                    Spacer(Modifier.width(8.dp))
                    Text(clock(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun EditStageDialog(s: Stage, onDismiss: () -> Unit, onSave: (Stage) -> Unit) {
    var minutes by remember { mutableStateOf(s.minutes.toString()) }
    var sets by remember { mutableStateOf(s.sets.toString()) }
    var interval by remember { mutableStateOf(s.interval.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (s.kind == StageKind.FOLDS) {
                    Grams2("Number of folds", sets) { sets = it }
                    Grams2("Minutes between folds", interval) { interval = it }
                } else {
                    Grams2("Minutes", minutes) { minutes = it }
                }
                Text("Kvetinka remembers this for your next bake.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(s.copy(
                    minutes = minutes.toIntOrNull()?.coerceIn(1, 2880) ?: s.minutes,
                    sets = sets.toIntOrNull()?.coerceIn(1, 12) ?: s.sets,
                    interval = interval.toIntOrNull()?.coerceIn(5, 180) ?: s.interval,
                ))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Grams2(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(4)) },
        label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}
