package dev.naison.crossfin.ui

import dev.naison.crossfin.core.Server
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

    /** A library, opened from its tab. */
    data class Library(val libraryId: String) : Screen

    data object Search : Screen

    data object Settings : Screen

    /** Show detail. */
    data class Show(val showId: String) : Screen

    /** Film detail. */
    data class Film(val filmId: String) : Screen

    /** Cast detail. */
    data class Person(val personId: String) : Screen

    /** Plays a film or an episode from [start]. */
    data class Player(val itemId: String, val start: Duration) : Screen
}
