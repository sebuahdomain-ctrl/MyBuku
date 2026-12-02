package id.mybuku.app.rak

import id.mybuku.app.data.BookEntity
import id.mybuku.app.data.BookStatus

/** UI state for the Rak screen. */
data class RakUiState(
    val folderName: String? = null,
    val selectedStatus: BookStatus = BookStatus.READING,
    val booksInSelectedStatus: List<BookEntity> = emptyList(),
    val bookCountByStatus: Map<BookStatus, Int> = emptyMap(),
    val progressPercentByBookId: Map<Long, Int> = emptyMap(),
    val isScanning: Boolean = false,
    val errorMessage: String? = null,
)
