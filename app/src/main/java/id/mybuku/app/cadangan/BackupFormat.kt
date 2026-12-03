package id.mybuku.app.cadangan

/** Names and version of the backup file format (JSON text only, no book content). */
internal object BackupFormat {
    const val APP_NAME = "MyBuku"

    /** Bump when the file layout changes. Older app versions refuse files with a higher number. */
    const val CURRENT_VERSION = 2

    const val PAGE_SIZE = 500

    const val KEY_APP = "aplikasi"
    const val KEY_VERSION = "versiFormat"
    const val KEY_EXPORTED_AT = "diekspor"
    const val KEY_BOOKS = "buku"
    const val KEY_PDF_PROGRESS = "progresPdf"
    const val KEY_EPUB_PROGRESS = "progresEpub"
    const val KEY_PDF_BOOKMARKS = "tandaPdf"
    const val KEY_EPUB_BOOKMARKS = "tandaEpub"
    const val KEY_EPUB_HIGHLIGHTS = "highlightEpub"
    const val KEY_READING_TIME = "waktuBaca"

    const val BOOK_ID = "id"
    const val BOOK_URI = "alamat"
    const val BOOK_NAME = "nama"
    const val BOOK_TYPE = "jenis"
    const val BOOK_ADDED_AT = "ditambahkan"
    const val BOOK_STATUS = "status"

    const val REF_BOOK_ID = "idBuku"
    const val UPDATED_AT = "diperbarui"
    const val CREATED_AT = "dibuat"
    const val PDF_LAST_PAGE = "halamanTerakhir"
    const val PDF_TOTAL_PAGES = "totalHalaman"
    const val PDF_BOOKMARK_PAGE = "halaman"
    const val EPUB_CHAPTER = "bab"
    const val EPUB_TOTAL_CHAPTERS = "totalBab"
    const val EPUB_SCROLL = "posisiGulir"
    const val HIGHLIGHT_START_OFFSET = "posisiTeks"
    const val HIGHLIGHT_TEXT = "teks"
    const val TIME_DATE = "tanggal"
    const val TIME_SECONDS = "detik"
}

/** Why a backup file could not be used. [userMessage] is shown to the user as is. */
internal class BackupException(
    val userMessage: String,
) : Exception(userMessage) {
    companion object {
        const val MESSAGE_INVALID =
            "File ini bukan file cadangan MyBuku atau sudah rusak. Data yang ada tidak berubah."
        const val MESSAGE_TOO_NEW =
            "File cadangan ini dibuat oleh MyBuku versi yang lebih baru. Perbarui app dulu. Data yang ada tidak berubah."
        const val MESSAGE_CANNOT_OPEN = "File tidak bisa dibuka. Data yang ada tidak berubah."

        fun invalid() = BackupException(MESSAGE_INVALID)
    }
}
