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
import id.mybuku.app.lompat.ReaderOpenTarget
import id.mybuku.app.pengaturan.ReaderTheme
import id.mybuku.app.pengaturan.ReaderThemePreferences
import id.mybuku.app.pengaturan.ReaderThemeRepository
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

/** Manages the shelf lists, search, folder selection, scanning, and book validation for RakScreen. */
class RakViewModel(
    private val bookFolderPreferences: BookFolderPreferences,
    private val folderAccessHelper: FolderAccessHelper,
    private val bookRepository: BookRepository,
    private val readingProgressRepository: ReadingProgressRepository,
    private val epubProgressRepository: EpubProgressRepository,
    private val bookStatusRepository: BookStatusRepository,
    private val rakShelfRepository: RakShelfRepository,
    private val readerThemeRepository: ReaderThemeRepository,
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val _uiState = MutableStateFlow(RakUiState())
    val uiState: StateFlow<RakUiState> = _uiState.asStateFlow()

    /** Last selected tab index, kept so the Rak reopens on the same tab after reading. */
    var selectedTab: Int = 0
        private set

    init {
        viewModelScope.launch {
            val progressPercentFlow = combine(
                readingProgressRepository.observeProgressPercentByBookId(),
                epubProgressRepository.observeProgressPercentByBookId(),
            ) { pdfProgressMap, epubProgressMap ->
                pdfProgressMap + epubProgressMap
            }
            val itemsFlow = combine(
                bookRepository.observeBooks(),
                bookStatusRepository.observeStatusesByBookId(),
                progressPercentFlow,
                rakShelfRepository.observeReadingInfo(),
            ) { books, statuses, percents, readingInfo ->
                books.map { book ->
                    RakBookItem(
                        book = book,
                        status = BookShelfGrouper.resolveStatus(book.id, statuses),
                        progressPercent = percents[book.id] ?: 0,
                        lastReadAt = readingInfo[book.id]?.lastReadAt,
                        positionLabel = readingInfo[book.id]?.positionLabel,
                    )
                }
            }
            combine(
                itemsFlow,
                rakShelfRepository.observeMarkers(),
                queryFlow,
            ) { items, markers, query ->
                buildShelf(items, markers, query)
            }.collect { shelf ->
                _uiState.update { current ->
                    current.copy(
                        totalBooks = shelf.totalBooks,
                        allBooks = shelf.all,
                        readingBooks = shelf.reading,
                        queueBooks = shelf.queue,
                        finishedBooks = shelf.finished,
                        markers = shelf.markers,
                        heroBook = shelf.hero,
                    )
                }
            }
        }
        viewModelScope.launch {
            readerThemeRepository.observeTheme().collect { theme ->
                _uiState.update { it.copy(isDark = theme == ReaderTheme.DARK) }
            }
        }
        refreshSavedState()
    }

    fun setSelectedTab(index: Int) {
        selectedTab = index
    }

    fun setQuery(query: String) {
        _uiState.update { it.copy(query = query) }
        queryFlow.value = query
    }

    fun clearMessage() {
        _uiState.update { it.copy(errorMessage = null) }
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

    /** Opens a book; [target] is set only for items of the Ditandai tab, null opens from saved progress. */
    fun onBookClicked(
        book: BookEntity,
        onOpenPdf: (BookEntity, ReaderOpenTarget?) -> Unit,
        onOpenEpub: (BookEntity, ReaderOpenTarget?) -> Unit,
        target: ReaderOpenTarget? = null,
    ) {
        if (book.isMissing) {
            _uiState.update { it.copy(errorMessage = "File tidak ditemukan") }
            return
        }

        when (book.type) {
            BookType.EPUB -> {
                _uiState.update { it.copy(errorMessage = null) }
                onOpenEpub(book, target)
            }

            BookType.PDF -> {
                _uiState.update { it.copy(errorMessage = null) }
                onOpenPdf(book, target)
            }
        }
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

    private class Shelf(
        val totalBooks: Int,
        val all: List<RakBookItem>,
        val reading: List<RakBookItem>,
        val queue: List<RakBookItem>,
        val finished: List<RakBookItem>,
        val markers: List<RakMarkerItem>,
        val hero: RakBookItem?,
    )

    private fun buildShelf(
        items: List<RakBookItem>,
        rawMarkers: List<RakMarkerRaw>,
        query: String,
    ): Shelf {
        val needle = query.trim()
        val visible = if (needle.isEmpty()) {
            items
        } else {
            items.filter { it.book.rakTitle().contains(needle, ignoreCase = true) }
        }

        val reading = visible
            .filter { it.status == BookStatus.READING }
            .sortedWith(
                compareByDescending<RakBookItem> { it.lastReadAt ?: Long.MIN_VALUE }
                    .thenBy { it.book.id },
            )
        val queue = visible
            .filter { it.status == BookStatus.WANT_TO_READ }
            .sortedByDescending { it.book.addedAt }
        val finished = visible
            .filter { it.status == BookStatus.FINISHED }
            .sortedByDescending { it.book.addedAt }

        val hero = if (needle.isEmpty()) {
            reading.firstOrNull { !it.book.isMissing } ?: reading.firstOrNull()
        } else {
            null
        }

        val itemByBookId = items.associateBy { it.book.id }
        val markers = rawMarkers
            .mapNotNull { raw ->
                val item = itemByBookId[raw.bookId] ?: return@mapNotNull null
                if (needle.isNotEmpty() && !item.book.rakTitle().contains(needle, ignoreCase = true)) {
                    return@mapNotNull null
                }
                RakMarkerItem(
                    key = raw.key,
                    book = item.book,
                    label = raw.label,
                    isHighlight = raw.isHighlight,
                    snippet = raw.snippet,
                    createdAt = raw.createdAt,
                    target = raw.target,
                )
            }
            .sortedByDescending { it.createdAt }

        return Shelf(
            totalBooks = items.size,
            all = reading + queue + finished,
            reading = reading,
            queue = queue,
            finished = finished,
            markers = markers,
            hero = hero,
        )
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
                        rakShelfRepository = RakShelfRepository(
                            readingProgressDao = database.readingProgressDao(),
                            epubProgressDao = database.epubProgressDao(),
                            bookmarkDao = database.bookmarkDao(),
                            epubBookmarkDao = database.epubBookmarkDao(),
                            epubHighlightDao = database.epubHighlightDao(),
                        ),
                        readerThemeRepository = ReaderThemeRepository(
                            preferences = ReaderThemePreferences(appContext),
                        ),
                    ) as T
                }
            }
        }
    }
}
