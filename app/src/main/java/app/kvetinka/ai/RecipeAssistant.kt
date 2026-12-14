package app.kvetinka.ai

/**
 * The AI helper behind extraction, category suggestions and cooking-stage grouping.
 *
 * Two engines sit behind the same interface so the app can switch without other changes:
 *  - [Engine.CLOUD_GEMINI]: free Gemini API over the internet. The default, because the
 *    Samsung Galaxy S20 can't run on-device Gemini Nano.
 *  - [Engine.ON_DEVICE]: Gemini Nano via ML Kit GenAI on supported phones. Kept for a future
 *    phone; chosen automatically when the device reports support.
 *
 * Structured recipe pages (schema.org/Recipe JSON-LD) and OCR don't need either engine.
 */
interface RecipeAssistant {
    enum class Engine { CLOUD_GEMINI, ON_DEVICE }

    val engine: Engine

    suspend fun isAvailable(): Boolean

    /** Turn messy page or OCR text into a structured recipe. */
    suspend fun extractRecipe(rawText: String, sourceUrl: String?): ExtractedRecipe?

    /** Suggest one of the existing categories, or a new name, for a save. */
    suspend fun suggestCategory(title: String, text: String, existing: List<String>): String?
}

data class ExtractedRecipe(
    val title: String,
    val servings: String?,
    val ingredients: List<String>,
    /** Steps tagged with a cooking stage name (GATHER, PREP, DRY_WET, COMBINE, COOK, FINISH). */
    val steps: List<Pair<String, String>>,
    val caloriesKcal: Int? = null,
    val proteinGrams: Double? = null,
)

/** Placeholder until the engines are wired in. Picks on-device when available, else cloud. */
object NoAssistant : RecipeAssistant {
    override val engine = RecipeAssistant.Engine.CLOUD_GEMINI
    override suspend fun isAvailable() = false
    override suspend fun extractRecipe(rawText: String, sourceUrl: String?): ExtractedRecipe? = null
    override suspend fun suggestCategory(title: String, text: String, existing: List<String>): String? = null
}
