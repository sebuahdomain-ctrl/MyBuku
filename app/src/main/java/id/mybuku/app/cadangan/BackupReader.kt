package id.mybuku.app.cadangan

import android.util.JsonReader
import android.util.JsonToken
import id.mybuku.app.data.BookEntity
import id.mybuku.app.data.BookStatus
import id.mybuku.app.data.BookType
import id.mybuku.app.data.BookmarkEntity
import id.mybuku.app.data.EpubBookmarkEntity
import id.mybuku.app.data.EpubHighlightEntity
import id.mybuku.app.data.EpubProgressEntity
import id.mybuku.app.data.ReadingProgressEntity
import id.mybuku.app.data.ReadingTimeEntity
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader

/** Receives records one by one while a backup file is being read. */
internal interface BackupSink {
    suspend fun onBook(book: BookEntity, status: BookStatus?)
    suspend fun onPdfProgress(item: ReadingProgressEntity)
    suspend fun onEpubProgress(item: EpubProgressEntity)
    suspend fun onPdfBookmark(item: BookmarkEntity)
    suspend fun onEpubBookmark(item: EpubBookmarkEntity)
    suspend fun onEpubHighlight(item: EpubHighlightEntity)
    suspend fun onReadingTime(item: ReadingTimeEntity)
    suspend fun onEnd()
}

/** Sink that only checks the file (used for the dry run before anything is written). */
internal object ValidateOnlySink : BackupSink {
    override suspend fun onBook(book: BookEntity, status: BookStatus?) = Unit
    override suspend fun onPdfProgress(item: ReadingProgressEntity) = Unit
    override suspend fun onEpubProgress(item: EpubProgressEntity) = Unit
    override suspend fun onPdfBookmark(item: BookmarkEntity) = Unit
    override suspend fun onEpubBookmark(item: EpubBookmarkEntity) = Unit
    override suspend fun onEpubHighlight(item: EpubHighlightEntity) = Unit
    override suspend fun onReadingTime(item: ReadingTimeEntity) = Unit
    override suspend fun onEnd() = Unit
}

/**
 * Streams a backup file and checks it strictly. Any problem becomes a [BackupException].
 * Rules: header first, book ids unique and positive, every other record points to a book that appeared earlier in the file.
 * Unknown keys are skipped so newer files with extra data of the same format version still load.
 */
internal class BackupReader {
    private val bookIds = HashSet<Long>()
    private val bookUris = HashSet<String>()

    /** Reads [input] (closed when done), feeds [sink], and returns the number of books found. */
    suspend fun read(input: InputStream, sink: BackupSink): Int {
        bookIds.clear()
        bookUris.clear()
        try {
            JsonReader(BufferedReader(InputStreamReader(input, Charsets.UTF_8))).use { reader ->
                readRoot(reader, sink)
            }
        } catch (e: BackupException) {
            throw e
        } catch (_: IOException) {
            throw BackupException.invalid()
        } catch (_: IllegalStateException) {
            throw BackupException.invalid()
        } catch (_: NumberFormatException) {
            throw BackupException.invalid()
        }
        return bookIds.size
    }

    private suspend fun readRoot(reader: JsonReader, sink: BackupSink) {
        var appName: String? = null
        var version: Int? = null
        var sawBooks = false

        reader.beginObject()
        while (reader.hasNext()) {
            when (val name = reader.nextName()) {
                BackupFormat.KEY_APP -> appName = reader.nextString()
                BackupFormat.KEY_VERSION -> {
                    version = reader.nextInt()
                    if (version > BackupFormat.CURRENT_VERSION && appName == BackupFormat.APP_NAME) {
                        throw BackupException(BackupException.MESSAGE_TOO_NEW)
                    }
                }

                BackupFormat.KEY_BOOKS,
                BackupFormat.KEY_PDF_PROGRESS,
                BackupFormat.KEY_EPUB_PROGRESS,
                BackupFormat.KEY_PDF_BOOKMARKS,
                BackupFormat.KEY_EPUB_BOOKMARKS,
                BackupFormat.KEY_EPUB_HIGHLIGHTS,
                BackupFormat.KEY_READING_TIME,
                -> {
                    requireHeader(appName, version)
                    if (name == BackupFormat.KEY_BOOKS) sawBooks = true
                    readArray(reader, name, sink)
                }

                else -> reader.skipValue()
            }
        }
        reader.endObject()

        requireHeader(appName, version)
        if (!sawBooks) throw BackupException.invalid()
        if (reader.peek() != JsonToken.END_DOCUMENT) throw BackupException.invalid()
        sink.onEnd()
    }

    private fun requireHeader(appName: String?, version: Int?) {
        if (appName != BackupFormat.APP_NAME || version == null || version < 1) {
            throw BackupException.invalid()
        }
        if (version > BackupFormat.CURRENT_VERSION) {
            throw BackupException(BackupException.MESSAGE_TOO_NEW)
        }
    }

    private suspend fun readArray(reader: JsonReader, key: String, sink: BackupSink) {
        reader.beginArray()
        while (reader.hasNext()) {
            when (key) {
                BackupFormat.KEY_BOOKS -> readBook(reader, sink)
                BackupFormat.KEY_PDF_PROGRESS -> readPdfProgress(reader, sink)
                BackupFormat.KEY_EPUB_PROGRESS -> readEpubProgress(reader, sink)
                BackupFormat.KEY_PDF_BOOKMARKS -> readPdfBookmark(reader, sink)
                BackupFormat.KEY_EPUB_BOOKMARKS -> readEpubBookmark(reader, sink)
                BackupFormat.KEY_EPUB_HIGHLIGHTS -> readEpubHighlight(reader, sink)
                BackupFormat.KEY_READING_TIME -> readReadingTime(reader, sink)
            }
        }
        reader.endArray()
    }

    private suspend fun readBook(reader: JsonReader, sink: BackupSink) {
        var id: Long? = null
        var uri: String? = null
        var name: String? = null
        var type: String? = null
        var addedAt: Long? = null
        var status: String? = null

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                BackupFormat.BOOK_ID -> id = reader.nextLong()
                BackupFormat.BOOK_URI -> uri = reader.nextString()
                BackupFormat.BOOK_NAME -> name = reader.nextString()
                BackupFormat.BOOK_TYPE -> type = reader.nextString()
                BackupFormat.BOOK_ADDED_AT -> addedAt = reader.nextLong()
                BackupFormat.BOOK_STATUS -> {
                    if (reader.peek() == JsonToken.NULL) reader.nextNull() else status = reader.nextString()
                }

                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (id == null || id <= 0L || uri.isNullOrBlank() || name.isNullOrBlank() || addedAt == null) {
            throw BackupException.invalid()
        }
        val bookType = runCatching { BookType.valueOf(type.orEmpty()) }.getOrNull()
            ?: throw BackupException.invalid()
        val bookStatus = status?.let { statusText ->
            runCatching { BookStatus.valueOf(statusText) }.getOrNull() ?: throw BackupException.invalid()
        }
        if (!bookIds.add(id) || !bookUris.add(uri)) throw BackupException.invalid()

        sink.onBook(
            BookEntity(
                id = id,
                uri = uri,
                displayName = name,
                type = bookType,
                addedAt = addedAt,
                isMissing = false,
            ),
            bookStatus,
        )
    }

    private suspend fun readPdfProgress(reader: JsonReader, sink: BackupSink) {
        var bookId: Long? = null
        var lastPage: Int? = null
        var totalPages: Int? = null
        var updatedAt: Long? = null

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                BackupFormat.REF_BOOK_ID -> bookId = reader.nextLong()
                BackupFormat.PDF_LAST_PAGE -> lastPage = reader.nextInt()
                BackupFormat.PDF_TOTAL_PAGES -> totalPages = reader.nextInt()
                BackupFormat.UPDATED_AT -> updatedAt = reader.nextLong()
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (bookId == null || lastPage == null || totalPages == null || updatedAt == null) {
            throw BackupException.invalid()
        }
        requireKnownBook(bookId)
        sink.onPdfProgress(ReadingProgressEntity(bookId, lastPage, totalPages, updatedAt))
    }

    private suspend fun readEpubProgress(reader: JsonReader, sink: BackupSink) {
        var bookId: Long? = null
        var chapter: Int? = null
        var totalChapters: Int? = null
        var scroll: Float? = null
        var updatedAt: Long? = null

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                BackupFormat.REF_BOOK_ID -> bookId = reader.nextLong()
                BackupFormat.EPUB_CHAPTER -> chapter = reader.nextInt()
                BackupFormat.EPUB_TOTAL_CHAPTERS -> totalChapters = reader.nextInt()
                BackupFormat.EPUB_SCROLL -> scroll = reader.nextDouble().toFloat()
                BackupFormat.UPDATED_AT -> updatedAt = reader.nextLong()
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (bookId == null || chapter == null || totalChapters == null || scroll == null || updatedAt == null) {
            throw BackupException.invalid()
        }
        requireKnownBook(bookId)
        sink.onEpubProgress(EpubProgressEntity(bookId, chapter, totalChapters, scroll, updatedAt))
    }

    private suspend fun readPdfBookmark(reader: JsonReader, sink: BackupSink) {
        var bookId: Long? = null
        var page: Int? = null
        var createdAt: Long? = null

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                BackupFormat.REF_BOOK_ID -> bookId = reader.nextLong()
                BackupFormat.PDF_BOOKMARK_PAGE -> page = reader.nextInt()
                BackupFormat.CREATED_AT -> createdAt = reader.nextLong()
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (bookId == null || page == null || createdAt == null) throw BackupException.invalid()
        requireKnownBook(bookId)
        sink.onPdfBookmark(BookmarkEntity(id = 0, bookId = bookId, pageNumber = page, createdAt = createdAt))
    }

    private suspend fun readEpubBookmark(reader: JsonReader, sink: BackupSink) {
        var bookId: Long? = null
        var chapter: Int? = null
        var scroll: Float? = null
        var createdAt: Long? = null

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                BackupFormat.REF_BOOK_ID -> bookId = reader.nextLong()
                BackupFormat.EPUB_CHAPTER -> chapter = reader.nextInt()
                BackupFormat.EPUB_SCROLL -> scroll = reader.nextDouble().toFloat()
                BackupFormat.CREATED_AT -> createdAt = reader.nextLong()
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (bookId == null || chapter == null || scroll == null || createdAt == null) {
            throw BackupException.invalid()
        }
        requireKnownBook(bookId)
        sink.onEpubBookmark(
            EpubBookmarkEntity(
                id = 0,
                bookId = bookId,
                chapterIndex = chapter,
                scrollFraction = scroll,
                createdAt = createdAt,
            ),
        )
    }

    private suspend fun readEpubHighlight(reader: JsonReader, sink: BackupSink) {
        var bookId: Long? = null
        var chapter: Int? = null
        var startOffset: Int? = null
        var selectedText: String? = null
        var createdAt: Long? = null

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                BackupFormat.REF_BOOK_ID -> bookId = reader.nextLong()
                BackupFormat.EPUB_CHAPTER -> chapter = reader.nextInt()
                BackupFormat.HIGHLIGHT_START_OFFSET -> startOffset = reader.nextInt()
                BackupFormat.HIGHLIGHT_TEXT -> selectedText = reader.nextString()
                BackupFormat.CREATED_AT -> createdAt = reader.nextLong()
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (
            bookId == null ||
            chapter == null ||
            chapter < 0 ||
            startOffset == null ||
            startOffset < 0 ||
            selectedText.isNullOrBlank() ||
            createdAt == null
        ) {
            throw BackupException.invalid()
        }
        requireKnownBook(bookId)
        sink.onEpubHighlight(
            EpubHighlightEntity(
                id = 0,
                bookId = bookId,
                chapterIndex = chapter,
                startOffset = startOffset,
                selectedText = selectedText,
                createdAt = createdAt,
            ),
        )
    }

    private suspend fun readReadingTime(reader: JsonReader, sink: BackupSink) {
        var date: String? = null
        var seconds: Long? = null

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                BackupFormat.TIME_DATE -> date = reader.nextString()
                BackupFormat.TIME_SECONDS -> seconds = reader.nextLong()
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (date.isNullOrBlank() || seconds == null || seconds < 0L) throw BackupException.invalid()
        sink.onReadingTime(ReadingTimeEntity(date = date, seconds = seconds))
    }

    private fun requireKnownBook(bookId: Long) {
        if (bookId !in bookIds) throw BackupException.invalid()
    }
}
