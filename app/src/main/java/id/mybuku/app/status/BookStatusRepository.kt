package id.mybuku.app.status

import id.mybuku.app.data.BookStatus
import id.mybuku.app.data.BookStatusDao
import id.mybuku.app.data.BookStatusEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Coordinates persisted reading status and automatic status transitions. */
class BookStatusRepository(
    private val bookStatusDao: BookStatusDao,
) {
    fun observeStatusesByBookId(): Flow<Map<Long, BookStatus>> {
        return bookStatusDao.observeAllStatuses().map { items ->
            items.associate { it.bookId to it.status }
        }
    }

    suspend fun setStatus(
        bookId: Long,
        status: BookStatus,
    ) = withContext(Dispatchers.IO) {
        bookStatusDao.upsertStatus(
            BookStatusEntity(
                bookId = bookId,
                status = status,
            ),
        )
    }

    suspend fun onBookOpened(bookId: Long) = withContext(Dispatchers.IO) {
        val currentStatus = bookStatusDao.getStatusForBook(bookId)?.status ?: BookStatus.WANT_TO_READ
        if (currentStatus == BookStatus.WANT_TO_READ) {
            bookStatusDao.upsertStatus(
                BookStatusEntity(
                    bookId = bookId,
                    status = BookStatus.READING,
                ),
            )
        }
    }

    suspend fun onBookCompleted(bookId: Long) = withContext(Dispatchers.IO) {
        val currentStatus = bookStatusDao.getStatusForBook(bookId)?.status
        if (currentStatus != BookStatus.FINISHED) {
            bookStatusDao.upsertStatus(
                BookStatusEntity(
                    bookId = bookId,
                    status = BookStatus.FINISHED,
                ),
            )
        }
    }

    fun isPdfCompleted(
        pageIndex: Int,
        totalPages: Int,
    ): Boolean {
        return totalPages > 0 && pageIndex >= totalPages - 1
    }

    fun isEpubCompleted(
        chapterIndex: Int,
        totalChapters: Int,
        scrollFraction: Float,
    ): Boolean {
        return totalChapters > 0 &&
            chapterIndex >= totalChapters - 1 &&
            scrollFraction >= EPUB_COMPLETION_SCROLL_THRESHOLD
    }

    companion object {
        private const val EPUB_COMPLETION_SCROLL_THRESHOLD = 0.98f
    }
}
