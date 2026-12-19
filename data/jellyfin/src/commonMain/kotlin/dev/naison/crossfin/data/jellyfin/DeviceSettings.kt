package dev.naison.crossfin.data.jellyfin

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

/** Settings in the same file as the accounts: DataStore allows a single instance per file. */
internal class DeviceSettings(private val store: DataStore<Preferences>) : SettingsRepository {
    private val animationsKey = stringPreferencesKey("animations")

    // An unknown value, from another version of the app, or a file that cannot be read, counts as the default.
    override val animations: Flow<Animations> = store.data
        .map { prefs -> Animations.entries.firstOrNull { it.name == prefs[animationsKey] } ?: Animations.Normal }
        .catch { if (it is IOException) emit(Animations.Normal) else throw it }
        .distinctUntilChanged()

    override suspend fun setAnimations(animations: Animations) {
        store.edit { it[animationsKey] = animations.name }
    }
}
