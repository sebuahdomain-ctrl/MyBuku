package id.mybuku.app.highlight

/** UI-facing model for a saved EPUB text highlight. */
data class EpubHighlightItem(
    val id: Long,
    val bookId: Long,
    val chapterIndex: Int,
    val chapterTitle: String,
    val startOffset: Int,
    val selectedText: String,
    val createdAt: Long,
)
