package id.mybuku.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Total reading seconds for one calendar day. [date] uses ISO format (yyyy-MM-dd) in the phone's local time zone. */
@Entity(tableName = "reading_time")
data class ReadingTimeEntity(
    @PrimaryKey
    val date: String,
    val seconds: Long,
)
