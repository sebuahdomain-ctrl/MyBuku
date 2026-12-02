package id.mybuku.app.statistik

import id.mybuku.app.data.ReadingTimeEntity
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Pure functions for reading-time splitting and statistics. No Android or database access. */
object ReadingTimeCalculator {
    /** Minimum reading seconds in a day to count for the streak (AI recommendation: 1 minute). */
    const val STREAK_MIN_SECONDS = 60L

    /** First day of the week (AI recommendation: Monday). */
    val WEEK_START: DayOfWeek = DayOfWeek.MONDAY

    /**
     * Splits a reading segment that ended at [endMillis] and lasted [seconds] into per-day pieces,
     * so a segment crossing local midnight is credited to both days.
     */
    fun splitSecondsByDay(
        endMillis: Long,
        seconds: Long,
        zone: ZoneId,
    ): List<Pair<LocalDate, Long>> {
        if (seconds <= 0L) return emptyList()
        val end = Instant.ofEpochMilli(endMillis).atZone(zone)
        val endDate = end.toLocalDate()
        val midnight = endDate.atStartOfDay(zone)
        val secondsAfterMidnight = Duration.between(midnight, end).seconds.coerceAtLeast(0L)
        if (seconds <= secondsAfterMidnight) {
            return listOf(endDate to seconds)
        }
        val result = mutableListOf<Pair<LocalDate, Long>>()
        if (secondsAfterMidnight > 0L) {
            result.add(endDate to secondsAfterMidnight)
        }
        result.add(endDate.minusDays(1) to (seconds - secondsAfterMidnight))
        return result
    }

    fun startOfWeek(today: LocalDate): LocalDate {
        return today.with(TemporalAdjusters.previousOrSame(WEEK_START))
    }

    fun secondsOn(
        secondsByDate: Map<LocalDate, Long>,
        date: LocalDate,
    ): Long = secondsByDate[date] ?: 0L

    fun secondsThisWeek(
        secondsByDate: Map<LocalDate, Long>,
        today: LocalDate,
    ): Long {
        val start = startOfWeek(today)
        var total = 0L
        var day = start
        while (!day.isAfter(today)) {
            total += secondsOn(secondsByDate, day)
            day = day.plusDays(1)
        }
        return total
    }

    /**
     * Consecutive days up to today with at least [STREAK_MIN_SECONDS] of reading.
     * If today does not qualify yet, counting starts from yesterday.
     */
    fun streak(
        secondsByDate: Map<LocalDate, Long>,
        today: LocalDate,
    ): Int {
        fun qualifies(date: LocalDate) = secondsOn(secondsByDate, date) >= STREAK_MIN_SECONDS

        var day = if (qualifies(today)) today else today.minusDays(1)
        var count = 0
        while (qualifies(day)) {
            count++
            day = day.minusDays(1)
        }
        return count
    }

    /** Seven days ending today (oldest first), each with its total seconds. */
    fun lastSevenDays(
        secondsByDate: Map<LocalDate, Long>,
        today: LocalDate,
    ): List<DayReading> {
        return (6 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            DayReading(
                date = date,
                label = dayLabel(date.dayOfWeek),
                seconds = secondsOn(secondsByDate, date),
            )
        }
    }

    fun toSecondsByDate(rows: List<ReadingTimeEntity>): Map<LocalDate, Long> {
        val result = HashMap<LocalDate, Long>(rows.size)
        for (row in rows) {
            val date = try {
                LocalDate.parse(row.date)
            } catch (_: Exception) {
                continue
            }
            result[date] = (result[date] ?: 0L) + row.seconds
        }
        return result
    }

    /** Whole minutes (rounded down). */
    fun minutesOf(seconds: Long): Long = (seconds.coerceAtLeast(0L)) / 60L

    /** Examples: "1 jam 25 menit", "2 jam", "12 menit", "0 menit". */
    fun formatDuration(seconds: Long): String {
        val totalMinutes = minutesOf(seconds)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours <= 0L -> "$minutes menit"
            minutes == 0L -> "$hours jam"
            else -> "$hours jam $minutes menit"
        }
    }

    fun dayLabel(dayOfWeek: DayOfWeek): String {
        return when (dayOfWeek) {
            DayOfWeek.MONDAY -> "Sen"
            DayOfWeek.TUESDAY -> "Sel"
            DayOfWeek.WEDNESDAY -> "Rab"
            DayOfWeek.THURSDAY -> "Kam"
            DayOfWeek.FRIDAY -> "Jum"
            DayOfWeek.SATURDAY -> "Sab"
            DayOfWeek.SUNDAY -> "Min"
        }
    }
}

/** Reading total of one day for the 7-day chart. */
data class DayReading(
    val date: LocalDate,
    val label: String,
    val seconds: Long,
)
