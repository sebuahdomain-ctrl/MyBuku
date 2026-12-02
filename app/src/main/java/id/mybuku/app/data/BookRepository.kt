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

        val now = System.currentTimeMillis()
        val existingByUri = bookDao.getAllBooks().associateBy { it.uri }
        val newEntities = mutableListOf<BookEntity>()

        for (item in scannedBooks) {
            val existing = existingByUri[item.uriString]
            if (existing == null) {
                newEntities.add(
                    BookEntity(
                        uri = item.uriString,
                        displayName = item.displayName,
                        type = item.type,
                        addedAt = now,
                        isMissing = false,
                    ),
                )
            } else if (existing.isMissing || existing.displayName != item.displayName) {
                bookDao.markPresent(item.uriString, item.displayName)
            }
        }

        if (newEntities.isNotEmpty()) {
            bookDao.insertAllIgnore(newEntities)
        }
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
