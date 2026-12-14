package app.kvetinka.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kvetinka.data.Repository
import app.kvetinka.ui.KCard
import app.kvetinka.ui.ScreenHeader

/** Screen 08 · Categories. */
@Composable
fun CategoriesScreen(repo: Repository) {
    val cats by repo.categories.withCounts().collectAsStateWithLifecycle(initialValue = emptyList())
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenHeader("Your recipe library", "Categories", "Browse recipes and ideas by type.") }
        items(cats, key = { it.id }) { c -> KCard(c.name, c.description, "${c.count}  ›") }
        item { KCard("+ New category", onClick = { /* TODO */ }) }
        item { KCard("Search archive", onClick = { /* TODO: screen 10 */ }) }
    }
}

@Composable
fun PlaceholderScreen(eyebrow: String, title: String, body: String) {
    Column(Modifier.fillMaxSize().padding(top = 24.dp)) {
        ScreenHeader(eyebrow, title)
        Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
