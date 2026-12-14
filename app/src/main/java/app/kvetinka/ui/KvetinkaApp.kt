package app.kvetinka.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kvetinka.data.Repository
import app.kvetinka.ui.screens.CategoriesScreen
import app.kvetinka.ui.screens.InboxScreen
import app.kvetinka.ui.screens.PlaceholderScreen
import app.kvetinka.ui.screens.SettingsScreen

enum class Tab(val label: String) { INBOX("📥 Inbox"), CATEGORIES("📚 Categories"), CALENDAR("Calendar"), SETTINGS("Settings") }

/** Requests from outside the app's screens, such as a tapped reminder notification. */
object AppNav { var openCalendar by mutableStateOf(false) }

@Composable
fun KvetinkaApp(repo: Repository) {
    var tab by rememberSaveable { mutableStateOf(Tab.INBOX) }
    // Tapping a bottom tab you're already on takes you back to its start (clears filters, closes sub-screens).
    var inboxReset by rememberSaveable { mutableStateOf(0) }
    var categoriesReset by rememberSaveable { mutableStateOf(0) }
    var scanning by rememberSaveable { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(AppNav.openCalendar) { if (AppNav.openCalendar) { tab = Tab.CALENDAR; AppNav.openCalendar = false } }
    androidx.compose.runtime.LaunchedEffect(tab) { Selection.clear() }
    androidx.activity.compose.BackHandler(enabled = tab == Tab.SETTINGS || tab == Tab.CALENDAR) { tab = Tab.INBOX }
    // First run: a short tour of where to tap.
    val appCtx = androidx.compose.ui.platform.LocalContext.current
    var touring by rememberSaveable { mutableStateOf(!Onboarding.seen(appCtx)) }
    if (touring) {
        val ctx = androidx.compose.ui.platform.LocalContext.current
        OnboardingTour { Onboarding.markSeen(ctx); touring = false }
    }
    val snackbar = androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() }
    UndoDeleteSnackbar(repo, snackbar)
    // Automatic update check (at most twice a day); "Update" jumps to Settings.
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (app.kvetinka.update.Updater.dueForAutoCheck(context)) {
            val c = app.kvetinka.update.Updater.check(context)
            if (c is app.kvetinka.update.Updater.Check.Available) {
                app.kvetinka.update.UpdateState.available = c.release
                val r = snackbar.showSnackbar("Kvetinka ${c.release.versionName} is available", actionLabel = "Update")
                if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) tab = Tab.SETTINGS
            }
        }
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
      Box(Modifier.fillMaxSize()) {
        VineBorder(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 22.dp)) {
                when (tab) {
                    Tab.INBOX -> InboxScreen(repo, onOpenSettings = { tab = Tab.SETTINGS }, onOpenCalendar = { tab = Tab.CALENDAR }, resetKey = inboxReset)
                    Tab.CATEGORIES -> CategoriesScreen(repo, onOpenSettings = { tab = Tab.SETTINGS }, resetKey = categoriesReset)
                    Tab.CALENDAR -> app.kvetinka.ui.screens.CalendarScreen(repo)
                    Tab.SETTINGS -> SettingsScreen(onBack = { tab = Tab.INBOX })
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(horizontal = 22.dp))
            BottomTabs(tab, onCamera = { scanning = true }) {
                if (it == Tab.INBOX) inboxReset++
                if (it == Tab.CATEGORIES && tab == Tab.CATEGORIES) categoriesReset++
                tab = it
            }
        }
        if (scanning) app.kvetinka.ui.screens.ScanSheet(repo) { scanning = false }
        // Press-and-hold selection: organise several saves at once.
        var organising by androidx.compose.runtime.remember { mutableStateOf<List<Long>?>(null) }
        SelectionBar(
            onOrganise = { organising = Selection.ids.toList() },
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 70.dp),
        )
        androidx.compose.runtime.LaunchedEffect(Selection.requestSheet) {
            if (Selection.requestSheet) { organising = Selection.ids.toList(); Selection.requestSheet = false }
        }
        organising?.let { OrganizeSheet(repo, it) { organising = null } }
        androidx.activity.compose.BackHandler(enabled = Selection.active) { Selection.clear() }
        androidx.compose.material3.SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 72.dp),
        )
      }
    }
}

/**
 * Bottom bar: Inbox, a big camera button in the middle (scan a recipe or snap food), Categories.
 * Calendar and Settings open from the Inbox chip row.
 */
@Composable
private fun BottomTabs(selected: Tab, onCamera: () -> Unit, onSelect: (Tab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarTab(Tab.INBOX, selected == Tab.INBOX || selected == Tab.CALENDAR || selected == Tab.SETTINGS, Modifier.weight(1f)) { onSelect(Tab.INBOX) }
        Surface(
            onClick = onCamera,
            shape = androidx.compose.foundation.shape.CircleShape,
            color = MaterialTheme.colorScheme.error,
            shadowElevation = 6.dp,
            modifier = Modifier.size(60.dp),
        ) {
            Box(contentAlignment = Alignment.Center) { Text("📷", style = MaterialTheme.typography.headlineSmall) }
        }
        BarTab(Tab.CATEGORIES, selected == Tab.CATEGORIES, Modifier.weight(1f)) { onSelect(Tab.CATEGORIES) }
    }
}

@Composable
private fun BarTab(t: Tab, isSel: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
        shadowElevation = if (isSel) 4.dp else 0.dp,
        modifier = modifier.height(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                t.label,
                maxLines = 1,
                style = MaterialTheme.typography.labelLarge,
                color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}
