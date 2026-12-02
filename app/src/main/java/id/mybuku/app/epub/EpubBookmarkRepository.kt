package id.mybuku.app.epub

import id.mybuku.app.data.EpubBookmarkDao
import id.mybuku.app.data.EpubBookmarkEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** UI-facing model for a saved EPUB bookmark. */
data class EpubBookmarkItem(
    val id: Long,
    val bookId: Long,
    val chapterIndex: Int,
    val scrollFraction: Float,
    val createdAt: Long,
)

/** Coordinates EPUB bookmark persistence, proximity deduplication, and safe navigation. */
class EpubBookmarkRepository(
    private val epubBookmarkDao: EpubBookmarkDao,
) {
    fun observeBookmarksForBook(bookId: Long): Flow<List<EpubBookmarkItem>> {
        return epubBookmarkDao.observeBookmarksForBook(bookId).map { entities ->
            entities.map { entity ->
                EpubBookmarkItem(
                    id = entity.id,
                    bookId = entity.bookId,
                    chapterIndex = entity.chapterIndex,
                    scrollFraction = entity.scrollFraction,
                    createdAt = entity.createdAt,
                )
            }
        }
    }

    fun findNearbyBookmark(
        bookmarks: List<EpubBookmarkItem>,
        chapterIndex: Int,
        scrollFraction: Float,
    ): EpubBookmarkItem? {
        val clampedScroll = scrollFraction.coerceIn(0f, 1f)
        return bookmarks
            .asSequence()
            .filter { it.chapterIndex == chapterIndex }
            .filter { abs(it.scrollFraction - clampedScroll) <= NEARBY_SCROLL_THRESHOLD }
            .minByOrNull { abs(it.scrollFraction - clampedScroll) }
    }

    suspend fun toggleBookmark(
        bookId: Long,
        chapterIndex: Int,
        scrollFraction: Float,
    ) = withContext(Dispatchers.IO) {
        if (chapterIndex < 0) return@withContext
        val clampedScroll = scrollFraction.coerceIn(0f, 1f)
        val existingInChapter = epubBookmarkDao.getBookmarksInChapter(bookId, chapterIndex)
        val nearby = existingInChapter
            .asSequence()
            .filter { abs(it.scrollFraction - clampedScroll) <= NEARBY_SCROLL_THRESHOLD }
            .minByOrNull { abs(it.scrollFraction - clampedScroll) }

        if (nearby != null) {
            epubBookmarkDao.deleteById(nearby.id)
        } else {
            epubBookmarkDao.insertIgnore(
                EpubBookmarkEntity(
                    bookId = bookId,
                    chapterIndex = chapterIndex,
                    scrollFraction = clampedScroll,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun deleteBookmark(bookmarkId: Long) = withContext(Dispatchers.IO) {
        epubBookmarkDao.deleteById(bookmarkId)
    }

    fun resolveTargetPosition(
        bookmarkChapterIndex: Int,
        bookmarkScrollFraction: Float,
        totalChapters: Int,
    ): EpubSavedPosition {
        if (totalChapters <= 0) {
            return EpubSavedPosition(chapterIndex = 0, scrollFraction = 0f)
        }
        if (bookmarkChapterIndex >= totalChapters) {
            return EpubSavedPosition(
                chapterIndex = totalChapters - 1,
                scrollFraction = 0f,
            )
        }
        return EpubSavedPosition(
            chapterIndex = bookmarkChapterIndex.coerceIn(0, totalChapters - 1),
            scrollFraction = bookmarkScrollFraction.coerceIn(0f, 1f),
        )
    }

    companion object {
        const val NEARBY_SCROLL_THRESHOLD = 0.03f
    }
}
