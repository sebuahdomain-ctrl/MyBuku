package id.mybuku.app.rak

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.mybuku.app.data.AddBookResult
import id.mybuku.app.data.BookEntity
import id.mybuku.app.data.BookFolderPreferences
import id.mybuku.app.data.BookRepository
import id.mybuku.app.data.BookStatus
import id.mybuku.app.data.BookType
import id.mybuku.app.data.FolderAccessHelper
import id.mybuku.app.data.FolderCheckResult
import id.mybuku.app.data.MyBukuDatabase
import id.mybuku.app.epub.EpubProgressRepository
import id.mybuku.app.progres.ReadingProgressRepository
import id.mybuku.app.status.BookShelfGrouper
import id.mybuku.app.status.BookStatusRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val ERROR_FOLDER_INACCESSIBLE = "Folder tidak bisa dibuka, pilih ulang"

/** Manages folder selection, book scanning, single-book addition, and book validation for RakScreen. */
class RakViewModel(
    private val bookFolderPreferences: BookFolderPreferences,
    private val folderAccessHelper: FolderAccessHelper,
    private val bookRepository: BookRepository,
    private val readingProgressRepository: ReadingProgressRepository,
    private val epubProgressRepository: EpubProgressRepository,
    private val bookStatusRepository: BookStatusRepository,
) : ViewModel() {

    private val selectedStatusFlow = MutableStateFlow(BookStatus.READING)
    private val _uiState = MutableStateFlow(RakUiState())
    val uiState: StateFlow<RakUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                bookRepository.observeBooks(),
                bookStatusRepository.observeStatusesByBookId(),
                selectedStatusFlow,
            ) { storedBooks, statusByBookId, selectedStatus ->
                BookShelfGrouper.groupBooks(
                    books = storedBooks,
                    statusByBookId = statusByBookId,
                    selectedStatus = selectedStatus,
                )
            }.collect { grouped ->
                _uiState.update { current ->
                    current.copy(
                        selectedStatus = grouped.selectedStatus,
                        booksInSelectedStatus = grouped.booksInSelectedStatus,
                        bookCountByStatus = grouped.countByStatus,
                    )
                }
            }
        }
        viewModelScope.launch {
            combine(
                readingProgressRepository.observeProgressPercentByBookId(),
                epubProgressRepository.observeProgressPercentByBookId(),
            ) { pdfProgressMap, epubProgressMap ->
                pdfProgressMap + epubProgressMap
            }.collect { progressMap ->
                _uiState.update { current ->
                    current.copy(progressPercentByBookId = progressMap)
                }
            }
        }
        refreshSavedState()
    }

    fun refreshSavedState() {
        viewModelScope.launch {
            refreshSavedFolderInternal()
            bookRepository.verifySavedBooksAccessibility()
        }
    }

    fun onFolderSelected(uri: Uri?) {
        if (uri == null) return

        viewModelScope.launch {
            val previousUriString = bookFolderPreferences.getBookFolderUri()
            val permissionGranted = folderAccessHelper.takePersistableReadPermission(uri)
            if (!permissionGranted) {
                _uiState.update { it.copy(errorMessage = ERROR_FOLDER_INACCESSIBLE) }
                return@launch
            }

            val newUriString = uri.toString()
            bookFolderPreferences.saveBookFolderUri(newUriString)
            folderAccessHelper.releasePersistableReadPermissionIfDifferent(previousUriString, uri)

            val isAccessible = refreshSavedFolderInternal()
            if (isAccessible) {
                scanFolderInternal(newUriString)
            }
        }
    }

    fun rescanFolder() {
        viewModelScope.launch {
            val savedUri = bookFolderPreferences.getBookFolderUri()
            if (savedUri.isNullOrBlank()) {
                _uiState.update { it.copy(errorMessage = "Pilih folder terlebih dahulu") }
                return@launch
            }

            val isAccessible = refreshSavedFolderInternal()
            if (isAccessible) {
                scanFolderInternal(savedUri)
                bookRepository.verifySavedBooksAccessibility()
            }
        }
    }

    fun onSingleBookSelected(uri: Uri?) {
        if (uri == null) return

        viewModelScope.launch {
            val errorText = when (bookRepository.addSingleBook(uri)) {
                AddBookResult.Added -> null
                AddBookResult.AlreadyExists -> "Buku sudah ada di Rak"
                AddBookResult.UnsupportedFormat -> "Format buku harus EPUB atau PDF"
                AddBookResult.PermissionFailed -> "File tidak bisa dibuka, pilih ulang"
            }
            _uiState.update { it.copy(errorMessage = errorText) }
        }
    }

    fun onBookClicked(
        book: BookEntity,
        onOpenPdf: (BookEntity) -> Unit,
        onOpenEpub: (BookEntity) -> Unit,
    ) {
        if (book.isMissing) {
            _uiState.update { it.copy(errorMessage = "File tidak ditemukan") }
            return
        }

        when (book.type) {
            BookType.EPUB -> {
                _uiState.update { it.copy(errorMessage = null) }
                onOpenEpub(book)
            }

            BookType.PDF -> {
                _uiState.update { it.copy(errorMessage = null) }
                onOpenPdf(book)
            }
        }
    }

    fun selectStatus(status: BookStatus) {
        selectedStatusFlow.value = status
    }

    fun changeBookStatus(
        bookId: Long,
        newStatus: BookStatus,
    ) {
        viewModelScope.launch {
            bookStatusRepository.setStatus(
                bookId = bookId,
                status = newStatus,
            )
        }
    }

    fun showReaderError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
        viewModelScope.launch {
            bookRepository.verifySavedBooksAccessibility()
        }
    }

    private suspend fun refreshSavedFolderInternal(): Boolean {
        val savedUri = bookFolderPreferences.getBookFolderUri()
        if (savedUri.isNullOrBlank()) {
            _uiState.update { it.copy(folderName = null) }
            return false
        }

        return when (val result = folderAccessHelper.checkFolderAccess(savedUri)) {
            is FolderCheckResult.Accessible -> {
                _uiState.update {
                    it.copy(
                        folderName = result.folderName,
                        errorMessage = if (it.errorMessage == ERROR_FOLDER_INACCESSIBLE) null else it.errorMessage,
                    )
                }
                true
            }

            FolderCheckResult.Inaccessible -> {
                _uiState.update {
                    it.copy(
                        folderName = null,
                        errorMessage = ERROR_FOLDER_INACCESSIBLE,
                    )
                }
                false
            }
        }
    }

    private suspend fun scanFolderInternal(folderUriString: String) {
        _uiState.update { it.copy(isScanning = true, errorMessage = null) }
        try {
            bookRepository.scanFolderAndSave(folderUriString)
        } finally {
            _uiState.update { it.copy(isScanning = false) }
        }
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val folderAccessHelper = FolderAccessHelper(appContext)
                    val database = MyBukuDatabase.getInstance(appContext)
                    return RakViewModel(
                        bookFolderPreferences = BookFolderPreferences(appContext),
                        folderAccessHelper = folderAccessHelper,
                        bookRepository = BookRepository(
                            bookDao = database.bookDao(),
                            folderAccessHelper = folderAccessHelper,
                        ),
                        readingProgressRepository = ReadingProgressRepository(
                            readingProgressDao = database.readingProgressDao(),
                        ),
                        epubProgressRepository = EpubProgressRepository(
                            epubProgressDao = database.epubProgressDao(),
                        ),
                        bookStatusRepository = BookStatusRepository(
                            bookStatusDao = database.bookStatusDao(),
                        ),
                    ) as T
                }
            }
        }
    }
}
