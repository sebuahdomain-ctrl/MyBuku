package id.mybuku.app.pengaturan

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

internal val Context.readerSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mybuku_reader_settings",
)

/** Stores the global PDF reader theme preference in DataStore Preferences. */
class ReaderThemePreferences(
    private val context: Context,
) {
    private val appContext = context.applicationContext

    fun observeTheme(): Flow<ReaderTheme> {
        return appContext.readerSettingsDataStore.data
            .catch { exception ->
                if (exception is IOException) emit(emptyPreferences()) else throw exception
            }
            .map { preferences ->
                if (preferences[IS_DARK_THEME_KEY] == true) ReaderTheme.DARK else ReaderTheme.LIGHT
            }
    }

    suspend fun getTheme(): ReaderTheme = observeTheme().first()

    suspend fun saveTheme(theme: ReaderTheme) {
        appContext.readerSettingsDataStore.edit { preferences ->
            preferences[IS_DARK_THEME_KEY] = (theme == ReaderTheme.DARK)
        }
    }

    companion object {
        private val IS_DARK_THEME_KEY = booleanPreferencesKey("is_dark_theme")
    }
}
