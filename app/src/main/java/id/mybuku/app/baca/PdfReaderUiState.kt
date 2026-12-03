package id.mybuku.app.baca

import id.mybuku.app.pengaturan.KeepScreenOnPreferences
import id.mybuku.app.pengaturan.ReaderTheme
import id.mybuku.app.tanda.BookmarkItem

/** UI state for the plain PDF reader screen. */
data class PdfReaderUiState(
    val isLoading: Boolean = true,
    val pageCount: Int = 0,
    val initialPageIndex: Int = 0,
    val initialZoomScale: Float = PdfZoomController.MIN_ZOOM,
    val bookmarks: List<BookmarkItem> = emptyList(),
    val bookmarkedPages: Set<Int> = emptySet(),
    val readerTheme: ReaderTheme = ReaderTheme.LIGHT,
    val keepScreenOn: Boolean = KeepScreenOnPreferences.DEFAULT_KEEP_SCREEN_ON,
    val openErrorMessage: String? = null,
)
