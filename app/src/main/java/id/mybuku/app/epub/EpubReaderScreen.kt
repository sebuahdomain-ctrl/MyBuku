package id.mybuku.app.epub

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.mutableStateOf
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
import id.mybuku.app.pengaturan.ReaderTheme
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
    var showBookmarkList by rememberSaveable(bookId) { mutableStateOf(false) }

    val isDarkTheme = uiState.readerTheme == ReaderTheme.DARK
    val backgroundColor = if (isDarkTheme) Color.Black else Color.White
    val contentColor = if (isDarkTheme) Color.White else Color.Black

    ReadingTimeTracker()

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
                                onClick = { showBookmarkList = true },
                                colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                                modifier = Modifier.testTag("tombol-daftar-tanda-epub"),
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

                        HorizontalDivider()

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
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
                                            resourceProvider = { path ->
                                                viewModel.documentController.openResourceStream(path)
                                            }
                                        }
                                    },
                                    update = { webView ->
                                        webView.onScrollFractionChanged = { fraction ->
                                            viewModel.onScrollFractionChanged(fraction)
                                        }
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
                                        )
                                    },
                                    onRelease = { webView ->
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

                        if (showBookmarkList) {
                            EpubBookmarkListDialog(
                                bookmarks = uiState.bookmarks,
                                backgroundColor = backgroundColor,
                                contentColor = contentColor,
                                onSelectBookmark = { bookmark ->
                                    showBookmarkList = false
                                    viewModel.jumpToBookmark(bookmark)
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

@Composable
private fun EpubBookmarkListDialog(
    bookmarks: List<EpubBookmarkItem>,
    backgroundColor: Color,
    contentColor: Color,
    onSelectBookmark: (EpubBookmarkItem) -> Unit,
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
                    modifier = Modifier.testTag("teks-belum-ada-tanda-epub"),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .testTag("daftar-tanda-epub"),
                ) {
                    items(
                        items = bookmarks,
                        key = { bookmark -> bookmark.id },
                    ) { bookmark ->
                        val scrollPercent = (bookmark.scrollFraction * 100f).roundToInt().coerceIn(0, 100)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectBookmark(bookmark) }
                                .padding(vertical = 8.dp)
                                .testTag("baris-tanda-epub"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Bab ${bookmark.chapterIndex + 1} ($scrollPercent%)",
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { onDeleteBookmark(bookmark.id) },
                                colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                                modifier = Modifier.testTag("tombol-hapus-tanda-epub"),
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
