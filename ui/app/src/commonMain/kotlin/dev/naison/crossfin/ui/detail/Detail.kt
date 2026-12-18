package dev.naison.crossfin.ui.detail

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.Credit
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.design.ToastData
import dev.naison.crossfin.ui.design.ToastHost
import dev.naison.crossfin.ui.design.ToastState
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.toast_cant_mark_unwatched
import dev.naison.crossfin.ui.resources.toast_cant_mark_watched
import dev.naison.crossfin.ui.resources.toast_server_no_answer
import dev.naison.crossfin.ui.signInAgainIfEnded
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import dev.naison.crossfin.ui.player.PlayerOpening
import kotlin.time.Duration

/** A cast or guest card of the show and film details. */
data class PersonEntry(val personId: String, val name: String, val role: String?, val image: String?)

fun Credit.toEntry(images: ImageUrls) = PersonEntry(personId, name, character, image?.let { images.url(it, 168, 252) })

/** The failure toasts of the watched mark (board ToastErrors). */
enum class WatchToast { CantMarkWatched, CantMarkUnwatched }

/** Shows [toast] at the bottom centre for 3 seconds, then tells [onShown]. */
@Composable
fun BoxScope.WatchToastHost(toast: WatchToast?, onShown: () -> Unit) {
    val toasts = remember { ToastState() }
    val watched = stringResource(Res.string.toast_cant_mark_watched)
    val unwatched = stringResource(Res.string.toast_cant_mark_unwatched)
    val text = stringResource(Res.string.toast_server_no_answer)
    LaunchedEffect(toast) {
        if (toast == null) return@LaunchedEffect
        toasts.show(ToastData(if (toast == WatchToast.CantMarkWatched) watched else unwatched, text))
        onShown()
    }
    ToastHost(toasts)
}

/**
 * What the show and film details do alike: open the player and know when the screen is back from it,
 * the watched mark that shows at once and goes back with a toast (HandBehave), and a sign in the
 * server ended.
 */
class DetailCalls(
    private val scope: CoroutineScope,
    private val details: DetailsRepository,
    private val accounts: AccountRepository,
    private val navigate: (Screen) -> Unit,
    private val replace: (List<Screen>) -> Unit,
) {
    private var playing = false

    fun play(itemId: String, start: Duration, opening: PlayerOpening) {
        playing = true
        navigate(Screen.Player(itemId, start, opening))
    }

    /** True the first time it is asked after [play]: the screen is back from the player. */
    fun backFromPlayer(): Boolean = playing.also { playing = false }

    /** Opens the password form when the server ended the sign in; true then. */
    fun signInEnded(error: DataError): Boolean = signInAgainIfEnded(error, accounts, replace)

    /**
     * [mark]s the item at once. If the server refuses, [mark]s it back, on what the screen holds then,
     * with the [position] it had, and gives the toast to [failed].
     */
    fun setWatched(itemId: String, watched: Boolean, position: Duration, mark: (watched: Boolean, position: Duration) -> Unit, failed: (WatchToast) -> Unit) {
        mark(watched, Duration.ZERO)
        scope.launch {
            val result = details.setWatched(itemId, watched)
            if (result is Outcome.Failure && !signInEnded(result.error)) {
                mark(!watched, position)
                failed(if (watched) WatchToast.CantMarkWatched else WatchToast.CantMarkUnwatched)
            }
        }
    }
}
