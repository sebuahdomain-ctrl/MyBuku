package id.mybuku.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Data access object for per-book EPUB bookmarks. */
@Dao
interface EpubBookmarkDao {
    @Query(
        "SELECT * FROM epub_bookmarks WHERE bookId = :bookId " +
            "ORDER BY chapterIndex ASC, scrollFraction ASC, createdAt ASC",
    )
    fun observeBookmarksForBook(bookId: Long): Flow<List<EpubBookmarkEntity>>

    @Query("SELECT * FROM epub_bookmarks WHERE bookId = :bookId AND chapterIndex = :chapterIndex")
    suspend fun getBookmarksInChapter(bookId: Long, chapterIndex: Int): List<EpubBookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(bookmark: EpubBookmarkEntity): Long

    @Query("DELETE FROM epub_bookmarks WHERE id = :bookmarkId")
    suspend fun deleteById(bookmarkId: Long)

    @Query("SELECT * FROM epub_bookmarks ORDER BY createdAt DESC")
    fun observeAllBookmarks(): Flow<List<EpubBookmarkEntity>>
}
