package dev.naison.crossfin.ui.library

import android.os.Looper
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.test.core.app.ActivityScenario
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.design.ImageKind
import dev.naison.crossfin.ui.design.PICTURE
import org.robolectric.Shadows.shadowOf
import java.time.Duration

/** The boards' example data: libraries, the Films and Séries grids. */
object LibraryBoards {
    val LIBRARIES = listOf(
        Library("films", "Films", LibraryKind.Movies),
        Library("series", "Séries", LibraryKind.Shows),
        Library("anime", "Animés", LibraryKind.Shows),
        Library("crime", "True crime", LibraryKind.Mixed),
    )

    private fun film(title: String, watched: Boolean = false) =
        Poster(title, title, PICTURE, ImageKind.Film, watched, null, Screen.Film(title))

    private fun show(title: String, left: Int) =
        Poster(title, title, PICTURE, ImageKind.Show, watched = left == 0, remaining = left.takeIf { it > 0 }, open = Screen.Show(title))

    /** Boards LibraryFilms and LiScrolled, in the server's order; "À …" sorts under A, after the digits. */
    private val FILMS = listOf(
        film("3 Billboards : Les Panneaux de la vengeance", true), film("5 septembre"),
        film("6 Days to Air : Le Making-of de South Park"), film("12 Years a Slave"), film("28 Ans plus tard"),
        film("28 Ans plus tard : Le Temple des morts"), film("28 Jours plus tard", true), film("28 Semaines plus tard"),
        film("90's"), film("300"), film("300 : La Naissance d’un Empire"), film("1917"), film("2001 : L'Odyssée de l'espace"),
        film("À couteaux tirés", true), film("À la poursuite d'Octobre Rouge"), film("À l'ouest rien de nouveau"),
        film("Abyss"), film("Ad Astra", true), film("Aftersun", true), film("Akira"), film("Alien³"), film("Alien : Covenant", true),
        film("Alien, la résurrection"), film("Alien, le huitième passager"), film("Alien : Romulus"), film("Aliens, le retour"),
        film("Alita : Battle Angel"), film("Amadeus"), film("Ambulance"), film("American Beauty"), film("American History X"),
        film("American Nightmare", true), film("American Psycho", true), film("American Sniper"), film("Anatomie d'une chute"),
        film("Anna Karénine"), film("Annihilation", true), film("Anora"), film("Apocalypse Now"), film("Apocalypto"),
    )

    /** 300 titles: the 40 of the boards, then B to Z, not loaded yet; every letter has titles. */
    val FILMS_GRID = LibraryGrid(
        FILMS + List(260) { null },
        Letters(listOf(0, 13) + (0 until 25).map { 40 + it * 10 }, 300),
    )

    /** Board Library: no title under #, J, Q, U, V and Z. */
    val SHOWS_GRID = run {
        val shows = listOf(
            show("Adolescence", 0), show("Alien: Earth", 4), show("American Horror Story", 39),
            show("American Manhunt: Osama Bin Laden", 3), show("The Americans", 13), show("Andor", 0), show("Archive 81", 0),
            show("Atlanta", 0), show("The Audacity", 0), show("Baby Reindeer", 7), show("Band of Brothers", 0), show("Baron Noir", 21),
            show("Bates Motel", 5), show("Battlestar Galactica", 1), show("The Bear", 11), show("The Beauty", 0), show("BEEF", 1),
            show("Behind Her Eyes", 0), show("Better Call Saul", 0), show("The Billionaire, the Butler, and the Boyfriend", 3),
            show("Black Mirror", 1), show("Black Sails", 0), show("Blade Runner 2099", 7), show("The Boys", 6),
        )
        // # A B C D E F G H I J K L M N O P Q R S T U V W X Y Z
        val starts = listOf(0, 0, 9, 30, 35, 40, 45, 50, 55, 60, 65, 65, 70, 75, 80, 85, 90, 95, 95, 100, 105, 110, 110, 110, 115, 120, 125)
        LibraryGrid(shows + List(125 - shows.size) { null }, Letters(starts, 125))
    }

    val FILMS_STATE = LibraryUiState("films", LIBRARIES, FILMS_GRID)
}

/** Sends key presses to the activity, as the remote does. */
class Remote(private val scenario: ActivityScenario<ComponentActivity>) {
    fun press(code: Int, times: Int = 1) = repeat(times) {
        send(KeyEvent(KeyEvent.ACTION_DOWN, code))
        send(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun send(event: KeyEvent) {
        scenario.onActivity { it.window.decorView.dispatchKeyEvent(event) }
        idle()
    }
}

fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

/** A focus or scroll regression fails the test instead of keeping a Gradle daemon busy. */
const val TEST_TIMEOUT = 60_000L
