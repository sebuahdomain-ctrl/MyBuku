package id.mybuku.app.cadangan

/** UI state for the plain "Cadangan data" screen. */
data class CadanganUiState(
    val isProcessing: Boolean = false,
    /** File chosen for import that is waiting for the user's confirmation. */
    val pendingImportUri: String? = null,
    /** Message for a finished export. */
    val resultMessage: String? = null,
    val errorMessage: String? = null,
    /** Set after a successful import; the screen shows it, then returns to the Rak. */
    val importSuccessMessage: String? = null,
)
