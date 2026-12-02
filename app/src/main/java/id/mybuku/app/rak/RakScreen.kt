package id.mybuku.app.rak

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.mybuku.app.data.BookEntity

/** Plain screen for picking the book folder, adding single books, and listing saved books. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RakScreen(
    viewModel: RakViewModel,
    onOpenPdf: (BookEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { folderPickerLauncher.launch(null) },
                modifier = Modifier.testTag("tombol-pilih-folder"),
            ) {
                Text(text = "Pilih folder")
            }

            Button(
                onClick = { viewModel.rescanFolder() },
                enabled = !uiState.isScanning,
                modifier = Modifier.testTag("tombol-pindai-ulang"),
            ) {
                Text(text = "Pindai ulang folder")
            }

            Button(
                onClick = {
                    singleBookLauncher.launch(
                        arrayOf("application/pdf", "application/epub+zip"),
                    )
                },
                modifier = Modifier.testTag("tombol-tambah-buku"),
            ) {
                Text(text = "Tambah buku")
            }
        }

        Text(
            text = uiState.folderName ?: "Belum ada folder dipilih",
            modifier = Modifier.testTag("teks-nama-folder"),
        )

        if (uiState.isScanning) {
            Text(text = "Memindai folder...")
        }

        val errorMessage = uiState.errorMessage
        if (errorMessage != null) {
            Text(
                text = errorMessage,
                modifier = Modifier.testTag("teks-pesan-error"),
            )
        }

        HorizontalDivider()

        if (uiState.books.isEmpty()) {
            Text(text = "Belum ada buku")
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("daftar-buku"),
            ) {
                items(
                    items = uiState.books,
                    key = { book -> book.id },
                ) { book ->
                    BookRow(
                        book = book,
                        progressPercent = uiState.progressPercentByBookId[book.id],
                        onClick = { viewModel.onBookClicked(book, onOpenPdf) },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun BookRow(
    book: BookEntity,
    progressPercent: Int?,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
            .testTag("baris-buku"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = "${book.displayName} (${book.type.name})")
        if (progressPercent != null) {
            Text(
                text = "Progres: $progressPercent%",
                modifier = Modifier.testTag("teks-persen-progres"),
            )
        }
        if (book.isMissing) {
            Text(
                text = "file tidak ditemukan",
                modifier = Modifier.testTag("teks-file-hilang"),
            )
        }
    }
}
