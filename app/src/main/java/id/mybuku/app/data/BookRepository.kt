package id.mybuku.app.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** Outcome of adding a single book via OpenDocument. */
sealed interface AddBookResult {
    data object Added : AddBookResult
    data object AlreadyExists : AddBookResult
    data object UnsupportedFormat : AddBookResult
    data object PermissionFailed : AddBookResult
}

/** Coordinates Room storage and SAF book discovery without copying book files. */
class BookRepository(
    private val bookDao: BookDao,
    private val folderAccessHelper: FolderAccessHelper,
) {
    fun observeBooks(): Flow<List<BookEntity>> = bookDao.observeBooks()

    suspend fun scanFolderAndSave(folderUriString: String) = withContext(Dispatchers.IO) {
        val scannedBooks = folderAccessHelper.scanBooksInTree(folderUriString)
        if (scannedBooks.isEmpty()) return@withContext

        // Make sure "file tidak ditemukan" flags are current before looking for books to reconnect.
        verifySavedBooksAccessibility()

        val now = System.currentTimeMillis()
        val existingBooks = bookDao.getAllBooks()
        val existingByUri = existingBooks.associateBy { it.uri }
        val unmatchedItems = mutableListOf<ScannedBookInfo>()

        for (item in scannedBooks) {
            val existing = existingByUri[item.uriString]
            if (existing == null) {
                unmatchedItems.add(item)
            } else if (existing.isMissing || existing.displayName != item.displayName) {
                bookDao.markPresent(item.uriString, item.displayName)
            }
        }

        val reconnectedUris = reconnectMissingBooks(
            existingBooks = existingBooks,
            scannedBooks = scannedBooks,
            unmatchedItems = unmatchedItems,
        )

        val newEntities = unmatchedItems
            .filter { it.uriString !in reconnectedUris }
            .map { item ->
                BookEntity(
                    uri = item.uriString,
                    displayName = item.displayName,
                    type = item.type,
                    addedAt = now,
                    isMissing = false,
                )
            }

        if (newEntities.isNotEmpty()) {
            bookDao.insertAllIgnore(newEntities)
        }
    }

    /**
     * Reconnects books marked "file tidak ditemukan" to new files with the same name and type, keeping the
     * book's progress, bookmarks, and status. A pair is made only when exactly one missing book and exactly
     * one file in the folder share that name and type; anything ambiguous is left alone. Returns the file
     * addresses that were attached to existing books.
     */
    private suspend fun reconnectMissingBooks(
        existingBooks: List<BookEntity>,
        scannedBooks: List<ScannedBookInfo>,
        unmatchedItems: List<ScannedBookInfo>,
    ): Set<String> {
        val scannedUris = scannedBooks.mapTo(HashSet()) { it.uriString }
        val missingByKey = existingBooks
            .filter { it.isMissing && it.uri !in scannedUris }
            .groupBy { it.displayName to it.type }
        if (missingByKey.isEmpty()) return emptySet()

        val scannedCountByKey = scannedBooks.groupingBy { it.displayName to it.type }.eachCount()
        val unmatchedByKey = unmatchedItems.groupBy { it.displayName to it.type }
        val reconnectedUris = HashSet<String>()

        for ((key, missingBooks) in missingByKey) {
            val candidates = unmatchedByKey[key] ?: continue
            if (missingBooks.size != 1 || candidates.size != 1 || scannedCountByKey[key] != 1) continue
            val file = candidates.single()
            bookDao.relinkBook(missingBooks.single().id, file.uriString)
            reconnectedUris.add(file.uriString)
        }
        return reconnectedUris
    }

    suspend fun addSingleBook(uri: Uri): AddBookResult = withContext(Dispatchers.IO) {
        val bookInfo = folderAccessHelper.inspectSingleDocument(uri)
            ?: return@withContext AddBookResult.UnsupportedFormat

        val permissionGranted = folderAccessHelper.takePersistableReadPermission(uri)
        if (!permissionGranted) {
            return@withContext AddBookResult.PermissionFailed
        }

        val existing = bookDao.getBookByUri(bookInfo.uriString)
        if (existing != null) {
            if (existing.isMissing || existing.displayName != bookInfo.displayName) {
                bookDao.markPresent(bookInfo.uriString, bookInfo.displayName)
            }
            return@withContext AddBookResult.AlreadyExists
        }

        val insertedRowId = bookDao.insertIgnore(
            BookEntity(
                uri = bookInfo.uriString,
                displayName = bookInfo.displayName,
                type = bookInfo.type,
                addedAt = System.currentTimeMillis(),
                isMissing = false,
            ),
        )
        if (insertedRowId == -1L) AddBookResult.AlreadyExists else AddBookResult.Added
    }

    suspend fun verifySavedBooksAccessibility() = withContext(Dispatchers.IO) {
        val savedBooks = bookDao.getAllBooks()
        for (book in savedBooks) {
            val accessible = folderAccessHelper.isDocumentAccessible(book.uri)
            val shouldBeMissing = !accessible
            if (book.isMissing != shouldBeMissing) {
                bookDao.updateMissingStatus(book.id, shouldBeMissing)
            }
        }
    }
}
