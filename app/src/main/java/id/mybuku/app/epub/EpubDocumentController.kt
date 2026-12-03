package id.mybuku.app.epub

import android.content.Context
import id.mybuku.app.pengaturan.ReaderTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.nio.charset.Charset

/** Result of opening an EPUB document from a SAF Uri. */
sealed interface OpenEpubResult {
    data class Success(
        val bookTitle: String,
        val chapterCount: Int,
    ) : OpenEpubResult

    data class Error(
        val message: String,
    ) : OpenEpubResult
}

/** Prepared chapter HTML ready for WebView rendering without keeping other chapters in memory. */
data class EpubChapterContent(
    val chapterIndex: Int,
    val baseUrl: String,
    val html: String,
)

/** Resource stream served locally to WebView for images, styles, and fonts inside the EPUB. */
data class EpubResourceStream(
    val mimeType: String,
    val stream: InputStream,
)

/** Opens an EPUB directly from its SAF Uri, loads one chapter at a time, and frees memory on close. */
class EpubDocumentController(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val stateLock = Any()

    @Volatile
    private var activeArchive: EpubZipArchive? = null

    @Volatile
    private var chapters: List<EpubChapterEntry> = emptyList()

    suspend fun open(
        uriString: String,
        fallbackTitle: String,
    ): OpenEpubResult = withContext(Dispatchers.IO) {
        closeInternal()
        try {
            val archive = EpubZipArchive.open(appContext, uriString)
            val parsed = EpubPackageParser.parse(archive)
            synchronized(stateLock) {
                activeArchive = archive
                chapters = parsed.chapters
            }
            val displayTitle = parsed.title?.trim().orEmpty().ifEmpty { fallbackTitle }
            OpenEpubResult.Success(
                bookTitle = displayTitle,
                chapterCount = parsed.chapters.size,
            )
        } catch (exception: EpubOpenException) {
            closeInternal()
            OpenEpubResult.Error(exception.userMessage)
        } catch (_: Throwable) {
            closeInternal()
            OpenEpubResult.Error(EpubZipArchive.ERROR_CORRUPT)
        }
    }

    suspend fun loadChapterHtml(
        chapterIndex: Int,
        theme: ReaderTheme,
    ): EpubChapterContent? = withContext(Dispatchers.IO) {
        val archive: EpubZipArchive
        val chapter: EpubChapterEntry
        synchronized(stateLock) {
            archive = activeArchive ?: return@withContext null
            chapter = chapters.getOrNull(chapterIndex) ?: return@withContext null
        }

        val bytes = try {
            archive.readEntryBytes(chapter.zipPath, maxBytes = MAX_CHAPTER_BYTES)
        } catch (_: EpubOpenException) {
            null
        } ?: return@withContext null

        val rawHtml = decodeHtmlBytes(bytes)
        val processedHtml = EpubHtmlProcessor.prepareChapterHtml(
            rawHtml = rawHtml,
            theme = theme,
        )
        EpubChapterContent(
            chapterIndex = chapterIndex,
            baseUrl = EpubHtmlProcessor.buildChapterBaseUrl(chapter.zipPath),
            html = processedHtml,
        )
    }

    fun openResourceStream(requestPath: String): EpubResourceStream? {
        val archive = activeArchive ?: return null
        val normalizedPath = EpubPackageParser.normalizeZipPath("", requestPath)
        if (normalizedPath.isEmpty()) return null
        val resolvedPath = archive.resolveExistingPath(normalizedPath) ?: return null
        val stream = runCatching { archive.openEntryStream(resolvedPath) }.getOrNull() ?: return null
        return EpubResourceStream(
            mimeType = EpubHtmlProcessor.guessMimeType(resolvedPath),
            stream = stream,
        )
    }

    fun getChapterTitle(chapterIndex: Int): String {
        val chapter = synchronized(stateLock) {
            chapters.getOrNull(chapterIndex)
        }
        return chapter?.title ?: "Bab ${chapterIndex + 1}"
    }

    fun getChapterSnapshot(): List<EpubChapterEntry> {
        return synchronized(stateLock) {
            chapters.toList()
        }
    }

    suspend fun loadChapterRawHtml(chapterIndex: Int): String? = withContext(Dispatchers.IO) {
        val archive: EpubZipArchive
        val chapter: EpubChapterEntry
        synchronized(stateLock) {
            archive = activeArchive ?: return@withContext null
            chapter = chapters.getOrNull(chapterIndex) ?: return@withContext null
        }
        val bytes = try {
            archive.readEntryBytes(chapter.zipPath, maxBytes = MAX_CHAPTER_BYTES)
        } catch (_: EpubOpenException) {
            null
        } ?: return@withContext null
        decodeHtmlBytes(bytes)
    }

    suspend fun close() = withContext(Dispatchers.IO) {
        closeInternal()
    }

    private fun closeInternal() {
        val oldArchive: EpubZipArchive?
        synchronized(stateLock) {
            oldArchive = activeArchive
            activeArchive = null
            chapters = emptyList()
        }
        oldArchive?.close()
    }

    private fun decodeHtmlBytes(bytes: ByteArray): String {
        if (bytes.size >= 2) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if (b0 == 0xFE && b1 == 0xFF) {
                return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            }
            if (b0 == 0xFF && b1 == 0xFE) {
                return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            }
            if (bytes.size >= 3 && b0 == 0xEF && b1 == 0xBB && (bytes[2].toInt() and 0xFF) == 0xBF) {
                return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            }
        }
        val asciiHeader = String(bytes, 0, minOf(bytes.size, 512), Charsets.ISO_8859_1)
        val charsetMatch = CHARSET_REGEX.find(asciiHeader)
        val charsetName = charsetMatch?.groupValues?.getOrNull(1)?.trim()
        val charset = if (!charsetName.isNullOrEmpty()) {
            runCatching { Charset.forName(charsetName) }.getOrDefault(Charsets.UTF_8)
        } else {
            Charsets.UTF_8
        }
        return String(bytes, charset)
    }

    companion object {
        private const val MAX_CHAPTER_BYTES = 8 * 1024 * 1024
        private val CHARSET_REGEX = Regex("(?i)charset\\s*=\\s*[\"']?([A-Za-z0-9_\\-]+)")
    }
}
