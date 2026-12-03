package id.mybuku.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Persisted text highlight for an EPUB book at a 0-based chapter index and character offset. */
@Entity(
    tableName = "epub_highlights",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(
            name = "index_epub_highlights_bookId_chapterIndex_startOffset",
            value = ["bookId", "chapterIndex", "startOffset"],
        ),
    ],
)
data class EpubHighlightEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val bookId: Long,
    val chapterIndex: Int,
    val startOffset: Int,
    val selectedText: String,
    val createdAt: Long,
)
