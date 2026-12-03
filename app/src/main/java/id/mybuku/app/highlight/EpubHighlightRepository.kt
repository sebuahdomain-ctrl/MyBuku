package id.mybuku.app.highlight

import id.mybuku.app.data.EpubHighlightDao
import id.mybuku.app.data.EpubHighlightEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Coordinates EPUB text highlight persistence and chapter-safe navigation. */
class EpubHighlightRepository(
    private val epubHighlightDao: EpubHighlightDao,
) {
    fun observeHighlightsForBook(
        bookId: Long,
        chapterTitleProvider: (Int) -> String,
    ): Flow<List<EpubHighlightItem>> {
        return epubHighlightDao.observeHighlightsForBook(bookId).map { entities ->
            entities.map { entity ->
                EpubHighlightItem(
                    id = entity.id,
                    bookId = entity.bookId,
                    chapterIndex = entity.chapterIndex,
                    chapterTitle = chapterTitleProvider(entity.chapterIndex),
                    startOffset = entity.startOffset,
                    selectedText = entity.selectedText,
                    createdAt = entity.createdAt,
                )
            }
        }
    }

    suspend fun addHighlight(
        bookId: Long,
        chapterIndex: Int,
        startOffset: Int,
        selectedText: String,
    ): Long? = withContext(Dispatchers.IO) {
        val cleanedText = selectedText.trim()
        if (bookId <= 0L || chapterIndex < 0 || startOffset < 0 || cleanedText.isEmpty()) {
            return@withContext null
        }

        val existingInChapter = epubHighlightDao.getHighlightsInChapter(bookId, chapterIndex)
        val duplicate = existingInChapter.firstOrNull { existing ->
            existing.startOffset == startOffset && existing.selectedText.trim() == cleanedText
        }
        if (duplicate != null) {
            return@withContext duplicate.id
        }

        epubHighlightDao.insertIgnore(
            EpubHighlightEntity(
                bookId = bookId,
                chapterIndex = chapterIndex,
                startOffset = startOffset,
                selectedText = cleanedText,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteHighlight(highlightId: Long) = withContext(Dispatchers.IO) {
        epubHighlightDao.deleteById(highlightId)
    }

    fun resolveTargetChapterIndex(
        highlightChapterIndex: Int,
        totalChapters: Int,
    ): Int {
        if (totalChapters <= 0) return 0
        return highlightChapterIndex.coerceIn(0, totalChapters - 1)
    }
}
