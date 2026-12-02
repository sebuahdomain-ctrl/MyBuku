package id.mybuku.app.baca

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Coordinates opening, rendering, preloading, and closing a PDF document. */
class PdfReaderViewModel(
    private val pdfDocumentController: PdfDocumentController,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PdfReaderUiState())
    val uiState: StateFlow<PdfReaderUiState> = _uiState.asStateFlow()

    private var openJob: Job? = null
    private var preloadJob: Job? = null
    private var closeJob: Job? = null

    fun openBook(uriString: String) {
        openJob?.cancel()
        preloadJob?.cancel()
        _uiState.value = PdfReaderUiState(isLoading = true)

        openJob = viewModelScope.launch {
            closeJob?.join()
            when (val result = pdfDocumentController.open(uriString)) {
                is OpenPdfResult.Success -> {
                    _uiState.value = PdfReaderUiState(
                        isLoading = false,
                        pageCount = result.pageCount,
                        openErrorMessage = null,
                    )
                }

                is OpenPdfResult.Error -> {
                    _uiState.value = PdfReaderUiState(
                        isLoading = false,
                        pageCount = 0,
                        openErrorMessage = result.message,
                    )
                }
            }
        }
    }

    fun getCachedPage(pageIndex: Int): Bitmap? = pdfDocumentController.getCachedPage(pageIndex)

    suspend fun loadPage(
        pageIndex: Int,
        targetWidthPx: Int,
    ): Bitmap? {
        return pdfDocumentController.renderPage(pageIndex, targetWidthPx)
    }

    fun preloadAdjacentPages(
        currentPage: Int,
        pageCount: Int,
        targetWidthPx: Int,
    ) {
        if (pageCount <= 0) return
        preloadJob?.cancel()
        preloadJob = viewModelScope.launch {
            val neighbors = listOf(currentPage + 1, currentPage - 1)
                .filter { it in 0 until pageCount }
            for (index in neighbors) {
                pdfDocumentController.renderPage(index, targetWidthPx)
            }
        }
    }

    fun closeBook() {
        openJob?.cancel()
        preloadJob?.cancel()
        closeJob = viewModelScope.launch {
            withContext(NonCancellable) {
                pdfDocumentController.close()
            }
        }
    }

    override fun onCleared() {
        closeBook()
        super.onCleared()
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PdfReaderViewModel(
                        pdfDocumentController = PdfDocumentController(appContext),
                    ) as T
                }
            }
        }
    }
}
