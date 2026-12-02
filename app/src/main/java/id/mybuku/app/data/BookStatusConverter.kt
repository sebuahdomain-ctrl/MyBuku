package id.mybuku.app.data

import androidx.room.TypeConverter

/** Room converter for storing [BookStatus] as text. */
class BookStatusConverter {
    @TypeConverter
    fun fromBookStatus(value: BookStatus): String = value.name

    @TypeConverter
    fun toBookStatus(value: String): BookStatus {
        return BookStatus.entries.firstOrNull { it.name == value } ?: BookStatus.WANT_TO_READ
    }
}
