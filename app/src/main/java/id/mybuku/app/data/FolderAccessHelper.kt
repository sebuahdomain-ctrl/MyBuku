package id.mybuku.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Result of checking whether a saved Storage Access Framework folder is still readable. */
sealed interface FolderCheckResult {
    data class Accessible(val folderName: String) : FolderCheckResult
    data object Inaccessible : FolderCheckResult
}

/** Lightweight metadata discovered from a SAF document URI. */
data class ScannedBookInfo(
    val uriString: String,
    val displayName: String,
    val type: BookType,
)

/** Handles SAF persistable URI permissions, folder scanning, and accessibility checks. */
class FolderAccessHelper(
    context: Context,
) {
    private val appContext = context.applicationContext

    suspend fun takePersistableReadPermission(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    suspend fun releasePersistableReadPermissionIfDifferent(
        previousUriString: String?,
        newUri: Uri,
    ) = withContext(Dispatchers.IO) {
        if (previousUriString.isNullOrBlank()) return@withContext
        val previousUri = runCatching { Uri.parse(previousUriString) }.getOrNull() ?: return@withContext
        if (previousUri == newUri) return@withContext

        runCatching {
            appContext.contentResolver.releasePersistableUriPermission(
                previousUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }

    suspend fun checkFolderAccess(uriString: String): FolderCheckResult = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull()
            ?: return@withContext FolderCheckResult.Inaccessible

        val hasPersistedReadPermission = try {
            appContext.contentResolver.persistedUriPermissions.any { permission ->
                permission.uri == uri && permission.isReadPermission
            }
        } catch (_: Exception) {
            false
        }

        if (!hasPersistedReadPermission) {
            return@withContext FolderCheckResult.Inaccessible
        }

        return@withContext try {
            val documentFile = DocumentFile.fromTreeUri(appContext, uri)
            if (documentFile == null || !documentFile.exists() || !documentFile.isDirectory || !documentFile.canRead()) {
                FolderCheckResult.Inaccessible
            } else {
                FolderCheckResult.Accessible(resolveFolderName(documentFile, uri))
            }
        } catch (_: Exception) {
            FolderCheckResult.Inaccessible
        }
    }

    suspend fun scanBooksInTree(treeUriString: String): List<ScannedBookInfo> = withContext(Dispatchers.IO) {
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return@withContext emptyList()
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext emptyList()

        val foundBooks = mutableListOf<ScannedBookInfo>()
        val pendingDirectories = ArrayDeque<String>()
        val visitedDirectories = HashSet<String>()
        pendingDirectories.add(rootDocId)

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )

        while (pendingDirectories.isNotEmpty()) {
            val currentDirId = pendingDirectories.removeFirst()
            if (!visitedDirectories.add(currentDirId)) continue

            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, currentDirId)
            try {
                appContext.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)

                    while (cursor.moveToNext()) {
                        val docId = if (idCol >= 0) cursor.getString(idCol) else null
                        val displayName = if (nameCol >= 0) cursor.getString(nameCol) else null
                        val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol) else null
                        if (docId.isNullOrBlank()) continue

                        if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                            pendingDirectories.add(docId)
                            continue
                        }

                        val bookType = resolveBookTypeByExtension(displayName) ?: continue
                        val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        foundBooks.add(
                            ScannedBookInfo(
                                uriString = fileUri.toString(),
                                displayName = displayName?.trim().orEmpty().ifEmpty { "Buku tanpa nama" },
                                type = bookType,
                            ),
                        )
                    }
                }
            } catch (_: Exception) {
                // Skip unreadable directories without crashing the scan.
            }
        }

        foundBooks
    }

    suspend fun inspectSingleDocument(uri: Uri): ScannedBookInfo? = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(uri)
            ?: DocumentFile.fromSingleUri(appContext, uri)?.name
            ?: uri.lastPathSegment?.substringAfterLast('/')
        val mimeType = runCatching { appContext.contentResolver.getType(uri) }.getOrNull()
        val bookType = resolveBookTypeByExtension(displayName)
            ?: resolveBookTypeByMimeType(mimeType)
            ?: return@withContext null

        val cleanName = displayName?.trim().orEmpty().ifEmpty {
            if (bookType == BookType.PDF) "Buku PDF" else "Buku EPUB"
        }

        ScannedBookInfo(
            uriString = uri.toString(),
            displayName = cleanName,
            type = bookType,
        )
    }

    suspend fun isDocumentAccessible(uriString: String): Boolean = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext false
        return@withContext try {
            val documentFile = DocumentFile.fromSingleUri(appContext, uri)
            documentFile != null && documentFile.exists() && documentFile.canRead()
        } catch (_: Exception) {
            false
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val colIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (colIndex >= 0) cursor.getString(colIndex) else null
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveBookTypeByExtension(fileName: String?): BookType? {
        val lowerName = fileName?.trim()?.lowercase() ?: return null
        return when {
            lowerName.endsWith(".pdf") -> BookType.PDF
            lowerName.endsWith(".epub") -> BookType.EPUB
            else -> null
        }
    }

    private fun resolveBookTypeByMimeType(mimeType: String?): BookType? {
        return when (mimeType?.lowercase()) {
            "application/pdf" -> BookType.PDF
            "application/epub+zip" -> BookType.EPUB
            else -> null
        }
    }

    private fun resolveFolderName(documentFile: DocumentFile, uri: Uri): String {
        val displayName = documentFile.name?.trim()
        if (!displayName.isNullOrEmpty()) {
            return displayName
        }
        val fallbackSegment = uri.lastPathSegment
            ?.substringAfterLast(':')
            ?.substringAfterLast('/')
            ?.trim()
        return if (!fallbackSegment.isNullOrEmpty()) fallbackSegment else "Folder terpilih"
    }
}
