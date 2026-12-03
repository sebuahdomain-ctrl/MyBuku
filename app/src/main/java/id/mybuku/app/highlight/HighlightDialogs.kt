package id.mybuku.app.highlight

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Plain action bar shown while text is selected inside the EPUB reader. */
@Composable
fun HighlightSelectionBar(
    selectedPreviewText: String,
    contentColor: Color,
    onCreateHighlight: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatSnippet(selectedPreviewText, maxLength = 60),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onCreateHighlight,
                colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                modifier = Modifier.testTag("tombol-highlight"),
            ) {
                Text(text = "Highlight")
            }
        }
        HorizontalDivider()
    }
}

/** Plain confirmation dialog shown when tapping a highlighted text span in EPUB. */
@Composable
fun DeleteHighlightDialog(
    highlight: EpubHighlightItem,
    backgroundColor: Color,
    contentColor: Color,
    onDeleteHighlight: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = backgroundColor,
        titleContentColor = contentColor,
        textContentColor = contentColor,
        title = {
            Text(text = "Highlight")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = highlight.chapterTitle)
                Text(text = formatSnippet(highlight.selectedText, maxLength = 160))
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onDeleteHighlight(highlight.id) },
                colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                modifier = Modifier.testTag("tombol-hapus-highlight"),
            ) {
                Text(text = "Hapus highlight")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
            ) {
                Text(text = "Tutup")
            }
        },
    )
}

/** Plain list dialog of all highlights in the open EPUB book. */
@Composable
fun HighlightListDialog(
    highlights: List<EpubHighlightItem>,
    backgroundColor: Color,
    contentColor: Color,
    onSelectHighlight: (EpubHighlightItem) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = backgroundColor,
        titleContentColor = contentColor,
        textContentColor = contentColor,
        title = {
            Text(text = "Daftar highlight")
        },
        text = {
            if (highlights.isEmpty()) {
                Text(
                    text = "Belum ada highlight",
                    modifier = Modifier.testTag("teks-belum-ada-highlight"),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .testTag("daftar-highlight"),
                ) {
                    items(
                        items = highlights,
                        key = { item -> item.id },
                    ) { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectHighlight(item) }
                                .padding(vertical = 8.dp)
                                .testTag("baris-highlight"),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = item.chapterTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = formatSnippet(item.selectedText, maxLength = 120),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        HorizontalDivider()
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

private fun formatSnippet(rawText: String, maxLength: Int): String {
    val collapsed = rawText.replace(Regex("\\s+"), " ").trim()
    if (collapsed.length <= maxLength) return collapsed
    return collapsed.take(maxLength).trimEnd() + "..."
}
