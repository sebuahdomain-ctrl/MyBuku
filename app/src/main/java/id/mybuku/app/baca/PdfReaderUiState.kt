package id.mybuku.app.baca

/** UI state for the plain PDF reader screen. */
data class PdfReaderUiState(
    val isLoading: Boolean = true,
    val pageCount: Int = 0,
    val openErrorMessage: String? = null,
)
