package dev.naison.crossfin

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.uikit.OnFocusBehavior
import androidx.compose.ui.window.ComposeUIViewController
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.data.jellyfin.jellyfinRepositories
import dev.naison.crossfin.resources.Res
import dev.naison.crossfin.ui.App
import dev.naison.crossfin.ui.LocalOnVideo
import dev.naison.crossfin.ui.UiGraph
import dev.naison.crossfin.ui.iosUiGraph
import dev.naison.crossfin.ui.licences.parseLicences
import dev.naison.crossfin.ui.player.NativePlayers
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import platform.Foundation.NSBundle
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfURL
import platform.UIKit.UIViewController

/**
 * The Kotlin code of the app, for the Xcode project, which makes it when the app starts, on the
 * main thread. One per process: DataStore allows a single instance per file. The only place that
 * names the dispatchers and creates a scope: the rest of the app gets them from here, through the
 * dependency graphs. [players]: the video players, which the Xcode project writes.
 */
class CrossfinApp(players: NativePlayers) {
    private val ui: UiGraph = run {
        val coroutines =
            AppCoroutines(
                CoroutineScope(SupervisorJob() + Dispatchers.Main),
                Dispatchers.IO,
                Dispatchers.Default,
            )
        // The version the Xcode project writes in Info.plist.
        val version =
            NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String
        iosUiGraph(
            jellyfinRepositories(version.orEmpty(), coroutines),
            version.orEmpty(),
            ::licences,
            players,
            coroutines,
        )
    }

    /**
     * The screens of the app, for the view controller of the Xcode project, which shows them over
     * the whole window. [onVideo]: called with true when the player's video shows and with false
     * when it leaves.
     */
    fun mainViewController(onVideo: (Boolean) -> Unit): UIViewController =
        ComposeUIViewController(
            // The screens make room for the keyboard themselves, from its insets.
            configure = { onFocusBehavior = OnFocusBehavior.DoNothing },
        ) {
            CompositionLocalProvider(LocalOnVideo provides onVideo) {
                // An iOS app does not close itself.
                App(ui, touch = true, onExit = {})
            }
        }
}

/** The open-source licences, written by the build (task licencesJson). */
@OptIn(ExperimentalForeignApi::class)
private fun licences() =
    parseLicences(
        checkNotNull(
            NSString.stringWithContentsOfURL(
                checkNotNull(NSURL.URLWithString(Res.getUri("files/licences.json"))),
                NSUTF8StringEncoding,
                error = null,
            ),
        ),
    )
