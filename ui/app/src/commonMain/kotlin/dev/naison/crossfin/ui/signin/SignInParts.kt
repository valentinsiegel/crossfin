package dev.naison.crossfin.ui.signin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.text.style.TextOverflow
import dev.naison.crossfin.ui.design.AnFind
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.Crossfade
import dev.naison.crossfin.ui.design.FocusRoom
import dev.naison.crossfin.ui.design.Icon
import dev.naison.crossfin.ui.design.IconButton
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.enlarge
import dev.naison.crossfin.ui.design.focusClick
import dev.naison.crossfin.ui.design.focusRing
import dev.naison.crossfin.ui.design.normalCrossing
import dev.naison.crossfin.ui.design.spin
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.back
import org.jetbrains.compose.resources.stringResource

/** Back button at the top left of the sign in screens, except the first one. */
@Composable
internal fun BoxScope.SignInBack(onBack: () -> Unit) {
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
 * [buttons].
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
 * line crossfades to the result's (AnFindNorm).
 */
@Composable
internal fun TileScreen(
    title: String,
    text: String?,
    onBack: (() -> Unit)?,
    waiting: Boolean = false,
    tiles: LazyListScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        if (onBack != null) SignInBack(onBack)
        Column(
            Modifier.fillMaxWidth().padding(top = 270.bp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(title, style = Type.ErrorTitle)
            val line = TileLine(text, waiting)
            val waited = remember { booleanArrayOf(waiting) }
            val crossing =
                if (waited[0] && !waiting) LocalMotion.current.normalCrossing(AnFind.NORMAL_LINE)
                else null
            SideEffect { waited[0] = waiting }
            Crossfade(line, { it }, crossing) { shown ->
                if (shown.text != null) {
                    Row(
                        Modifier.padding(top = 12.bp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.bp),
                    ) {
                        if (shown.waiting)
                            Icon(Icons.FormWaiting, 26.bp, Colors.TextSecondary, Modifier.spin())
                        BasicText(shown.text, style = Type.Body.copy(color = Colors.TextSecondary))
                    }
                }
            }
            // The room around the tiles keeps the enlarged ring and its glow inside the list.
            LazyRow(
                Modifier.fillMaxWidth().padding(top = 72.bp - FocusRoom),
                contentPadding = PaddingValues(FocusRoom),
                horizontalArrangement = Arrangement.spacedBy(40.bp, Alignment.CenterHorizontally),
                content = tiles,
            )
        }
    }
}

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

/** Round tile with its [name] under it, and an optional grey [detail] line (the server address). */
@Composable
internal fun Tile(
    content: TileContent,
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier
            .focusClick(onClick, { focused = it })
            .semantics { role = Role.Button }
            .width(220.bp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val white = focused && content is TileContent.Action && content.whiteWhenFocused
        val action = content is TileContent.Action && !focused
        Box(
            Modifier.enlarge(focused, 1.06f)
                .size(200.bp)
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
                    if (action) Modifier.border(2.bp, Colors.TileOutline, CircleShape)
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
                is TileContent.Action -> Icon(content.icon, content.iconSize.bp, color)
                is TileContent.Item ->
                    when {
                        content.letter != null ->
                            BasicText(
                                content.letter,
                                style = Type.TileLetter.copy(color = color),
                            )
                        content.icon != null -> Icon(content.icon, 76.bp, color)
                    }
            }
        }
        BasicText(
            name,
            Modifier.padding(top = 22.bp),
            style = if (focused) Type.TileNameFocused else Type.TileName,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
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

/** Upper-case first letter of a name, for the avatars. */
internal fun initial(name: String): String = name.trim().take(1).uppercase()
