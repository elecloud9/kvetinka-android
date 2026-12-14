package app.kvetinka.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Category::class, SavedItem::class, Ingredient::class, Step::class, Note::class, ToBuyItem::class],
    version = 3,
    exportSchema = true,
)
abstract class KvetinkaDatabase : RoomDatabase() {
    abstract fun saves(): SaveDao
    abstract fun categories(): CategoryDao
    abstract fun toBuy(): ToBuyDao

    companion object {
        const val FILE_NAME = "kvetinka.db"

        fun create(context: Context): KvetinkaDatabase =
            Room.databaseBuilder(context, KvetinkaDatabase::class.java, FILE_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()

        /** v2: "pinned" for recipes cooked regularly. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE saves ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v3: original author and dates for attribution; cooking notes tied to a step. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE saves ADD COLUMN author TEXT")
                db.execSQL("ALTER TABLE saves ADD COLUMN publishedAt TEXT")
                db.execSQL("ALTER TABLE saves ADD COLUMN sharedBy TEXT")
                db.execSQL("ALTER TABLE notes ADD COLUMN stepPosition INTEGER")
                db.execSQL("ALTER TABLE notes ADD COLUMN durationMs INTEGER")
            }
        }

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
