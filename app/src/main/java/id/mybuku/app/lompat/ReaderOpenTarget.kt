package id.mybuku.app.lompat

/**
 * Where a book should open when it is opened from an item in the Ditandai tab.
 * Used only for that one opening and wins over the saved reading progress.
 */
sealed class ReaderOpenTarget {
    /** A PDF bookmark at a 1-based page number. */
    data class PdfPage(val pageNumber: Int) : ReaderOpenTarget()

    /** An EPUB bookmark at a 0-based chapter index and scroll fraction (0..1). */
    data class EpubPosition(
        val chapterIndex: Int,
        val scrollFraction: Float,
    ) : ReaderOpenTarget()

    /** An EPUB highlight; the reader scrolls until the highlighted text is on screen. */
    data class EpubHighlight(
        val highlightId: Long,
        val chapterIndex: Int,
    ) : ReaderOpenTarget()
}
