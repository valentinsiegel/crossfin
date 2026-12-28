package dev.naison.crossfin.ui.signin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import dev.naison.crossfin.ui.design.AnFind
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.Crossfade
import dev.naison.crossfin.ui.design.FocusRoom
import dev.naison.crossfin.ui.design.Icon
import dev.naison.crossfin.ui.design.IconButton
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.enlarge
import dev.naison.crossfin.ui.design.focusClick
import dev.naison.crossfin.ui.design.focusRing
import dev.naison.crossfin.ui.design.initial
import dev.naison.crossfin.ui.design.normalCrossing
import dev.naison.crossfin.ui.design.pressedImage
import dev.naison.crossfin.ui.design.rememberPresses
import dev.naison.crossfin.ui.design.sized
import dev.naison.crossfin.ui.design.spin
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.design.touchMargin
import dev.naison.crossfin.ui.design.tsp
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.back
import org.jetbrains.compose.resources.stringResource

/**
 * Back button at the top left of the sign in screens, except the first one. On a phone or a tablet:
 * the round button of the tablet screens, at their margin (TbLSignUsers).
 */
@Composable
internal fun BoxScope.SignInBack(onBack: () -> Unit) {
    if (LocalTouch.current) return TouchBack(onBack)
    IconButton(
        Icons.Back,
        stringResource(Res.string.back),
        onBack,
        Modifier.offset(x = 96.bp, y = 54.bp),
    )
}

/**
 * Layout of the form screens (boards SignAddr, SignPass, SignCred): a 640 px column at 96 px from
 * the top with the round [avatar], the [title], an optional [status] line, the [fields] and the
 * [buttons]. On a phone or a tablet: [TouchFormScreen].
 */
@Composable
internal fun FormScreen(
    title: String,
    avatar: @Composable BoxScope.() -> Unit,
    onBack: () -> Unit,
    status: (@Composable () -> Unit)? = null,
    fields: @Composable ColumnScope.() -> Unit,
    buttons: @Composable ColumnScope.() -> Unit,
) {
    if (LocalTouch.current) return TouchFormScreen(title, onBack, status, fields, buttons)
    Box(Modifier.fillMaxSize()) {
        SignInBack(onBack)
        Column(
            Modifier.offset(x = 640.bp, y = 96.bp).width(640.bp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(112.bp).background(Colors.FieldFocused, CircleShape),
                contentAlignment = Alignment.Center,
                content = avatar,
            )
            BasicText(
                title,
                Modifier.padding(top = 16.bp),
                style = Type.FormTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (status != null) Box(Modifier.padding(top = 12.bp)) { status() }
            Column(
                Modifier.padding(top = 32.bp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.bp),
                content = fields,
            )
            Column(
                Modifier.padding(top = 32.bp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.bp),
                content = buttons,
            )
        }
    }
}

/** First letter of the user in the avatar of the password form. */
@Composable
internal fun AvatarLetter(name: String) {
    BasicText(initial(name), style = Type.AvatarLetter)
}

@Composable
internal fun AvatarIcon(icon: ImageVector) {
    Icon(icon, 52.bp, Colors.Text)
}

/**
 * Layout of the tile screens (boards SignServer, SignUsers): title and [text] centred at 270 px
 * from the top, then a row of round tiles that scrolls when it does not fit. [waiting]: the text
 * has the turning wait icon before it (board SignServerSearch); when the wait ends, at Normal the
 * line crossfades to the result's (AnFindNorm). On a phone or a tablet (TbLSignUsers, TbPSignUsers)
 * the title is at a quarter of the height (380 of 1280 dp in portrait) and the row scrolls under a
 * finger. On a phone: [PhoneTileScreen], where [grid] puts the tiles two by two.
 */
@Composable
internal fun TileScreen(
    title: String,
    text: String?,
    onBack: (() -> Unit)?,
    waiting: Boolean = false,
    grid: Boolean = true,
    tiles: List<TileSlot>,
) {
    if (LocalPhone.current) {
        PhoneTileScreen(title, text, waiting, grid, onBack, tiles)
    } else if (LocalTouch.current) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val portrait = maxHeight > maxWidth
            val top = maxHeight * if (portrait) 380f / 1280 else 200f / 800
            Tiles(title, text, waiting, top, touchMargin(portrait), tiles)
            // Last: over the tiles, which would keep the touches from it.
            if (onBack != null) SignInBack(onBack)
        }
    } else {
        Box(Modifier.fillMaxSize()) {
            if (onBack != null) SignInBack(onBack)
            Tiles(title, text, waiting, 270.bp, FocusRoom, tiles)
        }
    }
}

/** The title, the line and the tiles of a [TileScreen], [top] under the top of the screen. */
@Composable
private fun Tiles(
    title: String,
    text: String?,
    waiting: Boolean,
    top: Dp,
    side: Dp,
    tiles: List<TileSlot>,
) {
    val touch = LocalTouch.current
    Column(
        Modifier.fillMaxWidth().padding(top = top),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TilesTitle(title, text, waiting)
        // The room around the tiles keeps the enlarged ring and its glow inside the list.
        LazyRow(
            Modifier.fillMaxWidth().padding(top = if (touch) 48.tdp else 72.bp - FocusRoom),
            contentPadding =
                if (touch) PaddingValues(horizontal = side) else PaddingValues(FocusRoom),
            horizontalArrangement =
                Arrangement.spacedBy(if (touch) 24.tdp else 40.bp, Alignment.CenterHorizontally),
        ) {
            items(tiles, { it.key }) { it.content() }
        }
    }
}

/** The title of a [TileScreen] and the line under it. */
@Composable
internal fun TilesTitle(title: String, text: String?, waiting: Boolean) {
    val touch = LocalTouch.current
    val phone = LocalPhone.current
    BasicText(
        title,
        style =
            when {
                phone -> Type.ErrorTitle.sized(28, 36).copy(textAlign = TextAlign.Center)
                touch -> Type.ErrorTitle.sized(36, 44)
                else -> Type.ErrorTitle
            },
    )
    val line = TileLine(text, waiting)
    val waited = remember { booleanArrayOf(waiting) }
    val crossing =
        if (waited[0] && !waiting) LocalMotion.current.normalCrossing(AnFind.NORMAL_LINE) else null
    SideEffect { waited[0] = waiting }
    Crossfade(line, { it }, crossing) { shown ->
        val byTouch = LocalTouch.current
        val onPhone = LocalPhone.current
        if (shown.text != null) {
            Row(
                Modifier.padding(top = if (byTouch) 6.tdp else 12.bp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.bp),
            ) {
                if (shown.waiting)
                    Icon(Icons.FormWaiting, 26.bp, Colors.TextSecondary, Modifier.spin())
                val style =
                    when {
                        onPhone -> Type.Body.sized(15, 22).copy(textAlign = TextAlign.Center)
                        byTouch -> Type.Body.sized(16, 24)
                        else -> Type.Body
                    }
                BasicText(shown.text, style = style.copy(color = Colors.TextSecondary))
            }
        }
    }
}

/** A tile of a [TileScreen], with the [key] that tells it from the others. */
internal class TileSlot(val key: String, val content: @Composable () -> Unit)

/** The line under a tile screen's title. */
private data class TileLine(val text: String?, val waiting: Boolean)

/** What a tile shows in its circle. */
internal sealed interface TileContent {
    /** A user (letter) or a server (icon): dark circle, white content. */
    data class Item(val letter: String? = null, val icon: ImageVector? = null) : TileContent

    /**
     * An action ("Enter an address", "Another account"): outlined circle, grey icon.
     * [whiteWhenFocused]: the "Sign in" tile of board SignUsersNone, white with a black icon when
     * focused.
     */
    data class Action(
        val icon: ImageVector,
        val iconSize: Int,
        val whiteWhenFocused: Boolean = false,
    ) : TileContent
}

/**
 * Round tile with its [name] under it, and an optional grey [detail] line (the server address) or
 * [status] line ("Signed in", board SwB1). On a phone or a tablet: a circle of 140 dp in a cell of
 * 156 dp (TbLSignUsers); on a phone, 112 dp in 128 dp (PhSignUsers1).
 */
@Composable
internal fun Tile(
    content: TileContent,
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    status: String? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val touch = LocalTouch.current
    val phone = LocalPhone.current
    val presses = rememberPresses()
    Column(
        modifier
            .focusClick(onClick, { focused = it }, presses = presses)
            .semantics { role = Role.Button }
            .width(if (phone) 128.tdp else if (touch) 156.tdp else 220.bp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val white = focused && content is TileContent.Action && content.whiteWhenFocused
        val action = content is TileContent.Action && !focused
        Box(
            Modifier.enlarge(focused, 1.06f)
                .size(if (phone) 112.tdp else if (touch) 140.tdp else 200.bp)
                .pressedImage(presses, CircleShape)
                .focusRing(focused, Corners.Full, ring = 6.bp)
                .background(
                    when {
                        white -> Colors.Text
                        action -> Color.Transparent
                        else -> Colors.FieldFocused
                    },
                    CircleShape,
                )
                .then(
                    if (action)
                        Modifier.border(if (touch) 2.tdp else 2.bp, Colors.TileOutline, CircleShape)
                    else Modifier,
                ),
            contentAlignment = Alignment.Center,
        ) {
            val color =
                when {
                    white -> Color.Black
                    action -> Colors.TextSecondary
                    else -> Colors.Text
                }
            when (content) {
                is TileContent.Action ->
                    Icon(
                        content.icon,
                        if (phone) 32.tdp else if (touch) 42.tdp else content.iconSize.bp,
                        color,
                    )
                is TileContent.Item ->
                    when {
                        content.letter != null ->
                            BasicText(
                                content.letter,
                                style =
                                    if (touch)
                                        Type.TileLetter.copy(
                                            color,
                                            fontSize = if (phone) 48.tsp else 62.tsp,
                                        )
                                    else Type.TileLetter.copy(color = color),
                            )
                        content.icon != null -> Icon(content.icon, 76.bp, color)
                    }
            }
        }
        BasicText(
            name,
            Modifier.padding(top = if (phone) 10.tdp else if (touch) 12.tdp else 22.bp),
            style =
                when {
                    touch -> Type.TileName.copy(fontSize = 16.tsp, lineHeight = 22.tsp)
                    focused -> Type.TileNameFocused
                    else -> Type.TileName
                },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (status != null) {
            BasicText(
                status,
                Modifier.padding(top = 4.bp),
                style = Type.MenuDetail.copy(color = Colors.TextSecondary),
                maxLines = 1,
            )
        }
        if (detail != null) {
            BasicText(
                detail,
                Modifier.padding(top = 8.bp),
                style = Type.CardLine.copy(color = Colors.TextSecondary),
                maxLines = 1,
            )
        }
    }
}

/**
 * While a form waits for the server, the focus is on its Cancel button ([cancel]); when it stops
 * waiting, [restore] puts the focus back (boards SignAddrWait, SignPassWait).
 */
@Composable
internal fun WaitFocus(waiting: Boolean, cancel: FocusRequester, restore: suspend () -> Unit) {
    LaunchedEffect(waiting) {
        if (waiting) {
            withFrameNanos {}
            cancel.requestFocus()
        } else {
            restore()
        }
    }
}
