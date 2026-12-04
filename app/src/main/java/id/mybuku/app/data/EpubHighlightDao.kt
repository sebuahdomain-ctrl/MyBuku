package id.mybuku.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Data access object for per-book EPUB text highlights. */
@Dao
interface EpubHighlightDao {
    @Query(
        "SELECT * FROM epub_highlights WHERE bookId = :bookId " +
            "ORDER BY chapterIndex ASC, startOffset ASC, createdAt ASC",
    )
    fun observeHighlightsForBook(bookId: Long): Flow<List<EpubHighlightEntity>>

    @Query("SELECT * FROM epub_highlights WHERE bookId = :bookId AND chapterIndex = :chapterIndex")
    suspend fun getHighlightsInChapter(bookId: Long, chapterIndex: Int): List<EpubHighlightEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(highlight: EpubHighlightEntity): Long

    @Query("DELETE FROM epub_highlights WHERE id = :highlightId")
    suspend fun deleteById(highlightId: Long)

    @Query("SELECT * FROM epub_highlights ORDER BY createdAt DESC")
    fun observeAllHighlights(): Flow<List<EpubHighlightEntity>>
}
