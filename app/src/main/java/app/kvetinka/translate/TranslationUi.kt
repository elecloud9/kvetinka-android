package app.kvetinka.translate

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.kvetinka.ui.KChip

/** What the open recipe is being shown in. [map] is original line → translated line. */
data class TranslationState(
    val target: Lang? = null,
    val map: Map<String, String> = emptyMap(),
    val from: String? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val set: (Lang?) -> Unit = {},
) {
    /** The line in the chosen language, or as it is. */
    fun tr(text: String): String = if (target == null) text else map[text] ?: text
    fun isTranslated(text: String): Boolean = target != null && map[text]?.let { it != text } == true
}

val LocalTranslation = staticCompositionLocalOf { TranslationState() }

/** 🌐 Original · English · Slovenčina · Čeština */
@Composable
fun TranslateRow() {
    val t = LocalTranslation.current
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("🌐", style = MaterialTheme.typography.titleMedium)
            KChip("Original", t.target == null, { t.set(null) })
            Lang.entries.forEach { l -> KChip(l.label, t.target == l, { t.set(if (t.target == l) null else l) }) }
        }
        val status = when {
            t.target == null -> null
            t.busy -> "Translating… The first time, the language is downloaded once (about 30 MB), then it works offline."
            t.error != null -> "Couldn't translate: ${t.error}. Check the internet for the first download."
            t.from == t.target.code -> "This recipe is already in ${t.target.label}."
            else -> "Translated from ${RecipeTranslator.nameOf(t.from)} on your phone. The original is shown underneath each line."
        }
        if (status != null) Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    }
}
