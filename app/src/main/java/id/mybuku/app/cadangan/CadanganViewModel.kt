package id.mybuku.app.cadangan

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.mybuku.app.data.BookRepository
import id.mybuku.app.data.FolderAccessHelper
import id.mybuku.app.data.MyBukuDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Drives export and import. Work keeps running even if the screen is recreated. */
class CadanganViewModel(
    private val backupRepository: BackupRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CadanganUiState())
    val uiState: StateFlow<CadanganUiState> = _uiState.asStateFlow()

    fun suggestedFileName(): String = "mybuku-cadangan-${LocalDate.now()}.json"

    fun onExportLocationChosen(uri: Uri?) {
        if (uri == null || _uiState.value.isProcessing) return
        _uiState.update { it.copy(isProcessing = true, resultMessage = null, errorMessage = null) }
        viewModelScope.launch {
            when (val outcome = backupRepository.exportTo(uri)) {
                is ExportOutcome.Success -> _uiState.update {
                    it.copy(
                        isProcessing = false,
                        resultMessage = "Data berhasil diekspor (${outcome.bookCount} buku)",
                    )
                }

                is ExportOutcome.Failure -> _uiState.update {
                    it.copy(isProcessing = false, errorMessage = outcome.message)
                }
            }
        }
    }

    /** A file was picked for import. Nothing changes until the user confirms. */
    fun onImportFileChosen(uri: Uri?) {
        if (uri == null || _uiState.value.isProcessing) return
        _uiState.update {
            it.copy(pendingImportUri = uri.toString(), resultMessage = null, errorMessage = null)
        }
    }

    fun cancelImport() {
        _uiState.update { it.copy(pendingImportUri = null) }
    }

    fun confirmImport() {
        val uriString = _uiState.value.pendingImportUri ?: return
        if (_uiState.value.isProcessing) return
        _uiState.update { it.copy(pendingImportUri = null, isProcessing = true) }
        viewModelScope.launch {
            when (val outcome = backupRepository.importFrom(Uri.parse(uriString))) {
                is ImportOutcome.Success -> _uiState.update {
                    it.copy(
                        isProcessing = false,
                        importSuccessMessage = "Data berhasil dipulihkan: ${outcome.bookCount} buku",
                    )
                }

                is ImportOutcome.Failure -> _uiState.update {
                    it.copy(isProcessing = false, errorMessage = outcome.message)
                }
            }
        }
    }

    fun dismissImportSuccess() {
        _uiState.update { it.copy(importSuccessMessage = null) }
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val database = MyBukuDatabase.getInstance(appContext)
                    return CadanganViewModel(
                        backupRepository = BackupRepository(
                            context = appContext,
                            database = database,
                            backupDao = database.backupDao(),
                            bookRepository = BookRepository(
                                bookDao = database.bookDao(),
                                folderAccessHelper = FolderAccessHelper(appContext),
                            ),
                        ),
                    ) as T
                }
            }
        }
    }
}
