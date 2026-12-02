package id.mybuku.app.epub

import id.mybuku.app.pengaturan.EpubFontSizeRepository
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
    val bookmarks: List<EpubBookmarkItem> = emptyList(),
    val isCurrentPositionBookmarked: Boolean = false,
    val openErrorMessage: String? = null,
)
