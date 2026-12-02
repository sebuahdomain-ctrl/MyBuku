package id.mybuku.app.baca

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Plain PDF reading screen backed by Android PdfRenderer and HorizontalPager. */
@Composable
fun PdfReaderScreen(
    bookUri: String,
    viewModel: PdfReaderViewModel,
    onBack: () -> Unit,
    onOpenFailed: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(bookUri) {
        viewModel.openBook(bookUri)
    }

    DisposableEffect(bookUri) {
        onDispose {
            viewModel.closeBook()
        }
    }

    BackHandler {
        onBack()
    }

    val openError = uiState.openErrorMessage
    LaunchedEffect(openError) {
        if (openError != null) {
            onOpenFailed(openError)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .testTag("layar-baca"),
    ) {
        when {
            uiState.isLoading -> {
                ReaderTopBar(
                    pageIndicatorText = "Membuka buku...",
                    onBack = onBack,
                )
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = "Memuat PDF...")
                }
            }

            uiState.pageCount > 0 -> {
                val pagerState = rememberPagerState(
                    pageCount = { uiState.pageCount },
                )

                ReaderTopBar(
                    pageIndicatorText = "Halaman ${pagerState.currentPage + 1} dari ${uiState.pageCount}",
                    onBack = onBack,
                )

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
                            viewModel = viewModel,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderTopBar(
    pageIndicatorText: String,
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
            modifier = Modifier.testTag("tombol-kembali"),
        ) {
            Text(text = "Kembali")
        }

        Text(
            text = pageIndicatorText,
            modifier = Modifier
                .padding(end = 8.dp)
                .testTag("teks-nomor-halaman"),
        )
    }
}

@Composable
private fun PdfPageView(
    pageIndex: Int,
    targetWidthPx: Int,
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
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(text = "Memuat halaman...")
        }
    }
}
