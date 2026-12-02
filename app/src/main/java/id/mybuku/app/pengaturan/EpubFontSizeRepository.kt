package id.mybuku.app.pengaturan

import kotlinx.coroutines.flow.Flow

/** Coordinates reading, stepping, clamping, and persisting the global EPUB font size. */
class EpubFontSizeRepository(
    private val preferences: EpubFontSizePreferences,
) {
    fun observeFontSizePercent(): Flow<Int> = preferences.observeFontSizePercent()

    suspend fun getFontSizePercent(): Int = preferences.getFontSizePercent()

    suspend fun setFontSizePercent(percent: Int) {
        preferences.saveFontSizePercent(clampFontSizePercent(percent))
    }

    fun canDecrease(currentPercent: Int): Boolean {
        return clampFontSizePercent(currentPercent) > MIN_FONT_SIZE_PERCENT
    }

    fun canIncrease(currentPercent: Int): Boolean {
        return clampFontSizePercent(currentPercent) < MAX_FONT_SIZE_PERCENT
    }

    fun smallerFontSize(currentPercent: Int): Int {
        val clamped = clampFontSizePercent(currentPercent)
        return FONT_SIZE_STEPS_PERCENT.lastOrNull { it < clamped } ?: MIN_FONT_SIZE_PERCENT
    }

    fun largerFontSize(currentPercent: Int): Int {
        val clamped = clampFontSizePercent(currentPercent)
        return FONT_SIZE_STEPS_PERCENT.firstOrNull { it > clamped } ?: MAX_FONT_SIZE_PERCENT
    }

    companion object {
        val FONT_SIZE_STEPS_PERCENT: List<Int> = listOf(80, 90, 100, 115, 130, 150, 175, 200)
        const val MIN_FONT_SIZE_PERCENT = 80
        const val DEFAULT_FONT_SIZE_PERCENT = 100
        const val MAX_FONT_SIZE_PERCENT = 200

        fun clampFontSizePercent(percent: Int): Int {
            return percent.coerceIn(MIN_FONT_SIZE_PERCENT, MAX_FONT_SIZE_PERCENT)
        }
    }
}
