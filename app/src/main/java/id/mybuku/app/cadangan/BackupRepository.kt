package id.mybuku.app.cadangan

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.room.withTransaction
import id.mybuku.app.data.BackupDao
import id.mybuku.app.data.BookEntity
import id.mybuku.app.data.BookRepository
import id.mybuku.app.data.BookStatus
import id.mybuku.app.data.BookStatusEntity
import id.mybuku.app.data.BookmarkEntity
import id.mybuku.app.data.EpubBookmarkEntity
import id.mybuku.app.data.EpubHighlightEntity
import id.mybuku.app.data.EpubProgressEntity
import id.mybuku.app.data.MyBukuDatabase
import id.mybuku.app.data.ReadingProgressEntity
import id.mybuku.app.data.ReadingTimeEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream

/** Result of exporting the backup file. */
sealed interface ExportOutcome {
    data class Success(val bookCount: Int) : ExportOutcome
    data class Failure(val message: String) : ExportOutcome
}

/** Result of restoring data from a backup file. */
sealed interface ImportOutcome {
    data class Success(val bookCount: Int) : ImportOutcome
    data class Failure(val message: String) : ImportOutcome
}

/**
 * Exports all data to one JSON file and restores it. Import is all-or-nothing:
 * the file is fully checked first, then everything is replaced inside a single database transaction.
 */
class BackupRepository(
    context: Context,
    private val database: MyBukuDatabase,
    private val backupDao: BackupDao,
    private val bookRepository: BookRepository,
) {
    private val appContext = context.applicationContext

    suspend fun exportTo(uri: Uri): ExportOutcome = withContext(Dispatchers.IO) {
        try {
            val output = appContext.contentResolver.openOutputStream(uri, "wt")
                ?: return@withContext ExportOutcome.Failure("File tujuan tidak bisa ditulis")
            val bookCount = BackupWriter(backupDao).write(output, System.currentTimeMillis())
            ExportOutcome.Success(bookCount)
        } catch (e: CancellationException) {
            deleteHalfWrittenFile(uri)
            throw e
        } catch (_: Exception) {
            deleteHalfWrittenFile(uri)
            ExportOutcome.Failure("Ekspor gagal. Coba lagi atau pilih tempat lain.")
        }
    }

    suspend fun importFrom(uri: Uri): ImportOutcome = withContext(Dispatchers.IO) {
        try {
            // Pass 1: read the whole file without touching the database.
            val bookCount = BackupReader().read(openInput(uri), ValidateOnlySink)

            // Pass 2: replace everything in one transaction. Any error rolls all changes back.
            database.withTransaction {
                backupDao.deleteAllPdfProgress()
                backupDao.deleteAllEpubProgress()
                backupDao.deleteAllPdfBookmarks()
                backupDao.deleteAllEpubBookmarks()
                backupDao.deleteAllEpubHighlights()
                backupDao.deleteAllStatuses()
                backupDao.deleteAllZoom()
                backupDao.deleteAllReadingTime()
                backupDao.deleteAllBooks()
                BackupReader().read(openInput(uri), InsertSink(backupDao))
            }

            // Mark books whose files cannot be opened on this phone as "file tidak ditemukan".
            runCatching { bookRepository.verifySavedBooksAccessibility() }
            ImportOutcome.Success(bookCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: BackupException) {
            ImportOutcome.Failure(e.userMessage)
        } catch (_: Exception) {
            ImportOutcome.Failure("Impor gagal. Data yang ada tidak berubah.")
        }
    }

    private fun openInput(uri: Uri): InputStream {
        val stream = try {
            appContext.contentResolver.openInputStream(uri)
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
        return stream ?: throw BackupException(BackupException.MESSAGE_CANNOT_OPEN)
    }

    private fun deleteHalfWrittenFile(uri: Uri) {
        runCatching { DocumentsContract.deleteDocument(appContext.contentResolver, uri) }
    }
}

/** Inserts records in small batches. Books are always flushed before records that point to them. */
private class InsertSink(
    private val dao: BackupDao,
) : BackupSink {
    private val books = ArrayList<BookEntity>()
    private val statuses = ArrayList<BookStatusEntity>()
    private val pdfProgress = ArrayList<ReadingProgressEntity>()
    private val epubProgress = ArrayList<EpubProgressEntity>()
    private val pdfBookmarks = ArrayList<BookmarkEntity>()
    private val epubBookmarks = ArrayList<EpubBookmarkEntity>()
    private val epubHighlights = ArrayList<EpubHighlightEntity>()
    private val readingTime = ArrayList<ReadingTimeEntity>()
    private var pending = 0

    override suspend fun onBook(book: BookEntity, status: BookStatus?) {
        books.add(book)
        if (status != null) statuses.add(BookStatusEntity(bookId = book.id, status = status))
        countAndFlush()
    }

    override suspend fun onPdfProgress(item: ReadingProgressEntity) {
        pdfProgress.add(item)
        countAndFlush()
    }

    override suspend fun onEpubProgress(item: EpubProgressEntity) {
        epubProgress.add(item)
        countAndFlush()
    }

    override suspend fun onPdfBookmark(item: BookmarkEntity) {
        pdfBookmarks.add(item)
        countAndFlush()
    }

    override suspend fun onEpubBookmark(item: EpubBookmarkEntity) {
        epubBookmarks.add(item)
        countAndFlush()
    }

    override suspend fun onEpubHighlight(item: EpubHighlightEntity) {
        epubHighlights.add(item)
        countAndFlush()
    }

    override suspend fun onReadingTime(item: ReadingTimeEntity) {
        readingTime.add(item)
        countAndFlush()
    }

    override suspend fun onEnd() {
        flush()
    }

    private suspend fun countAndFlush() {
        pending++
        if (pending >= BackupFormat.PAGE_SIZE) flush()
    }

    private suspend fun flush() {
        if (books.isNotEmpty()) dao.insertBooks(books.toList())
        if (statuses.isNotEmpty()) dao.insertStatuses(statuses.toList())
        if (pdfProgress.isNotEmpty()) dao.insertPdfProgress(pdfProgress.toList())
        if (epubProgress.isNotEmpty()) dao.insertEpubProgress(epubProgress.toList())
        if (pdfBookmarks.isNotEmpty()) dao.insertPdfBookmarks(pdfBookmarks.toList())
        if (epubBookmarks.isNotEmpty()) dao.insertEpubBookmarks(epubBookmarks.toList())
        if (epubHighlights.isNotEmpty()) dao.insertEpubHighlights(epubHighlights.toList())
        if (readingTime.isNotEmpty()) dao.insertReadingTime(readingTime.toList())
        books.clear()
        statuses.clear()
        pdfProgress.clear()
        epubProgress.clear()
        pdfBookmarks.clear()
        epubBookmarks.clear()
        epubHighlights.clear()
        readingTime.clear()
        pending = 0
    }
}
