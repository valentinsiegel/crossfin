package dev.naison.crossfin.ui.design

import org.junit.Assert.assertEquals
import org.junit.Test

class ClockTest {
    private fun text(hour: Int, minute: Int, h24: Boolean) =
        clockText(hour * 60 + minute, h24, "%1\$s AM", "%1\$s PM")

    @Test
    fun twelveHour() {
        assertEquals("12:05 AM", text(0, 5, h24 = false))
        assertEquals("9:47 AM", text(9, 47, h24 = false))
        assertEquals("12:05 PM", text(12, 5, h24 = false))
        assertEquals("9:47 PM", text(21, 47, h24 = false))
    }

    @Test
    fun twentyFourHour() {
        assertEquals("00:05", text(0, 5, h24 = true))
        assertEquals("09:05", text(9, 5, h24 = true))
        assertEquals("21:47", text(21, 47, h24 = true))
    }
}
