package app.kvetinka.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [Category::class, SavedItem::class, Ingredient::class, Step::class, Note::class, ToBuyItem::class],
    version = 1,
    exportSchema = true,
)
abstract class KvetinkaDatabase : RoomDatabase() {
    abstract fun saves(): SaveDao
    abstract fun categories(): CategoryDao
    abstract fun toBuy(): ToBuyDao

    companion object {
        const val FILE_NAME = "kvetinka.db"

        fun create(context: Context): KvetinkaDatabase =
            Room.databaseBuilder(context, KvetinkaDatabase::class.java, FILE_NAME).build()

        /** Starting categories from screen 08. The AI helper can suggest more later. */
        val DEFAULT_CATEGORIES = listOf(
            Category(name = "Breakfast", description = "Morning recipes and ideas", sortOrder = 0),
            Category(name = "Diet idea", description = "Food ideas to try later", sortOrder = 1),
            Category(name = "Baking", description = "Breads, cakes, and pastries", sortOrder = 2),
            Category(name = "Sweets", description = "Desserts and treats", sortOrder = 3),
            Category(name = "Dinner", description = "Weeknight meals and mains", sortOrder = 4),
            Category(name = "Savory", description = "Snacks, sides, and more", sortOrder = 5),
        )
    }
}
