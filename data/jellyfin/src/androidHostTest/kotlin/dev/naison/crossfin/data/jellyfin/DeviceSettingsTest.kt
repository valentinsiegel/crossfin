package dev.naison.crossfin.data.jellyfin

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.naison.crossfin.core.AdvancedSettings
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.AudioSettings
import dev.naison.crossfin.core.AutoSignIn
import dev.naison.crossfin.core.ClockSetting
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.DisplaySettings
import dev.naison.crossfin.core.HdrChoice
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.core.HomeRow
import dev.naison.crossfin.core.HomeSettings
import dev.naison.crossfin.core.LibrarySort
import dev.naison.crossfin.core.LibraryView
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Passthrough
import dev.naison.crossfin.core.PictureFit
import dev.naison.crossfin.core.PlaybackSettings
import dev.naison.crossfin.core.ScreensaverSettings
import dev.naison.crossfin.core.SegmentAction
import dev.naison.crossfin.core.SegmentKind
import dev.naison.crossfin.core.SignInSettings
import dev.naison.crossfin.core.SoundOutput
import dev.naison.crossfin.core.SubtitleColour
import dev.naison.crossfin.core.SubtitleSettings
import dev.naison.crossfin.core.TimeFormat
import dev.naison.crossfin.core.homeRows
import java.io.IOException
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking

class DeviceSettingsTest {
    private val file = Files.createTempDirectory("store").resolve("test.preferences_pb").toFile()

    @Test
    fun animationsAreNormalUntilChangedAndKeptAcrossRestarts() = runBlocking {
        val first = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val settings = DeviceSettings(PreferenceDataStoreFactory.create(scope = first) { file })
        assertEquals(Animations.Normal, settings.animations.first())
        settings.setAnimations(Animations.Minimal)
        assertEquals(Animations.Minimal, settings.animations.first())
        // A restart: the first store is closed, a new one reads the same file.
        first.coroutineContext[Job]!!.cancelAndJoin()
        val again =
            DeviceSettings(
                PreferenceDataStoreFactory.create(
                    scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
                ) {
                    file
                },
            )
        assertEquals(Animations.Minimal, again.animations.first())
    }

    @Test
    fun anUnknownValueCountsAsNormal() = runBlocking {
        val prefs = PreferenceDataStoreFactory.create { file }
        prefs.edit { it[stringPreferencesKey("animations")] = "Lots" }
        assertEquals(Animations.Normal, DeviceSettings(prefs).animations.first())
    }

    private val broken =
        object : DataStore<Preferences> {
            override val data = flow<Preferences> { throw IOException("unreadable") }

            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
                throw IOException("unreadable")
        }

    @Test
    fun aFileThatCannotBeReadCountsAsNormal() = runBlocking {
        assertEquals(Animations.Normal, DeviceSettings(broken).animations.first())
    }

    @Test
    fun aChangeThatCannotBeWrittenIsAFailure() = runBlocking {
        val settings = DeviceSettings(broken)
        val failure = Outcome.Failure(DataError.Unexpected)
        assertEquals(failure, settings.setAnimations(Animations.Minimal))
        assertEquals(failure, settings.setHdr(HdrSetting.Hdr10, HdrChoice.Off))
        assertEquals(failure, settings.setScreensaver(ScreensaverSettings()))
        assertEquals(failure, settings.setPlayback(PlaybackSettings()))
    }

    @Test
    fun screensaverSettingsAreTheBoardsUntilChangedAndKeptAcrossRestarts() = runBlocking {
        val first = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val settings = DeviceSettings(PreferenceDataStoreFactory.create(scope = first) { file })
        assertEquals(ScreensaverSettings(), settings.screensaver.first())
        // "No limit" is kept as such, not as the default age.
        val changed =
            ScreensaverSettings(false, 150.seconds, false, true, false, setOf("films"), null)
        settings.setScreensaver(changed)
        first.coroutineContext[Job]!!.cancelAndJoin()
        val again =
            DeviceSettings(
                PreferenceDataStoreFactory.create(
                    scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
                ) {
                    file
                },
            )
        assertEquals(changed, again.screensaver.first())
    }

    @Test
    fun hdrFormatsAreAutoUntilChangedAndKeptAcrossRestarts() = runBlocking {
        val first = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val settings = DeviceSettings(PreferenceDataStoreFactory.create(scope = first) { file })
        assertEquals(emptyMap<HdrSetting, HdrChoice>(), settings.hdr.first())
        settings.setHdr(HdrSetting.Hdr10Plus, HdrChoice.Off)
        settings.setHdr(HdrSetting.DolbyVision7, HdrChoice.On)
        settings.setHdr(HdrSetting.DolbyVision7, HdrChoice.Auto)
        first.coroutineContext[Job]!!.cancelAndJoin()
        val again =
            DeviceSettings(
                PreferenceDataStoreFactory.create(
                    scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
                ) {
                    file
                },
            )
        assertEquals(mapOf(HdrSetting.Hdr10Plus to HdrChoice.Off), again.hdr.first())
    }

    @Test
    fun eachLibraryKeepsItsOwnSortAndFilters() = runBlocking {
        val first = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val settings = DeviceSettings(PreferenceDataStoreFactory.create(scope = first) { file })
        assertEquals(LibraryView(), settings.libraryView("films").first())
        val films =
            LibraryView(LibrarySort.Rating, watched = false, setOf("Drama", "Comedy"), setOf(1990))
        settings.setLibraryView("films", films)
        first.coroutineContext[Job]!!.cancelAndJoin()
        val again =
            DeviceSettings(
                PreferenceDataStoreFactory.create(
                    scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
                ) {
                    file
                },
            )
        assertEquals(films, again.libraryView("films").first())
        assertEquals(LibraryView(), again.libraryView("shows").first())
    }

    @Test
    fun everyGroupIsTheBoardsUntilChangedAndKeptAcrossRestarts() = runBlocking {
        val first = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val settings = DeviceSettings(PreferenceDataStoreFactory.create(scope = first) { file })
        assertEquals(PlaybackSettings(), settings.playback.first())
        assertEquals(10.seconds, settings.playback.first().skipButtonTime)
        assertEquals(SubtitleSettings(), settings.subtitles.first())
        assertEquals(HomeSettings(), settings.home.first())
        assertEquals(SignInSettings(), settings.signIn.first())
        val playback =
            PlaybackSettings(
                playNextByItself = false,
                skipButtonTime = null,
                stillWatchingAfter = null,
                segments =
                    PlaybackSettings().segments + (SegmentKind.Intro to SegmentAction.SkipByItself),
                maxBitrate = 1_500_000,
                pictureFit = PictureFit.Stretch,
                resumeEarlier = 2.minutes,
            )
        val subtitles = SubtitleSettings(preferExternal = false, colour = SubtitleColour.Yellow)
        val audio = AudioSettings(SoundOutput.Stereo)
        val home =
            HomeSettings(
                rows =
                    listOf(
                        HomeRow("recently_added:films"),
                        HomeRow(HomeRow.CONTINUE_WATCHING, shown = false),
                    ),
                keepInContinueWatching = null,
            )
        val display =
            DisplaySettings(ClockSetting.Always, TimeFormat.Hours12, episodeCountBadge = false)
        val signIn = SignInSettings(AutoSignIn.Account("server", "user"), alwaysAskPassword = true)
        val advanced =
            AdvancedSettings(
                assSubtitles = true,
                h264Level = 51,
                hevcLevel = 41,
                passthrough = mapOf(Passthrough.Dts to HdrChoice.Off),
                imageCacheMegabytes = 1000,
            )
        settings.setPlayback(playback)
        settings.setSubtitles(subtitles)
        settings.setAudio(audio)
        settings.setHome(home)
        settings.setDisplay(display)
        settings.setSignIn(signIn)
        settings.setAdvanced(advanced)
        first.coroutineContext[Job]!!.cancelAndJoin()
        val again =
            DeviceSettings(
                PreferenceDataStoreFactory.create(
                    scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
                ) {
                    file
                },
            )
        assertEquals(playback, again.playback.first())
        assertEquals(subtitles, again.subtitles.first())
        assertEquals(audio, again.audio.first())
        assertEquals(home, again.home.first())
        assertEquals(display, again.display.first())
        assertEquals(signIn, again.signIn.first())
        assertEquals(advanced, again.advanced.first())
    }

    @Test
    fun anUnknownValueOfASettingCountsAsItsDefaultAndUnreadableGroupAsItsDefaults() = runBlocking {
        val prefs = PreferenceDataStoreFactory.create { file }
        prefs.edit {
            it[stringPreferencesKey("settings_playback")] =
                """{"pictureFit":"Zoom","jumpLength":"PT30S","newSetting":1}"""
            it[stringPreferencesKey("settings_display")] = "not json"
        }
        val settings = DeviceSettings(prefs)
        assertEquals(PlaybackSettings(jumpLength = 30.seconds), settings.playback.first())
        assertEquals(DisplaySettings(), settings.display.first())
    }

    @Test
    fun theRemovedUpNextTimeIsIgnoredAndAnEightSecondSkipButtonCountsAsTheDefault() = runBlocking {
        val prefs = PreferenceDataStoreFactory.create { file }
        prefs.edit {
            it[stringPreferencesKey("settings_playback")] =
                """{"upNextTime":"PT30S","skipButtonTime":"PT8S"}"""
        }
        assertEquals(PlaybackSettings(), DeviceSettings(prefs).playback.first())
        prefs.edit {
            it[stringPreferencesKey("settings_playback")] =
                """{"upNextTime":null,"skipButtonTime":"PT15S"}"""
        }
        assertEquals(
            PlaybackSettings(skipButtonTime = 15.seconds),
            DeviceSettings(prefs).playback.first(),
        )
    }

    @Test
    fun homeRowsKeepTheUsersOrderAndNewLibrariesComeShownAtTheEnd() {
        val home =
            HomeSettings(
                rows =
                    listOf(
                        HomeRow("recently_added:shows"),
                        HomeRow(HomeRow.CONTINUE_WATCHING, shown = false),
                        HomeRow("recently_added:gone"),
                    ),
            )
        val available =
            listOf(HomeRow.CONTINUE_WATCHING, "recently_added:films", "recently_added:shows")
        assertEquals(
            listOf(
                HomeRow("recently_added:shows"),
                HomeRow(HomeRow.CONTINUE_WATCHING, shown = false),
                HomeRow("recently_added:films"),
            ),
            home.homeRows(available),
        )
    }
}
