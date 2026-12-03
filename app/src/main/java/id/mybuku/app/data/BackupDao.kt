package id.mybuku.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/** Raw table access used only by backup export (paged reads) and import (wipe and batch insert). */
@Dao
interface BackupDao {
    @Query("SELECT * FROM books WHERE id > :afterId ORDER BY id ASC LIMIT :limit")
    suspend fun getBooksPage(afterId: Long, limit: Int): List<BookEntity>

    @Query("SELECT * FROM book_status WHERE bookId IN (:bookIds)")
    suspend fun getStatusesForBooks(bookIds: List<Long>): List<BookStatusEntity>

    @Query("SELECT * FROM reading_progress WHERE bookId > :afterId ORDER BY bookId ASC LIMIT :limit")
    suspend fun getPdfProgressPage(afterId: Long, limit: Int): List<ReadingProgressEntity>

    @Query("SELECT * FROM epub_progress WHERE bookId > :afterId ORDER BY bookId ASC LIMIT :limit")
    suspend fun getEpubProgressPage(afterId: Long, limit: Int): List<EpubProgressEntity>

    @Query("SELECT * FROM bookmarks WHERE id > :afterId ORDER BY id ASC LIMIT :limit")
    suspend fun getPdfBookmarksPage(afterId: Long, limit: Int): List<BookmarkEntity>

    @Query("SELECT * FROM epub_bookmarks WHERE id > :afterId ORDER BY id ASC LIMIT :limit")
    suspend fun getEpubBookmarksPage(afterId: Long, limit: Int): List<EpubBookmarkEntity>

    @Query("SELECT * FROM epub_highlights WHERE id > :afterId ORDER BY id ASC LIMIT :limit")
    suspend fun getEpubHighlightsPage(afterId: Long, limit: Int): List<EpubHighlightEntity>

    @Query("SELECT * FROM reading_time WHERE `date` > :afterDate ORDER BY `date` ASC LIMIT :limit")
    suspend fun getReadingTimePage(afterDate: String, limit: Int): List<ReadingTimeEntity>

    @Query("DELETE FROM reading_progress")
    suspend fun deleteAllPdfProgress()

    @Query("DELETE FROM epub_progress")
    suspend fun deleteAllEpubProgress()

    @Query("DELETE FROM bookmarks")
    suspend fun deleteAllPdfBookmarks()

    @Query("DELETE FROM epub_bookmarks")
    suspend fun deleteAllEpubBookmarks()

    @Query("DELETE FROM epub_highlights")
    suspend fun deleteAllEpubHighlights()

    @Query("DELETE FROM book_status")
    suspend fun deleteAllStatuses()

    @Query("DELETE FROM book_zoom")
    suspend fun deleteAllZoom()

    @Query("DELETE FROM reading_time")
    suspend fun deleteAllReadingTime()

    @Query("DELETE FROM books")
    suspend fun deleteAllBooks()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBooks(books: List<BookEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStatuses(statuses: List<BookStatusEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPdfProgress(items: List<ReadingProgressEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpubProgress(items: List<EpubProgressEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPdfBookmarks(items: List<BookmarkEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEpubBookmarks(items: List<EpubBookmarkEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEpubHighlights(items: List<EpubHighlightEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReadingTime(items: List<ReadingTimeEntity>)
}
