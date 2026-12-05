package id.mybuku.app.epub

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.mybuku.app.cari.EpubSearchResult
import id.mybuku.app.cari.EpubSearchUiState
import id.mybuku.app.cari.EpubTextSearchEngine
import id.mybuku.app.data.MyBukuDatabase
import id.mybuku.app.highlight.EpubHighlightItem
import id.mybuku.app.highlight.EpubHighlightRepository
import id.mybuku.app.lompat.PendingOpenTarget
import id.mybuku.app.lompat.ReaderOpenTarget
import id.mybuku.app.pengaturan.EpubFontSizePreferences
import id.mybuku.app.pengaturan.EpubFontSizeRepository
import id.mybuku.app.pengaturan.KeepScreenOnPreferences
import id.mybuku.app.pengaturan.KeepScreenOnRepository
import id.mybuku.app.pengaturan.ReaderTheme
import id.mybuku.app.pengaturan.ReaderThemePreferences
import id.mybuku.app.pengaturan.ReaderThemeRepository
import id.mybuku.app.posisi.EpubPositionMapper
import id.mybuku.app.status.BookStatusRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** Coordinates opening EPUB files, chapter navigation, scroll persistence, font size, theme, and bookmarks. */
class EpubReaderViewModel(
    val documentController: EpubDocumentController,
    private val epubProgressRepository: EpubProgressRepository,
    private val epubBookmarkRepository: EpubBookmarkRepository,
    private val epubHighlightRepository: EpubHighlightRepository,
    private val epubFontSizeRepository: EpubFontSizeRepository,
    private val readerThemeRepository: ReaderThemeRepository,
    private val keepScreenOnRepository: KeepScreenOnRepository,
    private val bookStatusRepository: BookStatusRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(EpubReaderUiState())
    val uiState: StateFlow<EpubReaderUiState> = _uiState.asStateFlow()

    // Estimated position in the whole book (0..1) for the reading-position slider.
    // Kept apart from uiState so scrolling does not recompose the whole reader screen.
    private val _readingPosition = MutableStateFlow(0f)
    val readingPosition: StateFlow<Float> = _readingPosition.asStateFlow()

    private var openJob: Job? = null
    private var chapterJob: Job? = null
    private var closeJob: Job? = null
    private var bookmarkObserveJob: Job? = null
    private var highlightObserveJob: Job? = null
    private var searchJob: Job? = null
    private var debounceSaveJob: Job? = null

    private var activeBookId: Long? = null
    private var activeChapterCount: Int = 0
    private var activeChapterIndex: Int = 0
    private var activeScrollFraction: Float = 0f
    private var lastPersistedProgress: ProgressSnapshot? = null
    private var lastPersistedCompleted: Boolean = false
    private val pendingOpenTarget = PendingOpenTarget()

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
        fallbackTitle: String,
    ) {
        val openTarget = pendingOpenTarget.take(bookId)
        openJob?.cancel()
        chapterJob?.cancel()
        bookmarkObserveJob?.cancel()
        highlightObserveJob?.cancel()
        searchJob?.cancel()
        debounceSaveJob?.cancel()

        activeBookId = null
        activeChapterCount = 0
        activeChapterIndex = 0
        activeScrollFraction = 0f
        lastPersistedProgress = null
        lastPersistedCompleted = false
        publishReadingPosition()

        _uiState.update { current ->
            EpubReaderUiState(
                isLoading = true,
                fontSizePercent = current.fontSizePercent,
                canDecreaseFontSize = current.canDecreaseFontSize,
                canIncreaseFontSize = current.canIncreaseFontSize,
                readerTheme = current.readerTheme,
                keepScreenOn = current.keepScreenOn,
            )
        }

        openJob = viewModelScope.launch {
            closeJob?.join()
            val savedTheme = readerThemeRepository.getTheme()
            val savedFontSize = epubFontSizeRepository.getFontSizePercent()
            val savedKeepScreenOn = keepScreenOnRepository.isKeepScreenOn()
            _uiState.update { current ->
                current.copy(
                    readerTheme = savedTheme,
                    fontSizePercent = savedFontSize,
                    canDecreaseFontSize = epubFontSizeRepository.canDecrease(savedFontSize),
                    canIncreaseFontSize = epubFontSizeRepository.canIncrease(savedFontSize),
                    keepScreenOn = savedKeepScreenOn,
                )
            }

            when (val result = documentController.open(uriString, fallbackTitle)) {
                is OpenEpubResult.Success -> {
                    val initialPos = when (openTarget) {
                        is ReaderOpenTarget.EpubPosition -> epubBookmarkRepository.resolveTargetPosition(
                            bookmarkChapterIndex = openTarget.chapterIndex,
                            bookmarkScrollFraction = openTarget.scrollFraction,
                            totalChapters = result.chapterCount,
                        )

                        is ReaderOpenTarget.EpubHighlight -> EpubSavedPosition(
                            chapterIndex = epubHighlightRepository.resolveTargetChapterIndex(
                                highlightChapterIndex = openTarget.chapterIndex,
                                totalChapters = result.chapterCount,
                            ),
                            scrollFraction = 0f,
                        )

                        else -> epubProgressRepository.getInitialPosition(
                            bookId = bookId,
                            totalChapters = result.chapterCount,
                        )
                    }
                    // A highlight target needs the highlights ready before the chapter is shown,
                    // so the reader can scroll to the highlighted text right after the page loads.
                    val highlightTarget = openTarget as? ReaderOpenTarget.EpubHighlight
                    val initialHighlights = if (highlightTarget != null) {
                        epubHighlightRepository.observeHighlightsForBook(
                            bookId = bookId,
                            chapterTitleProvider = { chapterIndex -> documentController.getChapterTitle(chapterIndex) },
                        ).first()
                    } else {
                        null
                    }
                    val targetHighlightId = highlightTarget?.highlightId?.takeIf { id ->
                        initialHighlights.orEmpty().any { it.id == id && it.chapterIndex == initialPos.chapterIndex }
                    }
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
                    publishReadingPosition()

                    startObservingBookmarks(bookId)
                    startObservingHighlights(bookId)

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
                        ).let { opened ->
                            if (initialHighlights == null) {
                                opened
                            } else {
                                opened.copy(
                                    highlights = initialHighlights,
                                    currentChapterHighlights = initialHighlights.filter {
                                        it.chapterIndex == initialPos.chapterIndex
                                    },
                                    targetHighlightId = targetHighlightId,
                                    highlightScrollRequestId = if (targetHighlightId != null) {
                                        opened.highlightScrollRequestId + 1
                                    } else {
                                        opened.highlightScrollRequestId
                                    },
                                )
                            }
                        }
                    }
                    if (openTarget != null) {
                        scheduleDebouncedSave()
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
        moveToPosition(
            chapterIndex = resolved.chapterIndex,
            scrollFraction = resolved.scrollFraction,
        )
    }

    /** Called when the finger is lifted from the reading-position slider (0..1 over the whole book). */
    fun jumpToReadingPosition(sliderValue: Float) {
        val totalChapters = activeChapterCount
        if (activeBookId == null || totalChapters <= 1) return
        val target = EpubPositionMapper.fromSliderValue(
            sliderValue = sliderValue,
            chapterCount = totalChapters,
        )
        moveToPosition(
            chapterIndex = target.chapterIndex,
            scrollFraction = target.scrollFraction,
        )
    }

    private fun moveToPosition(
        chapterIndex: Int,
        scrollFraction: Float,
    ) {
        if (chapterIndex == activeChapterIndex) {
            activeScrollFraction = scrollFraction
            publishReadingPosition()
            _uiState.update { current ->
                current.copy(
                    targetScrollFraction = scrollFraction,
                    scrollRequestId = current.scrollRequestId + 1,
                    isCurrentPositionBookmarked = isPositionBookmarked(
                        bookmarks = current.bookmarks,
                        chapterIndex = activeChapterIndex,
                        scrollFraction = scrollFraction,
                    ),
                )
            }
            scheduleDebouncedSave()
        } else {
            navigateToChapter(
                targetChapterIndex = chapterIndex,
                targetScrollFraction = scrollFraction,
            )
        }
    }

    private fun publishReadingPosition() {
        _readingPosition.value = EpubPositionMapper.toSliderValue(
            chapterIndex = activeChapterIndex,
            scrollFraction = activeScrollFraction,
            chapterCount = activeChapterCount,
        )
    }

    fun onScrollFractionChanged(scrollFraction: Float) {
        if (activeBookId == null || activeChapterCount <= 0) return
        val clamped = scrollFraction.coerceIn(0f, 1f)
        activeScrollFraction = clamped
        publishReadingPosition()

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

    fun setKeepScreenOn(enabled: Boolean) {
        _uiState.update { current -> current.copy(keepScreenOn = enabled) }
        viewModelScope.launch {
            keepScreenOnRepository.setKeepScreenOn(enabled)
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

    fun onTextSelectionChanged(hasSelection: Boolean, previewText: String) {
        _uiState.update { current ->
            current.copy(
                hasTextSelection = hasSelection,
                selectedPreviewText = if (hasSelection) previewText else "",
            )
        }
    }

    fun addHighlight(startOffset: Int, selectedText: String) {
        val bookId = activeBookId ?: return
        val chapterIndex = activeChapterIndex
        if (activeChapterCount <= 0) return
        _uiState.update { current ->
            current.copy(hasTextSelection = false, selectedPreviewText = "")
        }
        viewModelScope.launch {
            epubHighlightRepository.addHighlight(
                bookId = bookId,
                chapterIndex = chapterIndex,
                startOffset = startOffset,
                selectedText = selectedText,
            )
        }
    }

    fun onHighlightClicked(highlightId: Long) {
        val found = _uiState.value.highlights.firstOrNull { it.id == highlightId } ?: return
        _uiState.update { current -> current.copy(clickedHighlight = found) }
    }

    fun dismissClickedHighlight() {
        _uiState.update { current -> current.copy(clickedHighlight = null) }
    }

    fun deleteHighlight(highlightId: Long) {
        _uiState.update { current ->
            val nextClicked = if (current.clickedHighlight?.id == highlightId) null else current.clickedHighlight
            current.copy(clickedHighlight = nextClicked)
        }
        viewModelScope.launch {
            epubHighlightRepository.deleteHighlight(highlightId)
        }
    }

    fun jumpToHighlight(highlight: EpubHighlightItem) {
        val totalChapters = activeChapterCount
        if (activeBookId == null || totalChapters <= 0) return
        val targetChapter = epubHighlightRepository.resolveTargetChapterIndex(
            highlightChapterIndex = highlight.chapterIndex,
            totalChapters = totalChapters,
        )
        if (targetChapter == activeChapterIndex) {
            _uiState.update { current ->
                current.copy(
                    targetHighlightId = highlight.id,
                    highlightScrollRequestId = current.highlightScrollRequestId + 1,
                )
            }
        } else {
            activeChapterIndex = targetChapter
            activeScrollFraction = 0f
            publishReadingPosition()
            loadChapterIntoState(
                chapterIndex = targetChapter,
                targetScrollFraction = 0f,
                theme = _uiState.value.readerTheme,
                targetHighlightId = highlight.id,
            )
            scheduleDebouncedSave()
        }
    }

    fun onSearchQueryChanged(query: String) {
        if (query.isBlank()) {
            searchJob?.cancel()
            _uiState.update { current ->
                current.copy(
                    searchState = EpubSearchUiState(query = query),
                )
            }
        } else {
            _uiState.update { current ->
                current.copy(
                    searchState = current.searchState.copy(query = query),
                )
            }
        }
    }

    fun submitSearch() {
        if (activeBookId == null || activeChapterCount <= 0) return
        val query = _uiState.value.searchState.query
        if (query.isBlank()) {
            searchJob?.cancel()
            _uiState.update { current ->
                current.copy(searchState = EpubSearchUiState(query = query))
            }
            return
        }

        searchJob?.cancel()
        _uiState.update { current ->
            current.copy(
                searchState = current.searchState.copy(
                    isSearching = true,
                    hasSearched = false,
                ),
            )
        }
        searchJob = viewModelScope.launch {
            val results = EpubTextSearchEngine.searchBook(
                documentController = documentController,
                query = query,
            )
            _uiState.update { current ->
                current.copy(
                    searchState = current.searchState.copy(
                        isSearching = false,
                        hasSearched = true,
                        results = results,
                    ),
                )
            }
        }
    }

    fun jumpToSearchResult(result: EpubSearchResult) {
        val totalChapters = activeChapterCount
        if (activeBookId == null || totalChapters <= 0) return
        val targetChapter = result.chapterIndex.coerceIn(0, totalChapters - 1)
        if (targetChapter == activeChapterIndex) {
            _uiState.update { current ->
                current.copy(
                    searchHitOccurrence = result.occurrenceInChapter,
                    searchHitQuery = result.matchedText,
                    searchHitRequestId = current.searchHitRequestId + 1,
                )
            }
        } else {
            activeChapterIndex = targetChapter
            activeScrollFraction = 0f
            publishReadingPosition()
            loadChapterIntoState(
                chapterIndex = targetChapter,
                targetScrollFraction = 0f,
                theme = _uiState.value.readerTheme,
                searchHitOccurrence = result.occurrenceInChapter,
                searchHitQuery = result.matchedText,
            )
            scheduleDebouncedSave()
        }
    }

    fun closeBook() {
        saveProgressImmediately()
        openJob?.cancel()
        chapterJob?.cancel()
        bookmarkObserveJob?.cancel()
        highlightObserveJob?.cancel()
        searchJob?.cancel()
        debounceSaveJob?.cancel()

        activeBookId = null
        activeChapterCount = 0
        activeChapterIndex = 0
        activeScrollFraction = 0f
        lastPersistedProgress = null
        lastPersistedCompleted = false
        publishReadingPosition()

        _uiState.update { current ->
            EpubReaderUiState(
                isLoading = true,
                fontSizePercent = current.fontSizePercent,
                canDecreaseFontSize = current.canDecreaseFontSize,
                canIncreaseFontSize = current.canIncreaseFontSize,
                readerTheme = current.readerTheme,
                keepScreenOn = current.keepScreenOn,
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
        publishReadingPosition()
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
        targetHighlightId: Long? = null,
        searchHitOccurrence: Int = 0,
        searchHitQuery: String? = null,
    ) {
        chapterJob?.cancel()
        _uiState.update {
            it.copy(
                isChapterLoading = true,
                hasTextSelection = false,
                selectedPreviewText = "",
            )
        }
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
                    currentChapterHighlights = current.highlights.filter { it.chapterIndex == chapterIndex },
                    targetHighlightId = targetHighlightId,
                    highlightScrollRequestId = if (targetHighlightId != null) {
                        current.highlightScrollRequestId + 1
                    } else {
                        current.highlightScrollRequestId
                    },
                    searchHitOccurrence = searchHitOccurrence,
                    searchHitQuery = searchHitQuery,
                    searchHitRequestId = if (!searchHitQuery.isNullOrBlank()) {
                        current.searchHitRequestId + 1
                    } else {
                        current.searchHitRequestId
                    },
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

    private fun startObservingHighlights(bookId: Long) {
        highlightObserveJob?.cancel()
        highlightObserveJob = viewModelScope.launch {
            epubHighlightRepository.observeHighlightsForBook(
                bookId = bookId,
                chapterTitleProvider = { chapterIndex -> documentController.getChapterTitle(chapterIndex) },
            ).collect { items ->
                _uiState.update { current ->
                    current.copy(
                        highlights = items,
                        currentChapterHighlights = items.filter { it.chapterIndex == current.currentChapterIndex },
                    )
                }
            }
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
                        epubHighlightRepository = EpubHighlightRepository(
                            epubHighlightDao = database.epubHighlightDao(),
                        ),
                        epubFontSizeRepository = EpubFontSizeRepository(
                            preferences = EpubFontSizePreferences(appContext),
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
