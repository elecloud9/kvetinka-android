package app.kvetinka.units

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** Units to show recipes in: a default from Settings, and a choice remembered for each recipe. */
object UnitPrefs {
    private const val FILE = "kvetinka_settings"
    private const val KEY = "unit_system"

    var default by mutableStateOf(UnitSystem.ORIGINAL)
        private set

    fun load(context: Context) {
        default = parse(prefs(context).getString(KEY, null)) ?: UnitSystem.ORIGINAL
    }

    fun setDefault(context: Context, value: UnitSystem) {
        default = value
        prefs(context).edit().putString(KEY, value.name).apply()
    }

    fun forRecipe(context: Context, saveId: Long): UnitSystem =
        parse(prefs(context).getString("$KEY.$saveId", null)) ?: default

    fun setForRecipe(context: Context, saveId: Long, value: UnitSystem) =
        prefs(context).edit().putString("$KEY.$saveId", value.name).apply()

    private fun parse(s: String?) = UnitSystem.entries.firstOrNull { it.name == s }
    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}

/** The unit system the recipe on screen is shown in. */
val LocalUnitSystem = staticCompositionLocalOf { UnitSystem.ORIGINAL }

fun ingredientIn(text: String, system: UnitSystem) = UnitConverter.convertLine(text, system) ?: text
fun stepIn(text: String, system: UnitSystem) = UnitConverter.convertTemperatures(text, system) ?: text
