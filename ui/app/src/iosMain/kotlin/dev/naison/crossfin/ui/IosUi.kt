package dev.naison.crossfin.ui

import androidx.compose.runtime.staticCompositionLocalOf
import coil3.PlatformContext
import coil3.SingletonImageLoader
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.Repositories
import dev.naison.crossfin.ui.licences.LicencesReader
import dev.naison.crossfin.ui.player.IosPlayerEngine
import dev.naison.crossfin.ui.player.NativePlayers
import dev.naison.crossfin.ui.player.PlayerEngine
import dev.naison.crossfin.ui.player.toCapabilities
import dev.naison.crossfin.ui.settings.CoilImageCache
import dev.naison.crossfin.ui.settings.useImageCacheSize

/**
 * Tells the app that the player's video shows (true) or has left (false). The app then turns an
 * iPhone to landscape and hides the status bar. The app's view controller gives it.
 */
val LocalOnVideo = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

/**
 * The [UiGraph] of the iOS app. Call it once per process, when the app starts: it sets the size of
 * the image cache. [version]: the installed version; [licences]: reads the open-source licences,
 * called off the main thread; [players]: the video players of the device. The app does not update
 * itself.
 */
fun iosUiGraph(
    repositories: Repositories,
    version: String,
    licences: LicencesReader,
    players: NativePlayers,
    coroutines: AppCoroutines,
): UiGraph {
    useImageCacheSize(repositories.settings, coroutines)
    val capabilities by lazy { players.formats.toCapabilities() }
    return UiGraph(
        repositories,
        updater = null,
        version,
        licences,
        PlayerEngine.Factory {
            IosPlayerEngine(
                players.create(),
                capabilities,
                repositories.playback::subtitleFile,
                coroutines,
            )
        },
        CoilImageCache({ SingletonImageLoader.get(PlatformContext.INSTANCE) }, coroutines),
        coroutines,
    )
}
