package dev.naison.crossfin.ui.detail

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.Credit
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.design.Picture
import dev.naison.crossfin.ui.design.EventToast
import dev.naison.crossfin.ui.design.ToastData
import dev.naison.crossfin.ui.design.url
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

fun Credit.toEntry(images: ImageUrls) = PersonEntry(personId, name, character, images.url(image, Picture.Person))

/** The failure toasts of the watched mark (board ToastErrors). */
enum class WatchToast { CantMarkWatched, CantMarkUnwatched }

/** Shows [toast] at the bottom centre for 3 seconds, then tells [onShown]. */
@Composable
fun BoxScope.WatchToastHost(toast: WatchToast?, onShown: () -> Unit) {
    val watched = stringResource(Res.string.toast_cant_mark_watched)
    val unwatched = stringResource(Res.string.toast_cant_mark_unwatched)
    val text = stringResource(Res.string.toast_server_no_answer)
    EventToast(toast, { ToastData(if (it == WatchToast.CantMarkWatched) watched else unwatched, text) }, onShown)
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

    /** Watched marks being sent: an answer the server gives meanwhile may not have them yet. */
    var marking = 0
        private set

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
        WatchChanges.add()
        marking++
        scope.launch {
            val result = try {
                details.setWatched(itemId, watched)
            } finally {
                marking--
            }
            if (result is Outcome.Failure && !signInEnded(result.error)) {
                mark(!watched, position)
                failed(if (watched) WatchToast.CantMarkWatched else WatchToast.CantMarkUnwatched)
            }
        }
    }
}
