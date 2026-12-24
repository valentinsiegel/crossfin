package dev.naison.crossfin.data.jellyfin

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dev.naison.crossfin.core.AdvancedSettings
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.AudioSettings
import dev.naison.crossfin.core.DisplaySettings
import dev.naison.crossfin.core.HdrChoice
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.core.HomeSettings
import dev.naison.crossfin.core.PlaybackSettings
import dev.naison.crossfin.core.ScreensaverSettings
import dev.naison.crossfin.core.SettingsRepository
import dev.naison.crossfin.core.SignInSettings
import dev.naison.crossfin.core.SubtitleSettings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

/** Settings in the same file as the accounts: DataStore allows a single instance per file. */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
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

    // An unknown value, from another version of the app, or a file that cannot be read, counts as
    // the default.
    override val animations: Flow<Animations> =
        store.data
            .map { prefs ->
                Animations.entries.firstOrNull { it.name == prefs[animationsKey] }
                    ?: Animations.Normal
            }
            .catch { if (it is IOException) emit(Animations.Normal) else throw it }
            .distinctUntilChanged()

    override suspend fun setAnimations(animations: Animations) {
        store.edit { it[animationsKey] = animations.name }
    }

    override val screensaver: Flow<ScreensaverSettings> =
        store.data
            .map { prefs ->
                val default = ScreensaverSettings()
                ScreensaverSettings(
                    inApp = prefs[saverInApp] ?: default.inApp,
                    startAfter =
                        prefs[saverStartAfter]?.takeIf { it > 0 }?.seconds ?: default.startAfter,
                    highResolution = prefs[saverHighResolution] ?: default.highResolution,
                    logo = prefs[saverLogo] ?: default.logo,
                    moveClock = prefs[saverMoveClock] ?: default.moveClock,
                    excludedLibraries = prefs[saverExcluded] ?: default.excludedLibraries,
                    maxAge =
                        prefs[saverMaxAge].let { age ->
                            if (age == null) default.maxAge else age.takeIf { it >= 0 }
                        },
                )
            }
            .catch { if (it is IOException) emit(ScreensaverSettings()) else throw it }
            .distinctUntilChanged()

    override val hdr: Flow<Map<HdrSetting, HdrChoice>> =
        store.data
            .map { prefs ->
                HdrSetting.entries
                    .mapNotNull { format ->
                        HdrChoice.entries
                            .firstOrNull { it.name == prefs[hdrKey(format)] }
                            ?.takeIf { it != HdrChoice.Auto }
                            ?.let { format to it }
                    }
                    .toMap()
            }
            .catch { if (it is IOException) emit(emptyMap()) else throw it }
            .distinctUntilChanged()

    override suspend fun setHdr(format: HdrSetting, choice: HdrChoice) {
        store.edit {
            if (choice == HdrChoice.Auto) it.remove(hdrKey(format))
            else it[hdrKey(format)] = choice.name
        }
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

    /**
     * 8 seconds, a Skip button time of earlier builds that is no longer a choice, counts as the
     * default.
     */
    override val playback =
        group<PlaybackSettings>("playback", PlaybackSettings()).map {
            if (it.skipButtonTime == 8.seconds)
                it.copy(skipButtonTime = PlaybackSettings().skipButtonTime)
            else it
        }

    override suspend fun setPlayback(playback: PlaybackSettings) = save("playback", playback)

    override val subtitles = group<SubtitleSettings>("subtitles", SubtitleSettings())

    override suspend fun setSubtitles(subtitles: SubtitleSettings) = save("subtitles", subtitles)

    override val audio = group<AudioSettings>("audio", AudioSettings())

    override suspend fun setAudio(audio: AudioSettings) = save("audio", audio)

    override val home = group<HomeSettings>("home", HomeSettings())

    override suspend fun setHome(home: HomeSettings) = save("home", home)

    override val display = group<DisplaySettings>("display", DisplaySettings())

    override suspend fun setDisplay(display: DisplaySettings) = save("display", display)

    override val signIn = group<SignInSettings>("sign_in", SignInSettings())

    override suspend fun setSignIn(signIn: SignInSettings) = save("sign_in", signIn)

    override val advanced = group<AdvancedSettings>("advanced", AdvancedSettings())

    override suspend fun setAdvanced(advanced: AdvancedSettings) = save("advanced", advanced)

    /**
     * A group of settings kept as JSON under one key, with only the values that differ from the
     * defaults: a default changed in a later version applies to the settings the user has not
     * changed. An unknown value of a setting counts as its default; a group that cannot be read at
     * all counts as its defaults.
     */
    private inline fun <reified T> group(name: String, default: T): Flow<T> =
        group(name, default, serializer())

    private fun <T> group(name: String, default: T, serializer: KSerializer<T>): Flow<T> =
        store.data
            .map { prefs ->
                val text = prefs[groupKey(name)] ?: return@map default
                try {
                    JSON.decodeFromString(serializer, text)
                } catch (e: SerializationException) {
                    default
                } catch (e: IllegalArgumentException) {
                    default
                }
            }
            .catch { if (it is IOException) emit(default) else throw it }
            .distinctUntilChanged()

    private suspend inline fun <reified T> save(name: String, value: T) {
        val text = JSON.encodeToString(serializer<T>(), value)
        store.edit { it[groupKey(name)] = text }
    }

    private fun groupKey(name: String) = stringPreferencesKey("settings_$name")
}

private val JSON = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}
