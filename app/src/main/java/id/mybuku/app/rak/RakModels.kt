package id.mybuku.app.rak

import id.mybuku.app.data.BookEntity
import id.mybuku.app.data.BookStatus
import id.mybuku.app.lompat.ReaderOpenTarget

/** The five tabs of the Rak screen, in display order. */
enum class RakTab(val label: String) {
    ALL("Semua"),
    READING("Membaca"),
    QUEUE("Antrean"),
    MARKED("Ditandai"),
    FINISHED("Selesai"),
}

/** One book with everything the Rak needs to draw its card. */
data class RakBookItem(
    val book: BookEntity,
    val status: BookStatus,
    val progressPercent: Int,
    val lastReadAt: Long?,
    val positionLabel: String?,
)

/** One bookmark or highlight shown in the Ditandai tab. */
data class RakMarkerItem(
    val key: String,
    val book: BookEntity,
    val label: String,
    val isHighlight: Boolean,
    val snippet: String?,
    val createdAt: Long,
    val target: ReaderOpenTarget,
)

/** UI state for the Rak screen. Lists are already filtered by [query] and ordered. */
data class RakUiState(
    val folderName: String? = null,
    val isDark: Boolean = false,
    val query: String = "",
    val totalBooks: Int = 0,
    val allBooks: List<RakBookItem> = emptyList(),
    val readingBooks: List<RakBookItem> = emptyList(),
    val queueBooks: List<RakBookItem> = emptyList(),
    val finishedBooks: List<RakBookItem> = emptyList(),
    val markers: List<RakMarkerItem> = emptyList(),
    val heroBook: RakBookItem? = null,
    val isScanning: Boolean = false,
    val errorMessage: String? = null,
)

/** Book title without the .pdf / .epub file extension. */
fun BookEntity.rakTitle(): String {
    val cleaned = displayName.replace(Regex("\\.(pdf|epub)$", RegexOption.IGNORE_CASE), "").trim()
    return cleaned.ifEmpty { displayName }
}

/** Short Indonesian label for how long ago a book was last read (Hari ini, Kemarin, 3 hari, 2 mgg, 1 bln). */
fun relativeReadLabel(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val days = ((now - timestamp) / 86_400_000L).coerceAtLeast(0L)
    return when {
        days < 1L -> "Hari ini"
        days < 2L -> "Kemarin"
        days < 14L -> "$days hari"
        days < 30L -> "${days / 7L} mgg"
        else -> "${days / 30L} bln"
    }
}
