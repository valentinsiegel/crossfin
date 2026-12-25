package dev.naison.crossfin.ui.detail

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.Credit
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.design.Arrival
import dev.naison.crossfin.ui.design.EventToast
import dev.naison.crossfin.ui.design.FocusRow
import dev.naison.crossfin.ui.design.PersonCard
import dev.naison.crossfin.ui.design.Picture
import dev.naison.crossfin.ui.design.TitledRow
import dev.naison.crossfin.ui.design.ToastData
import dev.naison.crossfin.ui.design.url
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.player.PlayerOpening
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.toast_cant_mark_unwatched
import dev.naison.crossfin.ui.resources.toast_cant_mark_watched
import dev.naison.crossfin.ui.resources.toast_server_no_answer
import dev.naison.crossfin.ui.signInAgainIfEnded
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** A cast or guest card of the show and film details. */
data class PersonEntry(
    val personId: String,
    val name: String,
    val role: String?,
    val image: String?,
)

fun Credit.toEntry(images: ImageUrls) =
    PersonEntry(personId, name, character, images.url(image, Picture.Person))

/** The focus key of the row [key] of [peopleRow]. */
fun rowKey(key: Any) = "row:$key"

/**
 * A cast or guest row of the show and film details. It answers to the focus requester [rowKey]
 * ([key]) of [focus]; card i has the focus key "[key]:i:<person id>". [small]: as on [TitledRow].
 */
fun peopleRow(
    key: String,
    title: String,
    people: List<PersonEntry>,
    small: Boolean,
    arrival: Arrival,
    focus: FocusMemory,
    open: (PersonEntry) -> Unit,
) =
    FocusRow(key) { moves ->
        // A person can appear twice (two roles): the position makes the key.
        TitledRow(
            title,
            people.withIndex().toList(),
            { it.index },
            Modifier.focusRequester(focus.requester(rowKey(key))),
            small = small,
            arrival = arrival,
        ) { (i, person) ->
            PersonCard(
                person.name,
                person.role,
                person.image,
                { open(person) },
                moves.focusMemory(focus, "$key:$i:${person.personId}"),
            )
        }
    }

/** The failure toasts of the watched mark (board ToastErrors). */
enum class WatchToast {
    CantMarkWatched,
    CantMarkUnwatched,
}

/** Shows [toast] at the bottom centre for 3 seconds, then tells [onShown]. */
@Composable
fun BoxScope.WatchToastHost(toast: WatchToast?, onShown: () -> Unit) {
    val data = toast?.let { watchToastData(it) }
    EventToast(toast, { data }, onShown)
}

@Composable
fun watchToastData(toast: WatchToast) =
    ToastData(
        stringResource(
            when (toast) {
                WatchToast.CantMarkWatched -> Res.string.toast_cant_mark_watched
                WatchToast.CantMarkUnwatched -> Res.string.toast_cant_mark_unwatched
            },
        ),
        stringResource(Res.string.toast_server_no_answer),
    )

/**
 * What the show and film details, and Home's "Continue watching" for the watched mark, do alike:
 * open the player and know when the screen is back from it, the watched mark that shows at once and
 * goes back with a toast (HandBehave), and a sign in the server ended.
 */
class DetailCalls(
    private val scope: CoroutineScope,
    private val details: DetailsRepository,
    private val accounts: AccountRepository,
    private val watchChanges: WatchChanges,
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
     * [ask] again after a failure, [REFRESH_TRIES] times in all, [REFRESH_WAIT] apart; each failure
     * is logged. The last answer; a failure has already opened the password form if the sign in
     * ended.
     */
    suspend fun <T> refresh(what: String, ask: suspend () -> Outcome<T>): Outcome<T> {
        var tries = 0
        while (true) {
            val result = ask()
            if (result !is Outcome.Failure || signInEnded(result.error)) return result
            logWarning("$what not refreshed: ${result.error}")
            if (++tries == REFRESH_TRIES) return result
            delay(REFRESH_WAIT)
        }
    }

    /**
     * [mark]s the item at once, at position zero (the server clears the position either way). If
     * the server refuses, [mark]s it back, on what the screen holds then, with the [played] mark
     * and the [position] it had, and gives the toast to [failed]. [sent]: the server has the mark.
     */
    fun setWatched(
        itemId: String,
        watched: Boolean,
        played: Boolean,
        position: Duration,
        mark: (watched: Boolean, position: Duration) -> Unit,
        failed: (WatchToast) -> Unit,
        sent: () -> Unit = {},
    ) {
        mark(watched, Duration.ZERO)
        watchChanges.add()
        marking++
        scope.launch {
            val result =
                try {
                    details.setWatched(itemId, watched)
                } finally {
                    marking--
                }
            if (result is Outcome.Success) sent()
            if (result is Outcome.Failure && !signInEnded(result.error)) {
                mark(played, position)
                failed(if (watched) WatchToast.CantMarkWatched else WatchToast.CantMarkUnwatched)
            }
        }
    }

    private companion object {
        const val REFRESH_TRIES = 3
        val REFRESH_WAIT = 2.seconds
    }
}

/** A warning in the system log. */
internal expect fun logWarning(message: String)
