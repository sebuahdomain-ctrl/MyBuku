package id.mybuku.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Persisted bookmark for an EPUB book at a 0-based chapter index and scroll fraction. */
@Entity(
    tableName = "epub_bookmarks",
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
            name = "index_epub_bookmarks_bookId_chapterIndex_scrollFraction",
            value = ["bookId", "chapterIndex", "scrollFraction"],
        ),
    ],
)
data class EpubBookmarkEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val bookId: Long,
    val chapterIndex: Int,
    val scrollFraction: Float,
    val createdAt: Long,
)
