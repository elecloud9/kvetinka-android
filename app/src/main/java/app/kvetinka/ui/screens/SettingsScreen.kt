package app.kvetinka.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.kvetinka.BuildConfig
import app.kvetinka.R
import app.kvetinka.ui.Eyebrow
import app.kvetinka.ui.KCard
import app.kvetinka.ui.ScreenHeader
import app.kvetinka.ui.theme.ThemeMode
import app.kvetinka.ui.theme.ThemePrefs

@Composable
fun SettingsScreen(onBack: () -> Unit = {}) {
    val context = LocalContext.current
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { androidx.compose.material3.TextButton(onClick = onBack) { androidx.compose.material3.Text("‹ Inbox") } }
        item { ScreenHeader("Settings", "Settings") }

        item { Eyebrow("Appearance") }
        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThemeMode.entries.forEach { m ->
                    FilterChip(
                        selected = ThemePrefs.mode == m,
                        onClick = { ThemePrefs.set(context, m) },
                        label = { Text(m.label, maxLines = 1, softWrap = false) },
                    )
                }
            }
        }
        item {
            Text(
                "\"Phone setting\" follows your phone's dark mode. Light or Dark keeps Kvetinka that way.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item { Eyebrow("Units", Modifier.padding(top = 8.dp)) }
        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                app.kvetinka.units.UnitSystem.entries.forEach { u ->
                    FilterChip(
                        selected = app.kvetinka.units.UnitPrefs.default == u,
                        onClick = { app.kvetinka.units.UnitPrefs.setDefault(context, u) },
                        label = { Text(u.label, maxLines = 1, softWrap = false) },
                    )
                }
            }
        }
        item {
            Text(
                "Metric shows grams and ml (cups of flour, sugar and so on become grams). Imperial shows cups and ounces. You can still switch on each recipe.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item { Eyebrow("Sharing", Modifier.padding(top = 8.dp)) }
        item {
            var name by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(app.kvetinka.data.ProfilePrefs.name) }
            androidx.compose.material3.OutlinedTextField(
                value = name,
                onValueChange = { name = it; app.kvetinka.data.ProfilePrefs.set(context, it) },
                label = { Text("Your name for shares") },
                supportingText = { Text("Shown as \"Shared by …\". The original author always stays on the recipe.") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        item { Eyebrow("Timers", Modifier.padding(top = 8.dp)) }
        item {
            val tb = app.kvetinka.timers.TimerBubble
            app.kvetinka.ui.KCard(
                "Floating timer bubble",
                "A small clock over other apps while a timer runs. Tap it to come back, drag to move it." +
                    if (tb.enabled && !tb.permitted(context)) " Allow \"Display over other apps\" to see it." else "",
                trailing = {
                    androidx.compose.material3.Switch(
                        checked = tb.enabled,
                        onCheckedChange = { on ->
                            tb.setEnabled(context, on)
                            if (on && !tb.permitted(context)) tb.askPermission(context)
                        },
                    )
                },
            )
        }
        item {
            Text(
                "Running timers also count down in your notifications, so you can see them without the bubble.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item { Eyebrow("🌻 Kitchen helper", Modifier.padding(top = 8.dp)) }
        item { app.kvetinka.assistant.HelperSettings() }

        item { Eyebrow("🍰 Share Kvetinka with a friend", Modifier.padding(top = 8.dp)) }
        item {
            Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                KCard("🔗  Send a download link", "A message with the link and three install steps, for WhatsApp, email or texts.", onClick = { app.kvetinka.sharing.ShareApp.shareLink(context) })
                KCard("📲  Send the app itself", "Sends your copy straight to their phone, by Quick Share or WhatsApp.", onClick = {
                    runCatching { app.kvetinka.sharing.ShareApp.shareFile(context) }
                        .onFailure { android.widget.Toast.makeText(context, "Couldn't prepare the app file. Send the link instead.", android.widget.Toast.LENGTH_LONG).show() }
                })
            }
        }

        item { Eyebrow("☁️ Backup", Modifier.padding(top = 8.dp)) }
        item { app.kvetinka.backup.BackupSettings() }

        item { Eyebrow("Security", Modifier.padding(top = 8.dp)) }
        item { app.kvetinka.security.AppLockSetting() }

        item { Eyebrow("Updates", Modifier.padding(top = 8.dp)) }
        item { app.kvetinka.update.UpdateCard() }

        item { Eyebrow("Help", Modifier.padding(top = 8.dp)) }
        item {
            var tour by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            app.kvetinka.ui.KCard("Show the tour again", "Where to tap to save, organise, cook and set timers.", onClick = {
                app.kvetinka.ui.Onboarding.resetTips(context); tour = true
            })
            if (tour) app.kvetinka.ui.OnboardingTour { app.kvetinka.ui.Onboarding.markSeen(context); tour = false }
        }

        item { Eyebrow("Coming soon", Modifier.padding(top = 8.dp)) }
        item { KCard("Language", "Slovak and Czech menus for the whole app") }

        item { Eyebrow("Privacy and licence", Modifier.padding(top = 8.dp)) }
        item { app.kvetinka.ui.PrivacyNotice() }

        item { Eyebrow("About", Modifier.padding(top = 8.dp)) }
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(R.mipmap.ic_launcher_foreground),
                    contentDescription = "Kvetinka orb",
                    modifier = Modifier.size(160.dp),
                )
                Text("The story behind the orb", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Slovak and Scottish ribbons frame a bouquet of sunflowers and wildflowers.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Version ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    "Questions, ideas or a problem? Email the maker:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
                androidx.compose.material3.TextButton(onClick = { emailMaker(context) }) { Text(MAKER_EMAIL) }
            }
        }
    }
}

private const val MAKER_EMAIL = "elecloud09@gmail.com"

/** Opens the phone's own email app with the address filled in. Nothing is sent until the person sends it. */
private fun emailMaker(context: Context) {
    val email = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$MAKER_EMAIL?subject=Kvetinka%20${BuildConfig.VERSION_NAME}"))
    try {
        context.startActivity(email)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No email app found. Write to $MAKER_EMAIL", Toast.LENGTH_LONG).show()
    }
}
