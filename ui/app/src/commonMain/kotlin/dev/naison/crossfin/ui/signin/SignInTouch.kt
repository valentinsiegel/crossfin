package dev.naison.crossfin.ui.signin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Icon
import dev.naison.crossfin.ui.design.IconButton
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.Ripple
import dev.naison.crossfin.ui.design.TouchCorners
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.formWidth
import dev.naison.crossfin.ui.design.sized
import dev.naison.crossfin.ui.design.statusBar
import dev.naison.crossfin.ui.design.tap
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.design.touchMargin
import dev.naison.crossfin.ui.design.touchTop
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.back
import org.jetbrains.compose.resources.stringResource

/** Back button of a sign in screen on a phone or a tablet, at the screen's margin (TbLSignCred). */
@Composable
internal fun BoxScope.TouchBack(onBack: () -> Unit) {
    BoxWithConstraints(Modifier.matchParentSize()) {
        val portrait = maxHeight > maxWidth
        IconButton(
            Icons.Back,
            stringResource(Res.string.back),
            onBack,
            Modifier.padding(start = touchMargin(portrait), top = touchTop(portrait)),
            Colors.TopBarButton,
        )
    }
}

/**
 * A form on a phone or a tablet (TbLSignCred, TbPSignCred): a column of 420 dp in the centre, 40 dp
 * from the top in landscape, where the keyboard takes the lower part, and 260 dp in portrait. No
 * avatar; the [title] at the left, an optional [status] line, the [fields] and the [buttons]. It
 * scrolls under a finger when the keyboard leaves it too little room. On a phone (PhSignForm): as
 * wide as the screen, under Back.
 */
@Composable
internal fun TouchFormScreen(
    title: String,
    onBack: () -> Unit,
    status: (@Composable () -> Unit)?,
    fields: @Composable ColumnScope.() -> Unit,
    buttons: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val portrait = maxHeight > maxWidth
        val phone = LocalPhone.current
        Column(
            Modifier.align(Alignment.TopCenter)
                .fillMaxHeight()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    top =
                        when {
                            phone -> statusBar() + 76.tdp
                            portrait -> 260.tdp
                            else -> 40.tdp
                        },
                    bottom = 24.tdp,
                )
                .padding(horizontal = if (phone) 14.tdp else 0.tdp)
                .formWidth(),
        ) {
            BasicText(
                title,
                Modifier.padding(start = 6.tdp),
                style = if (phone) Type.FormTitle.sized(28, 36) else Type.FormTitle.sized(32, 40),
                // "Connectez-vous à votre serveur" is wider than the form.
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (status != null) Box(Modifier.padding(top = 12.bp)) { status() }
            Column(
                Modifier.padding(top = if (phone) 14.tdp else 20.tdp),
                verticalArrangement = Arrangement.spacedBy(if (phone) 10.tdp else 14.tdp),
                content = fields,
            )
            Column(
                Modifier.padding(top = if (phone) 20.tdp else 24.tdp),
                verticalArrangement = Arrangement.spacedBy(10.tdp),
                content = buttons,
            )
        }
        // Last: over the form, as wide as a phone, which would keep the touches from it.
        TouchBack(onBack)
    }
}

/**
 * The size of a button of a form by touch: 48 dp high, as wide as the fields (TbLSignCred,
 * PhSignForm).
 */
@Composable
internal fun Modifier.formButton(): Modifier =
    if (LocalTouch.current) formWidth().height(48.tdp) else this

/**
 * A [TileScreen] on a phone: the title and the line, [top] under the top of the screen, then the
 * servers one under the other (PhSignServer) or, with [grid], the users two by two (PhSignUsers1).
 * The whole scrolls under a finger.
 */
@Composable
internal fun PhoneTileScreen(
    title: String,
    text: String?,
    waiting: Boolean,
    grid: Boolean,
    onBack: (() -> Unit)?,
    tiles: List<TileSlot>,
) {
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = touchMargin(portrait = true))
                .padding(top = if (grid) 120.tdp else 150.tdp, bottom = 32.tdp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TilesTitle(title, text, waiting)
            Column(
                Modifier.padding(top = 48.tdp),
                verticalArrangement = Arrangement.spacedBy(if (grid) 28.tdp else 16.tdp),
            ) {
                if (!grid) tiles.forEach { key(it.key) { it.content() } }
                else
                    tiles.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(32.tdp)) {
                            row.forEach { key(it.key) { it.content() } }
                        }
                    }
            }
        }
        if (onBack != null) SignInBack(onBack)
    }
}

/** A server found, on a phone (PhSignServer): a line with its name and its address. */
@Composable
internal fun PhoneServer(name: String, address: String, onClick: () -> Unit, modifier: Modifier) {
    Row(
        modifier
            .tap(Ripple(TouchCorners.Panel), onClick = onClick)
            .semantics(mergeDescendants = true) { role = Role.Button }
            .fillMaxWidth()
            .height(72.tdp)
            .background(Colors.TouchPanel, TouchCorners.Panel)
            .padding(start = 16.tdp, end = 12.tdp),
        horizontalArrangement = Arrangement.spacedBy(14.tdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.ServerTile, 24.tdp, Colors.Text)
        Column(Modifier.weight(1f)) {
            BasicText(
                name,
                style = Type.SettingName.sized(16, 22),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BasicText(
                address,
                style = Type.SettingDescription.sized(13, 18).copy(color = Colors.TextSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.ChevronRight, 20.tdp, Colors.TextSecondary)
    }
}
