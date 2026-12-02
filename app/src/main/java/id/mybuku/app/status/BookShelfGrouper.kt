package id.mybuku.app.status

import id.mybuku.app.data.BookEntity
import id.mybuku.app.data.BookStatus

/** Result of grouping books by shelf status for Rak display. */
data class GroupedBookShelf(
    val selectedStatus: BookStatus,
    val booksInSelectedStatus: List<BookEntity>,
    val countByStatus: Map<BookStatus, Int>,
)

/** Groups books into the three shelf status categories and resolves missing statuses. */
object BookShelfGrouper {
    val ORDERED_STATUSES: List<BookStatus> = listOf(
        BookStatus.READING,
        BookStatus.WANT_TO_READ,
        BookStatus.FINISHED,
    )

    fun resolveStatus(
        bookId: Long,
        statusByBookId: Map<Long, BookStatus>,
    ): BookStatus {
        return statusByBookId[bookId] ?: BookStatus.WANT_TO_READ
    }

    fun groupBooks(
        books: List<BookEntity>,
        statusByBookId: Map<Long, BookStatus>,
        selectedStatus: BookStatus,
    ): GroupedBookShelf {
        var readingCount = 0
        var wantToReadCount = 0
        var finishedCount = 0
        val selectedBooks = mutableListOf<BookEntity>()

        for (book in books) {
            val status = resolveStatus(book.id, statusByBookId)
            when (status) {
                BookStatus.READING -> readingCount++
                BookStatus.WANT_TO_READ -> wantToReadCount++
                BookStatus.FINISHED -> finishedCount++
            }
            if (status == selectedStatus) {
                selectedBooks.add(book)
            }
        }

        return GroupedBookShelf(
            selectedStatus = selectedStatus,
            booksInSelectedStatus = selectedBooks,
            countByStatus = mapOf(
                BookStatus.READING to readingCount,
                BookStatus.WANT_TO_READ to wantToReadCount,
                BookStatus.FINISHED to finishedCount,
            ),
        )
    }
}
