// Copyright (c) 2026 elecloud9. Licensed under the PolyForm Noncommercial License 1.0.0 - see LICENSE.
package app.kvetinka.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Plain-words privacy notice and licence. Keep in step with PRIVACY.md and LICENSE in the repository. */
object PrivacyText {
    val sections: List<Pair<String, String>> = listOf(
        "On your phone only" to
            "Recipes, tweaks, notes, voice memos, photos, timers, sourdough logs and settings are kept on this phone. " +
            "Kvetinka has no account, no server of its own, no adverts and no analytics or tracking of its own. Nobody, including the author, can see your recipes.",
        "Backups" to
            "Backups go only where you choose: your own Google Drive, OneDrive or the phone. Your Gemini key is never in a backup. " +
            "Android's own Google backup may also copy recipes and settings to your Google account if you have it switched on in Android settings.",
        "Saving from websites" to
            "When you save a link, Kvetinka downloads that page directly from the website to read the recipe, like a browser would. " +
            "The website sees your phone's internet address.",
        "Kitchen helper (optional)" to
            "Off until you add your own free Gemini key. The key is encrypted on this phone. When you ask the helper, your question and the open recipe go to Google. " +
            "On Google's free tier Google may use them to improve its products and people may read them, so don't type anything private.",
        "Done on the phone" to
            "Reading text from photos and translating recipes use Google's ML Kit on the phone; translation downloads a language pack the first time. " +
            "Your text and photos are not sent anywhere, but ML Kit sends Google anonymous figures about how well it runs. " +
            "Voice notes are turned into text by your phone's speech service, on the phone where it supports that.",
        "Sharing" to
            "Nothing is shared unless you tap Share. Shared recipes include tweaks and photos, never your personal notes or voice memos.",
        "Updates" to
            "Check for updates asks GitHub for the newest version and downloads it from there. GitHub sees your phone's internet address.",
        "Permissions" to
            "Internet (links, helper, updates), notifications and alarms (timers and reminders), microphone (voice notes, only while you hold the button), " +
            "show over other apps (timer bubble, only if you turn it on) and install apps (updates).",
    )

    const val LICENCE =
        "Kvetinka is free for personal, family and non-commercial use under the PolyForm Noncommercial License 1.0.0. " +
            "Selling it, or using it in a business, needs the author's permission. The source code is private. " +
            "The name Kvetinka and the orb artwork are not licensed for use as the name or logo of anything else. " +
            "Kvetinka comes as is, with no warranty. Copyright © 2026 elecloud9."
}

@Composable
fun PrivacyNotice() {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        KCard(
            "🔒  Your data and privacy",
            if (open) "Tap to close" else "Everything stays on your phone. Tap to see exactly what leaves it, and when.",
            onClick = { open = !open },
        )
        if (open) {
            PrivacyText.sections.forEach { (title, body) ->
                Column(Modifier.padding(horizontal = 4.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                Text("Licence", style = MaterialTheme.typography.titleSmall)
                Text(PrivacyText.LICENCE, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
