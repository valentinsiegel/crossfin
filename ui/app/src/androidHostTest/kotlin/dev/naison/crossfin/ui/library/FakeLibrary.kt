package dev.naison.crossfin.ui.library

import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.LetterStart
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryFilters
import dev.naison.crossfin.core.LibraryRepository
import dev.naison.crossfin.core.LibraryView
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Page
import kotlinx.coroutines.CompletableDeferred

/**
 * [LibraryRepository] over [items], sorted by sort name as the server does: the name, or the one
 * given in [sortNames] by item id. [failing]: start indexes that fail.
 */
class FakeLibrary(var items: List<Item>, private val sortNames: Map<String, String> = emptyMap()) :
    LibraryRepository {
    /** Pages wait for it: replace it with an uncompleted one to hold them. */
    var gate = CompletableDeferred(Unit)

    /** A page whose start index is here waits for its own answer too. */
    val pageGates = mutableMapOf<Int, CompletableDeferred<Unit>>()

    /** The rail waits for it. */
    var lettersGate = CompletableDeferred(Unit)
    var lettersFail = false
    val asked = mutableListOf<Int>()
    val askedLetters = mutableListOf<Char>()
    val failing = mutableSetOf<Int>()
    var unreachable = false

    /** The sort and the filters of each page asked, and of each rail. */
    val askedViews = mutableListOf<LibraryView>()
    val askedRails = mutableListOf<LibraryView>()

    /** The titles that the filters let through; the fake has no order but the one by name. */
    var matching: (LibraryView) -> List<Item> = { items }
    var filters: Outcome<LibraryFilters> = Outcome.Success(LibraryFilters())

    override suspend fun filters(library: Library): Outcome<LibraryFilters> = filters

    override suspend fun items(
        library: Library,
        view: LibraryView,
        startIndex: Int,
        limit: Int,
    ): Outcome<Page<Item>> {
        asked += startIndex
        askedViews += view
        gate.await()
        pageGates[startIndex]?.await()
        if (unreachable || startIndex in failing) return Outcome.Failure(DataError.Unreachable)
        val items = matching(view)
        return Outcome.Success(Page(items.drop(startIndex).take(limit), startIndex, items.size))
    }

    /** As the server: the number of titles whose sort name sorts before the letter. */
    override suspend fun indexOfLetter(
        library: Library,
        view: LibraryView,
        letter: Char,
    ): Outcome<Int> {
        askedLetters += letter
        return if (unreachable) Outcome.Failure(DataError.Unreachable)
        else
            Outcome.Success(
                if (letter == '#') 0 else items.count { it.sortKey < letter.lowercase() },
            )
    }

    override suspend fun letterStarts(
        library: Library,
        view: LibraryView,
    ): Outcome<List<LetterStart>> {
        askedRails += view
        return if (lettersGate.await() == Unit && (unreachable || lettersFail))
            Outcome.Failure(DataError.Unreachable)
        else
            Outcome.Success(
                (listOf('#') + ('A'..'Z')).map { letter ->
                    val names = matching(view).map { it.sortKey }
                    if (letter == '#') LetterStart(letter, 0, names.any { !it.first().isLetter() })
                    else
                        LetterStart(
                            letter,
                            names.count { it < letter.lowercase() },
                            names.any { it.startsWith(letter.lowercase()) },
                        )
                },
            )
    }

    private val Item.sortKey
        get() = (sortNames[id] ?: name).lowercase()
}
