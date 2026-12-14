package app.kvetinka.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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

enum class Tab(val label: String) { INBOX("Inbox"), CATEGORIES("Categories"), CALENDAR("Calendar"), SETTINGS("Settings") }

/** Requests from outside the app's screens, such as a tapped reminder notification. */
object AppNav { var openCalendar by mutableStateOf(false) }

@Composable
fun KvetinkaApp(repo: Repository) {
    var tab by rememberSaveable { mutableStateOf(Tab.INBOX) }
    androidx.compose.runtime.LaunchedEffect(AppNav.openCalendar) { if (AppNav.openCalendar) { tab = Tab.CALENDAR; AppNav.openCalendar = false } }
    androidx.compose.runtime.LaunchedEffect(tab) { Selection.clear() }
    androidx.activity.compose.BackHandler(enabled = tab == Tab.SETTINGS) { tab = Tab.INBOX }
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
                    Tab.INBOX -> InboxScreen(repo, onOpenSettings = { tab = Tab.SETTINGS })
                    Tab.CATEGORIES -> CategoriesScreen(repo)
                    Tab.CALENDAR -> app.kvetinka.ui.screens.CalendarScreen(repo)
                    Tab.SETTINGS -> SettingsScreen(onBack = { tab = Tab.INBOX })
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(horizontal = 22.dp))
            BottomTabs(tab) { tab = it }
        }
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

/** Pill-style bottom tabs from the wireframes. Large touch targets for kitchen use. */
@Composable
private fun BottomTabs(selected: Tab, onSelect: (Tab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Settings opens from the ⚙ on the Inbox, so the bar has room for the main three.
        Tab.entries.filter { it != Tab.SETTINGS }.forEach { t ->
            val isSel = t == selected
            Surface(
                onClick = { onSelect(t) },
                shape = RoundedCornerShape(8.dp),
                color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                // Wider slot for longer labels such as "Categories".
                modifier = Modifier.weight(t.label.length + 4f).height(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        t.label,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                        color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
    }
}
