package id.mybuku.app.panel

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** One plain row inside the bookmark/highlight panel. */
data class PanelRow(
    val id: Long,
    val title: String,
    val subtitle: String? = null,
)

private enum class PanelSection { BOOKMARKS, HIGHLIGHTS }

/** Collapses whitespace and shortens text so it fits a panel row. */
fun String.toPanelSnippet(maxLength: Int): String {
    val collapsed = replace(Regex("\\s+"), " ").trim()
    if (collapsed.length <= maxLength) return collapsed
    return collapsed.take(maxLength).trimEnd() + "..."
}

/**
 * Single plain panel listing bookmarks and (optionally) highlights of one book.
 * Pass `highlights = null` for formats without highlights (PDF): the highlight section is not shown at all.
 * Closing after a jump is the caller's job (call dismiss inside the select callbacks).
 */
@Composable
fun BookmarkHighlightPanel(
    bookmarks: List<PanelRow>,
    highlights: List<PanelRow>?,
    backgroundColor: Color,
    contentColor: Color,
    onSelectBookmark: (Long) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onSelectHighlight: (Long) -> Unit,
    onDeleteHighlight: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val hasHighlightSection = highlights != null
    var activeSection by rememberSaveable { mutableStateOf(PanelSection.BOOKMARKS) }
    val shownSection = if (hasHighlightSection) activeSection else PanelSection.BOOKMARKS

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = backgroundColor,
        titleContentColor = contentColor,
        textContentColor = contentColor,
        title = {
            Text(text = "Tanda dan highlight")
        },
        text = {
            Column(modifier = Modifier.testTag("panel-tanda-highlight")) {
                if (hasHighlightSection) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTab(
                            label = "Tanda",
                            selected = shownSection == PanelSection.BOOKMARKS,
                            contentColor = contentColor,
                            tag = "tab-tanda",
                            onClick = { activeSection = PanelSection.BOOKMARKS },
                        )
                        SectionTab(
                            label = "Highlight",
                            selected = shownSection == PanelSection.HIGHLIGHTS,
                            contentColor = contentColor,
                            tag = "tab-highlight",
                            onClick = { activeSection = PanelSection.HIGHLIGHTS },
                        )
                    }
                    HorizontalDivider()
                }

                when (shownSection) {
                    PanelSection.BOOKMARKS -> PanelSectionList(
                        rows = bookmarks,
                        emptyText = "Belum ada tanda halaman",
                        emptyTag = "teks-belum-ada-tanda",
                        sectionTag = "bagian-tanda",
                        rowTag = "baris-tanda",
                        deleteTag = "tombol-hapus-tanda",
                        contentColor = contentColor,
                        onSelect = onSelectBookmark,
                        onDelete = onDeleteBookmark,
                    )

                    PanelSection.HIGHLIGHTS -> PanelSectionList(
                        rows = highlights.orEmpty(),
                        emptyText = "Belum ada highlight",
                        emptyTag = "teks-belum-ada-highlight",
                        sectionTag = "bagian-highlight",
                        rowTag = "baris-highlight",
                        deleteTag = "tombol-hapus-highlight-panel",
                        contentColor = contentColor,
                        onSelect = onSelectHighlight,
                        onDelete = onDeleteHighlight,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                modifier = Modifier.testTag("tombol-tutup-panel"),
            ) {
                Text(text = "Tutup")
            }
        },
    )
}

@Composable
private fun SectionTab(
    label: String,
    selected: Boolean,
    contentColor: Color,
    tag: String,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
        modifier = Modifier.testTag(tag),
    ) {
        Text(
            text = label,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun PanelSectionList(
    rows: List<PanelRow>,
    emptyText: String,
    emptyTag: String,
    sectionTag: String,
    rowTag: String,
    deleteTag: String,
    contentColor: Color,
    onSelect: (Long) -> Unit,
    onDelete: (Long) -> Unit,
) {
    if (rows.isEmpty()) {
        Text(
            text = emptyText,
            modifier = Modifier
                .padding(top = 12.dp)
                .testTag(emptyTag),
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 360.dp)
            .testTag(sectionTag),
    ) {
        items(
            items = rows,
            key = { row -> row.id },
        ) { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(row.id) }
                    .padding(vertical = 8.dp)
                    .testTag(rowTag),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = row.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (row.subtitle != null) {
                        Text(
                            text = row.subtitle,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                TextButton(
                    onClick = { onDelete(row.id) },
                    colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                    modifier = Modifier.testTag(deleteTag),
                ) {
                    Text(text = "Hapus")
                }
            }
            HorizontalDivider()
        }
    }
}
