package id.mybuku.app.epub

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.mybuku.app.data.MyBukuDatabase
import id.mybuku.app.pengaturan.EpubFontSizePreferences
import id.mybuku.app.pengaturan.EpubFontSizeRepository
import id.mybuku.app.pengaturan.ReaderTheme
import id.mybuku.app.pengaturan.ReaderThemePreferences
import id.mybuku.app.pengaturan.ReaderThemeRepository
import id.mybuku.app.status.BookStatusRepository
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

/** Coordinates opening EPUB files, chapter navigation, scroll persistence, font size, theme, and bookmarks. */
class EpubReaderViewModel(
    val documentController: EpubDocumentController,
    private val epubProgressRepository: EpubProgressRepository,
    private val epubBookmarkRepository: EpubBookmarkRepository,
    private val epubFontSizeRepository: EpubFontSizeRepository,
    private val readerThemeRepository: ReaderThemeRepository,
    private val bookStatusRepository: BookStatusRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(EpubReaderUiState())
    val uiState: StateFlow<EpubReaderUiState> = _uiState.asStateFlow()

    private var openJob: Job? = null
    private var chapterJob: Job? = null
    private var closeJob: Job? = null
    private var bookmarkObserveJob: Job? = null
    private var debounceSaveJob: Job? = null

    private var activeBookId: Long? = null
    private var activeChapterCount: Int = 0
    private var activeChapterIndex: Int = 0
    private var activeScrollFraction: Float = 0f
    private var lastPersistedProgress: ProgressSnapshot? = null
    private var lastPersistedCompleted: Boolean = false

    private data class ProgressSnapshot(
        val bookId: Long,
        val chapterIndex: Int,
        val chapterCount: Int,
        val scrollFraction: Float,
    )

    init {
        viewModelScope.launch {
            readerThemeRepository.observeTheme().collect { theme ->
                val previousTheme = _uiState.value.readerTheme
                if (previousTheme != theme) {
                    _uiState.update { it.copy(readerTheme = theme) }
                    if (activeBookId != null && activeChapterCount > 0) {
                        loadChapterIntoState(
                            chapterIndex = activeChapterIndex,
                            targetScrollFraction = activeScrollFraction,
                            theme = theme,
                        )
                    }
                }
            }
        }

        viewModelScope.launch {
            epubFontSizeRepository.observeFontSizePercent().collect { fontSize ->
                _uiState.update { current ->
                    current.copy(
                        fontSizePercent = fontSize,
                        canDecreaseFontSize = epubFontSizeRepository.canDecrease(fontSize),
                        canIncreaseFontSize = epubFontSizeRepository.canIncrease(fontSize),
                    )
                }
            }
        }
    }

    fun openBook(
        bookId: Long,
        uriString: String,
        fallbackTitle: String,
    ) {
        openJob?.cancel()
        chapterJob?.cancel()
        bookmarkObserveJob?.cancel()
        debounceSaveJob?.cancel()

        activeBookId = null
        activeChapterCount = 0
        activeChapterIndex = 0
        activeScrollFraction = 0f
        lastPersistedProgress = null
        lastPersistedCompleted = false

        _uiState.update { current ->
            EpubReaderUiState(
                isLoading = true,
                fontSizePercent = current.fontSizePercent,
                canDecreaseFontSize = current.canDecreaseFontSize,
                canIncreaseFontSize = current.canIncreaseFontSize,
                readerTheme = current.readerTheme,
            )
        }

        openJob = viewModelScope.launch {
            closeJob?.join()
            val savedTheme = readerThemeRepository.getTheme()
            val savedFontSize = epubFontSizeRepository.getFontSizePercent()
            _uiState.update { current ->
                current.copy(
                    readerTheme = savedTheme,
                    fontSizePercent = savedFontSize,
                    canDecreaseFontSize = epubFontSizeRepository.canDecrease(savedFontSize),
                    canIncreaseFontSize = epubFontSizeRepository.canIncrease(savedFontSize),
                )
            }

            when (val result = documentController.open(uriString, fallbackTitle)) {
                is OpenEpubResult.Success -> {
                    val initialPos = epubProgressRepository.getInitialPosition(
                        bookId = bookId,
                        totalChapters = result.chapterCount,
                    )
                    val chapterContent = documentController.loadChapterHtml(
                        chapterIndex = initialPos.chapterIndex,
                        theme = savedTheme,
                    )
                    if (chapterContent == null) {
                        documentController.close()
                        _uiState.update { current ->
                            current.copy(
                                isLoading = false,
                                openErrorMessage = EpubZipArchive.ERROR_CORRUPT,
                            )
                        }
                        return@launch
                    }

                    val wasAlreadyCompleted = epubProgressRepository.isSavedProgressCompleted(
                        bookId = bookId,
                        totalChapters = result.chapterCount,
                    )
                    bookStatusRepository.onBookOpened(bookId)

                    activeBookId = bookId
                    activeChapterCount = result.chapterCount
                    activeChapterIndex = initialPos.chapterIndex
                    activeScrollFraction = initialPos.scrollFraction
                    lastPersistedCompleted = wasAlreadyCompleted

                    startObservingBookmarks(bookId)

                    _uiState.update { current ->
                        val bookmarked = epubBookmarkRepository.findNearbyBookmark(
                            bookmarks = current.bookmarks,
                            chapterIndex = initialPos.chapterIndex,
                            scrollFraction = initialPos.scrollFraction,
                        ) != null
                        current.copy(
                            isLoading = false,
                            isChapterLoading = false,
                            bookTitle = result.bookTitle,
                            chapterCount = result.chapterCount,
                            currentChapterIndex = initialPos.chapterIndex,
                            chapterLoadVersion = current.chapterLoadVersion + 1,
                            scrollRequestId = current.scrollRequestId + 1,
                            currentChapterBaseUrl = chapterContent.baseUrl,
                            currentChapterHtml = chapterContent.html,
                            targetScrollFraction = initialPos.scrollFraction,
                            fontSizePercent = savedFontSize,
                            canDecreaseFontSize = epubFontSizeRepository.canDecrease(savedFontSize),
                            canIncreaseFontSize = epubFontSizeRepository.canIncrease(savedFontSize),
                            readerTheme = savedTheme,
                            isCurrentPositionBookmarked = bookmarked,
                            openErrorMessage = null,
                        )
                    }
                }

                is OpenEpubResult.Error -> {
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            openErrorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    fun goToPreviousChapter() {
        navigateToChapter(
            targetChapterIndex = activeChapterIndex - 1,
            targetScrollFraction = 0f,
        )
    }

    fun goToNextChapter() {
        navigateToChapter(
            targetChapterIndex = activeChapterIndex + 1,
            targetScrollFraction = 0f,
        )
    }

    fun jumpToBookmark(bookmark: EpubBookmarkItem) {
        val totalChapters = activeChapterCount
        if (totalChapters <= 0) return
        val resolved = epubBookmarkRepository.resolveTargetPosition(
            bookmarkChapterIndex = bookmark.chapterIndex,
            bookmarkScrollFraction = bookmark.scrollFraction,
            totalChapters = totalChapters,
        )
        if (resolved.chapterIndex == activeChapterIndex) {
            activeScrollFraction = resolved.scrollFraction
            _uiState.update { current ->
                current.copy(
                    targetScrollFraction = resolved.scrollFraction,
                    scrollRequestId = current.scrollRequestId + 1,
                    isCurrentPositionBookmarked = isPositionBookmarked(
                        bookmarks = current.bookmarks,
                        chapterIndex = activeChapterIndex,
                        scrollFraction = resolved.scrollFraction,
                    ),
                )
            }
            scheduleDebouncedSave()
        } else {
            navigateToChapter(
                targetChapterIndex = resolved.chapterIndex,
                targetScrollFraction = resolved.scrollFraction,
            )
        }
    }

    fun onScrollFractionChanged(scrollFraction: Float) {
        if (activeBookId == null || activeChapterCount <= 0) return
        val clamped = scrollFraction.coerceIn(0f, 1f)
        activeScrollFraction = clamped

        val currentBookmarked = isPositionBookmarked(
            bookmarks = _uiState.value.bookmarks,
            chapterIndex = activeChapterIndex,
            scrollFraction = clamped,
        )
        if (_uiState.value.isCurrentPositionBookmarked != currentBookmarked) {
            _uiState.update { it.copy(isCurrentPositionBookmarked = currentBookmarked) }
        }

        scheduleDebouncedSave()
    }

    fun saveProgressImmediately() {
        val bookId = activeBookId ?: return
        val totalChapters = activeChapterCount
        if (totalChapters <= 0) return

        val snapshot = ProgressSnapshot(
            bookId = bookId,
            chapterIndex = activeChapterIndex.coerceIn(0, totalChapters - 1),
            chapterCount = totalChapters,
            scrollFraction = activeScrollFraction.coerceIn(0f, 1f),
        )
        if (isSameSnapshot(lastPersistedProgress, snapshot)) return

        debounceSaveJob?.cancel()
        val newlyCompleted = markSnapshotPersisted(snapshot)
        viewModelScope.launch {
            executeProgressPersistence(snapshot, newlyCompleted)
        }
    }

    fun decreaseFontSize() {
        val currentSize = _uiState.value.fontSizePercent
        val nextSize = epubFontSizeRepository.smallerFontSize(currentSize)
        if (nextSize == currentSize) return
        updateFontSize(nextSize)
    }

    fun increaseFontSize() {
        val currentSize = _uiState.value.fontSizePercent
        val nextSize = epubFontSizeRepository.largerFontSize(currentSize)
        if (nextSize == currentSize) return
        updateFontSize(nextSize)
    }

    fun toggleTheme() {
        val nextTheme = readerThemeRepository.nextTheme(_uiState.value.readerTheme)
        _uiState.update { current -> current.copy(readerTheme = nextTheme) }
        if (activeBookId != null && activeChapterCount > 0) {
            loadChapterIntoState(
                chapterIndex = activeChapterIndex,
                targetScrollFraction = activeScrollFraction,
                theme = nextTheme,
            )
        }
        viewModelScope.launch {
            readerThemeRepository.setTheme(nextTheme)
        }
    }

    fun toggleBookmark() {
        val bookId = activeBookId ?: return
        if (activeChapterCount <= 0) return
        val chapter = activeChapterIndex
        val scroll = activeScrollFraction
        viewModelScope.launch {
            epubBookmarkRepository.toggleBookmark(
                bookId = bookId,
                chapterIndex = chapter,
                scrollFraction = scroll,
            )
        }
    }

    fun deleteBookmark(bookmarkId: Long) {
        viewModelScope.launch {
            epubBookmarkRepository.deleteBookmark(bookmarkId)
        }
    }

    fun closeBook() {
        saveProgressImmediately()
        openJob?.cancel()
        chapterJob?.cancel()
        bookmarkObserveJob?.cancel()
        debounceSaveJob?.cancel()

        activeBookId = null
        activeChapterCount = 0
        activeChapterIndex = 0
        activeScrollFraction = 0f
        lastPersistedProgress = null
        lastPersistedCompleted = false

        _uiState.update { current ->
            EpubReaderUiState(
                isLoading = true,
                fontSizePercent = current.fontSizePercent,
                canDecreaseFontSize = current.canDecreaseFontSize,
                canIncreaseFontSize = current.canIncreaseFontSize,
                readerTheme = current.readerTheme,
            )
        }

        closeJob = viewModelScope.launch {
            withContext(NonCancellable) {
                documentController.close()
            }
        }
    }

    override fun onCleared() {
        closeBook()
        super.onCleared()
    }

    private fun navigateToChapter(
        targetChapterIndex: Int,
        targetScrollFraction: Float,
    ) {
        val totalChapters = activeChapterCount
        if (activeBookId == null || totalChapters <= 0) return
        val clampedChapter = targetChapterIndex.coerceIn(0, totalChapters - 1)
        val clampedScroll = targetScrollFraction.coerceIn(0f, 1f)

        activeChapterIndex = clampedChapter
        activeScrollFraction = clampedScroll
        loadChapterIntoState(
            chapterIndex = clampedChapter,
            targetScrollFraction = clampedScroll,
            theme = _uiState.value.readerTheme,
        )
        scheduleDebouncedSave()
    }

    private fun loadChapterIntoState(
        chapterIndex: Int,
        targetScrollFraction: Float,
        theme: ReaderTheme,
    ) {
        chapterJob?.cancel()
        _uiState.update { it.copy(isChapterLoading = true) }
        chapterJob = viewModelScope.launch {
            val content = documentController.loadChapterHtml(
                chapterIndex = chapterIndex,
                theme = theme,
            )
            if (content == null) {
                _uiState.update { current ->
                    current.copy(
                        isChapterLoading = false,
                        openErrorMessage = EpubZipArchive.ERROR_CORRUPT,
                    )
                }
                return@launch
            }
            _uiState.update { current ->
                current.copy(
                    isChapterLoading = false,
                    currentChapterIndex = chapterIndex,
                    chapterLoadVersion = current.chapterLoadVersion + 1,
                    scrollRequestId = current.scrollRequestId + 1,
                    currentChapterBaseUrl = content.baseUrl,
                    currentChapterHtml = content.html,
                    targetScrollFraction = targetScrollFraction,
                    isCurrentPositionBookmarked = isPositionBookmarked(
                        bookmarks = current.bookmarks,
                        chapterIndex = chapterIndex,
                        scrollFraction = targetScrollFraction,
                    ),
                )
            }
        }
    }

    private fun updateFontSize(nextPercent: Int) {
        _uiState.update { current ->
            current.copy(
                fontSizePercent = nextPercent,
                canDecreaseFontSize = epubFontSizeRepository.canDecrease(nextPercent),
                canIncreaseFontSize = epubFontSizeRepository.canIncrease(nextPercent),
            )
        }
        viewModelScope.launch {
            epubFontSizeRepository.setFontSizePercent(nextPercent)
        }
    }

    private fun startObservingBookmarks(bookId: Long) {
        bookmarkObserveJob?.cancel()
        bookmarkObserveJob = viewModelScope.launch {
            epubBookmarkRepository.observeBookmarksForBook(bookId).collect { items ->
                _uiState.update { current ->
                    current.copy(
                        bookmarks = items,
                        isCurrentPositionBookmarked = isPositionBookmarked(
                            bookmarks = items,
                            chapterIndex = activeChapterIndex,
                            scrollFraction = activeScrollFraction,
                        ),
                    )
                }
            }
        }
    }

    private fun isPositionBookmarked(
        bookmarks: List<EpubBookmarkItem>,
        chapterIndex: Int,
        scrollFraction: Float,
    ): Boolean {
        return epubBookmarkRepository.findNearbyBookmark(
            bookmarks = bookmarks,
            chapterIndex = chapterIndex,
            scrollFraction = scrollFraction,
        ) != null
    }

    private fun scheduleDebouncedSave() {
        val bookId = activeBookId ?: return
        val totalChapters = activeChapterCount
        if (totalChapters <= 0) return

        val chapter = activeChapterIndex
        val scroll = activeScrollFraction
        debounceSaveJob?.cancel()
        debounceSaveJob = viewModelScope.launch {
            delay(PROGRESS_SAVE_DEBOUNCE_MS)
            val snapshot = ProgressSnapshot(
                bookId = bookId,
                chapterIndex = chapter,
                chapterCount = totalChapters,
                scrollFraction = scroll,
            )
            if (isSameSnapshot(lastPersistedProgress, snapshot)) return@launch
            val newlyCompleted = markSnapshotPersisted(snapshot)
            executeProgressPersistence(snapshot, newlyCompleted)
        }
    }

    private fun markSnapshotPersisted(snapshot: ProgressSnapshot): Boolean {
        lastPersistedProgress = snapshot
        val isNowCompleted = bookStatusRepository.isEpubCompleted(
            chapterIndex = snapshot.chapterIndex,
            totalChapters = snapshot.chapterCount,
            scrollFraction = snapshot.scrollFraction,
        )
        val newlyCompleted = isNowCompleted && !lastPersistedCompleted
        lastPersistedCompleted = isNowCompleted
        return newlyCompleted
    }

    private suspend fun executeProgressPersistence(
        snapshot: ProgressSnapshot,
        newlyCompleted: Boolean,
    ) {
        withContext(NonCancellable) {
            epubProgressRepository.saveProgress(
                bookId = snapshot.bookId,
                chapterIndex = snapshot.chapterIndex,
                totalChapters = snapshot.chapterCount,
                scrollFraction = snapshot.scrollFraction,
            )
            if (newlyCompleted) {
                bookStatusRepository.onBookCompleted(snapshot.bookId)
            }
        }
    }

    private fun isSameSnapshot(a: ProgressSnapshot?, b: ProgressSnapshot): Boolean {
        if (a == null) return false
        return a.bookId == b.bookId &&
            a.chapterIndex == b.chapterIndex &&
            a.chapterCount == b.chapterCount &&
            abs(a.scrollFraction - b.scrollFraction) < 0.002f
    }

    companion object {
        private const val PROGRESS_SAVE_DEBOUNCE_MS = 600L

        fun provideFactory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val database = MyBukuDatabase.getInstance(appContext)
                    return EpubReaderViewModel(
                        documentController = EpubDocumentController(appContext),
                        epubProgressRepository = EpubProgressRepository(
                            epubProgressDao = database.epubProgressDao(),
                        ),
                        epubBookmarkRepository = EpubBookmarkRepository(
                            epubBookmarkDao = database.epubBookmarkDao(),
                        ),
                        epubFontSizeRepository = EpubFontSizeRepository(
                            preferences = EpubFontSizePreferences(appContext),
                        ),
                        readerThemeRepository = ReaderThemeRepository(
                            preferences = ReaderThemePreferences(appContext),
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
