package dev.naison.crossfin.data.jellyfin

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.HdrChoice
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.core.ScreensaverSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.nio.file.Files
import kotlin.time.Duration.Companion.seconds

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
        val again = DeviceSettings(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) { file })
        assertEquals(Animations.Minimal, again.animations.first())
    }

    @Test
    fun anUnknownValueCountsAsNormal() = runBlocking {
        val prefs = PreferenceDataStoreFactory.create { file }
        prefs.edit { it[stringPreferencesKey("animations")] = "Lots" }
        assertEquals(Animations.Normal, DeviceSettings(prefs).animations.first())
    }

    @Test
    fun aFileThatCannotBeReadCountsAsNormal() = runBlocking {
        val broken = object : DataStore<Preferences> {
            override val data = flow<Preferences> { throw IOException("unreadable") }

            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) = throw IOException("unreadable")
        }
        assertEquals(Animations.Normal, DeviceSettings(broken).animations.first())
    }

    @Test
    fun screensaverSettingsAreTheBoardsUntilChangedAndKeptAcrossRestarts() = runBlocking {
        val first = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val settings = DeviceSettings(PreferenceDataStoreFactory.create(scope = first) { file })
        assertEquals(ScreensaverSettings(), settings.screensaver.first())
        // "No limit" is kept as such, not as the default age.
        val changed = ScreensaverSettings(false, 150.seconds, false, true, false, setOf("films"), null)
        settings.setScreensaver(changed)
        first.coroutineContext[Job]!!.cancelAndJoin()
        val again = DeviceSettings(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) { file })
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
        val again = DeviceSettings(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) { file })
        assertEquals(mapOf(HdrSetting.Hdr10Plus to HdrChoice.Off), again.hdr.first())
    }
}
