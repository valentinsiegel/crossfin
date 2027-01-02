package dev.naison.crossfin.data.jellyfin

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dev.naison.crossfin.core.AdvancedSettings
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.AudioSettings
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.DisplaySettings
import dev.naison.crossfin.core.HdrChoice
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.core.HomeSettings
import dev.naison.crossfin.core.LibraryView
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PlaybackSettings
import dev.naison.crossfin.core.ScreensaverSettings
import dev.naison.crossfin.core.SettingsRepository
import dev.naison.crossfin.core.SignInSettings
import dev.naison.crossfin.core.SubtitleSettings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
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

    override suspend fun setAnimations(animations: Animations): Outcome<Unit> = write {
        it[animationsKey] = animations.name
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

    override suspend fun setHdr(format: HdrSetting, choice: HdrChoice): Outcome<Unit> = write {
        if (choice == HdrChoice.Auto) it.remove(hdrKey(format))
        else it[hdrKey(format)] = choice.name
    }

    private fun hdrKey(format: HdrSetting) = stringPreferencesKey("hdr_${format.name}")

    override suspend fun setScreensaver(screensaver: ScreensaverSettings): Outcome<Unit> = write {
        it[saverInApp] = screensaver.inApp
        it[saverStartAfter] = screensaver.startAfter.inWholeSeconds.toInt()
        it[saverHighResolution] = screensaver.highResolution
        it[saverLogo] = screensaver.logo
        it[saverMoveClock] = screensaver.moveClock
        it[saverExcluded] = screensaver.excludedLibraries
        it[saverMaxAge] = screensaver.maxAge ?: -1
    }

    /**
     * 8 seconds, a Skip button time of earlier builds that is no longer a choice, counts as the
     * default.
     */
    override val playback: Flow<PlaybackSettings> =
        group("playback", PlaybackSettings()).map {
            if (it.skipButtonTime == 8.seconds)
                it.copy(skipButtonTime = PlaybackSettings.SKIP_BUTTON_TIME)
            else it
        }

    override suspend fun setPlayback(playback: PlaybackSettings): Outcome<Unit> =
        save("playback", playback)

    override val subtitles: Flow<SubtitleSettings> = group("subtitles", SubtitleSettings())

    override suspend fun setSubtitles(subtitles: SubtitleSettings): Outcome<Unit> =
        save("subtitles", subtitles)

    override val audio: Flow<AudioSettings> = group("audio", AudioSettings())

    override suspend fun setAudio(audio: AudioSettings): Outcome<Unit> = save("audio", audio)

    override val home: Flow<HomeSettings> = group("home", HomeSettings())

    override suspend fun setHome(home: HomeSettings): Outcome<Unit> = save("home", home)

    override val display: Flow<DisplaySettings> = group("display", DisplaySettings())

    override suspend fun setDisplay(display: DisplaySettings): Outcome<Unit> =
        save("display", display)

    override val signIn: Flow<SignInSettings> = group("sign_in", SignInSettings())

    override suspend fun setSignIn(signIn: SignInSettings): Outcome<Unit> = save("sign_in", signIn)

    override val advanced: Flow<AdvancedSettings> = group("advanced", AdvancedSettings())

    override suspend fun setAdvanced(advanced: AdvancedSettings): Outcome<Unit> =
        save("advanced", advanced)

    override fun libraryView(libraryId: String): Flow<LibraryView> =
        group("library_$libraryId", LibraryView())

    override suspend fun setLibraryView(libraryId: String, view: LibraryView): Outcome<Unit> =
        save("library_$libraryId", view)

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
                    STORED.decodeFromString(serializer, text)
                } catch (e: IllegalArgumentException) {
                    // A SerializationException is one.
                    default
                }
            }
            .catch { if (it is IOException) emit(default) else throw it }
            .distinctUntilChanged()

    private suspend inline fun <reified T> save(name: String, value: T): Outcome<Unit> {
        val text = STORED.encodeToString(serializer<T>(), value)
        return write { it[groupKey(name)] = text }
    }

    /** A change that the device cannot write gives [DataError.Unexpected]. */
    private suspend fun write(change: suspend (MutablePreferences) -> Unit): Outcome<Unit> =
        try {
            store.edit(change)
            Outcome.Success(Unit)
        } catch (e: IOException) {
            Outcome.Failure(DataError.Unexpected)
        }

    private fun groupKey(name: String) = stringPreferencesKey("settings_$name")
}

/**
 * Reads what this device keeps: a key that this version does not know is left out, and a value it
 * does not know counts as the default.
 */
internal val STORED: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}
