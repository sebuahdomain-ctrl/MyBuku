package id.mybuku.app.statistik

/** One row in the per-book progress list. [progressPercent] is null for books never opened. */
data class BookProgressItem(
    val bookId: Long,
    val title: String,
    val progressPercent: Int?,
)

/** UI state for the statistics screen. */
data class StatistikUiState(
    val isLoading: Boolean = true,
    val secondsToday: Long = 0L,
    val secondsThisWeek: Long = 0L,
    val finishedBookCount: Int = 0,
    val streakDays: Int = 0,
    val lastSevenDays: List<DayReading> = emptyList(),
    val monthly: MonthlyStatistik? = null,
    val bookProgress: List<BookProgressItem> = emptyList(),
)
