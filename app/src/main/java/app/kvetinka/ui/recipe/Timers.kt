package app.kvetinka.ui.recipe

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.kvetinka.timers.KitchenTimer
import app.kvetinka.timers.KitchenTimers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Asks once for notification permission (Android 13+), so timers can ring. Returns a "start" wrapper. */
@Composable
fun rememberTimerStarter(): (label: String, seconds: Int) -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var soundWarning by remember { mutableStateOf<String?>(null) }
    soundWarning?.let { msg ->
        AlertDialog(
            onDismissRequest = { soundWarning = null },
            title = { Text("🔔 Turn the sound up") },
            text = { Text(msg) },
            confirmButton = {
                TextButton(onClick = {
                    soundWarning = null
                    runCatching {
                        context.startActivity(android.content.Intent(android.provider.Settings.Panel.ACTION_VOLUME))
                    }
                }) { Text("Volume") }
            },
            dismissButton = { TextButton(onClick = { soundWarning = null }) { Text("OK") } },
        )
    }
    return remember(context) {
        { label, seconds ->
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            KitchenTimers.start(context, label, seconds)
            soundWarning = SoundCheck.warning(context)
        }
    }
}

/** Checks that a timer will actually be heard. Asks once per app session at most. */
object SoundCheck {
    private var shown = false

    fun warning(context: android.content.Context): String? {
        if (shown) return null
        val am = context.getSystemService(android.media.AudioManager::class.java)
        val alarm = am.getStreamVolume(android.media.AudioManager.STREAM_ALARM)
        val nm = context.getSystemService(android.app.NotificationManager::class.java)
        val dnd = nm.currentInterruptionFilter > android.app.NotificationManager.INTERRUPTION_FILTER_ALL
        val msg = when {
            alarm == 0 -> "Your alarm volume is off, so this timer won't ring. Timers use the alarm volume, so turn it up."
            dnd -> "Do not disturb is on, so the timer may stay quiet. Turn it off, or allow alarms in Do not disturb."
            am.ringerMode != android.media.AudioManager.RINGER_MODE_NORMAL ->
                "Your phone is on silent or vibrate. Timers still ring using the alarm volume, but check that it's up."
            else -> null
        }
        if (msg != null) shown = true
        return msg
    }
}

/**
 * One tap starts the step's time; "Set" picks your own. A time you set is remembered for the
 * step, so recipes you cook often are always one tap.
 */
@Composable
fun TimerButtons(label: String, presetSeconds: Int?, large: Boolean, onRemember: (Int) -> Unit) {
    val start = rememberTimerStarter()
    var picking by remember { mutableStateOf(false) }
    val h = if (large) 60.dp else 44.dp
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (presetSeconds != null) {
            Button(onClick = { start(label, presetSeconds) }, modifier = Modifier.height(h), shape = RoundedCornerShape(12.dp)) {
                Text("⏱  Start ${minutesLabel(presetSeconds)}", style = if (large) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
            }
        }
        OutlinedButton(onClick = { picking = true }, modifier = Modifier.height(h), shape = RoundedCornerShape(12.dp)) {
            Text(if (presetSeconds == null) "⏱  Timer" else "Set…")
        }
    }
    if (picking) {
        TimerPicker(
            initialMinutes = ((presetSeconds ?: 300) / 60).coerceAtLeast(1),
            onDismiss = { picking = false },
            onStart = { minutes ->
                picking = false
                start(label, minutes * 60)
                onRemember(minutes * 60)
            },
        )
    }
}

@Composable
private fun TimerPicker(initialMinutes: Int, onDismiss: () -> Unit, onStart: (Int) -> Unit) {
    var minutes by remember { mutableIntStateOf(initialMinutes) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set a timer") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text("$minutes min", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 12.dp)) {
                    listOf(-5, -1, 1, 5).forEach { d ->
                        OutlinedButton(onClick = { minutes = (minutes + d).coerceIn(1, 600) }) {
                            Text(if (d > 0) "+$d" else "$d")
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onStart(minutes) }) { Text("Start") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** All running timers, side by side. Short ones are egg timers, long ones a digital clock. Tap one to stop it. */
/**
 * Running timers, one at a time with ‹ › arrows (or swipe) and a "2 / 3" count when there are
 * several. Tap a timer to stop it.
 */
@Composable
fun RunningTimersBar(modifier: Modifier = Modifier) {
    val timers = KitchenTimers.running.toList()
    if (timers.isEmpty()) return
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(250) } }
    val pager = androidx.compose.foundation.pager.rememberPagerState { KitchenTimers.running.size }
    Row(modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (timers.size > 1) {
            TextButton(
                onClick = { scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) } },
                enabled = pager.currentPage > 0,
            ) { Text("‹", fontSize = 26.sp) }
        }
        androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.weight(1f), pageSpacing = 8.dp) { page ->
            val t = timers.getOrNull(page) ?: return@HorizontalPager
            // Compact: just the egg in its ring (red for long timers, with the time under it).
            Row(
                Modifier.fillMaxWidth().clickable { KitchenTimers.cancel(context, t) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompactTimerFace(t, now)
                if (timers.size > 1) {
                    Text(
                        "  ${page + 1}/${timers.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (timers.size > 1) {
            TextButton(
                onClick = { scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(timers.lastIndex)) } },
                enabled = pager.currentPage < timers.lastIndex,
            ) { Text("›", fontSize = 26.sp) }
        }
    }
}

/** Egg in a progress ring; long timers get a red ring and the time underneath. Tap to stop. */
@Composable
private fun CompactTimerFace(t: KitchenTimer, now: Long) {
    val left = t.remainingSeconds(now)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(44.dp)) {
            CircularProgressIndicator(
                progress = { left / t.totalSeconds.toFloat() },
                modifier = Modifier.size(44.dp),
                strokeWidth = 4.dp,
                color = if (t.isShort) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Text("🥚", fontSize = 18.sp)
        }
        Text(
            KitchenTimers.format(left),
            style = MaterialTheme.typography.labelLarge,
            fontFamily = if (t.isShort) null else FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = if (t.isShort) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.secondary,
        )
    }
}

@Composable
private fun TimerFace(t: KitchenTimer, now: Long) {
    val left = t.remainingSeconds(now)
    if (t.isShort) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(64.dp)) {
            CircularProgressIndicator(
                progress = { left / t.totalSeconds.toFloat() },
                modifier = Modifier.size(64.dp),
                strokeWidth = 6.dp,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text("🥚", fontSize = 26.sp)
        }
        Text(KitchenTimers.format(left), style = MaterialTheme.typography.titleMedium)
    } else {
        Text(
            KitchenTimers.format(left),
            fontSize = 40.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

fun minutesLabel(seconds: Int): String = when {
    seconds < 60 -> "$seconds s"
    seconds % 3600 == 0 -> "${seconds / 3600} h"
    seconds >= 3600 -> "${seconds / 3600} h ${seconds % 3600 / 60} min"
    else -> "${seconds / 60} min"
}
