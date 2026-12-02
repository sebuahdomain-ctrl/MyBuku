package id.mybuku.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/** Data access object for per-book PDF zoom levels. */
@Dao
interface BookZoomDao {
    @Query("SELECT * FROM book_zoom WHERE bookId = :bookId LIMIT 1")
    suspend fun getZoomForBook(bookId: Long): BookZoomEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertZoom(zoom: BookZoomEntity)
}
