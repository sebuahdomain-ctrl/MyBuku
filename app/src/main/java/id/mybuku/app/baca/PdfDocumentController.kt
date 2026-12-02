package id.mybuku.app.baca

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException

/** Result of opening a PDF document with Android PdfRenderer. */
sealed interface OpenPdfResult {
    data class Success(val pageCount: Int) : OpenPdfResult
    data class Error(val message: String) : OpenPdfResult
}

/**
 * Wraps [PdfRenderer] with single-page serialized access and a small LRU bitmap cache
 * suitable for low-RAM devices.
 */
class PdfDocumentController(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val renderMutex = Mutex()
    private val pageCache = LruCache<Int, Bitmap>(MAX_CACHED_PAGES)

    private var fileDescriptor: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null

    suspend fun open(uriString: String): OpenPdfResult = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            closeInternal()

            val uri = runCatching { Uri.parse(uriString) }.getOrNull()
                ?: return@withLock OpenPdfResult.Error("Alamat file PDF tidak valid")

            return@withLock try {
                val pfd = appContext.contentResolver.openFileDescriptor(uri, "r")
                    ?: return@withLock OpenPdfResult.Error("File PDF tidak bisa dibuka")

                val renderer = PdfRenderer(pfd)
                if (renderer.pageCount <= 0) {
                    renderer.close()
                    pfd.close()
                    OpenPdfResult.Error("File PDF kosong atau rusak")
                } else {
                    fileDescriptor = pfd
                    pdfRenderer = renderer
                    OpenPdfResult.Success(renderer.pageCount)
                }
            } catch (_: FileNotFoundException) {
                closeInternal()
                OpenPdfResult.Error("File PDF tidak ditemukan")
            } catch (_: SecurityException) {
                closeInternal()
                OpenPdfResult.Error("PDF terkunci password atau izin file hilang")
            } catch (_: IOException) {
                closeInternal()
                OpenPdfResult.Error("File PDF rusak atau tidak bisa dibuka")
            } catch (_: Exception) {
                closeInternal()
                OpenPdfResult.Error("File PDF tidak bisa dibuka")
            }
        }
    }

    fun getCachedPage(pageIndex: Int): Bitmap? = pageCache.get(pageIndex)

    suspend fun renderPage(
        pageIndex: Int,
        targetWidthPx: Int,
    ): Bitmap? = withContext(Dispatchers.IO) {
        pageCache.get(pageIndex)?.let { cached ->
            return@withContext cached
        }

        renderMutex.withLock {
            pageCache.get(pageIndex)?.let { cached ->
                return@withContext cached
            }

            val renderer = pdfRenderer ?: return@withLock null
            if (pageIndex < 0 || pageIndex >= renderer.pageCount) {
                return@withLock null
            }

            return@withLock try {
                renderer.openPage(pageIndex).use { page ->
                    val (width, height) = calculateRenderSize(
                        pageWidth = page.width,
                        pageHeight = page.height,
                        targetWidthPx = targetWidthPx,
                    )
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    pageCache.put(pageIndex, bitmap)
                    bitmap
                }
            } catch (_: OutOfMemoryError) {
                pageCache.evictAll()
                null
            } catch (_: Exception) {
                null
            }
        }
    }

    suspend fun close() = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            closeInternal()
        }
    }

    private fun closeInternal() {
        pageCache.evictAll()
        runCatching { pdfRenderer?.close() }
        pdfRenderer = null
        runCatching { fileDescriptor?.close() }
        fileDescriptor = null
    }

    private fun calculateRenderSize(
        pageWidth: Int,
        pageHeight: Int,
        targetWidthPx: Int,
    ): Pair<Int, Int> {
        val safePageWidth = pageWidth.coerceAtLeast(1)
        val safePageHeight = pageHeight.coerceAtLeast(1)
        val aspectRatio = safePageHeight.toFloat() / safePageWidth.toFloat()

        var width = targetWidthPx.coerceIn(MIN_RENDER_WIDTH_PX, MAX_RENDER_WIDTH_PX)
        var height = (width * aspectRatio).toInt().coerceAtLeast(1)

        if (height > MAX_RENDER_HEIGHT_PX) {
            height = MAX_RENDER_HEIGHT_PX
            width = (height / aspectRatio).toInt().coerceAtLeast(1)
        }
        return width to height
    }

    companion object {
        private const val MAX_CACHED_PAGES = 5
        private const val MIN_RENDER_WIDTH_PX = 320
        private const val MAX_RENDER_WIDTH_PX = 1440
        private const val MAX_RENDER_HEIGHT_PX = 2400
    }
}
