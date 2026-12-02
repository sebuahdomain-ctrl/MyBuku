package id.mybuku.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/** Local Room database for MyBuku. */
@Database(
    entities = [BookEntity::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(BookTypeConverter::class)
abstract class MyBukuDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao

    companion object {
        @Volatile
        private var instance: MyBukuDatabase? = null

        fun getInstance(context: Context): MyBukuDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MyBukuDatabase::class.java,
                    "mybuku.db",
                ).build().also { db ->
                    instance = db
                }
            }
        }
    }
}
