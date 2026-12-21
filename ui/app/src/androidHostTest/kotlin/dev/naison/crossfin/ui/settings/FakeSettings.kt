package dev.naison.crossfin.ui.settings

import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.HdrChoice
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.SaverPicture
import dev.naison.crossfin.core.ScreensaverRepository
import dev.naison.crossfin.core.ScreensaverSettings
import dev.naison.crossfin.core.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** Settings kept in memory. */
class FakeSettings(animations: Animations = Animations.Normal) : SettingsRepository {
    override val animations = MutableStateFlow(animations)
    override val screensaver = MutableStateFlow(ScreensaverSettings())
    override val hdr = MutableStateFlow(emptyMap<HdrSetting, HdrChoice>())

    override suspend fun setHdr(format: HdrSetting, choice: HdrChoice) {
        hdr.value = if (choice == HdrChoice.Auto) hdr.value - format else hdr.value + (format to choice)
    }

    override suspend fun setAnimations(animations: Animations) {
        this.animations.value = animations
    }

    override suspend fun setScreensaver(screensaver: ScreensaverSettings) {
        this.screensaver.value = screensaver
    }
}

/** [ScreensaverRepository] with fixed answers. [requests]: the libraries and ages of each pictures request. */
class FakeScreensaver(
    var picturesAnswer: Outcome<List<SaverPicture>> = Outcome.Success(emptyList()),
    var agesAnswer: Outcome<List<Int>> = Outcome.Success(emptyList()),
) : ScreensaverRepository {
    val requests = mutableListOf<Pair<List<String>, Int?>>()

    override suspend fun pictures(libraryIds: List<String>, maxAge: Int?, count: Int): Outcome<List<SaverPicture>> {
        requests += libraryIds to maxAge
        return picturesAnswer
    }

    override suspend fun ages() = agesAnswer
}
