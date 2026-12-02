package id.mybuku.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/** Persisted reading progress for an EPUB book, storing 0-based spine index and scroll fraction. */
@Entity(
    tableName = "epub_progress",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class EpubProgressEntity(
    @PrimaryKey
    val bookId: Long,
    val chapterIndex: Int,
    val totalChapters: Int,
    val scrollFraction: Float,
    val updatedAt: Long,
)
