package dev.naison.crossfin.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.seconds

class TrickplayTest {
    // 3 × 2 pictures per sheet, 8 pictures: two sheets, the second one partly filled.
    private val trickplay =
        Trickplay(
            width = 320,
            height = 180,
            columns = 3,
            rows = 2,
            count = 8,
            interval = 10.seconds,
            sheetUrls = listOf("sheet0", "sheet1"),
            authorization = Secret("a"),
        )

    @Test
    fun picturesGoRowByRowThenToTheNextSheet() {
        assertEquals(TrickplayImage("sheet0", 0, 0), trickplay.image(0))
        assertEquals(TrickplayImage("sheet0", 640, 0), trickplay.image(2))
        assertEquals(TrickplayImage("sheet0", 0, 180), trickplay.image(3))
        assertEquals(TrickplayImage("sheet0", 640, 180), trickplay.image(5))
        assertEquals(TrickplayImage("sheet1", 0, 0), trickplay.image(6))
        assertEquals(TrickplayImage("sheet1", 320, 0), trickplay.image(7))
    }

    @Test
    fun nothingOutsideThePictures() {
        assertFailsWith<IllegalArgumentException> { trickplay.image(-1) }
        assertFailsWith<IllegalArgumentException> { trickplay.image(8) }
    }
}
