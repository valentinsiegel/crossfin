package dev.naison.crossfin.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UpdatesTest {
    @Test
    fun versionCodeIsTheTagsLastNumber() {
        assertEquals(57, releaseVersionCode("v0.2.57"))
        assertEquals(103, releaseVersionCode("v1.0.103"))
        assertEquals(9, releaseVersionCode("9"))
        assertNull(releaseVersionCode("latest"))
    }

    @Test
    fun releaseHasItsApkAndOneNotePerLine() {
        val json =
            """
            {"tag_name":"v0.2.57","name":"0.2.57","body":"- The player shows the clock\r\n- Faster start\n\nnot a change",
             "assets":[{"name":"notes.txt","browser_download_url":"https://x/notes.txt","size":3},
                       {"name":"crossfin-debug.apk","browser_download_url":"https://x/crossfin-debug.apk","size":2},
                       {"name":"crossfin-0.2.57.apk","browser_download_url":"https://x/crossfin-0.2.57.apk","size":1}]}
            """
                .trimIndent()
        assertEquals(
            AppRelease(
                57,
                "0.2.57",
                listOf("The player shows the clock", "Faster start"),
                "https://x/crossfin-0.2.57.apk",
                1,
            ),
            parseRelease(json),
        )
    }

    @Test
    fun releaseWithoutApkOrTagNumberCannotBeUsed() {
        assertNull(parseRelease("""{"tag_name":"v0.2.57","assets":[]}"""))
        assertNull(
            parseRelease(
                """{"tag_name":"v0.2.57","assets":[{"name":"crossfin-0.2.56.apk","browser_download_url":"u","size":1}]}""",
            ),
        )
        assertNull(
            parseRelease(
                """{"tag_name":"latest","assets":[{"name":"crossfin-latest.apk","browser_download_url":"u","size":1}]}""",
            ),
        )
        assertNull(parseRelease("""{"message":"Not Found"}"""))
        assertNull(parseRelease("not json"))
    }
}
