package id.mybuku.app.epub

import id.mybuku.app.cari.EpubSearchUiState
import id.mybuku.app.highlight.EpubHighlightItem
import id.mybuku.app.pengaturan.EpubFontSizeRepository
import id.mybuku.app.pengaturan.KeepScreenOnPreferences
import id.mybuku.app.pengaturan.ReaderTheme

/** UI state for the plain EPUB reader screen. */
data class EpubReaderUiState(
    val isLoading: Boolean = true,
    val isChapterLoading: Boolean = false,
    val bookTitle: String = "",
    val chapterCount: Int = 0,
    val currentChapterIndex: Int = 0,
    val chapterLoadVersion: Int = 0,
    val scrollRequestId: Int = 0,
    val currentChapterBaseUrl: String = "",
    val currentChapterHtml: String? = null,
    val targetScrollFraction: Float = 0f,
    val fontSizePercent: Int = EpubFontSizeRepository.DEFAULT_FONT_SIZE_PERCENT,
    val canDecreaseFontSize: Boolean = true,
    val canIncreaseFontSize: Boolean = true,
    val readerTheme: ReaderTheme = ReaderTheme.LIGHT,
    val keepScreenOn: Boolean = KeepScreenOnPreferences.DEFAULT_KEEP_SCREEN_ON,
    val bookmarks: List<EpubBookmarkItem> = emptyList(),
    val isCurrentPositionBookmarked: Boolean = false,
    val highlights: List<EpubHighlightItem> = emptyList(),
    val currentChapterHighlights: List<EpubHighlightItem> = emptyList(),
    val highlightScrollRequestId: Int = 0,
    val targetHighlightId: Long? = null,
    val hasTextSelection: Boolean = false,
    val selectedPreviewText: String = "",
    val clickedHighlight: EpubHighlightItem? = null,
    val searchState: EpubSearchUiState = EpubSearchUiState(),
    val searchHitRequestId: Int = 0,
    val searchHitOccurrence: Int = 0,
    val searchHitQuery: String? = null,
    val openErrorMessage: String? = null,
)
