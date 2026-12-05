package id.mybuku.app.baca

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.mybuku.app.data.MyBukuDatabase
import id.mybuku.app.lompat.PendingOpenTarget
import id.mybuku.app.lompat.ReaderOpenTarget
import id.mybuku.app.pengaturan.KeepScreenOnPreferences
import id.mybuku.app.pengaturan.KeepScreenOnRepository
import id.mybuku.app.pengaturan.ReaderThemePreferences
import id.mybuku.app.pengaturan.ReaderThemeRepository
import id.mybuku.app.progres.ReadingProgressRepository
import id.mybuku.app.status.BookStatusRepository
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
import kotlin.math.abs

/** Coordinates opening, rendering, progress saving, zoom saving, bookmarks, theme, and closing a PDF document. */
class PdfReaderViewModel(
    private val pdfDocumentController: PdfDocumentController,
    private val readingProgressRepository: ReadingProgressRepository,
    private val pdfZoomRepository: PdfZoomRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val readerThemeRepository: ReaderThemeRepository,
    private val keepScreenOnRepository: KeepScreenOnRepository,
    private val bookStatusRepository: BookStatusRepository,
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
    private var activeZoomScale: Float = PdfZoomController.MIN_ZOOM
    private var lastPersistedProgress: Triple<Long, Int, Int>? = null
    private var lastPersistedZoom: Pair<Long, Float>? = null
    private var lastPersistedCompleted: Boolean = false
    private val pendingOpenTarget = PendingOpenTarget()

    init {
        viewModelScope.launch {
            readerThemeRepository.observeTheme().collect { theme ->
                _uiState.update { current -> current.copy(readerTheme = theme) }
            }
        }
        viewModelScope.launch {
            keepScreenOnRepository.observeKeepScreenOn().collect { keepScreenOn ->
                _uiState.update { current -> current.copy(keepScreenOn = keepScreenOn) }
            }
        }
    }

    /** Sets where the next opening of [bookId] starts. Null opens from saved progress. */
    fun setOpenTarget(
        bookId: Long,
        target: ReaderOpenTarget?,
    ) {
        pendingOpenTarget.set(bookId, target)
    }

    fun openBook(
        bookId: Long,
        uriString: String,
    ) {
        val openTarget = pendingOpenTarget.take(bookId) as? ReaderOpenTarget.PdfPage
        openJob?.cancel()
        preloadJob?.cancel()
        bookmarkObserveJob?.cancel()
        debounceSaveJob?.cancel()

        activeBookId = null
        activePageCount = 0
        activePageIndex = 0
        activeZoomScale = PdfZoomController.MIN_ZOOM
        lastPersistedProgress = null
        lastPersistedZoom = null
        lastPersistedCompleted = false

        _uiState.update { current ->
            PdfReaderUiState(
                isLoading = true,
                readerTheme = current.readerTheme,
                keepScreenOn = current.keepScreenOn,
            )
        }

        openJob = viewModelScope.launch {
            closeJob?.join()
            val savedTheme = readerThemeRepository.getTheme()
            val savedKeepScreenOn = keepScreenOnRepository.isKeepScreenOn()
            _uiState.update { current ->
                current.copy(
                    readerTheme = savedTheme,
                    keepScreenOn = savedKeepScreenOn,
                )
            }

            when (val result = pdfDocumentController.open(uriString)) {
                is OpenPdfResult.Success -> {
                    val initialPageIndex = if (openTarget != null) {
                        bookmarkRepository.resolveTargetPageIndex(
                            bookmarkPageNumber = openTarget.pageNumber,
                            totalPages = result.pageCount,
                        )
                    } else {
                        readingProgressRepository.getInitialPageIndex(
                            bookId = bookId,
                            totalPages = result.pageCount,
                        )
                    }
                    val wasAlreadyCompleted = readingProgressRepository.isSavedProgressCompleted(
                        bookId = bookId,
                        totalPages = result.pageCount,
                    )
                    bookStatusRepository.onBookOpened(bookId)
                    val initialZoomScale = pdfZoomRepository.getZoomScale(bookId)
                    activeBookId = bookId
                    activePageCount = result.pageCount
                    activePageIndex = initialPageIndex
                    activeZoomScale = initialZoomScale
                    lastPersistedZoom = bookId to initialZoomScale
                    lastPersistedCompleted = wasAlreadyCompleted

                    startObservingBookmarks(bookId)

                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            pageCount = result.pageCount,
                            initialPageIndex = initialPageIndex,
                            initialZoomScale = initialZoomScale,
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
        val newlyCompleted = markSnapshotPersisted(snapshot)
        viewModelScope.launch {
            executeProgressPersistence(snapshot, newlyCompleted)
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

    fun setKeepScreenOn(enabled: Boolean) {
        _uiState.update { current -> current.copy(keepScreenOn = enabled) }
        viewModelScope.launch {
            keepScreenOnRepository.setKeepScreenOn(enabled)
        }
    }

    fun onZoomScaleChanged(zoomScale: Float) {
        activeZoomScale = PdfZoomController.clampZoom(zoomScale)
    }

    fun saveZoomImmediately() {
        val bookId = activeBookId ?: return
        val zoomToSave = PdfZoomController.clampZoom(activeZoomScale)
        val previous = lastPersistedZoom
        if (previous != null && previous.first == bookId && abs(previous.second - zoomToSave) < 0.0005f) {
            return
        }

        lastPersistedZoom = bookId to zoomToSave
        viewModelScope.launch {
            withContext(NonCancellable) {
                pdfZoomRepository.saveZoomScale(
                    bookId = bookId,
                    zoomScale = zoomToSave,
                )
            }
        }
    }

    fun getCachedPage(pageIndex: Int): Bitmap? = pdfDocumentController.getCachedPage(pageIndex)

    fun getCachedPageSize(pageIndex: Int): PdfPageSize? = pdfDocumentController.getCachedPageSize(pageIndex)

    suspend fun loadPage(
        pageIndex: Int,
        targetWidthPx: Int,
    ): Bitmap? {
        return pdfDocumentController.renderPage(pageIndex, targetWidthPx)
    }

    suspend fun renderVisibleRegion(
        pageIndex: Int,
        zoomScale: Float,
        panX: Float,
        panY: Float,
        viewportWidthPx: Int,
        viewportHeightPx: Int,
    ): ZoomedPageBitmap? {
        return pdfDocumentController.renderVisibleRegion(
            pageIndex = pageIndex,
            zoomScale = zoomScale,
            panX = panX,
            panY = panY,
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
        )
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
        saveZoomImmediately()
        openJob?.cancel()
        preloadJob?.cancel()
        bookmarkObserveJob?.cancel()
        debounceSaveJob?.cancel()
        activeBookId = null
        activePageCount = 0
        activePageIndex = 0
        activeZoomScale = PdfZoomController.MIN_ZOOM
        lastPersistedProgress = null
        lastPersistedZoom = null
        lastPersistedCompleted = false
        _uiState.update { current ->
            PdfReaderUiState(
                isLoading = true,
                readerTheme = current.readerTheme,
                keepScreenOn = current.keepScreenOn,
            )
        }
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
        val newlyCompleted = markSnapshotPersisted(snapshot)
        executeProgressPersistence(snapshot, newlyCompleted)
    }

    private fun markSnapshotPersisted(snapshot: Triple<Long, Int, Int>): Boolean {
        lastPersistedProgress = snapshot
        val isNowCompleted = bookStatusRepository.isPdfCompleted(
            pageIndex = snapshot.second,
            totalPages = snapshot.third,
        )
        val newlyCompleted = isNowCompleted && !lastPersistedCompleted
        lastPersistedCompleted = isNowCompleted
        return newlyCompleted
    }

    private suspend fun executeProgressPersistence(
        snapshot: Triple<Long, Int, Int>,
        newlyCompleted: Boolean,
    ) {
        withContext(NonCancellable) {
            readingProgressRepository.saveProgress(
                bookId = snapshot.first,
                pageIndex = snapshot.second,
                totalPages = snapshot.third,
            )
            if (newlyCompleted) {
                bookStatusRepository.onBookCompleted(snapshot.first)
            }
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
                        pdfZoomRepository = PdfZoomRepository(
                            bookZoomDao = database.bookZoomDao(),
                        ),
                        bookmarkRepository = BookmarkRepository(
                            bookmarkDao = database.bookmarkDao(),
                        ),
                        readerThemeRepository = ReaderThemeRepository(
                            preferences = ReaderThemePreferences(appContext),
                        ),
                        keepScreenOnRepository = KeepScreenOnRepository(
                            preferences = KeepScreenOnPreferences(appContext),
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
