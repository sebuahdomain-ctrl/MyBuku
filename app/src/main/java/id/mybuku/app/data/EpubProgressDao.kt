package id.mybuku.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Data access object for per-book EPUB reading progress. */
@Dao
interface EpubProgressDao {
    @Query("SELECT * FROM epub_progress")
    fun observeAllProgress(): Flow<List<EpubProgressEntity>>

    @Query("SELECT * FROM epub_progress WHERE bookId = :bookId LIMIT 1")
    suspend fun getProgressForBook(bookId: Long): EpubProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: EpubProgressEntity)
}
