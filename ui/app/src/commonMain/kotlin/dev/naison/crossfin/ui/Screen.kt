package dev.naison.crossfin.ui

import dev.naison.crossfin.core.Server
import dev.naison.crossfin.core.Library as LibraryTab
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
     * password form of "Another account" (boards SignCredEmpty, SignCred). [expired]: board SignExpired.
     */
    data class Password(val server: Server, val userName: String?, val expired: Boolean = false) : Screen

    /** Boards SignQuick… */
    data class QuickConnect(val server: Server) : Screen

    /** Boards Main, HomeRows, Ho… */
    data object Home : Screen

    /** A library, opened from its tab. [libraries]: the tabs, known by the screen that opens it. */
    data class Library(val libraryId: String, val libraries: List<LibraryTab>) : Screen

    data object Search : Screen

    data object Settings : Screen

    /**
     * Show detail, on the episode [episodeId] of season [seasonId] when given (after playback, board
     * HandPlayer), else on the show's start episode (board NavBack).
     */
    data class Show(val showId: String, val episodeId: String? = null, val seasonId: String? = null) : Screen

    /** Film detail. */
    data class Film(val filmId: String) : Screen

    /** Cast detail. */
    data class Person(val personId: String) : Screen

    /** Plays a film or an episode from [start]. [opening]: what the opener knows, shown while it loads. */
    data class Player(val itemId: String, val start: Duration, val opening: PlayerOpening) : Screen
}
