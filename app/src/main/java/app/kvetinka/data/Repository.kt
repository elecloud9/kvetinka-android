package app.kvetinka.data

class Repository(private val db: KvetinkaDatabase) {
    val saves get() = db.saves()
    val categories get() = db.categories()
    val toBuy get() = db.toBuy()

    suspend fun seedIfEmpty() {
        if (db.categories().count() == 0) db.categories().insertAll(KvetinkaDatabase.DEFAULT_CATEGORIES)
    }

    /** Quick save from the share sheet. Extraction and screenshots are filled in later. */
    suspend fun quickSave(kind: SaveKind, title: String, url: String?, categoryId: Long? = null): Long =
        db.saves().insert(
            SavedItem(
                kind = kind,
                title = title.ifBlank { url ?: "Untitled save" },
                sourceUrl = url,
                sourceName = url?.let(::hostOf),
                categoryId = categoryId,
            )
        )

    companion object {
        fun hostOf(url: String): String? =
            runCatching { java.net.URI(url).host?.removePrefix("www.") }.getOrNull()
    }
}
