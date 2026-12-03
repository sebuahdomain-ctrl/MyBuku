package id.mybuku.app.cari

/** Single search match inside an EPUB book. */
data class EpubSearchResult(
    val chapterIndex: Int,
    val chapterTitle: String,
    val occurrenceInChapter: Int,
    val matchedText: String,
    val snippet: String,
)

/** UI state for the EPUB in-book word search dialog. */
data class EpubSearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val results: List<EpubSearchResult> = emptyList(),
)
