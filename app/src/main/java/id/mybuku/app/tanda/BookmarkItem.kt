package id.mybuku.app.tanda

/** UI-facing bookmark item for a book page (1-based pageNumber). */
data class BookmarkItem(
    val id: Long,
    val bookId: Long,
    val pageNumber: Int,
    val createdAt: Long,
)
