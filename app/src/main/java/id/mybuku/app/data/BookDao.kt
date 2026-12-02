package id.mybuku.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Data access object for stored book references. */
@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY id ASC")
    fun observeBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books")
    suspend fun getAllBooks(): List<BookEntity>

    @Query("SELECT * FROM books WHERE uri = :uri LIMIT 1")
    suspend fun getBookByUri(uri: String): BookEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(book: BookEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(books: List<BookEntity>)

    @Query("UPDATE books SET isMissing = :isMissing WHERE id = :bookId")
    suspend fun updateMissingStatus(bookId: Long, isMissing: Boolean)

    @Query("UPDATE books SET isMissing = 0, displayName = :displayName WHERE uri = :uri")
    suspend fun markPresent(uri: String, displayName: String)

    /** Points a book to a new file address (used to reconnect imported books). Ignored if the address is already taken. */
    @Query("UPDATE OR IGNORE books SET uri = :newUri, isMissing = 0 WHERE id = :bookId")
    suspend fun relinkBook(bookId: Long, newUri: String)
}
