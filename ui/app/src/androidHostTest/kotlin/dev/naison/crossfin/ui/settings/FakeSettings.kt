package dev.naison.crossfin.ui.settings

import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** Settings kept in memory. */
class FakeSettings(animations: Animations = Animations.Normal) : SettingsRepository {
    override val animations = MutableStateFlow(animations)

    override suspend fun setAnimations(animations: Animations) {
        this.animations.value = animations
    }
}
