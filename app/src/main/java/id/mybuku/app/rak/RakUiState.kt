package id.mybuku.app.rak

import id.mybuku.app.data.BookEntity

/** UI state for the Rak screen. */
data class RakUiState(
    val folderName: String? = null,
    val books: List<BookEntity> = emptyList(),
    val progressPercentByBookId: Map<Long, Int> = emptyMap(),
    val isScanning: Boolean = false,
    val errorMessage: String? = null,
)
