package id.mybuku.app.rak

import id.mybuku.app.data.BookmarkDao
import id.mybuku.app.data.EpubBookmarkDao
import id.mybuku.app.data.EpubHighlightDao
import id.mybuku.app.data.EpubProgressDao
import id.mybuku.app.data.ReadingProgressDao
import id.mybuku.app.lompat.ReaderOpenTarget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlin.math.roundToInt

/** Last read time and reading position of one book. */
data class RakReadingInfo(
    val lastReadAt: Long,
    val positionLabel: String,
)

/** A bookmark or highlight before it is joined with its book. */
data class RakMarkerRaw(
    val key: String,
    val bookId: Long,
    val label: String,
    val isHighlight: Boolean,
    val snippet: String?,
    val createdAt: Long,
    val target: ReaderOpenTarget,
)

/** Read-only data for the Rak: last read info per book and all bookmarks and highlights. */
class RakShelfRepository(
    private val readingProgressDao: ReadingProgressDao,
    private val epubProgressDao: EpubProgressDao,
    private val bookmarkDao: BookmarkDao,
    private val epubBookmarkDao: EpubBookmarkDao,
    private val epubHighlightDao: EpubHighlightDao,
) {
    fun observeReadingInfo(): Flow<Map<Long, RakReadingInfo>> {
        return combine(
            readingProgressDao.observeAllProgress(),
            epubProgressDao.observeAllProgress(),
        ) { pdfProgress, epubProgress ->
            val result = HashMap<Long, RakReadingInfo>()
            for (progress in pdfProgress) {
                result[progress.bookId] = RakReadingInfo(
                    lastReadAt = progress.updatedAt,
                    positionLabel = "Hlm ${progress.lastPage}",
                )
            }
            for (progress in epubProgress) {
                result[progress.bookId] = RakReadingInfo(
                    lastReadAt = progress.updatedAt,
                    positionLabel = "Bab ${progress.chapterIndex + 1}",
                )
            }
            result
        }
    }

    fun observeMarkers(): Flow<List<RakMarkerRaw>> {
        return combine(
            bookmarkDao.observeAllBookmarks(),
            epubBookmarkDao.observeAllBookmarks(),
            epubHighlightDao.observeAllHighlights(),
        ) { pdfBookmarks, epubBookmarks, highlights ->
            val result = ArrayList<RakMarkerRaw>()
            for (bookmark in pdfBookmarks) {
                result.add(
                    RakMarkerRaw(
                        key = "p-${bookmark.id}",
                        bookId = bookmark.bookId,
                        label = "Hlm ${bookmark.pageNumber}",
                        isHighlight = false,
                        snippet = null,
                        createdAt = bookmark.createdAt,
                        target = ReaderOpenTarget.PdfPage(pageNumber = bookmark.pageNumber),
                    ),
                )
            }
            for (bookmark in epubBookmarks) {
                val percent = (bookmark.scrollFraction * 100f).roundToInt().coerceIn(0, 100)
                result.add(
                    RakMarkerRaw(
                        key = "e-${bookmark.id}",
                        bookId = bookmark.bookId,
                        label = "Bab ${bookmark.chapterIndex + 1} \u00B7 $percent%",
                        isHighlight = false,
                        snippet = null,
                        createdAt = bookmark.createdAt,
                        target = ReaderOpenTarget.EpubPosition(
                            chapterIndex = bookmark.chapterIndex,
                            scrollFraction = bookmark.scrollFraction,
                        ),
                    ),
                )
            }
            for (highlight in highlights) {
                result.add(
                    RakMarkerRaw(
                        key = "h-${highlight.id}",
                        bookId = highlight.bookId,
                        label = "\u2605 Bab ${highlight.chapterIndex + 1}",
                        isHighlight = true,
                        snippet = highlight.selectedText.trim().replace(Regex("\\s+"), " "),
                        createdAt = highlight.createdAt,
                        target = ReaderOpenTarget.EpubHighlight(
                            highlightId = highlight.id,
                            chapterIndex = highlight.chapterIndex,
                        ),
                    ),
                )
            }
            result
        }
    }
}
