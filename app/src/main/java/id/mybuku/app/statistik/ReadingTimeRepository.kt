package id.mybuku.app.statistik

import id.mybuku.app.data.ReadingTimeDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.ZoneId

/** Saves reading time per day in Room, off the main thread. */
class ReadingTimeRepository(
    private val readingTimeDao: ReadingTimeDao,
) {
    // Own scope so a final save still finishes after the reader screen has been closed.
    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Credits a segment of [seconds] that ended at [endMillis] to the local day(s) it belongs to. */
    fun addSegment(
        endMillis: Long,
        seconds: Long,
    ) {
        val pieces = ReadingTimeCalculator.splitSecondsByDay(
            endMillis = endMillis,
            seconds = seconds,
            zone = ZoneId.systemDefault(),
        )
        if (pieces.isEmpty()) return
        writeScope.launch {
            for ((date, pieceSeconds) in pieces) {
                try {
                    readingTimeDao.addSeconds(date.toString(), pieceSeconds)
                } catch (_: Exception) {
                    // Losing a few seconds of statistics must never crash the reader.
                }
            }
        }
    }
}
