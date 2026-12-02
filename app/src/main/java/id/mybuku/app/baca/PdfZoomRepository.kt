package id.mybuku.app.baca

import id.mybuku.app.data.BookZoomDao
import id.mybuku.app.data.BookZoomEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Coordinates persistence and retrieval of per-book PDF zoom levels. */
class PdfZoomRepository(
    private val bookZoomDao: BookZoomDao,
) {
    suspend fun getZoomScale(bookId: Long): Float = withContext(Dispatchers.IO) {
        val saved = bookZoomDao.getZoomForBook(bookId) ?: return@withContext PdfZoomController.MIN_ZOOM
        PdfZoomController.clampZoom(saved.zoomScale)
    }

    suspend fun saveZoomScale(
        bookId: Long,
        zoomScale: Float,
    ) = withContext(Dispatchers.IO) {
        bookZoomDao.upsertZoom(
            BookZoomEntity(
                bookId = bookId,
                zoomScale = PdfZoomController.clampZoom(zoomScale),
            ),
        )
    }
}
