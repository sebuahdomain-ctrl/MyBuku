package id.mybuku.app.cadangan

import android.util.JsonWriter
import id.mybuku.app.data.BackupDao
import java.io.BufferedWriter
import java.io.OutputStream
import java.io.OutputStreamWriter

/** Streams all app data as JSON text. Reads the database page by page so memory stays small. */
internal class BackupWriter(
    private val backupDao: BackupDao,
) {
    /** Writes the backup to [output] (closed when done) and returns the number of books written. */
    suspend fun write(output: OutputStream, exportedAtMillis: Long): Int {
        var bookCount = 0
        JsonWriter(BufferedWriter(OutputStreamWriter(output, Charsets.UTF_8))).use { w ->
            w.setIndent("  ")
            w.beginObject()
            w.name(BackupFormat.KEY_APP).value(BackupFormat.APP_NAME)
            w.name(BackupFormat.KEY_VERSION).value(BackupFormat.CURRENT_VERSION.toLong())
            w.name(BackupFormat.KEY_EXPORTED_AT).value(exportedAtMillis)

            w.name(BackupFormat.KEY_BOOKS).beginArray()
            var afterBookId = Long.MIN_VALUE
            while (true) {
                val page = backupDao.getBooksPage(afterBookId, BackupFormat.PAGE_SIZE)
                if (page.isEmpty()) break
                val statusByBookId = backupDao.getStatusesForBooks(page.map { it.id })
                    .associate { it.bookId to it.status }
                for (book in page) {
                    w.beginObject()
                    w.name(BackupFormat.BOOK_ID).value(book.id)
                    w.name(BackupFormat.BOOK_URI).value(book.uri)
                    w.name(BackupFormat.BOOK_NAME).value(book.displayName)
                    w.name(BackupFormat.BOOK_TYPE).value(book.type.name)
                    w.name(BackupFormat.BOOK_ADDED_AT).value(book.addedAt)
                    val status = statusByBookId[book.id]
                    if (status != null) {
                        w.name(BackupFormat.BOOK_STATUS).value(status.name)
                    }
                    w.endObject()
                }
                bookCount += page.size
                afterBookId = page.last().id
                if (page.size < BackupFormat.PAGE_SIZE) break
            }
            w.endArray()

            w.name(BackupFormat.KEY_PDF_PROGRESS).beginArray()
            var afterPdfProgress = Long.MIN_VALUE
            while (true) {
                val page = backupDao.getPdfProgressPage(afterPdfProgress, BackupFormat.PAGE_SIZE)
                if (page.isEmpty()) break
                for (item in page) {
                    w.beginObject()
                    w.name(BackupFormat.REF_BOOK_ID).value(item.bookId)
                    w.name(BackupFormat.PDF_LAST_PAGE).value(item.lastPage.toLong())
                    w.name(BackupFormat.PDF_TOTAL_PAGES).value(item.totalPages.toLong())
                    w.name(BackupFormat.UPDATED_AT).value(item.updatedAt)
                    w.endObject()
                }
                afterPdfProgress = page.last().bookId
                if (page.size < BackupFormat.PAGE_SIZE) break
            }
            w.endArray()

            w.name(BackupFormat.KEY_EPUB_PROGRESS).beginArray()
            var afterEpubProgress = Long.MIN_VALUE
            while (true) {
                val page = backupDao.getEpubProgressPage(afterEpubProgress, BackupFormat.PAGE_SIZE)
                if (page.isEmpty()) break
                for (item in page) {
                    w.beginObject()
                    w.name(BackupFormat.REF_BOOK_ID).value(item.bookId)
                    w.name(BackupFormat.EPUB_CHAPTER).value(item.chapterIndex.toLong())
                    w.name(BackupFormat.EPUB_TOTAL_CHAPTERS).value(item.totalChapters.toLong())
                    w.name(BackupFormat.EPUB_SCROLL).value(item.scrollFraction.toDouble())
                    w.name(BackupFormat.UPDATED_AT).value(item.updatedAt)
                    w.endObject()
                }
                afterEpubProgress = page.last().bookId
                if (page.size < BackupFormat.PAGE_SIZE) break
            }
            w.endArray()

            w.name(BackupFormat.KEY_PDF_BOOKMARKS).beginArray()
            var afterPdfBookmark = Long.MIN_VALUE
            while (true) {
                val page = backupDao.getPdfBookmarksPage(afterPdfBookmark, BackupFormat.PAGE_SIZE)
                if (page.isEmpty()) break
                for (item in page) {
                    w.beginObject()
                    w.name(BackupFormat.REF_BOOK_ID).value(item.bookId)
                    w.name(BackupFormat.PDF_BOOKMARK_PAGE).value(item.pageNumber.toLong())
                    w.name(BackupFormat.CREATED_AT).value(item.createdAt)
                    w.endObject()
                }
                afterPdfBookmark = page.last().id
                if (page.size < BackupFormat.PAGE_SIZE) break
            }
            w.endArray()

            w.name(BackupFormat.KEY_EPUB_BOOKMARKS).beginArray()
            var afterEpubBookmark = Long.MIN_VALUE
            while (true) {
                val page = backupDao.getEpubBookmarksPage(afterEpubBookmark, BackupFormat.PAGE_SIZE)
                if (page.isEmpty()) break
                for (item in page) {
                    w.beginObject()
                    w.name(BackupFormat.REF_BOOK_ID).value(item.bookId)
                    w.name(BackupFormat.EPUB_CHAPTER).value(item.chapterIndex.toLong())
                    w.name(BackupFormat.EPUB_SCROLL).value(item.scrollFraction.toDouble())
                    w.name(BackupFormat.CREATED_AT).value(item.createdAt)
                    w.endObject()
                }
                afterEpubBookmark = page.last().id
                if (page.size < BackupFormat.PAGE_SIZE) break
            }
            w.endArray()

            w.name(BackupFormat.KEY_EPUB_HIGHLIGHTS).beginArray()
            var afterEpubHighlight = Long.MIN_VALUE
            while (true) {
                val page = backupDao.getEpubHighlightsPage(afterEpubHighlight, BackupFormat.PAGE_SIZE)
                if (page.isEmpty()) break
                for (item in page) {
                    w.beginObject()
                    w.name(BackupFormat.REF_BOOK_ID).value(item.bookId)
                    w.name(BackupFormat.EPUB_CHAPTER).value(item.chapterIndex.toLong())
                    w.name(BackupFormat.HIGHLIGHT_START_OFFSET).value(item.startOffset.toLong())
                    w.name(BackupFormat.HIGHLIGHT_TEXT).value(item.selectedText)
                    w.name(BackupFormat.CREATED_AT).value(item.createdAt)
                    w.endObject()
                }
                afterEpubHighlight = page.last().id
                if (page.size < BackupFormat.PAGE_SIZE) break
            }
            w.endArray()

            w.name(BackupFormat.KEY_READING_TIME).beginArray()
            var afterDate = ""
            while (true) {
                val page = backupDao.getReadingTimePage(afterDate, BackupFormat.PAGE_SIZE)
                if (page.isEmpty()) break
                for (item in page) {
                    w.beginObject()
                    w.name(BackupFormat.TIME_DATE).value(item.date)
                    w.name(BackupFormat.TIME_SECONDS).value(item.seconds)
                    w.endObject()
                }
                afterDate = page.last().date
                if (page.size < BackupFormat.PAGE_SIZE) break
            }
            w.endArray()

            w.endObject()
        }
        return bookCount
    }
}
