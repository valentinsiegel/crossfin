package dev.naison.crossfin.ui.library

import dev.naison.crossfin.core.LetterStart
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryFilters
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.core.LibrarySort
import dev.naison.crossfin.core.LibraryView
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.design.IMAGE
import dev.naison.crossfin.ui.design.ImageKind

/** The boards' example data: libraries, the Films and Séries grids. */
object LibraryBoards {
    val LIBRARIES =
        listOf(
            Library("films", "Films", LibraryKind.Films),
            Library("series", "Séries", LibraryKind.Shows),
            Library("anime", "Animés", LibraryKind.Shows),
            Library("crime", "True crime", LibraryKind.Mixed),
        )

    private fun film(title: String, watched: Boolean = false) =
        ItemCard(
            title,
            title,
            IMAGE,
            ImageKind.Film,
            watched,
            open = Screen.Film(title, knownAt = 0),
        )

    private fun show(title: String, left: Int) =
        ItemCard(
            title,
            title,
            IMAGE,
            ImageKind.Show,
            watched = left == 0,
            remaining = left.takeIf { it > 0 },
            open = Screen.Show(title),
        )

    /**
     * Boards LibraryFilms and LiScrolled, in the server's order; "À …" sorts under A, after the
     * digits.
     */
    private val FILMS =
        listOf(
            film("3 Billboards : Les Panneaux de la vengeance", true),
            film("5 septembre"),
            film("6 Days to Air : Le Making-of de South Park"),
            film("12 Years a Slave"),
            film("28 Ans plus tard"),
            film("28 Ans plus tard : Le Temple des morts"),
            film("28 Jours plus tard", true),
            film("28 Semaines plus tard"),
            film("90's"),
            film("300"),
            film("300 : La Naissance d’un Empire"),
            film("1917"),
            film("2001 : L'Odyssée de l'espace"),
            film("À couteaux tirés", true),
            film("À la poursuite d'Octobre Rouge"),
            film("À l'ouest rien de nouveau"),
            film("Abyss"),
            film("Ad Astra", true),
            film("Aftersun", true),
            film("Akira"),
            film("Alien³"),
            film("Alien : Covenant", true),
            film("Alien, la résurrection"),
            film("Alien, le huitième passager"),
            film("Alien : Romulus"),
            film("Aliens, le retour"),
            film("Alita : Battle Angel"),
            film("Amadeus"),
            film("Ambulance"),
            film("American Beauty"),
            film("American History X"),
            film("American Nightmare", true),
            film("American Psycho", true),
            film("American Sniper"),
            film("Anatomie d'une chute"),
            film("Anna Karénine"),
            film("Annihilation", true),
            film("Anora"),
            film("Apocalypse Now"),
            film("Apocalypto"),
        )

    /**
     * Letter starts in the board order (#, A to Z): a letter whose start is the next one's has no
     * title.
     */
    fun letters(starts: List<Int>, total: Int) =
        Letters(
            LETTERS.mapIndexed { i, letter ->
                LetterStart(letter, starts[i], starts[i] != (starts.getOrNull(i + 1) ?: total))
            },
        )

    /** 300 titles: the 40 of the boards, then B to Z, not loaded yet; every letter has titles. */
    val FILMS_POSTERS = FILMS + List(260) { null }
    val FILMS_LETTERS = letters(listOf(0, 13) + (0 until 25).map { 40 + it * 10 }, 300)

    /** Board Library: no title under #, J, Q, U, V and Z. */
    val SHOWS_STATE = run {
        val shows =
            listOf(
                show("Adolescence", 0),
                show("Alien: Earth", 4),
                show("American Horror Story", 39),
                show("American Manhunt: Osama Bin Laden", 3),
                show("The Americans", 13),
                show("Andor", 0),
                show("Archive 81", 0),
                show("Atlanta", 0),
                show("The Audacity", 0),
                show("Baby Reindeer", 7),
                show("Band of Brothers", 0),
                show("Baron Noir", 21),
                show("Bates Motel", 5),
                show("Battlestar Galactica", 1),
                show("The Bear", 11),
                show("The Beauty", 0),
                show("BEEF", 1),
                show("Behind Her Eyes", 0),
                show("Better Call Saul", 0),
                show("The Billionaire, the Butler, and the Boyfriend", 3),
                show("Black Mirror", 1),
                show("Black Sails", 0),
                show("Blade Runner 2099", 7),
                show("The Boys", 6),
            )
        // # A B C D E F G H I J K L M N O P Q R S T U V W X Y Z
        val starts =
            listOf(
                0,
                0,
                9,
                30,
                35,
                40,
                45,
                50,
                55,
                60,
                65,
                65,
                70,
                75,
                80,
                85,
                90,
                95,
                95,
                100,
                105,
                110,
                110,
                110,
                115,
                120,
                125,
            )
        LibraryUiState(
            "series",
            LIBRARIES,
            shows + List(125 - shows.size) { null },
            letters(starts, 125),
        )
    }

    /** Films opening: the tabs only (board ShLoad1). */
    val FILMS_OPENING = LibraryUiState("films", LIBRARIES)
    val FILMS_STATE = FILMS_OPENING.copy(posters = FILMS_POSTERS, letters = FILMS_LETTERS)

    val GENRES =
        listOf(
            "Action",
            "Adventure",
            "Animation",
            "Comedy",
            "Crime",
            "Documentary",
            "Drama",
            "Family",
            "Fantasy",
            "History",
            "Horror",
            "Music",
        )

    /** Boards LiSortBtn and LiSortWin: by date added, what is not watched; no rail. */
    val SORTED_STATE =
        FILMS_OPENING.copy(
            posters = FILMS.filterNot { it.watched },
            view = LibraryView(LibrarySort.RecentlyAdded, watched = false),
            filters = LibraryFilters(GENRES, listOf(2020, 2010, 2000, 1990, 1980)),
        )
}
