package app.kvetinka.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** How something was saved (screen 02 · Quick save). */
enum class SaveKind {
    /** "For later": just the link, e.g. a Facebook or Instagram post. (Stored as PIN.) */
    PIN,
    /** Screenshot plus its source link. */
    SCREENSHOT,
    /** Ingredients and method extracted from the page, plus the link. */
    RECIPE,
    /** Screenshot kept for inspiration in a required category (screen 11). */
    IDEA,
    /** Scanned from a handwritten note or a cookbook page. */
    SCAN,
}

/** Where a save sits in the library (Inbox chips, screens 03, 09, 10). */
enum class SaveStatus { INBOX, TO_TRY, TRIED, ARCHIVED }

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "saves",
    foreignKeys = [ForeignKey(
        entity = Category::class,
        parentColumns = ["id"],
        childColumns = ["categoryId"],
        onDelete = ForeignKey.SET_NULL,
    )],
    indices = [Index("categoryId"), Index("status")],
)
data class SavedItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: SaveKind,
    val title: String,
    val sourceUrl: String? = null,
    /** Readable source, e.g. "The Weekday Table", "Instagram", "Grandma's notebook". */
    val sourceName: String? = null,
    /** Who originally published the recipe ("Anna Nováková", "@bakewithmaria"). Kept when shared. */
    val author: String? = null,
    /** When the original was published, as the page gave it (e.g. "2024-03-01"). */
    val publishedAt: String? = null,
    /** Who sent it to you, for recipes imported from a .kvetinka file. Separate from the author. */
    val sharedBy: String? = null,
    /** Path under filesDir/screenshots. */
    val screenshotPath: String? = null,
    val categoryId: Long? = null,
    val status: SaveStatus = SaveStatus.INBOX,
    val favorite: Boolean = false,
    /** Cooked regularly: kept at the top of the Inbox. */
    val pinned: Boolean = false,
    val servings: String? = null,
    // Optional nutrition, per serving: tick to include, calories and protein first.
    val nutritionEnabled: Boolean = false,
    val caloriesKcal: Int? = null,
    val proteinGrams: Double? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long? = null,
    val carbsGrams: Double? = null,
    val fatGrams: Double? = null,
    val sugarGrams: Double? = null,
    @androidx.room.ColumnInfo(defaultValue = "0") val sugarFree: Boolean = false,
)

/**
 * One ingredient line. The original text is never overwritten: a tweak is stored next to it
 * and shown in the tweak colour (screen 04 · My tweak).
 */
@Entity(
    tableName = "ingredients",
    foreignKeys = [ForeignKey(SavedItem::class, ["id"], ["saveId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("saveId")],
)
data class Ingredient(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saveId: Long,
    val position: Int,
    val originalText: String,
    val tweakText: String? = null,
)

/** Cooking-mode stages (screen 05). */
enum class CookStage { GATHER, PREP, DRY_WET, COMBINE, COOK, FINISH }

@Entity(
    tableName = "steps",
    foreignKeys = [ForeignKey(SavedItem::class, ["id"], ["saveId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("saveId")],
)
data class Step(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saveId: Long,
    val position: Int,
    val stage: CookStage,
    val title: String,
    val originalText: String,
    val tweakText: String? = null,
    val timerSeconds: Int? = null,
)

enum class NoteKind { TEXT, VOICE, PHOTO }

/** "Next time" notes, technique tweaks, voice memos and cooking photos. */
@Entity(
    tableName = "notes",
    foreignKeys = [ForeignKey(SavedItem::class, ["id"], ["saveId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("saveId")],
)
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saveId: Long,
    val kind: NoteKind,
    val text: String? = null,
    /** Path under filesDir for voice or photo notes. */
    val filePath: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    /** The method step (0-based) the note was made on while cooking, if any. */
    val stepPosition: Int? = null,
    /** Length of a voice note. */
    val durationMs: Long? = null,
)

/** Screen 07 · To buy. */
@Entity(tableName = "to_buy", indices = [Index("forSaveId")])
data class ToBuyItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val forSaveId: Long? = null,
    val bought: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** Which shop's list it's on, e.g. "Tesco". Null means any shop. */
    val shop: String? = null,
)

/** One picture in the Photos library, and the save it belongs to. */
/** A note together with the title of the recipe it belongs to (for the Notes screen). */
data class NoteWithRecipe(@androidx.room.Embedded val note: Note, val recipeTitle: String)

data class PhotoItem(val saveId: Long, val title: String, val path: String, val createdAt: Long)

/** A calendar reminder (screens 12–14). [repeatRule]: NONE, DAILY, WEEKLY or MONTHLY. */
@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** First time it is due, in millis. Repeats are worked out from this. */
    val atMillis: Long,
    val repeatRule: String = "NONE",
    /** Optional linked recipe or save. */
    val saveId: Long? = null,
    val notes: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)
