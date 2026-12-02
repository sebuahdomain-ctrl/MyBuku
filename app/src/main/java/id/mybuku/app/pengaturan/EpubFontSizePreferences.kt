package id.mybuku.app.pengaturan

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

/** Stores the global EPUB font size percentage preference in DataStore Preferences. */
class EpubFontSizePreferences(
    context: Context,
) {
    private val appContext = context.applicationContext

    fun observeFontSizePercent(): Flow<Int> {
        return appContext.readerSettingsDataStore.data
            .catch { exception ->
                if (exception is IOException) emit(emptyPreferences()) else throw exception
            }
            .map { preferences ->
                val stored = preferences[EPUB_FONT_SIZE_PERCENT_KEY] ?: DEFAULT_FONT_SIZE_PERCENT
                EpubFontSizeRepository.clampFontSizePercent(stored)
            }
    }

    suspend fun getFontSizePercent(): Int = observeFontSizePercent().first()

    suspend fun saveFontSizePercent(percent: Int) {
        val clamped = EpubFontSizeRepository.clampFontSizePercent(percent)
        appContext.readerSettingsDataStore.edit { preferences ->
            preferences[EPUB_FONT_SIZE_PERCENT_KEY] = clamped
        }
    }

    companion object {
        const val DEFAULT_FONT_SIZE_PERCENT = 100
        private val EPUB_FONT_SIZE_PERCENT_KEY = intPreferencesKey("epub_font_size_percent")
    }
}
