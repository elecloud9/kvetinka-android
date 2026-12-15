package app.kvetinka.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SaveDao {
    @Insert suspend fun insert(item: SavedItem): Long
    @Insert suspend fun insertWithId(item: SavedItem)
    /** Every photo in the app: screenshots, scans and food photos, plus cooking photos on recipes. */
    @Query(
        """SELECT id AS saveId, title, screenshotPath AS path, createdAt FROM saves
           WHERE screenshotPath IS NOT NULL AND status != 'ARCHIVED'
           UNION ALL
           SELECT n.saveId AS saveId, s.title AS title, n.filePath AS path, n.createdAt AS createdAt
           FROM notes n JOIN saves s ON s.id = n.saveId
           WHERE n.kind = 'PHOTO' AND n.filePath IS NOT NULL
           ORDER BY createdAt DESC"""
    )
    fun photos(): Flow<List<PhotoItem>>
    /** Every typed and voice note across all recipes, newest first, with its recipe's title. */
    @Query(
        """SELECT n.*, s.title AS recipeTitle FROM notes n JOIN saves s ON s.id = n.saveId
           WHERE n.kind != 'PHOTO' AND s.status != 'ARCHIVED'
           ORDER BY n.createdAt DESC"""
    )
    fun allNotes(): Flow<List<NoteWithRecipe>>
    @androidx.room.Delete suspend fun delete(item: SavedItem)
    @Query("SELECT * FROM notes WHERE saveId = :saveId") suspend fun notesOnce(saveId: Long): List<Note>
    @Query("SELECT * FROM notes WHERE saveId = :saveId AND kind != 'PHOTO' ORDER BY createdAt DESC") fun cookingNotes(saveId: Long): Flow<List<Note>>
    @Query("UPDATE notes SET text = :text WHERE id = :id") suspend fun setNoteText(id: Long, text: String)
    @androidx.room.Delete suspend fun deleteNote(note: Note)
    @Query("DELETE FROM notes WHERE kind = 'PHOTO' AND filePath = :path") suspend fun deletePhotoNotes(path: String)
    @Query("SELECT * FROM saves WHERE screenshotPath = :path") suspend fun withScreenshot(path: String): List<SavedItem>
    @Insert suspend fun insertNotes(items: List<Note>)
    @Update suspend fun update(item: SavedItem)

    /** Remembers your own time for a step, so next time it's one tap. */
    @Query("UPDATE steps SET timerSeconds = :seconds WHERE id = :stepId") suspend fun setStepTimer(stepId: Long, seconds: Int)
    @Query("UPDATE saves SET lastOpenedAt = :at WHERE id = :id") suspend fun markOpened(id: Long, at: Long = System.currentTimeMillis())
    @Query("UPDATE saves SET favorite = :favorite WHERE id = :id") suspend fun setFavorite(id: Long, favorite: Boolean)
    @Query("UPDATE saves SET pinned = :pinned WHERE id = :id") suspend fun setPinned(id: Long, pinned: Boolean)
    @Query("UPDATE saves SET status = :status WHERE id IN (:ids)") suspend fun setStatus(ids: List<Long>, status: SaveStatus)
    @Query("UPDATE saves SET categoryId = :categoryId WHERE id IN (:ids)") suspend fun setCategory(ids: List<Long>, categoryId: Long?)
    @Query("UPDATE saves SET favorite = :favorite WHERE id IN (:ids)") suspend fun setFavoriteMany(ids: List<Long>, favorite: Boolean)
    @Query("SELECT * FROM saves WHERE id IN (:ids)") fun byIds(ids: List<Long>): Flow<List<SavedItem>>
    @Query("SELECT * FROM saves WHERE status != 'ARCHIVED'") suspend fun allOnce(): List<SavedItem>
    @Query("UPDATE ingredients SET saveId = :to WHERE saveId = :from") suspend fun moveIngredients(from: Long, to: Long)
    @Query("DELETE FROM ingredients WHERE saveId = :saveId") suspend fun clearIngredients(saveId: Long)
    @Query("DELETE FROM steps WHERE saveId = :saveId") suspend fun clearSteps(saveId: Long)
    @Query("UPDATE steps SET saveId = :to WHERE saveId = :from") suspend fun moveSteps(from: Long, to: Long)
    @Query("UPDATE notes SET saveId = :to WHERE saveId = :from") suspend fun moveNotes(from: Long, to: Long)

    @Query("SELECT * FROM saves WHERE status != 'ARCHIVED' ORDER BY createdAt DESC")
    fun activeSaves(): Flow<List<SavedItem>>

    /** Saves in one category; null id means Uncategorized. */
    @Query("SELECT * FROM saves WHERE status != 'ARCHIVED' AND ((:categoryId IS NULL AND categoryId IS NULL) OR categoryId = :categoryId) ORDER BY pinned DESC, createdAt DESC")
    fun inCategory(categoryId: Long?): Flow<List<SavedItem>>

    @Query("SELECT COUNT(*) FROM saves WHERE status != 'ARCHIVED' AND categoryId IS NULL")
    fun uncategorizedCount(): Flow<Int>

    @Query("SELECT * FROM saves WHERE id = :id")
    fun byId(id: Long): Flow<SavedItem?>

    /** Screen 09: saves not marked Tried and not opened for a while. */
    @Query("SELECT * FROM saves WHERE status IN ('INBOX','TO_TRY') AND COALESCE(lastOpenedAt, createdAt) < :before ORDER BY createdAt")
    fun unusedSince(before: Long): Flow<List<SavedItem>>

    /** Search everything: names, sites, authors, ingredients, steps and notes. */
    @Query("""SELECT * FROM saves WHERE status != 'ARCHIVED' AND (
        title LIKE '%' || :q || '%' OR sourceName LIKE '%' || :q || '%' OR author LIKE '%' || :q || '%'
        OR id IN (SELECT saveId FROM ingredients WHERE COALESCE(tweakText, originalText) LIKE '%' || :q || '%')
        OR id IN (SELECT saveId FROM steps WHERE COALESCE(tweakText, originalText) LIKE '%' || :q || '%')
        OR id IN (SELECT saveId FROM notes WHERE text LIKE '%' || :q || '%')
    ) ORDER BY pinned DESC, createdAt DESC LIMIT 100""")
    fun search(q: String): Flow<List<SavedItem>>

    @Query("SELECT COALESCE(SUM(timerSeconds), 0) FROM steps WHERE saveId = :saveId") suspend fun timerSecondsTotal(saveId: Long): Int

    @Query("SELECT * FROM saves WHERE status != 'ARCHIVED' AND sourceUrl IS NOT NULL ORDER BY createdAt DESC")
    fun withLinks(): Flow<List<SavedItem>>

    @Query("SELECT * FROM saves WHERE status = 'ARCHIVED' AND (title LIKE '%' || :q || '%' OR sourceName LIKE '%' || :q || '%') ORDER BY createdAt DESC")
    fun searchArchive(q: String): Flow<List<SavedItem>>

    @Query("SELECT * FROM ingredients WHERE saveId = :saveId ORDER BY position")
    fun ingredients(saveId: Long): Flow<List<Ingredient>>

    @Query("SELECT * FROM steps WHERE saveId = :saveId ORDER BY position")
    fun steps(saveId: Long): Flow<List<Step>>

    @Insert suspend fun insertIngredients(items: List<Ingredient>)
    @Update suspend fun updateIngredient(item: Ingredient)
    @androidx.room.Delete suspend fun deleteIngredient(item: Ingredient)
    @Update suspend fun updateStep(item: Step)
    @androidx.room.Delete suspend fun deleteStep(item: Step)
    @Insert suspend fun insertSteps(items: List<Step>)
    @Insert suspend fun insertNote(note: Note): Long

    // One-shot reads used when sharing a recipe.
    @Query("SELECT * FROM saves WHERE id = :id") suspend fun get(id: Long): SavedItem?
    @Query("SELECT * FROM saves WHERE sourceUrl IS NOT NULL AND screenshotPath IS NULL ORDER BY createdAt") suspend fun linkSavesOnce(): List<SavedItem>
    @Query("SELECT * FROM ingredients WHERE saveId = :saveId ORDER BY position") suspend fun ingredientsOnce(saveId: Long): List<Ingredient>
    @Query("SELECT * FROM steps WHERE saveId = :saveId ORDER BY position") suspend fun stepsOnce(saveId: Long): List<Step>
    @Query("SELECT * FROM notes WHERE saveId = :saveId AND kind = 'PHOTO' ORDER BY createdAt") suspend fun photosOnce(saveId: Long): List<Note>
    @Query("SELECT * FROM notes WHERE saveId = :saveId AND kind = 'PHOTO' ORDER BY createdAt") fun photosFor(saveId: Long): Flow<List<Note>>
}

data class CategoryWithCount(val id: Long, val name: String, val description: String, val count: Int)

@Dao
interface CategoryDao {
    @Insert suspend fun insertAll(items: List<Category>)
    @Insert suspend fun insert(item: Category): Long
    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM categories") suspend fun maxSort(): Int

    @Query("SELECT * FROM categories ORDER BY sortOrder, name")
    fun all(): Flow<List<Category>>

    @Query(
        """SELECT c.id, c.name, c.description, COUNT(s.id) AS count
           FROM categories c LEFT JOIN saves s ON s.categoryId = c.id AND s.status != 'ARCHIVED'
           GROUP BY c.id ORDER BY c.sortOrder, c.name"""
    )
    fun withCounts(): Flow<List<CategoryWithCount>>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Query("SELECT * FROM categories WHERE id = :id") suspend fun get(id: Long): Category?
    @Query("SELECT * FROM categories WHERE name = :name COLLATE NOCASE LIMIT 1") suspend fun byName(name: String): Category?
}

@Dao
interface ToBuyDao {
    @Insert suspend fun insert(item: ToBuyItem): Long
    @Update suspend fun update(item: ToBuyItem)

    @Query("SELECT * FROM to_buy ORDER BY bought, createdAt DESC")
    fun all(): Flow<List<ToBuyItem>>

    @Query("SELECT COUNT(*) FROM to_buy WHERE bought = 0")
    fun openCount(): Flow<Int>

    @androidx.room.Delete suspend fun delete(item: ToBuyItem)
    @Query("DELETE FROM to_buy WHERE bought = 1") suspend fun clearBought()
    @Query("SELECT COUNT(*) FROM to_buy WHERE bought = 0 AND name = :name COLLATE NOCASE AND IFNULL(shop, '') = IFNULL(:shop, '')") suspend fun openWithName(name: String, shop: String?): Int
    @Query("DELETE FROM to_buy WHERE bought = 1 AND IFNULL(shop, '') = :shop") suspend fun clearBoughtIn(shop: String)
    @Query("UPDATE to_buy SET shop = NULL WHERE shop = :shop") suspend fun forgetShop(shop: String)
    @Query("SELECT title FROM saves WHERE id = :id") suspend fun recipeTitle(id: Long): String?
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY atMillis") fun all(): Flow<List<Reminder>>
    @Query("SELECT * FROM reminders") suspend fun allOnce(): List<Reminder>
    @Query("SELECT * FROM reminders WHERE id = :id") suspend fun get(id: Long): Reminder?
    @Query("SELECT * FROM reminders WHERE id = :id") fun observe(id: Long): Flow<Reminder?>
    @Insert suspend fun insert(r: Reminder): Long
    @androidx.room.Update suspend fun update(r: Reminder)
    @Query("DELETE FROM reminders WHERE id = :id") suspend fun delete(id: Long)
}
