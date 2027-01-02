package dev.naison.crossfin.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.zIndex
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.library_filters_on
import dev.naison.crossfin.ui.resources.library_sort_filter
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Sizes of the pill buttons, as drawn. [padding] is the board's side padding plus its 2 px border
 * when not focused; the width does not change when the focus arrives. [text]: font size; [ring]:
 * width of the focus ring, all in board px.
 */
enum class ButtonSize(
    internal val height: Int,
    internal val padding: Int,
    internal val text: Int,
    internal val scale: Float,
    internal val ring: Int = 5,
) {
    /** Home carousel: Play, More. */
    Carousel(68, 38, 26, 1.06f),

    /** Full-screen error, most screens. */
    Regular(68, 30, 24, 1.06f),

    /** Film detail: Resume or Play. The boards draw no enlargement there. */
    Detail(68, 32, 24, 1f),

    /** Film detail: Start over, Mark as watched. */
    DetailSecondary(68, 24, 24, 1f),

    /** Buttons of a window ("Leave the app?"). */
    Window(64, 34, 24, 1.06f),

    /** Sign in forms: 640 px wide. */
    Form(68, 0, 24, 1.03f),

    /** Quick Connect screen. */
    Wide(68, 42, 24, 1.06f),

    /** "Try again" in place of a season's episodes (board SdEpisodesErr): not enlarged. */
    Inline(56, 28, 22, 1f, ring = 4),

    /** Header buttons of the tablet's detail screens (boards TbLFilm, TbLShow). */
    TouchDetail(72, 36, 24, 1f),
}

/**
 * Pill button. Not focused: outline and dark fill, or a grey fill with [grey] (second button of a
 * form or a window). Focused: ring, white fill, black text, enlarged as its [size] says. On a phone
 * or a tablet a [primary] button, the main action of its screen, has the white fill, and a button
 * is at least 48 dp high (tablet rules). [otherText]: the text this button takes at the next click;
 * it keeps the width of the longer one, and its words cross-fade (AnWatchedNorm).
 */
@Composable
fun Button(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    size: ButtonSize = ButtonSize.Regular,
    grey: Boolean = false,
    enabled: Boolean = true,
    primary: Boolean = false,
    otherText: String? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val touch = LocalTouch.current
    val phone = LocalPhone.current
    // By touch nothing has the focus: the white fill marks the main action of the screen.
    val white = focused || (touch && primary)
    val content = if (white) Color.Black else Colors.Text
    Box(
        modifier
            .unavailable(!enabled)
            .focusClick(
                onClick,
                { focused = it },
                enabled,
                enlarge = size.scale,
                ripple = Ripple(Corners.Full, onWhite = white),
            )
            .semantics { role = Role.Button }
            .then(if (size == ButtonSize.Form) Modifier.width(FORM_WIDTH) else Modifier)
            .height(if (touch) maxOf(size.height, TOUCH_BUTTON_HEIGHT).bp else size.height.bp)
            .focusRing(focused, Corners.Full, ring = size.ring.bp)
            .background(
                when {
                    white -> Colors.Text
                    grey -> Colors.ButtonGrey
                    else -> Colors.ButtonFill
                },
                Corners.Full,
            )
            .then(
                if (white || grey) Modifier
                else Modifier.border(2.bp, Colors.ButtonOutline, Corners.Full),
            )
            // Two buttons share the width of a phone.
            .padding(
                horizontal = minOf(size.padding, if (phone) PHONE_PADDING else size.padding).bp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                // The filled triangle is drawn at 24 px with a 12 px gap, stroke icons at 26 px
                // with 10 px; on a tablet both are 18 dp, 8 dp before the words.
                val iconSize =
                    when {
                        touch -> 27
                        icon == Icons.Play -> 24
                        else -> 26
                    }
                Icon(icon, iconSize.bp, content)
                Box(Modifier.width((if (touch) 12 else 36 - iconSize).bp))
            }
            val style =
                Type.Button.copy(
                    color = content,
                    fontSize =
                        when {
                            !phone -> size.text.bsp
                            size == ButtonSize.Form -> 16.tsp
                            else -> 15.tsp
                        },
                )
            if (otherText == null)
                BasicText(
                    text,
                    style = style,
                    maxLines = 1,
                    overflow = if (phone) TextOverflow.Ellipsis else TextOverflow.Clip,
                )
            else ChangingText(text, otherText, style)
        }
    }
}

/**
 * [text], as wide as the longer of [text] and [other], in the centre. When it changes at Normal the
 * old words fade out, then the new ones fade in ([AnWatched]).
 */
@Composable
private fun ChangingText(text: String, other: String, style: TextStyle) {
    val motion = LocalMotion.current
    var shown by remember { mutableStateOf(text) }
    val opacity = remember { Animatable(1f) }
    LaunchedEffect(text, motion) {
        if (shown != text && motion == Motion.Normal)
            opacity.animateTo(0f, tween(AnWatched.NORMAL_OUT, easing = LinearEasing))
        shown = text
        opacity.animateTo(1f, motion.spec(tween(AnWatched.NORMAL_IN, easing = LinearEasing)))
    }
    Box(contentAlignment = Alignment.Center) {
        // Takes the width of the other words, without drawing them.
        BasicText(
            other,
            Modifier.drawWithContent {}.clearAndSetSemantics {},
            style = style,
            maxLines = 1,
        )
        BasicText(
            if (motion == Motion.Normal) shown else text,
            Modifier.graphicsLayer { alpha = opacity.value },
            style = style,
            maxLines = 1,
        )
    }
}

/**
 * Circular icon button: Back, Search, Settings. [label] is read by accessibility services. [fill]:
 * the circle when not focused; the top bar uses [Colors.TopBarButton]. 48 dp on a phone or a
 * tablet.
 */
@Composable
fun IconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = Colors.IconButton,
) =
    RoundButton(label, onClick, modifier, fill) { color ->
        Icon(icon, if (LocalTouch.current) 33.bp else 26.bp, color)
    }

/**
 * "Sort and filter" of a library, in the top bar (LiSortBtn): an [IconButton] with the number of
 * filters on, [count], in a white disc at its top end; none without filter.
 */
@Composable
fun FilterButton(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box {
        IconButton(
            Icons.Filter,
            stringResource(Res.string.library_sort_filter),
            onClick,
            modifier,
            Colors.TopBarButton,
        )
        if (count > 0) {
            val touch = LocalTouch.current
            val out = if (touch) 6.tdp else 6.bp
            FilterBadge(
                count,
                Modifier.align(Alignment.TopEnd).offset(out, -out),
                if (touch) 20.tdp else 26.bp,
                if (touch) 12.tsp else 16.bsp,
            )
        }
    }
}

/** The number of filters on, over the button that opens them, also when the focus enlarges it. */
@Composable
internal fun FilterBadge(count: Int, modifier: Modifier, size: Dp, text: TextUnit) {
    val label = pluralStringResource(Res.plurals.library_filters_on, count, count)
    Box(
        modifier
            .zIndex(2f)
            .size(size)
            .badgeShadow()
            .background(Colors.Text, CircleShape)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            count.toString(),
            style = Type.BadgeCount.copy(color = Color.Black, fontSize = text),
        )
    }
}

/**
 * Round button of a phone's detail screens, outlined as a [Button], with its [icon] alone: "Start
 * over", "Mark as watched" (PhShow1, PhFilm1). [label] is read by accessibility services. [filled]:
 * white with a black icon, what the button sets is on.
 */
@Composable
fun OutlinedIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
) {
    Box(
        modifier
            .tap(Ripple(Corners.Full, onWhite = filled), onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = label
            }
            .size(48.tdp)
            .background(if (filled) Colors.Text else Colors.ButtonFill, CircleShape)
            .then(
                if (filled) Modifier else Modifier.border(2.tdp, Colors.ButtonOutline, CircleShape),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, 20.tdp, if (filled) Color.Black else Colors.Text)
    }
}

/**
 * User button of the top bar (boards SwA1, SwTbL1): the [letter] of the user in the circle of an
 * [IconButton].
 */
@Composable
fun LetterButton(
    letter: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = Colors.IconButton,
) =
    RoundButton(label, onClick, modifier, fill) { color ->
        val size = if (LocalTouch.current) 33.bsp else 26.bsp
        // The label says it: the letter alone is not read aloud.
        BasicText(
            letter,
            Modifier.clearAndSetSemantics {},
            style = Type.TileLetter.copy(color = color, fontSize = size),
        )
    }

/** The circle of [IconButton] and [LetterButton]; [content] is drawn in the colour it is given. */
@Composable
private fun RoundButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    fill: Color,
    content: @Composable (Color) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val touch = LocalTouch.current
    Box(
        modifier
            .focusClick(onClick, { focused = it }, enlarge = 1.06f)
            .semantics {
                role = Role.Button
                contentDescription = label
            }
            .size(if (touch) 72.bp else 56.bp)
            .focusRing(focused, Corners.Full, ring = 4.bp)
            .background(if (focused) Colors.Text else fill, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        content(if (focused) Color.Black else Colors.Text)
    }
}

/**
 * Library tab of the top bar. [selected]: the library on screen. At Normal the white pill glides
 * from tab to tab and the labels change colour half-way (AnTabFocusNorm).
 */
@Composable
fun Tab(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val motion = LocalMotion.current
    val keys = LocalKeys.current
    var labelFocused by remember { mutableStateOf(false) }
    LaunchedEffect(focused) {
        if (motion == Motion.Normal && keys.arrowMove()) animationDelay(AnTabFocus.NORMAL_LABEL)
        labelFocused = focused
    }
    Box(
        modifier
            .focusClick(onClick, { focused = it }, enlarge = 1.06f)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .focusRing(focused, Corners.Full, ring = 5.bp, fill = Colors.Text)
            .selectedOutline(selected && !focused, Corners.Full)
            .then(
                if (LocalTouch.current) Modifier.height(66.bp).padding(horizontal = 30.bp)
                else Modifier.padding(horizontal = 26.bp, vertical = 10.bp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        val black = if (motion == Motion.Normal) labelFocused else focused
        val style =
            when {
                black -> Type.TabCurrent.copy(color = Color.Black)
                selected -> Type.TabCurrent
                else -> Type.Tab.copy(color = Colors.TextSecondary)
            }
        BasicText(text, style = style, maxLines = 1, softWrap = false)
    }
}

/** Season pill of the show detail. [selected]: the season whose episodes are shown. */
@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .focusClick(onClick, { focused = it }, enlarge = 1.06f)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .height(if (LocalTouch.current) 66.bp else 52.bp)
            .focusRing(focused, Corners.Full, ring = 4.bp)
            .background(if (focused) Colors.Text else Color.Transparent, Corners.Full)
            .selectedOutline(selected && !focused, Corners.Full)
            .padding(
                horizontal =
                    when {
                        LocalPhone.current -> 14.tdp
                        LocalTouch.current -> 27.bp
                        else -> 20.bp
                    },
            ),
        contentAlignment = Alignment.Center,
    ) {
        val color =
            when {
                focused -> Color.Black
                selected -> Colors.Text
                else -> Colors.TextSecondary
            }
        val style = if (LocalPhone.current) Type.Pill.sized(14) else Type.Pill
        BasicText(text, style = style.copy(color = color), maxLines = 1, softWrap = false)
    }
}

/**
 * Letter of the library's letter rail. [selected]: the letter of the titles on screen. [enabled]
 * false: no title starts with it; it is dimmed and focus skips it.
 */
@Composable
fun Letter(
    text: String,
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .focusClick(onClick, { focused = it }, enabled, enlarge = 1.12f)
            .semantics {
                role = Role.Button
                contentDescription = label
                this.selected = selected
            }
            .size(44.bp, 32.bp)
            .focusRing(focused, Corners.Full, ring = 4.bp, gap = 2.bp)
            .background(if (focused) Colors.Text else Color.Transparent, Corners.Full)
            .selectedOutline(selected && !focused, Corners.Full),
        contentAlignment = Alignment.Center,
    ) {
        val color =
            when {
                focused -> Color.Black
                selected -> Colors.Text
                enabled -> Colors.Letter
                else -> Colors.LetterEmpty
            }
        BasicText(text, style = Type.Letter.copy(color = color), maxLines = 1)
    }
}

/**
 * Key of the Search screen's letter grid. Its width comes from the grid; [wide] for Space and
 * Delete.
 */
@Composable
fun Key(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, wide: Boolean = false) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .focusClick(onClick, { focused = it }, enlarge = 1.06f)
            .semantics { role = Role.Button }
            .height(64.bp)
            .focusRing(focused, Corners.Card, ring = 6.bp)
            .background(if (focused) Colors.Text else Colors.Field, Corners.Card),
        contentAlignment = Alignment.Center,
    ) {
        val style = if (wide) Type.KeyWide else Type.Key
        BasicText(
            text,
            style = style.copy(color = if (focused) Color.Black else Colors.Text),
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}

/** Least height of a button used by touch, in board px: 48 dp. */
private const val TOUCH_BUTTON_HEIGHT = 72

/** Side padding of a button on a phone, in board px: 18 dp at most. */
private const val PHONE_PADDING = 27
