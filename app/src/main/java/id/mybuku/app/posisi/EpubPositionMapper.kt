package id.mybuku.app.posisi

import kotlin.math.floor

/**
 * Pure math that maps an EPUB position (chapter index + scroll fraction inside the chapter)
 * to a single 0..1 slider value and back. Chapters differ in length, so the value is an estimate.
 */
object EpubPositionMapper {

    data class Position(
        val chapterIndex: Int,
        val scrollFraction: Float,
    )

    fun toSliderValue(
        chapterIndex: Int,
        scrollFraction: Float,
        chapterCount: Int,
    ): Float {
        if (chapterCount <= 0) return 0f
        val chapter = chapterIndex.coerceIn(0, chapterCount - 1)
        val inChapter = scrollFraction.coerceIn(0f, 1f)
        return ((chapter + inChapter) / chapterCount).coerceIn(0f, 1f)
    }

    fun fromSliderValue(
        sliderValue: Float,
        chapterCount: Int,
    ): Position {
        if (chapterCount <= 0) return Position(chapterIndex = 0, scrollFraction = 0f)
        val scaled = sliderValue.coerceIn(0f, 1f) * chapterCount
        val chapter = floor(scaled).toInt().coerceIn(0, chapterCount - 1)
        val inChapter = (scaled - chapter).coerceIn(0f, 1f)
        return Position(chapterIndex = chapter, scrollFraction = inChapter)
    }
}
