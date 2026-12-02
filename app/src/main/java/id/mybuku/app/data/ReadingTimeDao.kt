package id.mybuku.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** Data access object for per-day reading time. */
@Dao
abstract class ReadingTimeDao {
    @Query("SELECT * FROM reading_time")
    abstract fun observeAll(): Flow<List<ReadingTimeEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertIgnore(entity: ReadingTimeEntity)

    @Query("UPDATE reading_time SET seconds = seconds + :seconds WHERE `date` = :date")
    abstract suspend fun increment(date: String, seconds: Long)

    /** Adds [seconds] to the total of [date], creating the row when it does not exist yet. */
    @Transaction
    open suspend fun addSeconds(date: String, seconds: Long) {
        insertIgnore(ReadingTimeEntity(date = date, seconds = 0L))
        increment(date, seconds)
    }
}
