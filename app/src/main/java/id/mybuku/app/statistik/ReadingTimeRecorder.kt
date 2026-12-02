package id.mybuku.app.statistik

import android.os.SystemClock

/**
 * Counts seconds while the reader is shown and the app is in front.
 * Call [start] and [stop] from the main thread only. [flush] saves the time counted so far.
 */
class ReadingTimeRecorder(
    private val repository: ReadingTimeRepository,
) {
    private var runningSinceElapsed: Long = NOT_RUNNING

    fun start() {
        if (runningSinceElapsed != NOT_RUNNING) return
        runningSinceElapsed = SystemClock.elapsedRealtime()
    }

    fun flush() {
        if (runningSinceElapsed == NOT_RUNNING) return
        val nowElapsed = SystemClock.elapsedRealtime()
        val wholeSeconds = (nowElapsed - runningSinceElapsed) / 1000L
        if (wholeSeconds <= 0L) return
        runningSinceElapsed += wholeSeconds * 1000L
        // Leftover milliseconds (< 1 s) stay counted for the next flush.
        val leftoverMillis = nowElapsed - runningSinceElapsed
        repository.addSegment(
            endMillis = System.currentTimeMillis() - leftoverMillis,
            seconds = wholeSeconds,
        )
    }

    fun stop() {
        if (runningSinceElapsed == NOT_RUNNING) return
        flush()
        runningSinceElapsed = NOT_RUNNING
    }

    private companion object {
        const val NOT_RUNNING = -1L
    }
}
