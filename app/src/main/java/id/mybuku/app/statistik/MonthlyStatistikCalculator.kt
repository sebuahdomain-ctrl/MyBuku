package id.mybuku.app.statistik

import java.time.LocalDate
import java.time.Month
import java.time.YearMonth

/** Reading total of one day inside a monthly bar chart. */
data class MonthDayReading(
    val dayOfMonth: Int,
    val seconds: Long,
)

/** Calculated statistics for one calendar month. */
data class MonthlyStatistik(
    val month: YearMonth,
    val monthTitle: String,
    val totalSeconds: Long,
    val readingDaysCount: Int,
    val averageSecondsPerDay: Long,
    val days: List<MonthDayReading>,
    val canGoPrevious: Boolean,
    val canGoNext: Boolean,
)

/** Pure functions for monthly reading statistics. No Android or database access. */
object MonthlyStatistikCalculator {
    fun calculate(
        secondsByDate: Map<LocalDate, Long>,
        requestedMonth: YearMonth,
        today: LocalDate,
    ): MonthlyStatistik {
        val currentMonth = YearMonth.from(today)
        val earliestDataMonth = secondsByDate.entries
            .asSequence()
            .filter { it.value > 0L }
            .map { YearMonth.from(it.key) }
            .minOrNull()
        val earliestMonth = if (earliestDataMonth != null && !earliestDataMonth.isAfter(currentMonth)) {
            earliestDataMonth
        } else {
            currentMonth
        }

        val clampedMonth = when {
            requestedMonth.isBefore(earliestMonth) -> earliestMonth
            requestedMonth.isAfter(currentMonth) -> currentMonth
            else -> requestedMonth
        }

        val daysInMonth = clampedMonth.lengthOfMonth()
        val days = ArrayList<MonthDayReading>(daysInMonth)
        var totalSeconds = 0L
        var readingDaysCount = 0

        for (day in 1..daysInMonth) {
            val date = clampedMonth.atDay(day)
            val seconds = ReadingTimeCalculator.secondsOn(secondsByDate, date).coerceAtLeast(0L)
            days.add(MonthDayReading(dayOfMonth = day, seconds = seconds))
            totalSeconds += seconds
            if (seconds > 0L) {
                readingDaysCount++
            }
        }

        // Elapsed days: for current month count up to today; for past months count all days in that month.
        val elapsedDays = if (clampedMonth == currentMonth) {
            today.dayOfMonth.coerceIn(1, daysInMonth)
        } else {
            daysInMonth
        }
        val averageSecondsPerDay = totalSeconds / elapsedDays.toLong()

        return MonthlyStatistik(
            month = clampedMonth,
            monthTitle = formatMonthYear(clampedMonth),
            totalSeconds = totalSeconds,
            readingDaysCount = readingDaysCount,
            averageSecondsPerDay = averageSecondsPerDay,
            days = days,
            canGoPrevious = clampedMonth.isAfter(earliestMonth),
            canGoNext = clampedMonth.isBefore(currentMonth),
        )
    }

    fun formatMonthYear(yearMonth: YearMonth): String {
        val monthName = when (yearMonth.month) {
            Month.JANUARY -> "Januari"
            Month.FEBRUARY -> "Februari"
            Month.MARCH -> "Maret"
            Month.APRIL -> "April"
            Month.MAY -> "Mei"
            Month.JUNE -> "Juni"
            Month.JULY -> "Juli"
            Month.AUGUST -> "Agustus"
            Month.SEPTEMBER -> "September"
            Month.OCTOBER -> "Oktober"
            Month.NOVEMBER -> "November"
            Month.DECEMBER -> "Desember"
        }
        return "$monthName ${yearMonth.year}"
    }
}
