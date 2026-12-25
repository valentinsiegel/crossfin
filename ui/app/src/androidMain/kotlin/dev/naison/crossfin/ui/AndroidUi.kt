package dev.naison.crossfin.ui

import android.content.Context
import coil3.SingletonImageLoader
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.Repositories
import dev.naison.crossfin.core.Updater
import dev.naison.crossfin.ui.licences.LicencesReader
import dev.naison.crossfin.ui.player.ExoPlayerEngine
import dev.naison.crossfin.ui.player.PlayerEngine
import dev.naison.crossfin.ui.player.capabilitiesOf
import dev.naison.crossfin.ui.settings.CoilImageCache
import dev.naison.crossfin.ui.settings.useImageCacheSize

/**
 * The [UiGraph] of the Android app. Call it once per process, when the app starts: it starts
 * reading what this TV plays and sets the size of the image cache. [updater]: the app's updates,
 * null in builds that do not update themselves; [version]: the installed version; [licences]: reads
 * the open-source licences, called off the main thread. [silent]: asked when a player opens; true
 * for a player that outputs no sound.
 */
fun androidUiGraph(
    context: Context,
    repositories: Repositories,
    updater: Updater?,
    version: String,
    licences: LicencesReader,
    coroutines: AppCoroutines,
    silent: () -> Boolean,
): UiGraph {
    val app = context.applicationContext
    val capabilities = capabilitiesOf(app, coroutines)
    useImageCacheSize(repositories.settings, coroutines)
    return UiGraph(
        repositories,
        updater,
        version,
        licences,
        PlayerEngine.Factory {
            ExoPlayerEngine(
                app,
                capabilities,
                repositories.playback::subtitleFile,
                coroutines,
                silent(),
            )
        },
        CoilImageCache({ SingletonImageLoader.get(app) }, coroutines),
        coroutines,
    )
}
