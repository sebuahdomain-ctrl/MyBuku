package id.mybuku.app.cari

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Plain in-book EPUB word search dialog. */
@Composable
fun EpubSearchDialog(
    searchState: EpubSearchUiState,
    backgroundColor: Color,
    contentColor: Color,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onSelectResult: (EpubSearchResult) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = backgroundColor,
        titleContentColor = contentColor,
        textContentColor = contentColor,
        title = {
            Text(text = "Cari kata")
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = searchState.query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        placeholder = { Text(text = "Ketik kata...") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = contentColor,
                            unfocusedTextColor = contentColor,
                            focusedBorderColor = contentColor,
                            unfocusedBorderColor = contentColor,
                            cursorColor = contentColor,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kotak-cari"),
                    )
                    TextButton(
                        onClick = onSubmitSearch,
                        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                        modifier = Modifier.testTag("tombol-mulai-cari"),
                    ) {
                        Text(text = "Cari")
                    }
                }

                when {
                    searchState.isSearching -> {
                        Text(
                            text = "Mencari...",
                            modifier = Modifier.testTag("teks-status-cari"),
                        )
                    }

                    searchState.hasSearched && searchState.results.isEmpty() -> {
                        Text(
                            text = "Kata tidak ditemukan",
                            modifier = Modifier.testTag("teks-cari-kosong"),
                        )
                    }

                    searchState.results.isNotEmpty() -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                                .testTag("daftar-hasil-cari"),
                        ) {
                            itemsIndexed(
                                items = searchState.results,
                                key = { index, item -> "${item.chapterIndex}_${item.occurrenceInChapter}_$index" },
                            ) { _, item ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectResult(item) }
                                        .padding(vertical = 8.dp)
                                        .testTag("baris-hasil-cari"),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = item.chapterTitle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = item.snippet,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
            ) {
                Text(text = "Tutup")
            }
        },
    )
}
