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
        assertEquals(TrickplayPicture("sheet0", 0, 0), trickplay.picture(0))
        assertEquals(TrickplayPicture("sheet0", 640, 0), trickplay.picture(2))
        assertEquals(TrickplayPicture("sheet0", 0, 180), trickplay.picture(3))
        assertEquals(TrickplayPicture("sheet0", 640, 180), trickplay.picture(5))
        assertEquals(TrickplayPicture("sheet1", 0, 0), trickplay.picture(6))
        assertEquals(TrickplayPicture("sheet1", 320, 0), trickplay.picture(7))
    }

    @Test
    fun nothingOutsideThePictures() {
        assertFailsWith<IllegalArgumentException> { trickplay.picture(-1) }
        assertFailsWith<IllegalArgumentException> { trickplay.picture(8) }
    }
}
