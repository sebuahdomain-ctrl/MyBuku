package id.mybuku.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.myBukuDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mybuku_preferences",
)

/** Stores the persisted book folder URI in DataStore Preferences. */
class BookFolderPreferences(
    private val context: Context,
) {
    private val appContext = context.applicationContext

    suspend fun getBookFolderUri(): String? {
        return appContext.myBukuDataStore.data
            .catch { exception ->
                if (exception is IOException) emit(emptyPreferences()) else throw exception
            }
            .map { preferences -> preferences[BOOK_FOLDER_URI_KEY] }
            .first()
    }

    suspend fun saveBookFolderUri(uriString: String) {
        appContext.myBukuDataStore.edit { preferences ->
            preferences[BOOK_FOLDER_URI_KEY] = uriString
        }
    }

    companion object {
        private val BOOK_FOLDER_URI_KEY = stringPreferencesKey("book_folder_uri")
    }
}
