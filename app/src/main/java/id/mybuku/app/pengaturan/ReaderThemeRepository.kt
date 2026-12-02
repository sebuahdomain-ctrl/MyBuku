package id.mybuku.app.pengaturan

import kotlinx.coroutines.flow.Flow

/** Coordinates reading and toggling the global PDF reader theme. */
class ReaderThemeRepository(
    private val preferences: ReaderThemePreferences,
) {
    fun observeTheme(): Flow<ReaderTheme> = preferences.observeTheme()

    suspend fun getTheme(): ReaderTheme = preferences.getTheme()

    suspend fun setTheme(theme: ReaderTheme) {
        preferences.saveTheme(theme)
    }

    fun nextTheme(currentTheme: ReaderTheme): ReaderTheme {
        return when (currentTheme) {
            ReaderTheme.LIGHT -> ReaderTheme.DARK
            ReaderTheme.DARK -> ReaderTheme.LIGHT
        }
    }
}
