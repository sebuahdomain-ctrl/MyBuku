package id.mybuku.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Data access object for per-book shelf status. */
@Dao
interface BookStatusDao {
    @Query("SELECT * FROM book_status")
    fun observeAllStatuses(): Flow<List<BookStatusEntity>>

    @Query("SELECT * FROM book_status WHERE bookId = :bookId LIMIT 1")
    suspend fun getStatusForBook(bookId: Long): BookStatusEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStatus(bookStatus: BookStatusEntity)
}
