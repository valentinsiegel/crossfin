package dev.naison.crossfin.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class FocusMemoryTest {
    /** Compose skips an element whose modifier is equal to the one it had. */
    @Test
    fun theModifierOfAKeyIsEqualAtEachCall() {
        val memory = FocusMemory(mutableStateOf(""))
        assertEquals(Modifier.focusMemory(memory, "a"), Modifier.focusMemory(memory, "a"))
        assertNotEquals(Modifier.focusMemory(memory, "a"), Modifier.focusMemory(memory, "b"))
    }
}
