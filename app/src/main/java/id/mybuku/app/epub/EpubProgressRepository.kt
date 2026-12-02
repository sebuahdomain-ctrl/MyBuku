package id.mybuku.app.epub

import id.mybuku.app.data.EpubProgressDao
import id.mybuku.app.data.EpubProgressEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Restored chapter index (0-based) and scroll fraction (0f..1f) for an EPUB book. */
data class EpubSavedPosition(
    val chapterIndex: Int,
    val scrollFraction: Float,
)

/** Coordinates EPUB reading progress calculations and Room persistence. */
class EpubProgressRepository(
    private val epubProgressDao: EpubProgressDao,
) {
    fun observeProgressPercentByBookId(): Flow<Map<Long, Int>> {
        return epubProgressDao.observeAllProgress().map { items ->
            items.associate { progress ->
                progress.bookId to calculateProgressPercent(
                    chapterIndex = progress.chapterIndex,
                    totalChapters = progress.totalChapters,
                    scrollFraction = progress.scrollFraction,
                )
            }
        }
    }

    suspend fun getInitialPosition(
        bookId: Long,
        totalChapters: Int,
    ): EpubSavedPosition = withContext(Dispatchers.IO) {
        if (totalChapters <= 0) {
            return@withContext EpubSavedPosition(chapterIndex = 0, scrollFraction = 0f)
        }
        val saved = epubProgressDao.getProgressForBook(bookId)
            ?: return@withContext EpubSavedPosition(chapterIndex = 0, scrollFraction = 0f)

        if (saved.chapterIndex >= totalChapters) {
            return@withContext EpubSavedPosition(
                chapterIndex = totalChapters - 1,
                scrollFraction = 0f,
            )
        }

        EpubSavedPosition(
            chapterIndex = saved.chapterIndex.coerceIn(0, totalChapters - 1),
            scrollFraction = saved.scrollFraction.coerceIn(0f, 1f),
        )
    }

    suspend fun isSavedProgressCompleted(
        bookId: Long,
        totalChapters: Int,
    ): Boolean = withContext(Dispatchers.IO) {
        if (totalChapters <= 0) return@withContext false
        val saved = epubProgressDao.getProgressForBook(bookId) ?: return@withContext false
        if (saved.chapterIndex >= totalChapters) return@withContext false
        val clampedChapter = saved.chapterIndex.coerceIn(0, totalChapters - 1)
        val clampedScroll = saved.scrollFraction.coerceIn(0f, 1f)
        clampedChapter >= totalChapters - 1 && clampedScroll >= END_OF_CHAPTER_THRESHOLD
    }

    suspend fun saveProgress(
        bookId: Long,
        chapterIndex: Int,
        totalChapters: Int,
        scrollFraction: Float,
    ) = withContext(Dispatchers.IO) {
        if (totalChapters <= 0) return@withContext
        epubProgressDao.upsertProgress(
            EpubProgressEntity(
                bookId = bookId,
                chapterIndex = chapterIndex.coerceIn(0, totalChapters - 1),
                totalChapters = totalChapters,
                scrollFraction = scrollFraction.coerceIn(0f, 1f),
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    companion object {
        private const val END_OF_CHAPTER_THRESHOLD = 0.98f

        fun calculateProgressPercent(
            chapterIndex: Int,
            totalChapters: Int,
            scrollFraction: Float,
        ): Int {
            if (totalChapters <= 0) return 0
            val clampedChapter = chapterIndex.coerceIn(0, totalChapters - 1)
            val clampedScroll = scrollFraction.coerceIn(0f, 1f)
            if (clampedChapter == totalChapters - 1 && clampedScroll >= END_OF_CHAPTER_THRESHOLD) {
                return 100
            }
            val exactProgress = (clampedChapter.toDouble() + clampedScroll.toDouble()) / totalChapters.toDouble()
            return (exactProgress * 100.0).roundToInt().coerceIn(0, 100)
        }
    }
}
