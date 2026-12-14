package app.kvetinka.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/** "What's this recipe called?" Pre-filled with the title Kvetinka found. [onDone] gets null for Skip. */
@Composable
fun NameDialog(initial: String, onDone: (String?) -> Unit) {
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        title = { Text("Name this recipe") },
        text = {
            OutlinedTextField(value, { value = it }, singleLine = true, label = { Text("Recipe name") })
        },
        confirmButton = { TextButton(onClick = { onDone(value.text) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = { onDone(null) }) { Text("Keep as is") } },
    )
}
