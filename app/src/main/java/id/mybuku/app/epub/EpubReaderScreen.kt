package id.mybuku.app.epub

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.mybuku.app.baca.blockTapsBehind
import id.mybuku.app.baca.rememberReaderBarsState
import id.mybuku.app.cari.EpubSearchDialog
import id.mybuku.app.highlight.DeleteHighlightDialog
import id.mybuku.app.highlight.HighlightSelectionBar
import id.mybuku.app.pengaturan.KeepScreenOnEffect
import id.mybuku.app.pengaturan.KeepScreenOnOption
import id.mybuku.app.panel.BookmarkHighlightPanel
import id.mybuku.app.panel.PanelRow
import id.mybuku.app.panel.toPanelSnippet
import id.mybuku.app.pengaturan.ReaderTheme
import id.mybuku.app.posisi.EpubPositionSlider
import id.mybuku.app.statistik.ReadingTimeTracker
import kotlin.math.roundToInt

/** Plain EPUB reading screen with chapter navigation, font sizing, bookmarks, and theme toggle. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EpubReaderScreen(
    bookId: Long,
    bookUri: String,
    bookTitle: String,
    viewModel: EpubReaderViewModel,
    onBack: () -> Unit,
    onOpenFailed: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showBookmarkHighlightPanel by rememberSaveable(bookId) { mutableStateOf(false) }
    val barsState = rememberReaderBarsState(bookId)
    var showSearchDialog by rememberSaveable(bookId) { mutableStateOf(false) }
    var activeWebView by remember(bookId) { mutableStateOf<EpubWebView?>(null) }

    val isDarkTheme = uiState.readerTheme == ReaderTheme.DARK
    val backgroundColor = if (isDarkTheme) Color.Black else Color.White
    val contentColor = if (isDarkTheme) Color.White else Color.Black

    ReadingTimeTracker()
    KeepScreenOnEffect(enabled = uiState.keepScreenOn)

    val handleBack = {
        viewModel.saveProgressImmediately()
        onBack()
    }

    LaunchedEffect(bookId, bookUri) {
        viewModel.openBook(
            bookId = bookId,
            uriString = bookUri,
            fallbackTitle = bookTitle,
        )
    }

    DisposableEffect(bookId, bookUri) {
        onDispose {
            viewModel.closeBook()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.saveProgressImmediately()
    }

    BackHandler(onBack = handleBack)

    val openError = uiState.openErrorMessage
    LaunchedEffect(openError) {
        if (openError != null) {
            onOpenFailed(openError)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
            .testTag("latar-layar-baca-epub"),
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .testTag("layar-baca-epub"),
            ) {
                when {
                    uiState.isLoading -> {
                        EpubTopBar(
                            chapterIndicatorText = "Membuka buku...",
                            contentColor = contentColor,
                            onBack = handleBack,
                        )
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = "Memuat EPUB...")
                        }
                    }

                    uiState.chapterCount > 0 -> {
                        val currentChapterNumber = uiState.currentChapterIndex + 1

                        Box(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                val chapterHtml = uiState.currentChapterHtml
                                if (chapterHtml != null) {
                                    AndroidView(
                                        factory = { context ->
                                            EpubWebView(context).apply {
                                                layoutParams = ViewGroup.LayoutParams(
                                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                                )
                                                onScrollFractionChanged = { fraction ->
                                                    viewModel.onScrollFractionChanged(fraction)
                                                }
                                                onSelectionStateChanged = { hasSelection, previewText ->
                                                    viewModel.onTextSelectionChanged(hasSelection, previewText)
                                                }
                                                onHighlightClicked = { highlightId ->
                                                    viewModel.onHighlightClicked(highlightId)
                                                }
                                                onHighlightCaptured = { startOffset, selectedText ->
                                                    viewModel.addHighlight(startOffset, selectedText)
                                                }
                                                onCenterTap = { barsState.toggle() }
                                                resourceProvider = { path ->
                                                    viewModel.documentController.openResourceStream(path)
                                                }
                                                activeWebView = this
                                            }
                                        },
                                        update = { webView ->
                                            activeWebView = webView
                                            webView.onScrollFractionChanged = { fraction ->
                                                viewModel.onScrollFractionChanged(fraction)
                                            }
                                            webView.onSelectionStateChanged = { hasSelection, previewText ->
                                                viewModel.onTextSelectionChanged(hasSelection, previewText)
                                            }
                                            webView.onHighlightClicked = { highlightId ->
                                                viewModel.onHighlightClicked(highlightId)
                                            }
                                            webView.onHighlightCaptured = { startOffset, selectedText ->
                                                viewModel.addHighlight(startOffset, selectedText)
                                            }
                                            webView.onCenterTap = { barsState.toggle() }
                                            webView.resourceProvider = { path ->
                                                viewModel.documentController.openResourceStream(path)
                                            }
                                            webView.renderState(
                                                chapterVersion = uiState.chapterLoadVersion,
                                                scrollRequestId = uiState.scrollRequestId,
                                                baseUrl = uiState.currentChapterBaseUrl,
                                                html = chapterHtml,
                                                targetScrollFraction = uiState.targetScrollFraction,
                                                fontSizePercent = uiState.fontSizePercent,
                                                theme = uiState.readerTheme,
                                                chapterHighlights = uiState.currentChapterHighlights,
                                                highlightScrollRequestId = uiState.highlightScrollRequestId,
                                                targetHighlightId = uiState.targetHighlightId,
                                                searchHitRequestId = uiState.searchHitRequestId,
                                                searchHitOccurrence = uiState.searchHitOccurrence,
                                                searchHitQuery = uiState.searchHitQuery,
                                            )
                                        },
                                        onRelease = { webView ->
                                            if (activeWebView === webView) {
                                                activeWebView = null
                                            }
                                            webView.releaseResources()
                                        },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("teks-bab"),
                                    )
                                }

                                if (uiState.isChapterLoading) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(text = "Memuat bab...")
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .fillMaxWidth(),
                            ) {
                                if (barsState.isVisible) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(backgroundColor)
                                            .blockTapsBehind(),
                                    ) {
                                EpubTopBar(
                                    chapterIndicatorText = "Bab $currentChapterNumber dari ${uiState.chapterCount}",
                                    contentColor = contentColor,
                                    onBack = handleBack,
                                )

                                if (uiState.bookTitle.isNotBlank()) {
                                    Text(
                                        text = uiState.bookTitle,
                                        color = contentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp)
                                            .testTag("teks-judul-epub"),
                                    )
                                }

                                FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    TextButton(
                                        onClick = { viewModel.goToPreviousChapter() },
                                        enabled = uiState.currentChapterIndex > 0,
                                        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                                        modifier = Modifier.testTag("tombol-bab-sebelumnya"),
                                    ) {
                                        Text(text = "Bab sebelumnya")
                                    }

                                    TextButton(
                                        onClick = { viewModel.goToNextChapter() },
                                        enabled = uiState.currentChapterIndex < uiState.chapterCount - 1,
                                        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                                        modifier = Modifier.testTag("tombol-bab-berikutnya"),
                                    ) {
                                        Text(text = "Bab berikutnya")
                                    }

                                    TextButton(
                                        onClick = { viewModel.decreaseFontSize() },
                                        enabled = uiState.canDecreaseFontSize,
                                        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                                        modifier = Modifier.testTag("tombol-huruf-kecil"),
                                    ) {
                                        Text(text = "Huruf lebih kecil")
                                    }

                                    TextButton(
                                        onClick = { viewModel.increaseFontSize() },
                                        enabled = uiState.canIncreaseFontSize,
                                        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                                        modifier = Modifier.testTag("tombol-huruf-besar"),
                                    ) {
                                        Text(text = "Huruf lebih besar")
                                    }

                                    TextButton(
                                        onClick = { viewModel.toggleBookmark() },
                                        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                                        modifier = Modifier.testTag("tombol-tandai-halaman-epub"),
                                    ) {
                                        Text(
                                            text = if (uiState.isCurrentPositionBookmarked) {
                                                "Hapus tanda"
                                            } else {
                                                "Tandai halaman ini"
                                            },
                                        )
                                    }

                                    TextButton(
                                        onClick = { showBookmarkHighlightPanel = true },
                                        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                                        modifier = Modifier.testTag("tombol-tanda-highlight"),
                                    ) {
                                        Text(text = "Tanda dan highlight")
                                    }

                                    TextButton(
                                        onClick = { showSearchDialog = true },
                                        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                                        modifier = Modifier.testTag("tombol-cari"),
                                    ) {
                                        Text(text = "Cari")
                                    }

                                    TextButton(
                                        onClick = { viewModel.toggleTheme() },
                                        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                                        modifier = Modifier.testTag("tombol-ganti-tema"),
                                    ) {
                                        Text(text = "Ganti tema")
                                    }

                                    KeepScreenOnOption(
                                        enabled = uiState.keepScreenOn,
                                        contentColor = contentColor,
                                        backgroundColor = backgroundColor,
                                        onToggle = { enabled -> viewModel.setKeepScreenOn(enabled) },
                                    )
                                }

                                    HorizontalDivider()
                                    }
                                }

                                if (uiState.hasTextSelection) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(backgroundColor)
                                            .blockTapsBehind(),
                                    ) {
                                        HighlightSelectionBar(
                                            selectedPreviewText = uiState.selectedPreviewText,
                                            contentColor = contentColor,
                                            onCreateHighlight = { activeWebView?.captureCurrentSelection() },
                                        )
                                    }
                                }
                            }

                            if (barsState.isVisible) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .background(backgroundColor)
                                        .blockTapsBehind(),
                                ) {
                                    EpubPositionSlider(
                                        positionFlow = viewModel.readingPosition,
                                        chapterCount = uiState.chapterCount,
                                        contentColor = contentColor,
                                        onJump = { sliderValue -> viewModel.jumpToReadingPosition(sliderValue) },
                                    )
                                }
                            }

                            if (showBookmarkHighlightPanel) {
                                val panelBookmarks = remember(uiState.bookmarks) {
                                    uiState.bookmarks.map { bookmark ->
                                        val scrollPercent = (bookmark.scrollFraction * 100f).roundToInt().coerceIn(0, 100)
                                        PanelRow(
                                            id = bookmark.id,
                                            title = "Bab ${bookmark.chapterIndex + 1} ($scrollPercent%)",
                                        )
                                    }
                                }
                                val panelHighlights = remember(uiState.highlights) {
                                    uiState.highlights.map { highlight ->
                                        PanelRow(
                                            id = highlight.id,
                                            title = highlight.chapterTitle,
                                            subtitle = highlight.selectedText.toPanelSnippet(maxLength = 120),
                                        )
                                    }
                                }
                                BookmarkHighlightPanel(
                                    bookmarks = panelBookmarks,
                                    highlights = panelHighlights,
                                    backgroundColor = backgroundColor,
                                    contentColor = contentColor,
                                    onSelectBookmark = { bookmarkId ->
                                        val bookmark = uiState.bookmarks.firstOrNull { it.id == bookmarkId }
                                        if (bookmark != null) {
                                            showBookmarkHighlightPanel = false
                                            viewModel.jumpToBookmark(bookmark)
                                        }
                                    },
                                    onDeleteBookmark = { bookmarkId ->
                                        viewModel.deleteBookmark(bookmarkId)
                                    },
                                    onSelectHighlight = { highlightId ->
                                        val highlight = uiState.highlights.firstOrNull { it.id == highlightId }
                                        if (highlight != null) {
                                            showBookmarkHighlightPanel = false
                                            viewModel.jumpToHighlight(highlight)
                                        }
                                    },
                                    onDeleteHighlight = { highlightId ->
                                        viewModel.deleteHighlight(highlightId)
                                    },
                                    onDismiss = { showBookmarkHighlightPanel = false },
                                )
                            }

                            if (showSearchDialog) {
                                EpubSearchDialog(
                                    searchState = uiState.searchState,
                                    backgroundColor = backgroundColor,
                                    contentColor = contentColor,
                                    onQueryChange = { query -> viewModel.onSearchQueryChanged(query) },
                                    onSubmitSearch = { viewModel.submitSearch() },
                                    onSelectResult = { result ->
                                        showSearchDialog = false
                                        viewModel.jumpToSearchResult(result)
                                    },
                                    onDismiss = { showSearchDialog = false },
                                )
                            }

                            val clickedHighlight = uiState.clickedHighlight
                            if (clickedHighlight != null) {
                                DeleteHighlightDialog(
                                    highlight = clickedHighlight,
                                    backgroundColor = backgroundColor,
                                    contentColor = contentColor,
                                    onDeleteHighlight = { highlightId ->
                                        viewModel.deleteHighlight(highlightId)
                                    },
                                    onDismiss = { viewModel.dismissClickedHighlight() },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EpubTopBar(
    chapterIndicatorText: String,
    contentColor: Color,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = onBack,
            colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
            modifier = Modifier.testTag("tombol-kembali"),
        ) {
            Text(text = "Kembali")
        }

        Text(
            text = chapterIndicatorText,
            color = contentColor,
            modifier = Modifier
                .padding(end = 8.dp)
                .testTag("teks-nomor-bab"),
        )
    }
}
