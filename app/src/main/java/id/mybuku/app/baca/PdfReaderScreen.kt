package id.mybuku.app.baca

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.mybuku.app.pengaturan.ReaderTheme
import id.mybuku.app.tanda.BookmarkItem
import kotlinx.coroutines.launch

private val DARK_THEME_INVERT_COLOR_FILTER = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** Plain PDF reading screen with progress restoration, bookmarks, and light/dark theme toggle. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PdfReaderScreen(
    bookId: Long,
    bookUri: String,
    viewModel: PdfReaderViewModel,
    onBack: () -> Unit,
    onOpenFailed: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    var showBookmarkList by rememberSaveable(bookId) { mutableStateOf(false) }

    val isDarkTheme = uiState.readerTheme == ReaderTheme.DARK
    val backgroundColor = if (isDarkTheme) Color.Black else Color.White
    val contentColor = if (isDarkTheme) Color.White else Color.Black
    val pageColorFilter = if (isDarkTheme) DARK_THEME_INVERT_COLOR_FILTER else null

    val handleBack = {
        viewModel.saveProgressImmediately()
        onBack()
    }

    LaunchedEffect(bookId, bookUri) {
        viewModel.openBook(bookId = bookId, uriString = bookUri)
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
            .testTag("latar-layar-baca"),
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .testTag("layar-baca"),
            ) {
                when {
                    uiState.isLoading -> {
                        ReaderTopBar(
                            pageIndicatorText = "Membuka buku...",
                            contentColor = contentColor,
                            onBack = handleBack,
                        )
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = "Memuat PDF...")
                        }
                    }

                    uiState.pageCount > 0 -> {
                        key(bookId, uiState.pageCount) {
                            val pagerState = rememberPagerState(
                                initialPage = uiState.initialPageIndex.coerceIn(0, uiState.pageCount - 1),
                                pageCount = { uiState.pageCount },
                            )
                            val currentPageNumber = pagerState.currentPage + 1
                            val isCurrentPageBookmarked = currentPageNumber in uiState.bookmarkedPages

                            LaunchedEffect(pagerState) {
                                snapshotFlow { pagerState.currentPage to pagerState.isScrollInProgress }
                                    .collect { (page, isScrolling) ->
                                        viewModel.onPageStateChanged(
                                            pageIndex = page,
                                            isScrolling = isScrolling,
                                        )
                                    }
                            }

                            ReaderTopBar(
                                pageIndicatorText = "Halaman $currentPageNumber dari ${uiState.pageCount}",
                                contentColor = contentColor,
                                onBack = handleBack,
                            )

                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                TextButton(
                                    onClick = { viewModel.toggleBookmark(currentPageNumber) },
                                    colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                                    modifier = Modifier.testTag("tombol-tandai-halaman"),
                                ) {
                                    Text(
                                        text = if (isCurrentPageBookmarked) {
                                            "Hapus tanda"
                                        } else {
                                            "Tandai halaman ini"
                                        },
                                    )
                                }

                                TextButton(
                                    onClick = { showBookmarkList = true },
                                    colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                                    modifier = Modifier.testTag("tombol-daftar-tanda"),
                                ) {
                                    Text(text = "Daftar tanda")
                                }

                                TextButton(
                                    onClick = { viewModel.toggleTheme() },
                                    colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                                    modifier = Modifier.testTag("tombol-ganti-tema"),
                                ) {
                                    Text(text = "Ganti tema")
                                }
                            }

                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                            ) {
                                val targetWidthPx = constraints.maxWidth.coerceAtLeast(1)

                                LaunchedEffect(pagerState.currentPage, uiState.pageCount, targetWidthPx) {
                                    viewModel.preloadAdjacentPages(
                                        currentPage = pagerState.currentPage,
                                        pageCount = uiState.pageCount,
                                        targetWidthPx = targetWidthPx,
                                    )
                                }

                                HorizontalPager(
                                    state = pagerState,
                                    beyondViewportPageCount = 1,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("halaman-pdf"),
                                ) { pageIndex ->
                                    PdfPageView(
                                        pageIndex = pageIndex,
                                        targetWidthPx = targetWidthPx,
                                        colorFilter = pageColorFilter,
                                        viewModel = viewModel,
                                    )
                                }
                            }

                            if (showBookmarkList) {
                                BookmarkListDialog(
                                    bookmarks = uiState.bookmarks,
                                    backgroundColor = backgroundColor,
                                    contentColor = contentColor,
                                    onSelectBookmark = { bookmark ->
                                        showBookmarkList = false
                                        val targetIndex = viewModel.resolveBookmarkTargetPageIndex(
                                            bookmarkPageNumber = bookmark.pageNumber,
                                            totalPages = uiState.pageCount,
                                        )
                                        coroutineScope.launch {
                                            pagerState.scrollToPage(targetIndex)
                                            viewModel.onPageStateChanged(
                                                pageIndex = targetIndex,
                                                isScrolling = false,
                                            )
                                        }
                                    },
                                    onDeleteBookmark = { bookmarkId ->
                                        viewModel.deleteBookmark(bookmarkId)
                                    },
                                    onDismiss = { showBookmarkList = false },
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
private fun ReaderTopBar(
    pageIndicatorText: String,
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
            text = pageIndicatorText,
            color = contentColor,
            modifier = Modifier
                .padding(end = 8.dp)
                .testTag("teks-nomor-halaman"),
        )
    }
}

@Composable
private fun BookmarkListDialog(
    bookmarks: List<BookmarkItem>,
    backgroundColor: Color,
    contentColor: Color,
    onSelectBookmark: (BookmarkItem) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = backgroundColor,
        titleContentColor = contentColor,
        textContentColor = contentColor,
        title = {
            Text(text = "Daftar tanda")
        },
        text = {
            if (bookmarks.isEmpty()) {
                Text(
                    text = "Belum ada tanda halaman",
                    modifier = Modifier.testTag("teks-belum-ada-tanda"),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .testTag("daftar-tanda"),
                ) {
                    items(
                        items = bookmarks,
                        key = { bookmark -> bookmark.id },
                    ) { bookmark ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectBookmark(bookmark) }
                                .padding(vertical = 8.dp)
                                .testTag("baris-tanda"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Halaman ${bookmark.pageNumber}",
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { onDeleteBookmark(bookmark.id) },
                                colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                                modifier = Modifier.testTag("tombol-hapus-tanda"),
                            ) {
                                Text(text = "Hapus")
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
            ) {
                Text(text = "Tutup")
            }
        },
    )
}

@Composable
private fun PdfPageView(
    pageIndex: Int,
    targetWidthPx: Int,
    colorFilter: ColorFilter?,
    viewModel: PdfReaderViewModel,
) {
    val pageBitmap by produceState<Bitmap?>(
        initialValue = viewModel.getCachedPage(pageIndex),
        key1 = pageIndex,
        key2 = targetWidthPx,
    ) {
        if (value == null) {
            value = viewModel.loadPage(pageIndex, targetWidthPx)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = pageBitmap
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Halaman ${pageIndex + 1}",
                contentScale = ContentScale.Fit,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(text = "Memuat halaman...")
        }
    }
}
