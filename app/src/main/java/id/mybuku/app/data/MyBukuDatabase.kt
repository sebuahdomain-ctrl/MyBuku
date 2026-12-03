package id.mybuku.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Local Room database for MyBuku. */
@Database(
    entities = [
        BookEntity::class,
        ReadingProgressEntity::class,
        BookmarkEntity::class,
        BookZoomEntity::class,
        EpubProgressEntity::class,
        EpubBookmarkEntity::class,
        BookStatusEntity::class,
        ReadingTimeEntity::class,
        EpubHighlightEntity::class,
    ],
    version = 8,
    exportSchema = false,
)
@TypeConverters(BookTypeConverter::class, BookStatusConverter::class)
abstract class MyBukuDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun readingProgressDao(): ReadingProgressDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun bookZoomDao(): BookZoomDao
    abstract fun epubProgressDao(): EpubProgressDao
    abstract fun epubBookmarkDao(): EpubBookmarkDao
    abstract fun bookStatusDao(): BookStatusDao
    abstract fun readingTimeDao(): ReadingTimeDao
    abstract fun epubHighlightDao(): EpubHighlightDao
    abstract fun backupDao(): BackupDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reading_progress` (
                        `bookId` INTEGER NOT NULL,
                        `lastPage` INTEGER NOT NULL,
                        `totalPages` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`bookId`),
                        FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bookmarks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookId` INTEGER NOT NULL,
                        `pageNumber` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS `index_bookmarks_bookId_pageNumber`
                    ON `bookmarks` (`bookId`, `pageNumber`)
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `book_zoom` (
                        `bookId` INTEGER NOT NULL,
                        `zoomScale` REAL NOT NULL,
                        PRIMARY KEY(`bookId`),
                        FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `epub_progress` (
                        `bookId` INTEGER NOT NULL,
                        `chapterIndex` INTEGER NOT NULL,
                        `totalChapters` INTEGER NOT NULL,
                        `scrollFraction` REAL NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`bookId`),
                        FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `epub_bookmarks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookId` INTEGER NOT NULL,
                        `chapterIndex` INTEGER NOT NULL,
                        `scrollFraction` REAL NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_epub_bookmarks_bookId_chapterIndex_scrollFraction`
                    ON `epub_bookmarks` (`bookId`, `chapterIndex`, `scrollFraction`)
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `book_status` (
                        `bookId` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        PRIMARY KEY(`bookId`),
                        FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `book_status` (`bookId`, `status`)
                    SELECT `rp`.`bookId`,
                        CASE
                            WHEN `rp`.`lastPage` >= `rp`.`totalPages` THEN 'FINISHED'
                            ELSE 'READING'
                        END
                    FROM `reading_progress` AS `rp`
                    INNER JOIN `books` AS `b` ON `b`.`id` = `rp`.`bookId`
                    WHERE `rp`.`totalPages` > 0 AND `b`.`type` = 'PDF'
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `book_status` (`bookId`, `status`)
                    SELECT `ep`.`bookId`,
                        CASE
                            WHEN `ep`.`chapterIndex` >= (`ep`.`totalChapters` - 1)
                                 AND `ep`.`scrollFraction` >= 0.98 THEN 'FINISHED'
                            ELSE 'READING'
                        END
                    FROM `epub_progress` AS `ep`
                    INNER JOIN `books` AS `b` ON `b`.`id` = `ep`.`bookId`
                    WHERE `ep`.`totalChapters` > 0 AND `b`.`type` = 'EPUB'
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reading_time` (
                        `date` TEXT NOT NULL,
                        `seconds` INTEGER NOT NULL,
                        PRIMARY KEY(`date`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `epub_highlights` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookId` INTEGER NOT NULL,
                        `chapterIndex` INTEGER NOT NULL,
                        `startOffset` INTEGER NOT NULL,
                        `selectedText` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_epub_highlights_bookId_chapterIndex_startOffset`
                    ON `epub_highlights` (`bookId`, `chapterIndex`, `startOffset`)
                    """.trimIndent(),
                )
            }
        }

        @Volatile
        private var instance: MyBukuDatabase? = null

        fun getInstance(context: Context): MyBukuDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MyBukuDatabase::class.java,
                    "mybuku.db",
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                    )
                    .build()
                    .also { db ->
                        instance = db
                    }
            }
        }
    }
}
