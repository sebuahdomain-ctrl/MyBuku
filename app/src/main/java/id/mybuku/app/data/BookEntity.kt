package id.mybuku.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Persisted book metadata pointing to the original file URI without copying the file. */
@Entity(
    tableName = "books",
    indices = [Index(value = ["uri"], unique = true)],
)
data class BookEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val uri: String,
    val displayName: String,
    val type: BookType,
    val addedAt: Long,
    val isMissing: Boolean = false,
)
