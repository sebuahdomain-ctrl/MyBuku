package id.mybuku.app.progres

import id.mybuku.app.data.ReadingProgressDao
import id.mybuku.app.data.ReadingProgressEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Coordinates reading progress calculations and persistence for PDF books. */
class ReadingProgressRepository(
    private val readingProgressDao: ReadingProgressDao,
) {
    fun observeProgressPercentByBookId(): Flow<Map<Long, Int>> {
        return readingProgressDao.observeAllProgress().map { items ->
            items.associate { progress ->
                progress.bookId to calculateProgressPercent(
                    lastPage = progress.lastPage,
                    totalPages = progress.totalPages,
                )
            }
        }
    }

    suspend fun getInitialPageIndex(
        bookId: Long,
        totalPages: Int,
    ): Int = withContext(Dispatchers.IO) {
        if (totalPages <= 0) return@withContext 0
        val saved = readingProgressDao.getProgressForBook(bookId) ?: return@withContext 0
        val clampedPage = saved.lastPage.coerceIn(1, totalPages)
        clampedPage - 1
    }

    suspend fun isSavedProgressCompleted(
        bookId: Long,
        totalPages: Int,
    ): Boolean = withContext(Dispatchers.IO) {
        if (totalPages <= 0) return@withContext false
        val saved = readingProgressDao.getProgressForBook(bookId) ?: return@withContext false
        saved.lastPage >= totalPages
    }

    suspend fun saveProgress(
        bookId: Long,
        pageIndex: Int,
        totalPages: Int,
    ) = withContext(Dispatchers.IO) {
        if (totalPages <= 0) return@withContext
        val pageNumber = (pageIndex + 1).coerceIn(1, totalPages)
        readingProgressDao.upsertProgress(
            ReadingProgressEntity(
                bookId = bookId,
                lastPage = pageNumber,
                totalPages = totalPages,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    companion object {
        fun calculateProgressPercent(
            lastPage: Int,
            totalPages: Int,
        ): Int {
            if (totalPages <= 0) return 0
            val clampedPage = lastPage.coerceIn(1, totalPages)
            if (clampedPage >= totalPages) return 100
            return ((clampedPage.toDouble() / totalPages.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        }
    }
}
