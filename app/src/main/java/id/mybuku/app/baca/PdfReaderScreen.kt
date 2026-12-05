package id.mybuku.app.baca

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.mybuku.app.pengaturan.KeepScreenOnEffect
import id.mybuku.app.pengaturan.KeepScreenOnOption
import id.mybuku.app.pengaturan.ReaderTheme
import id.mybuku.app.statistik.ReadingTimeTracker
import id.mybuku.app.panel.BookmarkHighlightPanel
import id.mybuku.app.panel.PanelRow
import id.mybuku.app.posisi.ReadingPositionSlider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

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
    var showBookmarkHighlightPanel by rememberSaveable(bookId) { mutableStateOf(false) }
    val barsState = rememberReaderBarsState(bookId)

    val isDarkTheme = uiState.readerTheme == ReaderTheme.DARK
    val backgroundColor = if (isDarkTheme) Color.Black else Color.White
    val contentColor = if (isDarkTheme) Color.White else Color.Black
    val pageColorFilter = if (isDarkTheme) DARK_THEME_INVERT_COLOR_FILTER else null

    ReadingTimeTracker()
    KeepScreenOnEffect(enabled = uiState.keepScreenOn)

    val handleBack = {
        viewModel.saveProgressImmediately()
        viewModel.saveZoomImmediately()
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
        viewModel.saveZoomImmediately()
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
                            var zoomState by rememberSaveable(bookId, stateSaver = PdfZoomState.Saver) {
                                mutableStateOf(PdfZoomState(scale = uiState.initialZoomScale))
                            }
                            var lastKnownPageIndex by rememberSaveable(bookId) {
                                mutableStateOf(pagerState.currentPage)
                            }
                            var isGestureActive by remember { mutableStateOf(false) }
                            var currentPageSize by remember(bookId) { mutableStateOf<PdfPageSize?>(null) }

                            val currentPageNumber = pagerState.currentPage + 1
                            val isCurrentPageBookmarked = currentPageNumber in uiState.bookmarkedPages

                            val navigateToPage: (Int) -> Unit = { targetIndex ->
                                val clampedTarget = targetIndex.coerceIn(0, uiState.pageCount - 1)
                                if (clampedTarget != pagerState.currentPage) {
                                    lastKnownPageIndex = clampedTarget
                                    zoomState = PdfZoomController.resetPan(zoomState)
                                    coroutineScope.launch {
                                        pagerState.scrollToPage(clampedTarget)
                                        viewModel.onPageStateChanged(
                                            pageIndex = clampedTarget,
                                            isScrolling = false,
                                        )
                                    }
                                }
                            }

                            LaunchedEffect(pagerState) {
                                snapshotFlow { pagerState.currentPage to pagerState.isScrollInProgress }
                                    .collect { (page, isScrolling) ->
                                        viewModel.onPageStateChanged(
                                            pageIndex = page,
                                            isScrolling = isScrolling,
                                        )
                                    }
                            }

                            LaunchedEffect(pagerState.currentPage) {
                                if (pagerState.currentPage != lastKnownPageIndex) {
                                    lastKnownPageIndex = pagerState.currentPage
                                    zoomState = PdfZoomController.resetPan(zoomState)
                                }
                                currentPageSize = viewModel.getCachedPageSize(pagerState.currentPage)
                            }

                            Box(modifier = Modifier.fillMaxSize()) {
                                BoxWithConstraints(
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    val viewportWidthPx = constraints.maxWidth.coerceAtLeast(1)
                                    val viewportHeightPx = constraints.maxHeight.coerceAtLeast(1)
                                    val viewportWidthFloat = viewportWidthPx.toFloat()
                                    val viewportHeightFloat = viewportHeightPx.toFloat()

                                    LaunchedEffect(viewportWidthFloat, viewportHeightFloat, currentPageSize) {
                                        zoomState = PdfZoomController.clampState(
                                            state = zoomState,
                                            viewportWidthPx = viewportWidthFloat,
                                            viewportHeightPx = viewportHeightFloat,
                                            pageSize = currentPageSize,
                                        )
                                    }

                                    LaunchedEffect(pagerState.currentPage, uiState.pageCount, viewportWidthPx) {
                                        viewModel.preloadAdjacentPages(
                                            currentPage = pagerState.currentPage,
                                            pageCount = uiState.pageCount,
                                            targetWidthPx = viewportWidthPx,
                                        )
                                    }

                                    val latestZoomState by rememberUpdatedState(zoomState)
                                    val latestPageSize by rememberUpdatedState(currentPageSize)
                                    val latestViewportWidth by rememberUpdatedState(viewportWidthFloat)
                                    val latestViewportHeight by rememberUpdatedState(viewportHeightFloat)
                                    val latestCurrentPage by rememberUpdatedState(pagerState.currentPage)
                                    val latestPageCount by rememberUpdatedState(uiState.pageCount)
                                    val latestNavigateToPage by rememberUpdatedState(navigateToPage)

                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clipToBounds()
                                            .testTag("halaman-pdf-zoom")
                                            .pointerInput(bookId) {
                                                awaitEachGesture {
                                                    val firstDown = awaitFirstDown(
                                                        requireUnconsumed = false,
                                                        pass = PointerEventPass.Initial,
                                                    )
                                                    val startPos = firstDown.position
                                                    var maxPointers = 1
                                                    var previousPressedCount = 1
                                                    var wasMultiTouch = false
                                                    var exceededTouchSlop = false
                                                    var didTransformZoom = false
                                                    val touchSlop = viewConfiguration.touchSlop

                                                    while (true) {
                                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                                        val pressedPointers = event.changes.filter { it.pressed }
                                                        val pressedCount = pressedPointers.size

                                                        if (pressedCount >= 2) {
                                                            maxPointers = maxOf(maxPointers, pressedCount)
                                                            wasMultiTouch = true
                                                        }

                                                        if (pressedCount == 1 && !wasMultiTouch) {
                                                            val distance = (pressedPointers[0].position - startPos).getDistance()
                                                            if (distance > touchSlop) {
                                                                exceededTouchSlop = true
                                                            }
                                                        } else if (pressedCount == 0 && !wasMultiTouch && maxPointers == 1) {
                                                            val releaseChange = event.changes.firstOrNull { it.id == firstDown.id }
                                                            if (releaseChange != null && (releaseChange.position - startPos).getDistance() > touchSlop) {
                                                                exceededTouchSlop = true
                                                            }
                                                        }

                                                        val activeZoom = latestZoomState
                                                        val pageSize = latestPageSize
                                                        val viewW = latestViewportWidth
                                                        val viewH = latestViewportHeight

                                                        if (pressedCount >= 2) {
                                                            isGestureActive = true
                                                            if (pressedCount == previousPressedCount) {
                                                                val zoomChange = event.calculateZoom()
                                                                val panChange = event.calculatePan()
                                                                val centroid = event.calculateCentroid(useCurrent = true)
                                                                val nextState = PdfZoomController.applyPinchAndPan(
                                                                    current = activeZoom,
                                                                    zoomChange = zoomChange,
                                                                    panChangeX = panChange.x,
                                                                    panChangeY = panChange.y,
                                                                    centroidX = centroid.x,
                                                                    centroidY = centroid.y,
                                                                    viewportWidthPx = viewW,
                                                                    viewportHeightPx = viewH,
                                                                    pageSize = pageSize,
                                                                )
                                                                if (nextState != activeZoom) {
                                                                    zoomState = nextState
                                                                    viewModel.onZoomScaleChanged(nextState.scale)
                                                                    didTransformZoom = true
                                                                }
                                                            }
                                                            event.changes.forEach { it.consume() }
                                                        } else if (pressedCount == 1 && (activeZoom.isZoomed || wasMultiTouch)) {
                                                            if (activeZoom.isZoomed && (exceededTouchSlop || wasMultiTouch)) {
                                                                isGestureActive = true
                                                                if (pressedCount == previousPressedCount) {
                                                                    val panChange = event.calculatePan()
                                                                    if (panChange != Offset.Zero) {
                                                                        zoomState = PdfZoomController.applyPanOnly(
                                                                            current = activeZoom,
                                                                            panChangeX = panChange.x,
                                                                            panChangeY = panChange.y,
                                                                            viewportWidthPx = viewW,
                                                                            viewportHeightPx = viewH,
                                                                            pageSize = pageSize,
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                            if (exceededTouchSlop || wasMultiTouch) {
                                                                event.changes.forEach { it.consume() }
                                                            }
                                                        }

                                                        previousPressedCount = pressedCount
                                                        if (pressedCount == 0) {
                                                            break
                                                        }
                                                    }

                                                    isGestureActive = false

                                                    if (wasMultiTouch || didTransformZoom) {
                                                        val finalized = PdfZoomController.finalizeZoomAfterGesture(
                                                            state = latestZoomState,
                                                            viewportWidthPx = latestViewportWidth,
                                                            viewportHeightPx = latestViewportHeight,
                                                            pageSize = latestPageSize,
                                                        )
                                                        zoomState = finalized
                                                        viewModel.onZoomScaleChanged(finalized.scale)
                                                        viewModel.saveZoomImmediately()
                                                    } else if (maxPointers == 1 && !exceededTouchSlop) {
                                                        if (ReaderCenterTap.isCenter(startPos.x, latestViewportWidth)) {
                                                            barsState.toggle()
                                                        }
                                                        val targetPage = PdfSideTapNavigator.resolveTargetPageIndexFromTap(
                                                            tapX = startPos.x,
                                                            viewportWidthPx = latestViewportWidth,
                                                            currentPageIndex = latestCurrentPage,
                                                            pageCount = latestPageCount,
                                                        )
                                                        if (targetPage != null) {
                                                            latestNavigateToPage(targetPage)
                                                        }
                                                    }
                                                }
                                            },
                                    ) {
                                        HorizontalPager(
                                            state = pagerState,
                                            beyondViewportPageCount = 1,
                                            userScrollEnabled = !zoomState.isZoomed,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .testTag("halaman-pdf"),
                                        ) { pageIndex ->
                                            PdfPageView(
                                                pageIndex = pageIndex,
                                                isCurrentPage = pageIndex == pagerState.currentPage,
                                                targetWidthPx = viewportWidthPx,
                                                viewportWidthPx = viewportWidthPx,
                                                viewportHeightPx = viewportHeightPx,
                                                zoomState = zoomState,
                                                isGestureActive = isGestureActive,
                                                colorFilter = pageColorFilter,
                                                viewModel = viewModel,
                                                onPageSizeResolved = { resolvedIndex, resolvedSize ->
                                                    if (resolvedIndex == pagerState.currentPage) {
                                                        currentPageSize = resolvedSize
                                                    }
                                                },
                                            )
                                        }

                                        // Left 1/3 and right 1/3 side-tap zones exposed cleanly for UI wiring and accessibility.
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .fillMaxHeight()
                                                .fillMaxWidth(PdfSideTapNavigator.SIDE_ZONE_FRACTION)
                                                .semantics {
                                                    onClick(label = "Halaman sebelumnya") {
                                                        val target = PdfSideTapNavigator.resolveTargetPageIndex(
                                                            zone = PdfSideTapZone.LEFT,
                                                            currentPageIndex = pagerState.currentPage,
                                                            pageCount = uiState.pageCount,
                                                        )
                                                        if (target != null) {
                                                            navigateToPage(target)
                                                        }
                                                        true
                                                    }
                                                }
                                                .testTag("area-ketuk-kiri"),
                                        )

                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterEnd)
                                                .fillMaxHeight()
                                                .fillMaxWidth(PdfSideTapNavigator.SIDE_ZONE_FRACTION)
                                                .semantics {
                                                    onClick(label = "Halaman berikutnya") {
                                                        val target = PdfSideTapNavigator.resolveTargetPageIndex(
                                                            zone = PdfSideTapZone.RIGHT,
                                                            currentPageIndex = pagerState.currentPage,
                                                            pageCount = uiState.pageCount,
                                                        )
                                                        if (target != null) {
                                                            navigateToPage(target)
                                                        }
                                                        true
                                                    }
                                                }
                                                .testTag("area-ketuk-kanan"),
                                        )
                                    }
                                }

                                if (barsState.isVisible) {
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .fillMaxWidth()
                                            .background(backgroundColor)
                                            .blockTapsBehind(),
                                    ) {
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
                                                onClick = { showBookmarkHighlightPanel = true },
                                                colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                                                modifier = Modifier.testTag("tombol-tanda-highlight"),
                                            ) {
                                                Text(text = "Tanda dan highlight")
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
                                    }

                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .background(backgroundColor)
                                            .blockTapsBehind(),
                                    ) {
                                        ReadingPositionSlider(
                                            currentValue = currentPageNumber.toFloat(),
                                            valueRange = 1f..uiState.pageCount.toFloat(),
                                            enabled = uiState.pageCount > 1,
                                            snapValue = { value -> value.roundToInt().toFloat() },
                                            dragLabel = { value -> "Halaman ${value.roundToInt()} dari ${uiState.pageCount}" },
                                            onReleased = { value -> navigateToPage(value.roundToInt() - 1) },
                                            contentColor = contentColor,
                                        )
                                    }
                                }

                                if (showBookmarkHighlightPanel) {
                                    val panelBookmarks = remember(uiState.bookmarks) {
                                        uiState.bookmarks.map { bookmark ->
                                            PanelRow(
                                                id = bookmark.id,
                                                title = "Halaman ${bookmark.pageNumber}",
                                            )
                                        }
                                    }
                                    BookmarkHighlightPanel(
                                        bookmarks = panelBookmarks,
                                        highlights = null,
                                        backgroundColor = backgroundColor,
                                        contentColor = contentColor,
                                        onSelectBookmark = { bookmarkId ->
                                            val bookmark = uiState.bookmarks.firstOrNull { it.id == bookmarkId }
                                            if (bookmark != null) {
                                                showBookmarkHighlightPanel = false
                                                val targetIndex = viewModel.resolveBookmarkTargetPageIndex(
                                                    bookmarkPageNumber = bookmark.pageNumber,
                                                    totalPages = uiState.pageCount,
                                                )
                                                navigateToPage(targetIndex)
                                            }
                                        },
                                        onDeleteBookmark = { bookmarkId ->
                                            viewModel.deleteBookmark(bookmarkId)
                                        },
                                        onSelectHighlight = {},
                                        onDeleteHighlight = {},
                                        onDismiss = { showBookmarkHighlightPanel = false },
                                    )
                                }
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

private const val ZOOM_RENDER_DEBOUNCE_MS = 140L
private const val ZOOM_RENDER_SETTLE_DELAY_MS = 80L

@Composable
private fun PdfPageView(
    pageIndex: Int,
    isCurrentPage: Boolean,
    targetWidthPx: Int,
    viewportWidthPx: Int,
    viewportHeightPx: Int,
    zoomState: PdfZoomState,
    isGestureActive: Boolean,
    colorFilter: ColorFilter?,
    viewModel: PdfReaderViewModel,
    onPageSizeResolved: (Int, PdfPageSize) -> Unit,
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

    LaunchedEffect(isCurrentPage, pageBitmap) {
        val bitmap = pageBitmap
        if (isCurrentPage && bitmap != null) {
            val size = viewModel.getCachedPageSize(pageIndex)
                ?: PdfPageSize(width = bitmap.width.coerceAtLeast(1), height = bitmap.height.coerceAtLeast(1))
            onPageSizeResolved(pageIndex, size)
        }
    }

    var zoomedRegion by remember(pageIndex) { mutableStateOf<ZoomedPageBitmap?>(null) }

    LaunchedEffect(
        isCurrentPage,
        zoomState.scale,
        zoomState.panX,
        zoomState.panY,
        viewportWidthPx,
        viewportHeightPx,
        isGestureActive,
    ) {
        if (!isCurrentPage || !zoomState.isZoomed || viewportWidthPx <= 0 || viewportHeightPx <= 0) {
            zoomedRegion = null
            return@LaunchedEffect
        }

        val existing = zoomedRegion
        if (existing != null && abs(existing.zoomScale - zoomState.scale) > 0.001f) {
            zoomedRegion = null
        }

        if (isGestureActive) {
            delay(ZOOM_RENDER_DEBOUNCE_MS)
        } else if (zoomedRegion != null) {
            delay(ZOOM_RENDER_SETTLE_DELAY_MS)
        }

        zoomedRegion = viewModel.renderVisibleRegion(
            pageIndex = pageIndex,
            zoomScale = zoomState.scale,
            panX = zoomState.panX,
            panY = zoomState.panY,
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
        )
    }

    val effectiveScale = zoomState.scale
    val effectivePanX = if (isCurrentPage) zoomState.panX else 0f
    val effectivePanY = if (isCurrentPage) zoomState.panY else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = pageBitmap
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Halaman ${pageIndex + 1}",
                contentScale = ContentScale.Fit,
                colorFilter = colorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = effectivePanX
                        translationY = effectivePanY
                        scaleX = effectiveScale
                        scaleY = effectiveScale
                    },
            )

            val sharpRegion = zoomedRegion
            if (
                isCurrentPage &&
                zoomState.isZoomed &&
                sharpRegion != null &&
                abs(sharpRegion.zoomScale - zoomState.scale) <= 0.001f
            ) {
                val density = LocalDensity.current
                val regionWidthDp = with(density) { sharpRegion.widthInViewportPx.toDp() }
                val regionHeightDp = with(density) { sharpRegion.heightInViewportPx.toDp() }
                val deltaPanX = zoomState.panX - sharpRegion.panX
                val deltaPanY = zoomState.panY - sharpRegion.panY

                Image(
                    bitmap = sharpRegion.bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    colorFilter = colorFilter,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset {
                            IntOffset(
                                x = (sharpRegion.leftInViewportPx + deltaPanX).roundToInt(),
                                y = (sharpRegion.topInViewportPx + deltaPanY).roundToInt(),
                            )
                        }
                        .size(width = regionWidthDp, height = regionHeightDp),
                )
            }
        } else {
            Text(text = "Memuat halaman...")
        }
    }
}
