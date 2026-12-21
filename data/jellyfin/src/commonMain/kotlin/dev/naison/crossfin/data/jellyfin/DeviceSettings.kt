package dev.naison.crossfin.data.jellyfin

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.HdrChoice
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.core.ScreensaverSettings
import dev.naison.crossfin.core.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import kotlin.time.Duration.Companion.seconds

/** Settings in the same file as the accounts: DataStore allows a single instance per file. */
internal class DeviceSettings(private val store: DataStore<Preferences>) : SettingsRepository {
    private val animationsKey = stringPreferencesKey("animations")
    private val saverInApp = booleanPreferencesKey("screensaver_in_app")
    private val saverStartAfter = intPreferencesKey("screensaver_start_after_seconds")
    private val saverHighResolution = booleanPreferencesKey("screensaver_high_resolution")
    private val saverLogo = booleanPreferencesKey("screensaver_logo")
    private val saverMoveClock = booleanPreferencesKey("screensaver_move_clock")
    private val saverExcluded = stringSetPreferencesKey("screensaver_excluded_libraries")

    /** -1: no limit. */
    private val saverMaxAge = intPreferencesKey("screensaver_max_age")

    // An unknown value, from another version of the app, or a file that cannot be read, counts as the default.
    override val animations: Flow<Animations> = store.data
        .map { prefs -> Animations.entries.firstOrNull { it.name == prefs[animationsKey] } ?: Animations.Normal }
        .catch { if (it is IOException) emit(Animations.Normal) else throw it }
        .distinctUntilChanged()

    override suspend fun setAnimations(animations: Animations) {
        store.edit { it[animationsKey] = animations.name }
    }

    override val screensaver: Flow<ScreensaverSettings> = store.data
        .map { prefs ->
            val default = ScreensaverSettings()
            ScreensaverSettings(
                inApp = prefs[saverInApp] ?: default.inApp,
                startAfter = prefs[saverStartAfter]?.takeIf { it > 0 }?.seconds ?: default.startAfter,
                highResolution = prefs[saverHighResolution] ?: default.highResolution,
                logo = prefs[saverLogo] ?: default.logo,
                moveClock = prefs[saverMoveClock] ?: default.moveClock,
                excludedLibraries = prefs[saverExcluded] ?: default.excludedLibraries,
                maxAge = prefs[saverMaxAge].let { age -> if (age == null) default.maxAge else age.takeIf { it >= 0 } },
            )
        }
        .catch { if (it is IOException) emit(ScreensaverSettings()) else throw it }
        .distinctUntilChanged()

    override val hdr: Flow<Map<HdrSetting, HdrChoice>> = store.data
        .map { prefs ->
            HdrSetting.entries.mapNotNull { format ->
                HdrChoice.entries.firstOrNull { it.name == prefs[hdrKey(format)] }?.takeIf { it != HdrChoice.Auto }?.let { format to it }
            }.toMap()
        }
        .catch { if (it is IOException) emit(emptyMap()) else throw it }
        .distinctUntilChanged()

    override suspend fun setHdr(format: HdrSetting, choice: HdrChoice) {
        store.edit { if (choice == HdrChoice.Auto) it.remove(hdrKey(format)) else it[hdrKey(format)] = choice.name }
    }

    private fun hdrKey(format: HdrSetting) = stringPreferencesKey("hdr_${format.name}")

    override suspend fun setScreensaver(screensaver: ScreensaverSettings) {
        store.edit {
            it[saverInApp] = screensaver.inApp
            it[saverStartAfter] = screensaver.startAfter.inWholeSeconds.toInt()
            it[saverHighResolution] = screensaver.highResolution
            it[saverLogo] = screensaver.logo
            it[saverMoveClock] = screensaver.moveClock
            it[saverExcluded] = screensaver.excludedLibraries
            it[saverMaxAge] = screensaver.maxAge ?: -1
        }
    }
}
