package dev.naison.crossfin.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** What opening a screen does to the screens under it, on a phone and elsewhere. */
class BackStackTest {
    private val library = Screen.Library("films", emptyList())
    private val search = Screen.Search(emptyList())

    @Test
    fun onAPhoneTheIslandKeepsOneScreenOverHome() {
        val stack = BackStack().apply { phone = true }
        stack.open(library)
        stack.open(search)
        assertEquals(listOf(Screen.Start, search), stack.screens.toList())
        stack.open(library)
        assertEquals(listOf(Screen.Start, library), stack.screens.toList())
        stack.open(Screen.Settings)
        assertEquals(listOf(Screen.Start, library, Screen.Settings), stack.screens.toList())
    }

    @Test
    fun elsewhereSearchOpensOverTheLibrary() {
        val stack = BackStack()
        stack.open(library)
        stack.open(search)
        assertEquals(listOf(Screen.Start, library, search), stack.screens.toList())
    }
}
