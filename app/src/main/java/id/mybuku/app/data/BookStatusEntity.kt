package id.mybuku.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/** Persisted shelf status per book. */
@Entity(
    tableName = "book_status",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class BookStatusEntity(
    @PrimaryKey
    val bookId: Long,
    val status: BookStatus,
)
