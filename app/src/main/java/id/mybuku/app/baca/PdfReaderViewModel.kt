package id.mybuku.app.baca

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.mybuku.app.data.MyBukuDatabase
import id.mybuku.app.pengaturan.ReaderThemePreferences
import id.mybuku.app.pengaturan.ReaderThemeRepository
import id.mybuku.app.progres.ReadingProgressRepository
import id.mybuku.app.tanda.BookmarkRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Coordinates opening, rendering, progress saving, bookmarks, theme, and closing a PDF document. */
class PdfReaderViewModel(
    private val pdfDocumentController: PdfDocumentController,
    private val readingProgressRepository: ReadingProgressRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val readerThemeRepository: ReaderThemeRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PdfReaderUiState())
    val uiState: StateFlow<PdfReaderUiState> = _uiState.asStateFlow()

    private var openJob: Job? = null
    private var preloadJob: Job? = null
    private var closeJob: Job? = null
    private var bookmarkObserveJob: Job? = null
    private var debounceSaveJob: Job? = null

    private var activeBookId: Long? = null
    private var activePageCount: Int = 0
    private var activePageIndex: Int = 0
    private var lastPersistedProgress: Triple<Long, Int, Int>? = null

    init {
        viewModelScope.launch {
            readerThemeRepository.observeTheme().collect { theme ->
                _uiState.update { current -> current.copy(readerTheme = theme) }
            }
        }
    }

    fun openBook(
        bookId: Long,
        uriString: String,
    ) {
        openJob?.cancel()
        preloadJob?.cancel()
        bookmarkObserveJob?.cancel()
        debounceSaveJob?.cancel()

        activeBookId = null
        activePageCount = 0
        activePageIndex = 0
        lastPersistedProgress = null

        _uiState.update { current ->
            PdfReaderUiState(
                isLoading = true,
                readerTheme = current.readerTheme,
            )
        }

        openJob = viewModelScope.launch {
            closeJob?.join()
            val savedTheme = readerThemeRepository.getTheme()
            _uiState.update { current -> current.copy(readerTheme = savedTheme) }

            when (val result = pdfDocumentController.open(uriString)) {
                is OpenPdfResult.Success -> {
                    val initialPageIndex = readingProgressRepository.getInitialPageIndex(
                        bookId = bookId,
                        totalPages = result.pageCount,
                    )
                    activeBookId = bookId
                    activePageCount = result.pageCount
                    activePageIndex = initialPageIndex

                    startObservingBookmarks(bookId)

                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            pageCount = result.pageCount,
                            initialPageIndex = initialPageIndex,
                            readerTheme = savedTheme,
                            openErrorMessage = null,
                        )
                    }
                }

                is OpenPdfResult.Error -> {
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            pageCount = 0,
                            initialPageIndex = 0,
                            openErrorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onPageStateChanged(
        pageIndex: Int,
        isScrolling: Boolean,
    ) {
        val bookId = activeBookId ?: return
        val pageCount = activePageCount
        if (pageCount <= 0) return

        val clampedIndex = pageIndex.coerceIn(0, pageCount - 1)
        activePageIndex = clampedIndex

        debounceSaveJob?.cancel()
        if (!isScrolling) {
            debounceSaveJob = viewModelScope.launch {
                delay(PROGRESS_SAVE_DEBOUNCE_MS)
                persistProgressSnapshot(
                    bookId = bookId,
                    pageIndex = clampedIndex,
                    pageCount = pageCount,
                )
            }
        }
    }

    fun saveProgressImmediately() {
        val bookId = activeBookId ?: return
        val pageCount = activePageCount
        if (pageCount <= 0) return

        val snapshot = Triple(bookId, activePageIndex, pageCount)
        if (lastPersistedProgress == snapshot) return

        debounceSaveJob?.cancel()
        lastPersistedProgress = snapshot
        viewModelScope.launch {
            withContext(NonCancellable) {
                readingProgressRepository.saveProgress(
                    bookId = snapshot.first,
                    pageIndex = snapshot.second,
                    totalPages = snapshot.third,
                )
            }
        }
    }

    fun toggleBookmark(pageNumber: Int) {
        val bookId = activeBookId ?: return
        viewModelScope.launch {
            bookmarkRepository.toggleBookmark(
                bookId = bookId,
                pageNumber = pageNumber,
            )
        }
    }

    fun deleteBookmark(bookmarkId: Long) {
        viewModelScope.launch {
            bookmarkRepository.deleteBookmark(bookmarkId)
        }
    }

    fun resolveBookmarkTargetPageIndex(
        bookmarkPageNumber: Int,
        totalPages: Int,
    ): Int {
        return bookmarkRepository.resolveTargetPageIndex(
            bookmarkPageNumber = bookmarkPageNumber,
            totalPages = totalPages,
        )
    }

    fun toggleTheme() {
        val nextTheme = readerThemeRepository.nextTheme(_uiState.value.readerTheme)
        _uiState.update { current -> current.copy(readerTheme = nextTheme) }
        viewModelScope.launch {
            readerThemeRepository.setTheme(nextTheme)
        }
    }

    fun getCachedPage(pageIndex: Int): Bitmap? = pdfDocumentController.getCachedPage(pageIndex)

    suspend fun loadPage(
        pageIndex: Int,
        targetWidthPx: Int,
    ): Bitmap? {
        return pdfDocumentController.renderPage(pageIndex, targetWidthPx)
    }

    fun preloadAdjacentPages(
        currentPage: Int,
        pageCount: Int,
        targetWidthPx: Int,
    ) {
        if (pageCount <= 0) return
        preloadJob?.cancel()
        preloadJob = viewModelScope.launch {
            val neighbors = listOf(currentPage + 1, currentPage - 1)
                .filter { it in 0 until pageCount }
            for (index in neighbors) {
                pdfDocumentController.renderPage(index, targetWidthPx)
            }
        }
    }

    fun closeBook() {
        saveProgressImmediately()
        openJob?.cancel()
        preloadJob?.cancel()
        bookmarkObserveJob?.cancel()
        debounceSaveJob?.cancel()
        activeBookId = null
        activePageCount = 0
        activePageIndex = 0
        closeJob = viewModelScope.launch {
            withContext(NonCancellable) {
                pdfDocumentController.close()
            }
        }
    }

    override fun onCleared() {
        closeBook()
        super.onCleared()
    }

    private fun startObservingBookmarks(bookId: Long) {
        bookmarkObserveJob?.cancel()
        bookmarkObserveJob = viewModelScope.launch {
            bookmarkRepository.observeBookmarksForBook(bookId).collect { items ->
                _uiState.update { current ->
                    current.copy(
                        bookmarks = items,
                        bookmarkedPages = items.mapTo(HashSet(items.size)) { it.pageNumber },
                    )
                }
            }
        }
    }

    private suspend fun persistProgressSnapshot(
        bookId: Long,
        pageIndex: Int,
        pageCount: Int,
    ) {
        val snapshot = Triple(bookId, pageIndex, pageCount)
        if (lastPersistedProgress == snapshot) return
        lastPersistedProgress = snapshot
        withContext(NonCancellable) {
            readingProgressRepository.saveProgress(
                bookId = bookId,
                pageIndex = pageIndex,
                totalPages = pageCount,
            )
        }
    }

    companion object {
        private const val PROGRESS_SAVE_DEBOUNCE_MS = 600L

        fun provideFactory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val database = MyBukuDatabase.getInstance(appContext)
                    return PdfReaderViewModel(
                        pdfDocumentController = PdfDocumentController(appContext),
                        readingProgressRepository = ReadingProgressRepository(
                            readingProgressDao = database.readingProgressDao(),
                        ),
                        bookmarkRepository = BookmarkRepository(
                            bookmarkDao = database.bookmarkDao(),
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
