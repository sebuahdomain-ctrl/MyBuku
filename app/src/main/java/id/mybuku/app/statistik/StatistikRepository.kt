package id.mybuku.app.statistik

import id.mybuku.app.data.BookDao
import id.mybuku.app.data.BookEntity
import id.mybuku.app.data.BookStatus
import id.mybuku.app.data.BookStatusDao
import id.mybuku.app.data.ReadingTimeDao
import id.mybuku.app.epub.EpubProgressRepository
import id.mybuku.app.progres.ReadingProgressRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import java.time.LocalDate
import java.time.YearMonth

private class BooksPart(
    val books: List<BookEntity>,
    val finishedBookCount: Int,
    val progressByBookId: Map<Long, Int>,
)

/** Builds the statistics screen state from reading time, books, statuses, and progress stored in Room. */
class StatistikRepository(
    private val readingTimeDao: ReadingTimeDao,
    private val bookDao: BookDao,
    private val bookStatusDao: BookStatusDao,
    private val readingProgressRepository: ReadingProgressRepository,
    private val epubProgressRepository: EpubProgressRepository,
) {
    fun observeStatistik(
        today: LocalDate,
        selectedMonth: YearMonth,
    ): Flow<StatistikUiState> {
        val booksPart = combine(
            bookDao.observeBooks(),
            bookStatusDao.observeAllStatuses(),
            readingProgressRepository.observeProgressPercentByBookId(),
            epubProgressRepository.observeProgressPercentByBookId(),
        ) { books, statuses, pdfProgress, epubProgress ->
            val bookIds = books.map { it.id }.toHashSet()
            BooksPart(
                books = books,
                finishedBookCount = statuses.count { it.status == BookStatus.FINISHED && it.bookId in bookIds },
                progressByBookId = pdfProgress + epubProgress,
            )
        }

        return combine(
            readingTimeDao.observeAll(),
            booksPart,
        ) { rows, part ->
            val secondsByDate = ReadingTimeCalculator.toSecondsByDate(rows)
            StatistikUiState(
                isLoading = false,
                secondsToday = ReadingTimeCalculator.secondsOn(secondsByDate, today),
                secondsThisWeek = ReadingTimeCalculator.secondsThisWeek(secondsByDate, today),
                finishedBookCount = part.finishedBookCount,
                streakDays = ReadingTimeCalculator.streak(secondsByDate, today),
                lastSevenDays = ReadingTimeCalculator.lastSevenDays(secondsByDate, today),
                monthly = MonthlyStatistikCalculator.calculate(
                    secondsByDate = secondsByDate,
                    requestedMonth = selectedMonth,
                    today = today,
                ),
                bookProgress = part.books.map { book ->
                    BookProgressItem(
                        bookId = book.id,
                        title = book.displayName,
                        progressPercent = part.progressByBookId[book.id],
                    )
                },
            )
        }.flowOn(Dispatchers.Default)
    }
}
