package dev.naison.crossfin.ui.settings

import dev.naison.crossfin.core.AdvancedSettings
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.AudioSettings
import dev.naison.crossfin.core.DisplaySettings
import dev.naison.crossfin.core.HdrChoice
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.core.HomeSettings
import dev.naison.crossfin.core.LibraryView
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PlaybackSettings
import dev.naison.crossfin.core.SaverImage
import dev.naison.crossfin.core.ScreensaverRepository
import dev.naison.crossfin.core.ScreensaverSettings
import dev.naison.crossfin.core.SettingsRepository
import dev.naison.crossfin.core.SignInSettings
import dev.naison.crossfin.core.SubtitleSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Settings kept in memory. */
class FakeSettings(animations: Animations = Animations.Normal) : SettingsRepository {
    override val animations = MutableStateFlow(animations)
    override val screensaver = MutableStateFlow(ScreensaverSettings())
    override val hdr = MutableStateFlow(emptyMap<HdrSetting, HdrChoice>())

    override suspend fun setHdr(format: HdrSetting, choice: HdrChoice): Outcome<Unit> {
        hdr.value =
            if (choice == HdrChoice.Auto) hdr.value - format else hdr.value + (format to choice)
        return Outcome.Success(Unit)
    }

    override suspend fun setAnimations(animations: Animations): Outcome<Unit> {
        this.animations.value = animations
        return Outcome.Success(Unit)
    }

    override suspend fun setScreensaver(screensaver: ScreensaverSettings): Outcome<Unit> {
        this.screensaver.value = screensaver
        return Outcome.Success(Unit)
    }

    private val libraryViews = MutableStateFlow(emptyMap<String, LibraryView>())

    override fun libraryView(libraryId: String): Flow<LibraryView> = libraryViews.map {
        it[libraryId] ?: LibraryView()
    }

    override suspend fun setLibraryView(libraryId: String, view: LibraryView): Outcome<Unit> {
        libraryViews.value += libraryId to view
        return Outcome.Success(Unit)
    }

    override val playback = MutableStateFlow(PlaybackSettings())
    override val subtitles = MutableStateFlow(SubtitleSettings())
    override val audio = MutableStateFlow(AudioSettings())
    override val home = MutableStateFlow(HomeSettings())
    override val display = MutableStateFlow(DisplaySettings())
    override val signIn = MutableStateFlow(SignInSettings())
    override val advanced = MutableStateFlow(AdvancedSettings())

    override suspend fun setPlayback(playback: PlaybackSettings): Outcome<Unit> {
        this.playback.value = playback
        return Outcome.Success(Unit)
    }

    override suspend fun setSubtitles(subtitles: SubtitleSettings): Outcome<Unit> {
        this.subtitles.value = subtitles
        return Outcome.Success(Unit)
    }

    override suspend fun setAudio(audio: AudioSettings): Outcome<Unit> {
        this.audio.value = audio
        return Outcome.Success(Unit)
    }

    override suspend fun setHome(home: HomeSettings): Outcome<Unit> {
        this.home.value = home
        return Outcome.Success(Unit)
    }

    override suspend fun setDisplay(display: DisplaySettings): Outcome<Unit> {
        this.display.value = display
        return Outcome.Success(Unit)
    }

    override suspend fun setSignIn(signIn: SignInSettings): Outcome<Unit> {
        this.signIn.value = signIn
        return Outcome.Success(Unit)
    }

    override suspend fun setAdvanced(advanced: AdvancedSettings): Outcome<Unit> {
        this.advanced.value = advanced
        return Outcome.Success(Unit)
    }
}

/**
 * [ScreensaverRepository] with fixed answers. [requests]: the libraries and ages of each pictures
 * request.
 */
class FakeScreensaver(
    var imagesAnswer: Outcome<List<SaverImage>> = Outcome.Success(emptyList()),
    var agesAnswer: Outcome<List<Int>> = Outcome.Success(emptyList()),
) : ScreensaverRepository {
    val requests = mutableListOf<Pair<List<String>, Int?>>()

    override suspend fun images(
        libraryIds: List<String>,
        maxAge: Int?,
        count: Int,
    ): Outcome<List<SaverImage>> {
        requests += libraryIds to maxAge
        return imagesAnswer
    }

    override suspend fun ages() = agesAnswer
}
