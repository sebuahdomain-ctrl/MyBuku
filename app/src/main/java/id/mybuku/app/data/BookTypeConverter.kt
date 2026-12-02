package id.mybuku.app.data

import androidx.room.TypeConverter

/** Room converter for storing [BookType] as text. */
class BookTypeConverter {
    @TypeConverter
    fun fromBookType(value: BookType): String = value.name

    @TypeConverter
    fun toBookType(value: String): BookType = BookType.valueOf(value)
}
