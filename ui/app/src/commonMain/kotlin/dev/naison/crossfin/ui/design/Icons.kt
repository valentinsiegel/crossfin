package dev.naison.crossfin.ui.design

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Icons drawn on the boards (inline SVG, 24×24 view box). The stroke width is the board's. */
object Icons {
    val Back = stroke(2.2f, "M15 5l-7 7 7 7")
    val Search = stroke(2f, circle(11f, 11f, 7f), "M20 20l-4-4")

    /** "Sort and filter" of a library (board LiSortBtn). */
    val Filter = stroke(2.2f, "M4 7h16M7 12h10M10 17h4")

    /** Search, "No results" (board SearchNoneMsg). */
    val NoResults =
        stroke(1.6f, circle(11f, 11f, 7f), "M20 20l-4-4", "M8.8 8.8l4.4 4.4M13.2 8.8l-4.4 4.4")
    val Settings =
        stroke(
            2f,
            circle(12f, 12f, 3f),
            "M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z",
        )

    /** Filled triangle: Play, Resume. */
    val Play = fill("M7 4l13 8-13 8z")
    val StartOver = stroke(2.2f, "M2 4v6h6", "M4.5 15a8.5 8.5 0 1 0 2-8.8L2 10")

    /** Check mark of "Mark as watched" buttons. */
    val CheckButton = stroke(2.4f, CHECK)

    /** Check mark of the selected line of a menu. */
    val Check = stroke(2f, CHECK)

    /** Check mark of the "Watched" badge on cards. */
    val CheckBadge = stroke(3f, CHECK)

    // Player controls (board PlControls).
    val Pause = fill(rect(6f, 5f, 4f, 14f, 1f), rect(14f, 5f, 4f, 14f, 1f))
    val PlayerPlay = fill("M7 4.5v15l12-7.5z")
    val PreviousEpisode = stroke(2f, "M19 20L9 12l10-8v16z", "M5 19V5")
    val NextEpisode = stroke(2f, "M5 4l10 8-10 8V4z", "M19 5v14")
    val Audio =
        stroke(2f, "M11 5L6 9H2v6h4l5 4V5z", "M15.5 8.5a5 5 0 0 1 0 7", "M19 5a10 10 0 0 1 0 14")
    val Subtitles = stroke(2f, rect(2f, 5f, 20f, 14f, 2f), "M6 12h4M13 12h5M6 15.5h7M16 15.5h2")

    /** Arrow at the end of a menu line that opens a list. */
    val ChevronRight = stroke(2f, "M9 5l7 7-7 7")

    /** Cross that empties the Search field of a tablet (board TbLSearch). */
    val Clear = stroke(2f, "M6 6l12 12M18 6L6 18")

    val ToastFailure = stroke(1.8f, circle(12f, 12f, 10f), "M12 8v4", "M12 16h.01")

    /** A request failed, in place of results (board SeErr). */
    val Failure = stroke(1.6f, circle(12f, 12f, 10f), "M12 8v4", "M12 16h.01")
    val ToastConfirmation = stroke(1.8f, circle(12f, 12f, 10f), "M7.5 12.5l3 3 6-6.5")

    /** Toast "Version … is available" (board HoUpdateReady). */
    val ToastUpdate = stroke(1.8f, circle(12f, 12f, 10f), "M12 7v9.5M8 12.5l4 4 4-4")

    /** Icon of a form error line. */
    val FormError = stroke(2f, circle(12f, 12f, 9f), "M12 7.5v5.5M12 16.5h.01")

    /** Icon of a grey information line under a form ("The server signed you out."). */
    val FormInfo = stroke(2f, circle(12f, 12f, 9f), "M12 11v6M12 7.5v.5")

    /** Settings category About (board SetAbout): the same drawing. */
    val About = FormInfo

    /** Icon of a form status line ("Connecting to …", "Signing in…"). */
    val FormWaiting = stroke(2.4f, "M12 3a9 9 0 1 0 9 9")

    /** Full-screen "Can't reach the server". */
    val ServerUnreachable =
        stroke(
            1.6f,
            "M22.61 16.95A5 5 0 0 0 18 10h-1.26a8 8 0 0 0-7.05-6M5 5a8 8 0 0 0 4 15h9a5 5 0 0 0 1.7-.3",
            "M1 1l22 22",
        )

    /** Library with no title (board LiEmpty). */
    val EmptyLibrary =
        stroke(
            1.6f,
            "M22 12h-6l-2 3h-4l-2-3H2",
            "M5.45 5.11L2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z",
        )

    val Lock = stroke(2f, rect(5f, 11f, 14f, 10f, 2f), "M8 11V7a4 4 0 0 1 8 0v4")
    val Server = stroke(2f, SERVER_TOP, SERVER_BOTTOM, SERVER_DOTS)
    val ServerLarge = stroke(1.8f, SERVER_TOP, SERVER_BOTTOM, SERVER_DOTS)

    /**
     * Settings categories Playback and Home screen (SetNav); Subtitles and Audio use [Subtitles]
     * and [Audio].
     */
    val Playback = stroke(2f, circle(12f, 12f, 9f), "M10 8.5l5.5 3.5-5.5 3.5z")
    val Home = stroke(2f, "M3 10.5L12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z")

    /** The island of a phone: Home, the sail of the app's icon, and Libraries (PhNavA). */
    val Sail =
        stroke(2f, "M4.2 17.6C8.2 13.6 10.9 7.6 16.4 3.6C15.8 9 17 13.6 20 17.6Z", "M3 21h18")
    val Libraries = stroke(2f, rect(9f, 3.5f, 11.5f, 17f, 2.5f), "M5.5 7v10.5a3 3 0 0 0 1 2.2")

    /** Move a row up or down in "Rows and their order" (SetRows1). */
    val ArrowUp = stroke(2f, "M6 15l6-6 6 6")
    val ArrowDown = stroke(2f, "M6 9l6 6 6-6")

    /** Settings category Display. */
    val Display = stroke(2f, rect(2f, 4f, 20f, 13f, 2f), "M8 21h8M12 17v4")

    /** Settings category Advanced (SetAdv). */
    val Advanced =
        stroke(
            2f,
            "M4 6h10M18 6h2M4 12h3M11 12h9M4 18h9M17 18h3",
            circle(16f, 6f, 2f),
            circle(9f, 12f, 2f),
            circle(15f, 18f, 2f),
        )
    val User = stroke(2f, circle(12f, 8f, 4f), "M4 21a8 8 0 0 1 16 0")
    val UserLarge = stroke(1.8f, circle(12f, 8f, 4f), "M4 21a8 8 0 0 1 16 0")

    // Round tiles of the sign in screens (boards SignServer, SignServerNone, SignUsers,
    // SignUsersNone).
    val ServerTile = stroke(1.6f, SERVER_TOP, SERVER_BOTTOM, SERVER_DOTS)
    val Plus = stroke(1.6f, "M12 5v14M5 12h14")
    val SearchAgain = stroke(1.6f, "M20 11a8 8 0 1 0-2.3 6.2", "M20 5v6h-6")

    /** Password toggle: shown. */
    val Eye = stroke(2f, "M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z", circle(12f, 12f, 3f))

    /** Password toggle: hidden. */
    val EyeOff =
        stroke(
            2f,
            "M3 3l18 18M10.6 6.2A9.6 9.6 0 0 1 12 6c5 0 8.5 4 9.5 6a13 13 0 0 1-2.6 3.3M6.3 7.7A13 13 0 0 0 2.5 12c1 2 4.5 6 9.5 6 1.3 0 2.5-.3 3.6-.7",
            circle(12f, 12f, 2.5f),
        )

    // "No picture" placeholders (board ShImgKinds).
    val NoImageFilm =
        stroke(
            1.5f,
            rect(3f, 3f, 18f, 18f, 2f),
            "M7 3v18M17 3v18M3 7.5h4M3 12h18M3 16.5h4M17 7.5h4M17 16.5h4",
        )
    val NoImageShow = stroke(1.5f, rect(2f, 7f, 20f, 14f, 2f), "M17 2l-5 5-5-5")
    val NoImageEpisode = stroke(1.5f, circle(12f, 12f, 9f), "M10 8.5l5.5 3.5-5.5 3.5z")
    val NoImagePerson = stroke(1.5f, circle(12f, 8f, 4f), "M4 21v-1a8 8 0 0 1 16 0v1")
}

/** Draws [icon] at [size] in [color]. */
@Composable
fun Icon(icon: ImageVector, size: Dp, color: Color, modifier: Modifier = Modifier) {
    Image(
        rememberVectorPainter(icon),
        null,
        modifier.size(size),
        colorFilter = ColorFilter.tint(color),
    )
}

private const val CHECK = "M5 12.5l4.5 4.5L19 7.5"
private val SERVER_TOP = rect(3f, 4f, 18f, 7f, 2f)
private val SERVER_BOTTOM = rect(3f, 13f, 18f, 7f, 2f)
private const val SERVER_DOTS = "M7 7.5h.01M7 16.5h.01"

private fun circle(cx: Float, cy: Float, r: Float) =
    "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

private fun rect(x: Float, y: Float, w: Float, h: Float, rx: Float) =
    "M${x + rx} ${y}h${w - 2 * rx}a$rx $rx 0 0 1 $rx ${rx}v${h - 2 * rx}a$rx $rx 0 0 1 ${-rx} ${rx}" +
        "h${-(w - 2 * rx)}a$rx $rx 0 0 1 ${-rx} ${-rx}v${-(h - 2 * rx)}a$rx $rx 0 0 1 $rx ${-rx}z"

private fun builder() =
    ImageVector.Builder(
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )

private fun stroke(width: Float, vararg paths: String): ImageVector =
    builder()
        .apply {
            paths.forEach {
                addPath(
                    addPathNodes(it),
                    stroke = SolidColor(Color.White),
                    strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }
        .build()

private fun fill(vararg paths: String): ImageVector =
    builder()
        .apply {
            paths.forEach { addPath(addPathNodes(it), fill = SolidColor(Color.White)) }
        }
        .build()
