package id.mybuku.app.rak

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import id.mybuku.app.data.BookEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Collections

/** Cover picture and author name of one book, as shown on the Rak cards. */
class BookMeta(
    val uri: String,
    val author: String?,
    val cover: Bitmap?,
)

/**
 * Keeps the cover picture and author name of each book.
 * Read from the book file once, then saved in the app's own files (folder "sampul") and in memory.
 * Nothing here touches the database, and the original book files are never changed.
 */
object BookMetaStore {
    private const val FOLDER = "sampul"
    private const val MEMORY_BYTES = 24 * 1024 * 1024

    private val memory = object : LruCache<Long, BookMeta>(MEMORY_BYTES) {
        override fun sizeOf(key: Long, value: BookMeta): Int {
            return (value.cover?.byteCount ?: 0) + 256
        }
    }

    // Books that could not be read in this app session. They are tried again next time the app starts.
    private val failedIds: MutableSet<Long> = Collections.synchronizedSet(HashSet<Long>())

    // Only one book is read at a time, so many books on the screen do not open many files together.
    private val extractLock = Mutex()

    /** What is already in memory for this book, or null. Safe to call on the main thread. */
    fun peek(book: BookEntity): BookMeta? {
        val cached = memory.get(book.id) ?: return null
        return if (cached.uri == book.uri) cached else null
    }

    /** Finds the cover and author of a book: memory, then saved files, then the book file itself. */
    suspend fun load(context: Context, book: BookEntity): BookMeta? = withContext(Dispatchers.IO) {
        peek(book)?.let { return@withContext it }
        readFromDisk(context, book)?.let { found ->
            memory.put(book.id, found)
            return@withContext found
        }
        if (book.isMissing || failedIds.contains(book.id)) return@withContext null

        extractLock.withLock {
            peek(book)?.let { return@withLock it }
            readFromDisk(context, book)?.let { found ->
                memory.put(book.id, found)
                return@withLock found
            }
            try {
                val extracted = BookMetaExtractor.extract(context, book)
                val meta = BookMeta(book.uri, extracted.author, extracted.cover)
                writeToDisk(context, book.id, meta)
                memory.put(book.id, meta)
                meta
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                failedIds.add(book.id)
                null
            }
        }
    }

    private fun folder(context: Context): File = File(context.filesDir, FOLDER)

    private fun readFromDisk(context: Context, book: BookEntity): BookMeta? {
        return try {
            val dir = folder(context)
            val metaFile = File(dir, "${book.id}.meta")
            if (!metaFile.exists()) return null
            val lines = metaFile.readLines()
            if (lines.firstOrNull() != book.uri) return null
            val author = lines.getOrNull(1)?.trim()?.ifEmpty { null }
            val coverFile = File(dir, "${book.id}.jpg")
            val cover = if (coverFile.exists()) BitmapFactory.decodeFile(coverFile.absolutePath) else null
            BookMeta(book.uri, author, cover)
        } catch (_: Exception) {
            null
        }
    }

    private fun writeToDisk(context: Context, id: Long, meta: BookMeta) {
        runCatching {
            val dir = folder(context)
            dir.mkdirs()

            val coverFile = File(dir, "$id.jpg")
            val cover = meta.cover
            if (cover != null) {
                val temp = File(dir, "$id.jpg.tmp")
                temp.outputStream().use { out ->
                    cover.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
                if (!temp.renameTo(coverFile)) {
                    coverFile.delete()
                    temp.renameTo(coverFile)
                }
            } else {
                coverFile.delete()
            }

            // The .meta file is written last: its presence means this book has been read.
            val metaFile = File(dir, "$id.meta")
            val metaTemp = File(dir, "$id.meta.tmp")
            metaTemp.writeText(meta.uri + "\n" + (meta.author ?: ""))
            if (!metaTemp.renameTo(metaFile)) {
                metaFile.delete()
                metaTemp.renameTo(metaFile)
            }
        }
    }
}
