package dev.naison.crossfin.ui.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.noto_sans
import dev.naison.crossfin.ui.resources.quicksand
import org.jetbrains.compose.resources.Font

/** Board pixel: the boards are drawn at 1920×1080 for a 960×540 dp screen, so 1 board px = 0.5 dp. */
val Int.bp: Dp get() = (this / 2f).dp

/** Board pixel for text: 0.5 sp. */
val Int.bsp: TextUnit get() = (this / 2f).sp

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

    /** Circle of icon buttons, "Search", "Settings", "Back". */
    val IconButton = Color(0x24FFFFFF)

    /** Not focused buttons: outline 2 px white 50 %, fill black 40 %. */
    val ButtonOutline = Color(0x80FFFFFF)
    val ButtonFill = Color(0x66000000)

    /** Second button on forms and in windows. */
    val ButtonGrey = Color(0x1FFFFFFF)

    /** Selected, not focused: 2 px outline. */
    val Selected = Color(0xBFFFFFFF)

    val Window = Color(0xFF121212)
    val WindowBorder = Color(0x1FFFFFFF)
    val WindowShadow = Color(0xB3000000)
    val Scrim = Color(0xB8000000)
    val Menu = Color(0xF00C0C0C)
    val MenuDivider = Color(0x29FFFFFF)

    val Field = Color(0x14FFFFFF)
    val FieldFocused = Color(0xFF1F1F1F)
    val FieldPlaceholder = Color(0xFF8A8A8A)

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

    /** Buttons, pills, tabs. Icon buttons are circles. */
    val Full = RoundedCornerShape(50)
}

/** Text styles as drawn. Quicksand for titles, Noto Sans for the rest. */
@Immutable
class TextStyles(private val quicksand: FontFamily, private val noto: FontFamily) {
    private fun q(size: Int, weight: FontWeight, lineHeight: Int? = null) = style(quicksand, size, weight, lineHeight)
    private fun n(size: Int, weight: FontWeight, lineHeight: Int? = null) = style(noto, size, weight, lineHeight)

    val HeroTitle = q(88, FontWeight.Bold)
    val DetailTitle = q(72, FontWeight.Bold)
    val ErrorTitle = q(52, FontWeight.Bold, 64)
    val FormTitle = q(40, FontWeight.Bold, 52)
    val RowTitle = q(34, FontWeight.Bold, 42)
    val RowTitleSmall = q(28, FontWeight.Bold, 36)
    val WindowTitle = q(32, FontWeight.Bold, 40)
    val MenuTitle = q(26, FontWeight.Bold, 34)
    val Clock = q(26, FontWeight.SemiBold)

    val RowCount = n(24, FontWeight.Medium)
    val ButtonLarge = n(26, FontWeight.SemiBold)
    val Button = n(24, FontWeight.SemiBold)
    val Tab = n(24, FontWeight.Medium)
    val TabCurrent = n(24, FontWeight.SemiBold)
    val Pill = n(22, FontWeight.SemiBold)
    val Letter = n(20, FontWeight.SemiBold, 28)
    val Key = n(26, FontWeight.SemiBold)
    val KeyWide = n(22, FontWeight.SemiBold)

    val CardTitleLarge = n(24, FontWeight.SemiBold)
    val CardTitle = n(22, FontWeight.SemiBold)
    val CardLine = n(20, FontWeight.Normal)
    val BadgeCount = n(20, FontWeight.Bold)
    val BadgeLabel = n(18, FontWeight.SemiBold)
    val Rating = n(22, FontWeight.Normal, 26)

    val MenuRow = n(24, FontWeight.Medium)
    val MenuRowFocused = n(24, FontWeight.SemiBold)
    val MenuDetail = n(20, FontWeight.Medium)

    val Body = n(26, FontWeight.Normal, 38)
    val WindowText = n(22, FontWeight.Normal, 32)
    val ToastTitle = n(24, FontWeight.SemiBold, 32)
    val ToastText = n(20, FontWeight.Normal, 28)

    val FieldLabel = n(22, FontWeight.SemiBold, 30)
    val FieldValue = n(28, FontWeight.Medium)
    val FieldPassword = n(34, FontWeight.Medium).copy(letterSpacing = 5.bsp)
    val FieldPlaceholder = n(26, FontWeight.Normal)
    val FormLine = n(22, FontWeight.SemiBold, 30)
    val FormNote = n(20, FontWeight.Normal, 28)

    private fun style(family: FontFamily, size: Int, weight: FontWeight, lineHeight: Int?) = TextStyle(
        color = Colors.Text,
        fontFamily = family,
        fontWeight = weight,
        fontSize = size.bsp,
        lineHeight = lineHeight?.bsp ?: TextUnit.Unspecified,
        lineHeightStyle = lineHeight?.let { LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None) },
    )
}

/** The app's text styles. Fonts come from Compose resources, so this needs composition. */
val Type: TextStyles
    @Composable get() {
        val quicksand = FontFamily(
            Font(Res.font.quicksand, FontWeight.Medium),
            Font(Res.font.quicksand, FontWeight.SemiBold),
            Font(Res.font.quicksand, FontWeight.Bold),
        )
        val noto = FontFamily(
            Font(Res.font.noto_sans, FontWeight.Normal),
            Font(Res.font.noto_sans, FontWeight.Medium),
            Font(Res.font.noto_sans, FontWeight.SemiBold),
            Font(Res.font.noto_sans, FontWeight.Bold),
        )
        return remember(quicksand, noto) { TextStyles(quicksand, noto) }
    }

/** Gradient of the focus ring and the spinner: 135°, #AA5CC3 to #00A4DC. */
val RingColors = listOf(Colors.RingStart, Colors.RingEnd)
