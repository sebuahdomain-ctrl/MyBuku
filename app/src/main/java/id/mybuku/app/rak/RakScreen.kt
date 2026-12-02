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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.mybuku.app.data.BookEntity
import id.mybuku.app.data.BookStatus
import id.mybuku.app.status.BookShelfGrouper

/** Plain screen for picking the book folder, adding single books, and listing saved books. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RakScreen(
    viewModel: RakViewModel,
    onOpenPdf: (BookEntity) -> Unit,
    onOpenEpub: (BookEntity) -> Unit,
    onOpenStatistik: () -> Unit,
    onOpenCadangan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var statusDialogBookId by rememberSaveable { mutableStateOf<Long?>(null) }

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

            Button(
                onClick = onOpenStatistik,
                modifier = Modifier.testTag("tombol-statistik"),
            ) {
                Text(text = "Statistik")
            }

            Button(
                onClick = onOpenCadangan,
                modifier = Modifier.testTag("tombol-cadangan-data"),
            ) {
                Text(text = "Cadangan data")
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

        StatusTabRow(
            selectedStatus = uiState.selectedStatus,
            bookCountByStatus = uiState.bookCountByStatus,
            onSelectStatus = viewModel::selectStatus,
        )

        HorizontalDivider()

        if (uiState.booksInSelectedStatus.isEmpty()) {
            Text(
                text = "Belum ada buku di sini",
                modifier = Modifier.testTag("teks-kelompok-kosong"),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("daftar-buku"),
            ) {
                items(
                    items = uiState.booksInSelectedStatus,
                    key = { book -> book.id },
                ) { book ->
                    BookRow(
                        book = book,
                        progressPercent = uiState.progressPercentByBookId[book.id],
                        onClick = { viewModel.onBookClicked(book, onOpenPdf, onOpenEpub) },
                        onChangeStatusClick = { statusDialogBookId = book.id },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    val statusDialogBook = uiState.booksInSelectedStatus.firstOrNull { it.id == statusDialogBookId }
    if (statusDialogBook != null) {
        StatusPickerDialog(
            onSelectStatus = { newStatus ->
                viewModel.changeBookStatus(statusDialogBook.id, newStatus)
                statusDialogBookId = null
            },
            onDismiss = { statusDialogBookId = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusTabRow(
    selectedStatus: BookStatus,
    bookCountByStatus: Map<BookStatus, Int>,
    onSelectStatus: (BookStatus) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (status in BookShelfGrouper.ORDERED_STATUSES) {
            val isSelected = status == selectedStatus
            val count = bookCountByStatus[status] ?: 0
            val label = statusLabel(status)
            val tabModifier = Modifier
                .semantics { selected = isSelected }
                .testTag(statusTabTag(status))

            if (isSelected) {
                Button(
                    onClick = { onSelectStatus(status) },
                    modifier = tabModifier,
                ) {
                    Text(text = "$label ")
                    Text(
                        text = "($count)",
                        modifier = Modifier.testTag("teks-jumlah-buku"),
                    )
                }
            } else {
                TextButton(
                    onClick = { onSelectStatus(status) },
                    modifier = tabModifier,
                ) {
                    Text(text = "$label ")
                    Text(
                        text = "($count)",
                        modifier = Modifier.testTag("teks-jumlah-buku"),
                    )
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
    onChangeStatusClick: () -> Unit,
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
        TextButton(
            onClick = onChangeStatusClick,
            modifier = Modifier.testTag("tombol-ubah-status"),
        ) {
            Text(text = "Ubah status")
        }
    }
}

@Composable
private fun StatusPickerDialog(
    onSelectStatus: (BookStatus) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "Ubah status")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pilihan-status"),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (status in BookShelfGrouper.ORDERED_STATUSES) {
                    TextButton(
                        onClick = { onSelectStatus(status) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(statusOptionTag(status)),
                    ) {
                        Text(text = statusLabel(status))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Tutup")
            }
        },
    )
}

private fun statusLabel(status: BookStatus): String {
    return when (status) {
        BookStatus.READING -> "Sedang dibaca"
        BookStatus.WANT_TO_READ -> "Mau dibaca"
        BookStatus.FINISHED -> "Selesai"
    }
}

private fun statusTabTag(status: BookStatus): String {
    return when (status) {
        BookStatus.READING -> "tab-sedang-dibaca"
        BookStatus.WANT_TO_READ -> "tab-mau-dibaca"
        BookStatus.FINISHED -> "tab-selesai"
    }
}

private fun statusOptionTag(status: BookStatus): String {
    return when (status) {
        BookStatus.READING -> "pilihan-status-sedang-dibaca"
        BookStatus.WANT_TO_READ -> "pilihan-status-mau-dibaca"
        BookStatus.FINISHED -> "pilihan-status-selesai"
    }
}
