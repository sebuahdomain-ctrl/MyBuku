package id.mybuku.app.tanda

import id.mybuku.app.data.BookmarkDao
import id.mybuku.app.data.BookmarkEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Coordinates bookmark persistence, deduplication, and safe page navigation. */
class BookmarkRepository(
    private val bookmarkDao: BookmarkDao,
) {
    fun observeBookmarksForBook(bookId: Long): Flow<List<BookmarkItem>> {
        return bookmarkDao.observeBookmarksForBook(bookId).map { entities ->
            entities.map { entity ->
                BookmarkItem(
                    id = entity.id,
                    bookId = entity.bookId,
                    pageNumber = entity.pageNumber,
                    createdAt = entity.createdAt,
                )
            }
        }
    }

    suspend fun toggleBookmark(
        bookId: Long,
        pageNumber: Int,
    ) = withContext(Dispatchers.IO) {
        if (pageNumber < 1) return@withContext
        if (bookmarkDao.exists(bookId, pageNumber)) {
            bookmarkDao.deleteByBookAndPage(bookId, pageNumber)
        } else {
            bookmarkDao.insertIgnore(
                BookmarkEntity(
                    bookId = bookId,
                    pageNumber = pageNumber,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun deleteBookmark(bookmarkId: Long) = withContext(Dispatchers.IO) {
        bookmarkDao.deleteById(bookmarkId)
    }

    fun resolveTargetPageIndex(
        bookmarkPageNumber: Int,
        totalPages: Int,
    ): Int {
        if (totalPages <= 0) return 0
        return bookmarkPageNumber.coerceIn(1, totalPages) - 1
    }
}
