package dev.naison.crossfin.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow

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
    Hero(68, 38, 26, 1.06f),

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
}

/**
 * Pill button. Not focused: outline and dark fill, or a grey fill with [grey] (second button of a
 * form or a window). Focused: ring, white fill, black text, enlarged as its [size] says.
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
) {
    var focused by remember { mutableStateOf(false) }
    val content = if (focused) Color.Black else Colors.Text
    Box(
        modifier
            .unavailable(!enabled)
            .focusClick(onClick, { focused = it }, enabled, enlarge = size.scale)
            .semantics { role = Role.Button }
            .then(if (size == ButtonSize.Form) Modifier.width(640.bp) else Modifier)
            .height(size.height.bp)
            .focusRing(focused, Corners.Full, ring = size.ring.bp)
            .background(
                when {
                    focused -> Colors.Text
                    grey -> Colors.ButtonGrey
                    else -> Colors.ButtonFill
                },
                Corners.Full,
            )
            .then(
                if (focused || grey) Modifier
                else Modifier.border(2.bp, Colors.ButtonOutline, Corners.Full),
            )
            .padding(horizontal = size.padding.bp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                // The filled triangle is drawn at 24 px with a 12 px gap, stroke icons at 26 px
                // with 10 px.
                val iconSize = if (icon == Icons.Play) 24 else 26
                Icon(icon, iconSize.bp, content)
                Box(Modifier.width((36 - iconSize).bp))
            }
            BasicText(
                text,
                style = Type.Button.copy(color = content, fontSize = size.text.bsp),
                maxLines = 1,
            )
        }
    }
}

/**
 * Circular icon button: Back, Search, Settings. [label] is read by accessibility services. [fill]:
 * the circle when not focused; the top bar uses [Colors.TopBarButton].
 */
@Composable
fun IconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = Colors.IconButton,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .focusClick(onClick, { focused = it }, enlarge = 1.06f)
            .semantics {
                role = Role.Button
                contentDescription = label
            }
            .size(56.bp)
            .focusRing(focused, Corners.Full, ring = 4.bp)
            .background(if (focused) Colors.Text else fill, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, 26.bp, if (focused) Color.Black else Colors.Text)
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
    var labelFocused by remember { mutableStateOf(false) }
    LaunchedEffect(focused) {
        if (motion == Motion.Normal && !HeldKey.held && Keys.arrowJustPressed())
            animationDelay(AnTabFocus.NORMAL_LABEL)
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
            .padding(horizontal = 26.bp, vertical = 10.bp),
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
            .height(52.bp)
            .focusRing(focused, Corners.Full, ring = 4.bp)
            .background(if (focused) Colors.Text else Color.Transparent, Corners.Full)
            .selectedOutline(selected && !focused, Corners.Full)
            .padding(horizontal = 20.bp),
        contentAlignment = Alignment.Center,
    ) {
        val color =
            when {
                focused -> Color.Black
                selected -> Colors.Text
                else -> Colors.TextSecondary
            }
        BasicText(text, style = Type.Pill.copy(color = color), maxLines = 1, softWrap = false)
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
                enabled -> LETTER
                else -> LETTER_EMPTY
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

private val LETTER = Color(0xFFE6E6E6)
private val LETTER_EMPTY = Color(0xFF555555)
