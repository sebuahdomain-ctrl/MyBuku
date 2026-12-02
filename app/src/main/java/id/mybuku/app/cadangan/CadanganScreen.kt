package id.mybuku.app.cadangan

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Plain backup page: export and import buttons plus text messages. No colors or design. */
@Composable
fun CadanganScreen(
    viewModel: CadanganViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        viewModel.onExportLocationChosen(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        viewModel.onImportFileChosen(uri)
    }

    BackHandler(enabled = !uiState.isProcessing, onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(16.dp)
            .testTag("halaman-cadangan"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Button(
            onClick = onBack,
            enabled = !uiState.isProcessing,
            modifier = Modifier.testTag("tombol-kembali"),
        ) {
            Text(text = "Kembali ke Rak")
        }

        Text(text = "Cadangan data")

        Button(
            onClick = { exportLauncher.launch(viewModel.suggestedFileName()) },
            enabled = !uiState.isProcessing,
            modifier = Modifier.testTag("tombol-ekspor-data"),
        ) {
            Text(text = "Ekspor data")
        }

        Button(
            onClick = { importLauncher.launch(arrayOf("*/*")) },
            enabled = !uiState.isProcessing,
            modifier = Modifier.testTag("tombol-impor-data"),
        ) {
            Text(text = "Impor data")
        }

        if (uiState.isProcessing) {
            Text(
                text = "Sedang memproses...",
                modifier = Modifier.testTag("teks-sedang-memproses"),
            )
        }

        val resultMessage = uiState.resultMessage
        if (resultMessage != null) {
            Text(
                text = resultMessage,
                modifier = Modifier.testTag("teks-hasil-cadangan"),
            )
        }

        val errorMessage = uiState.errorMessage
        if (errorMessage != null) {
            Text(
                text = errorMessage,
                modifier = Modifier.testTag("teks-pesan-error"),
            )
        }

        Text(
            text = "Di HP baru: setelah impor, salin folder buku, pilih folder buku di Rak, lalu tekan \"Pindai ulang folder\".",
            modifier = Modifier.testTag("teks-petunjuk-cadangan"),
        )
    }

    if (uiState.pendingImportUri != null) {
        AlertDialog(
            onDismissRequest = viewModel::cancelImport,
            modifier = Modifier.testTag("dialog-konfirmasi-impor"),
            text = {
                Text(text = "Data yang ada sekarang akan diganti dengan data dari file. Lanjutkan?")
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmImport,
                    modifier = Modifier.testTag("tombol-lanjut-impor"),
                ) {
                    Text(text = "Lanjut")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::cancelImport,
                    modifier = Modifier.testTag("tombol-batal-impor"),
                ) {
                    Text(text = "Batal")
                }
            },
        )
    }

    val importSuccessMessage = uiState.importSuccessMessage
    if (importSuccessMessage != null) {
        AlertDialog(
            onDismissRequest = {
                viewModel.dismissImportSuccess()
                onBack()
            },
            modifier = Modifier.testTag("dialog-hasil-impor"),
            text = {
                Text(
                    text = importSuccessMessage,
                    modifier = Modifier.testTag("teks-hasil-cadangan"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissImportSuccess()
                        onBack()
                    },
                    modifier = Modifier.testTag("tombol-tutup-hasil-impor"),
                ) {
                    Text(text = "Tutup")
                }
            },
        )
    }
}
