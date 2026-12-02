package id.mybuku.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/** Persisted PDF zoom level per book. */
@Entity(
    tableName = "book_zoom",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class BookZoomEntity(
    @PrimaryKey
    val bookId: Long,
    val zoomScale: Float,
)
