package dev.naison.crossfin.ui.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.noto_sans
import dev.naison.crossfin.ui.resources.quicksand
import kotlin.math.abs
import org.jetbrains.compose.resources.Font

/**
 * Board pixel: the boards are drawn at 1920×1080 for a 960×540 dp screen, so 1 board px = 0.5 dp.
 */
val Int.bp: Dp
    get() = (this / 2f).dp

/** Board pixel for text: 0.5 sp. */
val Int.bsp: TextUnit
    get() = (this / 2f).sp

object Colors {
    val Background = Color(0xFF000000)
    val Text = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB8B8B8)
    val TextSummary = Color(0xFFE6E6E6)
    val Error = Color(0xFFFF8A80)

    /** Picture box behind an image and the "no picture" placeholder; loading blocks. */
    val ImageBox = Color(0xFF1C1C1C)
    val NoImageIcon = Color(0xFF7A7A7A)
    val Placeholder = Color(0xFF1C1C1C)

    /** Backdrop box without a picture, and the dark left side over its picture. */
    val Backdrop = Color(0xFF141414)
    val BackdropShade = Color(0xD9000000)

    /**
     * Shades behind the texts of the tablet: over the carousel image, over the image of a film, and
     * over the lower part of an image in portrait (boards TbLHome, TbLFilm, TbPFilm).
     */
    val CarouselShadeMiddle = Color(0x80000000)
    val TouchShade = Color(0xCC000000)
    val TouchShadeMiddle = Color(0x59000000)

    /** The menus of the player on a phone, and what is beside them (PhPlayMenu). */
    val PhoneMenu = Color(0xF50C0C0C)
    val PhoneMenuShade = Color(0x80000000)
    /** Shades under the status bar over an image of a phone: Home, details (PhNavA, PhShow1). */
    val PhoneTopShade = Color(0x99000000)
    val PhoneDetailTopShade = Color(0x8C000000)

    /** Settings of the tablet: panel of a section, switch turned off (board TbLSettings). */
    val TouchPanel = Color(0xFF141414)
    val TouchToggleOff = Color(0xFF8A8A8A)

    /**
     * The island of a phone: its fill, closed and with the library picker open, its outline, its
     * shadow, the line under the list, the veil over the page behind the picker, and the dark end
     * of the shade behind it (PhNavA, PhPickUp3).
     */
    val Island = Color(0xF0161616)
    val IslandOpen = Color(0xFF171717)
    val IslandBorder = Color(0x24FFFFFF)
    val IslandShadow = Color(0x99000000)
    val IslandLine = Color(0x1FFFFFFF)
    val IslandVeil = Color(0x8C000000)
    val IslandShade = Color(0xE6000000)

    /** What a finger shows on the element it touches: on a white button, elsewhere (TbAnTouch…). */
    val TouchOnWhite = Color(0x29000000)
    val TouchOnDark = Color(0x33FFFFFF)

    /** Bubble of the letter rail: its shadow (TbAnRailL). */
    val BubbleShadow = Color(0x99000000)

    /** Veil on the titles of the other letters while a letter of the rail is chosen (AnLetter…). */
    val LetterVeil = Color(0xA6000000)

    /** Player: ring around the knob under a finger, white 25 % (board TbPlayerScrub). */
    val KnobHalo = Color(0x40FFFFFF)

    /** Progress bar on a card's picture: its track on "Continue watching" and on an episode. */
    val ContinueTrack = Color(0x4DFFFFFF)
    val EpisodeTrack = Color(0x59FFFFFF)

    /** Dark end of the shade under the progress bar of a "Continue watching" card. */
    val ProgressShade = Color(0xBF000000)
    val BadgeShadow = Color(0x99000000)

    /** Outline of a technical label of the film detail ("4K"). */
    val QualityBadge = Color(0x99FFFFFF)

    /** Letter of the library's letter rail; one that no title starts with. */
    val Letter = Color(0xFFE6E6E6)
    val LetterEmpty = Color(0xFF555555)

    /** Circle of icon buttons on black (sign in). */
    val IconButton = Color(0x24FFFFFF)

    /**
     * Circle of Back, Search and Settings in the top bar, readable on a light picture (board
     * HoLight).
     */
    val TopBarButton = Color(0x993A3A3A)

    /** Dark pill behind the clock and the library tabs of the top bar (board HoLight). */
    val TopBarBacking = Color(0x80000000)

    /** Not focused buttons: outline 2 px white 50 %, fill black 40 %. */
    val ButtonOutline = Color(0x80FFFFFF)
    val ButtonFill = Color(0x66000000)

    /** Second button on forms and in windows. */
    val ButtonGrey = Color(0x1FFFFFFF)

    /** Selected, not focused: 2 px outline. */
    val Selected = Color(0xBFFFFFFF)

    /** Carousel dots of the slides not shown, and the track of the current one. */
    val CarouselDot = Color(0x66FFFFFF)

    /** Line under the text typed in Search. */
    val SearchLine = Color(0x4DFFFFFF)

    val Window = Color(0xFF121212)
    val CheckboxOutline = Color(0x80FFFFFF)
    val WindowBorder = Color(0x1FFFFFFF)
    val WindowShadow = Color(0xB3000000)
    val Scrim = Color(0xB8000000)
    val Menu = Color(0xF00C0C0C)
    val MenuDivider = Color(0x29FFFFFF)

    /** Text of a menu line (HandSystem) or of a pill button that cannot be used. */
    val MenuDimmed = Color(0xFF6E6E6E)

    /** Second text of a focused line, on its white fill: a setting's description, a menu detail. */
    val FocusedSecondary = Color(0xFF444444)

    /** Outline of a colour sample in a menu line. */
    val SwatchBorder = Color(0x99808080)

    /** Settings lines: the line between two of them, and one that cannot be used. */
    val SettingDivider = Color(0x1AFFFFFF)
    val SettingDimmedName = Color(0x73FFFFFF)
    val SettingDimmed = Color(0xFF8A8A8A)

    /** On/off switch of a setting: off, off on a focused line, on a line that cannot be used. */
    val ToggleOff = Color(0x66FFFFFF)
    val ToggleOffFocused = Color(0x73000000)
    val ToggleDimmed = Color(0x33FFFFFF)

    val Field = Color(0x14FFFFFF)
    /** Also the avatars, the tiles and the Quick Connect step numbers. */
    val FieldFocused = Color(0xFF1F1F1F)
    val FieldPlaceholder = Color(0xFF8A8A8A)

    /**
     * Sign in: the box of the addresses tried, the outline of an action tile, a code no longer
     * valid.
     */
    val TriedAddresses = Color(0x0FFFFFFF)
    val TileOutline = Color(0x66FFFFFF)
    val CodeStale = Color(0xFF6E6E6E)

    /**
     * "Rows and their order": the band of the line with the focus, an arrow that cannot be used.
     */
    val RowCurrent = Color(0x14FFFFFF)
    val ArrowUnusable = Color(0x4DFFFFFF)

    /**
     * The previews of the subtitle settings: frame, label, bar of another position, checker grid.
     */
    val PreviewFrame = Color(0x99FFFFFF)

    /** Around a chapter with no image, over the video. */
    val ChapterOutline = Color(0x66FFFFFF)
    val PreviewLabel = Color(0x99000000)
    val PreviewPositionBar = Color(0x4DFFFFFF)
    val PreviewCheckerLight = Color(0xFF6E6E6E)
    val PreviewCheckerDark = Color(0xFF525252)

    /**
     * Screensaver: the shade behind the clock, and the one behind the logo with its middle stop.
     */
    val SaverClockShade = Color(0x8C000000)
    val SaverLogoShade = Color(0xE0000000)
    val SaverLogoShadeMiddle = Color(0x59000000)

    /** Track of the scroll bar of a licence. */
    val ScrollTrack = Color(0x24FFFFFF)

    /** Player: line under the title, total time. Also the text of a licence. */
    val PlayerLine = Color(0xFFD0D0D0)

    /** Player: the veil over the item's picture while it loads (PlLoad2), and while it buffers. */
    val PlayerLoadingVeil = Color(0xAD000000)
    val PlayerBufferingVeil = Color(0x59000000)

    /** Player: the shade under the top of the controls (PlControls). */
    val PlayerTopShade = Color(0xCC000000)

    /** Player: the veil over the video under the guests and the cast (PlGuests). */
    val PlayerRowsVeil = Color(0xB8000000)

    /** Progress bar: its track, and the part up to the scrub point (ScrubB). */
    val BarTrack = Color(0x47FFFFFF)
    val BarScrub = Color(0x99FFFFFF)

    /** Progress bar: the segments (PlSegAll, HandScrub). */
    val SegmentRecap = Color(0xFFFDE047)
    val SegmentIntro = Color(0xFF4ADE80)
    val SegmentAd = Color(0xFFF87171)
    val SegmentPreview = Color(0xFFF472B6)
    val SegmentCredits = Color(0xFFFF9F1C)

    /** Player: the box behind a preview picture (ScrubB). */
    val PreviewBox = Color(0xFF1A1A1A)

    /** Player: a button with a fill, under the fill (PlEndDismiss). */
    val FillButtonRest = Color(0xFF2B2B2B)

    /** Player: the subtitle delay panel and the outline of its Reset button (PlayerDelay). */
    val DelayPanel = Color(0xDB0C0C0C)
    val DelayResetOutline = Color(0x66FFFFFF)

    /**
     * Player: the shades of the full-screen cards, from the left and from the bottom (EndFullA).
     */
    val EndCardLeft = Color(0xE0000000)
    val EndCardLeftMiddle = Color(0x8C000000)
    val EndCardBottom = Color(0xD9000000)

    /** Subtitles: the text colours other than white (SubColours). */
    val SubtitleLightGrey = Color(0xFFC8C8C8)
    val SubtitleYellow = Color(0xFFFFE14D)
    val SubtitleGreen = Color(0xFF5CE08A)
    val SubtitleCyan = Color(0xFF5CD6F0)
    val SubtitlePink = Color(0xFFFF8FC7)

    /** Subtitles: the "Light" box behind the text (SubBackgrounds), and the outline's shadow. */
    val SubtitleBoxLight = Color(0x99000000)
    val SubtitleOutlineShadow = Color(0xE6000000)

    val RingStart = Color(0xFFAA5CC3)
    val RingEnd = Color(0xFF00A4DC)
    val Glow = Color(0x9900A4DC)
}

/** Opacity of a button or option that cannot be used. */
const val UNAVAILABLE_ALPHA = 0.35f

object Corners {
    /** Cards, pictures, panels, menu rows, fields. */
    val Card = RoundedCornerShape(14.bp)
    val Window = RoundedCornerShape(24.bp)

    /** Picture inside a card: clipped inside the card's 3 px border, so 14 − 3 px. */
    val Image = RoundedCornerShape(11.bp)

    /** Buttons, pills, tabs. Icon buttons are circles. */
    val Full = RoundedCornerShape(50)
}

/** Screensaver texts: CSS text-shadow 0 2px 12px rgba(0,0,0,0.8). */
private val SAVER_SHADOW = Shadow(Color(0xCC000000), Offset(0f, 2f), 12f)

/** Ascent + descent of the fonts, in font sizes (hhea table of the font files). */
private const val QUICKSAND_HEIGHT = 1.25f
private const val NOTO_HEIGHT = 1.362f

/** Text styles as drawn. Quicksand for titles, Noto Sans for the rest. */
@Immutable
class TextStyles(private val quicksand: FontFamily, private val noto: FontFamily) {
    private fun q(size: Int, weight: FontWeight, lineHeight: Float? = null) =
        style(quicksand, QUICKSAND_HEIGHT, size, weight, lineHeight)

    private fun n(size: Int, weight: FontWeight, lineHeight: Float? = null) =
        style(noto, NOTO_HEIGHT, size, weight, lineHeight)

    // Line heights in board px; "1.1" on a board is 1.1 × the font size.
    val CarouselTitle = q(88, FontWeight.Bold, 88 * 1.1f)

    /**
     * Home carousel title without a logo, too long for 88 px on one line, then for 64 px on two
     * (HandNew5).
     */
    val CarouselTitleMedium = q(64, FontWeight.Bold, 64 * 1.1f)
    val CarouselTitleSmall = q(52, FontWeight.Bold, 52 * 1.1f)
    val DetailTitle = q(72, FontWeight.Bold, 72 * 1.1f)

    /** Home carousel: "2026 · 2 h 52 min · Adventure" (board Main). */
    val CarouselMeta = n(26, FontWeight.Normal, 36f).copy(color = Colors.TextSecondary)

    /** Home carousel summary (board Main). */
    val CarouselSummary = n(28, FontWeight.Normal, 28 * 1.45f).copy(color = Colors.TextSummary)

    /**
     * Detail screens summary, 3 lines at most (boards Detail, Film). The boards' 1.42 gives 34.08
     * px; Android rounds a line height up, so 34 is the nearest.
     */
    val DetailSummary = n(24, FontWeight.Normal, 34f).copy(color = Colors.TextSummary)

    /** Show detail title in text, when 72 px does not fit on one line (board SdNoImg). */
    val DetailTitleLong = q(56, FontWeight.Bold, 56 * 1.1f)

    /** Detail screens: "2011–2018 · 7 seasons · Comedy", "22 min · 13 min left", "Directed by". */
    val DetailMeta = n(22, FontWeight.Normal).copy(color = Colors.TextSecondary)

    /** Show detail: "S4 E10 · Girl Fight" (board Detail). */
    val DetailEpisode = n(30, FontWeight.SemiBold)

    /** Detail screens scrolled down: the title beside Back (boards DetailCast, PersonDown). */
    val BarTitle = q(34, FontWeight.Bold, 56f)
    val ErrorTitle = q(52, FontWeight.Bold, 64f)
    val FormTitle = q(40, FontWeight.Bold, 52f)
    val RowTitle = q(34, FontWeight.Bold, 42f)
    val RowTitleSmall = q(28, FontWeight.Bold, 36f)
    val WindowTitle = q(32, FontWeight.Bold, 40f)
    val MenuTitle = q(26, FontWeight.Bold, 34f)
    val Clock = q(26, FontWeight.SemiBold)

    val RowCount = n(24, FontWeight.Medium)
    val Button = n(24, FontWeight.SemiBold)
    val Tab = n(24, FontWeight.Medium)
    val TabCurrent = n(24, FontWeight.SemiBold)
    val Pill = n(22, FontWeight.SemiBold)
    val Letter = n(20, FontWeight.SemiBold, 28f)
    val Key = n(26, FontWeight.SemiBold)
    val KeyWide = n(22, FontWeight.SemiBold)

    val CardTitleLarge = n(24, FontWeight.SemiBold)
    val CardTitle = n(22, FontWeight.SemiBold)
    val CardLine = n(20, FontWeight.Normal)
    val BadgeCount = n(20, FontWeight.Bold)
    val BadgeLabel = n(18, FontWeight.SemiBold)
    val Rating = n(22, FontWeight.Normal, 26f)

    val MenuRow = n(24, FontWeight.Medium)
    val MenuRowFocused = n(24, FontWeight.SemiBold)
    val MenuDetail = n(20, FontWeight.Medium)

    /** Settings (boards SetLay2, SetAccount). */
    val SettingsTitle = q(52, FontWeight.Bold, 64f)
    val SettingsCategoryTitle = q(40, FontWeight.Bold, 64f)
    val SettingsSection = q(28, FontWeight.Bold)
    val SettingsCategory = n(24, FontWeight.Medium)
    val SettingsCategoryCurrent = n(24, FontWeight.SemiBold)
    val SettingName = n(24, FontWeight.SemiBold, 32f)
    val SettingDescription = n(20, FontWeight.Normal, 28f)
    val SettingValue = n(22, FontWeight.Medium)

    /**
     * Open-source licences: the line under the title, a licence's text (boards SetLic, SetLicText).
     */
    val LicenceLine = n(24, FontWeight.Normal, 34f).copy(color = Colors.TextSecondary)
    val LicenceText = n(24, FontWeight.Normal, 38f).copy(color = Colors.PlayerLine)

    /**
     * Player: title and line under it (boards PlControls, PlFilm), times, −10 and +10, loading line
     * (PlLoad2).
     */
    val PlayerTitle = q(30, FontWeight.Bold, 34f)
    val PlayerLine = n(20, FontWeight.Normal, 26f).copy(color = Colors.PlayerLine)
    val PlayerTime = n(22, FontWeight.SemiBold, 30f)
    val PlayerJump = n(20, FontWeight.SemiBold)
    val PlayerLoadingLine = n(28, FontWeight.Normal).copy(color = Colors.PlayerLine)

    /** Player: chapter name and time above the bar while scrubbing (boards ScrubB, ScrubBNone). */
    val ScrubChapter =
        n(22, FontWeight.Medium, 30f).copy(shadow = Shadow(Color(0xE6000000), Offset(0f, 1f), 4f))
    val ScrubTime = q(30, FontWeight.Bold, 36f)

    /** Player: chapters (board PlayerChapters). */
    val ChapterName = n(20, FontWeight.SemiBold)
    val ChapterTime = n(18, FontWeight.Normal).copy(color = Colors.TextSecondary)

    /** Player: "Up next" card and the end screen (boards PlEnd…). */
    val UpNextTitle = q(26, FontWeight.Bold, 32f)
    val SmallButton = n(20, FontWeight.SemiBold)
    val EndLine = n(24, FontWeight.Normal, 32f).copy(color = Colors.TextSecondary)
    val EndTitle = q(72, FontWeight.Bold, 82f)

    /** Player: statistics (board PlStats). */
    val StatsHeading = q(22, FontWeight.Bold, 30f)
    val StatsLine = n(20, FontWeight.Normal, 30f)

    /** Player: subtitle delay (board PlayerDelay). */
    val DelayLabel = n(22, FontWeight.Medium).copy(color = Colors.TextSecondary)
    val DelayValue = q(36, FontWeight.Bold, 36f)
    val DelayScale = n(20, FontWeight.Normal).copy(color = Colors.TextSecondary)

    /** Start screen: "Crossfin" beside the icon (board StartScreen). */
    val StartName =
        q(64, FontWeight.Bold, 64f)
            .copy(
                letterSpacing = (-0.25).sp,
                lineHeightStyle =
                    LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            )

    /**
     * Screensaver: the clock, and the title as text when it has no logo (boards Saver1,
     * SaverNoLogo).
     */
    val SaverClock = q(48, FontWeight.SemiBold, 56f).copy(shadow = SAVER_SHADOW)
    val SaverTitle = q(68, FontWeight.Bold, 76f).copy(shadow = SAVER_SHADOW)

    /**
     * Sign in: letter of an avatar (SignPass…), of a tile, and a tile's name ("Who's watching?").
     */
    val AvatarLetter = q(52, FontWeight.Bold)
    val TileLetter = q(88, FontWeight.Bold)
    val TileName = n(26, FontWeight.Medium).copy(textAlign = TextAlign.Center)
    val TileNameFocused = n(26, FontWeight.SemiBold).copy(textAlign = TextAlign.Center)

    /** Sign in: Quick Connect code and steps (SignQuick…), addresses tried (SignAddrErr). */
    val QuickConnectCode = q(136, FontWeight.Bold, 88 * 1.1f).copy(letterSpacing = 10.bsp)
    val QuickConnectStep = n(26, FontWeight.Normal, 36f)
    val AddressTried = n(22, FontWeight.Medium, 34f)

    val Body = n(26, FontWeight.Normal, 38f)
    val WindowText = n(22, FontWeight.Normal, 32f)
    val WindowLine = n(24, FontWeight.Normal, 36f)
    val ToastTitle = n(24, FontWeight.SemiBold, 32f)
    val ToastText = n(20, FontWeight.Normal, 28f)

    val FieldLabel = n(22, FontWeight.SemiBold, 30f)
    val FieldValue = n(28, FontWeight.Medium)
    val FieldPassword = n(34, FontWeight.Medium).copy(letterSpacing = 5.bsp)
    val FieldPlaceholder = n(26, FontWeight.Normal)
    val FormLine = n(22, FontWeight.SemiBold, 30f)
    val FormNote = n(20, FontWeight.Normal, 28f)

    private fun style(
        family: FontFamily,
        fontHeight: Float,
        size: Int,
        weight: FontWeight,
        lineHeight: Float?,
    ) =
        TextStyle(
            color = Colors.Text,
            fontFamily = family,
            fontWeight = weight,
            fontSize = size.bsp,
            lineHeight = lineHeight?.let { (it / 2).sp } ?: TextUnit.Unspecified,
            lineHeightStyle =
                lineHeight?.let {
                    // Below the font's own height (titles at 1.1), Android keeps the font's height
                    // unless the mode is Tight; Tight with Trim.Both then matches the CSS of the
                    // boards.
                    if (it < size * fontHeight) {
                        LineHeightStyle(
                            LineHeightStyle.Alignment.Center,
                            LineHeightStyle.Trim.Both,
                            LineHeightStyle.Mode.Tight,
                        )
                    } else {
                        LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
                    }
                },
        )
}

/**
 * The app's text styles, provided once at the root by [ProvideTextStyles]. Outside it they are
 * built at each read, which is slow.
 */
val Type: TextStyles
    @Composable get() = LocalTextStyles.current ?: rememberTextStyles()

/**
 * Builds the text styles once (fonts come from Compose resources) and provides them to [content].
 */
@Composable
fun ProvideTextStyles(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTextStyles provides rememberTextStyles(), content = content)
}

@Composable
private fun rememberTextStyles(): TextStyles {
    val quicksand =
        FontFamily(
            Font(Res.font.quicksand, FontWeight.Medium),
            Font(Res.font.quicksand, FontWeight.SemiBold),
            Font(Res.font.quicksand, FontWeight.Bold),
        )
    val noto =
        FontFamily(
            Font(Res.font.noto_sans, FontWeight.Normal),
            Font(Res.font.noto_sans, FontWeight.Medium),
            Font(Res.font.noto_sans, FontWeight.SemiBold),
            Font(Res.font.noto_sans, FontWeight.Bold),
        )
    return remember(quicksand, noto) { TextStyles(quicksand, noto) }
}

private val LocalTextStyles = staticCompositionLocalOf<TextStyles?> { null }

/** Gradient of the focus ring and the spinner: 135°, #AA5CC3 to #00A4DC. */
val RingColors = listOf(Colors.RingStart, Colors.RingEnd)

/**
 * The loading band's gradient over a placeholder: #1C1C1C under the band, colour-dodged by the
 * band's own gradient (#000000 at the edges, #595959 in the middle): base / (1 - band), sampled
 * along the gradient.
 */
internal val LoadingBandStops: Array<Pair<Float, Color>> =
    Array(9) { i ->
        val stop = i / 8f
        val band = 0x59 / 255f * (1f - abs(stop - 0.5f) * 2f)
        val base = 0x1C / 255f
        val v = (base / (1f - band)).coerceAtMost(1f)
        stop to Color(v, v, v)
    }
