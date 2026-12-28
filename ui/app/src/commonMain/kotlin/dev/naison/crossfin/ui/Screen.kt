package dev.naison.crossfin.ui

import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.Library as LibraryTab
import dev.naison.crossfin.core.Server
import dev.naison.crossfin.ui.licences.LicensedProject
import dev.naison.crossfin.ui.player.PlayerOpening
import kotlin.time.Duration

/** Destinations of the app's back stack. */
sealed interface Screen {
    /** Start screen while the last account is restored (board StartScreen). */
    data object Start : Screen

    /** First sign in screen: servers on the network (boards SignServer, SignServerNone). */
    data object Servers : Screen

    /** Typed server address (boards SignAddr…). */
    data object Address : Screen

    /** "Who's watching?" (boards SignUsers, SignUsersNone). */
    data class Users(val server: Server) : Screen

    /**
     * Password form of [userName] (boards SignPass…), or with a null [userName] the username and
     * password form of "Another account" (boards SignCredEmpty, SignCred). [expired]: board
     * SignExpired.
     */
    data class Password(val server: Server, val userName: String?, val expired: Boolean = false) :
        Screen

    /** Boards SignQuick… */
    data class QuickConnect(val server: Server) : Screen

    /**
     * Boards Main, HomeRows, Ho… of [account]: another account is another screen, which loads
     * again.
     */
    data class Home(val account: Account) : Screen

    /** A library, opened from its tab. [libraries]: the tabs, known by the screen that opens it. */
    data class Library(val libraryId: String, val libraries: List<LibraryTab>) : Screen

    /** [libraries]: the ones the island of a phone lists, known by the screen that opens it. */
    data class Search(val libraries: List<LibraryTab>) : Screen

    data object Settings : Screen

    /** "Open-source licences" of Settings › About (board SetLic). */
    data object Licences : Screen

    /** The licence of [project] (board SetLicText). */
    data class Licence(val project: LicensedProject) : Screen

    /**
     * Show detail, on the episode [episodeId] of season [seasonId] (else of season number
     * [seasonNumber]) when given (after playback, board HandPlayer; an episode card, HandNew14),
     * else on the show's start episode (board NavBack). [known]: the show as the card that opens it
     * knows it, shown while it loads (HandNew13). [logoKnown] false: the opener does not know
     * whether the show has a logo (a season or an episode card), so the title keeps its placeholder
     * until the show is there.
     */
    data class Show(
        val showId: String,
        val episodeId: String? = null,
        val seasonId: String? = null,
        val seasonNumber: Int? = null,
        val known: Item? = null,
        val logoKnown: Boolean = true,
    ) : Screen

    /**
     * Film detail. [known] and [overview]: what the card or slide that opens it knows, shown while
     * it loads (HandNew13). [knownAt]: [WatchChanges.count] when the opener got [known]; if it
     * moved since, its watch state may be old and the buttons wait for the film.
     */
    data class Film(
        val filmId: String,
        val known: Item? = null,
        val overview: String? = null,
        val knownAt: Int,
    ) : Screen

    /**
     * Cast detail. [name] and [image] (picture URL): what the card that opens it knows, shown while
     * it loads (HandNew13).
     */
    data class Person(val personId: String, val name: String? = null, val image: String? = null) :
        Screen

    /**
     * Plays a film or an episode from [start]. [opening]: what the opener knows, shown while it
     * loads.
     */
    data class Player(val itemId: String, val start: Duration, val opening: PlayerOpening) : Screen
}
