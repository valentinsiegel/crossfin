package dev.naison.crossfin.ui

import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.SettingsRepository
import dev.naison.crossfin.ui.settings.FakeSettings
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class KnownSettingsTest {
    /** The first screen change is then drawn with the animations chosen, not with the default. */
    @Test
    fun theStartScreenWaitsForTheAnimations() {
        val stored = MutableSharedFlow<Animations>(replay = 1)
        val settings =
            object : SettingsRepository by FakeSettings() {
                override val animations = stored
            }
        val known = newViewModel {
            KnownSettings(settings, dev.naison.crossfin.ui.signin.FakeAccounts())
        }
        var read = false
        known.viewModelScope.launch {
            known.read()
            read = true
        }
        runQueued()
        assertFalse(read)
        stored.tryEmit(Animations.Minimal)
        runQueued()
        assertTrue(read)
    }
}
