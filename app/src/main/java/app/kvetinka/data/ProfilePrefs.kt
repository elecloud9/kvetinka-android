package app.kvetinka.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Your name, shown as "Shared by …" when you send a recipe. Optional; stays on the phone. */
object ProfilePrefs {
    private const val FILE = "kvetinka_settings"
    private const val KEY = "my_name"

    var name by mutableStateOf("")
        private set

    fun load(context: Context) {
        name = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "") ?: ""
    }

    fun set(context: Context, value: String) {
        name = value
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, value.trim()).apply()
    }
}
