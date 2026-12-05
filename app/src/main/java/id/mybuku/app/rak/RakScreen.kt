package id.mybuku.app.rak

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.mybuku.app.data.BookEntity
import id.mybuku.app.data.BookStatus
import id.mybuku.app.lompat.ReaderOpenTarget
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

private val StatusOptions = listOf(
    BookStatus.READING to "Membaca",
    BookStatus.WANT_TO_READ to "Antrean",
    BookStatus.FINISHED to "Selesai",
)

/** The Rak screen following the rak_v3 mockup: header with search, five swipeable tabs, floating bottom menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RakScreen(
    viewModel: RakViewModel,
    onOpenPdf: (BookEntity, ReaderOpenTarget?) -> Unit,
    onOpenEpub: (BookEntity, ReaderOpenTarget?) -> Unit,
    onOpenStatistik: () -> Unit,
    onOpenCadangan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = if (uiState.isDark) RakDarkColors else RakLightColors
    val scope = rememberCoroutineScope()

    var statusBookId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(viewModel.uiState.value.query.isNotEmpty()) }

    val pagerState = rememberPagerState(
        initialPage = viewModel.selectedTab,
        pageCount = { RakTab.entries.size },
    )
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            viewModel.setSelectedTab(page)
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        viewModel.onFolderSelected(uri)
    }

    val singleBookLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        viewModel.onSingleBookSelected(uri)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshSavedState()
    }

    BackHandler(enabled = searchOpen) {
        searchOpen = false
        viewModel.setQuery("")
    }

    val toastText = if (uiState.isScanning) "Memindai folder..." else uiState.errorMessage
    var shownToast by remember { mutableStateOf("") }
    LaunchedEffect(toastText) {
        if (toastText != null) shownToast = toastText
    }
    LaunchedEffect(uiState.errorMessage) {
        if (uiState.errorMessage != null) {
            delay(3000)
            viewModel.clearMessage()
        }
    }

    CompositionLocalProvider(LocalRakColors provides colors) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colors.bg)
                .drawBehind {
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(colors.glow, Color.Transparent),
                            center = Offset(size.width / 2f, 0f),
                            radius = size.width * 0.9f,
                        ),
                    )
                }
                .safeDrawingPadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                RakHeader(
                    searchOpen = searchOpen,
                    query = uiState.query,
                    onToggleSearch = {
                        if (searchOpen) {
                            searchOpen = false
                            viewModel.setQuery("")
                        } else {
                            searchOpen = true
                        }
                    },
                    onQueryChange = viewModel::setQuery,
                )
                RakTabBar(
                    pagerState = pagerState,
                    onTabClick = { index ->
                        scope.launch { pagerState.animateScrollToPage(index) }
                    },
                )
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    beyondViewportPageCount = 1,
                ) { page ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val distance = ((pagerState.currentPage - page) +
                                    pagerState.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                                alpha = 1f - 0.5f * distance
                                scaleX = 1f - 0.06f * distance
                                scaleY = 1f - 0.06f * distance
                            },
                    ) {
                        RakPage(
                            tab = RakTab.entries[page],
                            state = uiState,
                            onOpenBook = { book -> viewModel.onBookClicked(book, onOpenPdf, onOpenEpub) },
                            onOpenMarker = { marker ->
                                viewModel.onBookClicked(marker.book, onOpenPdf, onOpenEpub, marker.target)
                            },
                            onOpenMenu = { bookId -> statusBookId = bookId },
                            onAddBooks = { showAddSheet = true },
                        )
                    }
                }
                RakBottomNav(
                    onStatistik = onOpenStatistik,
                    onAdd = { showAddSheet = true },
                    onCadangan = onOpenCadangan,
                )
            }

            AnimatedVisibility(
                visible = toastText != null,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 96.dp),
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut(),
            ) {
                Text(
                    text = shownToast,
                    color = colors.navText,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .shadow(6.dp, RoundedCornerShape(20.dp))
                        .background(colors.navBg, RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }

        val statusItem = uiState.allBooks.firstOrNull { it.book.id == statusBookId }
        if (statusItem != null) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val closeStatusSheet: () -> Unit = {
                scope.launch { sheetState.hide() }.invokeOnCompletion { statusBookId = null }
            }
            ModalBottomSheet(
                onDismissRequest = { statusBookId = null },
                sheetState = sheetState,
                containerColor = colors.card,
                contentColor = colors.text,
                shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                dragHandle = { BottomSheetDefaults.DragHandle(color = colors.line) },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                ) {
                    SheetTitle(title = "Ubah status", onClose = closeStatusSheet)
                    for ((status, label) in StatusOptions) {
                        SheetRow(
                            text = label,
                            highlighted = status == statusItem.status,
                            onClick = {
                                viewModel.changeBookStatus(statusItem.book.id, status)
                                closeStatusSheet()
                            },
                        )
                    }
                }
            }
        }

        if (showAddSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val closeAddSheet: () -> Unit = {
                scope.launch { sheetState.hide() }.invokeOnCompletion { showAddSheet = false }
            }
            ModalBottomSheet(
                onDismissRequest = { showAddSheet = false },
                sheetState = sheetState,
                containerColor = colors.card,
                contentColor = colors.text,
                shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                dragHandle = { BottomSheetDefaults.DragHandle(color = colors.line) },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                ) {
                    SheetTitle(title = "Tambah buku", onClose = closeAddSheet)
                    MonoText(
                        text = uiState.folderName ?: "Belum ada folder dipilih",
                        color = colors.muted,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                    SheetRow(
                        text = "Pilih folder",
                        onClick = {
                            showAddSheet = false
                            folderPickerLauncher.launch(null)
                        },
                    )
                    SheetRow(
                        text = "Tambah buku satuan",
                        onClick = {
                            showAddSheet = false
                            singleBookLauncher.launch(
                                arrayOf("application/pdf", "application/epub+zip"),
                            )
                        },
                    )
                    SheetRow(
                        text = "Pindai ulang folder",
                        enabled = !uiState.isScanning,
                        onClick = {
                            showAddSheet = false
                            viewModel.rescanFolder()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RakHeader(
    searchOpen: Boolean,
    query: String,
    onToggleSearch: () -> Unit,
    onQueryChange: (String) -> Unit,
) {
    val c = LocalRakColors.current
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val openFraction by animateFloatAsState(
        targetValue = if (searchOpen) 1f else 0f,
        animationSpec = tween(420, easing = CubicBezierEasing(0.45f, 0.05f, 0.2f, 1f)),
        label = "search",
    )

    LaunchedEffect(searchOpen) {
        if (searchOpen) {
            delay(440)
            focusRequester.requestFocus()
        } else {
            focusManager.clearFocus()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp)
            .height(44.dp),
    ) {
        val fullWidth = maxWidth
        Text(
            text = "Rak buku",
            color = c.text,
            fontFamily = RakSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 30.sp,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .graphicsLayer {
                    alpha = 1f - openFraction
                    translationX = -16.dp.toPx() * openFraction
                },
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(44.dp + (fullWidth - 44.dp) * openFraction)
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(c.card.copy(alpha = openFraction)),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 18.dp)
                        .graphicsLayer { alpha = openFraction },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        enabled = searchOpen,
                        singleLine = true,
                        textStyle = TextStyle(color = c.text, fontSize = 15.sp),
                        cursorBrush = SolidColor(c.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) {
                                    Text(text = "Cari judul buku", color = c.muted, fontSize = 15.sp)
                                }
                                inner()
                            }
                        },
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .semantics {
                            contentDescription = if (searchOpen) "Tutup pencarian" else "Cari buku"
                        }
                        .clickable(role = Role.Button, onClick = onToggleSearch),
                    contentAlignment = Alignment.Center,
                ) {
                    RakIconView(
                        icon = RakIcon.SEARCH,
                        color = c.text,
                        modifier = Modifier.graphicsLayer {
                            alpha = 1f - openFraction
                            rotationZ = 90f * openFraction
                            scaleX = 1f - 0.5f * openFraction
                            scaleY = 1f - 0.5f * openFraction
                        },
                    )
                    RakIconView(
                        icon = RakIcon.CLOSE,
                        color = c.text,
                        modifier = Modifier.graphicsLayer {
                            alpha = openFraction
                            rotationZ = -90f * (1f - openFraction)
                            scaleX = 0.5f + 0.5f * openFraction
                            scaleY = 0.5f + 0.5f * openFraction
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RakTabBar(
    pagerState: PagerState,
    onTabClick: (Int) -> Unit,
) {
    val c = LocalRakColors.current
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    val positions = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val lastIndex = RakTab.entries.size - 1
    val padPx = with(density) { 20.dp.toPx() }
    var viewportPx by remember { mutableStateOf(0) }

    // Keep the selected tab centered when the tab row is wider than the screen.
    LaunchedEffect(pagerState.currentPage, positions.size, viewportPx) {
        val target = positions[pagerState.currentPage]
        if (target != null && viewportPx > 0) {
            val center = target.first + padPx + target.second / 2f
            scrollState.animateScrollTo((center - viewportPx / 2f).toInt().coerceAtLeast(0))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .onSizeChanged { viewportPx = it.width }
            .drawBehind {
                drawLine(
                    color = c.line,
                    start = Offset(0f, size.height - 0.5f),
                    end = Offset(size.width, size.height - 0.5f),
                    strokeWidth = 1.dp.toPx(),
                )
            },
    ) {
        Box(modifier = Modifier.horizontalScroll(scrollState)) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                RakTab.entries.forEachIndexed { index, tab ->
                    val selected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .onGloballyPositioned { coordinates ->
                                positions[index] = coordinates.positionInParent().x to coordinates.size.width.toFloat()
                            }
                            .clickable(role = Role.Tab) { onTabClick(index) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tab.label,
                            color = if (selected) c.text else c.muted,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            val position = pagerState.currentPage + pagerState.currentPageOffsetFraction
            val from = floor(position).toInt().coerceIn(0, lastIndex)
            val to = min(lastIndex, from + 1)
            val fraction = (position - from).coerceIn(0f, 1f)
            val a = positions[from]
            val b = positions[to]
            if (a != null && b != null) {
                val x = a.first + (b.first - a.first) * fraction
                val w = a.second + (b.second - a.second) * fraction
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset { IntOffset((x + padPx).roundToInt(), 0) }
                        .width(with(density) { w.toDp() })
                        .height(2.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(c.accent),
                )
            }
        }
    }
}

@Composable
private fun RakPage(
    tab: RakTab,
    state: RakUiState,
    onOpenBook: (BookEntity) -> Unit,
    onOpenMarker: (RakMarkerItem) -> Unit,
    onOpenMenu: (Long) -> Unit,
    onAddBooks: () -> Unit,
) {
    val hasQuery = state.query.isNotBlank()

    if (state.totalBooks == 0) {
        EmptyBlock(
            title = "Rak masih kosong",
            body = "Tambahkan buku dari folder di HP kamu.",
            actionLabel = "Tambah buku",
            onAction = onAddBooks,
        )
        return
    }

    if (tab == RakTab.MARKED) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.markers.isEmpty()) {
                item(key = "empty") {
                    EmptyBlock(
                        title = if (hasQuery) "Buku tidak ditemukan" else "Belum ada tanda",
                        body = if (hasQuery) "Coba kata kunci lain." else "Tandai halaman dari layar baca.",
                    )
                }
            } else {
                item(key = "count") { CountLine("${state.markers.size} tanda") }
                items(state.markers, key = { it.key }) { marker ->
                    MarkerRow(
                        marker = marker,
                        onClick = { onOpenMarker(marker) },
                    )
                }
            }
        }
        return
    }

    val list = when (tab) {
        RakTab.ALL -> state.allBooks
        RakTab.READING -> state.readingBooks
        RakTab.QUEUE -> state.queueBooks
        else -> state.finishedBooks
    }
    val hero = if (tab == RakTab.ALL) state.heroBook else null
    val gridBooks = if (hero != null) list.filter { it.book.id != hero.book.id } else list

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (list.isEmpty()) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                EmptyBlock(
                    title = if (hasQuery) "Buku tidak ditemukan" else "Belum ada buku",
                    body = if (hasQuery) "Coba kata kunci lain." else "Tab ini masih kosong.",
                )
            }
        } else {
            item(key = "count", span = { GridItemSpan(maxLineSpan) }) {
                CountLine("${list.size} buku")
            }
            if (hero != null) {
                item(key = "hero", span = { GridItemSpan(maxLineSpan) }) {
                    HeroCard(
                        item = hero,
                        onContinue = { onOpenBook(hero.book) },
                        onMenu = { onOpenMenu(hero.book.id) },
                        modifier = Modifier.staggerIn(0),
                    )
                }
            }
            items(gridBooks, key = { it.book.id }) { item ->
                val index = gridBooks.indexOf(item) + 1
                BookCard(
                    item = item,
                    onClick = { onOpenBook(item.book) },
                    onMenu = { onOpenMenu(item.book.id) },
                    modifier = Modifier
                        .animateItem()
                        .staggerIn(index),
                )
            }
        }
    }
}

@Composable
private fun RakBottomNav(
    onStatistik: () -> Unit,
    onAdd: () -> Unit,
    onCadangan: () -> Unit,
) {
    val c = LocalRakColors.current
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(14.dp, shape)
                .background(c.navBg, shape)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            NavItem(icon = RakIcon.SHELF, description = "Rak", selected = true, onClick = {})
            NavItem(icon = RakIcon.STATS, description = "Statistik", selected = false, onClick = onStatistik)
            NavItem(icon = RakIcon.ADD, description = "Tambah buku", selected = false, onClick = onAdd)
            NavItem(icon = RakIcon.BACKUP, description = "Cadangan data", selected = false, onClick = onCadangan)
        }
    }
}

@Composable
private fun RowScope.NavItem(
    icon: RakIcon,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val c = LocalRakColors.current
    val itemShape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .clip(itemShape)
            .background(if (selected) c.chip else Color.Transparent, itemShape)
            .semantics { contentDescription = description }
            .clickable(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        RakIconView(icon = icon, color = if (selected) c.navText else c.navIcon)
    }
}

@Composable
private fun SheetTitle(title: String, onClose: () -> Unit) {
    val c = LocalRakColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            color = c.text,
            fontFamily = RakSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 18.sp,
        )
        Box(
            modifier = Modifier
                .size(44.dp)
                .semantics { contentDescription = "Tutup" }
                .clickable(role = Role.Button, onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            RakIconView(RakIcon.CLOSE, c.text)
        }
    }
}

@Composable
private fun SheetRow(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    highlighted: Boolean = false,
) {
    val c = LocalRakColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .drawBehind {
                drawLine(
                    color = c.line,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = text,
            color = if (highlighted) c.accent else c.text,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 15.sp,
        )
    }
}
